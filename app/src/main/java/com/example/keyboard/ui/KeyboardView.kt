package com.example.keyboard.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardCapslock
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.data.prefs.KeyboardLayoutMode
import com.example.keyboard.audio.KeySoundType
import com.example.keyboard.model.KeyboardThemeCatalog
import com.example.keyboard.model.KeyboardThemeSpec
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Standard QWERTY key rows used as the default layout for [KeyboardView].
 */
val STANDARD_QWERTY_ROWS: List<List<String>> = listOf(
    listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
    listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
    listOf("z", "x", "c", "v", "b", "n", "m")
)

/**
 * Primary special symbols page (?123).
 */
val PRIMARY_SYMBOL_ROWS: List<List<String>> = listOf(
    listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
    listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/"),
    listOf("*", "\"", "'", ":", ";", "!", "?")
)

/**
 * Secondary extended special symbols page (=\<).
 */
val EXTENDED_SYMBOL_ROWS: List<List<String>> = listOf(
    listOf("~", "`", "|", "•", "√", "π", "÷", "×", "§", "∆"),
    listOf("£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\"),
    listOf("%", "©", "®", "™", "✓", "[", "]")
)

private val KEY_HINT_SYMBOLS: Map<String, String> = mapOf(
    // English QWERTY hints (matching reference layout)
    "q" to "%", "w" to "^", "e" to "~", "r" to "|", "t" to "[",
    "y" to "]", "u" to "<", "i" to ">", "o" to "{", "p" to "}",
    "a" to "@", "s" to "#", "d" to "&", "f" to "*", "g" to "-",
    "h" to "+", "j" to "=", "k" to "(", "l" to ")",
    "z" to "_", "x" to "$", "c" to "\"", "v" to "'", "b" to ":",
    "n" to ";", "m" to "/",
    // Urdu hints (matching reference layout)
    "ق" to "۱", "و" to "ؤ۲", "ع" to "غ۳", "ر" to "ڑ۴", "ت" to "ٹ۵",
    "ے" to "۶", "ء" to "۷", "ی" to "ئ۸", "ہ" to "ۃ۹", "پ" to "۰",
    "ا" to "آ", "س" to "ص", "د" to "ڈ", "ف" to "\"", "گ" to "'",
    "ھ" to "ح", "ج" to "خ", "ک" to "ض", "ل" to "@",
    ";" to ":", "-" to "ٔ", "ز" to "ذ", "ش" to "ژ", "چ" to ")",
    "ط" to "ظ", "ب" to "ث", "ن" to "ں", "م" to "("
)

private val LONG_PRESS_VARIANTS: Map<String, List<String>> = mapOf(
    "q" to listOf("%", "1"),
    "w" to listOf("^", "2", "~"),
    "e" to listOf("~", "3", "é", "è", "ê", "ë", "€"),
    "r" to listOf("|", "4", "®"),
    "t" to listOf("[", "5", "™", "þ"),
    "y" to listOf("]", "6", "ý", "ÿ", "¥"),
    "u" to listOf("<", "7", "ú", "ù", "û", "ü"),
    "i" to listOf(">", "8", "í", "ì", "î", "ï"),
    "o" to listOf("{", "9", "ó", "ò", "ô", "ö", "ø", "œ"),
    "p" to listOf("}", "0", "π"),
    "a" to listOf("@", "á", "à", "â", "ä", "ã", "å", "æ"),
    "s" to listOf("#", "ß", "ś", "š", "$"),
    "d" to listOf("&", "ð"),
    "f" to listOf("*"),
    "g" to listOf("-"),
    "h" to listOf("+"),
    "j" to listOf("="),
    "k" to listOf("("),
    "l" to listOf(")", "£"),
    "z" to listOf("_", "ž", "ź", "ż"),
    "x" to listOf("$", "×"),
    "c" to listOf("\"", "ç", "ć", "č", "©"),
    "v" to listOf("'", "✓"),
    "b" to listOf(":"),
    "n" to listOf(";", "ñ", "ń"),
    "m" to listOf("/", "µ"),
    "." to listOf("!", ",", ".", "?"),
    "._ur" to listOf("!", "،", ".", "؟"),
    "," to listOf(",", ";", "'", "\""),
    // Urdu variants matching displayed hints & Arabic numerals
    "ق" to listOf("۱", "1"),
    "و" to listOf("ؤ", "۲", "2"),
    "ع" to listOf("غ", "۳", "3"),
    "ر" to listOf("ڑ", "۴", "4"),
    "ت" to listOf("ٹ", "۵", "5"),
    "ے" to listOf("۶", "6"),
    "ء" to listOf("۷", "7"),
    "ی" to listOf("ئ", "۸", "8", "ے"),
    "ہ" to listOf("ۃ", "۹", "9", "ة", "ھ"),
    "پ" to listOf("۰", "0", "ف"),
    "ا" to listOf("آ", "أ", "إ", "ء"),
    "س" to listOf("ص", "ش"),
    "د" to listOf("ڈ", "ذ"),
    "ف" to listOf("\"", "پ"),
    "گ" to listOf("'", "ک"),
    "ھ" to listOf("ح", "ہ"),
    "ج" to listOf("خ", "ح", "چ"),
    "ک" to listOf("ض", "ك", "گ"),
    "ل" to listOf("@"),
    ";" to listOf(":"),
    "-" to listOf("ٔ", "_", "—"),
    "ز" to listOf("ذ", "ژ", "ض"),
    "ش" to listOf("ژ", "س"),
    "چ" to listOf(")", "ج"),
    "ط" to listOf("ظ"),
    "ب" to listOf("ث", "پ"),
    "ن" to listOf("ں", "ñ"),
    "م" to listOf("(", "،"),
    "،" to listOf("،", "؛", "؟", "۔")
)

private val NUMBER_KEY_SYMBOLS = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
val ALTERNATE_SYMBOL_ROW: List<String> = listOf("@", "#", "$", "%", "&", "-", "+", "(", ")", "/")
private val NUMBER_ROW_VARIANTS: Map<String, List<String>> = mapOf(
    "1" to listOf("1", "¹", "½", "⅓", "¼", "!"),
    "2" to listOf("2", "²", "⅔", "@"),
    "3" to listOf("3", "³", "¾", "#"),
    "4" to listOf("4", "⁴", "$"),
    "5" to listOf("5", "⁵", "€", "%"),
    "6" to listOf("6", "⁶", "^"),
    "7" to listOf("7", "⁷", "&"),
    "8" to listOf("8", "⁸", "∞", "*"),
    "9" to listOf("9", "⁹", "("),
    "0" to listOf("0", "⁰", "°", "∅", ")")
)
private val SYMBOL_LONG_PRESS_VARIANTS: Map<String, List<String>> = mapOf(
    "$" to listOf("$", "€", "£", "¥", "₹", "¢", "₩", "₿"),
    "-" to listOf("-", "–", "—", "•", "_"),
    "+" to listOf("+", "±", "×", "÷"),
    "(" to listOf("(", "[", "{", "<"),
    ")" to listOf(")", "]", "}", ">"),
    "\"" to listOf("\"", "“", "”", "«", "»", "„"),
    "'" to listOf("'", "‘", "’", "`"),
    "?" to listOf("?", "¿", "؟"),
    "!" to listOf("!", "¡", "‼"),
    "*" to listOf("*", "†", "‡", "★"),
    "/" to listOf("/", "\\", "|"),
    "=" to listOf("=", "≠", "≈", "≤", "≥"),
    "%" to listOf("%", "‰"),
    "&" to listOf("&", "§"),
    "€" to listOf("€", "$", "£", "¥"),
    "£" to listOf("£", "$", "€", "¥")
)
private val ROUNDED_KEY_SHAPE = RoundedCornerShape(10.dp)
private val CLASSIC_KEY_SHAPE = RoundedCornerShape(4.dp)
private val LocalKeycapShape = androidx.compose.runtime.compositionLocalOf { ROUNDED_KEY_SHAPE }

/**
 * Core customizable Jetpack Compose KeyboardView featuring:
 * - Optional quick-access emoji strip & slide-up Emoji Drawer trigger
 * - Dedicated toggleable Number Row (1–0) with key-anchored superscript/symbol long-press
 * - Customizable letter key rows (QWERTY / QWERTZ / AZERTY / Colemak / Dvorak / Auto + Split/One-Handed/Floating)
 * - Key-anchored press & long-press symbol popups (shown directly at the pressed key, never at the top)
 * - Slide-to-select long-press accents/symbols on release
 * - Long-press Backspace word-by-word deletion
 * - Smooth Flow swipe-to-type without blocking fast key clicks
 */
@Composable
fun KeyboardView(
    modifier: Modifier = Modifier,
    letterRows: List<List<String>> = STANDARD_QWERTY_ROWS,
    theme: KeyboardThemeSpec = KeyboardThemeCatalog.getById("swiftkey_cobalt"),
    keyBg: Color = theme.keyBg,
    specialKeyBg: Color = theme.specialKeyBg,
    keyRowHeight: Dp = 44.dp,
    longPressDelayMs: Int = 300,
    layoutMode: KeyboardLayoutMode = KeyboardLayoutMode.STANDARD,
    showNumberRow: Boolean = true,
    showAlternateSymbolRow: Boolean = false,
    showArrowKeys: Boolean = false,
    showQuickEmojiStrip: Boolean = false,
    quickEmojiList: List<String> = emptyList(),
    showKeyBorders: Boolean = true,
    roundedKeycapsEnabled: Boolean = true,
    swipeEnabled: Boolean = true,
    dedicatedEmojiKey: Boolean = true,
    emojiOnEnterKey: Boolean = false,
    spacebarCursorControl: Boolean = true,
    quickDeleteEnabled: Boolean = true,
    activeLanguageLabel: String = "English (US)",
    showLanguageIconOnSpace: Boolean = false,
    shiftMode: ShiftMode = ShiftMode.ONCE,
    onShiftModeChange: (ShiftMode) -> Unit = {},
    onKeyText: (String) -> Unit = {},
    onQuickEmojiTap: (String) -> Unit = onKeyText,
    onBackspace: () -> Unit = {},
    onBackspaceWord: () -> Unit = onBackspace,
    onEnter: () -> Unit = {},
    onSpace: () -> Unit = {},
    onOpenEmojiPanel: () -> Unit = {},
    onCycleLanguage: () -> Unit = {},
    onArrowKey: (Int) -> Unit = {},
    onSwipePathFinished: (List<Offset>) -> Unit = {},
    isUrduLayout: Boolean = false,
    onVoiceClick: () -> Unit = {},
    onKeyFeedback: ((KeySoundType) -> Unit)? = null,
    onFeedback: () -> Unit = {}
) {
    var symbolPage by remember { mutableIntStateOf(0) } // 0 = letter rows, 1 = 123, 2 = =\<
    val sharedScope = rememberCoroutineScope()
    val effectiveIsUrdu = isUrduLayout || letterRows.firstOrNull()?.firstOrNull() == "ق"
    val dispatchFeedback: (KeySoundType) -> Unit = { soundType ->
        if (onKeyFeedback != null) onKeyFeedback(soundType) else onFeedback()
    }
    val keycapShape = if (roundedKeycapsEnabled) ROUNDED_KEY_SHAPE else CLASSIC_KEY_SHAPE

    androidx.compose.runtime.CompositionLocalProvider(LocalKeycapShape provides keycapShape) {
    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp)
    ) {
        // Quick Emoji Strip directly above Number Row with smooth vertical/fade transition
        AnimatedVisibility(
            visible = showQuickEmojiStrip && symbolPage == 0 && quickEmojiList.isNotEmpty(),
            enter = expandVertically(tween(180)) + fadeIn(tween(140)),
            exit = shrinkVertically(tween(150)) + fadeOut(tween(110))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 2.dp)
                    .testTag("kb_quick_emoji_strip")
            ) {
                quickEmojiList.forEach { emoji ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(keyBg.copy(alpha = 0.72f))
                            .clickable {
                                onFeedback()
                                onQuickEmojiTap(emoji)
                            }
                    ) {
                        Text(emoji, fontSize = 18.sp)
                    }
                }
            }
        }

        // Dedicated toggleable Number Row with key-anchored superscript/symbol long-press
        AnimatedVisibility(
            visible = showNumberRow && symbolPage == 0,
            enter = expandVertically(tween(180)) + fadeIn(tween(140)),
            exit = shrinkVertically(tween(150)) + fadeOut(tween(110))
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("kb_number_row")
            ) {
                val numHintColor = remember(theme.keyText) { theme.keyText.copy(alpha = 0.72f) }
                NUMBER_KEY_SYMBOLS.forEach { num ->
                    KeyboardKeyCap(
                        label = num,
                        hintLabel = null,
                        variants = NUMBER_ROW_VARIANTS[num].orEmpty(),
                        bgColor = keyBg,
                        textColor = theme.keyText,
                        hintColor = numHintColor,
                        accentColor = theme.accent,
                        popupBgColor = theme.barBg,
                        showBorder = showKeyBorders,
                        longPressDelayMs = longPressDelayMs,
                        sharedScope = sharedScope,
                        modifier = Modifier
                            .weight(1f)
                            .height((keyRowHeight.value * 0.84f).dp)
                            .testTag("kb_key_$num"),
                        onPressDownFeedback = onFeedback,
                        onTap = { onKeyText(num) },
                        onVariantSelected = { sym -> onKeyText(sym) },
                        onLongPressFeedback = onFeedback
                    )
                }
            }
        }

        // Toggleable Alternate Symbol Row (@ # $ % & - + ( ) /)
        AnimatedVisibility(
            visible = showAlternateSymbolRow && symbolPage == 0,
            enter = expandVertically(tween(180)) + fadeIn(tween(140)),
            exit = shrinkVertically(tween(150)) + fadeOut(tween(110))
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("kb_alt_symbol_row")
            ) {
                val altHintColor = remember(theme.keyText) { theme.keyText.copy(alpha = 0.72f) }
                ALTERNATE_SYMBOL_ROW.forEach { sym ->
                    val symVariants = SYMBOL_LONG_PRESS_VARIANTS[sym].orEmpty()
                    KeyboardKeyCap(
                        label = sym,
                        hintLabel = if (symVariants.size > 1) symVariants[1] else null,
                        variants = symVariants,
                        bgColor = specialKeyBg,
                        textColor = theme.keyText,
                        hintColor = altHintColor,
                        accentColor = theme.accent,
                        popupBgColor = theme.barBg,
                        showBorder = showKeyBorders,
                        longPressDelayMs = longPressDelayMs,
                        sharedScope = sharedScope,
                        modifier = Modifier
                            .weight(1f)
                            .height((keyRowHeight.value * 0.78f).dp)
                            .testTag("kb_alt_sym_key_$sym"),
                        onPressDownFeedback = onFeedback,
                        onTap = { onKeyText(sym) },
                        onVariantSelected = { chosen -> onKeyText(chosen) },
                        onLongPressFeedback = onFeedback
                    )
                }
            }
        }

        AnimatedContent(
            targetState = symbolPage,
            transitionSpec = {
                (fadeIn(tween(150)) + expandVertically(tween(160))) togetherWith
                    (fadeOut(tween(110)) + shrinkVertically(tween(140)))
            },
            label = "kb_symbol_page_transition"
        ) { targetPage ->
            if (targetPage == 0) {
                QwertyRowsWithSwipeOverlay(
                    letterRows = letterRows,
                    shiftMode = shiftMode,
                    layoutMode = layoutMode,
                    swipeEnabled = swipeEnabled,
                    quickDeleteEnabled = quickDeleteEnabled,
                    keyRowHeight = keyRowHeight,
                    longPressDelayMs = longPressDelayMs,
                    sharedScope = sharedScope,
                    keyBg = keyBg,
                    specialKeyBg = specialKeyBg,
                    popupBgColor = theme.barBg,
                    keyText = theme.keyText,
                    specialKeyText = theme.specialKeyText,
                    accent = theme.accent,
                    flowTrailColor = theme.flowTrail,
                    showBorders = showKeyBorders,
                    showHintSymbols = true,
                    isUrduLayout = effectiveIsUrdu,
                    onPressDownFeedback = { dispatchFeedback(KeySoundType.LETTER) },
                    onKeyTap = { ch ->
                        val committed = if (!effectiveIsUrdu && shiftMode != ShiftMode.OFF) ch.uppercase() else ch
                        onKeyText(committed)
                        if (!effectiveIsUrdu && shiftMode == ShiftMode.ONCE) {
                            onShiftModeChange(ShiftMode.OFF)
                        }
                    },
                    onVariantSelected = { sym ->
                        val committed = if (!effectiveIsUrdu && shiftMode != ShiftMode.OFF && sym.length == 1 && sym[0].isLetter()) {
                            sym.uppercase()
                        } else {
                            sym
                        }
                        onKeyText(committed)
                        if (!effectiveIsUrdu && shiftMode == ShiftMode.ONCE && sym.length == 1 && sym[0].isLetter()) {
                            onShiftModeChange(ShiftMode.OFF)
                        }
                    },
                    onShiftTap = {
                        dispatchFeedback(KeySoundType.MODIFIER)
                        onShiftModeChange(
                            when (shiftMode) {
                                ShiftMode.OFF -> ShiftMode.ONCE
                                ShiftMode.ONCE -> ShiftMode.CAPS_LOCK
                                ShiftMode.CAPS_LOCK -> ShiftMode.OFF
                            }
                        )
                    },
                    onShiftLongPress = {
                        dispatchFeedback(KeySoundType.LONG_PRESS)
                        onShiftModeChange(
                            if (shiftMode == ShiftMode.CAPS_LOCK) ShiftMode.OFF else ShiftMode.CAPS_LOCK
                        )
                    },
                    onBackspaceTap = onBackspace,
                    onBackspaceFeedback = { dispatchFeedback(KeySoundType.BACKSPACE) },
                    onBackspaceWordRepeat = {
                        dispatchFeedback(KeySoundType.BACKSPACE)
                        onBackspaceWord()
                    },
                    onSwipeFinished = { points ->
                        dispatchFeedback(KeySoundType.SPACEBAR)
                        onSwipePathFinished(points)
                    },
                    onLongPressFeedback = { dispatchFeedback(KeySoundType.LONG_PRESS) }
                )
            } else {
                SpecialSymbolsGrid(
                    page = targetPage,
                    keyRowHeight = keyRowHeight,
                    longPressDelayMs = longPressDelayMs,
                    sharedScope = sharedScope,
                    keyBg = keyBg,
                    specialKeyBg = specialKeyBg,
                    popupBgColor = theme.barBg,
                    keyText = theme.keyText,
                    specialKeyText = theme.specialKeyText,
                    accent = theme.accent,
                    showBorders = showKeyBorders,
                    onPressDownFeedback = onFeedback,
                    onKeyTap = { sym -> onKeyText(sym) },
                    onLongPressFeedback = onFeedback,
                    onTogglePage = { symbolPage = if (symbolPage == 1) 2 else 1 },
                    onBackspaceTap = onBackspace,
                    onBackspaceWordRepeat = {
                        onFeedback()
                        onBackspaceWord()
                    }
                )
            }
        }

        // Bottom Row: 123/ABC | [Emoji] | , (long-press Mic) | < Spacebar > | . (! , . ?) | Enter
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            KeyboardKeyCap(
                label = if (symbolPage == 0) "123" else "ABC",
                hintLabel = null,
                variants = emptyList(),
                bgColor = specialKeyBg,
                textColor = theme.specialKeyText,
                hintColor = Color.Transparent,
                accentColor = theme.accent,
                popupBgColor = theme.barBg,
                showBorder = showKeyBorders,
                longPressDelayMs = longPressDelayMs,
                sharedScope = sharedScope,
                showPressPreviewPopup = false,
                modifier = Modifier
                    .weight(1.35f)
                    .height(keyRowHeight)
                    .testTag("kb_key_symbols"),
                onPressDownFeedback = { dispatchFeedback(KeySoundType.MODIFIER) },
                onTap = { symbolPage = if (symbolPage == 0) 1 else 0 }
            )

            if (dedicatedEmojiKey) {
                FastTapIconKey(
                    bgColor = specialKeyBg,
                    sharedScope = sharedScope,
                    modifier = Modifier
                        .weight(0.95f)
                        .height(keyRowHeight)
                        .testTag("kb_key_emoji"),
                    onPressDownFeedback = { dispatchFeedback(KeySoundType.MODIFIER) },
                    onTap = onOpenEmojiPanel
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEmotions,
                        contentDescription = "Emoji panel",
                        tint = theme.specialKeyText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            val commaGlyph = if (effectiveIsUrdu) "،" else ","
            KeyboardKeyCap(
                label = commaGlyph,
                hintLabel = null,
                topCenterIcon = Icons.Default.Mic,
                variants = emptyList(),
                bgColor = specialKeyBg,
                textColor = theme.keyText,
                hintColor = theme.keyText.copy(alpha = 0.56f),
                accentColor = theme.accent,
                popupBgColor = theme.barBg,
                showBorder = showKeyBorders,
                longPressDelayMs = longPressDelayMs,
                sharedScope = sharedScope,
                modifier = Modifier
                    .weight(0.9f)
                    .height(keyRowHeight)
                    .testTag("kb_key_comma"),
                onPressDownFeedback = { dispatchFeedback(KeySoundType.LETTER) },
                onTap = { onKeyText(commaGlyph) },
                onLongPressAction = onVoiceClick,
                onLongPressFeedback = { dispatchFeedback(KeySoundType.LONG_PRESS) }
            )

            // Spacebar with active bilingual label, long-press cursor control & quick swipe language switch
            val latestCursorEnabled by rememberUpdatedState(spacebarCursorControl)
            val latestSpaceDelay by rememberUpdatedState(longPressDelayMs)
            val latestArrow by rememberUpdatedState(onArrowKey)
            val latestSpaceTap by rememberUpdatedState(onSpace)
            val latestCycleLang by rememberUpdatedState(onCycleLanguage)
            val latestSpaceFeedback by rememberUpdatedState { dispatchFeedback(KeySoundType.SPACEBAR) }
            val latestLongFeedback by rememberUpdatedState { dispatchFeedback(KeySoundType.LONG_PRESS) }
            var isCursorScrubbing by remember { mutableStateOf(false) }

            val spaceShape = LocalKeycapShape.current
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(if (dedicatedEmojiKey) 3.8f else 4.75f)
                    .height(keyRowHeight)
                    .background(if (isCursorScrubbing) theme.accent.copy(alpha = 0.24f) else keyBg, spaceShape)
                    .then(
                        if (showKeyBorders) {
                            Modifier.border(0.6.dp, theme.keyText.copy(alpha = 0.14f), spaceShape)
                        } else Modifier
                    )
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            latestSpaceFeedback()
                            var prevX = down.position.x
                            var totalDx = 0f
                            var stepAccumulator = 0f
                            var longPressActive = false
                            val cursorJob = sharedScope.launch {
                                delay(latestSpaceDelay.toLong().coerceIn(140L, 500L))
                                if (latestCursorEnabled) {
                                    longPressActive = true
                                    isCursorScrubbing = true
                                    latestLongFeedback()
                                }
                            }
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) break
                                    val dx = change.position.x - prevX
                                    prevX = change.position.x
                                    totalDx += dx
                                    if (longPressActive) {
                                        stepAccumulator += dx
                                        while (stepAccumulator >= 22f) {
                                            latestArrow(3)
                                            stepAccumulator -= 22f
                                        }
                                        while (stepAccumulator <= -22f) {
                                            latestArrow(0)
                                            stepAccumulator += 22f
                                        }
                                    } else if (abs(totalDx) > 28f) {
                                        cursorJob.cancel()
                                    }
                                }
                            } finally {
                                cursorJob.cancel()
                                val wasCursor = longPressActive
                                isCursorScrubbing = false
                                if (!wasCursor) {
                                    if (abs(totalDx) > 42f) {
                                        latestCycleLang()
                                    } else {
                                        latestSpaceTap()
                                    }
                                }
                            }
                        }
                    }
                    .testTag("kb_key_space")
            ) {
                if (isCursorScrubbing) {
                    Text(
                        text = "◀  Move cursor  ▶",
                        color = theme.accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        val isMultilingualLabel = activeLanguageLabel.contains("/") || showLanguageIconOnSpace
                        if (isMultilingualLabel) {
                            Text(
                                text = "‹",
                                color = theme.keyText.copy(alpha = 0.45f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        if (showLanguageIconOnSpace) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = theme.accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = activeLanguageLabel,
                            color = theme.keyText.copy(alpha = 0.76f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isMultilingualLabel) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "›",
                                color = theme.keyText.copy(alpha = 0.45f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            val periodVariants = if (effectiveIsUrdu) {
                LONG_PRESS_VARIANTS["._ur"].orEmpty()
            } else {
                LONG_PRESS_VARIANTS["."].orEmpty()
            }
            KeyboardKeyCap(
                label = ".",
                hintLabel = if (effectiveIsUrdu) "؟!" else ",!?",
                variants = periodVariants,
                defaultVariantIndex = 2,
                bgColor = specialKeyBg,
                textColor = theme.keyText,
                hintColor = theme.keyText.copy(alpha = 0.72f),
                accentColor = theme.accent,
                popupBgColor = theme.barBg,
                showBorder = showKeyBorders,
                longPressDelayMs = longPressDelayMs,
                sharedScope = sharedScope,
                modifier = Modifier
                    .weight(0.95f)
                    .height(keyRowHeight)
                    .testTag("kb_key_period"),
                onPressDownFeedback = { dispatchFeedback(KeySoundType.LETTER) },
                onTap = { onKeyText(".") },
                onVariantSelected = { chosen -> onKeyText(chosen) },
                onLongPressFeedback = { dispatchFeedback(KeySoundType.LONG_PRESS) }
            )

            val latestEmojiOnEnter by rememberUpdatedState(emojiOnEnterKey)
            val latestOpenEmoji by rememberUpdatedState(onOpenEmojiPanel)
            val latestOnEnter by rememberUpdatedState(onEnter)
            val latestEnterFeedback by rememberUpdatedState { dispatchFeedback(KeySoundType.ENTER) }
            var enterPressed by remember { mutableStateOf(false) }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1.45f)
                    .height(keyRowHeight)
                    .graphicsLayer {
                        scaleX = if (enterPressed) 0.94f else 1f
                        scaleY = if (enterPressed) 0.94f else 1f
                    }
                    .background(if (enterPressed) theme.accent.copy(alpha = 0.82f) else theme.accent, LocalKeycapShape.current)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            enterPressed = true
                            latestEnterFeedback()
                            var emojiOpened = false
                            val longJob = if (latestEmojiOnEnter) {
                                sharedScope.launch {
                                    delay(longPressDelayMs.toLong().coerceIn(140L, 500L))
                                    emojiOpened = true
                                    latestEnterFeedback()
                                    latestOpenEmoji()
                                }
                            } else null
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) break
                                }
                            } finally {
                                longJob?.cancel()
                                enterPressed = false
                            }
                            if (!emojiOpened) {
                                latestOnEnter()
                            }
                        }
                    }
                    .testTag("kb_key_enter")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardReturn,
                    contentDescription = if (emojiOnEnterKey) "Enter (Hold for Emoji)" else "Enter",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
                if (emojiOnEnterKey) {
                    Text(
                        text = "☺",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 11.5.sp,
                        lineHeight = 12.sp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 1.dp, end = 3.dp)
                    )
                }
            }
        }

        // Optional Cursor Arrow Keys Row
        AnimatedVisibility(
            visible = showArrowKeys,
            enter = expandVertically(tween(180)) + fadeIn(tween(140)),
            exit = shrinkVertically(tween(150)) + fadeOut(tween(110))
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
            ) {
                val arrows = listOf(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft to 0,
                    Icons.Default.KeyboardArrowUp to 1,
                    Icons.Default.KeyboardArrowDown to 2,
                    Icons.AutoMirrored.Filled.KeyboardArrowRight to 3
                )
                arrows.forEach { (icon, dir) ->
                    FastTapIconKey(
                        bgColor = specialKeyBg,
                        sharedScope = sharedScope,
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
                            .testTag("kb_arrow_$dir"),
                        onPressDownFeedback = onFeedback,
                        onTap = { onArrowKey(dir) }
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = "Cursor arrow",
                            tint = theme.keyText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun QwertyRowsWithSwipeOverlay(
    letterRows: List<List<String>>,
    shiftMode: ShiftMode,
    layoutMode: KeyboardLayoutMode,
    swipeEnabled: Boolean,
    quickDeleteEnabled: Boolean,
    keyRowHeight: Dp,
    longPressDelayMs: Int,
    sharedScope: CoroutineScope,
    keyBg: Color,
    specialKeyBg: Color,
    popupBgColor: Color,
    keyText: Color,
    specialKeyText: Color,
    accent: Color,
    flowTrailColor: Color,
    showBorders: Boolean,
    showHintSymbols: Boolean,
    isUrduLayout: Boolean = false,
    onPressDownFeedback: () -> Unit,
    onKeyTap: (String) -> Unit,
    onVariantSelected: (String) -> Unit,
    onShiftTap: () -> Unit,
    onShiftLongPress: () -> Unit,
    onBackspaceTap: () -> Unit,
    onBackspaceFeedback: () -> Unit = onPressDownFeedback,
    onBackspaceWordRepeat: () -> Unit,
    onSwipeFinished: (List<Offset>) -> Unit,
    onLongPressFeedback: () -> Unit
) {
    val swipePoints = remember { mutableStateListOf<Offset>() }
    val fadingTrailPoints = remember { mutableStateListOf<Offset>() }
    val trailFadeAlpha = remember { Animatable(1f) }
    val trailPath = remember { Path() }
    var fadeJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var areaSize by remember { mutableStateOf(IntSize(1, 1)) }
    val latestSwipeEnabled by rememberUpdatedState(swipeEnabled)
    val latestOnSwipeFinished by rememberUpdatedState(onSwipeFinished)
    val latestOnKeyTap by rememberUpdatedState(onKeyTap)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { areaSize = it }
            // Non-greedy pointer observer: never delays rapid key taps; only activates Flow trail
            // once a finger travels beyond 2.4x touch slop while still pressed.
            .pointerInput(letterRows) {
                val swipeThreshold = viewConfiguration.touchSlop * 2.4f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val startPos = down.position
                    val trackedPointerId = down.id
                    var isSwiping = false
                    var trackingActive = true

                    while (trackingActive) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == trackedPointerId }
                        if (change == null || !change.pressed) {
                            if (isSwiping && swipePoints.size >= 4 && areaSize.width > 10 && areaSize.height > 10) {
                                val normalized = swipePoints.map { pt ->
                                    Offset(
                                        (pt.x / areaSize.width).coerceIn(0f, 1f),
                                        (pt.y / areaSize.height).coerceIn(0f, 1f)
                                    )
                                }
                                latestOnSwipeFinished(normalized)
                            }
                            if (isSwiping && swipePoints.size >= 2) {
                                fadingTrailPoints.clear()
                                fadingTrailPoints.addAll(swipePoints)
                                swipePoints.clear()
                                fadeJob?.cancel()
                                fadeJob = sharedScope.launch {
                                    trailFadeAlpha.snapTo(1f)
                                    trailFadeAlpha.animateTo(0f, animationSpec = tween(durationMillis = 200))
                                    fadingTrailPoints.clear()
                                }
                            } else {
                                swipePoints.clear()
                            }
                            trackingActive = false
                        } else if (latestSwipeEnabled) {
                            // If a second finger touches down (multi-thumb rapid typing), abort swipe tracking cleanly
                            if (event.changes.count { it.pressed } > 1) {
                                swipePoints.clear()
                                trackingActive = false
                            } else {
                                val dist = hypot(
                                    (change.position.x - startPos.x).toDouble(),
                                    (change.position.y - startPos.y).toDouble()
                                ).toFloat()
                                if (!isSwiping && dist > swipeThreshold) {
                                    isSwiping = true
                                    fadeJob?.cancel()
                                    fadingTrailPoints.clear()
                                    sharedScope.launch { trailFadeAlpha.snapTo(1f) }
                                    swipePoints.clear()
                                    swipePoints.add(startPos)
                                    swipePoints.add(change.position)
                                } else if (isSwiping) {
                                    val lastPt = swipePoints.lastOrNull()
                                    if (lastPt == null || hypot(
                                            (change.position.x - lastPt.x).toDouble(),
                                            (change.position.y - lastPt.y).toDouble()
                                        ) > 4.0
                                    ) {
                                        swipePoints.add(change.position)
                                    }
                                }
                            }
                        }
                    }
                }
            }
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth().testTag("kb_key_rows")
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
                    if (rowIdx == 2 && !isUrduLayout) {
                        FastTapIconKey(
                            bgColor = when (shiftMode) {
                                ShiftMode.CAPS_LOCK -> accent.copy(alpha = 0.34f)
                                ShiftMode.ONCE -> accent.copy(alpha = 0.22f)
                                ShiftMode.OFF -> specialKeyBg
                            },
                            borderColor = if (shiftMode == ShiftMode.CAPS_LOCK) accent else null,
                            longPressDelayMs = longPressDelayMs,
                            sharedScope = sharedScope,
                            onPressDownFeedback = onPressDownFeedback,
                            onLongPress = onShiftLongPress,
                            modifier = Modifier
                                .weight(1.35f)
                                .height(keyRowHeight)
                                .testTag("kb_key_shift"),
                            onTap = onShiftTap
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardCapslock,
                                    contentDescription = when (shiftMode) {
                                        ShiftMode.OFF -> "Shift off"
                                        ShiftMode.ONCE -> "Shift on"
                                        ShiftMode.CAPS_LOCK -> "Caps lock active"
                                    },
                                    tint = when (shiftMode) {
                                        ShiftMode.CAPS_LOCK -> accent
                                        ShiftMode.ONCE -> keyText
                                        ShiftMode.OFF -> specialKeyText
                                    },
                                    modifier = Modifier.size(21.dp)
                                )
                                if (shiftMode == ShiftMode.CAPS_LOCK) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 1.dp)
                                            .size(width = 14.dp, height = 2.5.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                }
                            }
                        }
                    }

                    val splitIndex = rowKeys.size / 2
                    val letterHintColor = remember(keyText) { keyText.copy(alpha = 0.72f) }
                    rowKeys.forEachIndexed { colIdx, keyChar ->
                        if (layoutMode == KeyboardLayoutMode.SPLIT_THUMB && colIdx == splitIndex) {
                            Spacer(Modifier.weight(1.2f))
                        }
                        val displayLabel = if (shiftMode != ShiftMode.OFF) keyChar.uppercase() else keyChar
                        val lower = keyChar.lowercase()
                        val hint = if (showHintSymbols || rowIdx > 0) KEY_HINT_SYMBOLS[lower] else null
                        val variants = remember(lower) {
                            LONG_PRESS_VARIANTS[lower] ?: listOfNotNull(KEY_HINT_SYMBOLS[lower])
                        }
                        val tapAction = remember(keyChar) { { latestOnKeyTap(keyChar) } }
                        KeyboardKeyCap(
                            label = displayLabel,
                            hintLabel = hint,
                            variants = variants,
                            bgColor = keyBg,
                            textColor = keyText,
                            hintColor = letterHintColor,
                            accentColor = accent,
                            popupBgColor = popupBgColor,
                            showBorder = showBorders,
                            longPressDelayMs = longPressDelayMs,
                            sharedScope = sharedScope,
                            modifier = Modifier
                                .weight(1f)
                                .height(keyRowHeight)
                                .testTag("kb_key_letter_$lower"),
                            onPressDownFeedback = onPressDownFeedback,
                            onTap = tapAction,
                            onVariantSelected = onVariantSelected,
                            onLongPressFeedback = onLongPressFeedback
                        )
                    }

                    if (rowIdx == 1 && rowKeys.size <= 9) {
                        Spacer(Modifier.weight(0.45f))
                    }
                    if (rowIdx == 2) {
                        RepeatableBackspaceKey(
                            bgColor = specialKeyBg,
                            iconTint = specialKeyText,
                            longPressDelayMs = longPressDelayMs,
                            quickDeleteEnabled = quickDeleteEnabled,
                            sharedScope = sharedScope,
                            onPressDownFeedback = onBackspaceFeedback,
                            onSingleDelete = onBackspaceTap,
                            onWordDeleteRepeat = onBackspaceWordRepeat,
                            modifier = Modifier
                                .weight(1.35f)
                                .height(keyRowHeight)
                                .testTag("kb_key_backspace")
                        )
                    }
                }
            }
        }

        // Smooth Quadratic-Bezier Tapered Flow Swipe Trail with Fade-Out & Fingertip Glow
        val activeTrail = if (swipePoints.size >= 2) swipePoints else fadingTrailPoints
        val activeAlpha = if (swipePoints.size >= 2) 1f else trailFadeAlpha.value
        if (activeTrail.size >= 2 && activeAlpha > 0.01f) {
            val isLiveDrag = swipePoints.size >= 2
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .testTag("kb_swipe_trail_canvas")
            ) {
                trailPath.reset()
                trailPath.moveTo(activeTrail.first().x, activeTrail.first().y)
                for (i in 1 until activeTrail.size - 1) {
                    val p0 = activeTrail[i]
                    val p1 = activeTrail[i + 1]
                    trailPath.quadraticTo(p0.x, p0.y, (p0.x + p1.x) * 0.5f, (p0.y + p1.y) * 0.5f)
                }
                val lastPt = activeTrail.last()
                trailPath.lineTo(lastPt.x, lastPt.y)

                drawPath(
                    path = trailPath,
                    color = flowTrailColor.copy(alpha = 0.24f * activeAlpha),
                    style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                val n = activeTrail.size
                val startIndex = (n - 36).coerceAtLeast(1)
                val span = (n - startIndex).coerceAtLeast(1).toFloat()
                for (i in startIndex until n) {
                    val progress = ((i - startIndex + 1) / span).coerceIn(0f, 1f)
                    val segAlpha = (0.18f + 0.82f * progress) * activeAlpha
                    val segWidth = (2.2f + 5.2f * progress).dp.toPx()
                    drawLine(
                        color = flowTrailColor.copy(alpha = segAlpha),
                        start = activeTrail[i - 1],
                        end = activeTrail[i],
                        strokeWidth = segWidth,
                        cap = StrokeCap.Round
                    )
                }

                if (isLiveDrag) {
                    drawCircle(
                        color = flowTrailColor.copy(alpha = 0.32f),
                        radius = 11.dp.toPx(),
                        center = lastPt
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.9f),
                        radius = 4.dp.toPx(),
                        center = lastPt
                    )
                }
            }
        }
    }
}

@Composable
private fun SpecialSymbolsGrid(
    page: Int,
    keyRowHeight: Dp,
    longPressDelayMs: Int,
    sharedScope: CoroutineScope,
    keyBg: Color,
    specialKeyBg: Color,
    popupBgColor: Color,
    keyText: Color,
    specialKeyText: Color,
    accent: Color,
    showBorders: Boolean,
    onPressDownFeedback: () -> Unit,
    onKeyTap: (String) -> Unit,
    onLongPressFeedback: () -> Unit,
    onTogglePage: () -> Unit,
    onBackspaceTap: () -> Unit,
    onBackspaceWordRepeat: () -> Unit
) {
    val rows = if (page == 1) PRIMARY_SYMBOL_ROWS else EXTENDED_SYMBOL_ROWS
    val latestOnKeyTap by rememberUpdatedState(onKeyTap)

    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("kb_symbols_grid")
    ) {
        rows.forEachIndexed { idx, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                if (idx == 2) {
                    KeyboardKeyCap(
                        label = if (page == 1) "=\\<" else "?123",
                        hintLabel = null,
                        variants = emptyList(),
                        bgColor = specialKeyBg,
                        textColor = specialKeyText,
                        hintColor = Color.Transparent,
                        accentColor = accent,
                        popupBgColor = popupBgColor,
                        showBorder = showBorders,
                        longPressDelayMs = longPressDelayMs,
                        sharedScope = sharedScope,
                        showPressPreviewPopup = false,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(keyRowHeight)
                            .testTag("kb_key_symbol_page"),
                        onPressDownFeedback = onPressDownFeedback,
                        onTap = onTogglePage
                    )
                }
                val symbolHintColor = remember(keyText) { keyText.copy(alpha = 0.72f) }
                row.forEach { sym ->
                    val variants = remember(sym) {
                        SYMBOL_LONG_PRESS_VARIANTS[sym]
                            ?: NUMBER_ROW_VARIANTS[sym]
                            ?: emptyList()
                    }
                    val tapAction = remember(sym) { { latestOnKeyTap(sym) } }
                    KeyboardKeyCap(
                        label = sym,
                        hintLabel = if (variants.size > 1) variants[1] else null,
                        variants = variants,
                        bgColor = keyBg,
                        textColor = keyText,
                        hintColor = symbolHintColor,
                        accentColor = accent,
                        popupBgColor = popupBgColor,
                        showBorder = showBorders,
                        longPressDelayMs = longPressDelayMs,
                        sharedScope = sharedScope,
                        modifier = Modifier
                            .weight(1f)
                            .height(keyRowHeight)
                            .testTag("kb_sym_key_$sym"),
                        onPressDownFeedback = onPressDownFeedback,
                        onTap = tapAction,
                        onVariantSelected = onKeyTap,
                        onLongPressFeedback = onLongPressFeedback
                    )
                }
                if (idx == 2) {
                    RepeatableBackspaceKey(
                        bgColor = specialKeyBg,
                        iconTint = specialKeyText,
                        longPressDelayMs = longPressDelayMs,
                        sharedScope = sharedScope,
                        onPressDownFeedback = onPressDownFeedback,
                        onSingleDelete = onBackspaceTap,
                        onWordDeleteRepeat = onBackspaceWordRepeat,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(keyRowHeight)
                            .testTag("kb_key_backspace_sym")
                    )
                }
            }
        }
    }
}

/**
 * Instant-response utility key (Shift, Emoji, Enter, Arrows) without double-tap/ripple lag.
 */
@Composable
private fun FastTapIconKey(
    bgColor: Color,
    sharedScope: CoroutineScope,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    longPressDelayMs: Int = 300,
    onPressDownFeedback: () -> Unit = {},
    onLongPress: (() -> Unit)? = null,
    onTap: () -> Unit,
    content: @Composable () -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val latestPressFeedback by rememberUpdatedState(onPressDownFeedback)
    val latestDelay by rememberUpdatedState(longPressDelayMs)

    val keyShape = LocalKeycapShape.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = if (isPressed) 0.94f else 1f
                scaleY = if (isPressed) 0.94f else 1f
            }
            .background(if (isPressed) bgColor.copy(alpha = 0.78f) else bgColor, keyShape)
            .then(
                if (borderColor != null) {
                    Modifier.border(1.dp, borderColor.copy(alpha = 0.75f), keyShape)
                } else Modifier
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    latestPressFeedback()
                    var longPressed = false
                    val longJob = if (latestOnLongPress != null) {
                        sharedScope.launch {
                            delay(latestDelay.toLong().coerceIn(140L, 500L))
                            longPressed = true
                            latestOnLongPress?.invoke()
                        }
                    } else null
                    var liftedInside = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) {
                                liftedInside = change != null &&
                                    change.position.x in -12f..(size.width + 12f) &&
                                    change.position.y in -12f..(size.height + 12f)
                                break
                            }
                        }
                    } finally {
                        longJob?.cancel()
                        isPressed = false
                    }
                    if (!longPressed && liftedInside) {
                        latestOnTap()
                    }
                }
            }
    ) {
        content()
    }
}

/**
 * Backspace key supporting:
 * - Single tap -> deletes 1 character
 * - Long-press & hold -> smoothly deletes word-by-word repeatedly with haptic feedback
 * - Quick delete slide left -> deletes words as you slide left from Delete key
 */
@Composable
fun RepeatableBackspaceKey(
    bgColor: Color,
    iconTint: Color,
    longPressDelayMs: Int = 300,
    quickDeleteEnabled: Boolean = true,
    sharedScope: CoroutineScope? = null,
    onPressDownFeedback: () -> Unit = {},
    onSingleDelete: () -> Unit,
    onWordDeleteRepeat: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPressed by remember { mutableStateOf(false) }
    var isQuickSliding by remember { mutableStateOf(false) }
    val latestSingleDelete by rememberUpdatedState(onSingleDelete)
    val latestWordDelete by rememberUpdatedState(onWordDeleteRepeat)
    val latestPressFeedback by rememberUpdatedState(onPressDownFeedback)
    val latestDelay by rememberUpdatedState(longPressDelayMs)
    val latestQuickDelete by rememberUpdatedState(quickDeleteEnabled)
    val scope = sharedScope ?: rememberCoroutineScope()

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = if (isPressed) 0.93f else 1f
                scaleY = if (isPressed) 0.93f else 1f
            }
            .background(
                when {
                    isQuickSliding -> Color(0xFFEF4444).copy(alpha = 0.28f)
                    isPressed -> bgColor.copy(alpha = 0.76f)
                    else -> bgColor
                },
                LocalKeycapShape.current
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startX = down.position.x
                    isPressed = true
                    latestPressFeedback()
                    var longPressTriggered = false
                    var quickSlideUsed = false
                    var slideWordSteps = 0

                    val repeatJob = scope.launch {
                        delay(latestDelay.toLong().coerceIn(140L, 500L))
                        if (!quickSlideUsed) {
                            longPressTriggered = true
                            while (true) {
                                latestWordDelete()
                                delay(125L)
                            }
                        }
                    }
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                            if (latestQuickDelete && !longPressTriggered) {
                                val dxLeft = startX - change.position.x
                                if (dxLeft > 28f) {
                                    quickSlideUsed = true
                                    isQuickSliding = true
                                    repeatJob.cancel()
                                    val targetSteps = ((dxLeft - 20f) / 34f).toInt().coerceAtLeast(1)
                                    while (slideWordSteps < targetSteps) {
                                        latestWordDelete()
                                        slideWordSteps++
                                    }
                                }
                            }
                        }
                    } finally {
                        repeatJob.cancel()
                        isPressed = false
                        isQuickSliding = false
                    }
                    if (!longPressTriggered && !quickSlideUsed) {
                        latestSingleDelete()
                    }
                }
            }
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Backspace,
            contentDescription = "Backspace (Hold to delete word by word)",
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Zero-latency keycap with:
 * - Instant touch-down haptic/audio feedback
 * - GPU graphicsLayer press response without relayout or clip-layer overhead
 * - Key-anchored long-press symbol/accent popup right above THIS key
 * - 2D slide-to-select while finger is held -> commits symbol on release
 */
@Composable
private fun KeyboardKeyCap(
    label: String,
    hintLabel: String?,
    variants: List<String>,
    bgColor: Color,
    textColor: Color,
    hintColor: Color,
    accentColor: Color,
    popupBgColor: Color,
    showBorder: Boolean,
    longPressDelayMs: Int = 300,
    sharedScope: CoroutineScope? = null,
    showPressPreviewPopup: Boolean = true,
    defaultVariantIndex: Int = 0,
    topCenterIcon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onPressDownFeedback: () -> Unit = {},
    onTap: () -> Unit,
    onVariantSelected: (String) -> Unit = {},
    onLongPressAction: (() -> Unit)? = null,
    onLongPressFeedback: () -> Unit = {}
) {
    var isPressed by remember { mutableStateOf(false) }
    var showVariantsPopup by remember { mutableStateOf(false) }
    var selectedVariantIdx by remember { mutableIntStateOf(defaultVariantIndex) }
    var keySize by remember { mutableStateOf(IntSize(48, 48)) }

    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnVariantSelected by rememberUpdatedState(onVariantSelected)
    val latestOnLongPressAction by rememberUpdatedState(onLongPressAction)
    val latestOnFeedback by rememberUpdatedState(onLongPressFeedback)
    val latestPressFeedback by rememberUpdatedState(onPressDownFeedback)
    val latestVariants by rememberUpdatedState(variants)
    val latestDefaultVariantIdx by rememberUpdatedState(defaultVariantIndex)
    val latestDelay by rememberUpdatedState(longPressDelayMs)
    val scope = sharedScope ?: rememberCoroutineScope()
    val density = LocalDensity.current

    val keycapShape = LocalKeycapShape.current
    Box(
        modifier = modifier
            .onSizeChanged { keySize = it }
            .graphicsLayer {
                val s = if (isPressed) 0.94f else 1f
                scaleX = s
                scaleY = s
            }
            .background(if (isPressed) accentColor.copy(alpha = 0.28f) else bgColor, keycapShape)
            .then(
                if (showBorder) {
                    Modifier.border(
                        width = if (isPressed) 1.dp else 0.6.dp,
                        color = if (isPressed) accentColor.copy(alpha = 0.7f) else textColor.copy(alpha = 0.14f),
                        shape = keycapShape
                    )
                } else Modifier
            )
            .pointerInput(Unit) {
                val swipeAbortSlop = viewConfiguration.touchSlop * 2.0f
                val cellWidthPx = with(density) { 36.dp.toPx() }
                val cellHeightPx = with(density) { 40.dp.toPx() }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    isPressed = true
                    latestPressFeedback()
                    showVariantsPopup = false
                    selectedVariantIdx = latestDefaultVariantIdx.coerceIn(0, (latestVariants.size - 1).coerceAtLeast(0))
                    var abortedBySwipe = false
                    var longActionTriggered = false

                    val longPressJob = if (latestVariants.isNotEmpty() || latestOnLongPressAction != null) {
                        scope.launch {
                            delay(latestDelay.toLong().coerceIn(40L, 500L))
                            if (!abortedBySwipe) {
                                latestOnFeedback()
                                if (latestVariants.isNotEmpty()) {
                                    selectedVariantIdx = latestDefaultVariantIdx.coerceIn(0, (latestVariants.size - 1).coerceAtLeast(0))
                                    showVariantsPopup = true
                                } else {
                                    longActionTriggered = true
                                    latestOnLongPressAction?.invoke()
                                }
                            }
                        }
                    } else null

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) {
                                break
                            }
                            if (!showVariantsPopup) {
                                val dist = hypot(
                                    (change.position.x - downPos.x).toDouble(),
                                    (change.position.y - downPos.y).toDouble()
                                ).toFloat()
                                if (dist > swipeAbortSlop) {
                                    abortedBySwipe = true
                                    longPressJob?.cancel()
                                    isPressed = false
                                }
                            } else {
                                // Smooth 2D slide selection across multi-row symbol grid (relative to default index on 1-row popup)
                                val dx = change.position.x - downPos.x
                                val dy = change.position.y - downPos.y
                                val total = latestVariants.size
                                val maxIdx = (total - 1).coerceAtLeast(0)
                                val rowCount = ((total + 3) / 4).coerceAtLeast(1)
                                if (rowCount == 1) {
                                    val baseIdx = latestDefaultVariantIdx.coerceIn(0, maxIdx)
                                    selectedVariantIdx = (baseIdx + (dx / cellWidthPx).roundToInt()).coerceIn(0, maxIdx)
                                } else {
                                    val col = (dx / cellWidthPx).roundToInt().coerceIn(0, 3)
                                    val upRow = ((-dy) / cellHeightPx).roundToInt().coerceIn(0, rowCount - 1)
                                    selectedVariantIdx = (upRow * 4 + col).coerceIn(0, maxIdx)
                                }
                            }
                        }
                    } finally {
                        longPressJob?.cancel()
                    }

                    if (showVariantsPopup) {
                        val chosen = latestVariants.getOrNull(selectedVariantIdx) ?: latestVariants.firstOrNull()
                        showVariantsPopup = false
                        isPressed = false
                        if (chosen != null) {
                            latestOnVariantSelected(chosen)
                        }
                    } else {
                        isPressed = false
                        if (!abortedBySwipe && !longActionTriggered) {
                            latestOnTap()
                        }
                    }
                }
            }
    ) {
        val compactKey = keySize.height in 1..115
        val hasTopHint = topCenterIcon != null || !hintLabel.isNullOrBlank()
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 1.dp, vertical = 1.dp)
        ) {
            if (topCenterIcon != null) {
                Icon(
                    imageVector = topCenterIcon,
                    contentDescription = "Hold for voice input",
                    tint = hintColor,
                    modifier = Modifier.size(if (compactKey) 10.dp else 12.dp)
                )
            } else if (!hintLabel.isNullOrBlank()) {
                Text(
                    text = hintLabel,
                    color = hintColor,
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(
                        fontSize = if (compactKey) 9.5.sp else 11.sp,
                        lineHeight = if (compactKey) 10.sp else 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    )
                )
            }
            if (hasTopHint) {
                Spacer(Modifier.height(if (compactKey) 0.5.dp else 1.dp))
            }
            Text(
                text = label,
                color = textColor,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(
                    fontSize = when {
                        label.length > 1 && compactKey -> 11.5.sp
                        label.length > 1 -> 13.sp
                        hasTopHint && compactKey -> 15.sp
                        hasTopHint -> 17.5.sp
                        compactKey -> 16.sp
                        else -> 18.5.sp
                    },
                    lineHeight = when {
                        label.length > 1 && compactKey -> 13.sp
                        label.length > 1 -> 15.sp
                        compactKey -> 17.sp
                        else -> 20.sp
                    },
                    fontWeight = if (label.length > 1) FontWeight.SemiBold else FontWeight.Normal,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                )
            )
        }

        // Note: Single-tap feedback uses zero-latency in-key highlight (above) instead of creating
        // a heavy Android PopupWindow per tap, preventing frame drops during fast typing.
        // Key-anchored multi-row long-press symbol variants popup right above THIS key
        if (showVariantsPopup && variants.isNotEmpty()) {
            val chunkedRows = remember(variants) {
                variants.withIndex().toList().chunked(4).reversed()
            }
            val rowCount = chunkedRows.size
            val rowHeightPx = with(density) { 42.dp.roundToPx() }
            val verticalExtraPx = with(density) { 18.dp.roundToPx() }
            val yOffset = -(keySize.height + (rowHeightPx * rowCount) + verticalExtraPx)
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, yOffset),
                properties = PopupProperties(focusable = false, clippingEnabled = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = popupBgColor,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .testTag("kb_key_variants_popup")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        chunkedRows.forEach { rowItems ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                rowItems.forEach { (idx, variant) ->
                                    val selected = idx == selectedVariantIdx
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(width = 34.dp, height = 38.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) accentColor else bgColor)
                                    ) {
                                        Text(
                                            text = variant,
                                            color = if (selected) Color.White else textColor,
                                            fontSize = if (variant.length > 1) 15.sp else 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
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
}
