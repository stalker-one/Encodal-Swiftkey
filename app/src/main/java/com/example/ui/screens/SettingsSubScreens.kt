package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.LearnedWordEntity
import com.example.data.prefs.KeyboardPreferences
import com.example.data.prefs.SpacebarBehavior
import com.example.ui.SwiftKeyViewModel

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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("settings_subscreen_back")
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Settings")
        }
        Spacer(Modifier.width(4.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun SettingSwitchDescriptionRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTagName: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp)
            .testTag(testTagName)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Normal)
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Typing Settings sub-screen matching Screenshots 4 & 5.
 */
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
    var showSpacebarDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .widthIn(max = 720.dp)
            .testTag("settings_typing_screen")
    ) {
        SubScreenHeader("Typing", onBack)

        SettingSwitchDescriptionRow(
            title = "Transliteration enabled",
            subtitle = "Latin script will suggest & convert to your language as you type",
            checked = prefs.transliterationEnabled,
            testTagName = "typing_transliteration"
        ) { viewModel.updateToggles(transliterationEnabled = it) }

        SettingSwitchDescriptionRow(
            title = "Autocorrect",
            subtitle = "Words will be corrected to the middle prediction as you type",
            checked = prefs.autoCorrectEnabled,
            testTagName = "typing_autocorrect"
        ) { viewModel.updateToggles(autoCorrectEnabled = it) }

        SettingSwitchDescriptionRow(
            title = "Undo autocorrect on backspace",
            subtitle = "Backspacing after an autocorrection will return original text",
            checked = prefs.undoAutocorrectOnBackspace,
            testTagName = "typing_undo_autocorrect"
        ) { viewModel.updateToggles(undoAutocorrectOnBackspace = it) }

        SettingSwitchDescriptionRow(
            title = "Quick prediction insert",
            subtitle = "Tapping the spacebar will insert the middle prediction, even when you haven't started the next word",
            checked = prefs.quickPredictionInsert,
            testTagName = "typing_quick_pred"
        ) { viewModel.updateToggles(quickPredictionInsert = it) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showSpacebarDialog = true }
                .padding(vertical = 10.dp)
                .testTag("typing_spacebar_behavior")
        ) {
            Text("Spacebar behavior", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${prefs.spacebarBehavior.label} — ${prefs.spacebarBehavior.description}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SettingSwitchDescriptionRow(
            title = "Quick period",
            subtitle = "Double tapping the spacebar will insert a period",
            checked = prefs.doubleSpacePeriod,
            testTagName = "typing_quick_period"
        ) { viewModel.updateToggles(doubleSpacePeriod = it) }

        SettingSwitchDescriptionRow(
            title = "Auto capitalize",
            subtitle = "Automatically capitalize after punctuation",
            checked = prefs.autoCapitalizeEnabled,
            testTagName = "typing_auto_cap"
        ) { viewModel.updateToggles(autoCapitalizeEnabled = it) }

        SettingSwitchDescriptionRow(
            title = "Auto space",
            subtitle = "Automatically insert spaces with punctuation",
            checked = prefs.autoSpaceAfterPunctuation,
            testTagName = "typing_auto_space"
        ) { viewModel.updateToggles(autoSpaceAfterPunctuation = it) }

        SettingSwitchDescriptionRow(
            title = "Cursor control",
            subtitle = "Tap and hold the spacebar to move the cursor",
            checked = prefs.spacebarCursorControl,
            testTagName = "typing_cursor_control"
        ) { viewModel.updateToggles(spacebarCursorControl = it) }

        SettingSwitchDescriptionRow(
            title = "Quick delete",
            subtitle = "Slide left from the DELETE key to delete whole words",
            checked = prefs.quickDeleteEnabled,
            testTagName = "typing_quick_delete"
        ) { viewModel.updateToggles(quickDeleteEnabled = it) }

        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

        SettingSwitchDescriptionRow(
            title = "Gesture input (Flow)",
            subtitle = "Glide smoothly from key to key to type words",
            checked = prefs.swipeToTypeEnabled,
            testTagName = "typing_gesture_flow"
        ) { viewModel.updateToggles(swipeToTypeEnabled = it) }

        SettingSwitchDescriptionRow(
            title = "Show predictions after Flow",
            subtitle = "Add a space and show predictions after gesture input",
            checked = prefs.showPredictionsAfterFlow,
            testTagName = "typing_preds_after_flow"
        ) { viewModel.updateToggles(showPredictionsAfterFlow = it) }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showPhysicalKeyboardDialog = true }
                .padding(vertical = 12.dp)
                .testTag("typing_physical_keyboard")
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Physical keyboard", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Adjust behavior when using a connected Bluetooth or USB keyboard. Does not affect on-screen keys.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.Default.Info, contentDescription = "Physical keyboard info", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

        SettingSwitchDescriptionRow(
            title = "Grammar check suggestions",
            subtitle = "Show grammar improvements in the prediction bar and Playground AI",
            checked = prefs.grammarCheckEnabled,
            testTagName = "typing_grammar_check"
        ) { viewModel.updateToggles(grammarCheckEnabled = it) }

        Spacer(Modifier.height(6.dp))
        LearnedVocabularyCard(
            learnedWords = learnedWords,
            onAddWord = { word ->
                viewModel.addCustomLearnedSlang(word)
                onShowSnackbar("Word learned!")
            },
            onDeleteWord = viewModel::deleteLearnedWord,
            onResetAll = {
                viewModel.clearPersonalDictionary()
                onShowSnackbar("Cleared learned dictionary")
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showClearTypingDialog = true }
                .padding(vertical = 14.dp)
                .testTag("typing_clear_data")
        ) {
            Text("Clear typing data", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(2.dp))
            Text(
                "Remove personal words and phrases you taught Encodal SwiftKey",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                        viewModel.clearPersonalDictionary()
                        showClearTypingDialog = false
                        onShowSnackbar("Cleared local typing data")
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

/**
 * Emoji Settings sub-screen + Emoji Font Radio Dialog matching Screenshot 3.
 */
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .widthIn(max = 720.dp)
            .testTag("settings_emoji_screen")
    ) {
        SubScreenHeader("Emoji", onBack)

        SettingSwitchDescriptionRow(
            title = "Emoji predictions",
            subtitle = "Emoji will be suggested on the prediction bar",
            checked = prefs.emojiPredictionsEnabled,
            testTagName = "emoji_predictions_toggle"
        ) { viewModel.updateToggles(emojiPredictionsEnabled = it) }

        SettingSwitchDescriptionRow(
            title = "Dedicated emoji key",
            subtitle = "Show a dedicated emoji key on the keyboard",
            checked = prefs.dedicatedEmojiKey,
            testTagName = "emoji_dedicated_key_toggle"
        ) { viewModel.updateToggles(dedicatedEmojiKey = it) }

        SettingSwitchDescriptionRow(
            title = "Emoji access on enter key",
            subtitle = "Keep the enter key and access emoji panel by long-pressing enter",
            checked = prefs.emojiOnEnterKey,
            testTagName = "emoji_on_enter_toggle"
        ) { viewModel.updateToggles(emojiOnEnterKey = it) }

        SettingSwitchDescriptionRow(
            title = "Quick Emoji Strip",
            subtitle = "Show your favorite & adaptive emojis directly above the number row",
            checked = prefs.showQuickEmojiStrip,
            testTagName = "emoji_quick_strip_toggle"
        ) { viewModel.updateToggles(showQuickEmojiStrip = it) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showEmojiFontDialog = true }
                .padding(vertical = 12.dp)
                .testTag("emoji_font_selector")
        ) {
            Text("Emoji font", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(2.dp))
            Text(
                "Select the font used to display emoji in the keyboard ($currentFontLabel)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .widthIn(max = 720.dp)
    ) {
        SubScreenHeader("Rich input & Dictionary", onBack)

        LearnedVocabularyCard(
            learnedWords = learnedWords,
            onAddWord = { word ->
                viewModel.addCustomLearnedSlang(word)
                onShowSnackbar("Word learned!")
            },
            onDeleteWord = viewModel::deleteLearnedWord,
            onResetAll = {
                viewModel.clearPersonalDictionary()
                onShowSnackbar("Cleared learned dictionary")
            }
        )

        ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Top Toolbar Order", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = viewModel::resetToolbarOrder) { Text("Reset") }
                }
                prefs.toolbarOrder.forEachIndexed { idx, id ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(id.replaceFirstChar { it.uppercase() }, modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.moveToolbarItem(idx, idx - 1) }, enabled = idx > 0) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { viewModel.moveToolbarItem(idx, idx + 1) }, enabled = idx < prefs.toolbarOrder.lastIndex) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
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

    ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showVocabulary = !showVocabulary }
                    .padding(vertical = 4.dp)
                    .testTag("learned_vocabulary_toggle")
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Learned Vocabulary (${learnedWords.size})",
                        style = MaterialTheme.typography.titleMedium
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
                        .padding(top = 10.dp)
                        .testTag("learned_vocabulary_content")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newSlangInput,
                            onValueChange = { newSlangInput = it },
                            placeholder = { Text("Add slang, nickname, or custom word") },
                            singleLine = true,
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
                                IconButton(onClick = { onDeleteWord(entry.id) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Forget word", modifier = Modifier.size(16.dp))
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
