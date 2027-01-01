package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.ai.getAppCheckDiagnostics
import com.example.keyboard.model.KeyboardThemeCatalog
import com.example.ui.CloudSyncViewModel
import com.example.ui.SwiftKeyViewModel
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.SwiftKeyCobalt
import com.example.ui.theme.SwiftKeyCyan
import com.example.ui.theme.SwiftKeyIndigo
import kotlin.math.roundToInt

private data class SettingsHubDestination(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tintColor: Color,
    val testTagName: String,
    val statusPill: String? = null,
    val keywords: String = "",
    val onClick: () -> Unit
)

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
    val clipboardItems by viewModel.clipboardItems.collectAsStateWithLifecycle()
    val totalClipboardCount by viewModel.totalClipboardCount.collectAsStateWithLifecycle()
    val pinnedClipboardCount by viewModel.pinnedClipboardCount.collectAsStateWithLifecycle()
    val textShortcuts by viewModel.textShortcuts.collectAsStateWithLifecycle()
    val backupTransferState by viewModel.backupTransferState.collectAsStateWithLifecycle()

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
    var searchQuery by remember { mutableStateOf("") }

    val appCheckDiagnostics = remember(context, currentSection) {
        getAppCheckDiagnostics(context)
    }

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
            SettingsBackdropContainer {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    ModernSubScreenTopBar(
                        title = "Layout & keys",
                        subtitle = "Key rows, sizing & visual precision",
                        onBack = { currentSection = SettingsSection.HUB }
                    )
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
                    Spacer(Modifier.height(16.dp))
                }
            }
            return
        }

        SettingsSection.SOUND_VIBRATION -> {
            BackHandler { currentSection = SettingsSection.HUB }
            SettingsBackdropContainer {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    ModernSubScreenTopBar(
                        title = "Sound & vibration",
                        subtitle = "0–500 ms long-press speed & haptic feedback",
                        onBack = { currentSection = SettingsSection.HUB }
                    )
                    SoundAndVibrationSettingsCard(
                        prefs = prefs,
                        onToggleHaptic = { viewModel.updateToggles(hapticOnKeypress = it) },
                        onToggleSound = { viewModel.updateToggles(soundOnKeypress = it) },
                        onHapticLevelChange = { viewModel.setFeedbackTuning(hapticIntensityLevel = it) },
                        onSoundVolumeChange = { viewModel.setFeedbackTuning(soundVolume = it) },
                        onLongPressDelayChange = { viewModel.setFeedbackTuning(longPressDelayMs = it) },
                        onSoundProfileChange = { viewModel.setFeedbackTuning(soundProfile = it) }
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
            return
        }

        SettingsSection.PRIVACY -> {
            BackHandler { currentSection = SettingsSection.HUB }
            SettingsBackdropContainer {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    ModernSubScreenTopBar(
                        title = "Privacy & permissions",
                        subtitle = "Incognito learning & optional hardware access",
                        onBack = { currentSection = SettingsSection.HUB }
                    )

                    SettingsCategoryHeader(
                        title = "Learning & Data",
                        badge = if (prefs.incognitoMode) "Incognito Active" else "Learning Active"
                    )
                    SettingsGroupSurface {
                        ModernSettingSwitchRow(
                            title = "Incognito mode",
                            subtitle = "Pause word learning, clipboard saving, and typing statistics",
                            checked = prefs.incognitoMode,
                            testTagName = "privacy_incognito_toggle",
                            icon = Icons.Default.VisibilityOff,
                            tintColor = if (prefs.incognitoMode) AccentAmber else SwiftKeyIndigo
                        ) { viewModel.updateToggles(incognitoMode = it) }
                    }

                    SettingsCategoryHeader(title = "Optional Permissions", badge = "Zero Forced")
                    SettingsGroupSurface {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = "All permissions below are strictly optional. Encodal SwiftKey works smoothly without granting them.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                            )
                            SettingsGroupDivider()
                            PermissionRow(
                                icon = Icons.Default.Mic,
                                tintColor = SwiftKeyCobalt,
                                title = "Microphone",
                                desc = "Voice-to-text typing directly from the keyboard",
                                granted = micPermission,
                                onRequest = { permLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                            )
                            SettingsGroupDivider()
                            PermissionRow(
                                icon = Icons.Default.CameraAlt,
                                tintColor = SwiftKeyIndigo,
                                title = "Camera",
                                desc = "Take photos for custom keyboard themes or sharing",
                                granted = camPermission,
                                onRequest = { permLauncher.launch(Manifest.permission.CAMERA) }
                            )
                            SettingsGroupDivider()
                            PermissionRow(
                                icon = Icons.Default.Contacts,
                                tintColor = AccentEmerald,
                                title = "Contacts",
                                desc = "Easy recipient name entry while composing messages",
                                granted = contactsPermission,
                                onRequest = { permLauncher.launch(Manifest.permission.READ_CONTACTS) }
                            )
                            SettingsGroupDivider()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 8.dp)
                            ) {
                                SettingsTonalIconBadge(
                                    icon = Icons.Default.PhotoLibrary,
                                    tintColor = AccentEmerald
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Photos & Videos", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "Uses privacy-safe Android Photo Picker (no storage permission needed)",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Private Photo Picker active",
                                    tint = AccentEmerald
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
            return
        }

        SettingsSection.ACCOUNT -> {
            AccountAndSyncSubScreen(
                cloudSyncViewModel = cloudSyncViewModel,
                isFirebaseAvailable = isFirebaseAvailable,
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                learnedWordsCount = learnedWords.size,
                pinnedClipsCount = pinnedClipboardCount,
                totalClipsCount = totalClipboardCount,
                shortcutsCount = textShortcuts.size,
                syncPredictionsBackup = prefs.syncPredictionsBackup,
                syncPinnedAndShortcutsBackup = prefs.syncPinnedAndShortcutsBackup,
                backupWifiOnly = prefs.backupWifiOnly,
                syncClipboardHistory = prefs.syncClipboardHistory,
                lastBackupTimestampMs = prefs.lastBackupTimestampMs,
                backupTransferState = backupTransferState,
                onTogglePredictionsBackup = { viewModel.updateBackupSettings(syncPredictionsBackup = it) },
                onTogglePinnedAndShortcutsBackup = { viewModel.updateBackupSettings(syncPinnedAndShortcutsBackup = it) },
                onToggleWifiOnly = { viewModel.updateBackupSettings(backupWifiOnly = it) },
                onToggleClipboardSync = { viewModel.updateBackupSettings(syncClipboardHistory = it) },
                onImportVocabularyUri = { viewModel.importSwiftKeyVocabulary(it) },
                onImportClipboardUri = { viewModel.importSwiftKeyClipboard(it) },
                onExportVocabularyUri = { viewModel.exportSwiftKeyVocabulary(it) },
                onExportClipboardUri = { viewModel.exportSwiftKeyClipboard(it) },
                onClearBackupTransferState = { viewModel.clearBackupTransferState() },
                onClearLocalDictionary = {
                    viewModel.clearPersonalDictionary()
                    onShowSnackbar("Personal dictionary cleared")
                },
                onClearUnpinnedClips = {
                    viewModel.clearUnpinnedClipboard()
                    onShowSnackbar("Unpinned clipboard items cleared")
                },
                onSignOut = onSignOut,
                onRequestSignIn = onRequestSignIn,
                onShowSnackbar = onShowSnackbar,
                onBack = { currentSection = SettingsSection.HUB }
            )
            return
        }

        SettingsSection.HUB -> Unit
    }

    val activeThemeName = remember(prefs.activeThemeId) {
        if (prefs.activeThemeId == "custom_photo") {
            "Custom Photo"
        } else {
            KeyboardThemeCatalog.getById(prefs.activeThemeId).name
        }
    }

    val personalizationItems = remember(prefs, activeThemeName) {
        listOf(
            SettingsHubDestination(
                id = "languages",
                title = "Languages",
                subtitle = "${prefs.activeLanguageCodes.size}/5 enabled • Bilingual & Urdu transliteration",
                icon = Icons.Default.Language,
                tintColor = SwiftKeyCobalt,
                testTagName = "settings_hub_languages",
                statusPill = "${prefs.activeLanguageCodes.size}/5",
                keywords = "urdu english bilingual language translate script",
                onClick = onNavigateToLanguages
            ),
            SettingsHubDestination(
                id = "themes",
                title = "Themes",
                subtitle = "$activeThemeName • 100+ studio & photo themes",
                icon = Icons.Default.Palette,
                tintColor = SwiftKeyIndigo,
                testTagName = "settings_hub_themes",
                keywords = "theme color photo background key borders dark light",
                onClick = onNavigateToThemes
            ),
            SettingsHubDestination(
                id = "layout_keys",
                title = "Layout & keys",
                subtitle = "${prefs.layoutMode.label} • Height ${(prefs.heightScale * 100).roundToInt()}% • Resize",
                icon = Icons.Default.Keyboard,
                tintColor = SwiftKeyCyan,
                testTagName = "settings_hub_layout_keys",
                keywords = "number row alternate symbols resize width height one handed split",
                onClick = { currentSection = SettingsSection.LAYOUT_KEYS }
            )
        )
    }

    val typingItems = remember(prefs, learnedWords.size) {
        listOf(
            SettingsHubDestination(
                id = "typing",
                title = "Typing & Predictions",
                subtitle = "${if (prefs.autoCorrectEnabled) "Autocorrect ON" else "Autocorrect OFF"} • ${if (prefs.swipeToTypeEnabled) "Flow Swipe" else "Tap"} • ${learnedWords.size} words",
                icon = Icons.Default.TextFields,
                tintColor = SwiftKeyCobalt,
                testTagName = "settings_hub_typing",
                statusPill = if (prefs.swipeToTypeEnabled) "Fast Flow" else null,
                keywords = "autocorrect swipe flow spacebar prediction learned dictionary capitalize",
                onClick = { currentSection = SettingsSection.TYPING }
            ),
            SettingsHubDestination(
                id = "emoji",
                title = "Emoji & Kaomoji",
                subtitle = if (prefs.emojiPredictionsEnabled) "Emoji predictions & dedicated key ON" else "Emoji suggestions paused",
                icon = Icons.Default.EmojiEmotions,
                tintColor = AccentAmber,
                testTagName = "settings_hub_emoji",
                keywords = "emoji sticker gif strip quick prediction",
                onClick = { currentSection = SettingsSection.EMOJI }
            ),
            SettingsHubDestination(
                id = "clipboard",
                title = "Clipboard & Shortcuts",
                subtitle = if (prefs.rememberCopiedItems) "History ON • Quick text shortcuts" else "Clipboard history paused",
                icon = Icons.Default.ContentPaste,
                tintColor = AccentEmerald,
                testTagName = "settings_hub_clipboard",
                keywords = "clip paste pin shortcut expansion",
                onClick = { currentSection = SettingsSection.CLIPBOARD }
            ),
            SettingsHubDestination(
                id = "rich_input",
                title = "Rich input & Copilot",
                subtitle = "Translate (${prefs.translateTargetLanguage}), Tone & Spell Check",
                icon = Icons.Default.EditNote,
                tintColor = SwiftKeyIndigo,
                testTagName = "settings_hub_rich_input",
                keywords = "ai copilot translate urdu voice sticker gif",
                onClick = { currentSection = SettingsSection.RICH_INPUT }
            )
        )
    }

    val feedbackAndPrivacyItems = remember(prefs) {
        listOf(
            SettingsHubDestination(
                id = "sound_vibration",
                title = "Sound & vibration",
                subtitle = "Long-press ${prefs.longPressDelayMs} ms • ${if (prefs.hapticOnKeypress) "Haptics ON" else "Haptics OFF"}",
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                tintColor = SwiftKeyCyan,
                testTagName = "settings_hub_sound_vibration",
                statusPill = "${prefs.longPressDelayMs} ms",
                keywords = "haptic vibration sound volume long press delay ms speed",
                onClick = { currentSection = SettingsSection.SOUND_VIBRATION }
            ),
            SettingsHubDestination(
                id = "privacy",
                title = "Privacy & Permissions",
                subtitle = if (prefs.incognitoMode) "Incognito Mode Active" else "On-device first • Optional permissions",
                icon = Icons.Default.Shield,
                tintColor = if (prefs.incognitoMode) AccentAmber else AccentEmerald,
                testTagName = "settings_hub_privacy",
                statusPill = if (prefs.incognitoMode) "Incognito" else null,
                keywords = "incognito microphone camera contacts photo picker privacy",
                onClick = { currentSection = SettingsSection.PRIVACY }
            )
        )
    }

    val systemItems = remember(prefs.totalSwipesCompleted, prefs.totalKeystrokesSaved) {
        listOf(
            SettingsHubDestination(
                id = "achievements",
                title = "Achievements",
                subtitle = "${prefs.totalSwipesCompleted} Flow swipes • ${prefs.totalKeystrokesSaved} keystrokes saved",
                icon = Icons.Default.StarOutline,
                tintColor = AccentAmber,
                testTagName = "settings_hub_achievements",
                keywords = "stats words swipes keystrokes progress",
                onClick = { showStatsDialog = true }
            ),
            SettingsHubDestination(
                id = "updates",
                title = "Updates & Release APK",
                subtitle = "Check build changelog & install package",
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                tintColor = SwiftKeyCobalt,
                testTagName = "settings_hub_updates",
                keywords = "apk update release download version",
                onClick = onOpenUpdateModal
            ),
            SettingsHubDestination(
                id = "about",
                title = "About Encodal SwiftKey",
                subtitle = "v${BuildConfig.VERSION_NAME} • multilingual support & fast engine",
                icon = Icons.Default.Info,
                tintColor = SwiftKeyIndigo,
                testTagName = "settings_hub_about",
                keywords = "version build about help",
                onClick = { showAboutDialog = true }
            )
        )
    }

    val allDestinations = remember(personalizationItems, typingItems, feedbackAndPrivacyItems, systemItems) {
        personalizationItems + typingItems + feedbackAndPrivacyItems + systemItems
    }

    SettingsBackdropContainer {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("settings_hub_screen")
            ) {
                // Modern Branded Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SwiftKey Settings",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Fast predictions, themes & AI Copilot control",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = (if (prefs.incognitoMode) AccentAmber else AccentEmerald).copy(alpha = 0.14f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (prefs.incognitoMode) Icons.Default.VisibilityOff else Icons.Default.Speed,
                                contentDescription = null,
                                tint = if (prefs.incognitoMode) AccentAmber else AccentEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (prefs.incognitoMode) "Incognito" else "Turbo Engine",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (prefs.incognitoMode) AccentAmber else AccentEmerald
                            )
                        }
                    }
                }

                // Live Settings Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search settings, autocorrect, delay, Urdu…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search settings"
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = SwiftKeyCobalt,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_search_input")
                )

                val trimmedQuery = searchQuery.trim().lowercase()
                if (trimmedQuery.isEmpty()) {
                    // Hero Account + Cloud Sync + App Check Card
                    val attestationColor = when {
                        appCheckDiagnostics.hasTrustedDebugToken -> AccentEmerald
                        appCheckDiagnostics.isConfigured -> AccentAmber
                        else -> AccentCoral
                    }
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, SwiftKeyCobalt.copy(alpha = 0.28f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { currentSection = SettingsSection.ACCOUNT }
                            .testTag("settings_hub_account")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            SwiftKeyCobalt.copy(alpha = 0.09f),
                                            SwiftKeyIndigo.copy(alpha = 0.05f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(listOf(SwiftKeyCobalt, SwiftKeyIndigo))
                                        )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = "Account",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Account & Cloud Sync",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = userEmail?.takeIf { it.isNotBlank() }
                                            ?: if (isFirebaseAvailable) {
                                                "Guest Mode • Tap to Sign in or configure AI token"
                                            } else {
                                                "Local Guest Mode Active"
                                            },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = (if (cloudSyncViewModel != null) AccentEmerald else SwiftKeyCobalt).copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = if (cloudSyncViewModel != null) "Cloud Sync Ready" else "Local Guest Mode",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (cloudSyncViewModel != null) AccentEmerald else SwiftKeyCobalt,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = attestationColor.copy(alpha = 0.12f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VerifiedUser,
                                            contentDescription = null,
                                            tint = attestationColor,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "AI: ${appCheckDiagnostics.modeLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = attestationColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3-Tile Live Metrics Bento Strip
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MetricBentoTile(
                            label = "Learned Words",
                            value = "${learnedWords.size}",
                            accentColor = SwiftKeyCobalt,
                            icon = Icons.Default.Book,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBentoTile(
                            label = "Languages",
                            value = "${prefs.activeLanguageCodes.size}/5",
                            accentColor = AccentEmerald,
                            icon = Icons.Default.Language,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBentoTile(
                            label = "Long Press",
                            value = "${prefs.longPressDelayMs} ms",
                            accentColor = SwiftKeyIndigo,
                            icon = Icons.Default.Timer,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    SettingsDestinationGroup(
                        header = "Personalization",
                        badge = "${prefs.activeLanguageCodes.size} Active",
                        items = personalizationItems
                    )
                    SettingsDestinationGroup(
                        header = "Smart Typing & Input",
                        badge = if (prefs.autoCorrectEnabled) "Autocorrect ON" else null,
                        items = typingItems
                    )
                    SettingsDestinationGroup(
                        header = "Feedback & Privacy",
                        badge = if (prefs.incognitoMode) "Incognito" else null,
                        items = feedbackAndPrivacyItems
                    )
                    SettingsDestinationGroup(
                        header = "System & Updates",
                        badge = "v${BuildConfig.VERSION_NAME}",
                        items = systemItems
                    )
                } else {
                    val matchingQuickToggles = remember(trimmedQuery, prefs) {
                        buildList {
                            if ("autocorrect spelling smart".contains(trimmedQuery) || "autocorrect".contains(trimmedQuery)) {
                                add(
                                    Triple("Smart Autocorrect", "Fix mistyped words automatically on space", prefs.autoCorrectEnabled) to
                                        { v: Boolean -> viewModel.updateToggles(autoCorrectEnabled = v) }
                                )
                            }
                            if ("number row digits 123".contains(trimmedQuery)) {
                                add(
                                    Triple("Dedicated Number Row", "Always show 1–0 above the keyboard", prefs.showNumberRow) to
                                        { v: Boolean -> viewModel.updateToggles(showNumberRow = v) }
                                )
                            }
                            if ("alternate symbol row punctuation".contains(trimmedQuery)) {
                                add(
                                    Triple("Alternate Symbol Row", "Show quick @ # $ % & ( ) row", prefs.showAlternateSymbolRow) to
                                        { v: Boolean -> viewModel.updateToggles(showAlternateSymbolRow = v) }
                                )
                            }
                            if ("swipe flow gesture typing".contains(trimmedQuery)) {
                                add(
                                    Triple("Swipe-to-Type (Flow)", "Glide across letters for fast word entry", prefs.swipeToTypeEnabled) to
                                        { v: Boolean -> viewModel.updateToggles(swipeToTypeEnabled = v) }
                                )
                            }
                            if ("haptic vibration feedback".contains(trimmedQuery)) {
                                add(
                                    Triple("Haptic Keypress", "Tactile pulse on instant touch down", prefs.hapticOnKeypress) to
                                        { v: Boolean -> viewModel.updateToggles(hapticOnKeypress = v) }
                                )
                            }
                            if ("incognito privacy learning".contains(trimmedQuery)) {
                                add(
                                    Triple("Incognito Mode", "Pause word learning & clip saving", prefs.incognitoMode) to
                                        { v: Boolean -> viewModel.updateToggles(incognitoMode = v) }
                                )
                            }
                        }
                    }

                    val matchingDestinations = remember(trimmedQuery, allDestinations) {
                        allDestinations.filter { dest ->
                            dest.title.lowercase().contains(trimmedQuery) ||
                                dest.subtitle.lowercase().contains(trimmedQuery) ||
                                dest.keywords.lowercase().contains(trimmedQuery)
                        }
                    }

                    if (matchingQuickToggles.isNotEmpty()) {
                        SettingsCategoryHeader(title = "Quick Toggles", badge = "${matchingQuickToggles.size}")
                        SettingsGroupSurface {
                            matchingQuickToggles.forEachIndexed { idx, (meta, onToggle) ->
                                if (idx > 0) SettingsGroupDivider()
                                ModernSettingSwitchRow(
                                    title = meta.first,
                                    subtitle = meta.second,
                                    checked = meta.third,
                                    icon = when {
                                        meta.first.contains("Autocorrect") -> Icons.Default.AutoFixHigh
                                        meta.first.contains("Flow") -> Icons.Default.Gesture
                                        meta.first.contains("Haptic") -> Icons.Default.Vibration
                                        meta.first.contains("Incognito") -> Icons.Default.VisibilityOff
                                        else -> Icons.Default.Keyboard
                                    },
                                    tintColor = SwiftKeyCobalt,
                                    onCheckedChange = onToggle
                                )
                            }
                        }
                    }

                    if (matchingDestinations.isNotEmpty()) {
                        SettingsDestinationGroup(
                            header = "Matching Sections",
                            badge = "${matchingDestinations.size}",
                            items = matchingDestinations
                        )
                    }

                    if (matchingQuickToggles.isEmpty() && matchingDestinations.isEmpty()) {
                        SettingsGroupSurface {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp)
                            ) {
                                Text(
                                    text = "No settings matching \"$searchQuery\"",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Try searching for \"Urdu\", \"autocorrect\", \"delay\", \"theme\", or \"incognito\".",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(onClick = { searchQuery = "" }) {
                                    Text("Clear Search")
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(84.dp))
            }

            ExtendedFloatingActionButton(
                onClick = { onNavigateToPlayground(false) },
                containerColor = SwiftKeyCobalt,
                contentColor = Color.White,
                icon = {
                    Icon(
                        imageVector = Icons.Default.Keyboard,
                        contentDescription = "Open Keyboard Playground"
                    )
                },
                text = { Text("Test Keyboard", fontWeight = FontWeight.SemiBold) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .testTag("settings_try_keyboard_fab")
            )
        }
    }

    if (showStatsDialog) {
        AlertDialog(
            onDismissRequest = { showStatsDialog = false },
            title = { Text("Your Typing Achievements", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MetricBentoTile(
                            label = "Learned Words",
                            value = "${learnedWords.size}",
                            accentColor = SwiftKeyCobalt,
                            icon = Icons.Default.Book,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBentoTile(
                            label = "Flow Swipes",
                            value = "${prefs.totalSwipesCompleted}",
                            accentColor = SwiftKeyIndigo,
                            icon = Icons.Default.Gesture,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MetricBentoTile(
                            label = "Saved Keys",
                            value = "${prefs.totalKeystrokesSaved}",
                            accentColor = AccentEmerald,
                            icon = Icons.Default.Speed,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBentoTile(
                            label = "Languages",
                            value = "${prefs.activeLanguageCodes.size}/5",
                            accentColor = AccentAmber,
                            icon = Icons.Default.Language,
                            modifier = Modifier.weight(1f)
                        )
                    }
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
            title = { Text("Encodal SwiftKey", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Version v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleSmall,
                        color = SwiftKeyCobalt,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "High-speed prediction & Flow swipe engine with multilingual presets, bilingual Urdu transliteration and translation for supported target languages.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Privacy-first: Works 100% locally in Guest Mode with optional Google Sign-In Cloud Sync and Firebase App Check diagnostics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SettingsDestinationGroup(
    header: String,
    badge: String?,
    items: List<SettingsHubDestination>
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingsCategoryHeader(title = header, badge = badge)
        SettingsGroupSurface {
            items.forEachIndexed { index, item ->
                if (index > 0) SettingsGroupDivider()
                ModernSettingNavRow(
                    icon = item.icon,
                    tintColor = item.tintColor,
                    title = item.title,
                    subtitle = item.subtitle,
                    statusPill = item.statusPill,
                    testTagName = item.testTagName,
                    onClick = item.onClick
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    tintColor: Color,
    title: String,
    desc: String,
    granted: Boolean,
    onRequest: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp)
    ) {
        SettingsTonalIconBadge(icon = icon, tintColor = tintColor)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        if (granted) {
            Icon(Icons.Default.CheckCircle, contentDescription = "$title granted", tint = AccentEmerald)
        } else {
            OutlinedButton(onClick = onRequest) { Text("Allow", fontSize = 12.sp) }
        }
    }
}
