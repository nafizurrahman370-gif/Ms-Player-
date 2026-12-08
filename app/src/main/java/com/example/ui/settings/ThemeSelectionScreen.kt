package com.example.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentPalette
import com.example.data.model.AppFontStyle
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.AlabasterCanvas
import com.example.ui.theme.AlabasterSurface
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.SlateWhite
import com.example.ui.theme.previewFontFamilyFor
import com.msplayer.shared.ThemeMode

/**
 * Dedicated Theme Selection Screen (Me -> Appearance -> Theme) supporting
 * Light Mode, Dark Mode, and System Default with immediate live preview & DataStore persistence.
 */
@Composable
fun ThemeSelectionScreen(
    selectedMode: ThemeMode,
    selectedAccent: AccentPalette,
    selectedFont: AppFontStyle = AppFontStyle.POPPINS,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccent: (AccentPalette) -> Unit,
    onSelectFont: (AppFontStyle) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val systemDark = isSystemInDarkTheme()

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .testTag("theme_selection_screen")
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
        ) {
            item(key = "theme_header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("theme_screen_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Appearance")
                    }
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "Theme & Appearance",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Changes apply immediately across every screen and dialog",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Three-mode Theme Selector Cards (Light, Dark, System Default)
            item(key = "theme_mode_cards") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ThemeOptionCard(
                        mode = ThemeMode.LIGHT,
                        icon = Icons.Filled.LightMode,
                        selected = selectedMode == ThemeMode.LIGHT,
                        previewDark = false,
                        accent = selectedAccent,
                        statusHint = "Crisp bright studio theme",
                        onClick = { onSelectThemeMode(ThemeMode.LIGHT) }
                    )
                    ThemeOptionCard(
                        mode = ThemeMode.DARK,
                        icon = Icons.Filled.DarkMode,
                        selected = selectedMode == ThemeMode.DARK,
                        previewDark = true,
                        accent = selectedAccent,
                        statusHint = "Deep obsidian studio dark theme",
                        onClick = { onSelectThemeMode(ThemeMode.DARK) }
                    )
                    ThemeOptionCard(
                        mode = ThemeMode.SYSTEM,
                        icon = Icons.Filled.BrightnessAuto,
                        selected = selectedMode == ThemeMode.SYSTEM,
                        previewDark = systemDark,
                        accent = selectedAccent,
                        statusHint = if (systemDark) "Currently following device Dark theme" else "Currently following device Light theme",
                        onClick = { onSelectThemeMode(ThemeMode.SYSTEM) }
                    )
                }
            }

            // Accent Color Palette Swatches
            item(key = "theme_accent_card") {
                LiquidGlassCard(shape = RoundedCornerShape(22.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Accent Color Palette",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Active: ${selectedAccent.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AccentPalette.entries.forEach { palette ->
                                val isSelected = selectedAccent == palette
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
                                        .clickable { onSelectAccent(palette) }
                                        .testTag("theme_screen_accent_${palette.name.lowercase()}")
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
                    }
                }
            }

            // App Font Style Card with Live Typeface Previews
            item(key = "theme_font_card") {
                LiquidGlassCard(shape = RoundedCornerShape(22.dp)) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "App Font Style",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Active: ${selectedFont.label} — applies across every screen",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        AppFontStyle.entries.forEach { fontStyle ->
                            val isSelected = selectedFont == fontStyle
                            val previewFamily = previewFontFamilyFor(fontStyle)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        }
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSelectFont(fontStyle) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("theme_screen_font_${fontStyle.name.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                ) {
                                    Text(
                                        text = "Aa",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = previewFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = fontStyle.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = previewFamily,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = fontStyle.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = previewFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { onSelectFont(fontStyle) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeOptionCard(
    mode: ThemeMode,
    icon: ImageVector,
    selected: Boolean,
    previewDark: Boolean,
    accent: AccentPalette,
    statusHint: String,
    onClick: () -> Unit
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = borderColor,
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onClick)
            .testTag("theme_option_${mode.name.lowercase()}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Mini live UI preview swatch
            val previewBg = if (previewDark) ObsidianCanvas else AlabasterCanvas
            val previewCard = if (previewDark) ObsidianSurfaceHigh else AlabasterSurface
            val previewText = if (previewDark) SlateWhite else InkPrimary
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(previewBg)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(6.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(accent.primaryHex))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(previewCard)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.5f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(previewText.copy(alpha = 0.45f))
                    )
                }
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = statusHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            RadioButton(
                selected = selected,
                onClick = onClick
            )
        }
    }
}
