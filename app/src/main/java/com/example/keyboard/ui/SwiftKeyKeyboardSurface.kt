package com.example.keyboard.ui

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ai.RewriteTone
import com.example.data.local.ClipboardItemEntity
import com.example.data.prefs.KeyRowPreset
import com.example.data.prefs.KeyboardLayoutMode
import com.example.data.prefs.KeyboardPreferences
import com.example.keyboard.engine.PredictionResult
import com.example.keyboard.model.KeyboardLayoutScript
import com.example.keyboard.model.KeyboardThemeCatalog
import com.example.keyboard.model.KeyboardThemeSpec
import com.example.keyboard.model.LanguageCatalog
import com.example.keyboard.model.ReactionGifSticker
import kotlin.math.roundToInt

enum class ShiftMode { OFF, ONCE, CAPS_LOCK }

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
    val onComposeDraft: (String, RewriteTone) -> Unit,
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
    val onHeightChange: (Float) -> Unit,
    val onLayoutChange: (KeyboardLayoutMode) -> Unit,
    val onKeyRowPresetChange: (KeyRowPreset) -> Unit,
    val onToggleNumberRow: () -> Unit,
    val onToggleArrows: () -> Unit,
    val onToggleQuickEmojiStrip: () -> Unit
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
    modifier: Modifier = Modifier
) {
    val theme: KeyboardThemeSpec = remember(prefs.activeThemeId) {
        KeyboardThemeCatalog.getById(prefs.activeThemeId)
    }
    val activeLanguage = remember(prefs.currentLanguageCode) {
        LanguageCatalog.getByCode(prefs.currentLanguageCode)
    }

    var shiftMode by remember { mutableStateOf(ShiftMode.ONCE) }
    var showToolbarStrip by remember { mutableStateOf(true) }
    var activePanel by remember { mutableStateOf(KeyboardInlinePanel.NONE) }
    var copilotInitialTab by remember { mutableIntStateOf(0) }
    var editPanelInitialTab by remember { mutableIntStateOf(0) }
    var floatingOffset by remember { mutableStateOf(Offset.Zero) }

    var translatorSourceLang by remember { mutableStateOf("Auto-Detect") }
    var translatorTargetLang by remember { mutableStateOf("Spanish (ES)") }
    var translatorPreferFreeGoogle by remember { mutableStateOf(false) }
    var liveTranslateBarEnabled by remember { mutableStateOf(false) }

    val latestTranslateCallback by rememberUpdatedState(callbacks.onTranslateText)
    LaunchedEffect(
        liveTranslateBarEnabled,
        activePanel,
        currentEditorText,
        translatorSourceLang,
        translatorTargetLang,
        translatorPreferFreeGoogle
    ) {
        val usingInlineTranslatorPanel = activePanel == KeyboardInlinePanel.TRANSLATOR ||
            (activePanel == KeyboardInlinePanel.TEXT_EDIT && editPanelInitialTab == 1)
        if (liveTranslateBarEnabled && !usingInlineTranslatorPanel && currentEditorText.isNotBlank()) {
            kotlinx.coroutines.delay(420)
            latestTranslateCallback(
                currentEditorText,
                translatorSourceLang,
                translatorTargetLang,
                translatorPreferFreeGoogle
            )
        }
    }

    val view = LocalView.current
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    fun triggerFeedback() {
        if (prefs.hapticOnKeypress) {
            val constant = when (prefs.hapticIntensityLevel) {
                1 -> HapticFeedbackConstants.CLOCK_TICK
                3 -> HapticFeedbackConstants.VIRTUAL_KEY
                else -> HapticFeedbackConstants.KEYBOARD_TAP
            }
            view.performHapticFeedback(constant)
        }
        if (prefs.soundOnKeypress) {
            if (audioManager != null) {
                audioManager.playSoundEffect(AudioManager.FX_KEY_CLICK, prefs.soundVolume)
            } else {
                view.playSoundEffect(SoundEffectConstants.CLICK)
            }
        }
    }

    val isCustomPhoto = prefs.activeThemeId == "custom_photo" && !prefs.customPhotoUri.isNullOrBlank()
    val effectiveKeyBg = if (isCustomPhoto) {
        theme.keyBg.copy(alpha = prefs.customPhotoKeyOpacity)
    } else theme.keyBg
    val effectiveSpecialKeyBg = if (isCustomPhoto) {
        theme.specialKeyBg.copy(alpha = (prefs.customPhotoKeyOpacity - 0.1f).coerceIn(0.25f, 0.95f))
    } else theme.specialKeyBg

    val keyRowHeight = (44f * prefs.heightScale).dp
    val outerModifier = when (prefs.layoutMode) {
        KeyboardLayoutMode.FLOATING -> modifier
            .offset { IntOffset(floatingOffset.x.roundToInt(), floatingOffset.y.roundToInt()) }
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .shadow(14.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
        else -> modifier.fillMaxWidth()
    }

    BoxWithConstraints(modifier = outerModifier) {
        val containerAlignment = when (prefs.layoutMode) {
            KeyboardLayoutMode.ONE_HANDED_LEFT -> Alignment.CenterStart
            KeyboardLayoutMode.ONE_HANDED_RIGHT -> Alignment.CenterEnd
            else -> Alignment.Center
        }
        val widthFraction = when (prefs.layoutMode) {
            KeyboardLayoutMode.ONE_HANDED_LEFT, KeyboardLayoutMode.ONE_HANDED_RIGHT -> 0.84f
            else -> 1f
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (prefs.layoutMode == KeyboardLayoutMode.ONE_HANDED_LEFT ||
                        prefs.layoutMode == KeyboardLayoutMode.ONE_HANDED_RIGHT
                    ) theme.bgStart.copy(alpha = 0.92f) else Color.Transparent
                )
        ) {
            // Side one-handed flip button
            if (prefs.layoutMode == KeyboardLayoutMode.ONE_HANDED_LEFT ||
                prefs.layoutMode == KeyboardLayoutMode.ONE_HANDED_RIGHT
            ) {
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

            // Main Keyboard Container
            Box(
                modifier = Modifier
                    .align(containerAlignment)
                    .fillMaxWidth(widthFraction)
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

                    // SwiftKey Toolbar, Live Translation Strip & Prediction Bar
                    SwiftKeyTopBar(
                        theme = theme,
                        showToolbar = showToolbarStrip,
                        toolbarOrder = prefs.toolbarOrder,
                        predictions = if (prefs.emojiPredictionsEnabled) predictions else predictions.copy(emojiHint = null),
                        isVoiceListening = isVoiceListening,
                        liveTranslateEnabled = liveTranslateBarEnabled,
                        translatorTargetLang = translatorTargetLang,
                        liveTranslateOutput = copilotOutput,
                        liveTranslateLoading = copilotLoading,
                        liveTranslateError = copilotError,
                        onApplyLiveTranslation = { translated ->
                            triggerFeedback()
                            callbacks.onReplaceEditorText(translated)
                        },
                        onDisableLiveTranslate = { liveTranslateBarEnabled = false },
                        onOpenTranslateInEditMenu = {
                            editPanelInitialTab = 1
                            activePanel = KeyboardInlinePanel.TEXT_EDIT
                        },
                        onToggleToolbar = { showToolbarStrip = !showToolbarStrip },
                        onPredictionClick = { word ->
                            triggerFeedback()
                            callbacks.onPredictionClick(word)
                        },
                        onEmojiHintClick = { emoji ->
                            triggerFeedback()
                            callbacks.onEmojiClick(emoji)
                        },
                        onToolbarAction = { actionId ->
                            triggerFeedback()
                            when (actionId) {
                                "copilot" -> {
                                    copilotInitialTab = 0
                                    activePanel = if (activePanel == KeyboardInlinePanel.COPILOT_INLINE) KeyboardInlinePanel.NONE else KeyboardInlinePanel.COPILOT_INLINE
                                }
                                "translate" -> {
                                    activePanel = if (activePanel == KeyboardInlinePanel.TRANSLATOR) KeyboardInlinePanel.NONE else KeyboardInlinePanel.TRANSLATOR
                                }
                                "edit" -> {
                                    editPanelInitialTab = 0
                                    activePanel = if (activePanel == KeyboardInlinePanel.TEXT_EDIT) KeyboardInlinePanel.NONE else KeyboardInlinePanel.TEXT_EDIT
                                }
                                "tone" -> {
                                    copilotInitialTab = 1
                                    activePanel = KeyboardInlinePanel.COPILOT_INLINE
                                }
                                "compose" -> {
                                    copilotInitialTab = 2
                                    activePanel = KeyboardInlinePanel.COPILOT_INLINE
                                }
                                "emoji", "gif" -> {
                                    activePanel = if (activePanel == KeyboardInlinePanel.EMOJI_GIF) KeyboardInlinePanel.NONE else KeyboardInlinePanel.EMOJI_GIF
                                }
                                "clipboard" -> {
                                    activePanel = if (activePanel == KeyboardInlinePanel.CLIPBOARD) KeyboardInlinePanel.NONE else KeyboardInlinePanel.CLIPBOARD
                                }
                                "voice" -> callbacks.onVoiceClick()
                                "theme" -> callbacks.onOpenThemesHub()
                                "resize" -> {
                                    activePanel = if (activePanel == KeyboardInlinePanel.RESIZE_LAYOUT) KeyboardInlinePanel.NONE else KeyboardInlinePanel.RESIZE_LAYOUT
                                }
                                "more" -> {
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
                            onPasteItem = {
                                triggerFeedback()
                                callbacks.onPasteClipboard(it)
                                activePanel = KeyboardInlinePanel.NONE
                            },
                            onTogglePin = callbacks.onToggleClipboardPin,
                            onDeleteItem = callbacks.onDeleteClipboard,
                            onClearUnpinned = callbacks.onClearUnpinnedClipboard,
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
                            onSourceLangChange = { translatorSourceLang = it },
                            onTargetLangChange = { translatorTargetLang = it },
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
                            onSourceLangChange = { translatorSourceLang = it },
                            onTargetLangChange = { translatorTargetLang = it },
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
                                val latestClip = clipboardItems.firstOrNull()?.text
                                if (!latestClip.isNullOrBlank()) {
                                    callbacks.onPasteClipboard(latestClip)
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
                            onLayoutChange = callbacks.onLayoutChange,
                            onKeyRowPresetChange = callbacks.onKeyRowPresetChange,
                            onToggleArrows = callbacks.onToggleArrows,
                            onToggleNumberRow = callbacks.onToggleNumberRow,
                            onToggleQuickEmojiStrip = callbacks.onToggleQuickEmojiStrip,
                            onClose = { activePanel = KeyboardInlinePanel.NONE }
                        )

                        KeyboardInlinePanel.MORE_TOOLS -> MoreToolsInlinePanel(
                            theme = theme,
                            onAction = { id ->
                                activePanel = KeyboardInlinePanel.NONE
                                when (id) {
                                    "copilot" -> { copilotInitialTab = 0; activePanel = KeyboardInlinePanel.COPILOT_INLINE }
                                    "translate" -> activePanel = KeyboardInlinePanel.TRANSLATOR
                                    "edit" -> {
                                        editPanelInitialTab = 0
                                        activePanel = KeyboardInlinePanel.TEXT_EDIT
                                    }
                                    "tone" -> { copilotInitialTab = 1; activePanel = KeyboardInlinePanel.COPILOT_INLINE }
                                    "compose" -> { copilotInitialTab = 2; activePanel = KeyboardInlinePanel.COPILOT_INLINE }
                                    "emoji", "gif" -> activePanel = KeyboardInlinePanel.EMOJI_GIF
                                    "clipboard" -> activePanel = KeyboardInlinePanel.CLIPBOARD
                                    "voice" -> callbacks.onVoiceClick()
                                    "theme" -> callbacks.onOpenThemesHub()
                                    "resize" -> activePanel = KeyboardInlinePanel.RESIZE_LAYOUT
                                }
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
                                showArrowKeys = prefs.showArrowKeys,
                                showQuickEmojiStrip = prefs.showQuickEmojiStrip,
                                quickEmojiList = quickEmojiList,
                                showKeyBorders = prefs.showKeyBorders,
                                swipeEnabled = prefs.swipeToTypeEnabled,
                                activeLanguageLabel = activeLanguage.displayName,
                                showLanguageIconOnSpace = prefs.activeLanguageCodes.size > 1,
                                shiftMode = shiftMode,
                                onShiftModeChange = { shiftMode = it },
                                onKeyText = callbacks.onKeyText,
                                onQuickEmojiTap = callbacks.onEmojiClick,
                                onBackspace = callbacks.onBackspace,
                                onBackspaceWord = callbacks.onBackspaceWord,
                                onEnter = callbacks.onEnter,
                                onSpace = callbacks.onSpace,
                                onOpenEmojiPanel = { activePanel = KeyboardInlinePanel.EMOJI_GIF },
                                onCycleLanguage = callbacks.onCycleLanguage,
                                onArrowKey = callbacks.onArrowKey,
                                onSwipePathFinished = callbacks.onSwipePathFinished,
                                onFeedback = ::triggerFeedback
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwiftKeyTopBar(
    theme: KeyboardThemeSpec,
    showToolbar: Boolean,
    toolbarOrder: List<String>,
    predictions: PredictionResult,
    isVoiceListening: Boolean,
    liveTranslateEnabled: Boolean,
    translatorTargetLang: String,
    liveTranslateOutput: String,
    liveTranslateLoading: Boolean,
    liveTranslateError: String?,
    onApplyLiveTranslation: (String) -> Unit,
    onDisableLiveTranslate: () -> Unit,
    onOpenTranslateInEditMenu: () -> Unit,
    onToggleToolbar: () -> Unit,
    onPredictionClick: (String) -> Unit,
    onEmojiHintClick: (String) -> Unit,
    onToolbarAction: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.barBg)
    ) {
        // Real-Time Top Bar Live Translation Strip (shown when pinned from Translate / Edit menu)
        AnimatedVisibility(visible = liveTranslateEnabled) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.specialKeyBg)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("kb_live_translate_strip")
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.accent.copy(alpha = 0.22f))
                        .clickable(onClick = onOpenTranslateInEditMenu)
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = translatorTargetLang.substringBefore(" ("),
                        color = theme.accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    when {
                        liveTranslateLoading && liveTranslateOutput.isBlank() -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.6.dp, color = theme.accent)
                                Spacer(Modifier.width(6.dp))
                                Text("Translating live...", color = theme.keyText.copy(alpha = 0.7f), fontSize = 11.5.sp)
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
                        liveTranslateOutput.isNotBlank() -> {
                            Text(
                                text = liveTranslateOutput,
                                color = theme.keyText,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        else -> {
                            Text(
                                text = "Type on keyboard for real-time translation...",
                                color = theme.keyText.copy(alpha = 0.55f),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (liveTranslateOutput.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.accent)
                            .clickable { onApplyLiveTranslation(liveTranslateOutput) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("kb_live_translate_apply")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Apply", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close live translation bar",
                    tint = theme.keyText.copy(alpha = 0.65f),
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onDisableLiveTranslate)
                        .testTag("kb_live_translate_close")
                )
            }
        }
        // Row 1: Predictions Strip (always fast and responsive)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(horizontal = 4.dp)
        ) {
            IconButton(
                onClick = onToggleToolbar,
                modifier = Modifier.size(36.dp).testTag("kb_toolbar_toggle")
            ) {
                Icon(
                    imageVector = if (showToolbar) Icons.Default.KeyboardArrowDown else Icons.Default.ChevronRight,
                    contentDescription = "Toggle toolbar",
                    tint = theme.accent
                )
            }

            PredictionSlot(
                text = predictions.left,
                isCenter = false,
                theme = theme,
                modifier = Modifier.weight(1f).testTag("kb_pred_left"),
                onClick = { onPredictionClick(predictions.left) }
            )
            Box(modifier = Modifier.width(1.dp).height(18.dp).background(theme.keyText.copy(alpha = 0.14f)))
            PredictionSlot(
                text = predictions.center,
                isCenter = true,
                theme = theme,
                modifier = Modifier.weight(1.15f).testTag("kb_pred_center"),
                onClick = { onPredictionClick(predictions.center) }
            )
            Box(modifier = Modifier.width(1.dp).height(18.dp).background(theme.keyText.copy(alpha = 0.14f)))
            PredictionSlot(
                text = predictions.right,
                isCenter = false,
                theme = theme,
                modifier = Modifier.weight(1f).testTag("kb_pred_right"),
                onClick = { onPredictionClick(predictions.right) }
            )

            if (!predictions.emojiHint.isNullOrBlank()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(theme.accent.copy(alpha = 0.18f))
                        .clickable { onEmojiHintClick(predictions.emojiHint) }
                ) {
                    Text(predictions.emojiHint, fontSize = 18.sp)
                }
            } else {
                IconButton(
                    onClick = { onToolbarAction("voice") },
                    modifier = Modifier.size(36.dp).testTag("kb_quick_mic")
                ) {
                    Icon(
                        Icons.Default.Mic,
                        contentDescription = "Voice typing",
                        tint = if (isVoiceListening) Color(0xFFEF4444) else theme.specialKeyText,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Row 2: Expandable SwiftKey Quick Toolbar
        AnimatedVisibility(visible = showToolbar) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp)
            ) {
                toolbarOrder.forEach { id ->
                    val (icon, label) = when (id) {
                        "copilot" -> Icons.Default.AutoAwesome to "Copilot"
                        "translate" -> Icons.Default.Translate to "Translate"
                        "edit" -> Icons.Default.Edit to "Edit"
                        "tone" -> Icons.Default.Tune to "Tone"
                        "compose" -> Icons.Default.EditNote to "Compose"
                        "emoji" -> Icons.Default.EmojiEmotions to "Emoji"
                        "gif" -> Icons.Default.GifBox to "GIF"
                        "clipboard" -> Icons.Default.ContentPaste to "Clip"
                        "voice" -> Icons.Default.Mic to "Voice"
                        "theme" -> Icons.Default.Palette to "Theme"
                        "resize" -> Icons.Default.Height to "Size"
                        else -> Icons.Default.Apps to "More"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (id == "copilot") theme.accent.copy(alpha = 0.2f) else Color.Transparent)
                            .clickable { onToolbarAction(id) }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .testTag("kb_tool_$id")
                    ) {
                        Icon(
                            icon,
                            contentDescription = label,
                            tint = if (id == "copilot") theme.accent else theme.specialKeyText,
                            modifier = Modifier.size(17.dp)
                        )
                        if (id == "copilot") {
                            Spacer(Modifier.width(4.dp))
                            Text("Copilot", color = theme.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                IconButton(
                    onClick = { onToolbarAction("edit") },
                    modifier = Modifier.size(34.dp).testTag("kb_tool_edit_quick")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit text & customize top bar", tint = theme.specialKeyText, modifier = Modifier.size(17.dp))
                }
                IconButton(
                    onClick = { onToolbarAction("more") },
                    modifier = Modifier.size(34.dp).testTag("kb_tool_more")
                ) {
                    Icon(Icons.Default.Apps, contentDescription = "More tools", tint = theme.specialKeyText, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun PredictionSlot(
    text: String,
    isCenter: Boolean,
    theme: KeyboardThemeSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick)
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

