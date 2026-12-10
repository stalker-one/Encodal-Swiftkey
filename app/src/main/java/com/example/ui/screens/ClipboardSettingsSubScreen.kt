package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ClipboardItemEntity
import com.example.data.prefs.KeyboardPreferences
import com.example.ui.SwiftKeyViewModel
import com.example.ui.theme.SwiftKeyCobalt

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
    var searchQuery by remember { mutableStateOf("") }
    var showAddClipDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var newClipText by remember { mutableStateOf("") }
    var pinNewClip by remember { mutableStateOf(false) }

    val filteredClips = remember(clipboardItems, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) clipboardItems
        else clipboardItems.filter { it.text.contains(q, ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("settings_clipboard_screen")
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (prefs.clipboardSingleColumn) 1 else 2),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 88.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("clipboard_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Settings")
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Clipboard",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { showInfoDialog = true },
                        modifier = Modifier.testTag("clipboard_info_btn")
                    ) {
                        Icon(Icons.Default.Info, contentDescription = "Clipboard info")
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingSwitchDescriptionRow(
                        title = "Remember copied items",
                        subtitle = "All copied text will be saved in clipboard",
                        checked = prefs.rememberCopiedItems,
                        testTagName = "clip_remember_copied"
                    ) { viewModel.updateClipboardSettings(rememberCopiedItems = it) }

                    SettingSwitchDescriptionRow(
                        title = "Remember screenshots",
                        subtitle = "Screenshots will be saved in clipboard",
                        checked = prefs.rememberScreenshots,
                        testTagName = "clip_remember_screenshots"
                    ) { viewModel.updateClipboardSettings(rememberScreenshots = it) }

                    SettingSwitchDescriptionRow(
                        title = "Single column view",
                        subtitle = "Switch on for single column view",
                        checked = prefs.clipboardSingleColumn,
                        testTagName = "clip_single_column"
                    ) { viewModel.updateClipboardSettings(clipboardSingleColumn = it) }

                    SettingSwitchDescriptionRow(
                        title = "Sync clipboard history",
                        subtitle = "Copy and paste text across your signed-in devices. When this is on, pinned clips sync securely with your cloud account.",
                        checked = prefs.syncClipboardHistory,
                        testTagName = "clip_sync_history"
                    ) { viewModel.updateClipboardSettings(syncClipboardHistory = it) }

                    SettingSwitchDescriptionRow(
                        title = "Show last copied item as quick paste option on prediction bar",
                        subtitle = "When this is off, your last copied item will only be shown in your clipboard history",
                        checked = prefs.showLastClipOnPredictionBar,
                        testTagName = "clip_quick_paste_bar"
                    ) { viewModel.updateClipboardSettings(showLastClipOnPredictionBar = it) }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                newClipText = ""
                                pinNewClip = false
                                showAddClipDialog = true
                            }
                            .padding(vertical = 12.dp)
                            .testTag("clipboard_add_new_row")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = SwiftKeyCobalt,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Add a new clip",
                            color = SwiftKeyCobalt,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Normal
                        )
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
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 6.dp)
                            .testTag("clipboard_search_input")
                    )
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
                        onDelete = { viewModel.deleteClipboardItem(clip) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = onNavigateToPlayground,
            containerColor = SwiftKeyCobalt,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("clipboard_try_keyboard_fab")
        ) {
            Icon(Icons.Default.Keyboard, contentDescription = "Open Keyboard Playground")
        }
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

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text("About Clipboard") },
            text = {
                Text("Pinned clips are kept indefinitely and sync across your signed-in devices when Sync clipboard history is enabled. Turn on Incognito mode in Privacy anytime to pause clipboard recording.")
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) { Text("Got it") }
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
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCopy)
            .testTag("clipboard_card_${clip.id}")
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(12.dp)
        ) {
            Text(
                text = clip.text,
                style = MaterialTheme.typography.bodyMedium,
                lineHeight = 19.sp,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(start = 4.dp)
            ) {
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = if (clip.isPinned) "Unpin clip" else "Pin clip",
                        tint = if (clip.isPinned) SwiftKeyCobalt else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete clip",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}
