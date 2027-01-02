package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.keyboard.ui.KeyboardCallbacks
import com.example.keyboard.ui.SwiftKeyKeyboardSurface
import com.example.ui.SwiftKeyViewModel
import com.example.ui.components.OcrScannerDialog
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.SwiftKeyCobalt
import com.example.ui.theme.SwiftKeyCyan
import com.example.ui.theme.SwiftKeyMidnight

@Composable
fun HomeScreen(
    viewModel: SwiftKeyViewModel,
    userAccountLabel: String = "Account",
    startInResizeMode: Boolean = false,
    onConsumeStartResizeMode: () -> Unit = {},
    openOcrOnStart: Boolean = false,
    onConsumeOpenOcr: () -> Unit = {},
    onNavigateToThemes: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToClipboardSettings: () -> Unit = onNavigateToSettings,
    onNavigateToAiStudio: () -> Unit = {},
    onNavigateToLanguages: () -> Unit = {},
    onOpenUpdateModal: () -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val imeStatus by viewModel.imeStatus.collectAsStateWithLifecycle()
    val sandboxText by viewModel.sandboxText.collectAsStateWithLifecycle()
    val sandboxCursor by viewModel.sandboxCursor.collectAsStateWithLifecycle()
    val predictions by viewModel.predictions.collectAsStateWithLifecycle()
    val clipboardItems by viewModel.clipboardItems.collectAsStateWithLifecycle()
    val aiCreations by viewModel.aiCreations.collectAsStateWithLifecycle()
    val topLearnedEmojis by viewModel.topLearnedEmojis.collectAsStateWithLifecycle()
    val learnedWords by viewModel.learnedWords.collectAsStateWithLifecycle()
    val inlineCopilotOutput by viewModel.inlineCopilotOutput.collectAsStateWithLifecycle()
    val inlineCopilotLoading by viewModel.inlineCopilotLoading.collectAsStateWithLifecycle()
    val inlineCopilotError by viewModel.inlineCopilotError.collectAsStateWithLifecycle()
    val inlineMultiToneOutput by viewModel.inlineMultiToneOutput.collectAsStateWithLifecycle()
    val inlineMultiToneLoading by viewModel.inlineMultiToneLoading.collectAsStateWithLifecycle()
    val isVoiceListening by viewModel.isVoiceListening.collectAsStateWithLifecycle()
    val ramblerStage by viewModel.ramblerStage.collectAsStateWithLifecycle()
    val liveVoiceTranscript by viewModel.liveVoiceTranscript.collectAsStateWithLifecycle()
    val liveFillersRemovedCount by viewModel.liveFillersRemovedCount.collectAsStateWithLifecycle()
    val liveRemovedFillers by viewModel.liveRemovedFillers.collectAsStateWithLifecycle()
    val voiceRmsLevel by viewModel.voiceRmsLevel.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    val pendingVoicePolish by viewModel.pendingVoicePolish.collectAsStateWithLifecycle()
    val grammarSuggestion by viewModel.grammarSuggestion.collectAsStateWithLifecycle()
    val canUndoGrammar by viewModel.canUndoGrammar.collectAsStateWithLifecycle()
    val spellingCandidates by viewModel.spellingCandidates.collectAsStateWithLifecycle()
    val recentCopiedText by viewModel.recentCopiedText.collectAsStateWithLifecycle()
    val currentOrientation = androidx.compose.ui.platform.LocalConfiguration.current.orientation
    LaunchedEffect(currentOrientation) {
        viewModel.activateVoiceRotationGrace()
    }
    val smartFixResult by viewModel.smartFixResult.collectAsStateWithLifecycle()
    val smartFixLoading by viewModel.smartFixLoading.collectAsStateWithLifecycle()
    val smartFixError by viewModel.smartFixError.collectAsStateWithLifecycle()
    val contactSuggestions by viewModel.contactSuggestions.collectAsStateWithLifecycle()

    var showContactsRow by remember { mutableStateOf(false) }
    var showOcrDialog by remember { mutableStateOf(false) }
    var resizeTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(startInResizeMode) {
        if (startInResizeMode) {
            resizeTrigger++
            onConsumeStartResizeMode()
        }
    }

    LaunchedEffect(openOcrOnStart) {
        if (openOcrOnStart) {
            showOcrDialog = true
            onConsumeOpenOcr()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceRecognition()
        } else {
            onShowSnackbar("Microphone permission is needed for Voice-to-Text.")
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.loadContactsForQuickInsert()
            showContactsRow = true
        } else {
            onShowSnackbar("Contacts permission was declined.")
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshImeStatus()
                viewModel.refreshRecentCopiedClipboard()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val letterRows = remember(prefs.currentLanguageCode, prefs.keyRowPreset) {
        viewModel.getLayoutRowsForCurrentLanguage()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Scrollable top companion area
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
        ) {
            // Hero Setup Card
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SwiftKeyMidnight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(R.drawable.img_hero_copilot),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.42f,
                        modifier = Modifier.matchParentSize()
                    )
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(SwiftKeyCyan.copy(alpha = 0.22f))
                            ) {
                                Icon(
                                    Icons.Default.Keyboard,
                                    contentDescription = null,
                                    tint = SwiftKeyCyan
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Encodal SwiftKey AI",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = when {
                                        imeStatus.isSelectedDefault -> "Active across all apps • Copilot Ready"
                                        imeStatus.isEnabledInSystem -> "Enabled — switch to Encodal SwiftKey"
                                        else -> "Enable system keyboard or test live below"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                            if (imeStatus.isSelectedDefault) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Active",
                                    tint = AccentEmerald
                                )
                            }
                            IconButton(
                                onClick = onOpenUpdateModal,
                                modifier = Modifier.testTag("home_whats_new_btn")
                            ) {
                                Icon(
                                    Icons.Default.NewReleases,
                                    contentDescription = "What's New and Updates",
                                    tint = SwiftKeyCyan
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SwiftKeyCobalt),
                                modifier = Modifier.weight(1f).testTag("home_enable_ime_btn")
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (imeStatus.isEnabledInSystem) "IME Settings" else "1. Enable Keyboard", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                    imm?.showInputMethodPicker()
                                },
                                modifier = Modifier.weight(1f).testTag("home_switch_ime_btn")
                            ) {
                                Icon(Icons.Default.SwitchAccount, contentDescription = null, tint = SwiftKeyCyan, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("2. Switch Input", color = Color.White, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Typing Intelligence Stats Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatPillCard(
                    icon = Icons.Default.Psychology,
                    value = "${learnedWords.size}",
                    label = "Words Learned",
                    tint = SwiftKeyCobalt,
                    modifier = Modifier.weight(1f)
                )
                StatPillCard(
                    icon = Icons.Default.Swipe,
                    value = "${prefs.totalSwipesCompleted}",
                    label = "Flow Swipes",
                    tint = SwiftKeyCyan,
                    modifier = Modifier.weight(1f)
                )
                StatPillCard(
                    icon = Icons.Default.AutoAwesome,
                    value = "${prefs.totalKeystrokesSaved}",
                    label = "Keys Saved",
                    tint = AccentEmerald,
                    modifier = Modifier.weight(1f)
                )
            }

            // Live Keyboard Sandbox Editor
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Live Keyboard Playground",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.READ_CONTACTS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    viewModel.loadContactsForQuickInsert()
                                    showContactsRow = !showContactsRow
                                } else {
                                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                }
                            },
                            modifier = Modifier.size(36.dp).testTag("sandbox_contacts_btn")
                        ) {
                            Icon(Icons.Default.Contacts, contentDescription = "Insert contact", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(
                            onClick = {
                                viewModel.copySandboxToClipboard()
                                onShowSnackbar("Copied to SwiftKey Clipboard")
                            },
                            modifier = Modifier.size(36.dp).testTag("sandbox_copy_btn")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy text", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(
                            onClick = {
                                viewModel.updateSandboxText("")
                                viewModel.dismissSmartFix()
                            },
                            modifier = Modifier.size(36.dp).testTag("sandbox_clear_btn")
                        ) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear text")
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(88.dp)
                            .padding(vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp)
                        ) {
                            if (sandboxText.isEmpty()) {
                                Text(
                                    "Tap or swipe across the SwiftKey keyboard below, try Copilot AI, Emoji, GIFs, or Voice-to-Text...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                val safeCursor = sandboxCursor.coerceIn(0, sandboxText.length)
                                val displayText = sandboxText.substring(0, safeCursor) + "|" + sandboxText.substring(safeCursor)
                                Text(
                                    text = displayText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("sandbox_text_output")
                                )
                            }
                        }
                    }

                    // Action row: Smart AI Check, Resize, OCR & Voice Status
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        FilledTonalButton(
                            onClick = { viewModel.runSmartFixOnSandbox() },
                            enabled = sandboxText.isNotBlank() && !smartFixLoading,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp).testTag("sandbox_smartfix_btn")
                        ) {
                            if (smartFixLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("AI Smart Fix & Replies", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { resizeTrigger++ },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp).testTag("sandbox_resize_btn")
                        ) {
                            Text("Select size", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { showOcrDialog = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp).testTag("home_scan_ocr_btn")
                        ) {
                            Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Scan Text", fontSize = 12.sp)
                        }

                        if (isVoiceListening) {
                            Text(
                                "Listening...",
                                color = Color(0xFFEF4444),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        } else if (!voiceError.isNullOrBlank()) {
                            Text(
                                voiceError.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Contacts Quick Insert chips
                    AnimatedVisibility(visible = showContactsRow && contactSuggestions.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(top = 6.dp)
                        ) {
                            contactSuggestions.forEach { name ->
                                AssistChip(
                                    onClick = { viewModel.pasteToSandbox(name) },
                                    label = { Text(name, fontSize = 12.sp) }
                                )
                            }
                        }
                    }

                    // SmartFix JSON Result card
                    AnimatedVisibility(visible = smartFixResult != null || !smartFixError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                if (!smartFixError.isNullOrBlank()) {
                                    Text(smartFixError.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                }
                                smartFixResult?.let { res ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "Corrected: ${res.correctedText}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            "Apply",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            modifier = Modifier
                                                .clickable {
                                                    viewModel.replaceSandboxText(res.correctedText)
                                                    viewModel.dismissSmartFix()
                                                }
                                                .padding(6.dp)
                                        )
                                    }
                                    if (res.grammarExplanation.isNotBlank()) {
                                        Text(
                                            text = res.grammarExplanation,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .padding(top = 3.dp)
                                                .testTag("sandbox_smartfix_explanation")
                                        )
                                    }
                                    if (res.quickReplies.isNotEmpty()) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp)
                                        ) {
                                            res.quickReplies.forEach { reply ->
                                                AssistChip(
                                                    onClick = { viewModel.pasteToSandbox(reply) },
                                                    label = { Text(reply, fontSize = 11.5.sp) }
                                                )
                                            }
                                        }
                                    }
                                    if (res.suggestedEmojis.isNotEmpty()) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                            res.suggestedEmojis.forEach { emoji ->
                                                Text(
                                                    emoji,
                                                    fontSize = 20.sp,
                                                    modifier = Modifier.clickable { viewModel.onSandboxEmojiClick(emoji) }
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

            // Swipeable SwiftKey Tips Carousel
            KeyboardTipsCarousel(
                onSwitchLanguage = {
                    viewModel.cycleLanguage()
                    onShowSnackbar("Switched keyboard language")
                },
                onTryRomanUrdu = {
                    viewModel.updateSandboxText("Assalam alaikum! Kya haal ")
                    onShowSnackbar("Roman Urdu sample loaded in Playground")
                },
                onOpenCopilot = onNavigateToAiStudio,
                onOpenLanguages = onNavigateToLanguages,
                onResizeKeyboard = { resizeTrigger++ }
            )
        }

        // Docked Live SwiftKey Keyboard Surface
        val keyboardCallbacks = remember(userAccountLabel, context) {
            KeyboardCallbacks(
                onKeyText = viewModel::onSandboxKeyText,
                onBackspace = viewModel::onSandboxBackspace,
                onBackspaceWord = viewModel::onSandboxBackspaceWord,
                onEnter = viewModel::onSandboxEnter,
                onSpace = viewModel::onSandboxSpace,
                onPredictionClick = viewModel::onSandboxPredictionClick,
                onEmojiClick = viewModel::onSandboxEmojiClick,
                onStickerClick = viewModel::onSandboxStickerClick,
                onSwipePathFinished = viewModel::onSandboxSwipeFinished,
                onCycleLanguage = viewModel::cycleLanguage,
                onVoiceClick = {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) viewModel.startVoiceRecognition()
                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                onArrowKey = viewModel::onSandboxArrowKey,
                onOpenThemesHub = onNavigateToThemes,
                onAskCopilot = viewModel::runInlineCopilotAsk,
                onRewriteTone = viewModel::runInlineToneRewrite,
                onRewriteAllTones = viewModel::runInlineRewriteAllTones,
                onEnhanceText = viewModel::runInlineEnhance,
                onComposeDraft = viewModel::runInlineCompose,
                onComposeDraftWithFormat = viewModel::runInlineCompose,
                onCopyText = { text ->
                    viewModel.copyTextToClipboard(text)
                    onShowSnackbar("Copied Copilot output")
                },
                onTranslateText = { text, src, tgt, preferFree ->
                    viewModel.runInlineTranslate(text, src, tgt, preferFree)
                },
                onReplaceEditorText = viewModel::replaceSandboxText,
                onSelectAll = {
                    if (viewModel.sandboxText.value.isNotBlank()) {
                        viewModel.copySandboxToClipboard()
                        onShowSnackbar("Selected & copied playground text")
                    }
                },
                onCopyAll = {
                    viewModel.copySandboxToClipboard()
                    onShowSnackbar("Copied to SwiftKey Clipboard")
                },
                onCutAll = {
                    viewModel.cutSandboxText()
                    onShowSnackbar("Cut to SwiftKey Clipboard")
                },
                onMoveCursorHome = viewModel::moveSandboxCursorHome,
                onMoveCursorEnd = viewModel::moveSandboxCursorEnd,
                onMoveToolbarItem = viewModel::moveToolbarItem,
                onToggleToolbarItem = viewModel::toggleToolbarItem,
                onResetToolbarOrder = viewModel::resetToolbarOrder,
                onPasteClipboard = viewModel::pasteToSandbox,
                onToggleClipboardPin = viewModel::toggleClipboardPin,
                onDeleteClipboard = viewModel::deleteClipboardItem,
                onClearUnpinnedClipboard = {
                    context.startActivity(com.example.security.ClipboardSecurityActivity.clearUnpinnedIntent(context))
                },
                onRestoreClipboard = viewModel::restoreClipboardItem,
                onAddClipboardClip = { clipText ->
                    viewModel.saveCustomClipboardClip(clipText)
                    onShowSnackbar("Clip saved")
                },
                onOpenClipboardSettings = onNavigateToClipboardSettings,
                onOpenAiStudio = onNavigateToAiStudio,
                onApplyAiCreationTheme = { entity ->
                    viewModel.applySavedCreationAsTheme(entity)
                    onShowSnackbar("Applied AI creation as keyboard theme")
                },
                onShareAiCreation = { entity ->
                    viewModel.shareSavedCreation(context, entity.filePath)
                },
                onInsertAiCreation = { entity ->
                    val summary = listOf(entity.topCaption, entity.title, entity.bottomCaption)
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString(" ")
                    viewModel.pasteToSandbox(summary.ifBlank { entity.prompt })
                    onShowSnackbar("Inserted AI creation")
                },
                onHeightChange = viewModel::setHeightScale,
                onLayoutChange = viewModel::setLayoutMode,
                onKeyRowPresetChange = viewModel::setKeyRowPreset,
                onToggleNumberRow = {
                    viewModel.updateToggles(showNumberRow = !viewModel.prefs.value.showNumberRow)
                },
                onToggleAlternateSymbolRow = {
                    viewModel.updateToggles(showAlternateSymbolRow = !viewModel.prefs.value.showAlternateSymbolRow)
                },
                onToggleArrows = {
                    viewModel.updateToggles(showArrowKeys = !viewModel.prefs.value.showArrowKeys)
                },
                onToggleQuickEmojiStrip = {
                    viewModel.updateToggles(showQuickEmojiStrip = !viewModel.prefs.value.showQuickEmojiStrip)
                },
                onLocalSpellFix = viewModel::applyOfflineSpellcheck,
                onResizeDimensions = viewModel::setKeyboardSizeAndPosition,
                onResetResizeDimensions = viewModel::resetKeyboardSizeAndPosition,
                onToggleTransliteration = {
                    val next = !viewModel.prefs.value.transliterationEnabled
                    viewModel.updateToggles(transliterationEnabled = next)
                    onShowSnackbar(if (next) "Transliteration (aあ) enabled" else "Transliteration disabled")
                },
                onToggleAutoCorrect = {
                    val next = !viewModel.prefs.value.autoCorrectEnabled
                    viewModel.updateToggles(autoCorrectEnabled = next)
                    onShowSnackbar(if (next) "Autocorrect enabled" else "Autocorrect paused")
                },
                onToggleIncognito = {
                    val next = !viewModel.prefs.value.incognitoMode
                    viewModel.updateToggles(incognitoMode = next)
                    onShowSnackbar(if (next) "Incognito mode enabled" else "Incognito mode off")
                },
                onAddCustomWord = { word ->
                    viewModel.addCustomLearnedSlang(word)
                    onShowSnackbar("Saved \"$word\" to dictionary")
                },
                onRemovePrediction = { word ->
                    viewModel.removePredictionWord(word)
                    onShowSnackbar("Removed \"$word\" from predictions")
                },
                onTranslatorLanguagesChange = { src, tgt ->
                    viewModel.setTranslatorLanguages(src, tgt)
                },
                onOpenSettings = onNavigateToSettings,
                onOpenLanguages = onNavigateToLanguages,
                onOpenAccount = onNavigateToSettings,
                userAccountLabel = userAccountLabel,
                onSendKitchenSticker = { file, label ->
                    viewModel.shareSavedCreation(context, file.absolutePath)
                    onShowSnackbar("Mixed $label ready to send")
                },
                onSetActiveFontStyle = { styleId ->
                    viewModel.setActiveFontStyle(styleId)
                },
                onCancelVoice = viewModel::cancelVoiceRecognition,
                onRetryVoice = viewModel::retryVoiceRecognition,
                onOpenOcr = { showOcrDialog = true },
                onApplyGrammarSuggestion = viewModel::applyGrammarSuggestion,
                onDismissGrammarSuggestion = viewModel::dismissGrammarSuggestion,
                onUndoGrammarSuggestion = viewModel::undoGrammarSuggestion,
                onApplyPendingVoicePolish = viewModel::applyPendingVoicePolish,
                onDismissPendingVoicePolish = viewModel::dismissPendingVoicePolish
            )
        }
        SwiftKeyKeyboardSurface(
            prefs = prefs,
            predictions = predictions,
            currentEditorText = sandboxText,
            clipboardItems = clipboardItems,
            topLearnedEmojis = topLearnedEmojis,
            copilotOutput = inlineCopilotOutput,
            copilotLoading = inlineCopilotLoading,
            copilotError = inlineCopilotError ?: voiceError,
            multiToneOutputs = inlineMultiToneOutput,
            multiToneLoading = inlineMultiToneLoading,
            isVoiceListening = isVoiceListening,
            isVoiceRefining = ramblerStage == com.example.ime.RamblerDictationStage.REFINING,
            liveVoiceTranscript = liveVoiceTranscript,
            liveFillersRemovedCount = liveFillersRemovedCount,
            liveRemovedFillers = liveRemovedFillers,
            voiceRmsLevel = voiceRmsLevel,
            voiceErrorHint = voiceError,
            pendingVoicePolish = pendingVoicePolish,
            grammarSuggestion = grammarSuggestion,
            canUndoGrammar = canUndoGrammar,
            spellingCandidates = spellingCandidates,
            recentCopiedText = recentCopiedText,
            letterRows = letterRows,
            externalResizeTrigger = resizeTrigger,
            aiCreations = aiCreations,
            callbacks = keyboardCallbacks
        )
    }

    if (showOcrDialog) {
        OcrScannerDialog(
            onDismiss = { showOcrDialog = false },
            onInsertText = { text ->
                viewModel.pasteToSandbox(text)
                showOcrDialog = false
                onShowSnackbar("Inserted scanned text")
            }
        )
    }
}

@Composable
private fun StatPillCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

private data class KeyboardTipItem(
    val title: String,
    val body: String,
    val actionLabel: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val tint: Color,
    val onAction: () -> Unit
)

@Composable
private fun KeyboardTipsCarousel(
    onSwitchLanguage: () -> Unit,
    onTryRomanUrdu: () -> Unit,
    onOpenCopilot: () -> Unit,
    onOpenLanguages: () -> Unit,
    onResizeKeyboard: () -> Unit
) {
    val tips = remember(onSwitchLanguage, onTryRomanUrdu, onOpenCopilot, onOpenLanguages, onResizeKeyboard) {
        listOf(
            KeyboardTipItem(
                title = "Roman Urdu & Bilingual Spacebar",
                body = "Type Roman Urdu ('kya haal hai') or English seamlessly — swipe the spacebar to toggle English (US) / اردو.",
                actionLabel = "Try Roman Urdu",
                icon = Icons.Default.Language,
                tint = SwiftKeyCobalt,
                onAction = onTryRomanUrdu
            ),
            KeyboardTipItem(
                title = "Copilot AI Editor & Tone",
                body = "Fix grammar with diff highlights and compare Professional, Casual, Funny & Social Post tones in one tap.",
                actionLabel = "Open Copilot",
                icon = Icons.Default.AutoAwesome,
                tint = SwiftKeyCyan,
                onAction = onOpenCopilot
            ),
            KeyboardTipItem(
                title = "Live Translate (English → اردو)",
                body = "Tap Translate in the keyboard bar to translate messages inline and insert or replace directly.",
                actionLabel = "Languages",
                icon = Icons.Default.Translate,
                tint = AccentEmerald,
                onAction = onOpenLanguages
            ),
            KeyboardTipItem(
                title = "Create Stickers, GIFs & Kaomoji",
                body = "Open Emoji to browse GIFs, Stickers, and Kaomoji, or switch to Create for custom AI stickers.",
                actionLabel = "Create Art",
                icon = Icons.Default.EmojiEmotions,
                tint = SwiftKeyCobalt,
                onAction = onOpenCopilot
            ),
            KeyboardTipItem(
                title = "Resize & Long-Press Punctuation",
                body = "Open '...' > Resize to drag height and width, or long-press '.' to slide straight to '?' and symbols.",
                actionLabel = "Resize Keyboard",
                icon = Icons.Default.OpenWith,
                tint = SwiftKeyCyan,
                onAction = onResizeKeyboard
            )
        )
    }

    val pagerState = rememberPagerState(pageCount = { tips.size })

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_tips_carousel")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(bottom = 6.dp, start = 2.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lightbulb,
                contentDescription = null,
                tint = SwiftKeyCobalt,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Swipe Tips",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("home_tips_dots")
            ) {
                repeat(tips.size) { idx ->
                    val selected = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .size(width = if (selected) 16.dp else 6.dp, height = 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                            )
                    )
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            pageSpacing = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val tip = tips[page]
            ElevatedCard(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_tip_card_$page")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(tip.tint.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = tip.icon,
                            contentDescription = tip.title,
                            tint = tip.tint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tip.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tip.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = tip.onAction,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp).testTag("home_tip_action_$page")
                    ) {
                        Text(tip.actionLabel, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}
