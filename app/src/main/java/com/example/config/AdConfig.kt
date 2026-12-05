package com.example.config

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
}
