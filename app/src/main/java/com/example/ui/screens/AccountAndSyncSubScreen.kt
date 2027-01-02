package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.ensureAppCheckConfigured
import com.example.ai.getAppCheckDiagnostics
import com.example.auth.onGoogleSignInClicked
import com.example.data.remote.CloudLearnedWord
import com.example.ui.BackupTransferState
import com.example.ui.CloudSyncViewModel
import com.example.ui.CloudUiState
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.SwiftKeyCobalt

private const val MAX_PREVIEW_CLOUD_ITEMS = 50

private fun isWifiConnected(context: Context): Boolean {
    return runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@runCatching true
        val activeNetwork = cm.activeNetwork ?: return@runCatching false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return@runCatching false
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }.getOrDefault(true)
}

private fun formatBackupTimestamp(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Not backed up yet"
    val now = System.currentTimeMillis()
    val relative = DateUtils.getRelativeTimeSpanString(
        timestampMs,
        now,
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_RELATIVE
    ).toString()
    return "Backed up $relative"
}

@Composable
internal fun AccountAndSyncSubScreen(
    cloudSyncViewModel: CloudSyncViewModel?,
    isFirebaseAvailable: Boolean,
    userDisplayName: String?,
    userEmail: String?,
    learnedWordsCount: Int = 0,
    pinnedClipsCount: Int = 0,
    totalClipsCount: Int = 0,
    shortcutsCount: Int = 0,
    syncPredictionsBackup: Boolean = true,
    syncPinnedAndShortcutsBackup: Boolean = true,
    backupWifiOnly: Boolean = false,
    syncClipboardHistory: Boolean = true,
    lastBackupTimestampMs: Long = 0L,
    backupTransferState: BackupTransferState = BackupTransferState.Idle,
    onTogglePredictionsBackup: (Boolean) -> Unit = {},
    onTogglePinnedAndShortcutsBackup: (Boolean) -> Unit = {},
    onToggleWifiOnly: (Boolean) -> Unit = {},
    onToggleClipboardSync: (Boolean) -> Unit = {},
    onImportVocabularyUri: (Uri) -> Unit = {},
    onImportClipboardUri: (Uri) -> Unit = {},
    onExportVocabularyUri: (Uri) -> Unit = {},
    onExportClipboardUri: (Uri) -> Unit = {},
    onClearBackupTransferState: () -> Unit = {},
    onClearLocalDictionary: () -> Unit = {},
    onClearUnpinnedClips: () -> Unit = {},
    onSignOut: () -> Unit,
    onRequestSignIn: () -> Unit,
    onShowSnackbar: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var diagnosticsTick by remember { mutableIntStateOf(0) }
    var showManageDataDialog by remember { mutableStateOf(false) }
    var pendingCloudDelete by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var cloudDeleteAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val cloudDeleteAuthLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val action = cloudDeleteAction
        cloudDeleteAction = null
        if (result.resultCode == Activity.RESULT_OK) action?.invoke()
        else onShowSnackbar("Authentication cancelled. Nothing was deleted.")
    }
    fun authenticateCloudDelete(action: () -> Unit) {
        cloudDeleteAction = action
        cloudDeleteAuthLauncher.launch(Intent(context, com.example.security.ClipboardSecurityActivity::class.java))
    }
    // Title, explanation and action of a local deletion awaiting confirmation.
    var pendingLocalDelete by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }
    val diagnostics = remember(context, diagnosticsTick) {
        getAppCheckDiagnostics(context)
    }

    val vocabImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportVocabularyUri(uri)
    }

    val clipImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportClipboardUri(uri)
    }

    val vocabExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) onExportVocabularyUri(uri)
    }

    val clipExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportClipboardUri(uri)
    }

    LaunchedEffect(backupTransferState) {
        when (backupTransferState) {
            is BackupTransferState.Success -> onShowSnackbar(backupTransferState.message)
            is BackupTransferState.Error -> onShowSnackbar(backupTransferState.message)
            else -> Unit
        }
    }

    val cloudSyncState = cloudSyncViewModel?.syncState?.collectAsStateWithLifecycle()?.value
    val cloudSyncMessage = cloudSyncViewModel?.syncMessage?.collectAsStateWithLifecycle()?.value
    val syncProgressLabel = cloudSyncViewModel?.syncProgressLabel?.collectAsStateWithLifecycle()?.value
    val isSyncing = cloudSyncViewModel?.isSyncing?.collectAsStateWithLifecycle()?.value ?: false
    val cloudSnapshot = (cloudSyncState as? CloudUiState.Success)?.data

    LaunchedEffect(cloudSyncMessage) {
        if (!cloudSyncMessage.isNullOrBlank()) {
            onShowSnackbar(cloudSyncMessage)
        }
    }

    BackHandler(onBack = onBack)

    pendingCloudDelete?.let { (itemId, isWord) ->
        AlertDialog(
            onDismissRequest = { pendingCloudDelete = null },
            title = { Text(if (isWord) "Delete cloud vocabulary item?" else "Delete cloud clipboard item?") },
            text = { Text("This removes the selected item from your signed-in cloud backup. Confirm, then authenticate with biometrics or your device PIN/password.") },
            confirmButton = {
                Button(onClick = {
                    authenticateCloudDelete {
                        if (isWord) cloudSyncViewModel?.deleteCloudWord(itemId)
                        else cloudSyncViewModel?.deleteCloudClip(itemId)
                        pendingCloudDelete = null
                    }
                }) { Text("Authenticate & delete") }
            },
            dismissButton = { TextButton(onClick = { pendingCloudDelete = null }) { Text("Cancel") } }
        )
    }

    pendingLocalDelete?.let { (title, explanation, action) ->
        AlertDialog(
            onDismissRequest = { pendingLocalDelete = null },
            title = { Text(title) },
            text = { Text(explanation) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingLocalDelete = null
                        authenticateCloudDelete(action)
                    },
                    modifier = Modifier.testTag("manage_data_confirm_btn")
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingLocalDelete = null }) { Text("Cancel") } }
        )
    }

    if (showManageDataDialog) {
        AlertDialog(
            onDismissRequest = { showManageDataDialog = false },
            title = { Text("Manage Backup Data") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "On this device: $learnedWordsCount learnt words, $pinnedClipsCount pinned clips ($totalClipsCount total), and $shortcutsCount shortcuts.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (cloudSnapshot != null) {
                        Text(
                            text = "In cloud backup: ${cloudSnapshot.cloudWords.size} words and ${cloudSnapshot.cloudClips.size} clips.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    OutlinedButton(
                        onClick = {
                            showManageDataDialog = false
                            pendingLocalDelete = Triple(
                                "Clear unpinned clipboard?",
                                "All unpinned clips on this device are removed. Pinned clips are kept.",
                                onClearUnpinnedClips
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manage_data_clear_unpinned_btn")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear Unpinned Clipboard")
                    }
                    OutlinedButton(
                        onClick = {
                            showManageDataDialog = false
                            pendingLocalDelete = Triple(
                                "Clear personal dictionary?",
                                "Learned words and word pairs on this device are removed. Words already saved in your cloud backup can sync back while you are signed in.",
                                onClearLocalDictionary
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manage_data_clear_dictionary_btn")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear Personal Dictionary")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showManageDataDialog = false }) {
                    Text("Done")
                }
            }
        )
    }

    SettingsBackdropContainer {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            ModernSubScreenTopBar(
                title = "Account & Sync",
                subtitle = "Backups, OneDrive files & App Check",
                onBack = onBack
            )

            // 1. Account header card
            if (cloudSyncViewModel == null) {
                val scope = rememberCoroutineScope()
                val credentialManager = remember(context) {
                    runCatching { CredentialManager.create(context) }.getOrNull()
                }
                var signInLoading by remember { mutableStateOf(false) }
                var signInError by remember { mutableStateOf<String?>(null) }

                SettingsGroupSurface {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(SwiftKeyCobalt.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = "Guest account",
                                    tint = SwiftKeyCobalt,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isFirebaseAvailable) "Guest Mode Active" else "Local Mode Active",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Sign in to sync across devices or import OneDrive backup files below",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!signInError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = signInError.orEmpty(),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (isFirebaseAvailable) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = {
                                        val cm = credentialManager
                                        if (cm == null) {
                                            onRequestSignIn()
                                            return@Button
                                        }
                                        signInLoading = true
                                        signInError = null
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = cm,
                                            onAuthSuccess = {
                                                signInLoading = false
                                                onShowSnackbar("Signed in with Google")
                                            },
                                            onAuthError = { err ->
                                                signInLoading = false
                                                signInError = err
                                            },
                                            scope = scope,
                                            onAuthCancelled = { signInLoading = false }
                                        )
                                    },
                                    enabled = !signInLoading,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_guest_sign_in_btn")
                                ) {
                                    if (signInLoading) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Signing in...", fontSize = 12.sp)
                                    } else {
                                        Text("Sign in with Google", fontSize = 12.sp, maxLines = 1)
                                    }
                                }
                                OutlinedButton(
                                    onClick = onRequestSignIn,
                                    enabled = !signInLoading,
                                    modifier = Modifier.testTag("settings_guest_auth_screen_btn")
                                ) {
                                    Text("Login", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            } else {
                SettingsGroupSurface {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(SwiftKeyCobalt.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Signed in account",
                                tint = SwiftKeyCobalt,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Google Account",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!userEmail.isNullOrBlank()) {
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign out",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Sign Out", fontSize = 12.sp)
                        }
                    }
                }
            }

            // 2. Backups card (modeled cleanly after SwiftKey's OneDrive backups layout)
            val lastBackupLabel = remember(lastBackupTimestampMs) {
                formatBackupTimestamp(lastBackupTimestampMs)
            }
            SettingsGroupSurface(
                modifier = Modifier.testTag("account_backups_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Backups",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = lastBackupLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val cloudWordsCount = cloudSnapshot?.cloudWords?.size
                val cloudClipsCount = cloudSnapshot?.cloudClips?.size
                ModernSettingSwitchRow(
                    title = "Typing & word predictions",
                    subtitle = if (cloudWordsCount != null) {
                        "$learnedWordsCount learnt words • $cloudWordsCount in cloud"
                    } else {
                        "Sync your personalized predictions and $learnedWordsCount learnt words"
                    },
                    checked = syncPredictionsBackup,
                    testTagName = "backup_predictions_toggle",
                    onCheckedChange = onTogglePredictionsBackup
                )

                SettingsGroupDivider()

                ModernSettingSwitchRow(
                    title = "Pinned clips and shortcuts",
                    subtitle = if (cloudClipsCount != null) {
                        "$pinnedClipsCount pinned • $totalClipsCount total clips ($cloudClipsCount in cloud) • $shortcutsCount shortcuts"
                    } else {
                        "Sync $pinnedClipsCount pinned clips • $shortcutsCount shortcuts • $totalClipsCount total clips"
                    },
                    checked = syncPinnedAndShortcutsBackup,
                    testTagName = "backup_pinned_clips_toggle",
                    onCheckedChange = onTogglePinnedAndShortcutsBackup
                )

                SettingsGroupDivider()

                ModernSettingSwitchRow(
                    title = "Wi-Fi only",
                    subtitle = "Only back up when connected to Wi-Fi",
                    checked = backupWifiOnly,
                    testTagName = "backup_wifi_only_toggle",
                    onCheckedChange = onToggleWifiOnly
                )

                SettingsGroupDivider()

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !isSyncing) {
                            if (cloudSyncViewModel == null) {
                                onShowSnackbar("Sign in with Google to back up to cloud, or export backup files below.")
                            } else {
                                cloudSyncViewModel.syncLocalToCloud(isWifiConnected = isWifiConnected(context))
                            }
                        }
                        .padding(horizontal = 4.dp, vertical = 14.dp)
                        .testTag("backup_now_row")
                ) {
                    Text(
                        text = if (isSyncing) (syncProgressLabel ?: "Backing up...") else "Back up now",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = if (cloudSyncViewModel != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSyncing) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = "Back up now",
                            tint = if (cloudSyncViewModel != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                SettingsGroupDivider()

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showManageDataDialog = true }
                        .padding(horizontal = 4.dp, vertical = 14.dp)
                        .testTag("view_manage_data_row")
                ) {
                    Text(
                        text = "View and manage data",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "View and manage data",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // 3. Copy between devices card
            SettingsGroupSurface(
                modifier = Modifier.testTag("copy_between_devices_card")
            ) {
                Text(
                    text = "Copy between devices",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                )
                ModernSettingSwitchRow(
                    title = "Clipboard sync",
                    subtitle = "Instantly share what you copy with your other devices",
                    checked = syncClipboardHistory,
                    testTagName = "clipboard_sync_toggle",
                    onCheckedChange = onToggleClipboardSync
                )
            }

            // 4. SwiftKey OneDrive Backup File Import / Export card (zero-permission SAF)
            SettingsCategoryHeader(
                title = "SwiftKey OneDrive Backup Files",
                badge = "Private Import"
            )

            SettingsGroupSurface(
                modifier = Modifier.testTag("swiftkey_file_backup_card")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsTonalIconBadge(
                            icon = Icons.Default.Description,
                            tintColor = SwiftKeyCobalt
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Import or export backup files",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Supports SwiftKey's vocabulary.txt & clipboard_sync.json locally with no storage permission.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                onClearBackupTransferState()
                                vocabImportLauncher.launch(arrayOf("text/plain", "text/*", "*/*"))
                            },
                            enabled = backupTransferState !is BackupTransferState.Working,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_import_vocab_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileUpload,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Import words", fontSize = 12.sp, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                onClearBackupTransferState()
                                clipImportLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                            },
                            enabled = backupTransferState !is BackupTransferState.Working,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_import_clips_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileUpload,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Import clips", fontSize = 12.sp, maxLines = 1)
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = {
                                onClearBackupTransferState()
                                vocabExportLauncher.launch("vocabulary.txt")
                            },
                            enabled = backupTransferState !is BackupTransferState.Working,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_export_vocab_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Export words", fontSize = 12.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                onClearBackupTransferState()
                                clipExportLauncher.launch("clipboard_sync.json")
                            },
                            enabled = backupTransferState !is BackupTransferState.Working,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_export_clips_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Export clips", fontSize = 12.sp, maxLines = 1)
                        }
                    }

                    when (backupTransferState) {
                        is BackupTransferState.Working -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SwiftKeyCobalt.copy(alpha = 0.1f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("backup_transfer_status")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = backupTransferState.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        is BackupTransferState.Success -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AccentEmerald.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("backup_transfer_status")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = AccentEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = backupTransferState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        is BackupTransferState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("backup_transfer_status")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = backupTransferState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }

                        BackupTransferState.Idle -> Unit
                    }
                }
            }

            // 5. Cloud Sync snapshot controls when signed in
            if (cloudSyncViewModel != null) {
                SettingsCategoryHeader(
                    title = "Cloud Snapshot",
                    badge = if (cloudSnapshot?.profile != null) "Synced" else "Ready"
                )

                SettingsGroupSurface {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(vertical = 6.dp)
                    ) {
                        when (val state = cloudSyncState) {
                            is CloudUiState.Loading, null -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Connecting to Firestore Cloud Sync...",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }

                            is CloudUiState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = state.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            is CloudUiState.Success -> {
                                val snapshot = state.data
                                var showCloudWords by remember { mutableStateOf(false) }
                                var showCloudClips by remember { mutableStateOf(false) }
                                val sortedCloudWords = remember(snapshot.cloudWords) {
                                    snapshot.cloudWords.sortedWith(
                                        compareByDescending<CloudLearnedWord> { it.frequency }
                                            .thenBy { it.word.lowercase() }
                                    )
                                }
                                val previewWords = remember(sortedCloudWords) {
                                    sortedCloudWords.take(MAX_PREVIEW_CLOUD_ITEMS)
                                }
                                val previewClips = remember(snapshot.cloudClips) {
                                    snapshot.cloudClips.take(MAX_PREVIEW_CLOUD_ITEMS)
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = null,
                                        tint = AccentEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (snapshot.profile != null) {
                                            "Cloud synced • Theme: ${snapshot.profile.activeThemeId} • ${snapshot.cloudWords.size} words • ${snapshot.cloudClips.size} clips"
                                        } else {
                                            "No cloud backup yet • ${snapshot.cloudWords.size} words • ${snapshot.cloudClips.size} clips"
                                        },
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = {
                                            cloudSyncViewModel.syncLocalToCloud(
                                                isWifiConnected = isWifiConnected(context)
                                            )
                                        },
                                        enabled = !isSyncing,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("cloud_sync_push_btn")
                                    ) {
                                        if (isSyncing) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.CloudUpload,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sync to Cloud", fontSize = 12.sp, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { cloudSyncViewModel.restoreCloudToLocal() },
                                        enabled = !isSyncing && (snapshot.profile != null || snapshot.cloudWords.isNotEmpty() || snapshot.cloudClips.isNotEmpty()),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("cloud_sync_restore_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CloudDownload,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Restore", fontSize = 12.sp, maxLines = 1)
                                    }
                                }

                                SettingsGroupDivider()

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showCloudWords = !showCloudWords }
                                        .padding(horizontal = 6.dp, vertical = 10.dp)
                                        .testTag("cloud_words_toggle")
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Synced Cloud Words (${sortedCloudWords.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (showCloudWords) "Tap to hide" else "Hidden • Tap to show",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = if (showCloudWords) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = if (showCloudWords) "Hide synced cloud words" else "Show synced cloud words",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                AnimatedVisibility(visible = showCloudWords) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                            .testTag("cloud_words_list")
                                    ) {
                                        if (previewWords.isEmpty()) {
                                            Text(
                                                text = "No cloud words synced yet. Type words and tap Back up now.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            previewWords.forEach { cw ->
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = "${cw.word} (${cw.languageCode})",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "×${cw.frequency}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(end = 4.dp)
                                                    )
                                                    IconButton(
                                                        onClick = { pendingCloudDelete = cw.id to true }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = "Delete cloud word",
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            if (sortedCloudWords.size > MAX_PREVIEW_CLOUD_ITEMS) {
                                                Text(
                                                    text = "Showing top $MAX_PREVIEW_CLOUD_ITEMS of ${sortedCloudWords.size} words",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(top = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                SettingsGroupDivider()

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showCloudClips = !showCloudClips }
                                        .padding(horizontal = 6.dp, vertical = 10.dp)
                                        .testTag("cloud_clips_toggle")
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Synced Cloud Clips (${snapshot.cloudClips.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (showCloudClips) "Tap to hide" else "Hidden • Tap to show",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = if (showCloudClips) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = if (showCloudClips) "Hide synced cloud clips" else "Show synced cloud clips",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                AnimatedVisibility(visible = showCloudClips) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                            .testTag("cloud_clips_list")
                                    ) {
                                        if (previewClips.isEmpty()) {
                                            Text(
                                                text = "No cloud clips synced yet.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            previewClips.forEach { cc ->
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = if (cc.pinned) "📌 ${cc.text}" else cc.text,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    IconButton(
                                                        onClick = { pendingCloudDelete = cc.id to false }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = "Delete cloud clip",
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            if (snapshot.cloudClips.size > MAX_PREVIEW_CLOUD_ITEMS) {
                                                Text(
                                                    text = "Showing top $MAX_PREVIEW_CLOUD_ITEMS of ${snapshot.cloudClips.size} clips",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(top = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Automatic Firebase App Check card
            SettingsCategoryHeader(
                title = "Copilot & AI Attestation",
                badge = diagnostics.modeLabel
            )

            val badgeColor = when {
                diagnostics.hasTrustedDebugToken -> AccentEmerald
                diagnostics.isConfigured -> AccentAmber
                else -> AccentCoral
            }

            SettingsGroupSurface(
                modifier = Modifier.testTag("settings_app_check_card")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SettingsTonalIconBadge(
                            icon = Icons.Default.VerifiedUser,
                            tintColor = badgeColor
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Firebase App Check",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (diagnostics.isDebugBuild) {
                                    "Debug Provider • Source: ${diagnostics.tokenSource}"
                                } else {
                                    "Release Provider • reCAPTCHA Enterprise"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = diagnostics.modeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = diagnostics.guidance,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextButton(
                            onClick = {
                                ensureAppCheckConfigured(context, null)
                                diagnosticsTick++
                                onShowSnackbar("App Check status verified automatically")
                            },
                            modifier = Modifier.testTag("settings_refresh_app_check_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Refresh Status", fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
