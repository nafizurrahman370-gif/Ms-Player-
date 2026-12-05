package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.DecoderMode
import com.example.data.model.PlayerPreferences
import com.example.data.model.SubtitleConfig
import com.example.data.model.VaultLockType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.msPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "ms_player_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DEFAULT_DECODER = stringPreferencesKey("default_decoder")
        val GESTURE_BRIGHTNESS = booleanPreferencesKey("gesture_brightness")
        val GESTURE_VOLUME = booleanPreferencesKey("gesture_volume")
        val GESTURE_SEEK = booleanPreferencesKey("gesture_seek")
        val DOUBLE_TAP_SKIP = intPreferencesKey("double_tap_skip")
        val AUTO_RESUME = booleanPreferencesKey("auto_resume")
        val HIGH_REFRESH_RATE = booleanPreferencesKey("high_refresh_rate")
        val SUB_FONT_SIZE = floatPreferencesKey("sub_font_size")
        val SUB_TEXT_COLOR = longPreferencesKey("sub_text_color")
        val SUB_BG_OPACITY = floatPreferencesKey("sub_bg_opacity")
        val SUB_BOTTOM_PADDING = floatPreferencesKey("sub_bottom_padding")
        val SUB_SYNC_DELAY = longPreferencesKey("sub_sync_delay")
        val VAULT_LOCK_TYPE = stringPreferencesKey("vault_lock_type")
        val VAULT_SECRET_HASH = stringPreferencesKey("vault_secret_hash")
        val VAULT_SECURITY_QUESTION = stringPreferencesKey("vault_security_question")
        val VAULT_SECURITY_ANSWER_HASH = stringPreferencesKey("vault_security_answer_hash")
        val VAULT_BIOMETRIC = booleanPreferencesKey("vault_biometric")
    }

    val preferencesFlow: Flow<PlayerPreferences> = context.msPrefsDataStore.data.map { prefs ->
        PlayerPreferences(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            defaultDecoder = runCatching {
                DecoderMode.valueOf(prefs[Keys.DEFAULT_DECODER] ?: DecoderMode.HW_PLUS.name)
            }.getOrDefault(DecoderMode.HW_PLUS),
            gestureBrightnessEnabled = prefs[Keys.GESTURE_BRIGHTNESS] ?: true,
            gestureVolumeEnabled = prefs[Keys.GESTURE_VOLUME] ?: true,
            gestureSeekEnabled = prefs[Keys.GESTURE_SEEK] ?: true,
            doubleTapSkipSeconds = prefs[Keys.DOUBLE_TAP_SKIP] ?: 10,
            autoResumePlayback = prefs[Keys.AUTO_RESUME] ?: true,
            highRefreshRatePreferred = prefs[Keys.HIGH_REFRESH_RATE] ?: true,
            subtitleConfig = SubtitleConfig(
                fontSizeSp = prefs[Keys.SUB_FONT_SIZE] ?: 18f,
                textColorArgb = prefs[Keys.SUB_TEXT_COLOR] ?: 0xFFFFFFFF,
                bgOpacity = prefs[Keys.SUB_BG_OPACITY] ?: 0.55f,
                bottomPaddingFraction = prefs[Keys.SUB_BOTTOM_PADDING] ?: 0.10f,
                syncDelayMs = prefs[Keys.SUB_SYNC_DELAY] ?: 0L
            ),
            vaultLockType = runCatching {
                VaultLockType.valueOf(prefs[Keys.VAULT_LOCK_TYPE] ?: VaultLockType.PIN.name)
            }.getOrDefault(VaultLockType.PIN),
            vaultSecretHash = prefs[Keys.VAULT_SECRET_HASH] ?: "",
            vaultSecurityQuestion = prefs[Keys.VAULT_SECURITY_QUESTION] ?: "What is your favorite film?",
            vaultSecurityAnswerHash = prefs[Keys.VAULT_SECURITY_ANSWER_HASH] ?: "",
            vaultBiometricEnabled = prefs[Keys.VAULT_BIOMETRIC] ?: true
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.msPrefsDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setDefaultDecoder(mode: DecoderMode) {
        context.msPrefsDataStore.edit { it[Keys.DEFAULT_DECODER] = mode.name }
    }

    suspend fun setGestureSettings(brightness: Boolean, volume: Boolean, seek: Boolean, skipSec: Int) {
        context.msPrefsDataStore.edit {
            it[Keys.GESTURE_BRIGHTNESS] = brightness
            it[Keys.GESTURE_VOLUME] = volume
            it[Keys.GESTURE_SEEK] = seek
            it[Keys.DOUBLE_TAP_SKIP] = skipSec
        }
    }

    suspend fun setAutoResume(enabled: Boolean) {
        context.msPrefsDataStore.edit { it[Keys.AUTO_RESUME] = enabled }
    }

    suspend fun setHighRefreshRate(enabled: Boolean) {
        context.msPrefsDataStore.edit { it[Keys.HIGH_REFRESH_RATE] = enabled }
    }

    suspend fun updateSubtitleConfig(config: SubtitleConfig) {
        context.msPrefsDataStore.edit {
            it[Keys.SUB_FONT_SIZE] = config.fontSizeSp
            it[Keys.SUB_TEXT_COLOR] = config.textColorArgb
            it[Keys.SUB_BG_OPACITY] = config.bgOpacity
            it[Keys.SUB_BOTTOM_PADDING] = config.bottomPaddingFraction
            it[Keys.SUB_SYNC_DELAY] = config.syncDelayMs
        }
    }

    suspend fun configureVaultLock(
        lockType: VaultLockType,
        rawSecret: String,
        securityQuestion: String,
        rawAnswer: String,
        biometricEnabled: Boolean
    ) {
        context.msPrefsDataStore.edit {
            it[Keys.VAULT_LOCK_TYPE] = lockType.name
            it[Keys.VAULT_SECRET_HASH] = sha256(rawSecret.trim())
            it[Keys.VAULT_SECURITY_QUESTION] = securityQuestion.trim()
            it[Keys.VAULT_SECURITY_ANSWER_HASH] = sha256(rawAnswer.trim().lowercase())
            it[Keys.VAULT_BIOMETRIC] = biometricEnabled
        }
    }

    suspend fun setVaultBiometric(enabled: Boolean) {
        context.msPrefsDataStore.edit { it[Keys.VAULT_BIOMETRIC] = enabled }
    }

    fun verifySecret(rawInput: String, storedHash: String): Boolean {
        if (storedHash.isEmpty()) return false
        return sha256(rawInput.trim()) == storedHash
    }

    fun verifySecurityAnswer(rawAnswer: String, storedHash: String): Boolean {
        if (storedHash.isEmpty()) return false
        return sha256(rawAnswer.trim().lowercase()) == storedHash
    }

    companion object {
        fun sha256(value: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
