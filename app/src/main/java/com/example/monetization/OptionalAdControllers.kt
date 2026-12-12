package com.example.monetization

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Reusable Interstitial Ad controller.
 * Disabled by default (`AdMobConfig.INTERSTITIAL_ADS_ENABLED == false`).
 * Enforces cooldown throttling, prevents duplicate loads, and NEVER displays during
 * active video or audio playback.
 */
class InterstitialAdController(
    private val appContext: Context,
    private val monetizationManager: MonetizationManager
) {
    private var loadedAd: InterstitialAd? = null
    private val isLoading = AtomicBoolean(false)
    private var lastShownEpochMs: Long = 0L

    fun preloadIfEligible(userAdsEnabled: Boolean, isAnyMediaPlaybackActive: Boolean) {
        val adUnitId = AdMobConfig.activeInterstitialAdUnitId() ?: return
        val allowed = AdDisplayPolicy.canShowFullScreenAd(
            formatFlagEnabled = AdMobConfig.INTERSTITIAL_ADS_ENABLED,
            hasActiveUnitId = true,
            userAdsEnabled = userAdsEnabled,
            isPremiumAdFree = monetizationManager.entitlementState.value.isAdFree,
            canRequestConsentAds = monetizationManager.consentState.value.canRequestAds,
            isAnyMediaPlaybackActive = isAnyMediaPlaybackActive
        )
        if (!allowed || loadedAd != null || !AdMobConfig.canInitializeMobileAdsSdk(appContext)) return
        if (!isLoading.compareAndSet(false, true)) return

        monetizationManager.initializeMobileAdsIfNeeded()
        InterstitialAd.load(
            appContext,
            adUnitId,
            monetizationManager.buildAdRequest(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    loadedAd = ad
                    isLoading.set(false)
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    loadedAd = null
                    isLoading.set(false)
                }
            }
        )
    }

    /**
     * Shows a preloaded interstitial strictly at a natural non-playback transition
     * (never during playback or critical user actions).
     */
    fun showAtSafeTransitionIfReady(
        activity: Activity,
        userAdsEnabled: Boolean,
        isAnyMediaPlaybackActive: Boolean,
        onComplete: () -> Unit
    ) {
        val now = System.currentTimeMillis()
        val cooldownElapsed = (now - lastShownEpochMs) >= MIN_INTERSTITIAL_INTERVAL_MS
        val allowed = AdDisplayPolicy.canShowFullScreenAd(
            formatFlagEnabled = AdMobConfig.INTERSTITIAL_ADS_ENABLED,
            hasActiveUnitId = AdMobConfig.activeInterstitialAdUnitId() != null,
            userAdsEnabled = userAdsEnabled,
            isPremiumAdFree = monetizationManager.entitlementState.value.isAdFree,
            canRequestConsentAds = monetizationManager.consentState.value.canRequestAds,
            isAnyMediaPlaybackActive = isAnyMediaPlaybackActive
        )
        val ad = loadedAd
        if (!allowed || !cooldownElapsed || ad == null || activity.isFinishing || activity.isDestroyed) {
            onComplete()
            return
        }

        loadedAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                lastShownEpochMs = System.currentTimeMillis()
                onComplete()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                onComplete()
            }
        }
        ad.show(activity)
    }

    fun clear() {
        loadedAd = null
        isLoading.set(false)
    }

    companion object {
        const val MIN_INTERSTITIAL_INTERVAL_MS: Long = 180_000L
    }
}

/**
 * Genuine, clearly disclosed user benefits available via optional opt-in Rewarded Ads.
 */
enum class RewardedBenefit(val title: String, val disclosure: String) {
    TEMPORARY_AD_FREE_BROWSING(
        title = "30-Minute Ad-Free Browsing",
        disclosure = "Watch one optional sponsored video to hide browsing banners for 30 minutes."
    )
}

/**
 * Reusable Rewarded Ad controller.
 * Disabled by default (`AdMobConfig.REWARDED_ADS_ENABLED == false`).
 * Only invoked by explicit user opt-in after disclosing the exact [RewardedBenefit].
 */
class RewardedAdController(
    private val appContext: Context,
    private val monetizationManager: MonetizationManager
) {
    private var loadedAd: RewardedAd? = null
    private val isLoading = AtomicBoolean(false)

    fun preloadIfEligible(userAdsEnabled: Boolean) {
        val adUnitId = AdMobConfig.activeRewardedAdUnitId() ?: return
        val allowed = AdDisplayPolicy.canShowFullScreenAd(
            formatFlagEnabled = AdMobConfig.REWARDED_ADS_ENABLED,
            hasActiveUnitId = true,
            userAdsEnabled = userAdsEnabled,
            isPremiumAdFree = monetizationManager.entitlementState.value.isAdFree,
            canRequestConsentAds = monetizationManager.consentState.value.canRequestAds,
            isAnyMediaPlaybackActive = false
        )
        if (!allowed || loadedAd != null || !AdMobConfig.canInitializeMobileAdsSdk(appContext)) return
        if (!isLoading.compareAndSet(false, true)) return

        monetizationManager.initializeMobileAdsIfNeeded()
        RewardedAd.load(
            appContext,
            adUnitId,
            monetizationManager.buildAdRequest(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    loadedAd = ad
                    isLoading.set(false)
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    loadedAd = null
                    isLoading.set(false)
                }
            }
        )
    }

    fun showForDisclosedBenefit(
        activity: Activity,
        benefit: RewardedBenefit,
        userAdsEnabled: Boolean,
        isAnyMediaPlaybackActive: Boolean,
        onRewardEarned: (RewardedBenefit) -> Unit,
        onUnavailable: () -> Unit
    ) {
        val allowed = AdDisplayPolicy.canShowFullScreenAd(
            formatFlagEnabled = AdMobConfig.REWARDED_ADS_ENABLED,
            hasActiveUnitId = AdMobConfig.activeRewardedAdUnitId() != null,
            userAdsEnabled = userAdsEnabled,
            isPremiumAdFree = monetizationManager.entitlementState.value.isAdFree,
            canRequestConsentAds = monetizationManager.consentState.value.canRequestAds,
            isAnyMediaPlaybackActive = isAnyMediaPlaybackActive
        )
        val ad = loadedAd
        if (!allowed || ad == null || activity.isFinishing || activity.isDestroyed) {
            onUnavailable()
            return
        }

        loadedAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                onUnavailable()
            }
        }
        ad.show(activity) {
            onRewardEarned(benefit)
        }
    }

    fun clear() {
        loadedAd = null
        isLoading.set(false)
    }
}

/**
 * Reusable App-Open Ad controller.
 * Disabled by default (`AdMobConfig.APP_OPEN_ADS_ENABLED == false`).
 * Enforces the 4-hour AdMob freshness window and NEVER interrupts active video, PiP, or
 * background audio playback.
 */
class AppOpenAdController(
    private val appContext: Context,
    private val monetizationManager: MonetizationManager
) {
    private var loadedAd: AppOpenAd? = null
    private var loadedAtEpochMs: Long = 0L
    private val isLoading = AtomicBoolean(false)
    private val isShowing = AtomicBoolean(false)

    private fun isAdFresh(): Boolean =
        loadedAd != null && (System.currentTimeMillis() - loadedAtEpochMs) < AD_FRESHNESS_MS

    fun preloadIfEligible(userAdsEnabled: Boolean, isAnyMediaPlaybackActive: Boolean) {
        val adUnitId = AdMobConfig.activeAppOpenAdUnitId() ?: return
        val allowed = AdDisplayPolicy.canShowFullScreenAd(
            formatFlagEnabled = AdMobConfig.APP_OPEN_ADS_ENABLED,
            hasActiveUnitId = true,
            userAdsEnabled = userAdsEnabled,
            isPremiumAdFree = monetizationManager.entitlementState.value.isAdFree,
            canRequestConsentAds = monetizationManager.consentState.value.canRequestAds,
            isAnyMediaPlaybackActive = isAnyMediaPlaybackActive
        )
        if (!allowed || isAdFresh() || !AdMobConfig.canInitializeMobileAdsSdk(appContext)) return
        if (!isLoading.compareAndSet(false, true)) return

        monetizationManager.initializeMobileAdsIfNeeded()
        AppOpenAd.load(
            appContext,
            adUnitId,
            monetizationManager.buildAdRequest(),
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    loadedAd = ad
                    loadedAtEpochMs = System.currentTimeMillis()
                    isLoading.set(false)
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    loadedAd = null
                    isLoading.set(false)
                }
            }
        )
    }

    fun showIfAvailable(
        activity: Activity,
        userAdsEnabled: Boolean,
        isAnyMediaPlaybackActive: Boolean,
        onComplete: () -> Unit = {}
    ) {
        val allowed = AdDisplayPolicy.canShowFullScreenAd(
            formatFlagEnabled = AdMobConfig.APP_OPEN_ADS_ENABLED,
            hasActiveUnitId = AdMobConfig.activeAppOpenAdUnitId() != null,
            userAdsEnabled = userAdsEnabled,
            isPremiumAdFree = monetizationManager.entitlementState.value.isAdFree,
            canRequestConsentAds = monetizationManager.consentState.value.canRequestAds,
            isAnyMediaPlaybackActive = isAnyMediaPlaybackActive
        )
        val ad = loadedAd
        if (!allowed || !isAdFresh() || ad == null || isShowing.get() ||
            activity.isFinishing || activity.isDestroyed
        ) {
            onComplete()
            return
        }

        loadedAd = null
        isShowing.set(true)
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                isShowing.set(false)
                onComplete()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                isShowing.set(false)
                onComplete()
            }
        }
        ad.show(activity)
    }

    fun clear() {
        loadedAd = null
        isLoading.set(false)
        isShowing.set(false)
    }

    companion object {
        private const val AD_FRESHNESS_MS: Long = 4L * 60L * 60L * 1000L
    }
}
