package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed AES-256-GCM file encryption manager using Android Keystore.
 * Encrypts private vault media at rest and decrypts only into a wiped temporary cache
 * when the vault is actively unlocked.
 */
object VaultCryptoManager {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "ms_player_vault_aes256_gcm_v2"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_LENGTH_BITS = 128

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    /**
     * Encrypts [inputStream] into [destFile] using AES-256-GCM.
     * Returns the Base64-encoded initialization vector required for decryption.
     */
    fun encryptStreamToFile(inputStream: InputStream, destFile: File): String {
        val secretKey = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        destFile.parentFile?.mkdirs()

        FileOutputStream(destFile).use { fos ->
            CipherOutputStream(fos, cipher).use { cos ->
                inputStream.copyTo(cos, bufferSize = 32 * 1024)
            }
        }
        return Base64.encodeToString(iv, Base64.NO_WRAP)
    }

    /**
     * Decrypts [encryptedFile] using [ivBase64] into [outputStream].
     */
    fun decryptFileToStream(encryptedFile: File, ivBase64: String, outputStream: OutputStream) {
        val secretKey = getOrCreateSecretKey()
        val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))

        FileInputStream(encryptedFile).use { fis ->
            CipherInputStream(fis, cipher).use { cis ->
                cis.copyTo(outputStream, bufferSize = 32 * 1024)
            }
        }
    }

    /**
     * Decrypts an encrypted vault file into a private temporary playback cache file.
     */
    fun decryptToTempFile(context: Context, encryptedFile: File, ivBase64: String, extension: String): File {
        val tmpDir = getTempPlaybackDir(context)
        val safeExt = extension.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "mp4" }
        val tmpFile = File(tmpDir, "vp_${encryptedFile.nameWithoutExtension}_${System.currentTimeMillis()}.$safeExt")
        FileOutputStream(tmpFile).use { out ->
            decryptFileToStream(encryptedFile, ivBase64, out)
        }
        return tmpFile
    }

    fun getTempPlaybackDir(context: Context): File =
        File(context.cacheDir, "vault_playback_tmp").apply { mkdirs() }

    /**
     * Overwrites headers and deletes all temporary decrypted vault playback files.
     */
    fun wipeTempPlaybackCache(context: Context) {
        val dir = File(context.cacheDir, "vault_playback_tmp")
        if (!dir.exists()) return
        val rng = SecureRandom()
        val noise = ByteArray(4096)
        dir.listFiles()?.forEach { file ->
            runCatching {
                if (file.isFile && file.length() > 0) {
                    rng.nextBytes(noise)
                    FileOutputStream(file).use { it.write(noise) }
                }
                file.delete()
            }
        }
    }
}
