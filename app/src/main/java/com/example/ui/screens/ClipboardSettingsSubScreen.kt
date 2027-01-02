package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ClipboardItemEntity
import com.example.data.prefs.KeyboardPreferences
import com.example.ui.SwiftKeyViewModel
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.SwiftKeyCobalt
import com.example.ui.theme.SwiftKeyIndigo

@Composable
internal fun ClipboardSettingsSubScreen(
    prefs: KeyboardPreferences,
    viewModel: SwiftKeyViewModel,
    onNavigateToPlayground: () -> Unit,
    onShowSnackbar: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val clipboardItems by viewModel.clipboardItems.collectAsStateWithLifecycle()
    val textShortcuts by viewModel.textShortcuts.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var clipPendingDelete by remember { mutableStateOf<ClipboardItemEntity?>(null) }
    var protectedAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val context = LocalContext.current
    val securityLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val action = protectedAction
        protectedAction = null
        if (result.resultCode == Activity.RESULT_OK) action?.invoke()
    }
    fun runProtectedAction(action: () -> Unit) {
        protectedAction = action
        securityLauncher.launch(Intent(context, com.example.security.ClipboardSecurityActivity::class.java))
    }
    var showAddClipDialog by remember { mutableStateOf(false) }
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    var showShortcutsList by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showClearUnpinnedConfirm by remember { mutableStateOf(false) }
    var newClipText by remember { mutableStateOf("") }
    var pinNewClip by remember { mutableStateOf(false) }
    var shortcutTrigger by remember { mutableStateOf("") }
    var shortcutPhrase by remember { mutableStateOf("") }

    val filteredClips = remember(clipboardItems, searchQuery, prefs.clipboardSortOrder) {
        val q = searchQuery.trim()
        val matching = if (q.isEmpty()) clipboardItems else clipboardItems.filter { it.text.contains(q, ignoreCase = true) }
        when (prefs.clipboardSortOrder) {
            "oldest" -> matching.sortedWith(compareBy<ClipboardItemEntity> { it.createdAt }.thenBy { it.id })
            "pinned" -> matching.sortedWith(compareByDescending<ClipboardItemEntity> { it.isPinned }.thenByDescending { it.createdAt }.thenByDescending { it.id })
            else -> matching.sortedWith(compareByDescending<ClipboardItemEntity> { it.createdAt }.thenByDescending { it.id })
        }
    }

    SettingsBackdropContainer(modifier = Modifier.testTag("settings_clipboard_screen")) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (prefs.clipboardSingleColumn) 1 else 2),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 92.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ModernSubScreenTopBar(
                    title = "Clipboard",
                    subtitle = "${clipboardItems.size} clips • ${textShortcuts.size} shortcuts",
                    backTestTag = "clipboard_back_btn",
                    onBack = onBack,
                    trailingAction = {
                        IconButton(
                            onClick = { showInfoDialog = true },
                            modifier = Modifier.testTag("clipboard_info_btn")
                        ) {
                            Icon(Icons.Default.Info, contentDescription = "Clipboard info")
                        }
                    }
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    SettingsCategoryHeader("Clipboard Behavior")
                    SettingsGroupSurface {
                        ModernSettingSwitchRow(
                            title = "Remember copied items",
                            subtitle = "All copied text will be saved in clipboard",
                            checked = prefs.rememberCopiedItems,
                            icon = Icons.Default.ContentPaste,
                            tintColor = SwiftKeyCobalt,
                            testTagName = "clip_remember_copied"
                        ) { viewModel.updateClipboardSettings(rememberCopiedItems = it) }
                        SettingsGroupDivider()
                        ModernSettingSwitchRow(
                            title = "Remember screenshots",
                            subtitle = "Screenshots will be saved in clipboard",
                            checked = prefs.rememberScreenshots,
                            icon = Icons.Default.PhotoLibrary,
                            tintColor = SwiftKeyIndigo,
                            testTagName = "clip_remember_screenshots"
                        ) { viewModel.updateClipboardSettings(rememberScreenshots = it) }
                        SettingsGroupDivider()
                        ModernSettingSwitchRow(
                            title = "Single column view",
                            subtitle = "Switch on for single column view",
                            checked = prefs.clipboardSingleColumn,
                            icon = Icons.Default.ViewColumn,
                            tintColor = SwiftKeyCobalt,
                            testTagName = "clip_single_column"
                        ) { viewModel.updateClipboardSettings(clipboardSingleColumn = it) }
                        SettingsGroupDivider()
                        ModernSettingSwitchRow(
                            title = "Sync clipboard history",
                            subtitle = "Copy and paste text across your signed-in devices. Pinned clips sync securely with your cloud account.",
                            checked = prefs.syncClipboardHistory,
                            icon = Icons.Default.CloudSync,
                            tintColor = AccentEmerald,
                            testTagName = "clip_sync_history"
                        ) { viewModel.updateClipboardSettings(syncClipboardHistory = it) }
                        SettingsGroupDivider()
                        ModernSettingSwitchRow(
                            title = "Show copied text or link on suggestion bar",
                            subtitle = "Only shows what is currently copied to your device clipboard. Saved or pinned items stay in the Clipboard panel.",
                            checked = prefs.showLastClipOnPredictionBar,
                            icon = Icons.Default.Bolt,
                            tintColor = SwiftKeyIndigo,
                            testTagName = "clip_quick_paste_bar"
                        ) { viewModel.updateClipboardSettings(showLastClipOnPredictionBar = it) }
                        SettingsGroupDivider()
                        val retentionSteps = KeyboardPreferences.CLIPBOARD_RETENTION_STEPS
                        val currentStepIdx = retentionSteps.indexOfFirst { it.first == prefs.clipboardRetentionHours }
                            .takeIf { it >= 0 } ?: 1
                        val currentRetentionLabel = retentionSteps[currentStepIdx].second
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 10.dp)
                                .testTag("clip_retention_section")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Clipboard retention",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SwiftKeyCobalt.copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = currentRetentionLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = SwiftKeyCobalt,
                                        modifier = Modifier
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                            .testTag("clip_retention_label")
                                    )
                                }
                            }
                            Slider(
                                value = currentStepIdx.toFloat(),
                                onValueChange = { raw ->
                                    val idx = raw.roundToInt().coerceIn(0, retentionSteps.lastIndex)
                                    val hours = retentionSteps[idx].first
                                    if (hours != prefs.clipboardRetentionHours) {
                                        viewModel.updateClipboardSettings(clipboardRetentionHours = hours)
                                    }
                                },
                                valueRange = 0f..retentionSteps.lastIndex.toFloat(),
                                steps = retentionSteps.size - 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("clip_retention_slider")
                            )
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                retentionSteps.forEach { (_, label) ->
                                    Text(
                                        text = label.replace(" hours", "h").replace(" hour", "h").replace(" days", "d"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = if (prefs.clipboardRetentionHours <= 0) {
                                    "Unpinned clips are kept indefinitely (capped at 200 newest). Pinned clips stay forever."
                                } else {
                                    "Unpinned clips expire after $currentRetentionLabel (capped at 200 newest). Pinned clips stay forever."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Android 10+ restricts background clipboard reads; clips are captured when the keyboard is active or pasted here.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                newClipText = ""
                                pinNewClip = false
                                showAddClipDialog = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("clipboard_add_new_row")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add a new clip")
                        }
                        OutlinedButton(
                            onClick = {
                                shortcutTrigger = ""
                                shortcutPhrase = ""
                                showAddShortcutDialog = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("clipboard_add_shortcut_btn")
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = "Add text shortcut", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Shortcut")
                        }
                    }

                    val unpinnedCount = remember(clipboardItems) { clipboardItems.count { !it.isPinned } }
                    if (unpinnedCount > 0) {
                        OutlinedButton(
                            onClick = { showClearUnpinnedConfirm = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("clipboard_clear_unpinned_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Clear unpinned clips",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Clear unpinned history ($unpinnedCount)")
                        }
                    }

                    SettingsGroupSurface {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showShortcutsList = !showShortcutsList }
                                    .padding(vertical = 6.dp)
                                    .testTag("clipboard_shortcuts_toggle")
                            ) {
                                SettingsTonalIconBadge(icon = Icons.Default.Bolt, tintColor = SwiftKeyCobalt)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Text shortcuts (${textShortcuts.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Type a short keyword like \"omw\" or \"addr\" to expand phrases",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (showShortcutsList) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (showShortcutsList) "Hide shortcuts" else "Show shortcuts"
                                )
                            }

                            if (showShortcutsList) {
                                Spacer(Modifier.height(6.dp))
                                if (textShortcuts.isEmpty()) {
                                    Text(
                                        text = "No shortcuts yet. Tap Shortcut above to create one.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                } else {
                                    textShortcuts.forEach { item ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = item.trigger,
                                                color = SwiftKeyCobalt,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                modifier = Modifier.width(84.dp),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = item.expandedText,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(onClick = { viewModel.deleteTextShortcut(item.id) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete shortcut", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search clips") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clipboard_search_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Sort order", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val sortLabel = when (prefs.clipboardSortOrder) {
                            "oldest" -> "Oldest first"
                            "pinned" -> "Pinned first"
                            else -> "Newest first"
                        }
                        TextButton(onClick = {
                            val next = when (prefs.clipboardSortOrder) {
                                "newest" -> "oldest"
                                "oldest" -> "pinned"
                                else -> "newest"
                            }
                            viewModel.updateClipboardSettings(clipboardSortOrder = next)
                        }, modifier = Modifier.testTag("clipboard_sort_order_button")) { Text("$sortLabel  ›") }
                    }
                }
            }

            if (filteredClips.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp)
                    ) {
                        Text(
                            text = if (searchQuery.isBlank()) {
                                "No saved clips yet. Copied items or custom clips appear here."
                            } else {
                                "No clips match \"$searchQuery\"."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredClips, key = { it.id }) { clip ->
                    ClipboardManagerCard(
                        clip = clip,
                        onCopy = {
                            viewModel.copyTextToClipboard(clip.text)
                            onShowSnackbar("Copied clip")
                        },
                        onTogglePin = { viewModel.toggleClipboardPin(clip) },
                        onDelete = { clipPendingDelete = clip }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onNavigateToPlayground,
            containerColor = SwiftKeyCobalt,
            contentColor = Color.White,
            icon = { Icon(Icons.Default.Keyboard, contentDescription = null) },
            text = { Text("Test Keyboard") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("clipboard_try_keyboard_fab")
        )
    }

    clipPendingDelete?.let { clip ->
        AlertDialog(
            onDismissRequest = { clipPendingDelete = null },
            title = { Text("Delete clipboard item?") },
            text = { Text("Confirm deletion, then authenticate with biometrics or your device PIN/password.") },
            confirmButton = { Button(onClick = { runProtectedAction {
                viewModel.deleteClipboardItem(clip)
                clipPendingDelete = null
            } }) { Text("Authenticate & delete") } },
            dismissButton = { TextButton(onClick = { clipPendingDelete = null }) { Text("Cancel") } }
        )
    }

    if (showAddClipDialog) {
        AlertDialog(
            onDismissRequest = { showAddClipDialog = false },
            title = { Text("Add a new clip") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newClipText,
                        onValueChange = { newClipText = it },
                        label = { Text("Clip text or shortcut snippet") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clipboard_add_dialog_input")
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { pinNewClip = !pinNewClip }
                    ) {
                        Checkbox(checked = pinNewClip, onCheckedChange = { pinNewClip = it })
                        Text("Pin clip so it stays at the top")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddClipDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCustomClipboardClip(newClipText, pinImmediately = pinNewClip)
                        showAddClipDialog = false
                        onShowSnackbar("Clip saved")
                    },
                    enabled = newClipText.isNotBlank(),
                    modifier = Modifier.testTag("clipboard_add_dialog_save")
                ) { Text("Save") }
            }
        )
    }

    if (showClearUnpinnedConfirm) {
        AlertDialog(
            onDismissRequest = { showClearUnpinnedConfirm = false },
            title = { Text("Clear unpinned clips?") },
            text = {
                Text("This removes all unpinned clipboard items stored on this device. Pinned clips will be kept safe.")
            },
            dismissButton = {
                TextButton(onClick = { showClearUnpinnedConfirm = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = { runProtectedAction {
                        viewModel.clearUnpinnedClipboard()
                        showClearUnpinnedConfirm = false
                        onShowSnackbar("Cleared unpinned clips")
                    } },
                    modifier = Modifier.testTag("clipboard_clear_unpinned_confirm_btn")
                ) { Text("Clear") }
            }
        )
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text("About Clipboard") },
            text = {
                Text(
                    "Unpinned clips are stored locally up to your retention setting (capped at 200 items) and automatically pruned. " +
                        "Pinned clips are kept indefinitely and sync across your signed-in devices when Sync clipboard history is enabled. " +
                        "Because Android 10+ limits background clipboard access, items are captured while the keyboard is active or added here. " +
                        "Turn on Incognito mode in Privacy anytime to pause clipboard recording."
                )
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) { Text("Got it") }
            }
        )
    }

    if (showAddShortcutDialog) {
        AlertDialog(
            onDismissRequest = { showAddShortcutDialog = false },
            title = { Text("New text shortcut") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = shortcutTrigger,
                        onValueChange = { shortcutTrigger = it.replace(" ", "") },
                        label = { Text("Shortcut trigger (e.g. omw)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("shortcut_trigger_input")
                    )
                    OutlinedTextField(
                        value = shortcutPhrase,
                        onValueChange = { shortcutPhrase = it },
                        label = { Text("Expanded phrase") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("shortcut_phrase_input")
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddShortcutDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveTextShortcut(shortcutTrigger, shortcutPhrase)
                        showAddShortcutDialog = false
                        showShortcutsList = true
                        onShowSnackbar("Shortcut \"${shortcutTrigger.trim()}\" saved")
                    },
                    enabled = shortcutTrigger.isNotBlank() && shortcutPhrase.isNotBlank(),
                    modifier = Modifier.testTag("shortcut_dialog_save")
                ) { Text("Save") }
            }
        )
    }
}

@Composable
private fun ClipboardManagerCard(
    clip: ClipboardItemEntity,
    onCopy: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (clip.isPinned) SwiftKeyCobalt.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCopy)
            .testTag("clipboard_card_${clip.id}")
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)
        ) {
            Text(
                text = clip.text,
                style = MaterialTheme.typography.bodyMedium,
                lineHeight = 19.sp,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 6.dp)
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onTogglePin) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = if (clip.isPinned) "Unpin clip" else "Pin clip",
                        tint = if (clip.isPinned) SwiftKeyCobalt else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete clip",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
