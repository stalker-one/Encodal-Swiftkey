package com.example.keyboard.ui

import android.content.Context
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ai.ComposeFormat
import com.example.ai.RewriteTone
import com.example.ai.TextEnhancement
import com.example.data.local.ClipboardItemEntity
import com.example.data.local.SavedAiCreationEntity
import com.example.data.prefs.KeyRowPreset
import com.example.data.prefs.KeyboardLayoutMode
import com.example.data.prefs.KeyboardPreferences
import com.example.keyboard.audio.KeySoundProfile
import com.example.keyboard.audio.KeySoundType
import com.example.keyboard.audio.MechanicalKeyFeedbackEngine
import com.example.keyboard.engine.GrammarSuggestion
import com.example.keyboard.engine.PredictionResult
import com.example.keyboard.model.FancyFontCatalog
import com.example.keyboard.model.KeyboardLayoutScript
import com.example.keyboard.model.KeyboardThemeCatalog
import com.example.keyboard.model.KeyboardThemeSpec
import com.example.keyboard.model.LanguageCatalog
import com.example.keyboard.model.ReactionGifSticker
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ShiftMode { OFF, ONCE, CAPS_LOCK }

@Immutable
data class KeyboardCallbacks(
    val onKeyText: (String) -> Unit,
    val onBackspace: () -> Unit,
    val onBackspaceWord: () -> Unit,
    val onEnter: () -> Unit,
    val onSpace: () -> Unit,
    val onPredictionClick: (String) -> Unit,
    val onEmojiClick: (String) -> Unit,
    val onStickerClick: (ReactionGifSticker) -> Unit,
    val onSwipePathFinished: (List<Offset>) -> Unit,
    val onCycleLanguage: () -> Unit,
    val onVoiceClick: () -> Unit,
    val onArrowKey: (Int) -> Unit, // 0=left,1=up,2=down,3=right
    val onOpenThemesHub: () -> Unit,
    val onAskCopilot: (String) -> Unit,
    val onRewriteTone: (String, RewriteTone) -> Unit,
    val onEnhanceText: (String, TextEnhancement) -> Unit = { _, _ -> },
    val onComposeDraft: (String, RewriteTone) -> Unit,
    val onComposeDraftWithFormat: (String, RewriteTone, ComposeFormat) -> Unit = { topic, tone, _ ->
        onComposeDraft(topic, tone)
    },
    val onCopyText: (String) -> Unit = {},
    val onTranslateText: (text: String, sourceLang: String, targetLang: String, preferFreeGoogle: Boolean) -> Unit,
    val onReplaceEditorText: (String) -> Unit,
    val onSelectAll: () -> Unit,
    val onCopyAll: () -> Unit,
    val onCutAll: () -> Unit,
    val onMoveCursorHome: () -> Unit,
    val onMoveCursorEnd: () -> Unit,
    val onMoveToolbarItem: (Int, Int) -> Unit,
    val onToggleToolbarItem: (String) -> Unit,
    val onResetToolbarOrder: () -> Unit,
    val onPasteClipboard: (String) -> Unit,
    val onToggleClipboardPin: (ClipboardItemEntity) -> Unit,
    val onDeleteClipboard: (ClipboardItemEntity) -> Unit,
    val onClearUnpinnedClipboard: () -> Unit,
    val onAddClipboardClip: (String) -> Unit = {},
    val onOpenClipboardSettings: () -> Unit = {},
    val onOpenAiStudio: () -> Unit = {},
    val onApplyAiCreationTheme: (SavedAiCreationEntity) -> Unit = {},
    val onShareAiCreation: (SavedAiCreationEntity) -> Unit = {},
    val onInsertAiCreation: (SavedAiCreationEntity) -> Unit = {},
    val onHeightChange: (Float) -> Unit,
    val onLayoutChange: (KeyboardLayoutMode) -> Unit,
    val onKeyRowPresetChange: (KeyRowPreset) -> Unit,
    val onToggleNumberRow: () -> Unit,
    val onToggleAlternateSymbolRow: () -> Unit = {},
    val onToggleArrows: () -> Unit,
    val onToggleQuickEmojiStrip: () -> Unit,
    val onResizeDimensions: (heightScale: Float?, widthScale: Float?, offsetRatio: Float?) -> Unit = { _, _, _ -> },
    val onResetResizeDimensions: () -> Unit = {},
    val onToggleTransliteration: () -> Unit = {},
    val onToggleAutoCorrect: () -> Unit = {},
    val onToggleIncognito: () -> Unit = {},
    val onAddCustomWord: (String) -> Unit = {},
    val onRemovePrediction: (String) -> Unit = {},
    val onTranslatorLanguagesChange: (sourceLang: String?, targetLang: String?) -> Unit = { _, _ -> },
    val onRewriteAllTones: (String) -> Unit = {},
    val onLocalSpellFix: (String) -> String? = { null },
    val onOpenSettings: () -> Unit = {},
    val onOpenLanguages: () -> Unit = {},
    val onOpenAccount: () -> Unit = onOpenSettings,
    val userAccountLabel: String = "Account",
    val onSendKitchenSticker: (File, String) -> Unit = { _, _ -> },
    val onSetActiveFontStyle: (String) -> Unit = {},
    val onCancelVoice: () -> Unit = {},
    val onRetryVoice: () -> Unit = onVoiceClick,
    val onOpenOcr: () -> Unit = {},
    val onApplyGrammarSuggestion: (GrammarSuggestion) -> Unit = {},
    val onDismissGrammarSuggestion: (GrammarSuggestion) -> Unit = {},
    val onUndoGrammarSuggestion: () -> Unit = {},
    val onUndoEdit: () -> Unit = {},
    val onRedoEdit: () -> Unit = {},
    val onApplyPendingVoicePolish: () -> Unit = {},
    val onDismissPendingVoicePolish: () -> Unit = {}
)

@Composable
fun SwiftKeyKeyboardSurface(
    prefs: KeyboardPreferences,
    predictions: PredictionResult,
    currentEditorText: String,
    clipboardItems: List<ClipboardItemEntity>,
    topLearnedEmojis: List<String>,
    copilotOutput: String,
    copilotLoading: Boolean,
    copilotError: String?,
    isVoiceListening: Boolean,
    letterRows: List<List<String>>,
    callbacks: KeyboardCallbacks,
    externalResizeTrigger: Int = 0,
    isSystemImeHost: Boolean = false,
    isSensitiveField: Boolean = false,
    aiCreations: List<SavedAiCreationEntity> = emptyList(),
    onDismissKeyboard: () -> Unit = {},
    multiToneOutputs: Map<RewriteTone, String> = emptyMap(),
    multiToneLoading: Boolean = false,
    isVoiceRefining: Boolean = false,
    liveVoiceTranscript: String = "",
    liveFillersRemovedCount: Int = 0,
    liveRemovedFillers: List<String> = emptyList(),
    voiceRmsLevel: Float = 0f,
    voiceErrorHint: String? = null,
    pendingVoicePolish: String? = null,
    grammarSuggestion: GrammarSuggestion? = null,
    canUndoGrammar: Boolean = false,
    canUndoEdit: Boolean = false,
    canRedoEdit: Boolean = false,
    spellingCandidates: List<String> = emptyList(),
    recentCopiedText: String? = null,
    modifier: Modifier = Modifier
) {
    val theme: KeyboardThemeSpec = remember(prefs.activeThemeId, prefs.amoledPureBlackEnabled) {
        KeyboardThemeCatalog.applyAmoledOverride(
            KeyboardThemeCatalog.getById(prefs.activeThemeId),
            prefs.amoledPureBlackEnabled
        )
    }
    val activeLanguage = remember(prefs.currentLanguageCode) {
        LanguageCatalog.getByCode(prefs.currentLanguageCode)
    }
    val spacebarLanguageLabel = remember(prefs.currentLanguageCode, prefs.activeLanguageCodes) {
        if (prefs.activeLanguageCodes.size > 1) {
            val secondaryCode = prefs.activeLanguageCodes.firstOrNull { it != prefs.currentLanguageCode }
            val secondary = secondaryCode?.let { LanguageCatalog.getByCode(it) }
            if (secondary != null) {
                val secName = secondary.nativeName.ifBlank { secondary.displayName.substringBefore(" (") }
                "${activeLanguage.displayName}/$secName"
            } else {
                activeLanguage.displayName
            }
        } else {
            activeLanguage.displayName
        }
    }

    var shiftMode by remember { mutableStateOf(ShiftMode.ONCE) }
    var lastAutoCapText by remember { mutableStateOf(currentEditorText) }
    var showToolbarStrip by remember { mutableStateOf(true) }
    var activePanel by remember { mutableStateOf(KeyboardInlinePanel.NONE) }
    var copilotInitialTab by remember { mutableIntStateOf(0) }
    var showCopilotPopup by remember { mutableStateOf(false) }
    var copilotPopupTab by remember { mutableIntStateOf(0) }
    var editPanelInitialTab by remember { mutableIntStateOf(0) }
    var emojiPanelInitialTab by remember { mutableIntStateOf(0) }
    var floatingOffset by remember { mutableStateOf(Offset.Zero) }
    var isInteractiveResizeActive by remember { mutableStateOf(false) }
    var isResizingDrag by remember { mutableStateOf(false) }
    var draftHeightScale by remember { mutableFloatStateOf(prefs.heightScale) }
    var draftWidthScale by remember { mutableFloatStateOf(prefs.keyboardWidthScale) }
    var draftOffsetRatio by remember { mutableFloatStateOf(prefs.keyboardHorizontalOffsetRatio) }
    var localFontStyleId by remember(prefs.activeFontStyleId) { mutableStateOf(prefs.activeFontStyleId) }
    val transformIfStyled: (String) -> String = { raw ->
        if (!isSensitiveField && localFontStyleId != "normal") {
            FancyFontCatalog.transform(localFontStyleId, raw)
        } else {
            raw
        }
    }

    LaunchedEffect(
        prefs.heightScale,
        prefs.keyboardWidthScale,
        prefs.keyboardHorizontalOffsetRatio,
        isResizingDrag,
        isInteractiveResizeActive
    ) {
        if (!isResizingDrag) {
            draftHeightScale = prefs.heightScale
            draftWidthScale = prefs.keyboardWidthScale
            draftOffsetRatio = prefs.keyboardHorizontalOffsetRatio
        }
    }

    LaunchedEffect(externalResizeTrigger) {
        if (externalResizeTrigger > 0) {
            showCopilotPopup = false
            activePanel = KeyboardInlinePanel.NONE
            isInteractiveResizeActive = true
        }
    }

    LaunchedEffect(currentEditorText, prefs.autoCapitalizeEnabled, isSensitiveField) {
        if (!isSensitiveField && prefs.autoCapitalizeEnabled && currentEditorText != lastAutoCapText) {
            lastAutoCapText = currentEditorText
            val shouldCap = currentEditorText.isEmpty() ||
                currentEditorText.endsWith("\n") ||
                currentEditorText.endsWith(". ") ||
                currentEditorText.endsWith("! ") ||
                currentEditorText.endsWith("? ")
            if (shouldCap && shiftMode == ShiftMode.OFF) {
                shiftMode = ShiftMode.ONCE
            }
        } else {
            lastAutoCapText = currentEditorText
        }
    }

    val translatorSourceLang = prefs.translateSourceLanguage
    val translatorTargetLang = prefs.translateTargetLanguage
    var translatorPreferFreeGoogle by remember { mutableStateOf(true) }
    var liveTranslateBarEnabled by remember { mutableStateOf(false) }
    var liveTranslateCustomInput by remember { mutableStateOf<String?>(null) }
    val effectiveLiveTranslateText = liveTranslateCustomInput ?: currentEditorText

    LaunchedEffect(isSensitiveField) {
        if (isSensitiveField) {
            showCopilotPopup = false
            liveTranslateBarEnabled = false
            liveTranslateCustomInput = null
        }
    }

    val latestTranslateCallback by rememberUpdatedState(callbacks.onTranslateText)
    LaunchedEffect(
        liveTranslateBarEnabled,
        activePanel,
        effectiveLiveTranslateText,
        translatorSourceLang,
        translatorTargetLang,
        translatorPreferFreeGoogle
    ) {
        val usingInlineTranslatorPanel = activePanel == KeyboardInlinePanel.TRANSLATOR ||
            (activePanel == KeyboardInlinePanel.TEXT_EDIT && editPanelInitialTab == 1)
        if (liveTranslateBarEnabled && !usingInlineTranslatorPanel) {
            if (effectiveLiveTranslateText.isBlank()) {
                latestTranslateCallback(
                    "",
                    translatorSourceLang,
                    translatorTargetLang,
                    translatorPreferFreeGoogle
                )
            } else {
                kotlinx.coroutines.delay(380)
                latestTranslateCallback(
                    effectiveLiveTranslateText,
                    translatorSourceLang,
                    translatorTargetLang,
                    translatorPreferFreeGoogle
                )
            }
        }
    }

    val view = LocalView.current
    val context = LocalContext.current
    val soundProfile = remember(prefs.soundProfile) { KeySoundProfile.fromId(prefs.soundProfile) }
    val feedbackEngine = remember(context) { MechanicalKeyFeedbackEngine(context) }
    LaunchedEffect(soundProfile, prefs.soundOnKeypress) {
        if (prefs.soundOnKeypress) {
            feedbackEngine.prepareProfile(soundProfile)
        }
    }
    DisposableEffect(feedbackEngine) {
        onDispose { feedbackEngine.release() }
    }
    fun triggerFeedback(type: KeySoundType = KeySoundType.LETTER) {
        feedbackEngine.playFeedback(
            view = view,
            hapticEnabled = prefs.hapticOnKeypress,
            hapticIntensityLevel = prefs.hapticIntensityLevel,
            soundEnabled = prefs.soundOnKeypress,
            soundVolume = prefs.soundVolume,
            soundProfile = soundProfile,
            type = type
        )
    }

    val isCustomPhoto = prefs.activeThemeId == "custom_photo" && !prefs.customPhotoUri.isNullOrBlank()
    val effectiveKeyBg = if (isCustomPhoto) {
        theme.keyBg.copy(alpha = prefs.customPhotoKeyOpacity)
    } else theme.keyBg
    val effectiveSpecialKeyBg = if (isCustomPhoto) {
        theme.specialKeyBg.copy(alpha = (prefs.customPhotoKeyOpacity - 0.1f).coerceIn(0.25f, 0.95f))
    } else theme.specialKeyBg

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val activeHeightScale = if (isInteractiveResizeActive) draftHeightScale else prefs.heightScale
    val activeWidthScale = if (isInteractiveResizeActive) draftWidthScale else prefs.keyboardWidthScale
    val activeOffsetRatio = if (isInteractiveResizeActive) draftOffsetRatio else prefs.keyboardHorizontalOffsetRatio

    val keyRowHeight = if (isLandscape) {
        (30f * activeHeightScale).coerceIn(26f, 36f).dp
    } else {
        (44f * activeHeightScale).coerceIn(34f, 62f).dp
    }
    val inlineDrawerHeight = if (isLandscape) 196.dp else 292.dp
    val outerModifier = when (prefs.layoutMode) {
        KeyboardLayoutMode.FLOATING -> modifier
            .offset { IntOffset(floatingOffset.x.roundToInt(), floatingOffset.y.roundToInt()) }
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .shadow(14.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
        else -> modifier.fillMaxWidth()
    }

    BoxWithConstraints(modifier = outerModifier) {
        val isWideScreen = maxWidth >= 600.dp
        val availableWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val isOneHanded = prefs.layoutMode == KeyboardLayoutMode.ONE_HANDED_LEFT ||
            prefs.layoutMode == KeyboardLayoutMode.ONE_HANDED_RIGHT
        val widthFraction = when (prefs.layoutMode) {
            KeyboardLayoutMode.ONE_HANDED_LEFT, KeyboardLayoutMode.ONE_HANDED_RIGHT ->
                (0.84f * activeWidthScale).coerceIn(0.68f, 0.92f)
            else -> activeWidthScale.coerceIn(0.72f, 1.0f)
        }
        val maxHorizontalShiftPx = ((1f - widthFraction) * availableWidthPx) / 2f
        val horizontalShiftPx = when (prefs.layoutMode) {
            KeyboardLayoutMode.ONE_HANDED_LEFT -> -maxHorizontalShiftPx
            KeyboardLayoutMode.ONE_HANDED_RIGHT -> maxHorizontalShiftPx
            else -> activeOffsetRatio.coerceIn(-1f, 1f) * maxHorizontalShiftPx
        }
        val containerAlignment = when (prefs.layoutMode) {
            KeyboardLayoutMode.ONE_HANDED_LEFT -> Alignment.CenterStart
            KeyboardLayoutMode.ONE_HANDED_RIGHT -> Alignment.CenterEnd
            else -> Alignment.Center
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isSystemImeHost && prefs.layoutMode != KeyboardLayoutMode.FLOATING) {
                        Modifier
                            .background(Brush.verticalGradient(listOf(theme.bgStart, theme.bgEnd)))
                            .windowInsetsPadding(
                                WindowInsets.navigationBars.union(
                                    WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                                )
                            )
                    } else if (isOneHanded) {
                        Modifier.background(theme.bgStart.copy(alpha = 0.92f))
                    } else {
                        Modifier
                    }
                )
        ) {
            // Side one-handed flip button
            if (isOneHanded) {
                val isLeft = prefs.layoutMode == KeyboardLayoutMode.ONE_HANDED_LEFT
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .align(if (isLeft) Alignment.CenterEnd else Alignment.CenterStart)
                        .width(48.dp)
                        .padding(vertical = 16.dp)
                ) {
                    IconButton(
                        onClick = {
                            callbacks.onLayoutChange(
                                if (isLeft) KeyboardLayoutMode.ONE_HANDED_RIGHT else KeyboardLayoutMode.ONE_HANDED_LEFT
                            )
                        }
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = "Flip side", tint = theme.accent)
                    }
                    IconButton(onClick = { callbacks.onLayoutChange(KeyboardLayoutMode.STANDARD) }) {
                        Icon(Icons.Default.Apps, contentDescription = "Expand full", tint = theme.keyText)
                    }
                }
            }

            // Main Keyboard Container (width & horizontal position reflect live resize state + tablet/landscape cap)
            Box(
                modifier = Modifier
                    .align(containerAlignment)
                    .offset {
                        val xOff = if (isOneHanded) 0 else horizontalShiftPx.roundToInt()
                        IntOffset(xOff, 0)
                    }
                    .then(
                        if (isWideScreen && prefs.layoutMode == KeyboardLayoutMode.STANDARD) {
                            Modifier.fillMaxWidth(widthFraction).widthIn(max = 820.dp)
                        } else {
                            Modifier.fillMaxWidth(widthFraction)
                        }
                    )
                    .background(Brush.verticalGradient(listOf(theme.bgStart, theme.bgEnd)))
            ) {
                if (isCustomPhoto) {
                    AsyncImage(
                        model = Uri.parse(prefs.customPhotoUri),
                        contentDescription = "Custom keyboard photo theme",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color.Black.copy(alpha = prefs.customPhotoDim))
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    if (prefs.layoutMode == KeyboardLayoutMode.FLOATING) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(20.dp)
                                .pointerInput(Unit) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        floatingOffset += dragAmount
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(theme.keyText.copy(alpha = 0.35f))
                            )
                        }
                    }

                    // Dedicated Copilot AI Rewrite, Tone Adjustment, Text Enhancement & Compose Popup Menu above suggestions bar
                    AnimatedVisibility(
                        visible = showCopilotPopup && activePanel == KeyboardInlinePanel.NONE && !isInteractiveResizeActive
                    ) {
                        CopilotPopupMenu(
                            theme = theme,
                            currentEditorText = currentEditorText,
                            initialMode = copilotPopupTab,
                            aiOutput = copilotOutput,
                            isLoading = copilotLoading,
                            errorMessage = copilotError,
                            multiToneOutputs = multiToneOutputs,
                            multiToneLoading = multiToneLoading,
                            onRewriteTone = callbacks.onRewriteTone,
                            onRewriteAllTones = callbacks.onRewriteAllTones,
                            onLocalSpellFix = callbacks.onLocalSpellFix,
                            onSwitchToFreeTranslator = {
                                showCopilotPopup = false
                                translatorPreferFreeGoogle = true
                                liveTranslateBarEnabled = true
                            },
                            onEnhanceText = callbacks.onEnhanceText,
                            onComposeDraft = callbacks.onComposeDraftWithFormat,
                            onAskCopilot = callbacks.onAskCopilot,
                            onReplaceEditorText = { newText ->
                                triggerFeedback()
                                callbacks.onReplaceEditorText(newText)
                                showCopilotPopup = false
                            },
                            onInsertOutput = { text ->
                                triggerFeedback()
                                callbacks.onPasteClipboard(text)
                                showCopilotPopup = false
                            },
                            onCopyOutput = { text ->
                                triggerFeedback()
                                callbacks.onCopyText(text)
                            },
                            onClose = { showCopilotPopup = false }
                        )
                    }

                    // SwiftKey Toolbar, Floating Live Translation Strip & Prediction Bar
                    SwiftKeyTopBar(
                        theme = theme,
                        showToolbar = showToolbarStrip,
                        toolbarOrder = prefs.toolbarOrder,
                        transliterationEnabled = prefs.transliterationEnabled,
                        autoCorrectEnabled = prefs.autoCorrectEnabled,
                        incognitoMode = prefs.incognitoMode,
                        isSensitiveField = isSensitiveField,
                        isCopilotPopupOpen = showCopilotPopup,
                        isFontStyleActive = localFontStyleId != "normal",
                        isCompactHeight = isLandscape,
                        currentEditorText = currentEditorText,
                        predictions = if (prefs.emojiPredictionsEnabled && !isSensitiveField) predictions else predictions.copy(emojiHint = null),
                        isVoiceListening = isVoiceListening,
                        isVoiceRefining = isVoiceRefining,
                        liveVoiceTranscript = liveVoiceTranscript,
                        liveFillersRemovedCount = liveFillersRemovedCount,
                        liveRemovedFillers = liveRemovedFillers,
                        activeLanguageCode = prefs.currentLanguageCode,
                        voiceRmsLevel = voiceRmsLevel,
                        fillerRemovalEnabled = prefs.ramblerVoiceEnabled,
                        voiceErrorHint = voiceErrorHint ?: if (!showCopilotPopup && copilotError != null && (copilotError.contains("Voice", true) || copilotError.contains("Speech", true) || copilotError.contains("Microphone", true))) copilotError else null,
                        pendingVoicePolish = if (!isSensitiveField) pendingVoicePolish else null,
                        grammarSuggestion = if (!isSensitiveField && prefs.grammarCheckEnabled) grammarSuggestion else null,
                        canUndoGrammar = !isSensitiveField && canUndoGrammar,
                        canUndoEdit = !isSensitiveField && !prefs.incognitoMode && canUndoEdit,
                        canRedoEdit = !isSensitiveField && !prefs.incognitoMode && canRedoEdit,
                        onUndoEdit = callbacks.onUndoEdit,
                        onRedoEdit = callbacks.onRedoEdit,
                        spellingCandidates = if (!isSensitiveField && prefs.inlineSpellingEnabled) spellingCandidates else emptyList(),
                        onCancelVoice = callbacks.onCancelVoice,
                        onRetryVoice = callbacks.onRetryVoice,
                        onApplyGrammarSuggestion = callbacks.onApplyGrammarSuggestion,
                        onDismissGrammarSuggestion = callbacks.onDismissGrammarSuggestion,
                        onUndoGrammarSuggestion = callbacks.onUndoGrammarSuggestion,
                        onApplyPendingVoicePolish = callbacks.onApplyPendingVoicePolish,
                        onDismissPendingVoicePolish = callbacks.onDismissPendingVoicePolish,
                        showLastClipOnPredictionBar = prefs.showLastClipOnPredictionBar && !prefs.incognitoMode && !isSensitiveField,
                        latestClipboardText = recentCopiedText?.takeIf { it.isNotBlank() },
                        recentClipboardSnippets = remember(clipboardItems, recentCopiedText, prefs.incognitoMode, isSensitiveField) {
                            if (prefs.incognitoMode || isSensitiveField) emptyList()
                            else com.example.ime.SystemClipboardMonitor.selectRecentClipboardSnippets(
                                items = clipboardItems,
                                activeCopiedText = recentCopiedText,
                                maxAgeMs = if (prefs.clipboardRetentionHours < 0) Long.MAX_VALUE
                                    else prefs.clipboardRetentionHours.toLong() * 3_600_000L,
                                sortOrder = prefs.clipboardSortOrder
                            )
                        },
                        liveTranslateEnabled = liveTranslateBarEnabled,
                        isTranslatorActive = liveTranslateBarEnabled ||
                            activePanel == KeyboardInlinePanel.TRANSLATOR ||
                            (activePanel == KeyboardInlinePanel.TEXT_EDIT && editPanelInitialTab == 1),
                        translatorSourceLang = translatorSourceLang,
                        translatorTargetLang = translatorTargetLang,
                        translatorPreferFreeGoogle = translatorPreferFreeGoogle,
                        liveTranslateInputText = effectiveLiveTranslateText,
                        hasCustomLiveTranslateDraft = liveTranslateCustomInput != null && liveTranslateCustomInput != currentEditorText,
                        liveTranslateOutput = copilotOutput,
                        liveTranslateLoading = copilotLoading,
                        liveTranslateError = copilotError,
                        onLiveTranslateInputChange = { liveTranslateCustomInput = it },
                        onResetLiveTranslateDraft = { liveTranslateCustomInput = null },
                        onSourceLangChange = { callbacks.onTranslatorLanguagesChange(it, null) },
                        onTargetLangChange = { callbacks.onTranslatorLanguagesChange(null, it) },
                        onTogglePreferFreeGoogle = { translatorPreferFreeGoogle = !translatorPreferFreeGoogle },
                        onTranslateNow = { text, src, tgt, preferFree ->
                            callbacks.onTranslateText(text, src, tgt, preferFree)
                        },
                        onReplaceWithTranslation = { translated ->
                            triggerFeedback()
                            callbacks.onReplaceEditorText(translated)
                        },
                        onInsertTranslation = { translated ->
                            triggerFeedback()
                            callbacks.onPasteClipboard(translated)
                        },
                        onDisableLiveTranslate = {
                            liveTranslateBarEnabled = false
                            liveTranslateCustomInput = null
                        },
                        onQuickPasteClipboard = { clipText ->
                            triggerFeedback()
                            callbacks.onPasteClipboard(clipText)
                        },
                        onDisableIncognito = { callbacks.onToggleIncognito() },
                        onAddCustomWord = { word ->
                            triggerFeedback()
                            callbacks.onAddCustomWord(word)
                        },
                        onRemovePrediction = { word ->
                            triggerFeedback()
                            callbacks.onRemovePrediction(word)
                        },
                        onToggleToolbar = { showToolbarStrip = !showToolbarStrip },
                        onPredictionClick = { word ->
                            triggerFeedback()
                            callbacks.onPredictionClick(transformIfStyled(word))
                        },
                        onEmojiHintClick = { emoji ->
                            triggerFeedback()
                            callbacks.onEmojiClick(emoji)
                        },
                        onToolbarAction = { actionId ->
                            triggerFeedback()
                            when (actionId) {
                                "copilot" -> {
                                    if (!isSensitiveField) {
                                        activePanel = KeyboardInlinePanel.NONE
                                        if (showCopilotPopup) {
                                            showCopilotPopup = false
                                        } else {
                                            copilotPopupTab = if (currentEditorText.isNotBlank()) 0 else 1
                                            showCopilotPopup = true
                                        }
                                    }
                                }
                                "tone" -> {
                                    if (!isSensitiveField) {
                                        activePanel = KeyboardInlinePanel.NONE
                                        if (showCopilotPopup && copilotPopupTab == 0) {
                                            showCopilotPopup = false
                                        } else {
                                            copilotPopupTab = 0
                                            showCopilotPopup = true
                                        }
                                    }
                                }
                                "compose" -> {
                                    if (!isSensitiveField) {
                                        activePanel = KeyboardInlinePanel.NONE
                                        if (showCopilotPopup && copilotPopupTab == 1) {
                                            showCopilotPopup = false
                                        } else {
                                            copilotPopupTab = 1
                                            showCopilotPopup = true
                                        }
                                    }
                                }
                                "search" -> {
                                    if (!isSensitiveField) {
                                        activePanel = KeyboardInlinePanel.NONE
                                        if (showCopilotPopup && copilotPopupTab == 2) {
                                            showCopilotPopup = false
                                        } else {
                                            copilotPopupTab = 2
                                            showCopilotPopup = true
                                        }
                                    }
                                }
                                "translate" -> {
                                    if (!isSensitiveField) {
                                        showCopilotPopup = false
                                        activePanel = KeyboardInlinePanel.NONE
                                        liveTranslateBarEnabled = !liveTranslateBarEnabled
                                        if (!liveTranslateBarEnabled) {
                                            liveTranslateCustomInput = null
                                            callbacks.onTranslateText("", translatorSourceLang, translatorTargetLang, translatorPreferFreeGoogle)
                                        } else if (currentEditorText.isBlank()) {
                                            callbacks.onTranslateText("", translatorSourceLang, translatorTargetLang, translatorPreferFreeGoogle)
                                        }
                                    }
                                }
                                "translit" -> callbacks.onToggleTransliteration()
                                "autocorrect" -> callbacks.onToggleAutoCorrect()
                                "edit" -> {
                                    showCopilotPopup = false
                                    editPanelInitialTab = 0
                                    activePanel = if (activePanel == KeyboardInlinePanel.TEXT_EDIT) KeyboardInlinePanel.NONE else KeyboardInlinePanel.TEXT_EDIT
                                }
                                "emoji" -> {
                                    showCopilotPopup = false
                                    val switchingTab = activePanel == KeyboardInlinePanel.EMOJI_GIF && emojiPanelInitialTab != 0
                                    emojiPanelInitialTab = 0
                                    activePanel = if (activePanel == KeyboardInlinePanel.EMOJI_GIF && !switchingTab) KeyboardInlinePanel.NONE else KeyboardInlinePanel.EMOJI_GIF
                                }
                                "gif" -> {
                                    showCopilotPopup = false
                                    val switchingTab = activePanel == KeyboardInlinePanel.EMOJI_GIF && emojiPanelInitialTab != 1
                                    emojiPanelInitialTab = 1
                                    activePanel = if (activePanel == KeyboardInlinePanel.EMOJI_GIF && !switchingTab) KeyboardInlinePanel.NONE else KeyboardInlinePanel.EMOJI_GIF
                                }
                                "stickers" -> {
                                    showCopilotPopup = false
                                    val switchingTab = activePanel == KeyboardInlinePanel.EMOJI_GIF && emojiPanelInitialTab != 2
                                    emojiPanelInitialTab = 2
                                    activePanel = if (activePanel == KeyboardInlinePanel.EMOJI_GIF && !switchingTab) KeyboardInlinePanel.NONE else KeyboardInlinePanel.EMOJI_GIF
                                }
                                "kitchen" -> {
                                    showCopilotPopup = false
                                    val switchingTab = activePanel == KeyboardInlinePanel.EMOJI_GIF && emojiPanelInitialTab != 6
                                    emojiPanelInitialTab = 6
                                    activePanel = if (activePanel == KeyboardInlinePanel.EMOJI_GIF && !switchingTab) KeyboardInlinePanel.NONE else KeyboardInlinePanel.EMOJI_GIF
                                }
                                "fonts" -> {
                                    showCopilotPopup = false
                                    activePanel = if (activePanel == KeyboardInlinePanel.FONTS) KeyboardInlinePanel.NONE else KeyboardInlinePanel.FONTS
                                }
                                "clipboard" -> {
                                    showCopilotPopup = false
                                    activePanel = if (activePanel == KeyboardInlinePanel.CLIPBOARD) KeyboardInlinePanel.NONE else KeyboardInlinePanel.CLIPBOARD
                                }
                                "voice" -> callbacks.onVoiceClick()
                                "ocr" -> callbacks.onOpenOcr()
                                "theme" -> callbacks.onOpenThemesHub()
                                "resize" -> {
                                    showCopilotPopup = false
                                    activePanel = KeyboardInlinePanel.NONE
                                    isInteractiveResizeActive = !isInteractiveResizeActive
                                }
                                "more" -> {
                                    showCopilotPopup = false
                                    activePanel = if (activePanel == KeyboardInlinePanel.MORE_TOOLS) KeyboardInlinePanel.NONE else KeyboardInlinePanel.MORE_TOOLS
                                }
                            }
                        }
                    )

                    when (activePanel) {
                        KeyboardInlinePanel.EMOJI_GIF -> EmojiGifStickerPanel(
                            theme = theme,
                            topLearnedEmojis = topLearnedEmojis,
                            longPressDelayMs = prefs.longPressDelayMs,
                            initialTab = emojiPanelInitialTab,
                            clipboardItems = clipboardItems,
                            clipboardSingleColumn = prefs.clipboardSingleColumn,
                            aiCreations = aiCreations,
                            panelHeight = inlineDrawerHeight,
                            onEmojiTap = {
                                triggerFeedback()
                                callbacks.onEmojiClick(it)
                            },
                            onStickerTap = {
                                triggerFeedback()
                                callbacks.onStickerClick(it)
                            },
                            onKaomojiTap = {
                                triggerFeedback()
                                callbacks.onKeyText(it)
                            },
                            onSendKitchenSticker = { file, label ->
                                triggerFeedback()
                                callbacks.onSendKitchenSticker(file, label)
                            },
                            onPasteClipboard = {
                                triggerFeedback()
                                callbacks.onPasteClipboard(it)
                            },
                            onToggleClipboardPin = callbacks.onToggleClipboardPin,
                            onDeleteClipboard = callbacks.onDeleteClipboard,
                            onAddCustomClip = callbacks.onAddClipboardClip,
                            onOpenClipboardSettings = callbacks.onOpenClipboardSettings,
                            onApplyAiCreationTheme = callbacks.onApplyAiCreationTheme,
                            onShareAiCreation = callbacks.onShareAiCreation,
                            onInsertAiCreation = {
                                triggerFeedback()
                                callbacks.onInsertAiCreation(it)
                            },
                            onOpenAiStudio = callbacks.onOpenAiStudio,
                            onBackspace = {
                                triggerFeedback()
                                callbacks.onBackspace()
                            },
                            onBackspaceWord = {
                                triggerFeedback()
                                callbacks.onBackspaceWord()
                            },
                            onClose = { activePanel = KeyboardInlinePanel.NONE }
                        )

                        KeyboardInlinePanel.CLIPBOARD -> ClipboardInlinePanel(
                            theme = theme,
                            items = clipboardItems,
                            singleColumnView = prefs.clipboardSingleColumn,
                            onPasteItem = {
                                triggerFeedback()
                                callbacks.onPasteClipboard(it)
                                activePanel = KeyboardInlinePanel.NONE
                            },
                            onTogglePin = callbacks.onToggleClipboardPin,
                            onDeleteItem = callbacks.onDeleteClipboard,
                            onAddClip = callbacks.onAddClipboardClip,
                            onClearUnpinned = callbacks.onClearUnpinnedClipboard,
                            onOpenClipboardSettings = callbacks.onOpenClipboardSettings,
                            onClose = { activePanel = KeyboardInlinePanel.NONE }
                        )

                        KeyboardInlinePanel.COPILOT_INLINE -> CopilotInlinePanel(
                            theme = theme,
                            currentEditorText = currentEditorText,
                            initialMode = copilotInitialTab,
                            aiOutput = copilotOutput,
                            isLoading = copilotLoading,
                            errorMessage = copilotError,
                            onAskCopilot = callbacks.onAskCopilot,
                            onRewriteTone = callbacks.onRewriteTone,
                            onComposeDraft = callbacks.onComposeDraft,
                            onInsertOutput = {
                                callbacks.onPasteClipboard(it)
                                activePanel = KeyboardInlinePanel.NONE
                            },
                            onReplaceEditorText = {
                                callbacks.onReplaceEditorText(it)
                                activePanel = KeyboardInlinePanel.NONE
                            },
                            onClose = { activePanel = KeyboardInlinePanel.NONE }
                        )

                        KeyboardInlinePanel.TRANSLATOR -> TranslatorInlinePanel(
                            theme = theme,
                            currentEditorText = currentEditorText,
                            sourceLang = translatorSourceLang,
                            targetLang = translatorTargetLang,
                            preferFreeGoogle = translatorPreferFreeGoogle,
                            liveBarEnabled = liveTranslateBarEnabled,
                            aiOutput = copilotOutput,
                            isLoading = copilotLoading,
                            errorMessage = copilotError,
                            onSourceLangChange = { callbacks.onTranslatorLanguagesChange(it, null) },
                            onTargetLangChange = { callbacks.onTranslatorLanguagesChange(null, it) },
                            onTogglePreferFreeGoogle = { translatorPreferFreeGoogle = !translatorPreferFreeGoogle },
                            onToggleLiveBar = { liveTranslateBarEnabled = !liveTranslateBarEnabled },
                            onTranslate = callbacks.onTranslateText,
                            onInsertOutput = {
                                callbacks.onPasteClipboard(it)
                                activePanel = KeyboardInlinePanel.NONE
                            },
                            onReplaceEditorText = {
                                callbacks.onReplaceEditorText(it)
                                activePanel = KeyboardInlinePanel.NONE
                            },
                            onClose = { activePanel = KeyboardInlinePanel.NONE }
                        )

                        KeyboardInlinePanel.TEXT_EDIT -> TextEditInlinePanel(
                            theme = theme,
                            toolbarOrder = prefs.toolbarOrder,
                            initialTab = editPanelInitialTab,
                            currentEditorText = currentEditorText,
                            translatorSourceLang = translatorSourceLang,
                            translatorTargetLang = translatorTargetLang,
                            translatorPreferFreeGoogle = translatorPreferFreeGoogle,
                            liveTranslateBarEnabled = liveTranslateBarEnabled,
                            aiOutput = copilotOutput,
                            isLoading = copilotLoading,
                            errorMessage = copilotError,
                            onSourceLangChange = { callbacks.onTranslatorLanguagesChange(it, null) },
                            onTargetLangChange = { callbacks.onTranslatorLanguagesChange(null, it) },
                            onTogglePreferFreeGoogle = { translatorPreferFreeGoogle = !translatorPreferFreeGoogle },
                            onToggleLiveBar = { liveTranslateBarEnabled = !liveTranslateBarEnabled },
                            onTranslate = callbacks.onTranslateText,
                            onInsertOutput = {
                                callbacks.onPasteClipboard(it)
                                activePanel = KeyboardInlinePanel.NONE
                            },
                            onReplaceEditorText = {
                                callbacks.onReplaceEditorText(it)
                                activePanel = KeyboardInlinePanel.NONE
                            },
                            onArrowKey = {
                                triggerFeedback()
                                callbacks.onArrowKey(it)
                            },
                            onMoveCursorHome = {
                                triggerFeedback()
                                callbacks.onMoveCursorHome()
                            },
                            onMoveCursorEnd = {
                                triggerFeedback()
                                callbacks.onMoveCursorEnd()
                            },
                            onSelectAll = {
                                triggerFeedback()
                                callbacks.onSelectAll()
                            },
                            onCopyAll = {
                                triggerFeedback()
                                callbacks.onCopyAll()
                            },
                            onCutAll = {
                                triggerFeedback()
                                callbacks.onCutAll()
                            },
                            onPasteFromClipboard = {
                                triggerFeedback()
                                val activeCopied = recentCopiedText?.takeIf { it.isNotBlank() }
                                if (activeCopied != null) {
                                    callbacks.onPasteClipboard(activeCopied)
                                } else {
                                    activePanel = KeyboardInlinePanel.CLIPBOARD
                                }
                            },
                            onBackspaceWord = {
                                triggerFeedback()
                                callbacks.onBackspaceWord()
                            },
                            onClearAllText = {
                                triggerFeedback()
                                callbacks.onReplaceEditorText("")
                            },
                            onMoveToolbarItem = callbacks.onMoveToolbarItem,
                            onToggleToolbarItem = callbacks.onToggleToolbarItem,
                            onResetToolbarOrder = callbacks.onResetToolbarOrder,
                            onClose = { activePanel = KeyboardInlinePanel.NONE }
                        )

                        KeyboardInlinePanel.RESIZE_LAYOUT -> ResizeAndLayoutInlinePanel(
                            theme = theme,
                            prefs = prefs,
                            onHeightChange = callbacks.onHeightChange,
                            onWidthChange = { w -> callbacks.onResizeDimensions(null, w, null) },
                            onResetResize = callbacks.onResetResizeDimensions,
                            onOpenInteractiveResize = {
                                activePanel = KeyboardInlinePanel.NONE
                                isInteractiveResizeActive = true
                            },
                            onLayoutChange = callbacks.onLayoutChange,
                            onKeyRowPresetChange = callbacks.onKeyRowPresetChange,
                            onToggleArrows = callbacks.onToggleArrows,
                            onToggleNumberRow = callbacks.onToggleNumberRow,
                            onToggleAlternateSymbolRow = callbacks.onToggleAlternateSymbolRow,
                            onToggleQuickEmojiStrip = callbacks.onToggleQuickEmojiStrip,
                            onClose = { activePanel = KeyboardInlinePanel.NONE }
                        )

                        KeyboardInlinePanel.MORE_TOOLS -> MoreToolsInlinePanel(
                            theme = theme,
                            prefs = prefs,
                            accountLabel = callbacks.userAccountLabel,
                            onAction = { id ->
                                activePanel = KeyboardInlinePanel.NONE
                                when (id) {
                                    "copilot" -> {
                                        copilotPopupTab = if (currentEditorText.isNotBlank()) 0 else 2
                                        showCopilotPopup = true
                                    }
                                    "translate" -> {
                                        if (currentEditorText.isBlank()) {
                                            callbacks.onTranslateText("", translatorSourceLang, translatorTargetLang, translatorPreferFreeGoogle)
                                        }
                                        activePanel = KeyboardInlinePanel.TRANSLATOR
                                    }
                                    "edit" -> {
                                        editPanelInitialTab = 0
                                        activePanel = KeyboardInlinePanel.TEXT_EDIT
                                    }
                                    "tone" -> {
                                        copilotPopupTab = 0
                                        showCopilotPopup = true
                                    }
                                    "compose" -> {
                                        if (!isSensitiveField) {
                                            copilotPopupTab = 1
                                            showCopilotPopup = true
                                        }
                                    }
                                    "search" -> {
                                        if (!isSensitiveField) {
                                            copilotPopupTab = 2
                                            showCopilotPopup = true
                                        }
                                    }
                                    "emoji" -> {
                                        emojiPanelInitialTab = 0
                                        activePanel = KeyboardInlinePanel.EMOJI_GIF
                                    }
                                    "gif" -> {
                                        emojiPanelInitialTab = 1
                                        activePanel = KeyboardInlinePanel.EMOJI_GIF
                                    }
                                    "stickers" -> {
                                        emojiPanelInitialTab = 2
                                        activePanel = KeyboardInlinePanel.EMOJI_GIF
                                    }
                                    "kitchen" -> {
                                        emojiPanelInitialTab = 6
                                        activePanel = KeyboardInlinePanel.EMOJI_GIF
                                    }
                                    "fonts" -> {
                                        activePanel = KeyboardInlinePanel.FONTS
                                    }
                                    "clipboard" -> activePanel = KeyboardInlinePanel.CLIPBOARD
                                    "autocorrect" -> callbacks.onToggleAutoCorrect()
                                    "voice" -> callbacks.onVoiceClick()
                                    "theme" -> callbacks.onOpenThemesHub()
                                    "settings" -> callbacks.onOpenSettings()
                                    "languages" -> callbacks.onOpenLanguages()
                                    "account" -> callbacks.onOpenAccount()
                                    "incognito" -> callbacks.onToggleIncognito()
                                    "modes" -> activePanel = KeyboardInlinePanel.RESIZE_LAYOUT
                                    "resize" -> isInteractiveResizeActive = true
                                }
                            },
                            onReorderItems = {
                                editPanelInitialTab = 2
                                activePanel = KeyboardInlinePanel.TEXT_EDIT
                            },
                            onClose = { activePanel = KeyboardInlinePanel.NONE }
                        )

                        KeyboardInlinePanel.FONTS -> FancyFontsInlinePanel(
                            theme = theme,
                            activeStyleId = localFontStyleId,
                            panelHeight = if (isLandscape) 190.dp else 276.dp,
                            onSelectStyle = { styleId ->
                                triggerFeedback()
                                localFontStyleId = styleId
                                callbacks.onSetActiveFontStyle(styleId)
                            },
                            onClose = { activePanel = KeyboardInlinePanel.NONE }
                        )

                        KeyboardInlinePanel.NONE -> {
                            val quickEmojiList = remember(topLearnedEmojis) {
                                (topLearnedEmojis + listOf("😂", "❤️", "👍", "🔥", "😍", "🙏", "🎉", "✨", "😎", "🚀"))
                                    .distinct()
                                    .take(10)
                            }
                            KeyboardView(
                                letterRows = letterRows,
                                theme = theme,
                                keyBg = effectiveKeyBg,
                                specialKeyBg = effectiveSpecialKeyBg,
                                keyRowHeight = keyRowHeight,
                                longPressDelayMs = prefs.longPressDelayMs,
                                layoutMode = prefs.layoutMode,
                                showNumberRow = prefs.showNumberRow,
                                showAlternateSymbolRow = prefs.showAlternateSymbolRow,
                                showArrowKeys = prefs.showArrowKeys,
                                showQuickEmojiStrip = prefs.showQuickEmojiStrip && !isSensitiveField && !isLandscape,
                                quickEmojiList = quickEmojiList,
                                showKeyBorders = prefs.showKeyBorders,
                                roundedKeycapsEnabled = prefs.roundedKeycapsEnabled,
                                swipeEnabled = prefs.swipeToTypeEnabled && !isSensitiveField,
                                dedicatedEmojiKey = prefs.dedicatedEmojiKey,
                                emojiOnEnterKey = prefs.emojiOnEnterKey,
                                spacebarCursorControl = prefs.spacebarCursorControl,
                                quickDeleteEnabled = prefs.quickDeleteEnabled,
                                activeLanguageLabel = spacebarLanguageLabel,
                                showLanguageIconOnSpace = prefs.activeLanguageCodes.size > 1,
                                shiftMode = shiftMode,
                                onShiftModeChange = { shiftMode = it },
                                onKeyText = { raw -> callbacks.onKeyText(transformIfStyled(raw)) },
                                onQuickEmojiTap = callbacks.onEmojiClick,
                                onBackspace = callbacks.onBackspace,
                                onBackspaceWord = callbacks.onBackspaceWord,
                                onEnter = callbacks.onEnter,
                                onSpace = callbacks.onSpace,
                                onOpenEmojiPanel = {
                                    emojiPanelInitialTab = 0
                                    activePanel = KeyboardInlinePanel.EMOJI_GIF
                                },
                                onCycleLanguage = callbacks.onCycleLanguage,
                                onArrowKey = callbacks.onArrowKey,
                                onSwipePathFinished = callbacks.onSwipePathFinished,
                                isUrduLayout = prefs.currentLanguageCode.startsWith("ur"),
                                onVoiceClick = callbacks.onVoiceClick,
                                onKeyFeedback = ::triggerFeedback,
                                onFeedback = { triggerFeedback(KeySoundType.LETTER) }
                            )
                        }
                    }

                    if (isSystemImeHost) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                                .background(theme.bgEnd)
                                .padding(horizontal = 8.dp)
                        ) {
                            IconButton(
                                onClick = onDismissKeyboard,
                                modifier = Modifier.size(36.dp).testTag("kb_ime_dismiss")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Hide keyboard",
                                    tint = theme.keyText.copy(alpha = 0.72f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                // Interactive "Select your size" Bounding-Box Overlay
                if (isInteractiveResizeActive && activePanel == KeyboardInlinePanel.NONE) {
                    KeyboardSizeOverlay(
                        heightScale = draftHeightScale,
                        widthScale = draftWidthScale,
                        horizontalOffsetRatio = draftOffsetRatio,
                        onDragPreview = { h, w, offset ->
                            isResizingDrag = true
                            h?.let { draftHeightScale = it.coerceIn(0.78f, 1.35f) }
                            w?.let { draftWidthScale = it.coerceIn(0.72f, 1.0f) }
                            offset?.let { draftOffsetRatio = it.coerceIn(-1f, 1f) }
                        },
                        onDragCommit = {
                            isResizingDrag = false
                            callbacks.onResizeDimensions(draftHeightScale, draftWidthScale, draftOffsetRatio)
                        },
                        onReset = {
                            isResizingDrag = false
                            draftHeightScale = 1.0f
                            draftWidthScale = 1.0f
                            draftOffsetRatio = 0f
                            callbacks.onResetResizeDimensions()
                        },
                        onConfirm = {
                            isResizingDrag = false
                            callbacks.onResizeDimensions(draftHeightScale, draftWidthScale, draftOffsetRatio)
                            isInteractiveResizeActive = false
                        },
                        modifier = Modifier.matchParentSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyboardSizeOverlay(
    heightScale: Float,
    widthScale: Float,
    horizontalOffsetRatio: Float,
    onDragPreview: (heightScale: Float?, widthScale: Float?, offsetRatio: Float?) -> Unit,
    onDragCommit: () -> Unit,
    onReset: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentBlue = Color(0xFF2563EB)
    val latestHeight by rememberUpdatedState(heightScale)
    val latestWidth by rememberUpdatedState(widthScale)
    val latestOffset by rememberUpdatedState(horizontalOffsetRatio)
    val latestDragPreview by rememberUpdatedState(onDragPreview)
    val latestDragCommit by rememberUpdatedState(onDragCommit)

    var topHandleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var bottomHandleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var leftHandleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var rightHandleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var moveHandleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.28f))
            .border(2.5.dp, accentBlue)
            .testTag("kb_resize_bounding_overlay")
    ) {
        // Top Height Handle (=) — tracked in window coordinates so box resizing cannot cause feedback oscillation
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 2.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accentBlue)
                .onGloballyPositioned { topHandleCoords = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val startWindowY = topHandleCoords
                            ?.takeIf { it.isAttached }
                            ?.localToWindow(down.position)?.y ?: down.position.y
                        val startH = latestHeight
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) break
                                change.consume()
                                val currWindowY = topHandleCoords
                                    ?.takeIf { it.isAttached }
                                    ?.localToWindow(change.position)?.y ?: change.position.y
                                val totalDy = currWindowY - startWindowY
                                val nextH = (startH - totalDy / 280f).coerceIn(0.78f, 1.35f)
                                latestDragPreview(nextH, null, null)
                            }
                        } finally {
                            latestDragCommit()
                        }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("kb_resize_handle_top")
        ) {
            Icon(Icons.Default.DragHandle, contentDescription = "Drag top edge to resize height", tint = Color.White, modifier = Modifier.size(18.dp))
        }

        // Bottom Height Handle (=)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accentBlue)
                .onGloballyPositioned { bottomHandleCoords = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val startWindowY = bottomHandleCoords
                            ?.takeIf { it.isAttached }
                            ?.localToWindow(down.position)?.y ?: down.position.y
                        val startH = latestHeight
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) break
                                change.consume()
                                val currWindowY = bottomHandleCoords
                                    ?.takeIf { it.isAttached }
                                    ?.localToWindow(change.position)?.y ?: change.position.y
                                val totalDy = currWindowY - startWindowY
                                val nextH = (startH + totalDy / 280f).coerceIn(0.78f, 1.35f)
                                latestDragPreview(nextH, null, null)
                            }
                        } finally {
                            latestDragCommit()
                        }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("kb_resize_handle_bottom")
        ) {
            Icon(Icons.Default.DragHandle, contentDescription = "Drag bottom edge to resize height", tint = Color.White, modifier = Modifier.size(18.dp))
        }

        // Left Width Handle (||)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
                .background(accentBlue)
                .onGloballyPositioned { leftHandleCoords = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val startWindowX = leftHandleCoords
                            ?.takeIf { it.isAttached }
                            ?.localToWindow(down.position)?.x ?: down.position.x
                        val startW = latestWidth
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) break
                                change.consume()
                                val currWindowX = leftHandleCoords
                                    ?.takeIf { it.isAttached }
                                    ?.localToWindow(change.position)?.x ?: change.position.x
                                val totalDx = currWindowX - startWindowX
                                val nextW = (startW - totalDx / 540f).coerceIn(0.72f, 1.0f)
                                latestDragPreview(null, nextW, null)
                            }
                        } finally {
                            latestDragCommit()
                        }
                    }
                }
                .padding(horizontal = 5.dp, vertical = 14.dp)
                .testTag("kb_resize_handle_left")
        ) {
            Text("||", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }

        // Right Width Handle (||)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .clip(RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp))
                .background(accentBlue)
                .onGloballyPositioned { rightHandleCoords = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val startWindowX = rightHandleCoords
                            ?.takeIf { it.isAttached }
                            ?.localToWindow(down.position)?.x ?: down.position.x
                        val startW = latestWidth
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) break
                                change.consume()
                                val currWindowX = rightHandleCoords
                                    ?.takeIf { it.isAttached }
                                    ?.localToWindow(change.position)?.x ?: change.position.x
                                val totalDx = currWindowX - startWindowX
                                val nextW = (startW + totalDx / 540f).coerceIn(0.72f, 1.0f)
                                latestDragPreview(null, nextW, null)
                            }
                        } finally {
                            latestDragCommit()
                        }
                    }
                }
                .padding(horizontal = 5.dp, vertical = 14.dp)
                .testTag("kb_resize_handle_right")
        ) {
            Text("||", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }

        // Center 4-Way Position/Move Handle
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .size(48.dp)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(accentBlue)
                .onGloballyPositioned { moveHandleCoords = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val startWin = moveHandleCoords
                            ?.takeIf { it.isAttached }
                            ?.localToWindow(down.position) ?: down.position
                        val startH = latestHeight
                        val startOffset = latestOffset
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) break
                                change.consume()
                                val currWin = moveHandleCoords
                                    ?.takeIf { it.isAttached }
                                    ?.localToWindow(change.position) ?: change.position
                                val totalDx = currWin.x - startWin.x
                                val totalDy = currWin.y - startWin.y
                                val nextOffset = (startOffset + totalDx / 180f).coerceIn(-1f, 1f)
                                val nextH = (startH - totalDy / 360f).coerceIn(0.78f, 1.35f)
                                latestDragPreview(nextH, null, nextOffset)
                            }
                        } finally {
                            latestDragCommit()
                        }
                    }
                }
                .testTag("kb_resize_handle_move")
        ) {
            Icon(Icons.Default.OpenWith, contentDescription = "Drag to reposition keyboard", tint = Color.White, modifier = Modifier.size(24.dp))
        }

        // Floating Reset + OK Pill Buttons
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 30.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onReset)
                    .testTag("kb_resize_reset_btn")
            ) {
                Text(
                    text = "Reset",
                    color = Color(0xFF1E293B),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 10.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onConfirm)
                    .testTag("kb_resize_ok_btn")
            ) {
                Text(
                    text = "OK",
                    color = Color(0xFF1E293B),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 36.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun SwiftKeyTopBar(
    theme: KeyboardThemeSpec,
    showToolbar: Boolean,
    toolbarOrder: List<String>,
    transliterationEnabled: Boolean,
    autoCorrectEnabled: Boolean = true,
    incognitoMode: Boolean,
    isSensitiveField: Boolean = false,
    isCopilotPopupOpen: Boolean = false,
    isFontStyleActive: Boolean = false,
    isCompactHeight: Boolean = false,
    currentEditorText: String,
    predictions: PredictionResult,
    isVoiceListening: Boolean,
    isVoiceRefining: Boolean = false,
    liveVoiceTranscript: String = "",
    liveFillersRemovedCount: Int = 0,
    liveRemovedFillers: List<String> = emptyList(),
    activeLanguageCode: String = "en_us",
    voiceRmsLevel: Float = 0f,
    fillerRemovalEnabled: Boolean = true,
    voiceErrorHint: String? = null,
    pendingVoicePolish: String? = null,
    grammarSuggestion: GrammarSuggestion? = null,
    canUndoGrammar: Boolean = false,
    canUndoEdit: Boolean = false,
    canRedoEdit: Boolean = false,
    onUndoEdit: () -> Unit = {},
    onRedoEdit: () -> Unit = {},
    spellingCandidates: List<String> = emptyList(),
    onCancelVoice: () -> Unit = {},
    onRetryVoice: () -> Unit = {},
    onApplyGrammarSuggestion: (GrammarSuggestion) -> Unit = {},
    onDismissGrammarSuggestion: (GrammarSuggestion) -> Unit = {},
    onUndoGrammarSuggestion: () -> Unit = {},
    onApplyPendingVoicePolish: () -> Unit = {},
    onDismissPendingVoicePolish: () -> Unit = {},
    showLastClipOnPredictionBar: Boolean = false,
    latestClipboardText: String? = null,
    recentClipboardSnippets: List<String> = emptyList(),
    liveTranslateEnabled: Boolean,
    isTranslatorActive: Boolean = false,
    translatorSourceLang: String,
    translatorTargetLang: String,
    translatorPreferFreeGoogle: Boolean,
    liveTranslateInputText: String,
    hasCustomLiveTranslateDraft: Boolean,
    liveTranslateOutput: String,
    liveTranslateLoading: Boolean,
    liveTranslateError: String?,
    onLiveTranslateInputChange: (String) -> Unit,
    onResetLiveTranslateDraft: () -> Unit,
    onSourceLangChange: (String) -> Unit,
    onTargetLangChange: (String) -> Unit,
    onTogglePreferFreeGoogle: () -> Unit,
    onTranslateNow: (text: String, sourceLang: String, targetLang: String, preferFreeGoogle: Boolean) -> Unit,
    onReplaceWithTranslation: (String) -> Unit,
    onInsertTranslation: (String) -> Unit,
    onDisableLiveTranslate: () -> Unit,
    onQuickPasteClipboard: (String) -> Unit = {},
    onDisableIncognito: () -> Unit,
    onAddCustomWord: (String) -> Unit,
    onRemovePrediction: (String) -> Unit = {},
    onToggleToolbar: () -> Unit,
    onPredictionClick: (String) -> Unit,
    onEmojiHintClick: (String) -> Unit,
    onToolbarAction: (String) -> Unit
) {
    var showQuickAddWordBar by remember { mutableStateOf(false) }
    var quickWordDraft by remember { mutableStateOf("") }
    var pendingRemoveWord by remember { mutableStateOf<String?>(null) }
    var pickingLangSlot by remember { mutableStateOf<String?>(null) } // "source" | "target" | null
    var pickerSearchQuery by remember { mutableStateOf("") }
    var showWordCandidatesOverride by remember(latestClipboardText) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.barBg)
    ) {
        // Sensitive Password/PIN Privacy Banner
        AnimatedVisibility(visible = isSensitiveField) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.specialKeyBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("kb_sensitive_banner")
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                Text(
                    text = "Sensitive password field — Flow, learning & AI paused",
                    color = theme.keyText.copy(alpha = 0.88f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Incognito Mode Privacy Banner
        AnimatedVisibility(visible = incognitoMode && !isSensitiveField) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.specialKeyBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("kb_incognito_banner")
            ) {
                Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                Text(
                    text = "Incognito mode active — typing is private & not learned",
                    color = theme.keyText.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Turn off",
                    color = theme.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onDisableIncognito)
                )
            }
        }

        // Conversational Voice-to-Text Banner (Android SpeechRecognizer + Firebase AI Logic)
        AnimatedVisibility(visible = isVoiceListening || isVoiceRefining || !voiceErrorHint.isNullOrBlank()) {
            val statusColor = when {
                isVoiceRefining -> theme.accent
                isVoiceListening -> Color(0xFFEF4444)
                else -> theme.specialKeyText
            }
            val livePulseTransition = rememberInfiniteTransition(label = "voice_dot_pulse")
            val liveDotAlpha by livePulseTransition.animateFloat(
                initialValue = 0.45f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 720, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "voice_dot_alpha"
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            when {
                                isVoiceRefining -> listOf(
                                    theme.accent.copy(alpha = 0.22f),
                                    theme.accent.copy(alpha = 0.10f),
                                    theme.barBg
                                )
                                isVoiceListening -> listOf(
                                    Color(0xFFEF4444).copy(alpha = 0.22f),
                                    theme.accent.copy(alpha = 0.10f),
                                    theme.barBg
                                )
                                else -> listOf(theme.specialKeyBg, theme.specialKeyBg)
                            }
                        )
                    )
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .testTag("kb_voice_status_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isVoiceListening || isVoiceRefining) {
                        VoiceListeningWaveform(
                            isRefining = isVoiceRefining,
                            rmsLevel = voiceRmsLevel,
                            primaryColor = statusColor,
                            secondaryColor = theme.accent,
                            modifier = Modifier.testTag("kb_voice_waveform")
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Voice status",
                            tint = theme.accent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = when {
                            isVoiceRefining -> "Voice Typing • Polishing..."
                            isVoiceListening -> "Voice Typing • Listening..."
                            else -> voiceErrorHint.orEmpty()
                        },
                        color = theme.keyText.copy(alpha = 0.96f),
                        fontSize = 11.5.sp,
                        fontWeight = if (isVoiceListening || isVoiceRefining) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    AnimatedVisibility(
                        visible = liveFillersRemovedCount > 0 && (isVoiceListening || isVoiceRefining),
                        enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                        exit = scaleOut() + fadeOut()
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF10B981).copy(alpha = 0.18f))
                                .border(0.7.dp, Color(0xFF10B981).copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 7.dp, vertical = 2.5.dp)
                                .testTag("kb_voice_fillers_badge")
                        ) {
                            AnimatedContent(
                                targetState = liveFillersRemovedCount,
                                transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.85f)) togetherWith fadeOut() },
                                label = "filler_count_anim"
                            ) { count ->
                                Text(
                                    text = "$count filler${if (count == 1) "" else "s"} removed",
                                    color = Color(0xFF10B981),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (isVoiceListening || isVoiceRefining) {
                        Text(
                            text = "Cancel",
                            color = theme.keyText.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onCancelVoice)
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                .testTag("kb_voice_cancel_btn")
                        )
                    }
                    if (isVoiceListening) {
                        Text(
                            text = "Stop",
                            color = Color(0xFFEF4444),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFEF4444).copy(alpha = 0.12f))
                                .clickable { onToolbarAction("voice") }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("kb_voice_stop_btn")
                        )
                    } else if (!isVoiceRefining && !voiceErrorHint.isNullOrBlank()) {
                        Text(
                            text = "Retry",
                            color = theme.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onRetryVoice)
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                .testTag("kb_voice_retry_btn")
                        )
                    }
                }
                if ((isVoiceListening || isVoiceRefining) && fillerRemovalEnabled) {
                    val sampleHints = remember(activeLanguageCode) {
                        val lang = activeLanguageCode.lowercase()
                        when {
                            lang.startsWith("ur") -> "'uh', 'um', 'امم', 'یعنی'"
                            lang.startsWith("ar") -> "'امم', 'آه', 'يعني'"
                            else -> "'uh', 'um', 'er', 'like'"
                        }
                    }
                    val cleanedTokensPreview = remember(liveRemovedFillers) {
                        liveRemovedFillers.takeLast(3).joinToString(", ") { "'$it'" }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (liveFillersRemovedCount > 0) Color(0xFF10B981).copy(alpha = 0.10f)
                                else theme.barBg.copy(alpha = 0.42f)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("kb_voice_filler_status_row")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (liveFillersRemovedCount > 0) Color(0xFF10B981).copy(alpha = liveDotAlpha)
                                    else theme.accent.copy(alpha = liveDotAlpha)
                                )
                        )
                        Text(
                            text = when {
                                isVoiceRefining && liveFillersRemovedCount > 0 ->
                                    "Polishing grammar & punctuation • $liveFillersRemovedCount filler${if (liveFillersRemovedCount == 1) "" else "s"} cleaned"
                                isVoiceRefining ->
                                    "Polishing grammar & punctuation after live cleanup"
                                liveFillersRemovedCount > 0 && cleanedTokensPreview.isNotBlank() ->
                                    "Removed $cleanedTokensPreview live — transcript cleaned automatically"
                                liveFillersRemovedCount > 0 ->
                                    "Live speech filler removal active — transcript cleaned automatically"
                                else ->
                                    "Filler filter live ($sampleHints)"
                            },
                            color = if (liveFillersRemovedCount > 0) {
                                theme.keyText.copy(alpha = 0.88f)
                            } else {
                                theme.keyText.copy(alpha = 0.70f)
                            },
                            fontSize = 9.8.sp,
                            fontWeight = if (liveFillersRemovedCount > 0) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (liveVoiceTranscript.isNotBlank() && (isVoiceListening || isVoiceRefining)) {
                    Text(
                        text = liveVoiceTranscript,
                        color = theme.keyText.copy(alpha = 0.90f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(theme.barBg.copy(alpha = 0.5f))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                            .testTag("kb_voice_partial_transcript")
                    )
                }
            }
        }

        // Quick Add Word Inline Bar (triggered by [+] button on prediction bar)
        AnimatedVisibility(visible = showQuickAddWordBar) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.specialKeyBg)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("kb_quick_add_word_bar")
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.keyBg)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    if (quickWordDraft.isEmpty()) {
                        Text("Add custom word / slang...", color = theme.keyText.copy(alpha = 0.5f), fontSize = 12.sp)
                    }
                    BasicTextField(
                        value = quickWordDraft,
                        onValueChange = { quickWordDraft = it },
                        singleLine = true,
                        textStyle = TextStyle(color = theme.keyText, fontSize = 12.sp),
                        cursorBrush = SolidColor(theme.accent),
                        modifier = Modifier.fillMaxWidth().testTag("kb_quick_add_word_input")
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.accent)
                        .clickable {
                            if (quickWordDraft.isNotBlank()) {
                                onAddCustomWord(quickWordDraft.trim())
                                quickWordDraft = ""
                                showQuickAddWordBar = false
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("kb_quick_add_word_save")
                ) {
                    Text("Save", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Close add word",
                    tint = theme.keyText.copy(alpha = 0.65f),
                    modifier = Modifier.size(18.dp).clickable { showQuickAddWordBar = false }
                )
            }
        }

        // Floating Real-Time Translator Strip directly above prediction bar (Screenshot 3:48)
        AnimatedVisibility(visible = liveTranslateEnabled) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.barBg)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("kb_live_translate_strip")
            ) {
                // Row 1: Source Language  ⇄  Target Language  + Free/AI toggle + Replace/Insert
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                pickerSearchQuery = ""
                                pickingLangSlot = if (pickingLangSlot == "source") null else "source"
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("kb_live_src_lang")
                    ) {
                        Text(
                            text = translatorSourceLang.substringBefore(" ("),
                            color = if (pickingLangSlot == "source") theme.accent else theme.keyText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    IconButton(
                        onClick = {
                            val newSrc = if (translatorSourceLang != "Auto-Detect") translatorTargetLang else "English (US)"
                            val newTgt = if (translatorSourceLang != "Auto-Detect") translatorSourceLang else translatorTargetLang
                            onSourceLangChange(newSrc)
                            onTargetLangChange(newTgt)
                            if (liveTranslateInputText.isNotBlank()) {
                                onTranslateNow(liveTranslateInputText, newSrc, newTgt, translatorPreferFreeGoogle)
                            }
                        },
                        modifier = Modifier.size(30.dp).testTag("kb_live_swap_langs")
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = "Swap languages", tint = theme.keyText, modifier = Modifier.size(18.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.specialKeyBg)
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                            .testTag("kb_live_translate_status")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF10B981))
                        )
                        Text(
                            text = if (liveTranslateLoading) "LIVE..." else "LIVE",
                            color = theme.keyText.copy(alpha = 0.85f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.width(4.dp))

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.specialKeyBg)
                            .clickable(onClick = onTogglePreferFreeGoogle)
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                            .testTag("kb_live_engine_toggle")
                    ) {
                        Text(
                            text = if (translatorPreferFreeGoogle) "Free" else "AI",
                            color = theme.accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                pickerSearchQuery = ""
                                pickingLangSlot = if (pickingLangSlot == "target") null else "target"
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("kb_live_tgt_lang")
                    ) {
                        Text(
                            text = translatorTargetLang.substringBefore(" ("),
                            color = if (pickingLangSlot == "target") theme.accent else theme.keyText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Expandable Inline Language Picker
                AnimatedVisibility(visible = pickingLangSlot != null) {
                    val pickerLangs = remember(pickerSearchQuery) {
                        val base = LanguageCatalog.allLanguages
                        val q = pickerSearchQuery.trim()
                        if (q.isEmpty()) base.take(100)
                        else base.filter {
                            it.displayName.contains(q, ignoreCase = true) ||
                                it.nativeName.contains(q, ignoreCase = true) ||
                                it.code.contains(q, ignoreCase = true)
                        }.take(100)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp)
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(theme.specialKeyBg)
                            .padding(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.keyBg)
                                .padding(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = theme.specialKeyText, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (pickerSearchQuery.isEmpty()) {
                                    Text(
                                        text = "Search ${LanguageCatalog.allLanguages.size}+ languages...",
                                        color = theme.keyText.copy(alpha = 0.5f),
                                        fontSize = 11.5.sp
                                    )
                                }
                                BasicTextField(
                                    value = pickerSearchQuery,
                                    onValueChange = { pickerSearchQuery = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = theme.keyText, fontSize = 11.5.sp),
                                    cursorBrush = SolidColor(theme.accent),
                                    modifier = Modifier.fillMaxWidth().testTag("kb_live_lang_search")
                                )
                            }
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close language picker",
                                tint = theme.keyText.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp).clickable { pickingLangSlot = null }
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            if (pickingLangSlot == "source" && pickerSearchQuery.isBlank()) {
                                item(key = "__live_auto__") {
                                    Text(
                                        text = "Auto-Detect Language",
                                        color = theme.accent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(theme.keyBg)
                                            .clickable {
                                                onSourceLangChange("Auto-Detect")
                                                pickingLangSlot = null
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            items(
                                items = pickerLangs,
                                key = { it.code },
                                contentType = { "translate_lang" }
                            ) { lang ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.keyBg)
                                        .clickable {
                                            val nextSrc = if (pickingLangSlot == "source") lang.displayName else translatorSourceLang
                                            val nextTgt = if (pickingLangSlot == "target") lang.displayName else translatorTargetLang
                                            if (pickingLangSlot == "source") onSourceLangChange(lang.displayName)
                                            else onTargetLangChange(lang.displayName)
                                            pickingLangSlot = null
                                            if (liveTranslateInputText.isNotBlank()) {
                                                onTranslateNow(liveTranslateInputText, nextSrc, nextTgt, translatorPreferFreeGoogle)
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(lang.displayName, color = theme.keyText, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                    Text(lang.nativeName, color = theme.keyText.copy(alpha = 0.55f), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Row 2: <  |  [Pencil  Type to translate] rounded pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = {
                            pickingLangSlot = null
                            onDisableLiveTranslate()
                        },
                        modifier = Modifier.size(34.dp).testTag("kb_live_translate_close")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Close live translator",
                            tint = theme.keyText,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(theme.keyBg)
                            .border(0.8.dp, theme.keyText.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = theme.specialKeyText,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (liveTranslateInputText.isEmpty()) {
                                Text(
                                    text = "Type to translate",
                                    color = theme.keyText.copy(alpha = 0.52f),
                                    fontSize = 13.sp
                                )
                            }
                            val srcIsRtl = LanguageCatalog.isRtlLanguage(translatorSourceLang)
                            BasicTextField(
                                value = liveTranslateInputText,
                                onValueChange = onLiveTranslateInputChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = theme.keyText,
                                    fontSize = 13.sp,
                                    textDirection = if (srcIsRtl) TextDirection.ContentOrRtl else TextDirection.Content
                                ),
                                cursorBrush = SolidColor(theme.accent),
                                modifier = Modifier.fillMaxWidth().testTag("kb_live_translate_input")
                            )
                        }
                        if (liveTranslateInputText.isNotEmpty()) {
                            Text(
                                text = "${liveTranslateInputText.length}/3000",
                                color = theme.keyText.copy(alpha = 0.45f),
                                fontSize = 9.5.sp,
                                modifier = Modifier.padding(end = 6.dp).testTag("kb_live_translate_char_count")
                            )
                        }
                        if (hasCustomLiveTranslateDraft) {
                            Icon(
                                Icons.Default.Sync,
                                contentDescription = "Sync from editor",
                                tint = theme.accent,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(15.dp)
                                    .clickable(onClick = onResetLiveTranslateDraft)
                            )
                        }
                        if (liveTranslateInputText.isNotEmpty()) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear translation input",
                                tint = theme.keyText.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .size(15.dp)
                                    .clickable { onLiveTranslateInputChange("") }
                            )
                        }
                    }
                }

                // Compact Live Result Output Strip with Replace / Insert (only when user has typed non-empty input)
                if (liveTranslateInputText.isNotBlank() &&
                    (liveTranslateLoading || !liveTranslateError.isNullOrBlank() || liveTranslateOutput.isNotBlank())
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 5.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.specialKeyBg)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            when {
                                liveTranslateLoading && liveTranslateOutput.isBlank() -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.6.dp, color = theme.accent)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Translating...", color = theme.keyText.copy(alpha = 0.7f), fontSize = 11.5.sp)
                                    }
                                }
                                !liveTranslateError.isNullOrBlank() && liveTranslateOutput.isBlank() -> {
                                    Text(
                                        text = liveTranslateError,
                                        color = Color(0xFFFCA5A5),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                else -> {
                                    val tgtIsRtl = LanguageCatalog.isRtlLanguage(translatorTargetLang)
                                    CompositionLocalProvider(
                                        LocalLayoutDirection provides if (tgtIsRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                                    ) {
                                        Text(
                                            text = liveTranslateOutput,
                                            color = theme.keyText,
                                            fontSize = 12.sp,
                                            style = TextStyle(
                                                textDirection = if (tgtIsRtl) TextDirection.Rtl else TextDirection.Content
                                            ),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("kb_live_translate_output")
                                        )
                                    }
                                }
                            }
                        }
                        if (liveTranslateOutput.isNotBlank()) {
                            Text(
                                text = "Replace",
                                color = theme.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.keyBg)
                                    .clickable { onReplaceWithTranslation(liveTranslateOutput) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("kb_live_translate_apply")
                            )
                            Text(
                                text = "Insert",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.accent)
                                    .clickable { onInsertTranslation(liveTranslateOutput) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("kb_live_translate_insert")
                            )
                        }
                    }
                }
            }
        }
        // Inline Long-Press Remove Prediction Word Confirmation Banner
        AnimatedVisibility(visible = !pendingRemoveWord.isNullOrBlank()) {
            val wordToRemove = pendingRemoveWord.orEmpty()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.specialKeyBg)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("kb_pred_remove_banner")
            ) {
                Text(
                    text = "Remove \"$wordToRemove\" from predictions?",
                    color = theme.keyText,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Remove",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFEF4444))
                        .clickable {
                            onRemovePrediction(wordToRemove)
                            pendingRemoveWord = null
                        }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                        .testTag("kb_pred_remove_confirm")
                )
                Text(
                    text = "Cancel",
                    color = theme.keyText.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.keyBg)
                        .clickable { pendingRemoveWord = null }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("kb_pred_remove_cancel")
                )
            }
        }

        // Safe Manual-Edit Guard: Offer polished voice text as a non-destructive chip if user edited during AI polish
        AnimatedVisibility(visible = !pendingVoicePolish.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.accent.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("kb_voice_pending_bar")
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Polished voice transcript ready",
                    tint = theme.accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Voice ready: ${pendingVoicePolish.orEmpty()}",
                    color = theme.keyText,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Insert",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.accent)
                        .clickable(onClick = onApplyPendingVoicePolish)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .testTag("kb_voice_pending_insert_btn")
                )
                Text(
                    text = "Dismiss",
                    color = theme.keyText.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismissPendingVoicePolish)
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                        .testTag("kb_voice_pending_dismiss_btn")
                )
            }
        }

        AnimatedVisibility(visible = canUndoEdit || canRedoEdit) {
            Row(
                modifier = Modifier.fillMaxWidth().background(theme.specialKeyBg).padding(horizontal = 10.dp, vertical = 3.dp).testTag("kb_edit_history_strip"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = "Undo",
                    color = if (canUndoEdit) theme.accent else theme.keyText.copy(alpha = 0.35f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = canUndoEdit) { onUndoEdit() }
                        .padding(horizontal = 10.dp, vertical = 4.dp).testTag("kb_edit_undo")
                )
                Text(
                    text = "Redo",
                    color = if (canRedoEdit) theme.accent else theme.keyText.copy(alpha = 0.35f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = canRedoEdit) { onRedoEdit() }
                        .padding(horizontal = 10.dp, vertical = 4.dp).testTag("kb_edit_redo")
                )
            }
        }

        // Inline Grammar Suggestion & Undo Strip (on-device, non-destructive)
        AnimatedVisibility(visible = grammarSuggestion != null || canUndoGrammar) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.specialKeyBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("kb_grammar_strip")
            ) {
                if (grammarSuggestion != null) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = "Grammar suggestion",
                        tint = theme.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${grammarSuggestion.reason}: \"${grammarSuggestion.original}\" → \"${grammarSuggestion.replacement}\"",
                        color = theme.keyText.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Apply",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.accent)
                            .clickable { onApplyGrammarSuggestion(grammarSuggestion) }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("kb_grammar_apply_chip")
                    )
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss grammar suggestion",
                        tint = theme.keyText.copy(alpha = 0.68f),
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .clickable { onDismissGrammarSuggestion(grammarSuggestion) }
                            .testTag("kb_grammar_dismiss_btn")
                    )
                } else if (canUndoGrammar) {
                    Text(
                        text = "Grammar fix applied",
                        color = theme.keyText.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Undo",
                        color = theme.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.accent.copy(alpha = 0.14f))
                            .clickable(onClick = onUndoGrammarSuggestion)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("kb_grammar_undo_chip")
                    )
                }
            }
        }

        // Inline Spelling Candidates Strip
        AnimatedVisibility(visible = spellingCandidates.isNotEmpty() && grammarSuggestion == null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.barBg)
                    .padding(horizontal = 10.dp, vertical = 3.dp)
                    .horizontalScroll(rememberScrollState())
                    .testTag("kb_spelling_strip")
            ) {
                Text(
                    text = "Did you mean:",
                    color = theme.keyText.copy(alpha = 0.65f),
                    fontSize = 10.5.sp
                )
                spellingCandidates.forEach { candidate ->
                    Text(
                        text = candidate,
                        color = theme.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.accent.copy(alpha = 0.12f))
                            .clickable { onPredictionClick(candidate) }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Row 1: Predictions Strip (Chevron | Left | Center/QuickPaste | Right | EmojiHint | [+])
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCompactHeight) 34.dp else 40.dp)
                .padding(horizontal = 4.dp)
        ) {
            IconButton(
                onClick = onToggleToolbar,
                modifier = Modifier.testTag("kb_toolbar_toggle")
            ) {
                Icon(
                    imageVector = if (showToolbar) Icons.Default.KeyboardArrowDown else Icons.Default.ChevronRight,
                    contentDescription = "Toggle toolbar",
                    tint = theme.accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (isSensitiveField) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = theme.keyText.copy(alpha = 0.55f),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Suggestions paused for password security",
                        color = theme.keyText.copy(alpha = 0.6f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                if (!predictions.shortcutExpansion.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.accent.copy(alpha = 0.22f))
                            .border(0.8.dp, theme.accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .clickable { onPredictionClick(predictions.shortcutExpansion) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("kb_pred_shortcut_chip")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Expand shortcut",
                            tint = theme.accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = predictions.shortcutExpansion.replace('\n', ' ').take(18),
                            color = theme.keyText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Prefer the live system clipboard, but fall back to saved recent clips when
                // Android clears the system clipboard. This keeps 24-hour history pasteable.
                val activeClipboardText = latestClipboardText?.takeIf { it.isNotBlank() }
                    ?: recentClipboardSnippets.firstOrNull()?.takeIf { it.isNotBlank() }
                val hasActiveCopied = !activeClipboardText.isNullOrBlank()
                // Keep the newest copied clip visible whenever the keyboard is open,
                // including after typing begins; saved recent clips remain available too.
                val showClipboardStrip = (hasActiveCopied || recentClipboardSnippets.isNotEmpty()) &&
                    !liveTranslateEnabled &&
                    !isTranslatorActive &&
                    !showWordCandidatesOverride

                if (showClipboardStrip) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 2.dp)
                            .testTag("kb_clipboard_candidate_strip")
                    ) {
                        if (hasActiveCopied) {
                            val clipText = activeClipboardText.orEmpty()
                            val clipKind = remember(clipText) {
                                com.example.ime.SystemClipboardMonitor.classifyClip(clipText)
                            }
                            val displayPreview = remember(clipText) {
                                com.example.ime.SystemClipboardMonitor.formatClipPreview(clipText, maxChars = 28)
                            }
                            val (clipIcon, clipContentDesc) = when (clipKind) {
                                com.example.ime.ClipboardSnippetKind.LINK -> Icons.Default.Link to "Paste copied link"
                                com.example.ime.ClipboardSnippetKind.EMAIL -> Icons.Default.Email to "Paste copied text"
                                com.example.ime.ClipboardSnippetKind.PHONE -> Icons.Default.Phone to "Paste copied text"
                                com.example.ime.ClipboardSnippetKind.TEXT -> Icons.Default.ContentPaste to "Paste copied text"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(theme.accent.copy(alpha = 0.16f))
                                    .border(0.9.dp, theme.accent.copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                                    .clickable { onQuickPasteClipboard(clipText) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("kb_pred_quick_paste")
                            ) {
                                Icon(
                                    imageVector = clipIcon,
                                    contentDescription = clipContentDesc,
                                    tint = theme.accent,
                                    modifier = Modifier.size(13.5.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = displayPreview,
                                    color = theme.keyText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        recentClipboardSnippets.forEachIndexed { idx, snippet ->
                            val snippetKind = remember(snippet) {
                                com.example.ime.SystemClipboardMonitor.classifyClip(snippet)
                            }
                            val snippetPreview = remember(snippet) {
                                com.example.ime.SystemClipboardMonitor.formatClipPreview(snippet, maxChars = 24)
                            }
                            val (snippetIcon, snippetDesc) = when (snippetKind) {
                                com.example.ime.ClipboardSnippetKind.LINK -> Icons.Default.Link to "Paste recent link"
                                com.example.ime.ClipboardSnippetKind.EMAIL -> Icons.Default.Email to "Paste recent snippet"
                                com.example.ime.ClipboardSnippetKind.PHONE -> Icons.Default.Phone to "Paste recent snippet"
                                com.example.ime.ClipboardSnippetKind.TEXT -> Icons.Default.ContentPaste to "Paste recent snippet"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(theme.specialKeyBg)
                                    .border(0.6.dp, theme.keyText.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                                    .clickable { onQuickPasteClipboard(snippet) }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                                    .testTag("kb_recent_clip_chip_$idx")
                            ) {
                                Icon(
                                    imageVector = snippetIcon,
                                    contentDescription = snippetDesc,
                                    tint = theme.keyText.copy(alpha = 0.68f),
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = snippetPreview,
                                    color = theme.keyText.copy(alpha = 0.90f),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showWordCandidatesOverride = true }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("kb_clip_strip_show_words")
                        ) {
                            Text(
                                text = "Words",
                                color = theme.keyText.copy(alpha = 0.60f),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } else {
                    val hasLeftSlot = predictions.left.isNotBlank() &&
                        !predictions.left.equals(predictions.center, ignoreCase = true)
                    val hasRightSlot = predictions.right.isNotBlank() &&
                        !predictions.right.equals(predictions.center, ignoreCase = true) &&
                        !predictions.right.equals(predictions.left, ignoreCase = true)

                    if (hasLeftSlot) {
                        PredictionSlot(
                            text = predictions.left,
                            isCenter = false,
                            theme = theme,
                            modifier = Modifier.weight(1f).testTag("kb_pred_left"),
                            onClick = { onPredictionClick(predictions.left) },
                            onLongClick = { pendingRemoveWord = predictions.left }
                        )
                        Box(modifier = Modifier.width(1.dp).height(18.dp).background(theme.keyText.copy(alpha = 0.14f)))
                    }
                    PredictionSlot(
                        text = predictions.center,
                        isCenter = true,
                        theme = theme,
                        modifier = Modifier.weight(1.15f).testTag("kb_pred_center"),
                        onClick = { onPredictionClick(predictions.center) },
                        onLongClick = { if (predictions.center.isNotBlank()) pendingRemoveWord = predictions.center }
                    )
                    if (hasRightSlot) {
                        Box(modifier = Modifier.width(1.dp).height(18.dp).background(theme.keyText.copy(alpha = 0.14f)))
                        PredictionSlot(
                            text = predictions.right,
                            isCenter = false,
                            theme = theme,
                            modifier = Modifier.weight(1f).testTag("kb_pred_right"),
                            onClick = { onPredictionClick(predictions.right) },
                            onLongClick = { pendingRemoveWord = predictions.right }
                        )
                    }
                }

                // Keep a one-tap clipboard action beside word predictions while typing.
                // The full clipboard strip is reserved for the idle candidate row so typing
                // never hides learned-word predictions.
                if (predictions.isActivelyTyping && showLastClipOnPredictionBar && hasActiveCopied &&
                    !liveTranslateEnabled && !isTranslatorActive
                ) {
                    val clipText = activeClipboardText.orEmpty()
                    val clipKind = remember(clipText) {
                        com.example.ime.SystemClipboardMonitor.classifyClip(clipText)
                    }
                    val (clipIcon, clipContentDesc) = when (clipKind) {
                        com.example.ime.ClipboardSnippetKind.LINK -> Icons.Default.Link to "Paste copied link"
                        com.example.ime.ClipboardSnippetKind.EMAIL -> Icons.Default.Email to "Paste copied text"
                        com.example.ime.ClipboardSnippetKind.PHONE -> Icons.Default.Phone to "Paste copied text"
                        com.example.ime.ClipboardSnippetKind.TEXT -> Icons.Default.ContentPaste to "Paste copied text"
                    }
                    IconButton(
                        onClick = { onQuickPasteClipboard(clipText) },
                        modifier = Modifier.size(32.dp).testTag("kb_pred_quick_paste_while_typing")
                    ) {
                        Icon(
                            imageVector = clipIcon,
                            contentDescription = clipContentDesc,
                            tint = theme.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (!predictions.emojiHint.isNullOrBlank()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(theme.accent.copy(alpha = 0.18f))
                            .clickable { onEmojiHintClick(predictions.emojiHint) }
                    ) {
                        Text(predictions.emojiHint, fontSize = 17.sp)
                    }
                }

                IconButton(
                    onClick = {
                        if (!showQuickAddWordBar) {
                            val candidate = currentEditorText.trimEnd().takeLastWhile { !it.isWhitespace() }
                            quickWordDraft = if (candidate.length >= 2) candidate else ""
                        }
                        showQuickAddWordBar = !showQuickAddWordBar
                    },
                    modifier = Modifier.testTag("kb_pred_quick_add")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add custom word",
                        tint = theme.specialKeyText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Row 2: Auto-Adjusting SwiftKey Quick Toolbar (Pencil, Translate, Emoji, etc. evenly fit width)
        AnimatedVisibility(visible = showToolbar) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCompactHeight) 34.dp else 40.dp)
                    .padding(horizontal = 4.dp)
                    .testTag("kb_auto_toolbar")
            ) {
                val maxIconSlots = ((maxWidth.value - 8f) / 42f).toInt().coerceIn(4, 13)
                val showMoreOverflow = toolbarOrder.size >= maxIconSlots
                val visibleTools = remember(toolbarOrder, maxIconSlots) {
                    if (toolbarOrder.size < maxIconSlots) {
                        toolbarOrder
                    } else {
                        toolbarOrder.take((maxIconSlots - 1).coerceAtLeast(3))
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxSize()
                ) {
                    visibleTools.forEach { id ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(horizontal = 2.dp, vertical = 3.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    when {
                                        id == "translit" && transliterationEnabled -> theme.accent.copy(alpha = 0.2f)
                                        id == "fonts" && isFontStyleActive -> theme.accent.copy(alpha = 0.22f)
                                        id == "autocorrect" && autoCorrectEnabled -> theme.accent.copy(alpha = 0.2f)
                                        id == "translate" && liveTranslateEnabled -> theme.accent.copy(alpha = 0.22f)
                                        id == "copilot" && isCopilotPopupOpen -> theme.accent.copy(alpha = 0.34f)
                                        id == "copilot" -> theme.accent.copy(alpha = 0.16f)
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable { onToolbarAction(id) }
                                .testTag("kb_tool_$id")
                        ) {
                            if (id == "translit") {
                                Text(
                                    text = "aあ",
                                    color = if (transliterationEnabled) theme.accent else theme.specialKeyText,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            } else {
                                val (icon, label) = when (id) {
                                    "copilot" -> Icons.Default.AutoAwesome to "Copilot"
                                    "translate" -> Icons.Default.Translate to "Translate"
                                    "edit" -> Icons.Default.Edit to "Edit"
                                    "tone" -> Icons.Default.Tune to "Tone"
                                    "compose" -> Icons.Default.EditNote to "Compose"
                                    "search" -> Icons.Default.Search to "Search"
                                    "emoji" -> Icons.Default.EmojiEmotions to "Emoji"
                                    "fonts" -> Icons.Default.FontDownload to "Fonts"
                                    "kitchen" -> Icons.Default.AutoFixHigh to "Emoji Mix"
                                    "gif" -> Icons.Default.GifBox to "GIF"
                                    "stickers" -> Icons.AutoMirrored.Filled.StickyNote2 to "Stickers"
                                    "clipboard" -> Icons.Default.ContentPaste to "Clip"
                                    "voice" -> Icons.Default.Mic to "Voice"
                                    "ocr" -> Icons.Default.DocumentScanner to "Scan"
                                    "autocorrect" -> Icons.Default.AutoFixHigh to "Autocorrect"
                                    "theme" -> Icons.Default.Palette to "Theme"
                                    "resize" -> Icons.Default.Height to "Size"
                                    else -> Icons.Default.Apps to "More"
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = when {
                                        id == "copilot" -> theme.accent
                                        id == "fonts" && isFontStyleActive -> theme.accent
                                        id == "translate" && liveTranslateEnabled -> theme.accent
                                        id == "autocorrect" && autoCorrectEnabled -> theme.accent
                                        id == "voice" && isVoiceListening -> Color(0xFFEF4444)
                                        else -> theme.specialKeyText
                                    },
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    // Always include More (...) at the trailing slot so all remaining & Reorder tools are 1 tap away
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 2.dp, vertical = 3.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToolbarAction("more") }
                            .testTag("kb_tool_more")
                    ) {
                        Icon(
                            imageVector = if (showMoreOverflow) Icons.Default.MoreHoriz else Icons.Default.Apps,
                            contentDescription = "More tools",
                            tint = theme.specialKeyText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PredictionSlot(
    text: String,
    isCenter: Boolean,
    theme: KeyboardThemeSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxHeight()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 4.dp)
    ) {
        Text(
            text = text,
            color = if (isCenter) theme.accent else theme.keyText.copy(alpha = 0.88f),
            fontWeight = if (isCenter) FontWeight.Bold else FontWeight.Medium,
            fontSize = if (isCenter) 14.5.sp else 13.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun VoiceListeningWaveform(
    isRefining: Boolean,
    rmsLevel: Float,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    val smoothedRms by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 260f
        ),
        label = "voice_rms_spring"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "voice_wave")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isRefining) 1300 else 860, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "voice_wave_phase"
    )
    val barCount = 9
    val envelope = remember { listOf(0.42f, 0.65f, 0.86f, 1.0f, 0.94f, 1.0f, 0.84f, 0.62f, 0.40f) }

    Canvas(
        modifier = modifier
            .width(44.dp)
            .height(22.dp)
    ) {
        val barWidthPx = 2.8.dp.toPx()
        val totalBarsWidth = barWidthPx * barCount
        val gapPx = ((size.width - totalBarsWidth) / (barCount - 1)).coerceAtLeast(1.dp.toPx())
        val centerY = size.height / 2f
        val maxHalfHeight = (size.height / 2f) - 1.dp.toPx()

        for (i in 0 until barCount) {
            val primaryWave = (sin(phase + i * 0.68f) + 1f) * 0.5f
            val secondaryWave = (sin(phase * 1.9f - i * 0.95f) + 1f) * 0.5f
            val blended = (primaryWave * 0.68f) + (secondaryWave * 0.32f)

            val amplitude = if (isRefining) {
                0.22f + blended * 0.52f
            } else {
                0.18f + blended * (0.28f + smoothedRms * 0.54f)
            }
            val halfH = (2.dp.toPx() + amplitude * maxHalfHeight * envelope[i]).coerceIn(2.dp.toPx(), maxHalfHeight)
            val x = i * (barWidthPx + gapPx)
            val alpha = (0.58f + amplitude * 0.42f).coerceIn(0.48f, 1f)
            val topColor = if (isRefining) secondaryColor else primaryColor
            val bottomColor = if (isRefining) primaryColor.copy(alpha = 0.65f) else secondaryColor.copy(alpha = 0.85f)

            // Soft glow halo on energetic bars for a fluid modern voice visualizer feel
            if (amplitude > 0.52f || isRefining) {
                drawRoundRect(
                    color = topColor.copy(alpha = (alpha * 0.24f).coerceIn(0.06f, 0.24f)),
                    topLeft = Offset(x - 1.1.dp.toPx(), centerY - halfH - 1.dp.toPx()),
                    size = Size(barWidthPx + 2.2.dp.toPx(), (halfH + 1.dp.toPx()) * 2f),
                    cornerRadius = CornerRadius(barWidthPx, barWidthPx)
                )
            }

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(topColor.copy(alpha = alpha), bottomColor.copy(alpha = alpha)),
                    startY = centerY - halfH,
                    endY = centerY + halfH
                ),
                topLeft = Offset(x, centerY - halfH),
                size = Size(barWidthPx, halfH * 2f),
                cornerRadius = CornerRadius(barWidthPx / 2f, barWidthPx / 2f)
            )
        }
    }
}
