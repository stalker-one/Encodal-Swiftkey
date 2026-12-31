package com.example.ui.screens

import android.content.Context
import android.media.AudioManager
import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.example.keyboard.audio.KeySoundProfile
import com.example.keyboard.audio.KeySoundType
import com.example.keyboard.audio.MechanicalKeyFeedbackEngine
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
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.SwiftKeyCobalt
import com.example.ui.theme.SwiftKeyIndigo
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

    SettingsGroupSurface {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                SettingsTonalIconBadge(icon = Icons.Default.Palette, tintColor = SwiftKeyCobalt)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Theme Selections", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
                    .clip(RoundedCornerShape(16.dp))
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
                                    .height(25.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(activeTheme.keyBg)
                                    .then(
                                        if (prefs.showKeyBorders) Modifier.border(
                                            0.5.dp,
                                            activeTheme.keyText.copy(alpha = 0.16f),
                                            RoundedCornerShape(6.dp)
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
                                .height(23.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(activeTheme.specialKeyBg)
                        ) {
                            Text("?123", color = activeTheme.specialKeyText, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(3.5f)
                                .height(23.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(activeTheme.keyBg)
                        ) {
                            Text("Encodal SwiftKey", color = activeTheme.keyText.copy(alpha = 0.72f), fontSize = 9.sp)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(23.dp)
                                .clip(RoundedCornerShape(6.dp))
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

            SettingsGroupDivider()

            ModernSettingSwitchRow(
                title = "Show Key Borders",
                subtitle = "Define key edges cleanly on light, dark, and photo backgrounds",
                checked = prefs.showKeyBorders,
                onCheckedChange = onToggleKeyBorders
            )

            OutlinedButton(
                onClick = onNavigateToThemes,
                shape = RoundedCornerShape(14.dp),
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
    onLongPressDelayChange: (Int) -> Unit,
    onSoundProfileChange: (String) -> Unit = {}
) {
    val view = LocalView.current
    val context = LocalContext.current
    val selectedProfile = remember(prefs.soundProfile) { KeySoundProfile.fromId(prefs.soundProfile) }
    val feedbackEngine = remember(context) { MechanicalKeyFeedbackEngine(context) }

    LaunchedEffect(selectedProfile) {
        feedbackEngine.prepareProfile(selectedProfile)
    }

    DisposableEffect(feedbackEngine) {
        onDispose { feedbackEngine.release() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsCategoryHeader("Touch & Haptics", badge = if (prefs.hapticOnKeypress) "Active" else "Off")
        SettingsGroupSurface {
            ModernSettingSwitchRow(
                title = "Haptic Keypress Vibration",
                subtitle = "Crisp instant tactile click on finger touch-down",
                checked = prefs.hapticOnKeypress,
                icon = Icons.Default.Vibration,
                tintColor = SwiftKeyCobalt,
                onCheckedChange = onToggleHaptic
            )

            AnimatedVisibility(visible = prefs.hapticOnKeypress) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                ) {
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
                                    feedbackEngine.playFeedback(
                                        view = view,
                                        hapticEnabled = true,
                                        hapticIntensityLevel = level,
                                        soundEnabled = false,
                                        soundVolume = prefs.soundVolume,
                                        soundProfile = selectedProfile,
                                        type = KeySoundType.LETTER
                                    )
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
        }

        SettingsCategoryHeader("Keypress Audio", badge = if (prefs.soundOnKeypress) "${(prefs.soundVolume * 100).roundToInt()}%" else "Muted")
        SettingsGroupSurface {
            ModernSettingSwitchRow(
                title = "Keypress Sound Effects",
                subtitle = "Low-latency mechanical tap audio on key press",
                checked = prefs.soundOnKeypress,
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                tintColor = SwiftKeyIndigo,
                onCheckedChange = onToggleSound
            )

            AnimatedVisibility(visible = prefs.soundOnKeypress) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                ) {
                    Text(
                        text = "Mechanical Switch Profile",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        KeySoundProfile.entries.forEach { profile ->
                            FilterChip(
                                selected = selectedProfile == profile,
                                onClick = {
                                    onSoundProfileChange(profile.id)
                                    feedbackEngine.playFeedback(
                                        view = view,
                                        hapticEnabled = prefs.hapticOnKeypress,
                                        hapticIntensityLevel = prefs.hapticIntensityLevel,
                                        soundEnabled = true,
                                        soundVolume = prefs.soundVolume,
                                        soundProfile = profile,
                                        type = KeySoundType.LETTER
                                    )
                                },
                                label = { Text(profile.label, maxLines = 1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_sound_profile_${profile.id}")
                            )
                        }
                    }
                    Text(
                        text = selectedProfile.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Keypress Sound Volume",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "${(prefs.soundVolume * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Slider(
                        value = prefs.soundVolume,
                        onValueChange = onSoundVolumeChange,
                        valueRange = 0.1f..1.0f,
                        modifier = Modifier.testTag("settings_sound_volume_slider")
                    )
                }
            }
        }

        SettingsCategoryHeader("Long-Press Timing", badge = "${prefs.longPressDelayMs} ms")
        SettingsGroupSurface {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SettingsTonalIconBadge(icon = Icons.Default.Timer, tintColor = AccentEmerald)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Long-Press Symbol Delay",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Set 0–500 ms for instant or deliberate accent & symbol popups",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AccentEmerald.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${prefs.longPressDelayMs} ms",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = AccentEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(0, 150, 300, 500).forEach { presetMs ->
                        FilterChip(
                            selected = prefs.longPressDelayMs == presetMs,
                            onClick = { onLongPressDelayChange(presetMs) },
                            label = { Text("${presetMs}ms", maxLines = 1) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_long_press_preset_$presetMs")
                        )
                    }
                }

                Slider(
                    value = prefs.longPressDelayMs.coerceIn(0, 500).toFloat(),
                    onValueChange = { onLongPressDelayChange(it.roundToInt()) },
                    valueRange = 0f..500f,
                    modifier = Modifier.testTag("settings_long_press_slider")
                )

                Button(
                    onClick = {
                        feedbackEngine.playFeedback(
                            view = view,
                            hapticEnabled = prefs.hapticOnKeypress,
                            hapticIntensityLevel = prefs.hapticIntensityLevel,
                            soundEnabled = prefs.soundOnKeypress,
                            soundVolume = prefs.soundVolume,
                            soundProfile = selectedProfile,
                            type = KeySoundType.SPACEBAR
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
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

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsCategoryHeader("Size & Ergonomics", badge = "${(prefs.heightScale * 100).toInt()}% H")
        SettingsGroupSurface {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    SettingsTonalIconBadge(icon = Icons.Default.AspectRatio, tintColor = SwiftKeyCobalt)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Keyboard Sizing", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Height ${(prefs.heightScale * 100).toInt()}% • Width ${(prefs.keyboardWidthScale * 100).toInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onResetSize) { Text("Reset") }
                }

                if (onLaunchInteractiveResize != null) {
                    OutlinedButton(
                        onClick = onLaunchInteractiveResize,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_select_size_btn")
                    ) {
                        Icon(Icons.Default.Keyboard, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Select size interactively")
                    }
                }

                Text("Height Scale", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = prefs.heightScale,
                    onValueChange = onHeightScaleChange,
                    valueRange = 0.78f..1.35f
                )
                Text("Width Scale", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = prefs.keyboardWidthScale,
                    onValueChange = onWidthScaleChange,
                    valueRange = 0.72f..1.0f
                )
            }
        }

        SettingsCategoryHeader("Key Arrangement & Rows")
        SettingsGroupSurface {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    val activeChips = buildList {
                        add(prefs.layoutMode.label)
                        add(prefs.keyRowPreset.label)
                        if (prefs.showNumberRow) add("Number Row")
                        if (prefs.showAlternateSymbolRow) add("Symbol Row")
                        if (prefs.showArrowKeys) add("Arrow Keys")
                    }
                    activeChips.forEach { chip ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = chip,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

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
            }
        }

        SettingsCategoryHeader("Extra Rows & Smart Behavior")
        SettingsGroupSurface {
            ModernSettingSwitchRow(
                title = "Number Row",
                subtitle = "Keep digits 1–0 pinned above letter keys",
                checked = prefs.showNumberRow,
                icon = Icons.Default.ViewWeek,
                tintColor = SwiftKeyCobalt
            ) { onUpdateToggles(it, null, null, null, null, null, null, null) }
            SettingsGroupDivider()
            ModernSettingSwitchRow(
                title = "Alternate Symbol Row",
                subtitle = "Quick-access row for @ # $ % & - + ( ) /",
                checked = prefs.showAlternateSymbolRow,
                icon = Icons.Default.Tune,
                tintColor = SwiftKeyIndigo
            ) { onToggleAlternateSymbolRow(it) }
            SettingsGroupDivider()
            ModernSettingSwitchRow(
                title = "Quick Emoji Strip",
                subtitle = "Pin favorite emojis directly above keys",
                checked = prefs.showQuickEmojiStrip,
                icon = Icons.Default.EmojiEmotions,
                tintColor = AccentEmerald
            ) { onUpdateToggles(null, null, null, null, null, null, null, it) }
            SettingsGroupDivider()
            ModernSettingSwitchRow(
                title = "Cursor Arrow Keys",
                subtitle = "Add directional cursor arrows below the spacebar",
                checked = prefs.showArrowKeys,
                icon = Icons.Default.Keyboard,
                tintColor = SwiftKeyCobalt
            ) { onUpdateToggles(null, it, null, null, null, null, null, null) }
            SettingsGroupDivider()
            ModernSettingSwitchRow(
                title = "Swipe-to-Type (Flow)",
                subtitle = "Glide continuously from key to key",
                checked = prefs.swipeToTypeEnabled,
                icon = Icons.Default.Gesture,
                tintColor = SwiftKeyIndigo
            ) { onUpdateToggles(null, null, it, null, null, null, null, null) }
            SettingsGroupDivider()
            ModernSettingSwitchRow(
                title = "Smart Autocorrect",
                subtitle = "Fix typos with proximity-aware predictions",
                checked = prefs.autoCorrectEnabled,
                icon = Icons.Default.AutoFixHigh,
                tintColor = AccentEmerald
            ) { onUpdateToggles(null, null, null, it, null, null, null, null) }
            SettingsGroupDivider()
            ModernSettingSwitchRow(
                title = "Auto-Capitalize Sentences",
                checked = prefs.autoCapitalizeEnabled,
                icon = Icons.Default.TextFields,
                tintColor = SwiftKeyCobalt
            ) { onUpdateToggles(null, null, null, null, it, null, null, null) }
            SettingsGroupDivider()
            ModernSettingSwitchRow(
                title = "Double-Space Period",
                checked = prefs.doubleSpacePeriod,
                icon = Icons.Default.SpaceBar,
                tintColor = SwiftKeyIndigo
            ) { onUpdateToggles(null, null, null, null, null, it, null, null) }
            SettingsGroupDivider()
            ModernSettingSwitchRow(
                title = "Adaptive Emoji Predictions",
                checked = prefs.emojiPredictionsEnabled,
                icon = Icons.Default.EmojiEmotions,
                tintColor = AccentEmerald
            ) { onUpdateToggles(null, null, null, null, null, null, it, null) }
        }

        SettingsCategoryHeader("Multilingual Keyboards", badge = "${activeLanguageNames.size}/5 Active")
        SettingsGroupSurface {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 6.dp)) {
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
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = onNavigateToLanguages,
                    shape = RoundedCornerShape(14.dp),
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
}

@Composable
internal fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ModernSettingSwitchRow(
        title = title,
        checked = checked,
        onCheckedChange = onCheckedChange
    )
}
