package com.example.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.MediaType
import com.example.ui.components.FloatingVideoOverlay
import com.example.ui.components.LiquidAuroraBackdrop
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.PersistentAudioMiniPlayer
import com.example.ui.music.MusicTabScreen
import com.example.ui.player.VideoPlayerScreen
import com.example.ui.settings.SettingsTabScreen
import com.example.ui.theme.MSPlayerTheme
import com.example.ui.tools.ToolsTabScreen
import com.example.ui.vault.PrivateVaultScreen
import com.example.ui.video.VideoTabScreen
import com.example.viewmodel.MSPlayerViewModel
import com.example.viewmodel.MainTab

@Composable
fun MSPlayerApp(
    viewModel: MSPlayerViewModel,
    isInPipMode: Boolean,
    onEnterSystemPip: () -> Unit,
    onHighRefreshRatePreferenceChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val isFullScreenVideoOpen by viewModel.isFullScreenVideoOpen.collectAsStateWithLifecycle()
    val isFloatingOverlayOpen by viewModel.isFloatingOverlayOpen.collectAsStateWithLifecycle()
    val isVaultOpen by viewModel.isVaultScreenOpen.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var hasAutoRequestedPermissions by remember { mutableStateOf(false) }

    val requiredPermissions = remember { requiredAppPermissions() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val (videoGranted, audioGranted) = checkMediaPermissions(context)
        viewModel.onPermissionsEvaluated(videoGranted, audioGranted)
    }

    val requestAllPermissions: () -> Unit = {
        val (vNow, aNow) = checkMediaPermissions(context)
        if (vNow && aNow) {
            viewModel.onPermissionsEvaluated(videoGranted = true, audioGranted = true)
            viewModel.scanDeviceLibrary(silent = false)
        } else {
            permissionLauncher.launch(requiredPermissions)
        }
    }

    // Automatically evaluate & request Video, Audio, and Notification permissions on first launch
    LaunchedEffect(Unit) {
        val (videoGranted, audioGranted) = checkMediaPermissions(context)
        viewModel.onPermissionsEvaluated(videoGranted, audioGranted)
        if (!hasAutoRequestedPermissions && (!videoGranted || !audioGranted)) {
            hasAutoRequestedPermissions = true
            permissionLauncher.launch(requiredPermissions)
        }
    }

    LaunchedEffect(prefs.highRefreshRatePreferred) {
        onHighRefreshRatePreferenceChanged(prefs.highRefreshRatePreferred)
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    MSPlayerTheme(darkTheme = prefs.darkTheme) {
        LiquidAuroraBackdrop(darkTheme = prefs.darkTheme) {
            Box(modifier = Modifier.fillMaxSize()) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavigationRail = maxWidth >= 600.dp

                    val showMiniPlayer = !isFullScreenVideoOpen &&
                        !isFloatingOverlayOpen &&
                        playbackState.currentUri != null &&
                        (playbackState.mediaType == MediaType.AUDIO || playbackState.isBackgroundAudioMode)

                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useNavigationRail && !isFullScreenVideoOpen && !isVaultOpen && !isInPipMode) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .navigationBarsPadding()
                                ) {
                                    AnimatedVisibility(visible = showMiniPlayer) {
                                        PersistentAudioMiniPlayer(
                                            playbackState = playbackState,
                                            onTogglePlayPause = { viewModel.playerEngine.togglePlayPause() },
                                            onNext = { viewModel.playNextAudio() },
                                            onOpenExpanded = {
                                                if (playbackState.mediaType != MediaType.AUDIO) {
                                                    viewModel.expandFloatingWindow()
                                                } else {
                                                    viewModel.selectTab(MainTab.MUSIC)
                                                }
                                            },
                                            onClose = {
                                                viewModel.playerEngine.pause()
                                                viewModel.playerEngine.setBackgroundAudioMode(false)
                                            }
                                        )
                                    }

                                    // Floating iPhone-style Liquid Glass Bottom Navigation Bar
                                    LiquidGlassBottomNavBar(
                                        activeTab = activeTab,
                                        onSelectTab = viewModel::selectTab
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useNavigationRail && !isFullScreenVideoOpen && !isVaultOpen && !isInPipMode) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f),
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val selected = activeTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = tabIcon(tab, selected),
                                                    contentDescription = tabLabel(tab)
                                                )
                                            },
                                            label = { Text(tabLabel(tab)) },
                                            modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                AnimatedContent(
                                    targetState = activeTab,
                                    transitionSpec = {
                                        (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                                            scaleIn(initialScale = 0.985f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)))
                                            .togetherWith(fadeOut(spring(stiffness = Spring.StiffnessMedium)))
                                    },
                                    label = "ms_tab_transition"
                                ) { tab ->
                                    when (tab) {
                                        MainTab.VIDEO -> VideoTabScreen(
                                            viewModel = viewModel,
                                            onRequestAllPermissions = requestAllPermissions
                                        )
                                        MainTab.MUSIC -> MusicTabScreen(
                                            viewModel = viewModel,
                                            onRequestAllPermissions = requestAllPermissions
                                        )
                                        MainTab.TOOLS -> ToolsTabScreen(viewModel = viewModel)
                                        MainTab.SETTINGS -> SettingsTabScreen(
                                            viewModel = viewModel,
                                            onRequestAllPermissions = requestAllPermissions
                                        )
                                    }
                                }

                                if (useNavigationRail && showMiniPlayer) {
                                    PersistentAudioMiniPlayer(
                                        playbackState = playbackState,
                                        onTogglePlayPause = { viewModel.playerEngine.togglePlayPause() },
                                        onNext = { viewModel.playNextAudio() },
                                        onOpenExpanded = {
                                            if (playbackState.mediaType != MediaType.AUDIO) {
                                                viewModel.expandFloatingWindow()
                                            }
                                        },
                                        onClose = {
                                            viewModel.playerEngine.pause()
                                            viewModel.playerEngine.setBackgroundAudioMode(false)
                                        },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .navigationBarsPadding()
                                    )
                                }
                            }
                        }
                    }
                }

                // Private Vault Overlay Screen
                AnimatedVisibility(
                    visible = isVaultOpen && !isFullScreenVideoOpen,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    PrivateVaultScreen(
                        viewModel = viewModel,
                        onClose = { viewModel.closePrivateVault() }
                    )
                }

                // Draggable & Resizable In-App Floating Video Window
                if (isFloatingOverlayOpen && !isFullScreenVideoOpen && !isInPipMode) {
                    FloatingVideoOverlay(
                        exoPlayer = viewModel.playerEngine.exoPlayer,
                        playbackState = playbackState,
                        onTogglePlayPause = { viewModel.playerEngine.togglePlayPause() },
                        onExpand = { viewModel.expandFloatingWindow() },
                        onClose = { viewModel.closeFloatingWindow() }
                    )
                }

                // Full-Screen Gesture-Controlled HD/4K Video Player (never interrupted by ads)
                AnimatedVisibility(
                    visible = isFullScreenVideoOpen || isInPipMode,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    VideoPlayerScreen(
                        viewModel = viewModel,
                        isInPipMode = isInPipMode,
                        onEnterSystemPip = onEnterSystemPip,
                        onClose = { keepBgAudio -> viewModel.closeFullScreenPlayer(keepBgAudio) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassBottomNavBar(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(28.dp),
        tintAlpha = 0.72f,
        borderWidth = 1.2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            MainTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val scale by animateFloatAsState(
                    targetValue = if (selected) 1.05f else 0.96f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "nav_pill_scale"
                )
                val interaction = remember { MutableInteractionSource() }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                            else Color.Transparent
                        )
                        .clickable(interactionSource = interaction, indication = null) {
                            onSelectTab(tab)
                        }
                        .padding(vertical = 8.dp)
                        .testTag("nav_tab_${tab.name.lowercase()}")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = tabIcon(tab, selected),
                            contentDescription = tabLabel(tab),
                            tint = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = tabLabel(tab),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun requiredAppPermissions(): Array<String> {
    val perms = mutableListOf<String>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        perms.add(Manifest.permission.READ_MEDIA_VIDEO)
        perms.add(Manifest.permission.READ_MEDIA_AUDIO)
        perms.add(Manifest.permission.POST_NOTIFICATIONS)
        perms.add(Manifest.permission.NEARBY_WIFI_DEVICES)
    } else {
        perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    return perms.toTypedArray()
}

private fun checkMediaPermissions(context: Context): Pair<Boolean, Boolean> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val v = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        val a = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
        v to a
    } else {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        granted to granted
    }
}

private fun tabLabel(tab: MainTab): String = when (tab) {
    MainTab.VIDEO -> "Video"
    MainTab.MUSIC -> "Music"
    MainTab.TOOLS -> "Tools"
    MainTab.SETTINGS -> "Me"
}

private fun tabIcon(tab: MainTab, selected: Boolean) = when (tab) {
    MainTab.VIDEO -> if (selected) Icons.Filled.VideoLibrary else Icons.Outlined.VideoLibrary
    MainTab.MUSIC -> if (selected) Icons.Filled.MusicNote else Icons.Outlined.MusicNote
    MainTab.TOOLS -> if (selected) Icons.Filled.Build else Icons.Outlined.Build
    MainTab.SETTINGS -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
}
