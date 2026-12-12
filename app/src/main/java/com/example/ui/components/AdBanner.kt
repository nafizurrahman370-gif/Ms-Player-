package com.example.ui.components

import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monetization.AdDisplayPolicy
import com.example.monetization.AdMobConfig
import com.example.monetization.ConsentUiState
import com.example.monetization.MonetizationManager
import com.example.monetization.PremiumEntitlementState
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

/**
 * Provides the active [MonetizationManager] to browsing-tab banner slots without threading
 * boilerplate through every composable signature.
 */
val LocalMonetizationManager = staticCompositionLocalOf<MonetizationManager?> { null }

/**
 * Tracks whether active video playback or an obstructing playback surface is open so banners
 * never overlap playback or interrupt media sessions.
 */
val LocalPlaybackBlocksBanners = staticCompositionLocalOf { false }

/**
 * Policy-compliant Anchored Adaptive Banner slot for MS Player 2.0.2.
 *
 * Safeguards:
 * - Strictly for non-playback browsing screens (Home, Videos, Music, Files).
 * - Never renders over full-screen video playback, audio playback overlays, or navigation chrome.
 * - Verifies UMP `canRequestAds()`, user Settings -> Privacy toggle, and Premium ad-free status.
 * - Uses anchored adaptive banner dimensions via `BoxWithConstraints` with safe vertical padding
 *   and a subtle "Sponsored" label to prevent accidental clicks.
 * - Single-flight request per `(adUnitId, adWidthDp, personalizedAdsAllowed)` prevents duplicates.
 * - Lifecycle-aware (`pause` / `resume` / `destroy`) and collapses cleanly on ad load failures.
 */
@Composable
fun AdBanner(
    consentAccepted: Boolean = true,
    placementTag: String = "banner",
    modifier: Modifier = Modifier
) {
    val monetizationManager = LocalMonetizationManager.current
    val playbackBlocksBanners = LocalPlaybackBlocksBanners.current

    val consentState by (
        monetizationManager?.consentState?.collectAsStateWithLifecycle()
            ?: remember { mutableStateOf(ConsentUiState()) }
    )
    val entitlementState by (
        monetizationManager?.entitlementState?.collectAsStateWithLifecycle()
            ?: remember { mutableStateOf(PremiumEntitlementState()) }
    )

    val activeUnitId = AdMobConfig.activeBannerAdUnitId()
    val context = LocalContext.current
    val canLoadLiveSdk = remember(context) { AdMobConfig.canInitializeMobileAdsSdk(context) }

    val allowLiveRequest = AdDisplayPolicy.canShowBrowsingAd(
        buildAdsEnabled = AdMobConfig.ADS_ENABLED && AdMobConfig.BANNER_ADS_ENABLED,
        hasActiveUnitId = activeUnitId != null,
        userAdsEnabled = consentAccepted,
        isPremiumAdFree = entitlementState.isAdFree,
        canRequestConsentAds = consentState.canRequestAds,
        isVideoPlaybackOpen = playbackBlocksBanners
    )

    // In release builds: collapse to 0dp whenever ads are disabled, premium is active,
    // playback is active, production IDs are absent, or UMP does not allow requests.
    val showDevTestPlaceholderOnly = AdMobConfig.TEST_MODE &&
        consentAccepted &&
        !entitlementState.isAdFree &&
        !playbackBlocksBanners &&
        activeUnitId != null &&
        !canLoadLiveSdk

    if (!allowLiveRequest && !showDevTestPlaceholderOnly) {
        Spacer(modifier = Modifier.height(0.dp))
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("ad_banner_$placementTag")
    ) {
        val availableWidthDp = (maxWidth.value.toInt() - 32)
            .coerceIn(AdMobConfig.FALLBACK_BANNER_WIDTH_DP, AdMobConfig.MAX_ADAPTIVE_BANNER_WIDTH_DP)

        val adaptiveSize = remember(context, availableWidthDp) {
            runCatching {
                AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, availableWidthDp)
            }.getOrDefault(AdSize.BANNER)
        }
        val slotWidthDp = adaptiveSize.width.takeIf { it > 0 } ?: AdMobConfig.FALLBACK_BANNER_WIDTH_DP
        val slotHeightDp = adaptiveSize.height.takeIf { it > 0 } ?: AdMobConfig.FALLBACK_BANNER_HEIGHT_DP

        var adLoaded by remember(placementTag, activeUnitId, slotWidthDp) { mutableStateOf(false) }
        var adFailed by remember(placementTag, activeUnitId, slotWidthDp) { mutableStateOf(false) }

        val adView = remember(
            context,
            placementTag,
            activeUnitId,
            slotWidthDp,
            allowLiveRequest,
            canLoadLiveSdk,
            consentState.personalizedAdsAllowed
        ) {
            if (!allowLiveRequest || !canLoadLiveSdk || activeUnitId == null || monetizationManager == null) {
                null
            } else {
                monetizationManager.initializeMobileAdsIfNeeded()
                runCatching {
                    AdView(context).apply {
                        setAdSize(adaptiveSize)
                        adUnitId = activeUnitId
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                        adListener = object : AdListener() {
                            override fun onAdLoaded() {
                                adLoaded = true
                                adFailed = false
                            }

                            override fun onAdFailedToLoad(error: LoadAdError) {
                                adLoaded = false
                                adFailed = true
                            }
                        }
                        // Single-flight request guarded by remember keys (prevents duplicate requests)
                        loadAd(monetizationManager.buildAdRequest())
                    }
                }.getOrNull()
            }
        }

        DisposableEffect(lifecycleOwner, adView) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> runCatching { adView?.resume() }
                    Lifecycle.Event.ON_PAUSE -> runCatching { adView?.pause() }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                runCatching { adView?.destroy() }
            }
        }

        // Collapse failed banners gracefully in production so there is never an empty broken frame
        if (adFailed && !AdMobConfig.TEST_MODE) {
            Spacer(modifier = Modifier.height(0.dp))
            return@BoxWithConstraints
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = slotWidthDp.dp)
        ) {
            Text(
                text = if (AdMobConfig.TEST_MODE) "Sponsored • Test Mode" else "Sponsored",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.padding(bottom = 4.dp)
            )

            LiquidGlassCard(
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .width(slotWidthDp.dp)
                    .height(slotHeightDp.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(slotWidthDp.dp)
                        .height(slotHeightDp.dp)
                ) {
                    if (adView != null && !adFailed) {
                        AndroidView(
                            factory = { adView },
                            modifier = Modifier
                                .width(slotWidthDp.dp)
                                .height(slotHeightDp.dp)
                        )
                    }
                    if (!adLoaded && AdMobConfig.TEST_MODE) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Campaign,
                                contentDescription = "Sponsored adaptive banner",
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    !canLoadLiveSdk -> "Adaptive AdMob Banner (Debug Test Mode)"
                                    adFailed -> "AdMob Test Banner Unavailable"
                                    else -> "Loading Adaptive Test Banner..."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
