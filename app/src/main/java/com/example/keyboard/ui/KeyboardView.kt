package com.example.keyboard.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardCapslock
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.prefs.KeyboardLayoutMode
import com.example.keyboard.model.KeyboardThemeCatalog
import com.example.keyboard.model.KeyboardThemeSpec
import kotlin.math.abs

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

/**
 * Subtle secondary symbol hint displayed in the corner of QWERTY keys and inserted on long-press.
 */
private val KEY_HINT_SYMBOLS: Map<String, String> = mapOf(
    "q" to "1", "w" to "2", "e" to "3", "r" to "4", "t" to "5",
    "y" to "6", "u" to "7", "i" to "8", "o" to "9", "p" to "0",
    "a" to "@", "s" to "#", "d" to "$", "f" to "%", "g" to "&",
    "h" to "-", "j" to "+", "k" to "(", "l" to ")",
    "z" to "*", "x" to "\"", "c" to "'", "v" to ":", "b" to ";",
    "n" to "!", "m" to "?"
)

private val LONG_PRESS_VARIANTS: Map<String, List<String>> = mapOf(
    "q" to listOf("1", "%"),
    "w" to listOf("2", "~"),
    "e" to listOf("3", "é", "è", "ê", "ë", "€"),
    "r" to listOf("4", "®"),
    "t" to listOf("5", "™", "þ"),
    "y" to listOf("6", "ý", "ÿ", "¥"),
    "u" to listOf("7", "ú", "ù", "û", "ü"),
    "i" to listOf("8", "í", "ì", "î", "ï"),
    "o" to listOf("9", "ó", "ò", "ô", "ö", "ø", "œ"),
    "p" to listOf("0", "π"),
    "a" to listOf("@", "á", "à", "â", "ä", "ã", "å", "æ"),
    "s" to listOf("#", "ß", "ś", "š", "$"),
    "d" to listOf("$", "ð"),
    "f" to listOf("%"),
    "g" to listOf("&"),
    "h" to listOf("-", "_"),
    "j" to listOf("+", "="),
    "k" to listOf("(", "["),
    "l" to listOf(")", "]", "£"),
    "z" to listOf("*", "ž", "ź", "ż"),
    "x" to listOf("\"", "×"),
    "c" to listOf("'", "ç", "ć", "č", "©"),
    "v" to listOf(":", "✓"),
    "b" to listOf(";"),
    "n" to listOf("!", "ñ", "ń"),
    "m" to listOf("?", "µ"),
    "." to listOf(".", ",", "?", "!", "…", ":", ";", "/"),
    "," to listOf(",", ";", "'", "\"")
)

/**
 * Core [KeyboardView] composable implementing the standard QWERTY layout, optional number row,
 * shift/caps-lock, backspace, long-press special symbol variants, two pages of special symbols
 * (?123 and =\<), bottom utility row (comma, emoji, language-swipeable spacebar, period, enter),
 * optional cursor arrow row, and Flow swipe gesture overlay.
 */
@Composable
fun KeyboardView(
    modifier: Modifier = Modifier,
    letterRows: List<List<String>> = STANDARD_QWERTY_ROWS,
    theme: KeyboardThemeSpec = KeyboardThemeCatalog.getById("swiftkey_cobalt"),
    keyBg: Color = theme.keyBg,
    specialKeyBg: Color = theme.specialKeyBg,
    keyRowHeight: Dp = 44.dp,
    layoutMode: KeyboardLayoutMode = KeyboardLayoutMode.STANDARD,
    showNumberRow: Boolean = true,
    showArrowKeys: Boolean = false,
    showKeyBorders: Boolean = true,
    swipeEnabled: Boolean = true,
    activeLanguageLabel: String = "English (US)",
    showLanguageIconOnSpace: Boolean = false,
    shiftMode: ShiftMode = ShiftMode.ONCE,
    onShiftModeChange: (ShiftMode) -> Unit = {},
    onKeyText: (String) -> Unit = {},
    onBackspace: () -> Unit = {},
    onEnter: () -> Unit = {},
    onSpace: () -> Unit = {},
    onOpenEmojiPanel: () -> Unit = {},
    onCycleLanguage: () -> Unit = {},
    onArrowKey: (Int) -> Unit = {},
    onSwipePathFinished: (List<Offset>) -> Unit = {},
    onPopupKeyChanged: (String?) -> Unit = {},
    onFeedback: () -> Unit = {}
) {
    var symbolPage by remember { mutableIntStateOf(0) } // 0 = QWERTY letters, 1 = ?123, 2 = =\<
    var activeVariantChoices by remember { mutableStateOf<List<String>>(emptyList()) }

    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp)
    ) {
        // Long-press special character & accent picker bar
        AnimatedVisibility(visible = activeVariantChoices.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = theme.barBg,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    activeVariantChoices.forEach { variant ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(keyBg)
                                .clickable {
                                    onFeedback()
                                    onKeyText(variant)
                                    activeVariantChoices = emptyList()
                                }
                        ) {
                            Text(
                                text = variant,
                                color = theme.keyText,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    IconButton(
                        onClick = { activeVariantChoices = emptyList() },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close alternates",
                            tint = theme.specialKeyText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Dedicated Number Row
        if (showNumberRow && symbolPage == 0) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").forEach { num ->
                    KeyboardKeyCap(
                        label = num,
                        hintLabel = null,
                        bgColor = keyBg,
                        textColor = theme.keyText,
                        hintColor = theme.keyText.copy(alpha = 0.45f),
                        showBorder = showKeyBorders,
                        modifier = Modifier
                            .weight(1f)
                            .height((keyRowHeight.value * 0.84f).dp)
                            .testTag("kb_key_$num"),
                        onTap = {
                            activeVariantChoices = emptyList()
                            onFeedback()
                            onKeyText(num)
                        }
                    )
                }
            }
        }

        if (symbolPage == 0) {
            QwertyRowsWithSwipeOverlay(
                letterRows = letterRows,
                shiftMode = shiftMode,
                layoutMode = layoutMode,
                swipeEnabled = swipeEnabled,
                keyRowHeight = keyRowHeight,
                keyBg = keyBg,
                specialKeyBg = specialKeyBg,
                keyText = theme.keyText,
                specialKeyText = theme.specialKeyText,
                accent = theme.accent,
                flowTrailColor = theme.flowTrail,
                showBorders = showKeyBorders,
                showHintSymbols = !showNumberRow,
                onKeyTap = { ch ->
                    activeVariantChoices = emptyList()
                    onFeedback()
                    val committed = if (shiftMode != ShiftMode.OFF) ch.uppercase() else ch
                    onKeyText(committed)
                    if (shiftMode == ShiftMode.ONCE) {
                        onShiftModeChange(ShiftMode.OFF)
                    }
                },
                onKeyLongPress = { ch ->
                    val variants = LONG_PRESS_VARIANTS[ch.lowercase()]
                    if (!variants.isNullOrEmpty()) {
                        onFeedback()
                        activeVariantChoices = variants
                    } else {
                        KEY_HINT_SYMBOLS[ch.lowercase()]?.let { sym ->
                            onFeedback()
                            onKeyText(sym)
                        }
                    }
                },
                onShiftTap = {
                    activeVariantChoices = emptyList()
                    onFeedback()
                    onShiftModeChange(
                        when (shiftMode) {
                            ShiftMode.OFF -> ShiftMode.ONCE
                            ShiftMode.ONCE -> ShiftMode.CAPS_LOCK
                            ShiftMode.CAPS_LOCK -> ShiftMode.OFF
                        }
                    )
                },
                onBackspaceTap = {
                    activeVariantChoices = emptyList()
                    onFeedback()
                    onBackspace()
                },
                onPopupChanged = onPopupKeyChanged,
                onSwipeFinished = { points ->
                    activeVariantChoices = emptyList()
                    onFeedback()
                    onSwipePathFinished(points)
                }
            )
        } else {
            SpecialSymbolsGrid(
                page = symbolPage,
                keyRowHeight = keyRowHeight,
                keyBg = keyBg,
                specialKeyBg = specialKeyBg,
                keyText = theme.keyText,
                specialKeyText = theme.specialKeyText,
                showBorders = showKeyBorders,
                onKeyTap = { sym ->
                    activeVariantChoices = emptyList()
                    onFeedback()
                    onKeyText(sym)
                },
                onTogglePage = {
                    activeVariantChoices = emptyList()
                    onFeedback()
                    symbolPage = if (symbolPage == 1) 2 else 1
                },
                onBackspaceTap = {
                    activeVariantChoices = emptyList()
                    onFeedback()
                    onBackspace()
                }
            )
        }

        // Bottom Row: ?123/ABC | , | Emoji | Spacebar (Swipe for Language) | . | Enter
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            KeyboardKeyCap(
                label = if (symbolPage == 0) "?123" else "ABC",
                hintLabel = null,
                bgColor = specialKeyBg,
                textColor = theme.specialKeyText,
                hintColor = Color.Transparent,
                showBorder = showKeyBorders,
                modifier = Modifier
                    .weight(1.35f)
                    .height(keyRowHeight)
                    .testTag("kb_key_symbols"),
                onTap = {
                    activeVariantChoices = emptyList()
                    onFeedback()
                    symbolPage = if (symbolPage == 0) 1 else 0
                }
            )

            KeyboardKeyCap(
                label = ",",
                hintLabel = null,
                bgColor = specialKeyBg,
                textColor = theme.keyText,
                hintColor = Color.Transparent,
                showBorder = showKeyBorders,
                modifier = Modifier
                    .weight(0.9f)
                    .height(keyRowHeight)
                    .testTag("kb_key_comma"),
                onTap = {
                    activeVariantChoices = emptyList()
                    onFeedback()
                    onKeyText(",")
                },
                onLongPress = {
                    onFeedback()
                    activeVariantChoices = LONG_PRESS_VARIANTS[","] ?: listOf(",", ";")
                }
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(0.95f)
                    .height(keyRowHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .background(specialKeyBg)
                    .clickable {
                        activeVariantChoices = emptyList()
                        onFeedback()
                        onOpenEmojiPanel()
                    }
                    .testTag("kb_key_emoji")
            ) {
                Icon(
                    imageVector = Icons.Default.EmojiEmotions,
                    contentDescription = "Emoji panel",
                    tint = theme.specialKeyText,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Spacebar with active language label & horizontal swipe-to-switch-language
            var spaceDragAccumulated by remember { mutableFloatStateOf(0f) }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(3.8f)
                    .height(keyRowHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .background(keyBg)
                    .then(
                        if (showKeyBorders) {
                            Modifier.border(
                                0.6.dp,
                                theme.keyText.copy(alpha = 0.14f),
                                RoundedCornerShape(8.dp)
                            )
                        } else Modifier
                    )
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                activeVariantChoices = emptyList()
                                onFeedback()
                                onSpace()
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
                                if (abs(spaceDragAccumulated) > 36f) {
                                    onFeedback()
                                    onCycleLanguage()
                                }
                            }
                        )
                    }
                    .testTag("kb_key_space")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                        color = theme.keyText.copy(alpha = 0.72f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            KeyboardKeyCap(
                label = ".",
                hintLabel = "…",
                bgColor = specialKeyBg,
                textColor = theme.keyText,
                hintColor = theme.keyText.copy(alpha = 0.4f),
                showBorder = showKeyBorders,
                modifier = Modifier
                    .weight(0.9f)
                    .height(keyRowHeight)
                    .testTag("kb_key_period"),
                onTap = {
                    activeVariantChoices = emptyList()
                    onFeedback()
                    onKeyText(".")
                },
                onLongPress = {
                    onFeedback()
                    activeVariantChoices = LONG_PRESS_VARIANTS["."] ?: listOf(".", "?", "!")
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
                        activeVariantChoices = emptyList()
                        onFeedback()
                        onEnter()
                    }
                    .testTag("kb_key_enter")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardReturn,
                    contentDescription = "Enter",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        // Optional Cursor Arrow Keys Row
        if (showArrowKeys) {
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
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(specialKeyBg)
                            .clickable {
                                onFeedback()
                                onArrowKey(dir)
                            }
                            .testTag("kb_arrow_$dir")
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

@Composable
private fun QwertyRowsWithSwipeOverlay(
    letterRows: List<List<String>>,
    shiftMode: ShiftMode,
    layoutMode: KeyboardLayoutMode,
    swipeEnabled: Boolean,
    keyRowHeight: Dp,
    keyBg: Color,
    specialKeyBg: Color,
    keyText: Color,
    specialKeyText: Color,
    accent: Color,
    flowTrailColor: Color,
    showBorders: Boolean,
    showHintSymbols: Boolean,
    onKeyTap: (String) -> Unit,
    onKeyLongPress: (String) -> Unit,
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
                        val hint = if (showHintSymbols || rowIdx > 0) KEY_HINT_SYMBOLS[keyChar.lowercase()] else null
                        KeyboardKeyCap(
                            label = displayLabel,
                            hintLabel = hint,
                            bgColor = keyBg,
                            textColor = keyText,
                            hintColor = keyText.copy(alpha = 0.42f),
                            showBorder = showBorders,
                            modifier = Modifier
                                .weight(1f)
                                .height(keyRowHeight),
                            onTap = {
                                onPopupChanged(displayLabel)
                                onKeyTap(keyChar)
                                onPopupChanged(null)
                            },
                            onLongPress = { onKeyLongPress(keyChar) }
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
private fun SpecialSymbolsGrid(
    page: Int,
    keyRowHeight: Dp,
    keyBg: Color,
    specialKeyBg: Color,
    keyText: Color,
    specialKeyText: Color,
    showBorders: Boolean,
    onKeyTap: (String) -> Unit,
    onTogglePage: () -> Unit,
    onBackspaceTap: () -> Unit
) {
    val rows = if (page == 1) PRIMARY_SYMBOL_ROWS else EXTENDED_SYMBOL_ROWS

    Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
        rows.forEachIndexed { idx, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                if (idx == 2) {
                    KeyboardKeyCap(
                        label = if (page == 1) "=\\<" else "?123",
                        hintLabel = null,
                        bgColor = specialKeyBg,
                        textColor = specialKeyText,
                        hintColor = Color.Transparent,
                        showBorder = showBorders,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(keyRowHeight)
                            .testTag("kb_key_symbol_page"),
                        onTap = onTogglePage
                    )
                }
                row.forEach { sym ->
                    KeyboardKeyCap(
                        label = sym,
                        hintLabel = null,
                        bgColor = keyBg,
                        textColor = keyText,
                        hintColor = Color.Transparent,
                        showBorder = showBorders,
                        modifier = Modifier
                            .weight(1f)
                            .height(keyRowHeight),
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
                            .testTag("kb_key_backspace_sym")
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeyboardKeyCap(
    label: String,
    hintLabel: String?,
    bgColor: Color,
    textColor: Color,
    hintColor: Color,
    showBorder: Boolean,
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .then(
                if (showBorder) {
                    Modifier.border(0.6.dp, textColor.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                } else Modifier
            )
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress
            )
    ) {
        if (!hintLabel.isNullOrBlank()) {
            Text(
                text = hintLabel,
                color = hintColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 4.dp)
            )
        }
        Text(
            text = label,
            color = textColor,
            fontSize = if (label.length > 1) 13.sp else 18.sp,
            fontWeight = if (label.length > 1) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}
