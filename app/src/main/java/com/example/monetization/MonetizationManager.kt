package com.example.monetization

import android.app.Activity
import android.content.Context
import android.os.Bundle
import com.google.ads.mediation.admob.AdMobAdapter
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pure policy evaluation used by banners and optional ad formats to decide whether
 * an ad request or impression is allowed in the current state.
 */
object AdDisplayPolicy {
    fun canShowBrowsingAd(
        buildAdsEnabled: Boolean,
        hasActiveUnitId: Boolean,
        userAdsEnabled: Boolean,
        isPremiumAdFree: Boolean,
        canRequestConsentAds: Boolean,
        isVideoPlaybackOpen: Boolean,
        isAudioOverlayObstructing: Boolean = false
    ): Boolean {
        if (!buildAdsEnabled || !hasActiveUnitId) return false
        if (!userAdsEnabled) return false
        if (isPremiumAdFree) return false
        if (!canRequestConsentAds) return false
        if (isVideoPlaybackOpen || isAudioOverlayObstructing) return false
        return true
    }

    fun canShowFullScreenAd(
        formatFlagEnabled: Boolean,
        hasActiveUnitId: Boolean,
        userAdsEnabled: Boolean,
        isPremiumAdFree: Boolean,
        canRequestConsentAds: Boolean,
        isAnyMediaPlaybackActive: Boolean
    ): Boolean {
        if (!formatFlagEnabled || !hasActiveUnitId) return false
        if (!userAdsEnabled) return false
        if (isPremiumAdFree) return false
        if (!canRequestConsentAds) return false
        if (isAnyMediaPlaybackActive) return false
        return true
    }
}

/**
 * Central monetization coordinator for MS Player 2.0.2.
 *
 * Coordinates:
 * - Google UMP consent gathering & Privacy Options
 * - Single-initialization guard for Google Mobile Ads SDK
 * - Non-Personalized Ad (NPA) request parameters when consent disallows personalization
 * - AdMob Mediation partner registry
 * - Premium Entitlement checks
 * - Reusable optional format controllers (Interstitial, Rewarded, App-Open — disabled by default)
 */
class MonetizationManager(
    private val appContext: Context,
    val entitlementProvider: PremiumEntitlementProvider = StandardFreeEntitlementProvider(),
    val mediationRegistry: AdMediationRegistry = AdMediationRegistry()
) {
    val consentManager: ConsentManager = ConsentManager(appContext)
    val consentState: StateFlow<ConsentUiState> = consentManager.consentState
    val entitlementState: StateFlow<PremiumEntitlementState> = entitlementProvider.entitlementState

    val interstitialController: InterstitialAdController = InterstitialAdController(appContext, this)
    val rewardedController: RewardedAdController = RewardedAdController(appContext, this)
    val appOpenController: AppOpenAdController = AppOpenAdController(appContext, this)

    private val isMobileAdsInitialized = AtomicBoolean(false)

    /**
     * Called on each MainActivity launch.
     * Refreshes UMP consent information first and only initializes MobileAds once
     * `canRequestAds()` is true and user/premium settings permit ads.
     */
    fun onAppLaunch(
        activity: Activity,
        userAdsEnabled: Boolean
    ) {
        consentManager.gatherConsent(activity) { canRequest ->
            if (canRequest && userAdsEnabled && !entitlementState.value.isAdFree) {
                initializeMobileAdsIfNeeded()
            }
        }
    }

    /**
     * Idempotent, thread-safe Google Mobile Ads SDK initializer.
     * Prevents duplicate SDK initialization calls across configuration changes or tab switches.
     */
    fun initializeMobileAdsIfNeeded() {
        if (!AdMobConfig.canInitializeMobileAdsSdk(appContext)) return
        if (!consentState.value.canRequestAds) return
        if (entitlementState.value.isAdFree) return
        if (!isMobileAdsInitialized.compareAndSet(false, true)) return

        runCatching {
            MobileAds.initialize(appContext) { initStatus ->
                mediationRegistry.onMobileAdsInitialized(initStatus)
            }
        }.onFailure {
            isMobileAdsInitialized.set(false)
        }
    }

    /**
     * Builds an AdRequest that automatically enforces Non-Personalized Ads (`npa = "1"`)
     * whenever UMP consent does not explicitly allow personalized ads.
     */
    fun buildAdRequest(): AdRequest {
        val builder = AdRequest.Builder()
        if (!consentState.value.personalizedAdsAllowed) {
            val extras = Bundle().apply {
                putString("npa", "1")
            }
            builder.addNetworkExtrasBundle(AdMobAdapter::class.java, extras)
        }
        return builder.build()
    }

    fun isSdkInitialized(): Boolean = isMobileAdsInitialized.get()

    fun release() {
        interstitialController.clear()
        rewardedController.clear()
        appOpenController.clear()
    }
}
