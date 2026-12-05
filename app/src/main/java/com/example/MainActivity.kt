package com.example

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import com.example.config.AdConfig
import com.example.ui.MSPlayerApp
import com.example.viewmodel.MSPlayerViewModel
import com.google.android.gms.ads.MobileAds

class MainActivity : FragmentActivity() {

    private val viewModel: MSPlayerViewModel by viewModels()
    private var isInPipModeState by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (AdConfig.shouldInitializeAdMobSdk(this)) {
            runCatching { MobileAds.initialize(this) {} }
        }
        applyPreferredRefreshRate(true)
        handleIncomingMediaIntent(intent)

        setContent {
            MSPlayerApp(
                viewModel = viewModel,
                isInPipMode = isInPipModeState,
                onEnterSystemPip = { enterSystemPipMode() },
                onHighRefreshRatePreferenceChanged = { preferHigh -> applyPreferredRefreshRate(preferHigh) }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingMediaIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (viewModel.isFullScreenVideoOpen.value && viewModel.playbackState.value.isPlaying) {
            enterSystemPipMode()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    private fun enterSystemPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val st = viewModel.playbackState.value
            val ratio = if (st.videoWidth > 0 && st.videoHeight > 0) {
                val clamped = (st.videoWidth.toFloat() / st.videoHeight.toFloat()).coerceIn(0.45f, 2.35f)
                Rational((clamped * 100).toInt(), 100)
            } else {
                Rational(16, 9)
            }
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(ratio)
                .build()
            runCatching { enterPictureInPictureMode(params) }
                .onFailure { viewModel.minimizeToFloatingWindow() }
        } else {
            viewModel.minimizeToFloatingWindow()
        }
    }

    /**
     * Selects the highest supported display refresh rate mode (e.g., 120Hz / 90Hz)
     * for ultra-smooth scrolling and gesture responsiveness.
     */
    private fun applyPreferredRefreshRate(preferHigh: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val currentDisplay = display ?: return
            val modes = currentDisplay.supportedModes
            val targetMode = if (preferHigh) {
                modes.maxByOrNull { it.refreshRate }
            } else {
                modes.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }
            }
            if (targetMode != null) {
                val lp = window.attributes
                lp.preferredDisplayModeId = targetMode.modeId
                window.attributes = lp
            }
        }
    }

    private fun handleIncomingMediaIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val dataUri = intent.data ?: return
            val title = dataUri.lastPathSegment?.substringAfterLast('/') ?: "External Media"
            viewModel.playStreamUrl(dataUri.toString(), title)
        }
    }
}
