package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.auth.onGoogleSignInClicked
import com.example.ui.CloudSyncViewModel
import com.example.ui.CloudUiState
import com.example.ui.SwiftKeyViewModel
import com.example.ui.theme.AccentEmerald

@Composable
fun SettingsScreen(
    viewModel: SwiftKeyViewModel,
    cloudSyncViewModel: CloudSyncViewModel?,
    isFirebaseAvailable: Boolean = true,
    userDisplayName: String?,
    userEmail: String?,
    onSignOut: () -> Unit,
    onRequestSignIn: () -> Unit = {},
    onNavigateToThemes: () -> Unit,
    onNavigateToLanguages: () -> Unit,
    onOpenUpdateModal: () -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val learnedWords by viewModel.learnedWords.collectAsStateWithLifecycle()

    var newSlangInput by remember { mutableStateOf("") }
    var permissionRefreshTick by remember { mutableIntStateOf(0) }

    val micPermission = remember(permissionRefreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    val camPermission = remember(permissionRefreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }
    val contactsPermission = remember(permissionRefreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRefreshTick++
        onShowSnackbar(if (granted) "Permission granted" else "Permission remained optional / denied")
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .widthIn(max = 720.dp)
    ) {
        Text("Keyboard Settings", style = MaterialTheme.typography.headlineMedium)

        // Cloud Account & Firestore Sync
        if (cloudSyncViewModel == null) {
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) {
                runCatching { CredentialManager.create(context) }.getOrNull()
            }
            var signInLoading by remember { mutableStateOf(false) }
            var signInError by remember { mutableStateOf<String?>(null) }

            ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isFirebaseAvailable) "Guest Mode Active" else "Local Mode Active",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (isFirebaseAvailable) {
                                    "Using keyboard without login. All themes, 700+ languages, AI tools & local clipboard work locally. Sign in with Google to sync pinned clips & settings across devices."
                                } else {
                                    "Google Sign-In & Cloud Sync require Firebase config (google-services.json) in the build. All local keyboard features remain active."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!signInError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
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
                                        onAuthCancelled = {
                                            signInLoading = false
                                        }
                                    )
                                },
                                enabled = !signInLoading,
                                modifier = Modifier.weight(1f).testTag("settings_guest_sign_in_btn")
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
                                    Text("Sign in with Google", fontSize = 12.sp)
                                }
                            }
                            OutlinedButton(
                                onClick = onRequestSignIn,
                                enabled = !signInLoading,
                                modifier = Modifier.testTag("settings_guest_auth_screen_btn")
                            ) {
                                Text("Login Screen", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        } else {
            val syncState by cloudSyncViewModel.syncState.collectAsStateWithLifecycle()
            val syncMessage by cloudSyncViewModel.syncMessage.collectAsStateWithLifecycle()
            val isSyncing by cloudSyncViewModel.isSyncing.collectAsStateWithLifecycle()

            LaunchedEffect(syncMessage) {
                if (!syncMessage.isNullOrBlank()) {
                    onShowSnackbar(syncMessage.orEmpty())
                }
            }

            ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Google Account",
                                style = MaterialTheme.typography.titleMedium,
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
                                Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign out",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Sign Out", fontSize = 12.sp)
                        }
                    }

                    HorizontalDivider()

                    when (val state = syncState) {
                        is CloudUiState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Connecting to Firestore Cloud Sync...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        is CloudUiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CloudDone, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(18.dp))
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

                            if (!syncMessage.isNullOrBlank()) {
                                Text(
                                    text = syncMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = { cloudSyncViewModel.syncLocalToCloud() },
                                    enabled = !isSyncing,
                                    modifier = Modifier.weight(1f).testTag("cloud_sync_push_btn")
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    } else {
                                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sync to Cloud", fontSize = 12.sp, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { cloudSyncViewModel.restoreCloudToLocal() },
                                    enabled = !isSyncing && (snapshot.profile != null || snapshot.cloudWords.isNotEmpty() || snapshot.cloudClips.isNotEmpty()),
                                    modifier = Modifier.weight(1f).testTag("cloud_sync_restore_btn")
                                ) {
                                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Restore", fontSize = 12.sp, maxLines = 1)
                                }
                            }

                            if (snapshot.cloudWords.isNotEmpty()) {
                                Text(
                                    text = "Synced Cloud Words (${snapshot.cloudWords.size})",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                snapshot.cloudWords.take(5).forEach { cw ->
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
                                        Text("×${cw.frequency}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        IconButton(
                                            onClick = { cloudSyncViewModel.deleteCloudWord(cw.id) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete cloud word", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            if (snapshot.cloudClips.isNotEmpty()) {
                                Text(
                                    text = "Synced Cloud Clips (${snapshot.cloudClips.size})",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                snapshot.cloudClips.take(5).forEach { cc ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = cc.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        IconButton(
                                            onClick = { cloudSyncViewModel.deleteCloudClip(cc.id) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete cloud clip", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Theme Selections & Mini Preview
        ThemeSelectionSettingsCard(
            prefs = prefs,
            onSelectTheme = { themeId ->
                viewModel.selectTheme(themeId)
                onShowSnackbar("Theme applied")
            },
            onToggleKeyBorders = { viewModel.updateToggles(showKeyBorders = it) },
            onNavigateToThemes = onNavigateToThemes
        )

        // Sound & Vibration Feedback
        SoundAndVibrationSettingsCard(
            prefs = prefs,
            onToggleHaptic = { viewModel.updateToggles(hapticOnKeypress = it) },
            onToggleSound = { viewModel.updateToggles(soundOnKeypress = it) },
            onHapticLevelChange = { viewModel.setFeedbackTuning(hapticIntensityLevel = it) },
            onSoundVolumeChange = { viewModel.setFeedbackTuning(soundVolume = it) },
            onLongPressDelayChange = { viewModel.setFeedbackTuning(longPressDelayMs = it) }
        )

        // Keyboard Preferences, Layout & Multilingual
        KeyboardPreferencesSettingsCard(
            prefs = prefs,
            onHeightScaleChange = viewModel::setHeightScale,
            onLayoutModeChange = viewModel::setLayoutMode,
            onKeyRowPresetChange = viewModel::setKeyRowPreset,
            onUpdateToggles = { showNum, showArrows, swipe, autoCorrect, autoCap, dblSpace, emojiPred, quickEmojiStrip ->
                viewModel.updateToggles(
                    showNumberRow = showNum,
                    showArrowKeys = showArrows,
                    swipeToTypeEnabled = swipe,
                    autoCorrectEnabled = autoCorrect,
                    autoCapitalizeEnabled = autoCap,
                    doubleSpacePeriod = dblSpace,
                    emojiPredictionsEnabled = emojiPred,
                    showQuickEmojiStrip = quickEmojiStrip
                )
            },
            onNavigateToLanguages = onNavigateToLanguages
        )

        // Personal Dictionary & Slang Learning
        ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Learned Vocabulary (${learnedWords.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (learnedWords.isNotEmpty()) {
                        OutlinedButton(onClick = {
                            viewModel.clearPersonalDictionary()
                            onShowSnackbar("Cleared learned dictionary")
                        }) {
                            Text("Reset", fontSize = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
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
                            if (newSlangInput.isNotBlank()) {
                                viewModel.addCustomLearnedSlang(newSlangInput)
                                newSlangInput = ""
                                onShowSnackbar("Word learned!")
                            }
                        },
                        modifier = Modifier.height(52.dp).testTag("settings_add_slang_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add word")
                    }
                }
                Spacer(Modifier.height(8.dp))
                learnedWords.take(12).forEach { entry ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    ) {
                        Text(entry.word, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text("×${entry.frequency}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        IconButton(onClick = { viewModel.deleteLearnedWord(entry.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Forget word", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Toolbar Customization
        ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Customize Toolbar Order", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                prefs.toolbarOrder.forEachIndexed { idx, id ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(id.replaceFirstChar { it.uppercase() }, modifier = Modifier.weight(1f))
                        IconButton(
                            onClick = { viewModel.moveToolbarItem(idx, idx - 1) },
                            enabled = idx > 0
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { viewModel.moveToolbarItem(idx, idx + 1) },
                            enabled = idx < prefs.toolbarOrder.lastIndex
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Optional Permissions Center
        ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
                Text("Optional Permissions", style = MaterialTheme.typography.titleMedium)
                Text(
                    "All permissions below are optional. You can use Encodal SwiftKey without granting them.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PermissionRow(
                    icon = Icons.Default.Mic,
                    title = "Microphone",
                    desc = "Voice-to-text typing directly from the keyboard",
                    granted = micPermission,
                    onRequest = { permLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                )
                PermissionRow(
                    icon = Icons.Default.CameraAlt,
                    title = "Camera",
                    desc = "Take photos for custom keyboard themes or sharing",
                    granted = camPermission,
                    onRequest = { permLauncher.launch(Manifest.permission.CAMERA) }
                )
                PermissionRow(
                    icon = Icons.Default.Contacts,
                    title = "Contacts",
                    desc = "Easy recipient name entry while composing messages",
                    granted = contactsPermission,
                    onRequest = { permLauncher.launch(Manifest.permission.READ_CONTACTS) }
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Photos & Videos", fontWeight = FontWeight.SemiBold)
                        Text("Uses privacy-safe Android Photo Picker (no storage permission needed)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Default.CheckCircle, contentDescription = "Private Photo Picker", tint = AccentEmerald)
                }
            }
        }

        // App Updates & What's New
        ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.NewReleases, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("What's New & App Updates", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (prefs.githubRepoSlug.isNotBlank()) {
                                "v${BuildConfig.VERSION_NAME} • Repo: ${prefs.githubRepoSlug}"
                            } else {
                                "v${BuildConfig.VERSION_NAME} • GitHub Releases APK Updater"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = onOpenUpdateModal,
                    modifier = Modifier.fillMaxWidth().testTag("settings_open_update_modal_btn")
                ) {
                    Icon(Icons.Default.NewReleases, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open What's New & Check APK Updates")
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}


@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String,
    granted: Boolean,
    onRequest: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (granted) {
            Icon(Icons.Default.CheckCircle, contentDescription = "Granted", tint = AccentEmerald)
        } else {
            OutlinedButton(onClick = onRequest) {
                Text("Allow", fontSize = 12.sp)
            }
        }
    }
}
