package com.example.ui.screens

import android.content.Context
import android.media.AudioManager
import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.prefs.KeyRowPreset
import com.example.data.prefs.KeyboardLayoutMode
import com.example.data.prefs.KeyboardPreferences
import com.example.keyboard.model.KeyboardThemeCatalog
import com.example.keyboard.model.LanguageCatalog
import kotlin.math.roundToInt

@Composable
fun ThemeSelectionSettingsCard(
    prefs: KeyboardPreferences,
    onSelectTheme: (String) -> Unit,
    onToggleKeyBorders: (Boolean) -> Unit,
    onNavigateToThemes: () -> Unit
) {
    val activeTheme = remember(prefs.activeThemeId) {
        KeyboardThemeCatalog.getById(prefs.activeThemeId)
    }
    val featuredThemes = remember { KeyboardThemeCatalog.allThemes.take(14) }

    ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Theme Selections", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (prefs.activeThemeId == "custom_photo") {
                            "Custom Photo Theme active"
                        } else {
                            "${activeTheme.name} • ${activeTheme.category.label}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Live Mini Keyboard Theme Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(activeTheme.bgStart, activeTheme.bgEnd)))
                    .padding(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P").forEach { k ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(24.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(activeTheme.keyBg)
                                    .then(
                                        if (prefs.showKeyBorders) Modifier.border(
                                            0.5.dp,
                                            activeTheme.keyText.copy(alpha = 0.16f),
                                            RoundedCornerShape(5.dp)
                                        ) else Modifier
                                    )
                            ) {
                                Text(k, color = activeTheme.keyText, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(22.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(activeTheme.specialKeyBg)
                        ) {
                            Text("?123", color = activeTheme.specialKeyText, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(3.5f)
                                .height(22.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(activeTheme.keyBg)
                        ) {
                            Text("Encodal SwiftKey", color = activeTheme.keyText.copy(alpha = 0.72f), fontSize = 9.sp)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(22.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(activeTheme.accent)
                        ) {
                            Text("↵", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Quick Theme Swatches
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                featuredThemes.forEach { spec ->
                    val isSelected = spec.id == prefs.activeThemeId
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(68.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectTheme(spec.id) }
                            .padding(vertical = 4.dp)
                            .testTag("settings_theme_swatch_${spec.id}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(spec.bgStart, spec.accent)))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected theme",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = spec.name,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            SettingsToggleRow(
                title = "Show Key Borders",
                checked = prefs.showKeyBorders,
                onCheckedChange = onToggleKeyBorders
            )

            OutlinedButton(
                onClick = onNavigateToThemes,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_browse_themes_btn")
            ) {
                Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Browse All 100+ Themes & Photo Art")
            }
        }
    }
}

@Composable
fun SoundAndVibrationSettingsCard(
    prefs: KeyboardPreferences,
    onToggleHaptic: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onHapticLevelChange: (Int) -> Unit,
    onSoundVolumeChange: (Float) -> Unit,
    onLongPressDelayChange: (Int) -> Unit
) {
    val view = LocalView.current
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Vibration, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text("Sound & Vibration Feedback", style = MaterialTheme.typography.titleMedium)
            }

            SettingsToggleRow(
                title = "Haptic Keypress Vibration",
                checked = prefs.hapticOnKeypress,
                onCheckedChange = onToggleHaptic
            )

            AnimatedVisibility(visible = prefs.hapticOnKeypress) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Vibration Strength",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(1 to "Light", 2 to "Medium", 3 to "Strong").forEach { (level, label) ->
                            FilterChip(
                                selected = prefs.hapticIntensityLevel == level,
                                onClick = {
                                    onHapticLevelChange(level)
                                    val constant = when (level) {
                                        1 -> HapticFeedbackConstants.CLOCK_TICK
                                        3 -> HapticFeedbackConstants.VIRTUAL_KEY
                                        else -> HapticFeedbackConstants.KEYBOARD_TAP
                                    }
                                    view.performHapticFeedback(constant)
                                },
                                label = { Text(label) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_haptic_level_$level")
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            SettingsToggleRow(
                title = "Keypress Sound Effects",
                checked = prefs.soundOnKeypress,
                onCheckedChange = onToggleSound
            )

            AnimatedVisibility(visible = prefs.soundOnKeypress) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Keypress Sound Volume: ${(prefs.soundVolume * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Slider(
                        value = prefs.soundVolume,
                        onValueChange = onSoundVolumeChange,
                        valueRange = 0.1f..1.0f,
                        modifier = Modifier.testTag("settings_sound_volume_slider")
                    )
                }
            }

            HorizontalDivider()

            Text(
                text = "Long-Press Symbol Delay: ${prefs.longPressDelayMs} ms",
                style = MaterialTheme.typography.bodyMedium
            )
            Slider(
                value = prefs.longPressDelayMs.coerceIn(0, 500).toFloat(),
                onValueChange = { onLongPressDelayChange(it.roundToInt()) },
                valueRange = 0f..500f,
                modifier = Modifier.testTag("settings_long_press_slider")
            )

            Button(
                onClick = {
                    if (prefs.hapticOnKeypress) {
                        val constant = when (prefs.hapticIntensityLevel) {
                            1 -> HapticFeedbackConstants.CLOCK_TICK
                            3 -> HapticFeedbackConstants.VIRTUAL_KEY
                            else -> HapticFeedbackConstants.KEYBOARD_TAP
                        }
                        view.performHapticFeedback(constant)
                    }
                    if (prefs.soundOnKeypress) {
                        if (audioManager != null) {
                            audioManager.playSoundEffect(AudioManager.FX_KEY_CLICK, prefs.soundVolume)
                        } else {
                            view.playSoundEffect(SoundEffectConstants.CLICK)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_test_feedback_btn")
            ) {
                Icon(Icons.Default.TouchApp, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Tap to Test Key Feedback")
            }
        }
    }
}

@Composable
fun KeyboardPreferencesSettingsCard(
    prefs: KeyboardPreferences,
    onHeightScaleChange: (Float) -> Unit,
    onWidthScaleChange: (Float) -> Unit = {},
    onResetSize: () -> Unit = {},
    onLaunchInteractiveResize: (() -> Unit)? = null,
    onLayoutModeChange: (KeyboardLayoutMode) -> Unit,
    onKeyRowPresetChange: (KeyRowPreset) -> Unit,
    onUpdateToggles: (
        showNumberRow: Boolean?,
        showArrowKeys: Boolean?,
        swipeToType: Boolean?,
        autoCorrect: Boolean?,
        autoCap: Boolean?,
        doubleSpacePeriod: Boolean?,
        emojiPredictions: Boolean?,
        quickEmojiStrip: Boolean?
    ) -> Unit,
    onNavigateToLanguages: () -> Unit,
    onToggleAlternateSymbolRow: (Boolean) -> Unit = {}
) {
    val activeLanguageNames = remember(prefs.activeLanguageCodes) {
        prefs.activeLanguageCodes.map { LanguageCatalog.getByCode(it).displayName }
    }

    ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Keyboard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text("Layout & Keys", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (onLaunchInteractiveResize != null) {
                    OutlinedButton(
                        onClick = onLaunchInteractiveResize,
                        modifier = Modifier.testTag("settings_select_size_btn")
                    ) {
                        Text("Select size", fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Height: ${(prefs.heightScale * 100).toInt()}% • Width: ${(prefs.keyboardWidthScale * 100).toInt()}%",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Reset",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onResetSize)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Slider(
                value = prefs.heightScale,
                onValueChange = onHeightScaleChange,
                valueRange = 0.78f..1.35f
            )
            Slider(
                value = prefs.keyboardWidthScale,
                onValueChange = onWidthScaleChange,
                valueRange = 0.72f..1.0f
            )

            Text("Key Row Layout", style = MaterialTheme.typography.labelLarge)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                KeyRowPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = prefs.keyRowPreset == preset,
                        onClick = { onKeyRowPresetChange(preset) },
                        label = { Text(preset.label) }
                    )
                }
            }

            Text("Layout Mode", style = MaterialTheme.typography.labelLarge)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                KeyboardLayoutMode.entries.forEach { mode ->
                    FilterChip(
                        selected = prefs.layoutMode == mode,
                        onClick = { onLayoutModeChange(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            SettingsToggleRow("Number Row", prefs.showNumberRow) {
                onUpdateToggles(it, null, null, null, null, null, null, null)
            }
            SettingsToggleRow("Alternate Symbol Row", prefs.showAlternateSymbolRow) {
                onToggleAlternateSymbolRow(it)
            }
            SettingsToggleRow("Quick Emoji Strip", prefs.showQuickEmojiStrip) {
                onUpdateToggles(null, null, null, null, null, null, null, it)
            }
            SettingsToggleRow("Cursor Arrow Keys", prefs.showArrowKeys) {
                onUpdateToggles(null, it, null, null, null, null, null, null)
            }
            SettingsToggleRow("Swipe-to-Type (Flow)", prefs.swipeToTypeEnabled) {
                onUpdateToggles(null, null, it, null, null, null, null, null)
            }
            SettingsToggleRow("Smart Autocorrect", prefs.autoCorrectEnabled) {
                onUpdateToggles(null, null, null, it, null, null, null, null)
            }
            SettingsToggleRow("Auto-Capitalize Sentences", prefs.autoCapitalizeEnabled) {
                onUpdateToggles(null, null, null, null, it, null, null, null)
            }
            SettingsToggleRow("Double-Space Period", prefs.doubleSpacePeriod) {
                onUpdateToggles(null, null, null, null, null, it, null, null)
            }
            SettingsToggleRow("Adaptive Emoji Predictions", prefs.emojiPredictionsEnabled) {
                onUpdateToggles(null, null, null, null, null, null, it, null)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Active Languages (${activeLanguageNames.size}/5)",
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                activeLanguageNames.forEach { langName ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = langName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = onNavigateToLanguages,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_manage_languages_btn")
            ) {
                Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Manage 700+ Multilingual Keyboards")
            }
        }
    }
}

@Composable
internal fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
