package com.example.keyboard.ui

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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardCapslock
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
    val onReplaceEditorText: (String) -> Unit,
    val onPasteClipboard: (String) -> Unit,
    val onToggleClipboardPin: (ClipboardItemEntity) -> Unit,
    val onDeleteClipboard: (ClipboardItemEntity) -> Unit,
    val onClearUnpinnedClipboard: () -> Unit,
    val onHeightChange: (Float) -> Unit,
    val onLayoutChange: (KeyboardLayoutMode) -> Unit,
    val onToggleNumberRow: () -> Unit,
    val onToggleArrows: () -> Unit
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
    var symbolPage by remember { mutableIntStateOf(0) } // 0 = letters, 1 = symbols1, 2 = symbols2
    var showToolbarStrip by remember { mutableStateOf(true) }
    var activePanel by remember { mutableStateOf(KeyboardInlinePanel.NONE) }
    var copilotInitialTab by remember { mutableIntStateOf(0) }
    var floatingOffset by remember { mutableStateOf(Offset.Zero) }
    var popupKeyLabel by remember { mutableStateOf<String?>(null) }

    val view = LocalView.current
    fun triggerFeedback() {
        if (prefs.hapticOnKeypress) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        if (prefs.soundOnKeypress) {
            view.playSoundEffect(SoundEffectConstants.CLICK)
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

                    // SwiftKey Toolbar & Prediction Bar
                    SwiftKeyTopBar(
                        theme = theme,
                        showToolbar = showToolbarStrip,
                        toolbarOrder = prefs.toolbarOrder,
                        predictions = predictions,
                        isVoiceListening = isVoiceListening,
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

                        KeyboardInlinePanel.RESIZE_LAYOUT -> ResizeAndLayoutInlinePanel(
                            theme = theme,
                            prefs = prefs,
                            onHeightChange = callbacks.onHeightChange,
                            onLayoutChange = callbacks.onLayoutChange,
                            onToggleArrows = callbacks.onToggleArrows,
                            onToggleNumberRow = callbacks.onToggleNumberRow,
                            onClose = { activePanel = KeyboardInlinePanel.NONE }
                        )

                        KeyboardInlinePanel.MORE_TOOLS -> MoreToolsInlinePanel(
                            theme = theme,
                            onAction = { id ->
                                activePanel = KeyboardInlinePanel.NONE
                                when (id) {
                                    "copilot" -> { copilotInitialTab = 0; activePanel = KeyboardInlinePanel.COPILOT_INLINE }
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
                            // Main Key Grid + Flow Swipe Overlay
                            Column(
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                if (prefs.showNumberRow && symbolPage == 0) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").forEach { num ->
                                            KeyCapButton(
                                                label = num,
                                                bgColor = effectiveKeyBg,
                                                textColor = theme.keyText,
                                                showBorder = prefs.showKeyBorders,
                                                accentColor = theme.accent,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height((keyRowHeight.value * 0.84f).dp),
                                                onTap = {
                                                    triggerFeedback()
                                                    callbacks.onKeyText(num)
                                                }
                                            )
                                        }
                                    }
                                }

                                if (symbolPage == 0) {
                                    LetterRowsWithSwipeOverlay(
                                        letterRows = letterRows,
                                        shiftMode = shiftMode,
                                        layoutMode = prefs.layoutMode,
                                        swipeEnabled = prefs.swipeToTypeEnabled,
                                        keyRowHeight = keyRowHeight,
                                        keyBg = effectiveKeyBg,
                                        specialKeyBg = effectiveSpecialKeyBg,
                                        keyText = theme.keyText,
                                        specialKeyText = theme.specialKeyText,
                                        accent = theme.accent,
                                        flowTrailColor = theme.flowTrail,
                                        showBorders = prefs.showKeyBorders,
                                        onKeyTap = { ch ->
                                            triggerFeedback()
                                            val committed = if (shiftMode != ShiftMode.OFF) ch.uppercase() else ch
                                            callbacks.onKeyText(committed)
                                            if (shiftMode == ShiftMode.ONCE) {
                                                shiftMode = ShiftMode.OFF
                                            }
                                        },
                                        onShiftTap = {
                                            triggerFeedback()
                                            shiftMode = when (shiftMode) {
                                                ShiftMode.OFF -> ShiftMode.ONCE
                                                ShiftMode.ONCE -> ShiftMode.CAPS_LOCK
                                                ShiftMode.CAPS_LOCK -> ShiftMode.OFF
                                            }
                                        },
                                        onBackspaceTap = {
                                            triggerFeedback()
                                            callbacks.onBackspace()
                                        },
                                        onPopupChanged = { popupKeyLabel = it },
                                        onSwipeFinished = { points ->
                                            triggerFeedback()
                                            callbacks.onSwipePathFinished(points)
                                        }
                                    )
                                } else {
                                    SymbolsRowsGrid(
                                        page = symbolPage,
                                        keyRowHeight = keyRowHeight,
                                        keyBg = effectiveKeyBg,
                                        specialKeyBg = effectiveSpecialKeyBg,
                                        keyText = theme.keyText,
                                        specialKeyText = theme.specialKeyText,
                                        accent = theme.accent,
                                        showBorders = prefs.showKeyBorders,
                                        onKeyTap = {
                                            triggerFeedback()
                                            callbacks.onKeyText(it)
                                        },
                                        onTogglePage = {
                                            triggerFeedback()
                                            symbolPage = if (symbolPage == 1) 2 else 1
                                        },
                                        onBackspaceTap = {
                                            triggerFeedback()
                                            callbacks.onBackspace()
                                        }
                                    )
                                }

                                // Bottom Row: ?123 | , | Emoji | Space (Swipe for Language) | . | Enter
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    KeyCapButton(
                                        label = if (symbolPage == 0) "?123" else "ABC",
                                        bgColor = effectiveSpecialKeyBg,
                                        textColor = theme.specialKeyText,
                                        showBorder = prefs.showKeyBorders,
                                        accentColor = theme.accent,
                                        modifier = Modifier.weight(1.35f).height(keyRowHeight).testTag("kb_key_symbols"),
                                        onTap = {
                                            triggerFeedback()
                                            symbolPage = if (symbolPage == 0) 1 else 0
                                        }
                                    )
                                    KeyCapButton(
                                        label = ",",
                                        bgColor = effectiveSpecialKeyBg,
                                        textColor = theme.keyText,
                                        showBorder = prefs.showKeyBorders,
                                        accentColor = theme.accent,
                                        modifier = Modifier.weight(0.9f).height(keyRowHeight),
                                        onTap = {
                                            triggerFeedback()
                                            callbacks.onKeyText(",")
                                        }
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(0.95f)
                                            .height(keyRowHeight)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(effectiveSpecialKeyBg)
                                            .clickable {
                                                triggerFeedback()
                                                activePanel = KeyboardInlinePanel.EMOJI_GIF
                                            }
                                    ) {
                                        Icon(
                                            Icons.Default.EmojiEmotions,
                                            contentDescription = "Emoji panel",
                                            tint = theme.specialKeyText,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    // Spacebar with language badge & horizontal swipe-to-switch-language
                                    var spaceDragAccumulated by remember { mutableStateOf(0f) }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(3.8f)
                                            .height(keyRowHeight)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(effectiveKeyBg)
                                            .then(
                                                if (prefs.showKeyBorders) Modifier.border(
                                                    0.6.dp,
                                                    theme.keyText.copy(alpha = 0.14f),
                                                    RoundedCornerShape(8.dp)
                                                ) else Modifier
                                            )
                                            .pointerInput(Unit) {
                                                detectTapGestures(
                                                    onTap = {
                                                        triggerFeedback()
                                                        callbacks.onSpace()
                                                    }
                                                )
                                            }
                                            .pointerInput(Unit) {
                                                detectHorizontalDragGestures(
                                                    onDragStart = { spaceDragAccumulated = 0f },
                                                    onHorizontalDrag = { _, dragAmount ->
                                                        spaceDragAccumulated += dragAmount
                                                    },
                                                    onDragEnd = {
                                                        if (kotlin.math.abs(spaceDragAccumulated) > 36f) {
                                                            triggerFeedback()
                                                            callbacks.onCycleLanguage()
                                                        }
                                                    }
                                                )
                                            }
                                            .testTag("kb_key_space")
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (prefs.activeLanguageCodes.size > 1) {
                                                Icon(
                                                    Icons.Default.Language,
                                                    contentDescription = null,
                                                    tint = theme.accent,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                            }
                                            Text(
                                                text = activeLanguage.displayName,
                                                color = theme.keyText.copy(alpha = 0.7f),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    KeyCapButton(
                                        label = ".",
                                        bgColor = effectiveSpecialKeyBg,
                                        textColor = theme.keyText,
                                        showBorder = prefs.showKeyBorders,
                                        accentColor = theme.accent,
                                        modifier = Modifier.weight(0.9f).height(keyRowHeight),
                                        onTap = {
                                            triggerFeedback()
                                            callbacks.onKeyText(".")
                                        }
                                    )

                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1.45f)
                                            .height(keyRowHeight)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(theme.accent)
                                            .clickable {
                                                triggerFeedback()
                                                callbacks.onEnter()
                                            }
                                            .testTag("kb_key_enter")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardReturn,
                                            contentDescription = "Enter",
                                            tint = Color.White,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }

                                if (prefs.showArrowKeys) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                                    ) {
                                        val arrows = listOf(
                                            Icons.AutoMirrored.Filled.KeyboardArrowLeft to 0,
                                            Icons.Default.KeyboardArrowUp to 1,
                                            Icons.Default.KeyboardArrowDown to 2,
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight to 3
                                        )
                                        arrows.forEach { (icon, dir) ->
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(32.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(effectiveSpecialKeyBg)
                                                    .clickable {
                                                        triggerFeedback()
                                                        callbacks.onArrowKey(dir)
                                                    }
                                            ) {
                                                Icon(icon, contentDescription = "Arrow", tint = theme.keyText, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Key Popup indicator
                AnimatedVisibility(
                    visible = popupKeyLabel != null,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = theme.accent,
                        shadowElevation = 6.dp
                    ) {
                        Text(
                            text = popupKeyLabel.orEmpty(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                        )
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

@Composable
private fun LetterRowsWithSwipeOverlay(
    letterRows: List<List<String>>,
    shiftMode: ShiftMode,
    layoutMode: KeyboardLayoutMode,
    swipeEnabled: Boolean,
    keyRowHeight: androidx.compose.ui.unit.Dp,
    keyBg: Color,
    specialKeyBg: Color,
    keyText: Color,
    specialKeyText: Color,
    accent: Color,
    flowTrailColor: Color,
    showBorders: Boolean,
    onKeyTap: (String) -> Unit,
    onShiftTap: () -> Unit,
    onBackspaceTap: () -> Unit,
    onPopupChanged: (String?) -> Unit,
    onSwipeFinished: (List<Offset>) -> Unit
) {
    val swipePoints = remember { mutableStateListOf<Offset>() }
    var areaSize by remember { mutableStateOf(IntSize(1, 1)) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { areaSize = it }
            .then(
                if (swipeEnabled) {
                    Modifier.pointerInput(letterRows, areaSize) {
                        detectDragGestures(
                            onDragStart = { start ->
                                swipePoints.clear()
                                swipePoints.add(start)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                swipePoints.add(change.position)
                            },
                            onDragEnd = {
                                if (swipePoints.size >= 4 && areaSize.width > 10 && areaSize.height > 10) {
                                    val normalized = swipePoints.map { pt ->
                                        Offset(
                                            (pt.x / areaSize.width).coerceIn(0f, 1f),
                                            (pt.y / areaSize.height).coerceIn(0f, 1f)
                                        )
                                    }
                                    onSwipeFinished(normalized)
                                }
                                swipePoints.clear()
                            },
                            onDragCancel = { swipePoints.clear() }
                        )
                    }
                } else Modifier
            )
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            letterRows.forEachIndexed { rowIdx, rowKeys ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (rowIdx == 1 && rowKeys.size <= 9) {
                        Spacer(Modifier.weight(0.45f))
                    }
                    if (rowIdx == 2) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1.35f)
                                .height(keyRowHeight)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (shiftMode != ShiftMode.OFF) accent.copy(alpha = 0.24f) else specialKeyBg)
                                .clickable(onClick = onShiftTap)
                                .testTag("kb_key_shift")
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardCapslock,
                                contentDescription = "Shift",
                                tint = if (shiftMode == ShiftMode.CAPS_LOCK) accent else if (shiftMode == ShiftMode.ONCE) keyText else specialKeyText,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    val splitIndex = rowKeys.size / 2
                    rowKeys.forEachIndexed { colIdx, keyChar ->
                        if (layoutMode == KeyboardLayoutMode.SPLIT_THUMB && colIdx == splitIndex) {
                            Spacer(Modifier.weight(1.2f))
                        }
                        val displayLabel = if (shiftMode != ShiftMode.OFF) keyChar.uppercase() else keyChar
                        KeyCapButton(
                            label = displayLabel,
                            bgColor = keyBg,
                            textColor = keyText,
                            showBorder = showBorders,
                            accentColor = accent,
                            modifier = Modifier
                                .weight(1f)
                                .height(keyRowHeight),
                            onTap = {
                                onPopupChanged(displayLabel)
                                onKeyTap(keyChar)
                                onPopupChanged(null)
                            }
                        )
                    }

                    if (rowIdx == 1 && rowKeys.size <= 9) {
                        Spacer(Modifier.weight(0.45f))
                    }
                    if (rowIdx == 2) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1.35f)
                                .height(keyRowHeight)
                                .clip(RoundedCornerShape(8.dp))
                                .background(specialKeyBg)
                                .clickable(onClick = onBackspaceTap)
                                .testTag("kb_key_backspace")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Backspace",
                                tint = specialKeyText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Glowing SwiftKey Flow Swipe Trail
        if (swipePoints.size >= 2) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val path = Path().apply {
                    moveTo(swipePoints.first().x, swipePoints.first().y)
                    for (i in 1 until swipePoints.size) {
                        lineTo(swipePoints[i].x, swipePoints[i].y)
                    }
                }
                drawPath(
                    path = path,
                    color = flowTrailColor.copy(alpha = 0.35f),
                    style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = flowTrailColor,
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@Composable
private fun SymbolsRowsGrid(
    page: Int,
    keyRowHeight: androidx.compose.ui.unit.Dp,
    keyBg: Color,
    specialKeyBg: Color,
    keyText: Color,
    specialKeyText: Color,
    accent: Color,
    showBorders: Boolean,
    onKeyTap: (String) -> Unit,
    onTogglePage: () -> Unit,
    onBackspaceTap: () -> Unit
) {
    val rows = if (page == 1) {
        listOf(
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
            listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/"),
            listOf("*", "\"", "'", ":", ";", "!", "?")
        )
    } else {
        listOf(
            listOf("~", "`", "|", "•", "√", "π", "÷", "×", "§", "∆"),
            listOf("£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\"),
            listOf("%", "©", "®", "™", "✓", "[", "]")
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
        rows.forEachIndexed { idx, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                if (idx == 2) {
                    KeyCapButton(
                        label = if (page == 1) "=\\<" else "?123",
                        bgColor = specialKeyBg,
                        textColor = specialKeyText,
                        showBorder = showBorders,
                        accentColor = accent,
                        modifier = Modifier.weight(1.4f).height(keyRowHeight),
                        onTap = onTogglePage
                    )
                }
                row.forEach { sym ->
                    KeyCapButton(
                        label = sym,
                        bgColor = keyBg,
                        textColor = keyText,
                        showBorder = showBorders,
                        accentColor = accent,
                        modifier = Modifier.weight(1f).height(keyRowHeight),
                        onTap = { onKeyTap(sym) }
                    )
                }
                if (idx == 2) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(keyRowHeight)
                            .clip(RoundedCornerShape(8.dp))
                            .background(specialKeyBg)
                            .clickable(onClick = onBackspaceTap)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", tint = specialKeyText, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyCapButton(
    label: String,
    bgColor: Color,
    textColor: Color,
    showBorder: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onTap: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .then(
                if (showBorder) {
                    Modifier.border(0.6.dp, textColor.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                } else Modifier
            )
            .clickable(onClick = onTap)
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = if (label.length > 1) 13.sp else 18.sp,
            fontWeight = if (label.length > 1) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}
