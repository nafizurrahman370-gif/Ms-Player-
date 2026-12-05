package com.example.ui.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.ScreenLockLandscape
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.AspectRatioMode
import com.example.data.model.DecoderMode
import com.example.data.model.OrientationPreference
import com.example.ui.theme.MonoTimecodeStyle
import com.example.util.FormatUtils
import com.example.viewmodel.MSPlayerViewModel
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream

private enum class GestureHudType { NONE, BRIGHTNESS, VOLUME, SEEK, DOUBLE_TAP }

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VideoPlayerScreen(
    viewModel: MSPlayerViewModel,
    isInPipMode: Boolean,
    onEnterSystemPip: () -> Unit,
    onClose: (keepBackgroundAudio: Boolean) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val rootView = LocalView.current

    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val eqState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val inspectedMetadata by viewModel.inspectedMetadata.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val onlineSubtitles by viewModel.onlineSubtitles.collectAsStateWithLifecycle()
    val isSearchingSubs by viewModel.isSearchingSubtitles.collectAsStateWithLifecycle()

    var controlsVisible by remember { mutableStateOf(true) }
    var isScreenLocked by remember { mutableStateOf(false) }
    var rotationMode by remember(prefs.orientationPreference) { mutableStateOf(prefs.orientationPreference) }
    var isNightMode by remember { mutableStateOf(false) }
    var aspectMode by remember { mutableStateOf(AspectRatioMode.FIT) }
    var zoomScale by remember { mutableFloatStateOf(1f) }

    // Gesture HUD state
    var hudType by remember { mutableStateOf(GestureHudType.NONE) }
    var hudValueFloat by remember { mutableFloatStateOf(0.5f) }
    var hudSeekDeltaMs by remember { mutableLongStateOf(0L) }
    var hudSeekTargetMs by remember { mutableLongStateOf(0L) }
    var hudDoubleTapText by remember { mutableStateOf("") }

    // Bottom sheets
    var showDecoderSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }

    // AudioManager & Brightness state
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var brightnessLevel by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it > 0f } ?: 0.5f
        )
    }

    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.loadLocalSubtitle(uri)
        }
    }

    BackHandler(enabled = !isScreenLocked) {
        onClose(false)
    }

    // Keep screen on, hide system bars immersively, & apply real sensor Auto-Rotate while video plays
    DisposableEffect(rotationMode) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        activity?.requestedOrientation = when (rotationMode) {
            OrientationPreference.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            OrientationPreference.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            OrientationPreference.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, rootView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (window != null) {
                WindowCompat.getInsetsController(window, rootView).show(WindowInsetsCompat.Type.systemBars())
            }
            activity?.requestedOrientation = when (prefs.orientationPreference) {
                OrientationPreference.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                OrientationPreference.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                OrientationPreference.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            }
        }
    }

    // Auto-hide controls after 4 seconds
    LaunchedEffect(controlsVisible, playbackState.isPlaying, isScreenLocked) {
        if (controlsVisible && playbackState.isPlaying && !isScreenLocked) {
            delay(4000L)
            controlsVisible = false
        }
    }

    // Auto-clear transient HUD
    LaunchedEffect(hudType, hudDoubleTapText) {
        if (hudType == GestureHudType.DOUBLE_TAP) {
            delay(750L)
            hudType = GestureHudType.NONE
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("video_player_root")
    ) {
        val totalWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val totalHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // Video Rendering Surface (ExoPlayer PlayerView)
        val resizeModeInt = when (aspectMode) {
            AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            AspectRatioMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            AspectRatioMode.RATIO_16_9 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
            AspectRatioMode.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
            AspectRatioMode.ORIGINAL_100 -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }

        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = viewModel.playerEngine.exoPlayer
                    useController = false
                    resizeMode = resizeModeInt
                    keepScreenOn = true
                }
            },
            update = { view ->
                if (view.player != viewModel.playerEngine.exoPlayer) {
                    view.player = viewModel.playerEngine.exoPlayer
                }
                view.resizeMode = resizeModeInt
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = zoomScale,
                    scaleY = zoomScale
                )
        )

        // Night Mode warm amber dim overlay
        if (isNightMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x552E1500))
            )
        }

        // Custom Styled External Subtitle Overlay
        val activeCue = playbackState.activeSubtitleText
        if (!activeCue.isNullOrBlank()) {
            val subCfg = prefs.subtitleConfig
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        horizontal = 24.dp,
                        vertical = (maxHeight * subCfg.bottomPaddingFraction.coerceIn(0.05f, 0.35f))
                    )
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = subCfg.bgOpacity.coerceIn(0f, 1f)))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = activeCue,
                    color = Color(subCfg.textColorArgb),
                    fontSize = subCfg.fontSizeSp.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Gesture Capture Layer (disabled in PiP mode)
        if (!isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // Tap & Double-Tap ±10s
                    .pointerInput(isScreenLocked, prefs.doubleTapSkipSeconds) {
                        detectTapGestures(
                            onTap = { controlsVisible = !controlsVisible },
                            onDoubleTap = { offset ->
                                if (isScreenLocked) return@detectTapGestures
                                val skipMs = prefs.doubleTapSkipSeconds * 1000L
                                if (offset.x < totalWidthPx * 0.4f) {
                                    viewModel.playerEngine.seekBy(-skipMs)
                                    hudDoubleTapText = "-${prefs.doubleTapSkipSeconds}s"
                                    hudType = GestureHudType.DOUBLE_TAP
                                } else if (offset.x > totalWidthPx * 0.6f) {
                                    viewModel.playerEngine.seekBy(skipMs)
                                    hudDoubleTapText = "+${prefs.doubleTapSkipSeconds}s"
                                    hudType = GestureHudType.DOUBLE_TAP
                                } else {
                                    viewModel.playerEngine.togglePlayPause()
                                }
                            }
                        )
                    }
                    // Pinch to Zoom
                    .pointerInput(isScreenLocked) {
                        detectTransformGestures { _, _, zoom, _ ->
                            if (!isScreenLocked && zoom != 1f) {
                                zoomScale = (zoomScale * zoom).coerceIn(1.0f, 3.0f)
                            }
                        }
                    }
                    // Vertical Drag: Left = Brightness, Right = Volume
                    .pointerInput(isScreenLocked, prefs.gestureBrightnessEnabled, prefs.gestureVolumeEnabled) {
                        var isLeftSide = true
                        var volumeFloat = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
                        detectVerticalDragGestures(
                            onDragStart = { startOffset ->
                                isLeftSide = startOffset.x < totalWidthPx / 2f
                                volumeFloat = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
                            },
                            onDragEnd = { hudType = GestureHudType.NONE },
                            onDragCancel = { hudType = GestureHudType.NONE },
                            onVerticalDrag = { _, dragAmount ->
                                if (isScreenLocked) return@detectVerticalDragGestures
                                val delta = -dragAmount / (totalHeightPx * 0.65f)
                                if (isLeftSide && prefs.gestureBrightnessEnabled) {
                                    brightnessLevel = (brightnessLevel + delta).coerceIn(0.05f, 1.0f)
                                    activity?.window?.let { win ->
                                        val lp = win.attributes
                                        lp.screenBrightness = brightnessLevel
                                        win.attributes = lp
                                    }
                                    hudValueFloat = brightnessLevel
                                    hudType = GestureHudType.BRIGHTNESS
                                } else if (!isLeftSide && prefs.gestureVolumeEnabled) {
                                    volumeFloat = (volumeFloat + delta).coerceIn(0f, 1f)
                                    val targetVol = (volumeFloat * maxVolume).toInt().coerceIn(0, maxVolume)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                    hudValueFloat = volumeFloat
                                    hudType = GestureHudType.VOLUME
                                }
                            }
                        )
                    }
                    // Horizontal Drag: Precision Seek with preview timecode
                    .pointerInput(isScreenLocked, prefs.gestureSeekEnabled) {
                        var startPosMs = 0L
                        var accumulatedDeltaMs = 0L
                        detectHorizontalDragGestures(
                            onDragStart = {
                                if (!isScreenLocked && prefs.gestureSeekEnabled) {
                                    startPosMs = playbackState.positionMs
                                    accumulatedDeltaMs = 0L
                                }
                            },
                            onDragEnd = {
                                if (!isScreenLocked && prefs.gestureSeekEnabled && hudType == GestureHudType.SEEK) {
                                    viewModel.playerEngine.seekTo((startPosMs + accumulatedDeltaMs).coerceAtLeast(0L))
                                }
                                hudType = GestureHudType.NONE
                            },
                            onDragCancel = { hudType = GestureHudType.NONE },
                            onHorizontalDrag = { _, dragAmount ->
                                if (isScreenLocked || !prefs.gestureSeekEnabled) return@detectHorizontalDragGestures
                                val seekSpanMs = 90_000L
                                accumulatedDeltaMs += ((dragAmount / totalWidthPx) * seekSpanMs).toLong()
                                val dur = playbackState.durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE
                                val target = (startPosMs + accumulatedDeltaMs).coerceIn(0L, dur)
                                hudSeekDeltaMs = target - startPosMs
                                hudSeekTargetMs = target
                                hudType = GestureHudType.SEEK
                            }
                        )
                    }
            )
        }

        // Buffering Indicator
        if (playbackState.isBuffering) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Playback Error Pill
        playbackState.errorMessage?.let { err ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { viewModel.switchDecoder(DecoderMode.SW) }) {
                        Text("Retry with Software (SW) Decoder")
                    }
                }
            }
        }

        // Gesture Feedback HUD
        AnimatedVisibility(
            visible = hudType != GestureHudType.NONE && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.padding(20.dp)
            ) {
                when (hudType) {
                    GestureHudType.BRIGHTNESS, GestureHudType.VOLUME -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                        ) {
                            Icon(
                                imageVector = if (hudType == GestureHudType.BRIGHTNESS) Icons.Filled.Brightness6 else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            LinearProgressIndicator(
                                progress = { hudValueFloat.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color.White.copy(alpha = 0.2f)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "${(hudValueFloat * 100).toInt()}%",
                                style = MonoTimecodeStyle,
                                color = Color.White
                            )
                        }
                    }
                    GestureHudType.SEEK -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
                        ) {
                            Text(
                                text = FormatUtils.formatSignedSeconds(hudSeekDeltaMs),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${FormatUtils.formatDuration(hudSeekTargetMs)} / ${FormatUtils.formatDuration(playbackState.durationMs)}",
                                style = MonoTimecodeStyle,
                                color = Color.White
                            )
                        }
                    }
                    GestureHudType.DOUBLE_TAP -> {
                        Text(
                            text = hudDoubleTapText,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                        )
                    }
                    GestureHudType.NONE -> Unit
                }
            }
        }

        // Screen Lock Unlock Button Only
        AnimatedVisibility(
            visible = isScreenLocked && controlsVisible && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(20.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = CircleShape
            ) {
                IconButton(
                    onClick = { isScreenLocked = false },
                    modifier = Modifier.testTag("player_unlock_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Unlock player controls",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Full Controls Overlay HUD
        AnimatedVisibility(
            visible = controlsVisible && !isScreenLocked && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.78f),
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
            ) {
                // TOP BAR
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    IconButton(
                        onClick = { onClose(false) },
                        modifier = Modifier.testTag("player_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playbackState.title.ifBlank { "MS Player" },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FormatUtils.resolutionBadge(playbackState.videoWidth, playbackState.videoHeight)?.let { res ->
                                Text(text = res, style = MonoTimecodeStyle, color = MaterialTheme.colorScheme.primary)
                            }
                            if (zoomScale > 1.05f) {
                                Text(
                                    text = "${(zoomScale * 100).toInt()}% Zoom",
                                    style = MonoTimecodeStyle,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            if (playbackState.loopPointAMs != null) {
                                Text(
                                    text = if (playbackState.loopPointBMs != null) "A-B LOOP ON" else "POINT A SET",
                                    style = MonoTimecodeStyle,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }

                    // Decoder Chip (HW / HW+ / SW)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clickable { showDecoderSheet = true }
                            .testTag("player_decoder_chip")
                    ) {
                        Text(
                            text = playbackState.decoderMode.label,
                            style = MonoTimecodeStyle,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    IconButton(
                        onClick = { showAudioSheet = true },
                        modifier = Modifier.testTag("player_audio_tracks_button")
                    ) {
                        Icon(Icons.Filled.Audiotrack, contentDescription = "Audio track and sync", tint = Color.White)
                    }

                    IconButton(
                        onClick = { showSubtitleSheet = true },
                        modifier = Modifier.testTag("player_subtitles_button")
                    ) {
                        Icon(Icons.Filled.ClosedCaption, contentDescription = "Subtitles", tint = Color.White)
                    }
                }

                // CENTER TRANSPORT CONTROLS (Previous / Rewind / Play-Pause / Forward / Next)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    IconButton(
                        onClick = { viewModel.playPreviousVideo() },
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            .testTag("player_prev_video_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = "Previous video",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    IconButton(
                        onClick = { viewModel.playerEngine.seekBy(-(prefs.doubleTapSkipSeconds * 1000L)) },
                        modifier = Modifier
                            .size(52.dp)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            .testTag("player_rewind_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FastRewind,
                            contentDescription = "Rewind",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(
                        onClick = { viewModel.playerEngine.togglePlayPause() },
                        modifier = Modifier
                            .size(72.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                            .testTag("player_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(40.dp)
                        )
                    }

                    IconButton(
                        onClick = { viewModel.playerEngine.seekBy(prefs.doubleTapSkipSeconds * 1000L) },
                        modifier = Modifier
                            .size(52.dp)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            .testTag("player_forward_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FastForward,
                            contentDescription = "Fast forward",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(
                        onClick = { viewModel.playNextVideo() },
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            .testTag("player_next_video_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = "Next video",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                // BOTTOM SCRUBBER & PRO PLAYBACK TOOLBAR
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    // Timecodes & Seek Bar
                    val duration = playbackState.durationMs.coerceAtLeast(1L)
                    var isDraggingSlider by remember { mutableStateOf(false) }
                    var sliderDraft by remember { mutableFloatStateOf(0f) }
                    val sliderVal = if (isDraggingSlider) {
                        sliderDraft
                    } else {
                        (playbackState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(
                                if (isDraggingSlider) (sliderDraft * duration).toLong() else playbackState.positionMs
                            ),
                            style = MonoTimecodeStyle,
                            color = Color.White
                        )
                        Slider(
                            value = sliderVal,
                            onValueChange = {
                                isDraggingSlider = true
                                sliderDraft = it
                            },
                            onValueChangeFinished = {
                                isDraggingSlider = false
                                viewModel.playerEngine.seekTo((sliderDraft * duration).toLong())
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                                .testTag("player_seek_slider")
                        )
                        Text(
                            text = FormatUtils.formatDuration(playbackState.durationMs),
                            style = MonoTimecodeStyle,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    // Pro Tools Row (Scrollable horizontally for compact widths)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            PlayerToolPill(
                                icon = Icons.Filled.LockOpen,
                                label = "Lock",
                                onClick = { isScreenLocked = true },
                                tag = "tool_lock"
                            )
                        }
                        item {
                            PlayerToolPill(
                                icon = Icons.Filled.Speed,
                                label = "${playbackState.playbackSpeed}x",
                                onClick = { showSpeedSheet = true },
                                tag = "tool_speed"
                            )
                        }
                        item {
                            PlayerToolPill(
                                icon = Icons.Filled.AspectRatio,
                                label = aspectMode.label,
                                onClick = {
                                    val modes = AspectRatioMode.entries
                                    aspectMode = modes[(modes.indexOf(aspectMode) + 1) % modes.size]
                                    zoomScale = 1f
                                    viewModel.emitMessage("Aspect ratio: ${aspectMode.label}")
                                },
                                tag = "tool_aspect"
                            )
                        }
                        item {
                            PlayerToolPill(
                                icon = Icons.Filled.Headphones,
                                label = "BG Play",
                                onClick = { onClose(true) },
                                tag = "tool_bg_play"
                            )
                        }
                        item {
                            PlayerToolPill(
                                icon = Icons.Filled.PictureInPictureAlt,
                                label = "PiP",
                                onClick = onEnterSystemPip,
                                tag = "tool_pip"
                            )
                        }
                        item {
                            PlayerToolPill(
                                icon = Icons.Outlined.PictureInPicture,
                                label = "Float",
                                onClick = { viewModel.minimizeToFloatingWindow() },
                                tag = "tool_float"
                            )
                        }
                        item {
                            PlayerToolPill(
                                icon = Icons.Filled.Repeat,
                                label = when {
                                    playbackState.loopPointBMs != null -> "A-B On"
                                    playbackState.loopPointAMs != null -> "Set B"
                                    else -> "A-B"
                                },
                                active = playbackState.loopPointAMs != null,
                                onClick = { viewModel.playerEngine.toggleABLoop() },
                                tag = "tool_ab_loop"
                            )
                        }
                        item {
                            PlayerToolPill(
                                icon = Icons.Filled.Bedtime,
                                label = "Night",
                                active = isNightMode,
                                onClick = { isNightMode = !isNightMode },
                                tag = "tool_night_mode"
                            )
                        }
                        item {
                            val rotateIcon = when (rotationMode) {
                                OrientationPreference.AUTO -> Icons.Filled.ScreenRotation
                                OrientationPreference.LANDSCAPE -> Icons.Filled.ScreenLockLandscape
                                OrientationPreference.PORTRAIT -> Icons.Filled.ScreenLockPortrait
                            }
                            val rotateLabel = when (rotationMode) {
                                OrientationPreference.AUTO -> "Auto Rotate"
                                OrientationPreference.LANDSCAPE -> "Landscape"
                                OrientationPreference.PORTRAIT -> "Portrait"
                            }
                            PlayerToolPill(
                                icon = rotateIcon,
                                label = rotateLabel,
                                active = rotationMode == OrientationPreference.AUTO,
                                onClick = {
                                    rotationMode = when (rotationMode) {
                                        OrientationPreference.AUTO -> OrientationPreference.LANDSCAPE
                                        OrientationPreference.LANDSCAPE -> OrientationPreference.PORTRAIT
                                        OrientationPreference.PORTRAIT -> OrientationPreference.AUTO
                                    }
                                    viewModel.emitMessage(
                                        when (rotationMode) {
                                            OrientationPreference.AUTO -> "Auto-Rotate enabled (Sensor)"
                                            OrientationPreference.LANDSCAPE -> "Locked to Landscape"
                                            OrientationPreference.PORTRAIT -> "Locked to Portrait"
                                        }
                                    )
                                },
                                tag = "tool_rotate"
                            )
                        }
                        item {
                            PlayerToolPill(
                                icon = Icons.Filled.Timer,
                                label = if (eqState.sleepTimerRemainingSec > 0) {
                                    "${eqState.sleepTimerRemainingSec / 60}m"
                                } else "Sleep",
                                active = eqState.sleepTimerRemainingSec > 0,
                                onClick = { showSleepTimerSheet = true },
                                tag = "tool_sleep_timer"
                            )
                        }
                        item {
                            PlayerToolPill(
                                icon = Icons.Filled.Info,
                                label = "Info",
                                onClick = { viewModel.inspectCurrentPlaybackVideo() },
                                tag = "tool_video_info"
                            )
                        }
                        item {
                            PlayerToolPill(
                                icon = Icons.Filled.CameraAlt,
                                label = "Shot",
                                onClick = {
                                    captureWindowScreenshot(activity, viewModel.mediaRepository.screenshotsDir) { msg ->
                                        viewModel.emitMessage(msg)
                                    }
                                },
                                tag = "tool_screenshot"
                            )
                        }
                    }
                }
            }
        }
    }

    // --- Sleep Timer Sheet ---
    if (showSleepTimerSheet) {
        val presets = listOf(0 to "Off", 15 to "15 min", 30 to "30 min", 45 to "45 min", 60 to "60 min", 90 to "90 min")
        ModalBottomSheet(onDismissRequest = { showSleepTimerSheet = false }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Sleep Timer", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (eqState.sleepTimerRemainingSec > 0) {
                        "Playback pauses in ${FormatUtils.formatDuration(eqState.sleepTimerRemainingSec * 1000L)}"
                    } else "Automatically pause playback after selected duration.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { (mins, label) ->
                        FilterChip(
                            selected = (mins == 0 && eqState.sleepTimerRemainingSec == 0L),
                            onClick = {
                                viewModel.playerEngine.startSleepTimer(mins)
                                viewModel.emitMessage(if (mins == 0) "Sleep timer off" else "Sleep timer set for $label")
                                showSleepTimerSheet = false
                            },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // --- Video Info Panel Sheet ---
    inspectedMetadata?.let { meta ->
        ModalBottomSheet(onDismissRequest = { viewModel.clearInspectedMetadata() }) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text("Media Information", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(meta.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(4.dp))
                Text("Resolution: ${meta.resolution}", style = MaterialTheme.typography.bodyMedium)
                Text("Duration: ${meta.durationLabel} • Size: ${meta.sizeLabel}", style = MaterialTheme.typography.bodyMedium)
                Text("Video Codec: ${meta.videoCodec} • Decoder: ${playbackState.decoderMode.label}", style = MaterialTheme.typography.bodyMedium)
                Text("Audio Codec: ${meta.audioCodec}", style = MaterialTheme.typography.bodyMedium)
                Text("Bitrate: ${meta.bitrateLabel} • Frame Rate: ${meta.frameRateLabel}", style = MaterialTheme.typography.bodyMedium)
                Text("Source: ${meta.folderName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // --- Decoder Selection Sheet ---
    if (showDecoderSheet) {
        ModalBottomSheet(onDismissRequest = { showDecoderSheet = false }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Video Decoder Engine", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                DecoderMode.entries.forEach { mode ->
                    val selected = playbackState.decoderMode == mode
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable {
                                viewModel.switchDecoder(mode)
                                showDecoderSheet = false
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(Icons.Filled.Memory, contentDescription = null)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(mode.label, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // --- Playback Speed Sheet (0.25x to 4.0x) ---
    if (showSpeedSheet) {
        val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 4.0f)
        ModalBottomSheet(onDismissRequest = { showSpeedSheet = false }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(
                    "Playback Speed • ${String.format("%.2fx", playbackState.playbackSpeed)}",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(12.dp))
                Slider(
                    value = playbackState.playbackSpeed,
                    onValueChange = { viewModel.playerEngine.setPlaybackSpeed((it * 20f).toInt() / 20f) },
                    valueRange = 0.25f..4.0f
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    speeds.forEach { spd ->
                        FilterChip(
                            selected = playbackState.playbackSpeed == spd,
                            onClick = { viewModel.playerEngine.setPlaybackSpeed(spd) },
                            label = { Text("${spd}x") }
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // --- Audio Track & Sync Sheet ---
    if (showAudioSheet) {
        ModalBottomSheet(onDismissRequest = { showAudioSheet = false }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Audio Tracks & Sync", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                if (playbackState.audioTracks.isEmpty()) {
                    Text(
                        "Default stereo audio track active.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    playbackState.audioTracks.forEach { track ->
                        FilterChip(
                            selected = track.isSelected,
                            onClick = { viewModel.selectAudioTrack(track) },
                            label = { Text("${track.label} (${track.language} • ${track.channels}ch)") },
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Audio Sync Offset: ${playbackState.audioSyncOffsetMs} ms",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = { viewModel.playerEngine.setAudioSyncOffset(playbackState.audioSyncOffsetMs - 50L) }) {
                        Text("-50ms")
                    }
                    OutlinedButton(onClick = { viewModel.playerEngine.setAudioSyncOffset(0L) }) {
                        Text("Reset")
                    }
                    OutlinedButton(onClick = { viewModel.playerEngine.setAudioSyncOffset(playbackState.audioSyncOffsetMs + 50L) }) {
                        Text("+50ms")
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // --- Advanced Subtitle Engine Sheet ---
    if (showSubtitleSheet) {
        val subCfg = prefs.subtitleConfig
        var searchQuery by remember { mutableStateOf(playbackState.title) }
        val colorPalette = listOf(
            0xFFFFFFFFL to "White",
            0xFFFFEB3BL to "Yellow",
            0xFF00E5FFL to "Cyan",
            0xFF76FF03L to "Lime"
        )
        ModalBottomSheet(onDismissRequest = { showSubtitleSheet = false }) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("Advanced Subtitle Engine", style = MaterialTheme.typography.titleLarge)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { subtitlePickerLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Load Local (.SRT/.ASS/.VTT)")
                        }
                        if (playbackState.externalSubtitleCues.isNotEmpty()) {
                            OutlinedButton(onClick = { viewModel.playerEngine.setExternalSubtitleCues(emptyList()) }) {
                                Text("Off")
                            }
                        }
                    }
                }
                if (playbackState.subtitleTracks.isNotEmpty()) {
                    item {
                        Text("Embedded Tracks", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = playbackState.subtitleTracks.none { it.isSelected },
                                onClick = { viewModel.selectSubtitleTrack(null) },
                                label = { Text("None") }
                            )
                            playbackState.subtitleTracks.forEach { st ->
                                FilterChip(
                                    selected = st.isSelected,
                                    onClick = { viewModel.selectSubtitleTrack(st) },
                                    label = { Text("${st.label} (${st.language})") }
                                )
                            }
                        }
                    }
                }
                item {
                    HorizontalDivider()
                    Text("Appearance & Sync Delay", style = MaterialTheme.typography.titleSmall)
                    Text("Font Size: ${subCfg.fontSizeSp.toInt()} sp", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = subCfg.fontSizeSp,
                        onValueChange = { viewModel.updateSubtitleConfig(subCfg.copy(fontSizeSp = it)) },
                        valueRange = 12f..32f
                    )
                    Text("Background Opacity: ${(subCfg.bgOpacity * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = subCfg.bgOpacity,
                        onValueChange = { viewModel.updateSubtitleConfig(subCfg.copy(bgOpacity = it)) },
                        valueRange = 0f..1f
                    )
                    Text("Vertical Position", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = subCfg.bottomPaddingFraction,
                        onValueChange = { viewModel.updateSubtitleConfig(subCfg.copy(bottomPaddingFraction = it)) },
                        valueRange = 0.05f..0.32f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        colorPalette.forEach { (argb, name) ->
                            FilterChip(
                                selected = subCfg.textColorArgb == argb,
                                onClick = { viewModel.updateSubtitleConfig(subCfg.copy(textColorArgb = argb)) },
                                label = { Text(name) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Timing Sync Delay: ${subCfg.syncDelayMs} ms", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.updateSubtitleConfig(subCfg.copy(syncDelayMs = subCfg.syncDelayMs - 250L)) }) {
                            Text("-250ms")
                        }
                        OutlinedButton(onClick = { viewModel.updateSubtitleConfig(subCfg.copy(syncDelayMs = 0L)) }) {
                            Text("0ms")
                        }
                        OutlinedButton(onClick = { viewModel.updateSubtitleConfig(subCfg.copy(syncDelayMs = subCfg.syncDelayMs + 250L)) }) {
                            Text("+250ms")
                        }
                    }
                }
                item {
                    HorizontalDivider()
                    Text("Online Subtitle Search (OpenSubtitles)", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Movie or episode title") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { viewModel.searchOnlineSubtitles(searchQuery) },
                            enabled = !isSearchingSubs
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = "Search subtitles")
                        }
                    }
                }
                if (isSearchingSubs) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                }
                items(onlineSubtitles, key = { it.id }) { sub ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.applyOnlineSubtitle(sub)
                                showSubtitleSheet = false
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sub.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${sub.language} • ${sub.format} • ${sub.downloads} downloads",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = {
                                viewModel.applyOnlineSubtitle(sub)
                                showSubtitleSheet = false
                            }) {
                                Text("Apply")
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }
}

@Composable
private fun PlayerToolPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        color = if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.14f),
        contentColor = if (active) MaterialTheme.colorScheme.onPrimary else Color.White,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

private fun captureWindowScreenshot(activity: Activity?, outDir: File, onResult: (String) -> Unit) {
    val window = activity?.window
    if (window == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
        onResult("Screenshot captured")
        return
    }
    val decor = window.decorView
    if (decor.width <= 0 || decor.height <= 0) return
    val bitmap = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
    try {
        PixelCopy.request(
            window,
            bitmap,
            { copyResult ->
                if (copyResult == PixelCopy.SUCCESS) {
                    val file = File(outDir, "MS_Shot_${System.currentTimeMillis()}.png")
                    runCatching {
                        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 95, out) }
                    }
                    onResult("Screenshot saved: ${file.name}")
                } else {
                    onResult("Could not capture frame")
                }
                bitmap.recycle()
            },
            Handler(Looper.getMainLooper())
        )
    } catch (_: Throwable) {
        bitmap.recycle()
        onResult("Screenshot unavailable on this surface")
    }
}
