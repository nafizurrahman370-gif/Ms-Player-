package com.example.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.DecoderMode
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.springPressEffect
import com.example.ui.theme.MonoTimecodeStyle
import com.example.util.FormatUtils
import com.example.viewmodel.MSPlayerViewModel

private const val DEVELOPER_HANDLE = "Musfikur07"

@Composable
fun SettingsTabScreen(
    viewModel: MSPlayerViewModel,
    onRequestAllPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val allMedia by viewModel.allVisibleMedia.collectAsStateWithLifecycle()
    val vaultItems by viewModel.vaultItems.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val hasVideoPerm by viewModel.hasVideoPermission.collectAsStateWithLifecycle()
    val hasAudioPerm by viewModel.hasAudioPermission.collectAsStateWithLifecycle()

    var showDeveloperModal by remember { mutableStateOf(false) }

    val totalBytes = allMedia.sumOf { it.sizeBytes } + vaultItems.sumOf { it.sizeBytes }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.ic_ms_custom_logo),
                    contentDescription = "MS Player Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Me & Settings",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "MS Player v1.0.1 • 120Hz Liquid Glass Engine",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Media Permissions Quick Status
        item {
            SettingsCard(title = "Device Media Access", icon = Icons.Filled.PermMedia) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasVideoPerm && hasAudioPerm) "All Media Permissions Granted" else "Permissions Needed for Auto-Scan",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Video: ${if (hasVideoPerm) "Active" else "Pending"} • Audio: ${if (hasAudioPerm) "Active" else "Pending"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onRequestAllPermissions,
                        modifier = Modifier.testTag("settings_request_permissions_button")
                    ) {
                        Text(if (hasVideoPerm && hasAudioPerm) "Rescan" else "Allow")
                    }
                }
            }
        }

        // Appearance & Display Performance
        item {
            SettingsCard(title = "Display & Performance", icon = Icons.Filled.DarkMode) {
                ToggleRow(
                    title = "Dark Cinema Theme",
                    subtitle = "Obsidian Liquid Glass dark mode (OLED optimized)",
                    checked = prefs.darkTheme,
                    onCheckedChange = viewModel::setDarkTheme,
                    tag = "setting_dark_theme_switch"
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                ToggleRow(
                    title = "Prefer 120Hz High Refresh Rate",
                    subtitle = "Requests peak display refresh rate for buttery UI scrolling",
                    checked = prefs.highRefreshRatePreferred,
                    onCheckedChange = viewModel::setHighRefreshRate,
                    tag = "setting_120hz_switch"
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                ToggleRow(
                    title = "Auto-Resume Last Position",
                    subtitle = "Continue videos seamlessly where you paused",
                    checked = prefs.autoResumePlayback,
                    onCheckedChange = viewModel::setAutoResume,
                    tag = "setting_auto_resume_switch"
                )
            }
        }

        // Video Decoder Settings
        item {
            SettingsCard(title = "Default Decoder Engine", icon = Icons.Filled.Memory) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DecoderMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.defaultDecoder == mode,
                            onClick = { viewModel.setDefaultDecoder(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("decoder_pref_${mode.name.lowercase()}")
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = prefs.defaultDecoder.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Gesture Customization
        item {
            SettingsCard(title = "Player Gestures", icon = Icons.Filled.TouchApp) {
                ToggleRow(
                    title = "Left-Edge Brightness Swipe",
                    subtitle = "Slide up/down on left side to adjust screen brightness",
                    checked = prefs.gestureBrightnessEnabled,
                    onCheckedChange = {
                        viewModel.setGestureSettings(
                            brightness = it,
                            volume = prefs.gestureVolumeEnabled,
                            seek = prefs.gestureSeekEnabled,
                            skipSec = prefs.doubleTapSkipSeconds
                        )
                    }
                )
                ToggleRow(
                    title = "Right-Edge Volume Swipe",
                    subtitle = "Slide up/down on right side to adjust media volume",
                    checked = prefs.gestureVolumeEnabled,
                    onCheckedChange = {
                        viewModel.setGestureSettings(
                            brightness = prefs.gestureBrightnessEnabled,
                            volume = it,
                            seek = prefs.gestureSeekEnabled,
                            skipSec = prefs.doubleTapSkipSeconds
                        )
                    }
                )
                ToggleRow(
                    title = "Horizontal Precision Seek",
                    subtitle = "Swipe left/right anywhere to scrub with timecode preview",
                    checked = prefs.gestureSeekEnabled,
                    onCheckedChange = {
                        viewModel.setGestureSettings(
                            brightness = prefs.gestureBrightnessEnabled,
                            volume = prefs.gestureVolumeEnabled,
                            seek = it,
                            skipSec = prefs.doubleTapSkipSeconds
                        )
                    }
                )
                Spacer(Modifier.height(8.dp))
                Text("Double-Tap Skip Interval: ${prefs.doubleTapSkipSeconds}s", style = MaterialTheme.typography.titleSmall)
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

        // Subtitle Defaults
        item {
            SettingsCard(title = "Subtitle Defaults", icon = Icons.Filled.Subtitles) {
                val cfg = prefs.subtitleConfig
                Text("Default Font Size: ${cfg.fontSizeSp.toInt()} sp", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = cfg.fontSizeSp,
                    onValueChange = { viewModel.updateSubtitleConfig(cfg.copy(fontSizeSp = it)) },
                    valueRange = 12f..32f
                )
                Text("Background Opacity: ${(cfg.bgOpacity * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = cfg.bgOpacity,
                    onValueChange = { viewModel.updateSubtitleConfig(cfg.copy(bgOpacity = it)) },
                    valueRange = 0f..1f
                )
            }
        }

        // Private Vault & Storage Management
        item {
            SettingsCard(title = "Privacy & Storage", icon = Icons.Filled.Lock) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.openPrivateVault() }
                        .padding(vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Private Vault Security", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (prefs.vaultSecretHash.isEmpty()) "Not configured yet — tap to set PIN/Pattern/Biometric"
                            else "Active (${prefs.vaultLockType.label}) • ${vaultItems.size} hidden files",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = { viewModel.openPrivateVault() }) {
                        Text("Open")
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Indexed Library & Cache", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${allMedia.size} indexed files • ${FormatUtils.formatFileSize(totalBytes)} • ${history.size} recent entries",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { viewModel.clearPlaybackHistory() },
                        modifier = Modifier.testTag("clear_history_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }
        }

        // About & Developer Card (Musfikur07)
        item(key = "about_developer_card") {
            val badgeInteraction = remember { MutableInteractionSource() }
            SettingsCard(title = "About & Developer", icon = Icons.Filled.Info) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_ms_custom_logo),
                        contentDescription = "MS Player Icon",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(15.dp))
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MS Player v1.0.1",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "All-Format HD/4K Cinema & Audio Suite",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Styled tappable "Developed by Musfikur07" Liquid Glass Badge
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .springPressEffect(badgeInteraction)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF00E5FF).copy(alpha = 0.22f),
                                    Color(0xFF6366F1).copy(alpha = 0.25f),
                                    Color(0xFFD946EF).copy(alpha = 0.22f)
                                )
                            )
                        )
                        .border(
                            width = 1.2.dp,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF00E5FF).copy(alpha = 0.75f),
                                    Color(0xFFA855F7).copy(alpha = 0.75f)
                                )
                            ),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable(interactionSource = badgeInteraction, indication = null) {
                            showDeveloperModal = true
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("developer_badge_musfikur07")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Developed by $DEVELOPER_HANDLE",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    // Musfikur07 Developer Modal with Copy Handle button + Toast confirmation
    if (showDeveloperModal) {
        AlertDialog(
            onDismissRequest = { showDeveloperModal = false },
            shape = RoundedCornerShape(26.dp),
            icon = {
                Image(
                    painter = painterResource(id = R.drawable.ic_ms_custom_logo),
                    contentDescription = "MS Player Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
            },
            title = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = DEVELOPER_HANDLE,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Creator of MS Player v1.0.1",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp)
                    ) {
                        Text(
                            text = "@$DEVELOPER_HANDLE",
                            style = MonoTimecodeStyle,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Developer Handle", DEVELOPER_HANDLE))
                        showDeveloperModal = false
                        viewModel.emitMessage("Copied \"$DEVELOPER_HANDLE\" to clipboard")
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("copy_developer_handle_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Handle")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeveloperModal = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    shape = CircleShape,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String = ""
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (tag.isNotEmpty()) Modifier.testTag(tag) else Modifier
        )
    }
}
