package com.example.ui.settings

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AccentPalette
import com.example.data.model.AppFontStyle
import com.example.data.model.DecoderMode
import com.example.data.model.OrientationPreference
import com.example.monetization.AdMobConfig
import com.example.ui.components.FormatBadge
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassPill
import com.example.ui.theme.previewFontFamilyFor
import com.example.util.FormatUtils
import com.example.viewmodel.MSPlayerViewModel
import com.msplayer.shared.ThemeMode
import kotlin.math.roundToInt

private const val DEV_HANDLE = "Musfikur07"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsTabScreen(
    viewModel: MSPlayerViewModel,
    onRequestAllPermissions: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val audios by viewModel.audios.collectAsStateWithLifecycle()
    val vaultItems by viewModel.vaultItems.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val hasVideoPermission by viewModel.hasVideoPermission.collectAsStateWithLifecycle()
    val hasAudioPermission by viewModel.hasAudioPermission.collectAsStateWithLifecycle()
    val consentState by viewModel.consentState.collectAsStateWithLifecycle()
    val premiumState by viewModel.premiumState.collectAsStateWithLifecycle()

    var showThemeSelectionScreen by remember { mutableStateOf(false) }
    var showDeveloperModal by remember { mutableStateOf(false) }
    var showPrivacyPolicyModal by remember { mutableStateOf(false) }
    var showAdInfoModal by remember { mutableStateOf(false) }
    var showLicensesModal by remember { mutableStateOf(false) }
    var showContactModal by remember { mutableStateOf(false) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }

    if (showThemeSelectionScreen) {
        ThemeSelectionScreen(
            selectedMode = prefs.themeMode,
            selectedAccent = prefs.accentPalette,
            selectedFont = prefs.appFontStyle,
            onSelectThemeMode = viewModel::setThemeMode,
            onSelectAccent = viewModel::setAccentPalette,
            onSelectFont = viewModel::setAppFontStyle,
            onBack = { showThemeSelectionScreen = false }
        )
        return
    }

    LaunchedEffect(Unit) {
        viewModel.refreshCacheSize()
    }

    val allFolders = remember(videos, audios) {
        (videos.map { it.folderName } + audios.map { it.folderName })
            .distinct()
            .sorted()
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_tab_list")
    ) {
        // Profile / App Banner
        item(key = "me_header") {
            LiquidGlassCard(shape = RoundedCornerShape(24.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_ms_custom_logo),
                        contentDescription = "MS Player 2.0 Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "MS Player",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(8.dp))
                            FormatBadge(text = "v2.0.2")
                        }
                        Text(
                            text = "Native HD/4K Video & Hi-Res Audio Player",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 1. PLAYBACK CATEGORY
        item(key = "cat_playback") {
            SettingsCategoryCard(title = "Playback", icon = Icons.Filled.PlayCircle) {
                Text(
                    text = "Default Video Decoder",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DecoderMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.defaultDecoder == mode,
                            onClick = { viewModel.setDefaultDecoder(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Text(
                    text = prefs.defaultDecoder.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Default Playback Speed",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                        FilterChip(
                            selected = prefs.defaultPlaybackSpeed == speed,
                            onClick = { viewModel.setDefaultPlaybackSpeed(speed) },
                            label = { Text("${speed}x") }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                SettingsToggleRow(
                    title = "Auto-Rotate Screen",
                    subtitle = "Automatically rotate between portrait and landscape using device sensors",
                    checked = prefs.orientationPreference == OrientationPreference.AUTO,
                    onCheckedChange = { enabled ->
                        viewModel.setOrientationPreference(
                            if (enabled) OrientationPreference.AUTO else OrientationPreference.PORTRAIT
                        )
                    }
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Screen Orientation Mode",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OrientationPreference.entries.forEach { orient ->
                        FilterChip(
                            selected = prefs.orientationPreference == orient,
                            onClick = { viewModel.setOrientationPreference(orient) },
                            label = { Text(orient.label) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Auto-Resume Videos",
                    subtitle = "Continue playing from your last saved timestamp",
                    checked = prefs.autoResumePlayback,
                    onCheckedChange = viewModel::setAutoResume
                )
                SettingsToggleRow(
                    title = "120Hz High Refresh Rate",
                    subtitle = "Prefer smoothest display refresh rate when supported",
                    checked = prefs.highRefreshRatePreferred,
                    onCheckedChange = viewModel::setHighRefreshRate
                )
                SettingsToggleRow(
                    title = "Brightness Swipe Gesture (Left)",
                    subtitle = "Vertical swipe on left edge adjusts screen brightness",
                    checked = prefs.gestureBrightnessEnabled,
                    onCheckedChange = {
                        viewModel.setGestureSettings(it, prefs.gestureVolumeEnabled, prefs.gestureSeekEnabled, prefs.doubleTapSkipSeconds)
                    }
                )
                SettingsToggleRow(
                    title = "Volume Swipe Gesture (Right)",
                    subtitle = "Vertical swipe on right edge adjusts media volume",
                    checked = prefs.gestureVolumeEnabled,
                    onCheckedChange = {
                        viewModel.setGestureSettings(prefs.gestureBrightnessEnabled, it, prefs.gestureSeekEnabled, prefs.doubleTapSkipSeconds)
                    }
                )
                SettingsToggleRow(
                    title = "Horizontal Seek Gesture",
                    subtitle = "Swipe left or right anywhere on video to scrub",
                    checked = prefs.gestureSeekEnabled,
                    onCheckedChange = {
                        viewModel.setGestureSettings(prefs.gestureBrightnessEnabled, prefs.gestureVolumeEnabled, it, prefs.doubleTapSkipSeconds)
                    }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Double-Tap Skip Interval",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 30).forEach { sec ->
                        FilterChip(
                            selected = prefs.doubleTapSkipSeconds == sec,
                            onClick = {
                                viewModel.setGestureSettings(
                                    prefs.gestureBrightnessEnabled,
                                    prefs.gestureVolumeEnabled,
                                    prefs.gestureSeekEnabled,
                                    sec
                                )
                            },
                            label = { Text("${sec}s") }
                        )
                    }
                }
            }
        }

        // 2. APPEARANCE CATEGORY
        item(key = "cat_appearance") {
            SettingsCategoryCard(title = "Appearance", icon = Icons.Filled.Palette) {
                // Dedicated Theme Selection Screen entry point (Me -> Appearance -> Theme)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showThemeSelectionScreen = true }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .testTag("settings_open_theme_screen")
                ) {
                    Icon(
                        imageVector = when (prefs.themeMode) {
                            ThemeMode.LIGHT -> Icons.Filled.LightMode
                            ThemeMode.DARK -> Icons.Filled.DarkMode
                            ThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                        },
                        contentDescription = "Theme",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "App Theme",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${prefs.themeMode.label} • Tap for full Theme Selection",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = "Open Theme Selection",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("settings_theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Accent Color Palette",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AccentPalette.entries.forEach { palette ->
                        val isSelected = prefs.accentPalette == palette
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(palette.primaryHex), Color(palette.secondaryHex))
                                    )
                                )
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                                .clickable { viewModel.setAccentPalette(palette) }
                                .testTag("accent_${palette.name.lowercase()}")
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "${palette.label} selected",
                                    tint = Color.Black,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Active accent: ${prefs.accentPalette.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "App Font Style",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AppFontStyle.entries.forEach { fontStyle ->
                        FilterChip(
                            selected = prefs.appFontStyle == fontStyle,
                            onClick = { viewModel.setAppFontStyle(fontStyle) },
                            label = {
                                Text(
                                    text = fontStyle.label,
                                    fontFamily = previewFontFamilyFor(fontStyle)
                                )
                            },
                            modifier = Modifier.testTag("settings_font_chip_${fontStyle.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = "${prefs.appFontStyle.label} • ${prefs.appFontStyle.subtitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Video Grid Layout",
                    subtitle = "Display 2-column thumbnail grid instead of detailed list",
                    checked = prefs.videoGridView,
                    onCheckedChange = viewModel::setVideoGridView
                )
                SettingsToggleRow(
                    title = "Show Video Thumbnails",
                    subtitle = "Disable on low-memory devices for ultra-fast scrolling",
                    checked = prefs.showThumbnails,
                    onCheckedChange = viewModel::setShowThumbnails
                )
            }
        }

        // 3. AUDIO CATEGORY
        item(key = "cat_audio") {
            SettingsCategoryCard(title = "Audio", icon = Icons.Filled.GraphicEq) {
                SettingsToggleRow(
                    title = "Background Playback",
                    subtitle = "Keep video audio playing when switching apps or locking screen",
                    checked = prefs.backgroundPlaybackEnabled,
                    onCheckedChange = viewModel::setBackgroundPlayback
                )
                SettingsToggleRow(
                    title = "Audio Focus Management",
                    subtitle = "Automatically pause when calls or navigation prompts play",
                    checked = prefs.audioFocusEnabled,
                    onCheckedChange = viewModel::setAudioFocus
                )
            }
        }

        // 4. SUBTITLES CATEGORY
        item(key = "cat_subtitles") {
            SettingsCategoryCard(title = "Subtitles", icon = Icons.Filled.Subtitles) {
                Text(
                    text = "Default Font Size: ${prefs.subtitleConfig.fontSizeSp.roundToInt()} sp",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = prefs.subtitleConfig.fontSizeSp,
                    onValueChange = { size ->
                        viewModel.updateSubtitleConfig(prefs.subtitleConfig.copy(fontSizeSp = size))
                    },
                    valueRange = 12f..32f
                )
                Text(
                    text = "Backdrop Opacity: ${(prefs.subtitleConfig.bgOpacity * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = prefs.subtitleConfig.bgOpacity,
                    onValueChange = { op ->
                        viewModel.updateSubtitleConfig(prefs.subtitleConfig.copy(bgOpacity = op))
                    },
                    valueRange = 0f..0.95f
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Subtitle Text Color",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "White" to 0xFFFFFFFFL,
                        "Yellow" to 0xFFFFEB3BL,
                        "Cyan" to 0xFF00E5FFL,
                        "Lime" to 0xFFCCFF90L
                    ).forEach { (label, argb) ->
                        FilterChip(
                            selected = prefs.subtitleConfig.textColorArgb == argb,
                            onClick = {
                                viewModel.updateSubtitleConfig(prefs.subtitleConfig.copy(textColorArgb = argb))
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // 5. PRIVACY CATEGORY
        item(key = "cat_privacy") {
            SettingsCategoryCard(title = "Privacy & Security", icon = Icons.Filled.Security) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AES-256 Private Vault",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (prefs.vaultSecretHash.isNotBlank()) {
                                "${prefs.vaultLockType.label} • ${vaultItems.size} encrypted items"
                            } else {
                                "Not configured yet — protect private photos & videos"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { viewModel.openPrivateVault() },
                        modifier = Modifier.testTag("settings_open_vault_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Vault")
                    }
                }
                Spacer(Modifier.height(8.dp))
                SettingsToggleRow(
                    title = "Biometric Unlock",
                    subtitle = "Allow Fingerprint / Face unlock for Vault & App Lock",
                    checked = prefs.vaultBiometricEnabled,
                    onCheckedChange = viewModel::setVaultBiometric
                )
                SettingsToggleRow(
                    title = "App Lock on Launch",
                    subtitle = "Require your Vault PIN/Password when opening MS Player",
                    checked = prefs.appLockEnabled,
                    onCheckedChange = viewModel::setAppLockEnabled
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                SettingsToggleRow(
                    title = "Enable Advertisements",
                    subtitle = if (premiumState.isAdFree) {
                        "Disabled automatically by your active Premium plan"
                    } else {
                        "Show non-intrusive adaptive banners on browsing tabs only (never over video or audio playback)"
                    },
                    checked = prefs.adConsentAccepted && !premiumState.isAdFree,
                    onCheckedChange = { enabled ->
                        if (!premiumState.isAdFree) {
                            viewModel.setAdConsent(enabled)
                        }
                    }
                )

                Spacer(Modifier.height(6.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(12.dp)
                        .testTag("settings_consent_status_card")
                ) {
                    Text(
                        text = "Consent Status: ${consentState.consentStatus.label}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Personalization: ${if (consentState.personalizedAdsAllowed) "Consent-Based" else "Non-Personalized (NPA)"} • Plan: ${premiumState.statusLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = AdMobConfig.configurationStatusLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            val activity = context as? Activity
                            if (activity != null) {
                                viewModel.openPrivacyOptions(activity)
                            } else {
                                viewModel.emitMessage("Unable to open Privacy Options from this context")
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_privacy_options_button")
                    ) {
                        Text(if (consentState.privacyOptionsRequired) "Privacy Options" else "Check Consent")
                    }
                    OutlinedButton(
                        onClick = { showAdInfoModal = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_ad_info_button")
                    ) {
                        Text("Ad Information")
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Device Media Permissions",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (hasVideoPermission && hasAudioPermission) {
                                "Video & Audio permissions granted • Auto-scan active"
                            } else {
                                "Grant media access for automatic video & music indexing"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (hasVideoPermission && hasAudioPermission) {
                                viewModel.scanDeviceLibrary(silent = false)
                            } else {
                                onRequestAllPermissions()
                            }
                        },
                        modifier = Modifier.testTag("settings_permissions_button")
                    ) {
                        Text(if (hasVideoPermission && hasAudioPermission) "Rescan" else "Allow")
                    }
                }
            }
        }

        // 6. STORAGE CATEGORY
        item(key = "cat_storage") {
            SettingsCategoryCard(title = "Storage & Library", icon = Icons.Filled.Storage) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Thumbnail & Temp Cache",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Currently using ${FormatUtils.formatFileSize(cacheSizeBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { viewModel.clearAppCaches() },
                        modifier = Modifier.testTag("settings_clear_cache_button")
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clear Cache")
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Playback History",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Clear Continue Watching & Recently Played timestamps",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { showClearHistoryConfirm = true },
                        modifier = Modifier.testTag("settings_clear_history_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clear")
                    }
                }

                if (allFolders.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.FolderOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Excluded Folders (${prefs.excludedFolders.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "Tap any folder below to hide or restore it from Home, Videos, and Music tabs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allFolders.forEach { folder ->
                            val excluded = folder in prefs.excludedFolders
                            FilterChip(
                                selected = excluded,
                                onClick = { viewModel.toggleExcludedFolder(folder) },
                                label = { Text(if (excluded) "$folder (Hidden)" else folder) }
                            )
                        }
                    }
                }
            }
        }

        // 7. ABOUT & DEVELOPER CATEGORY
        item(key = "cat_about") {
            SettingsCategoryCard(title = "About & Developer", icon = Icons.Filled.Info) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            text = "MS Player v2.0.2",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Native Kotlin • Media3 ExoPlayer • AES-256 Vault",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LiquidGlassPill(
                        onClick = { showDeveloperModal = true },
                        modifier = Modifier.testTag("developer_badge_musfikur07")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Developer badge",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Developed by $DEV_HANDLE",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                AboutActionRow(
                    icon = Icons.Filled.PrivacyTip,
                    title = "Privacy Policy",
                    subtitle = "Local-first storage, AES-256 Vault & AdMob disclosures",
                    onClick = { showPrivacyPolicyModal = true },
                    tag = "about_privacy_policy"
                )
                AboutActionRow(
                    icon = Icons.Filled.Gavel,
                    title = "Open-Source Licences",
                    subtitle = "AndroidX Media3, Jetpack Compose, Room, Coil & ZXing",
                    onClick = { showLicensesModal = true },
                    tag = "about_licenses"
                )
                AboutActionRow(
                    icon = Icons.Filled.MailOutline,
                    title = "Contact & Support",
                    subtitle = "Reach developer $DEV_HANDLE for feedback or bug reports",
                    onClick = { showContactModal = true },
                    tag = "about_contact"
                )
            }
        }
    }

    // Musfikur07 Developer Modal
    if (showDeveloperModal) {
        AlertDialog(
            onDismissRequest = { showDeveloperModal = false },
            icon = {
                Image(
                    painter = painterResource(id = R.drawable.ic_ms_custom_logo),
                    contentDescription = "MS Player Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
            },
            title = { Text("Developed by $DEV_HANDLE") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("MS Player v2.0.2 is crafted as a fast, privacy-first HD/4K video and music player with encrypted Vault security, UMP consent privacy controls, and local Wi-Fi sharing.")
                    Text(
                        text = "Developer Handle: @$DEV_HANDLE",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Developer Handle", DEV_HANDLE))
                        viewModel.emitMessage("Copied $DEV_HANDLE to clipboard")
                        showDeveloperModal = false
                    },
                    modifier = Modifier.testTag("copy_developer_handle_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Handle")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeveloperModal = false }) { Text("Close") }
            }
        )
    }

    // Privacy Policy Modal
    if (showPrivacyPolicyModal) {
        AlertDialog(
            onDismissRequest = { showPrivacyPolicyModal = false },
            icon = { Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Privacy Policy") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "1. Local-First Media Indexing",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text("MS Player scans your device videos and music locally via Android MediaStore. Your filenames, playlists, and playback history never leave your device.")

                    Text(
                        text = "2. Hardware-Backed Private Vault",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Photos and videos moved into Private Vault are encrypted on-device using AES-256-GCM with keys protected by Android Keystore. PINs and passwords are stored as salted PBKDF2-HMAC-SHA256 hashes, never in plaintext.")

                    Text(
                        text = "3. Authenticated Local Wi-Fi Transfer",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Local Wi-Fi Share transfers files directly over your local network using a per-session secret token and never uploads files to external servers.")

                    Text(
                        text = "4. Optional Banner Advertising",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text("When enabled in Settings -> Privacy, MS Player displays compliant Google AdMob banners only on browsing tabs and never interrupts video or audio playback.")
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyPolicyModal = false }) { Text("Got It") }
            }
        )
    }

    // Open-Source Licences Modal
    if (showLicensesModal) {
        AlertDialog(
            onDismissRequest = { showLicensesModal = false },
            icon = { Icon(Icons.Filled.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Open-Source Licences") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text("• AndroidX Media3 / ExoPlayer — Apache License 2.0")
                    Text("• Jetpack Compose & Material 3 — Apache License 2.0")
                    Text("• AndroidX Room & DataStore — Apache License 2.0")
                    Text("• AndroidX Biometric — Apache License 2.0")
                    Text("• Coil & Coil Video — Apache License 2.0")
                    Text("• OkHttp — Apache License 2.0")
                    Text("• ZXing Core (QR Generation) — Apache License 2.0")
                    Text("• Kotlin Coroutines & Serialization — Apache License 2.0")
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicensesModal = false }) { Text("Close") }
            }
        )
    }

    // Contact Modal
    if (showContactModal) {
        AlertDialog(
            onDismissRequest = { showContactModal = false },
            icon = { Icon(Icons.Filled.MailOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Contact & Support") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Have a feature request, codec issue, or feedback for MS Player 2.0?")
                    Text(
                        text = "Developer: $DEV_HANDLE\nVersion: 2.0.2 (Build 5)\nPackage: com.aistudio.msplayer.vqxkrm",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("MS Player Developer", DEV_HANDLE))
                    viewModel.emitMessage("Copied $DEV_HANDLE to clipboard")
                    showContactModal = false
                }) {
                    Text("Copy Handle")
                }
            },
            dismissButton = {
                TextButton(onClick = { showContactModal = false }) { Text("Close") }
            }
        )
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            title = { Text("Clear Playback History?") },
            text = { Text("This clears Continue Watching progress and Recently Played entries. Your media files will not be deleted.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.clearPlaybackHistory()
                    showClearHistoryConfirm = false
                }) {
                    Text("Clear History")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) { Text("Cancel") }
            }
        )
    }

    // Advertising Information Modal
    if (showAdInfoModal) {
        AlertDialog(
            onDismissRequest = { showAdInfoModal = false },
            icon = { Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Advertising Information") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Placement Policy",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Adaptive banner advertisements appear strictly inside browsing tabs when enabled. MS Player never places ads over video playback, audio playback, or background media controls.")

                    Text(
                        text = "Consent & Non-Personalized Ads",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Consent is managed via Google UMP. If regional consent does not allow ad personalization, MS Player automatically requests Non-Personalized Ads (NPA). You can update your choice anytime under Privacy Options.")

                    Text(
                        text = "Active Formats & Networks",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "• Mode: ${AdMobConfig.configurationStatusLabel()}\n" +
                            "• Banner Ads: ${if (AdMobConfig.BANNER_ADS_ENABLED) "Enabled (Browsing Only)" else "Disabled"}\n" +
                            "• Interstitial / Rewarded / App-Open: Disabled by default\n" +
                            "• Mediation Networks: ${viewModel.monetizationManager.mediationRegistry.activePartnersSummary()}\n" +
                            "• Entitlement Plan: ${premiumState.statusLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAdInfoModal = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SettingsCategoryCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    LiquidGlassCard(shape = RoundedCornerShape(22.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AboutActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp)
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
