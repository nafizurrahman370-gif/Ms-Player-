package com.example.config

import android.content.Context
import com.example.monetization.AdMobConfig

/**
 * Backward-compatible facade delegating to the centralized [AdMobConfig] in
 * `com.example.monetization`.
 */
object AdConfig {
    val ENABLE_ADMOB_BANNERS: Boolean get() = AdMobConfig.ADS_ENABLED && AdMobConfig.BANNER_ADS_ENABLED
    const val TEST_APP_ID: String = AdMobConfig.OFFICIAL_DEMO_APP_ID
    const val TEST_BANNER_AD_UNIT_ID: String = AdMobConfig.OFFICIAL_DEMO_BANNER_ID
    val PRODUCTION_BANNER_AD_UNIT_ID: String get() = if (AdMobConfig.TEST_MODE) "" else AdMobConfig.ADMOB_BANNER_ID
    const val BANNER_WIDTH_DP: Int = AdMobConfig.FALLBACK_BANNER_WIDTH_DP
    const val BANNER_HEIGHT_DP: Int = AdMobConfig.FALLBACK_BANNER_HEIGHT_DP

    fun activeBannerAdUnitId(): String? = AdMobConfig.activeBannerAdUnitId()

    fun isBannerSlotEnabled(): Boolean = activeBannerAdUnitId() != null

    fun isEmulator(): Boolean = AdMobConfig.isEmulator()

    fun shouldInitializeAdMobSdk(context: Context): Boolean = AdMobConfig.canInitializeMobileAdsSdk(context)
}
