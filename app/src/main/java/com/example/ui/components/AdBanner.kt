package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.config.AdConfig
import com.example.ui.theme.MonoTimecodeStyle

/**
 * Reusable 320x50 AdBanner placed cleanly at the top of Video, Music, and Tools tabs.
 * Never overlays player controls, bottom navigation, or interrupts active playback.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AdBanner(
    placementTag: String,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("ad_banner_$placementTag")
    ) {
        if (!AdConfig.ENABLE_LIVE_ADS) {
            // Clean Liquid Glass preview when ENABLE_LIVE_ADS is false
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(AdConfig.BANNER_WIDTH_DP.dp)
                    .height(AdConfig.BANNER_HEIGHT_DP.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                                MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.58f),
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.24f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Ad Space (320x50)",
                        style = MonoTimecodeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "PREVIEW",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        } else {
            // Isolated WebView container for live Adsterra / direct web ad script injection
            Box(
                modifier = Modifier
                    .width(AdConfig.BANNER_WIDTH_DP.dp)
                    .height(AdConfig.BANNER_HEIGHT_DP.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            setBackgroundColor(AndroidColor.TRANSPARENT)
                            isVerticalScrollBarEnabled = false
                            isHorizontalScrollBarEnabled = false
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = false
                            settings.setSupportMultipleWindows(false)
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val uri = request?.url ?: return false
                                    if (uri.scheme == "http" || uri.scheme == "https") {
                                        runCatching {
                                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri.toString())))
                                        }
                                        return true
                                    }
                                    return false
                                }
                            }
                            val html = """
                                <!DOCTYPE html>
                                <html>
                                <head>
                                  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no"/>
                                  <style>
                                    html, body { margin: 0; padding: 0; width: 320px; height: 50px; overflow: hidden; background: transparent; display: flex; align-items: center; justify-content: center; }
                                  </style>
                                </head>
                                <body>
                                  ${AdConfig.BANNER_320X50_SCRIPT}
                                </body>
                                </html>
                            """.trimIndent()
                            loadDataWithBaseURL("https://msplayer.local/", html, "text/html", "UTF-8", null)
                        }
                    },
                    modifier = Modifier
                        .width(AdConfig.BANNER_WIDTH_DP.dp)
                        .height(AdConfig.BANNER_HEIGHT_DP.dp)
                )
            }
        }
    }
}
