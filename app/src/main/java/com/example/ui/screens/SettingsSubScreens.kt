package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardCapslock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.SwipeRightAlt
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.LearnedWordEntity
import com.example.data.prefs.KeyboardPreferences
import com.example.data.prefs.SpacebarBehavior
import com.example.ui.SwiftKeyViewModel
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.SwiftKeyCobalt
import com.example.ui.theme.SwiftKeyIndigo

internal enum class SettingsSection {
    HUB,
    ACCOUNT,
    TYPING,
    EMOJI,
    CLIPBOARD,
    RICH_INPUT,
    LAYOUT_KEYS,
    SOUND_VIBRATION,
    PRIVACY
}

@Composable
internal fun SubScreenHeader(
    title: String,
    onBack: () -> Unit
) {
    ModernSubScreenTopBar(title = title, onBack = onBack)
}

@Composable
internal fun SettingSwitchDescriptionRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTagName: String,
    onCheckedChange: (Boolean) -> Unit
) {
    ModernSettingSwitchRow(
        title = title,
        subtitle = subtitle,
        checked = checked,
        testTagName = testTagName,
        onCheckedChange = onCheckedChange
    )
}

@Composable
internal fun TypingSettingsSubScreen(
    prefs: KeyboardPreferences,
    learnedWords: List<LearnedWordEntity>,
    viewModel: SwiftKeyViewModel,
    onShowSnackbar: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var showPhysicalKeyboardDialog by remember { mutableStateOf(false) }
    var showClearTypingDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val clearTypingAuthLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.clearPersonalDictionary()
            onShowSnackbar("Cleared local typing data")
        } else {
            onShowSnackbar("Authentication cancelled. Typing data was not deleted.")
        }
    }
    var showSpacebarDialog by remember { mutableStateOf(false) }

    SettingsBackdropContainer(modifier = Modifier.testTag("settings_typing_screen")) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            ModernSubScreenTopBar(
                title = "Typing",
                subtitle = "Zero-latency suggestions, autocorrect & Flow gestures",
                onBack = onBack
            )

            SettingsCategoryHeader("Smart Engine", badge = if (prefs.autoCorrectEnabled) "Fast Auto" else "Manual")
            SettingsGroupSurface {
                ModernSettingSwitchRow(
                    title = "Transliteration enabled",
                    subtitle = "Latin script will suggest & convert to your language as you type",
                    checked = prefs.transliterationEnabled,
                    icon = Icons.Default.Translate,
                    tintColor = SwiftKeyCobalt,
                    testTagName = "typing_transliteration"
                ) { viewModel.updateToggles(transliterationEnabled = it) }
                SettingsGroupDivider()
                ModernSettingSwitchRow(
                    title = "Autocorrect",
                    subtitle = "Words will be corrected to the middle prediction as you type",
                    checked = prefs.autoCorrectEnabled,
                    icon = Icons.Default.AutoFixHigh,
                    tintColor = AccentEmerald,
                    testTagName = "typing_autocorrect"
                ) { viewModel.updateToggles(autoCorrectEnabled = it) }
                SettingsGroupDivider()
                ModernSettingSwitchRow(
                    title = "Undo autocorrect on backspace",
                    subtitle = "Backspacing after an autocorrection will return original text",
                    checked = prefs.undoAutocorrectOnBackspace,
                    icon = Icons.Default.Restore,
                    tintColor = SwiftKeyIndigo,
                    testTagName = "typing_undo_autocorrect"
                ) { viewModel.updateToggles(undoAutocorrectOnBackspace = it) }
                SettingsGroupDivider()
                ModernSettingSwitchRow(
                    title = "Inline spelling suggestions",
                    subtitle = "Highlight misspelled words with tap-to-correct candidates in the bar",
                    checked = prefs.inlineSpellingEnabled,
                    icon = Icons.Default.Spellcheck,
                    tintColor = AccentEmerald,
                    testTagName = "typing_inline_spelling"
                ) { viewModel.updateToggles(inlineSpellingEnabled = it) }
                SettingsGroupDivider()
                ModernSettingSwitchRow(
                    title = "Grammar check suggestions",
                    subtitle = "On-device English capitalization, spacing, and agreement chips (skips passwords)",
                    checked = prefs.grammarCheckEnabled,
                    icon = Icons.Default.Spellcheck,
                    tintColor = SwiftKeyCobalt,
                    testTagName = "typing_grammar_check"
                ) { viewModel.updateToggles(grammarCheckEnabled = it) }
            }

            SettingsCategoryHeader("Spacebar & Punctuation")
            SettingsGroupSurface {
                ModernSettingSwitchRow(
                    title = "Quick prediction insert",
                    subtitle = "Tapping the spacebar will insert the middle prediction, even when you haven't started the next word",
                    checked = prefs.quickPredictionInsert,
                    icon = Icons.Default.Bolt,
                    tintColor = AccentEmerald,
                    testTagName = "typing_quick_pred"
                ) { viewModel.updateToggles(quickPredictionInsert = it) }
                SettingsGroupDivider()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showSpacebarDialog = true }
                        .padding(vertical = 10.dp, horizontal = 4.dp)
                        .testTag("typing_spacebar_behavior")
                ) {
                    SettingsTonalIconBadge(icon = Icons.Default.SpaceBar, tintColor = SwiftKeyCobalt)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Spacebar behavior", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${prefs.spacebarBehavior.label} — ${prefs.spacebarBehavior.description}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                SettingsGroupDivider()
                ModernSettingSwitchRow(
                    title = "Quick period",
                    subtitle = "Double tapping the spacebar will insert a period",
                    checked = prefs.doubleSpacePeriod,
                    icon = Icons.Default.SpaceBar,
                    tintColor = SwiftKeyIndigo,
                    testTagName = "typing_quick_period"
                ) { viewModel.updateToggles(doubleSpacePeriod = it) }
                SettingsGroupDivider()
                ModernSettingSwitchRow(
                    title = "Auto capitalize",
                    subtitle = "Automatically capitalize after punctuation",
                    checked = prefs.autoCapitalizeEnabled,
                    icon = Icons.Default.KeyboardCapslock,
                    tintColor = SwiftKeyCobalt,
                    testTagName = "typing_auto_cap"
                ) { viewModel.updateToggles(autoCapitalizeEnabled = it) }
                SettingsGroupDivider()
                ModernSettingSwitchRow(
                    title = "Auto space",
                    subtitle = "Automatically insert spaces with punctuation",
                    checked = prefs.autoSpaceAfterPunctuation,
                    icon = Icons.Default.SpaceBar,
                    tintColor = AccentEmerald,
                    testTagName = "typing_auto_space"
                ) { viewModel.updateToggles(autoSpaceAfterPunctuation = it) }
            }

            SettingsCategoryHeader("Gestures & Flow")
            SettingsGroupSurface {
                ModernSettingSwitchRow(
                    title = "Cursor control",
                    subtitle = "Tap and hold the spacebar to move the cursor",
                    checked = prefs.spacebarCursorControl,
                    icon = Icons.Default.SwipeRightAlt,
                    tintColor = SwiftKeyCobalt,
                    testTagName = "typing_cursor_control"
                ) { viewModel.updateToggles(spacebarCursorControl = it) }
                SettingsGroupDivider()
                ModernSettingSwitchRow(
                    title = "Quick delete",
                    subtitle = "Slide left from the DELETE key to delete whole words",
                    checked = prefs.quickDeleteEnabled,
                    icon = Icons.AutoMirrored.Filled.Backspace,
                    tintColor = AccentCoral,
                    testTagName = "typing_quick_delete"
                ) { viewModel.updateToggles(quickDeleteEnabled = it) }
                SettingsGroupDivider()
                ModernSettingSwitchRow(
                    title = "Gesture input (Flow)",
                    subtitle = "Glide smoothly from key to key to type words",
                    checked = prefs.swipeToTypeEnabled,
                    icon = Icons.Default.Gesture,
                    tintColor = SwiftKeyIndigo,
                    testTagName = "typing_gesture_flow"
                ) { viewModel.updateToggles(swipeToTypeEnabled = it) }
                SettingsGroupDivider()
                ModernSettingSwitchRow(
                    title = "Show predictions after Flow",
                    subtitle = "Add a space and show predictions after gesture input",
                    checked = prefs.showPredictionsAfterFlow,
                    icon = Icons.Default.Bolt,
                    tintColor = AccentEmerald,
                    testTagName = "typing_preds_after_flow"
                ) { viewModel.updateToggles(showPredictionsAfterFlow = it) }
                SettingsGroupDivider()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showPhysicalKeyboardDialog = true }
                        .padding(vertical = 10.dp, horizontal = 4.dp)
                        .testTag("typing_physical_keyboard")
                ) {
                    SettingsTonalIconBadge(icon = Icons.Default.Keyboard, tintColor = SwiftKeyCobalt)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Physical keyboard", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Adjust behavior when using a connected Bluetooth or USB keyboard. Does not affect on-screen keys.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Default.Info, contentDescription = "Physical keyboard info", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            SettingsCategoryHeader("Personal Dictionary", badge = "${learnedWords.size} words")
            LearnedVocabularyCard(
                learnedWords = learnedWords,
                onAddWord = { word ->
                    viewModel.addCustomLearnedSlang(word)
                    onShowSnackbar("Word learned!")
                },
                onDeleteWord = viewModel::deleteLearnedWord,
                onResetAll = {
                    showClearTypingDialog = true
                }
            )

            SettingsGroupSurface {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showClearTypingDialog = true }
                        .padding(vertical = 10.dp, horizontal = 4.dp)
                        .testTag("typing_clear_data")
                ) {
                    SettingsTonalIconBadge(icon = Icons.Default.Delete, tintColor = AccentCoral)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Clear typing data",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Remove personal words and phrases you taught Encodal SwiftKey",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showPhysicalKeyboardDialog) {
        AlertDialog(
            onDismissRequest = { showPhysicalKeyboardDialog = false },
            title = { Text("Physical keyboard") },
            text = {
                Text("When a hardware keyboard is attached, autocorrect, transliteration, and multilingual layouts remain active while the on-screen keyboard hides automatically.")
            },
            confirmButton = {
                TextButton(onClick = { showPhysicalKeyboardDialog = false }) { Text("OK") }
            }
        )
    }

    if (showClearTypingDialog) {
        AlertDialog(
            onDismissRequest = { showClearTypingDialog = false },
            title = { Text("Clear typing data?") },
            text = { Text("This deletes your locally learned vocabulary and slang phrases.") },
            dismissButton = {
                TextButton(onClick = { showClearTypingDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showClearTypingDialog = false
                        clearTypingAuthLauncher.launch(
                            Intent(context, com.example.security.ClipboardSecurityActivity::class.java)
                        )
                    }
                ) { Text("Clear") }
            }
        )
    }

    if (showSpacebarDialog) {
        AlertDialog(
            onDismissRequest = { showSpacebarDialog = false },
            title = { Text("Spacebar behavior") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SpacebarBehavior.entries.forEach { behavior ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    viewModel.setSpacebarBehavior(behavior)
                                    showSpacebarDialog = false
                                    onShowSnackbar("Spacebar: ${behavior.label}")
                                }
                                .padding(vertical = 4.dp)
                                .testTag("spacebar_behavior_${behavior.name}")
                        ) {
                            RadioButton(
                                selected = prefs.spacebarBehavior == behavior,
                                onClick = {
                                    viewModel.setSpacebarBehavior(behavior)
                                    showSpacebarDialog = false
                                    onShowSnackbar("Spacebar: ${behavior.label}")
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(behavior.label, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    behavior.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showSpacebarDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
internal fun EmojiSettingsSubScreen(
    prefs: KeyboardPreferences,
    viewModel: SwiftKeyViewModel,
    onShowSnackbar: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var showEmojiFontDialog by remember { mutableStateOf(false) }
    val currentFontLabel = if (prefs.emojiFontStyle == "system") {
        "System Default Emoji"
    } else {
        "Latest Google Emoji"
    }

    SettingsBackdropContainer(modifier = Modifier.testTag("settings_emoji_screen")) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            ModernSubScreenTopBar(
                title = "Emoji",
                subtitle = "Smart emoji predictions, quick strip & keyboard keys",
                onBack = onBack
            )

            SettingsCategoryHeader("Emoji Behavior")
            SettingsGroupSurface {
                ModernSettingSwitchRow(
                    title = "Emoji predictions",
                    subtitle = "Emoji will be suggested on the prediction bar",
                    checked = prefs.emojiPredictionsEnabled,
                    icon = Icons.Default.EmojiEmotions,
                    tintColor = AccentEmerald,
                    testTagName = "emoji_predictions_toggle"
                ) { viewModel.updateToggles(emojiPredictionsEnabled = it) }
                SettingsGroupDivider()
                ModernSettingSwitchRow(
                    title = "Dedicated emoji key",
                    subtitle = "Show a dedicated emoji key on the keyboard",
                    checked = prefs.dedicatedEmojiKey,
                    icon = Icons.Default.Keyboard,
                    tintColor = SwiftKeyCobalt,
                    testTagName = "emoji_dedicated_key_toggle"
                ) { viewModel.updateToggles(dedicatedEmojiKey = it) }
                SettingsGroupDivider()
                ModernSettingSwitchRow(
                    title = "Emoji access on enter key",
                    subtitle = "Keep the enter key and access emoji panel by long-pressing enter",
                    checked = prefs.emojiOnEnterKey,
                    icon = Icons.Default.EmojiEmotions,
                    tintColor = SwiftKeyIndigo,
                    testTagName = "emoji_on_enter_toggle"
                ) { viewModel.updateToggles(emojiOnEnterKey = it) }
                SettingsGroupDivider()
                ModernSettingSwitchRow(
                    title = "Quick Emoji Strip",
                    subtitle = "Show your favorite & adaptive emojis directly above the number row",
                    checked = prefs.showQuickEmojiStrip,
                    icon = Icons.Default.Bolt,
                    tintColor = AccentEmerald,
                    testTagName = "emoji_quick_strip_toggle"
                ) { viewModel.updateToggles(showQuickEmojiStrip = it) }
            }

            SettingsCategoryHeader("Emoji Appearance")
            SettingsGroupSurface {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showEmojiFontDialog = true }
                        .padding(vertical = 10.dp, horizontal = 4.dp)
                        .testTag("emoji_font_selector")
                ) {
                    SettingsTonalIconBadge(icon = Icons.Default.Tune, tintColor = SwiftKeyCobalt)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Emoji font", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Select the font used to display emoji in the keyboard ($currentFontLabel)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showEmojiFontDialog) {
        AlertDialog(
            onDismissRequest = { showEmojiFontDialog = false },
            title = { Text("Emoji font") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        "system" to "System Default Emoji",
                        "google" to "Latest Google Emoji"
                    ).forEach { (id, label) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setEmojiFontStyle(id)
                                    showEmojiFontDialog = false
                                    onShowSnackbar("Emoji font set to $label")
                                }
                                .padding(vertical = 6.dp)
                                .testTag("emoji_font_option_$id")
                        ) {
                            RadioButton(
                                selected = prefs.emojiFontStyle == id,
                                onClick = {
                                    viewModel.setEmojiFontStyle(id)
                                    showEmojiFontDialog = false
                                    onShowSnackbar("Emoji font set to $label")
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showEmojiFontDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
internal fun RichInputSubScreen(
    prefs: KeyboardPreferences,
    learnedWords: List<LearnedWordEntity>,
    viewModel: SwiftKeyViewModel,
    onShowSnackbar: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    var showResetDictionaryDialog by remember { mutableStateOf(false) }
    val resetDictionaryAuthLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.clearPersonalDictionary()
            onShowSnackbar("Cleared local typing data")
        } else {
            onShowSnackbar("Authentication cancelled. Typing data was not deleted.")
        }
    }

    SettingsBackdropContainer {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            ModernSubScreenTopBar(
                title = "Rich input & Dictionary",
                subtitle = "Manage learned words and customize your toolbar order",
                onBack = onBack
            )

            SettingsCategoryHeader("Personal Dictionary", badge = "${learnedWords.size} words")
            LearnedVocabularyCard(
                learnedWords = learnedWords,
                onAddWord = { word ->
                    viewModel.addCustomLearnedSlang(word)
                    onShowSnackbar("Word learned!")
                },
                onDeleteWord = viewModel::deleteLearnedWord,
                onResetAll = {
                    showResetDictionaryDialog = true
                }
            )

            SettingsCategoryHeader("Voice Dictation")
            SettingsGroupSurface {
                ModernSettingSwitchRow(
                    title = "Rambler Smart Voice Typing",
                    subtitle = "Removes filler words (uh, um), handles mid-sentence corrections, and locks dictation to your active keyboard language",
                    checked = prefs.ramblerVoiceEnabled,
                    icon = Icons.Default.Mic,
                    tintColor = SwiftKeyCobalt,
                    testTagName = "settings_rambler_voice_toggle",
                    onCheckedChange = { viewModel.setRamblerVoiceEnabled(it) }
                )
            }

            SettingsCategoryHeader("Productivity Toolbar")
            SettingsGroupSurface {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        SettingsTonalIconBadge(icon = Icons.Default.Tune, tintColor = SwiftKeyIndigo)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Top Toolbar Order",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = viewModel::resetToolbarOrder) { Text("Reset") }
                    }
                    Spacer(Modifier.height(4.dp))
                    prefs.toolbarOrder.forEachIndexed { idx, id ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = id.replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.moveToolbarItem(idx, idx - 1) }, enabled = idx > 0) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { viewModel.moveToolbarItem(idx, idx + 1) }, enabled = idx < prefs.toolbarOrder.lastIndex) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                            }
                        }
                        if (idx < prefs.toolbarOrder.lastIndex) {
                            SettingsGroupDivider()
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showResetDictionaryDialog) {
        AlertDialog(
            onDismissRequest = { showResetDictionaryDialog = false },
            title = { Text("Clear learned dictionary?") },
            text = { Text("This permanently removes locally learned vocabulary and typing patterns. Your data will remain untouched unless you confirm and authenticate.") },
            dismissButton = {
                TextButton(onClick = { showResetDictionaryDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showResetDictionaryDialog = false
                        resetDictionaryAuthLauncher.launch(
                            Intent(context, com.example.security.ClipboardSecurityActivity::class.java)
                        )
                    }
                ) { Text("Continue") }
            }
        )
    }
}

@Composable
internal fun LearnedVocabularyCard(
    learnedWords: List<LearnedWordEntity>,
    onAddWord: (String) -> Unit,
    onDeleteWord: (Long) -> Unit,
    onResetAll: () -> Unit
) {
    var showVocabulary by remember { mutableStateOf(false) }
    var newSlangInput by remember { mutableStateOf("") }

    SettingsGroupSurface {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showVocabulary = !showVocabulary }
                    .padding(vertical = 8.dp, horizontal = 4.dp)
                    .testTag("learned_vocabulary_toggle")
            ) {
                SettingsTonalIconBadge(icon = Icons.Default.Book, tintColor = SwiftKeyCobalt)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Learned Vocabulary (${learnedWords.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (showVocabulary) "Tap to hide" else "Hidden • Tap to show & manage",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (showVocabulary) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (showVocabulary) "Hide learned vocabulary" else "Show learned vocabulary",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = showVocabulary) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .testTag("learned_vocabulary_content")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newSlangInput,
                            onValueChange = { newSlangInput = it },
                            placeholder = { Text("Add slang, nickname, or custom word") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("settings_slang_input")
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val trimmed = newSlangInput.trim()
                                if (trimmed.isNotEmpty()) {
                                    onAddWord(trimmed)
                                    newSlangInput = ""
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(52.dp).testTag("settings_add_slang_btn")
                        ) { Text("Add") }
                    }

                    if (learnedWords.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Most frequent & recently typed words",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = onResetAll,
                                modifier = Modifier.testTag("learned_vocabulary_reset_btn")
                            ) { Text("Reset", fontSize = 12.sp) }
                        }

                        learnedWords.take(100).forEach { entry ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                            ) {
                                Text(entry.word, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                Text(
                                    text = "${entry.languageCode} • ×${entry.frequency}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                                IconButton(onClick = { onDeleteWord(entry.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Forget word", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "No learned words yet. Type words on the keyboard or add custom words above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
