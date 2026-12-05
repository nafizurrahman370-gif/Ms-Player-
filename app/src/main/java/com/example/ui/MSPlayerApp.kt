package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.MediaType
import com.example.data.model.OrientationPreference
import com.example.ui.components.FloatingVideoOverlay
import com.example.ui.components.LiquidAuroraBackdrop
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.PersistentAudioMiniPlayer
import com.example.ui.home.HomeTabScreen
import com.example.ui.music.MusicTabScreen
import com.example.ui.player.VideoPlayerScreen
import com.example.ui.settings.SettingsTabScreen
import com.example.ui.theme.LocalResolvedDarkTheme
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
    val isAppLockGateOpen by viewModel.isAppLockGateOpen.collectAsStateWithLifecycle()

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

    // Apply app-wide Auto-Rotate when browsing tabs (full-screen video player manages its own override)
    LaunchedEffect(prefs.orientationPreference, isFullScreenVideoOpen) {
        val activity = context as? Activity ?: return@LaunchedEffect
        if (!isFullScreenVideoOpen) {
            activity.requestedOrientation = when (prefs.orientationPreference) {
                OrientationPreference.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                OrientationPreference.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                OrientationPreference.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    MSPlayerTheme(themeMode = prefs.themeMode, accentPalette = prefs.accentPalette) {
        val isDark = LocalResolvedDarkTheme.current
        LiquidAuroraBackdrop(darkTheme = isDark) {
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
                                        MainTab.HOME -> HomeTabScreen(
                                            viewModel = viewModel,
                                            onRequestAllPermissions = requestAllPermissions
                                        )
                                        MainTab.VIDEOS -> VideoTabScreen(
                                            viewModel = viewModel,
                                            onRequestAllPermissions = requestAllPermissions
                                        )
                                        MainTab.MUSIC -> MusicTabScreen(
                                            viewModel = viewModel,
                                            onRequestAllPermissions = requestAllPermissions
                                        )
                                        MainTab.FILES -> ToolsTabScreen(viewModel = viewModel)
                                        MainTab.ME -> SettingsTabScreen(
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

                // Optional App Lock Gate
                AnimatedVisibility(
                    visible = isAppLockGateOpen,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    AppLockOverlay(
                        biometricEnabled = prefs.vaultBiometricEnabled,
                        onVerifySecret = { viewModel.verifyAppLockSecret(it) },
                        onBiometricSuccess = { viewModel.unlockAppLockWithBiometric() }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppLockOverlay(
    biometricEnabled: Boolean,
    onVerifySecret: (String) -> Boolean,
    onBiometricSuccess: () -> Unit
) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
            .padding(24.dp)
            .testTag("app_lock_overlay")
    ) {
        LiquidGlassCard(
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_ms_custom_logo),
                    contentDescription = "MS Player Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "MS Player Locked",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Enter your Vault credential to continue",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        errorText = null
                    },
                    label = { Text("PIN / Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { err -> { Text(err) } },
                    modifier = Modifier.fillMaxWidth().testTag("app_lock_input")
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (!onVerifySecret(input)) {
                            errorText = "Incorrect credential"
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("app_lock_unlock_button")
                ) {
                    Text("Unlock MS Player")
                }
                if (biometricEnabled && context is FragmentActivity) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val executor = ContextCompat.getMainExecutor(context)
                            val prompt = BiometricPrompt(
                                context,
                                executor,
                                object : BiometricPrompt.AuthenticationCallback() {
                                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                        onBiometricSuccess()
                                    }
                                }
                            )
                            val info = BiometricPrompt.PromptInfo.Builder()
                                .setTitle("Unlock MS Player")
                                .setSubtitle("Use biometrics to unlock")
                                .setNegativeButtonText("Use PIN")
                                .build()
                            runCatching { prompt.authenticate(info) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text("Use Biometrics")
                    }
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
        tintAlpha = 0.74f,
        borderWidth = 1.2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp)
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
                        .clip(RoundedCornerShape(20.dp))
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
                            modifier = Modifier.size(21.dp)
                        )
                        Text(
                            text = tabLabel(tab),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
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
        perms.add(Manifest.permission.READ_MEDIA_IMAGES)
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
    MainTab.HOME -> "Home"
    MainTab.VIDEOS -> "Videos"
    MainTab.MUSIC -> "Music"
    MainTab.FILES -> "Files"
    MainTab.ME -> "Me"
}

private fun tabIcon(tab: MainTab, selected: Boolean) = when (tab) {
    MainTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    MainTab.VIDEOS -> if (selected) Icons.Filled.VideoLibrary else Icons.Outlined.VideoLibrary
    MainTab.MUSIC -> if (selected) Icons.Filled.MusicNote else Icons.Outlined.MusicNote
    MainTab.FILES -> if (selected) Icons.Filled.Folder else Icons.Outlined.Folder
    MainTab.ME -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
}
