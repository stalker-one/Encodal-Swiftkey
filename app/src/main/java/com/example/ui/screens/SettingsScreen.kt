package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.auth.onGoogleSignInClicked
import com.example.ui.CloudSyncViewModel
import com.example.ui.CloudUiState
import com.example.ui.SwiftKeyViewModel
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.SwiftKeyCobalt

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
    onNavigateToPlayground: (launchResize: Boolean) -> Unit = {},
    onOpenUpdateModal: () -> Unit,
    onShowSnackbar: (String) -> Unit,
    initialSection: String? = null,
    onConsumeInitialSection: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val learnedWords by viewModel.learnedWords.collectAsStateWithLifecycle()

    var currentSection by remember { mutableStateOf(SettingsSection.HUB) }
    LaunchedEffect(initialSection) {
        if (initialSection == "clipboard") {
            currentSection = SettingsSection.CLIPBOARD
            onConsumeInitialSection()
        }
    }
    var showStatsDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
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

    when (currentSection) {
        SettingsSection.TYPING -> {
            TypingSettingsSubScreen(
                prefs = prefs,
                learnedWords = learnedWords,
                viewModel = viewModel,
                onShowSnackbar = onShowSnackbar,
                onBack = { currentSection = SettingsSection.HUB }
            )
            return
        }

        SettingsSection.EMOJI -> {
            EmojiSettingsSubScreen(
                prefs = prefs,
                viewModel = viewModel,
                onShowSnackbar = onShowSnackbar,
                onBack = { currentSection = SettingsSection.HUB }
            )
            return
        }

        SettingsSection.CLIPBOARD -> {
            ClipboardSettingsSubScreen(
                prefs = prefs,
                viewModel = viewModel,
                onNavigateToPlayground = { onNavigateToPlayground(false) },
                onShowSnackbar = onShowSnackbar,
                onBack = { currentSection = SettingsSection.HUB }
            )
            return
        }

        SettingsSection.RICH_INPUT -> {
            RichInputSubScreen(
                prefs = prefs,
                learnedWords = learnedWords,
                viewModel = viewModel,
                onShowSnackbar = onShowSnackbar,
                onBack = { currentSection = SettingsSection.HUB }
            )
            return
        }

        SettingsSection.LAYOUT_KEYS -> {
            BackHandler { currentSection = SettingsSection.HUB }
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .widthIn(max = 720.dp)
            ) {
                SubScreenHeader("Layout & keys") { currentSection = SettingsSection.HUB }
                KeyboardPreferencesSettingsCard(
                    prefs = prefs,
                    onHeightScaleChange = viewModel::setHeightScale,
                    onWidthScaleChange = { w -> viewModel.setKeyboardSizeAndPosition(widthScale = w) },
                    onResetSize = viewModel::resetKeyboardSizeAndPosition,
                    onLaunchInteractiveResize = { onNavigateToPlayground(true) },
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
                    onNavigateToLanguages = onNavigateToLanguages,
                    onToggleAlternateSymbolRow = { viewModel.updateToggles(showAlternateSymbolRow = it) }
                )
            }
            return
        }

        SettingsSection.SOUND_VIBRATION -> {
            BackHandler { currentSection = SettingsSection.HUB }
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .widthIn(max = 720.dp)
            ) {
                SubScreenHeader("Sound & vibration") { currentSection = SettingsSection.HUB }
                SoundAndVibrationSettingsCard(
                    prefs = prefs,
                    onToggleHaptic = { viewModel.updateToggles(hapticOnKeypress = it) },
                    onToggleSound = { viewModel.updateToggles(soundOnKeypress = it) },
                    onHapticLevelChange = { viewModel.setFeedbackTuning(hapticIntensityLevel = it) },
                    onSoundVolumeChange = { viewModel.setFeedbackTuning(soundVolume = it) },
                    onLongPressDelayChange = { viewModel.setFeedbackTuning(longPressDelayMs = it) }
                )
            }
            return
        }

        SettingsSection.PRIVACY -> {
            BackHandler { currentSection = SettingsSection.HUB }
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .widthIn(max = 720.dp)
            ) {
                SubScreenHeader("Privacy") { currentSection = SettingsSection.HUB }

                ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        SettingSwitchDescriptionRow(
                            title = "Incognito mode",
                            subtitle = "Pause word learning, clipboard saving, and typing statistics",
                            checked = prefs.incognitoMode,
                            testTagName = "privacy_incognito_toggle"
                        ) { viewModel.updateToggles(incognitoMode = it) }
                    }
                }

                ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
                        Text("Optional Permissions", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "All permissions below are optional. You can use Encodal SwiftKey without granting them.",
                            style = MaterialTheme.typography.bodySmall,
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
                                Text(
                                    "Uses privacy-safe Android Photo Picker (no storage permission needed)",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Default.CheckCircle, contentDescription = "Private Photo Picker", tint = AccentEmerald)
                        }
                    }
                }
            }
            return
        }

        SettingsSection.ACCOUNT -> {
            BackHandler { currentSection = SettingsSection.HUB }
            AccountAndSyncSubScreen(
                cloudSyncViewModel = cloudSyncViewModel,
                isFirebaseAvailable = isFirebaseAvailable,
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                onSignOut = onSignOut,
                onRequestSignIn = onRequestSignIn,
                onShowSnackbar = onShowSnackbar,
                onBack = { currentSection = SettingsSection.HUB }
            )
            return
        }

        SettingsSection.HUB -> Unit
    }

    // Main SwiftKey Settings Hub matching Screenshot 7
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .testTag("settings_hub_screen")
        ) {
            Text(
                text = "SwiftKey settings",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            // Account Header Row (Screenshot 7 top item)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { currentSection = SettingsSection.ACCOUNT }
                    .padding(vertical = 10.dp)
                    .testTag("settings_hub_account")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(SwiftKeyCobalt.copy(alpha = 0.2f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Account",
                        tint = SwiftKeyCobalt,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Account", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Normal)
                    Text(
                        text = userEmail?.takeIf { it.isNotBlank() }
                            ?: userDisplayName?.takeIf { it.isNotBlank() }
                            ?: if (isFirebaseAvailable) "Guest Mode • Tap to Sign in & Sync" else "Local Guest Mode Active",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            SettingsHubRow(Icons.Default.Language, "Languages", "settings_hub_languages") {
                onNavigateToLanguages()
            }
            SettingsHubRow(Icons.Default.Palette, "Themes", "settings_hub_themes") {
                onNavigateToThemes()
            }
            SettingsHubRow(Icons.Default.TextFields, "Typing", "settings_hub_typing") {
                currentSection = SettingsSection.TYPING
            }
            SettingsHubRow(Icons.Default.EmojiEmotions, "Emoji", "settings_hub_emoji") {
                currentSection = SettingsSection.EMOJI
            }
            SettingsHubRow(Icons.Default.ContentPaste, "Clipboard", "settings_hub_clipboard") {
                currentSection = SettingsSection.CLIPBOARD
            }
            SettingsHubRow(Icons.Default.EditNote, "Rich input", "settings_hub_rich_input") {
                currentSection = SettingsSection.RICH_INPUT
            }
            SettingsHubRow(Icons.Default.Keyboard, "Layout & keys", "settings_hub_layout_keys") {
                currentSection = SettingsSection.LAYOUT_KEYS
            }
            SettingsHubRow(Icons.AutoMirrored.Filled.VolumeUp, "Sound & vibration", "settings_hub_sound_vibration") {
                currentSection = SettingsSection.SOUND_VIBRATION
            }
            SettingsHubRow(Icons.Default.Shield, "Privacy", "settings_hub_privacy") {
                currentSection = SettingsSection.PRIVACY
            }
            SettingsHubRow(Icons.Default.StarOutline, "Achievements", "settings_hub_achievements") {
                showStatsDialog = true
            }
            SettingsHubRow(Icons.AutoMirrored.Filled.HelpOutline, "Updates & Release APK", "settings_hub_updates") {
                onOpenUpdateModal()
            }
            SettingsHubRow(Icons.Default.Info, "About Encodal SwiftKey", "settings_hub_about") {
                showAboutDialog = true
            }

            Spacer(Modifier.height(74.dp))
        }

        // Bottom-Right Floating Keyboard Test Button matching Screenshot 7
        FloatingActionButton(
            onClick = { onNavigateToPlayground(false) },
            containerColor = SwiftKeyCobalt,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("settings_try_keyboard_fab")
        ) {
            Icon(Icons.Default.Keyboard, contentDescription = "Open Keyboard Playground")
        }
    }

    if (showStatsDialog) {
        AlertDialog(
            onDismissRequest = { showStatsDialog = false },
            title = { Text("Your Typing Achievements") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Words Learned: ${learnedWords.size}")
                    Text("Flow Swipes Completed: ${prefs.totalSwipesCompleted}")
                    Text("Total Keystrokes Saved: ${prefs.totalKeystrokesSaved}")
                    Text("Active Languages: ${prefs.activeLanguageCodes.size}")
                }
            },
            confirmButton = {
                TextButton(onClick = { showStatsDialog = false }) { Text("Nice!") }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("Encodal SwiftKey") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Version: v${BuildConfig.VERSION_NAME}")
                    Text("Multilingual Engine: 700+ languages with bilingual transliteration & real-time translation")
                    Text("Privacy: Works 100% locally in Guest Mode with optional Google Sign-In Cloud Sync.")
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SettingsHubRow(
    icon: ImageVector,
    title: String,
    testTagName: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp)
            .testTag(testTagName)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun AccountAndSyncSubScreen(
    cloudSyncViewModel: CloudSyncViewModel?,
    isFirebaseAvailable: Boolean,
    userDisplayName: String?,
    userEmail: String?,
    onSignOut: () -> Unit,
    onRequestSignIn: () -> Unit,
    onShowSnackbar: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .widthIn(max = 720.dp)
    ) {
        SubScreenHeader("Account & Cloud Sync", onBack)

        if (cloudSyncViewModel == null) {
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) {
                runCatching { CredentialManager.create(context) }.getOrNull()
            }
            var signInLoading by remember { mutableStateOf(false) }
            var signInError by remember { mutableStateOf<String?>(null) }

            ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = if (isFirebaseAvailable) "Guest Mode Active" else "Local Mode Active",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (isFirebaseAvailable) {
                            "Using keyboard without login. All themes, 700+ languages, AI tools & local clipboard work locally. Sign in with Google to sync pinned clips & settings across devices."
                        } else {
                            "Google Sign-In & Cloud Sync require Firebase config in the build. All local keyboard features remain active."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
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
                            ) { Text("Login Screen", fontSize = 12.sp) }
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
                        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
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
                        OutlinedButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_btn")) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", modifier = Modifier.size(16.dp))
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
                            var showCloudWords by remember { mutableStateOf(false) }
                            var showCloudClips by remember { mutableStateOf(false) }
                            val sortedCloudWords = remember(snapshot.cloudWords) {
                                snapshot.cloudWords.sortedWith(
                                    compareByDescending<com.example.data.remote.CloudLearnedWord> { it.frequency }
                                        .thenBy { it.word.lowercase() }
                                )
                            }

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
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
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

                            HorizontalDivider()

                            // Collapsible Synced Cloud Words (hidden by default until clicked)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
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
                                    if (sortedCloudWords.isEmpty()) {
                                        Text(
                                            text = "No cloud words synced yet. Type words and tap Sync to Cloud.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        sortedCloudWords.forEach { cw ->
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
                                                    onClick = { cloudSyncViewModel.deleteCloudWord(cw.id) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete cloud word", modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider()

                            // Collapsible Synced Cloud Clips (hidden by default until clicked)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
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
                                    if (snapshot.cloudClips.isEmpty()) {
                                        Text(
                                            text = "No cloud clips synced yet.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        snapshot.cloudClips.forEach { cc ->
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
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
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
            OutlinedButton(onClick = onRequest) { Text("Allow", fontSize = 12.sp) }
        }
    }
}
