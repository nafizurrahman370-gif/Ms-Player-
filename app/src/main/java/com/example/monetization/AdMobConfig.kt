package com.example.monetization

import android.content.Context
import android.os.Build
import com.example.BuildConfig

/**
 * Centralized Google AdMob configuration for MS Player 2.0.2.
 *
 * Separation of test and release configurations:
 * - Debug builds use official Google AdMob demo IDs (`TEST_MODE = true`).
 * - Release builds read real production IDs supplied via build environment / Gradle properties.
 * - Production IDs are NEVER invented; if omitted in a release build, ads stay safely disabled.
 * - Optional ad formats (Interstitial, Rewarded, App Open) remain disabled by default until
 *   explicitly configured, enabled, and reviewed.
 */
object AdMobConfig {

    /** Official Google AdMob Demo IDs (used strictly in debug / development builds). */
    const val OFFICIAL_DEMO_APP_ID: String = "ca-app-pub-3940256099942544~3347511713"
    const val OFFICIAL_DEMO_BANNER_ID: String = "ca-app-pub-3940256099942544/9214589741"
    const val OFFICIAL_DEMO_INTERSTITIAL_ID: String = "ca-app-pub-3940256099942544/1033173712"
    const val OFFICIAL_DEMO_REWARDED_ID: String = "ca-app-pub-3940256099942544/5224354917"
    const val OFFICIAL_DEMO_APP_OPEN_ID: String = "ca-app-pub-3940256099942544/9257395921"

    /** Build-injected AdMob configuration values. */
    val ADMOB_APP_ID: String = BuildConfig.ADMOB_APP_ID
    val ADMOB_BANNER_ID: String = BuildConfig.ADMOB_BANNER_ID
    val ADMOB_INTERSTITIAL_ID: String = BuildConfig.ADMOB_INTERSTITIAL_ID
    val ADMOB_REWARDED_ID: String = BuildConfig.ADMOB_REWARDED_ID
    val ADMOB_APP_OPEN_ID: String = BuildConfig.ADMOB_APP_OPEN_ID

    /** True in debug builds using official Google demo IDs; false in release builds. */
    val TEST_MODE: Boolean = BuildConfig.ADMOB_TEST_MODE

    /**
     * Master build-level ad switch.
     * In release builds this is automatically false unless real production App ID and at least one
     * production Ad Unit ID were provided at build time.
     */
    val ADS_ENABLED: Boolean = BuildConfig.ADMOB_ADS_ENABLED

    /** Adaptive banner placement switch (active on non-playback browsing tabs only). */
    const val BANNER_ADS_ENABLED: Boolean = true

    /**
     * Optional ad formats — DISABLED BY DEFAULT until real production IDs are provided,
     * placements are reviewed, and store compliance is confirmed.
     */
    const val INTERSTITIAL_ADS_ENABLED: Boolean = false
    const val REWARDED_ADS_ENABLED: Boolean = false
    const val APP_OPEN_ADS_ENABLED: Boolean = false

    const val FALLBACK_BANNER_WIDTH_DP: Int = 320
    const val FALLBACK_BANNER_HEIGHT_DP: Int = 50
    const val MAX_ADAPTIVE_BANNER_WIDTH_DP: Int = 728

    private val APP_ID_REGEX = Regex("^ca-app-pub-\\d{16}~\\d{10}$")
    private val AD_UNIT_ID_REGEX = Regex("^ca-app-pub-\\d{16}/\\d{10}$")
    private const val OFFICIAL_TEST_PUBLISHER_PREFIX = "ca-app-pub-3940256099942544"

    fun isValidAppId(id: String): Boolean = APP_ID_REGEX.matches(id.trim())

    fun isValidAdUnitId(id: String): Boolean = AD_UNIT_ID_REGEX.matches(id.trim())

    fun isOfficialGoogleTestId(id: String): Boolean = id.trim().startsWith(OFFICIAL_TEST_PUBLISHER_PREFIX)

    /**
     * Verifies that an ID is safe to serve in the current build mode:
     * - Debug (`TEST_MODE == true`): must be a valid official Google demo ID.
     * - Release (`TEST_MODE == false`): must be a valid non-test production ID.
     */
    fun isAllowedForCurrentBuild(
        appId: String = ADMOB_APP_ID,
        adUnitId: String,
        testMode: Boolean = TEST_MODE
    ): Boolean {
        if (!isValidAppId(appId) || !isValidAdUnitId(adUnitId)) return false
        return if (testMode) {
            isOfficialGoogleTestId(appId) && isOfficialGoogleTestId(adUnitId)
        } else {
            !isOfficialGoogleTestId(appId) && !isOfficialGoogleTestId(adUnitId)
        }
    }

    fun isProductionConfigured(
        appId: String = ADMOB_APP_ID,
        bannerId: String = ADMOB_BANNER_ID
    ): Boolean = isValidAppId(appId) &&
        !isOfficialGoogleTestId(appId) &&
        isValidAdUnitId(bannerId) &&
        !isOfficialGoogleTestId(bannerId)

    fun activeBannerAdUnitId(): String? {
        if (!ADS_ENABLED || !BANNER_ADS_ENABLED) return null
        return ADMOB_BANNER_ID.takeIf { isAllowedForCurrentBuild(ADMOB_APP_ID, it, TEST_MODE) }
    }

    fun activeInterstitialAdUnitId(): String? {
        if (!ADS_ENABLED || !INTERSTITIAL_ADS_ENABLED) return null
        return ADMOB_INTERSTITIAL_ID.takeIf { isAllowedForCurrentBuild(ADMOB_APP_ID, it, TEST_MODE) }
    }

    fun activeRewardedAdUnitId(): String? {
        if (!ADS_ENABLED || !REWARDED_ADS_ENABLED) return null
        return ADMOB_REWARDED_ID.takeIf { isAllowedForCurrentBuild(ADMOB_APP_ID, it, TEST_MODE) }
    }

    fun activeAppOpenAdUnitId(): String? {
        if (!ADS_ENABLED || !APP_OPEN_ADS_ENABLED) return null
        return ADMOB_APP_OPEN_ID.takeIf { isAllowedForCurrentBuild(ADMOB_APP_ID, it, TEST_MODE) }
    }

    fun hasAnyActiveAdUnit(): Boolean =
        activeBannerAdUnitId() != null ||
            activeInterstitialAdUnitId() != null ||
            activeRewardedAdUnitId() != null ||
            activeAppOpenAdUnitId() != null

    fun configurationStatusLabel(): String = when {
        TEST_MODE -> "Development Test Mode (Google Demo IDs)"
        isProductionConfigured() -> "Production AdMob Configured"
        else -> "Ads Paused (Awaiting Production AdMob IDs)"
    }

    /**
     * Detects virtual/emulator environments where Android Privacy Sandbox AdServices
     * (`MEASUREMENT_SERVICE`) may be unbound.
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

    fun hasGooglePlayServices(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo("com.google.android.gms", 0) != null
    }.getOrDefault(false)

    /**
     * Only allows live Google Mobile Ads SDK initialization when:
     * 1. Build-level ads are enabled and at least one valid unit ID matches the build mode,
     * 2. Not running on an emulator without Privacy Sandbox support, and
     * 3. Google Play Services is present on the device.
     */
    fun canInitializeMobileAdsSdk(context: Context): Boolean {
        if (!hasAnyActiveAdUnit() || isEmulator()) return false
        return hasGooglePlayServices(context)
    }
}
