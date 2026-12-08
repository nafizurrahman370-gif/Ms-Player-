package com.example.data.local

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccentPalette
import com.example.data.model.AppFontStyle
import com.example.data.model.DecoderMode
import com.example.data.model.OrientationPreference
import com.example.data.model.PlayerPreferences
import com.example.data.model.SubtitleConfig
import com.example.data.model.VaultLockType
import com.msplayer.shared.SharedThemeResolver
import com.msplayer.shared.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.msPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "ms_player_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val APP_FONT_STYLE = stringPreferencesKey("app_font_style")
        val VIDEO_GRID_VIEW = booleanPreferencesKey("video_grid_view")
        val SHOW_THUMBNAILS = booleanPreferencesKey("show_thumbnails")
        val DEFAULT_DECODER = stringPreferencesKey("default_decoder")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val ORIENTATION_PREF = stringPreferencesKey("orientation_pref")
        val GESTURE_BRIGHTNESS = booleanPreferencesKey("gesture_brightness")
        val GESTURE_VOLUME = booleanPreferencesKey("gesture_volume")
        val GESTURE_SEEK = booleanPreferencesKey("gesture_seek")
        val DOUBLE_TAP_SKIP = intPreferencesKey("double_tap_skip")
        val AUTO_RESUME = booleanPreferencesKey("auto_resume")
        val HIGH_REFRESH_RATE = booleanPreferencesKey("high_refresh_rate")
        val BACKGROUND_PLAYBACK = booleanPreferencesKey("background_playback")
        val AUDIO_FOCUS = booleanPreferencesKey("audio_focus")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val AD_CONSENT_ACCEPTED = booleanPreferencesKey("ad_consent_accepted")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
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
        val resolvedMode = SharedThemeResolver.parseThemeMode(
            raw = prefs[Keys.THEME_MODE],
            legacyDarkTheme = prefs[Keys.DARK_THEME]
        )
        PlayerPreferences(
            themeMode = resolvedMode,
            darkTheme = resolvedMode != ThemeMode.LIGHT,
            accentPalette = runCatching {
                AccentPalette.valueOf(prefs[Keys.ACCENT_PALETTE] ?: AccentPalette.CYAN.name)
            }.getOrDefault(AccentPalette.CYAN),
            appFontStyle = runCatching {
                AppFontStyle.valueOf(prefs[Keys.APP_FONT_STYLE] ?: AppFontStyle.POPPINS.name)
            }.getOrDefault(AppFontStyle.POPPINS),
            videoGridView = prefs[Keys.VIDEO_GRID_VIEW] ?: false,
            showThumbnails = prefs[Keys.SHOW_THUMBNAILS] ?: true,
            defaultDecoder = runCatching {
                DecoderMode.valueOf(prefs[Keys.DEFAULT_DECODER] ?: DecoderMode.HW_PLUS.name)
            }.getOrDefault(DecoderMode.HW_PLUS),
            defaultPlaybackSpeed = (prefs[Keys.DEFAULT_SPEED] ?: 1.0f).coerceIn(0.25f, 4.0f),
            orientationPreference = runCatching {
                OrientationPreference.valueOf(prefs[Keys.ORIENTATION_PREF] ?: OrientationPreference.AUTO.name)
            }.getOrDefault(OrientationPreference.AUTO),
            gestureBrightnessEnabled = prefs[Keys.GESTURE_BRIGHTNESS] ?: true,
            gestureVolumeEnabled = prefs[Keys.GESTURE_VOLUME] ?: true,
            gestureSeekEnabled = prefs[Keys.GESTURE_SEEK] ?: true,
            doubleTapSkipSeconds = prefs[Keys.DOUBLE_TAP_SKIP] ?: 10,
            autoResumePlayback = prefs[Keys.AUTO_RESUME] ?: true,
            highRefreshRatePreferred = prefs[Keys.HIGH_REFRESH_RATE] ?: true,
            backgroundPlaybackEnabled = prefs[Keys.BACKGROUND_PLAYBACK] ?: true,
            audioFocusEnabled = prefs[Keys.AUDIO_FOCUS] ?: true,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            adConsentAccepted = prefs[Keys.AD_CONSENT_ACCEPTED] ?: true,
            excludedFolders = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet(),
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

    suspend fun setThemeMode(mode: ThemeMode) {
        context.msPrefsDataStore.edit {
            it[Keys.THEME_MODE] = mode.name
            if (mode != ThemeMode.SYSTEM) {
                it[Keys.DARK_THEME] = (mode == ThemeMode.DARK)
            }
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        setThemeMode(if (enabled) ThemeMode.DARK else ThemeMode.LIGHT)
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.msPrefsDataStore.edit { it[Keys.ACCENT_PALETTE] = palette.name }
    }

    suspend fun setAppFontStyle(style: AppFontStyle) {
        context.msPrefsDataStore.edit { it[Keys.APP_FONT_STYLE] = style.name }
    }

    suspend fun setVideoGridView(grid: Boolean) {
        context.msPrefsDataStore.edit { it[Keys.VIDEO_GRID_VIEW] = grid }
    }

    suspend fun setShowThumbnails(show: Boolean) {
        context.msPrefsDataStore.edit { it[Keys.SHOW_THUMBNAILS] = show }
    }

    suspend fun setDefaultDecoder(mode: DecoderMode) {
        context.msPrefsDataStore.edit { it[Keys.DEFAULT_DECODER] = mode.name }
    }

    suspend fun setDefaultPlaybackSpeed(speed: Float) {
        context.msPrefsDataStore.edit { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.25f, 4.0f) }
    }

    suspend fun setOrientationPreference(pref: OrientationPreference) {
        context.msPrefsDataStore.edit { it[Keys.ORIENTATION_PREF] = pref.name }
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

    suspend fun setBackgroundPlayback(enabled: Boolean) {
        context.msPrefsDataStore.edit { it[Keys.BACKGROUND_PLAYBACK] = enabled }
    }

    suspend fun setAudioFocus(enabled: Boolean) {
        context.msPrefsDataStore.edit { it[Keys.AUDIO_FOCUS] = enabled }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.msPrefsDataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setAdConsent(accepted: Boolean) {
        context.msPrefsDataStore.edit { it[Keys.AD_CONSENT_ACCEPTED] = accepted }
    }

    suspend fun toggleExcludedFolder(folderName: String) {
        context.msPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet()
            prefs[Keys.EXCLUDED_FOLDERS] = if (folderName in current) current - folderName else current + folderName
        }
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
            it[Keys.VAULT_SECRET_HASH] = hashPbkdf2(rawSecret.trim())
            it[Keys.VAULT_SECURITY_QUESTION] = securityQuestion.trim()
            if (rawAnswer.isNotBlank()) {
                it[Keys.VAULT_SECURITY_ANSWER_HASH] = hashPbkdf2(rawAnswer.trim().lowercase())
            }
            it[Keys.VAULT_BIOMETRIC] = biometricEnabled
        }
    }

    suspend fun setVaultBiometric(enabled: Boolean) {
        context.msPrefsDataStore.edit { it[Keys.VAULT_BIOMETRIC] = enabled }
    }

    fun verifySecret(rawInput: String, storedHash: String): Boolean = verifyHash(rawInput.trim(), storedHash)

    fun verifySecurityAnswer(rawAnswer: String, storedHash: String): Boolean =
        verifyHash(rawAnswer.trim().lowercase(), storedHash)

    companion object {
        private const val PBKDF2_PREFIX = "pbkdf2:"
        private const val ITERATIONS = 12000

        /**
         * Salted PBKDF2-HMAC-SHA256 credential hash (never stores plaintext PINs or passwords).
         */
        fun hashPbkdf2(value: String): String {
            val salt = ByteArray(16)
            SecureRandom().nextBytes(salt)
            val derived = derivePbkdf2(value, salt, ITERATIONS)
            val saltHex = salt.toHexString()
            val hashHex = derived.toHexString()
            return "$PBKDF2_PREFIX$ITERATIONS:$saltHex:$hashHex"
        }

        /**
         * Supports both MS Player 2.0 salted PBKDF2 hashes and backward-compatible v1.0.1 SHA-256 hashes.
         */
        fun verifyHash(raw: String, storedHash: String): Boolean {
            if (storedHash.isBlank()) return false
            if (storedHash.startsWith(PBKDF2_PREFIX)) {
                val parts = storedHash.removePrefix(PBKDF2_PREFIX).split(":")
                if (parts.size != 3) return false
                val iterations = parts[0].toIntOrNull() ?: return false
                val salt = decodeHexOrBase64(parts[1]) ?: return false
                val expected = decodeHexOrBase64(parts[2]) ?: return false
                val actual = derivePbkdf2(raw, salt, iterations)
                return MessageDigest.isEqual(actual, expected)
            }
            // Legacy v1.0.1 SHA-256 verification for seamless upgrade
            val legacyDigest = sha256(raw).toByteArray(Charsets.UTF_8)
            val expectedBytes = storedHash.toByteArray(Charsets.UTF_8)
            return MessageDigest.isEqual(legacyDigest, expectedBytes)
        }

        private fun derivePbkdf2(value: String, salt: ByteArray, iterations: Int): ByteArray {
            val spec = PBEKeySpec(value.toCharArray(), salt, iterations, 256)
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        }

        private fun ByteArray.toHexString(): String = joinToString("") { "%02x".format(it) }

        private fun decodeHexOrBase64(input: String): ByteArray? {
            if (input.length % 2 == 0 && input.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                return ByteArray(input.length / 2) { i ->
                    input.substring(i * 2, i * 2 + 2).toInt(16).toByte()
                }
            }
            return runCatching { Base64.decode(input, Base64.NO_WRAP) }.getOrNull()
        }

        fun sha256(value: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            return digest.toHexString()
        }
    }
}
