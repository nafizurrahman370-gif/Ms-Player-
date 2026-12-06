package com.example.config

import android.content.Context
import android.os.Build
import com.example.BuildConfig

/**
 * Store-compliant Google AdMob configuration for MS Player.
 * - Debug builds use Google's official test Banner Ad Unit ID.
 * - Release builds hide ad banners completely unless PRODUCTION_BANNER_AD_UNIT_ID
 *   is populated, preventing "Test Mode" placeholders from appearing in store submissions
 *   (PhonePe Indus Appstore / Google Play).
 */
object AdConfig {
    const val ENABLE_ADMOB_BANNERS: Boolean = true

    /** Official Google AdMob Test App ID (declared in AndroidManifest.xml). */
    const val TEST_APP_ID: String = "ca-app-pub-3940256099942544~3347511713"

    /** Official Google AdMob Test Banner Ad Unit ID (320x50, used in DEBUG builds only). */
    const val TEST_BANNER_AD_UNIT_ID: String = "ca-app-pub-3940256099942544/6300978111"

    /**
     * Paste your production AdMob Banner Ad Unit ID here (e.g. "ca-app-pub-XXXXXXXXXXXXXXXX/YYYYYYYYYY")
     * AND replace the APPLICATION_ID in AndroidManifest.xml before enabling live ads in store releases.
     * Leave blank for a clean, ad-free release build.
     */
    const val PRODUCTION_BANNER_AD_UNIT_ID: String = ""

    const val BANNER_WIDTH_DP: Int = 320
    const val BANNER_HEIGHT_DP: Int = 50

    fun activeBannerAdUnitId(): String? {
        if (!ENABLE_ADMOB_BANNERS) return null
        return if (BuildConfig.DEBUG) {
            TEST_BANNER_AD_UNIT_ID
        } else {
            PRODUCTION_BANNER_AD_UNIT_ID.takeIf { it.isNotBlank() }
        }
    }

    fun isBannerSlotEnabled(): Boolean = activeBannerAdUnitId() != null

    /**
     * Detects virtual/emulator environments (Cuttlefish, Goldfish, Ranchu, generic SDK images)
     * where Android Privacy Sandbox AdServices (MEASUREMENT_SERVICE) is disabled or unbound.
     */
    fun isEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase()
        val model = Build.MODEL.lowercase()
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        val device = Build.DEVICE.lowercase()
        val product = Build.PRODUCT.lowercase()
        val hardware = Build.HARDWARE.lowercase()
        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            fingerprint.contains("emulator") ||
            model.contains("google_sdk") ||
            model.contains("emulator") ||
            model.contains("android sdk built for") ||
            model.contains("cuttlefish") ||
            manufacturer.contains("genymotion") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            hardware.contains("cutf") ||
            product.contains("sdk") ||
            product.contains("emulator") ||
            product.contains("simulator") ||
            product.contains("cuttlefish") ||
            (brand.startsWith("generic") && device.startsWith("generic"))
    }

    /**
     * Only initializes the Google Mobile Ads SDK when a valid ad unit is active for this build
     * and the device is a physical Android device with Google Play Services installed.
     */
    fun shouldInitializeAdMobSdk(context: Context): Boolean {
        if (!isBannerSlotEnabled() || isEmulator()) return false
        return runCatching {
            context.packageManager.getPackageInfo("com.google.android.gms", 0) != null
        }.getOrDefault(false)
    }
}
