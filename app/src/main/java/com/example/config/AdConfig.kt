package com.example.config

import android.content.Context
import android.os.Build

/**
 * Compliant Google AdMob configuration for MS Player 2.0.
 * Uses official Google test App ID and Banner Ad Unit IDs.
 * Replace TEST_BANNER_AD_UNIT_ID with your production AdMob Banner Unit ID
 * only when publishing a signed release build.
 */
object AdConfig {
    const val ENABLE_ADMOB_BANNERS: Boolean = true

    /** Official Google AdMob Test App ID (declared in AndroidManifest.xml). */
    const val TEST_APP_ID: String = "ca-app-pub-3940256099942544~3347511713"

    /** Official Google AdMob Test Banner Ad Unit ID (320x50). */
    const val TEST_BANNER_AD_UNIT_ID: String = "ca-app-pub-3940256099942544/6300978111"

    const val BANNER_WIDTH_DP: Int = 320
    const val BANNER_HEIGHT_DP: Int = 50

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
     * Only initializes the Google Mobile Ads SDK on real Android devices where Play Services
     * and AdServices bindings are available, preventing onNullBinding MEASUREMENT_SERVICE errors
     * on emulators while keeping the clean banner slot UI active everywhere.
     */
    fun shouldInitializeAdMobSdk(context: Context): Boolean {
        if (!ENABLE_ADMOB_BANNERS || isEmulator()) return false
        return runCatching {
            context.packageManager.getPackageInfo("com.google.android.gms", 0) != null
        }.getOrDefault(false)
    }
}
