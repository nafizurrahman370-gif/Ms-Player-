package com.example.ui.components

import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.config.AdConfig
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

/**
 * Compliant Google AdMob 320x50 Banner slot.
 * - Placed strictly in non-playback browsing tabs (Home, Videos, Music, Files).
 * - Never shown over full-screen video playback or interrupting audio playback.
 * - Honors the user's ad consent toggle in Settings -> Privacy.
 */
@Composable
fun AdBanner(
    consentAccepted: Boolean = true,
    placementTag: String = "banner",
    modifier: Modifier = Modifier
) {
    val activeUnitId = AdConfig.activeBannerAdUnitId()
    if (activeUnitId == null || !consentAccepted) {
        Spacer(modifier = Modifier.height(0.dp))
        return
    }

    val context = LocalContext.current
    val canLoadLiveSdk = remember(context) { AdConfig.shouldInitializeAdMobSdk(context) }
    var adLoaded by remember(placementTag) { mutableStateOf(false) }
    var adFailed by remember(placementTag) { mutableStateOf(false) }

    val adView = remember(context, placementTag, canLoadLiveSdk, activeUnitId) {
        if (!canLoadLiveSdk) {
            null
        } else {
            runCatching {
                AdView(context).apply {
                    setAdSize(AdSize.BANNER)
                    adUnitId = activeUnitId
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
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
                    loadAd(AdRequest.Builder().build())
                }
            }.getOrNull()
        }
    }

    DisposableEffect(adView) {
        onDispose {
            runCatching { adView?.destroy() }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .testTag("ad_banner_$placementTag")
    ) {
        LiquidGlassCard(
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .width(AdConfig.BANNER_WIDTH_DP.dp)
                .height(AdConfig.BANNER_HEIGHT_DP.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(AdConfig.BANNER_WIDTH_DP.dp)
                    .height(AdConfig.BANNER_HEIGHT_DP.dp)
            ) {
                if (adView != null && !adFailed) {
                    AndroidView(
                        factory = { adView },
                        modifier = Modifier
                            .width(AdConfig.BANNER_WIDTH_DP.dp)
                            .height(AdConfig.BANNER_HEIGHT_DP.dp)
                    )
                }
                if (!adLoaded) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Campaign,
                            contentDescription = "Sponsored banner",
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (!canLoadLiveSdk || adFailed) "AdMob Banner Slot (Test Mode)" else "Loading AdMob Test Banner...",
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
