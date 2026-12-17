package com.example.keyboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.ComposeFormat
import com.example.ai.RewriteTone
import com.example.ai.TextEnhancement
import com.example.keyboard.model.KeyboardThemeSpec

@Composable
fun CopilotPopupMenu(
    theme: KeyboardThemeSpec,
    currentEditorText: String,
    initialMode: Int, // 0 = Rewrite & Tone, 1 = Compose, 2 = Ask
    aiOutput: String,
    isLoading: Boolean,
    errorMessage: String?,
    onRewriteTone: (String, RewriteTone) -> Unit,
    onEnhanceText: (String, TextEnhancement) -> Unit,
    onComposeDraft: (String, RewriteTone, ComposeFormat) -> Unit,
    onAskCopilot: (String) -> Unit,
    onReplaceEditorText: (String) -> Unit,
    onInsertOutput: (String) -> Unit,
    onCopyOutput: (String) -> Unit,
    onClose: () -> Unit,
    multiToneOutputs: Map<RewriteTone, String> = emptyMap(),
    multiToneLoading: Boolean = false,
    onRewriteAllTones: (String) -> Unit = {},
    onLocalSpellFix: ((String) -> String?)? = null,
    onSwitchToFreeTranslator: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var mode by remember(initialMode) { mutableIntStateOf(initialMode.coerceIn(0, 2)) }
    var customSourceOverride by remember { mutableStateOf<String?>(null) }
    val effectiveSourceText = customSourceOverride ?: currentEditorText

    var selectedTone by remember { mutableStateOf(RewriteTone.PROFESSIONAL) }
    var selectedEnhancement by remember { mutableStateOf<TextEnhancement?>(null) }
    var selectedFormat by remember { mutableStateOf(ComposeFormat.MESSAGE) }
    var showMultiToneCompare by remember { mutableStateOf(false) }
    var promptInput by remember { mutableStateOf("") }
    var lastAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var localHint by remember { mutableStateOf<String?>(null) }
    var localOfflineResult by remember { mutableStateOf<String?>(null) }
    val effectiveOutput = localOfflineResult ?: aiOutput

    val popupShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 12.dp, bottomEnd = 12.dp)

    Surface(
        shape = popupShape,
        shadowElevation = 10.dp,
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .border(1.dp, theme.accent.copy(alpha = 0.45f), popupShape)
            .clip(popupShape)
            .background(
                Brush.verticalGradient(
                    listOf(theme.bgStart.copy(alpha = 0.99f), theme.barBg.copy(alpha = 0.99f))
                )
            )
            .testTag("kb_copilot_popup_menu")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            // Popup Header: Copilot badge + mode tabs + close
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.accent.copy(alpha = 0.16f))
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Copilot",
                        color = theme.accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.width(6.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    listOf("Rewrite", "Compose", "Search / Ask").forEachIndexed { idx, label ->
                        val active = mode == idx
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) theme.accent else theme.specialKeyBg)
                                .clickable {
                                    mode = idx
                                    localHint = null
                                    localOfflineResult = null
                                    showMultiToneCompare = false
                                }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                .testTag("kb_copilot_popup_tab_$idx")
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color.White else theme.keyText.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(30.dp)
                        .testTag("kb_copilot_popup_close")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Copilot popup",
                        tint = theme.keyText.copy(alpha = 0.72f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            when (mode) {
                0 -> {
                    // Compact source text bar (auto-mirrors editor text; editable inline)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.keyBg)
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (effectiveSourceText.isEmpty()) {
                                Text(
                                    text = "Type below or paste text here to rewrite / enhance...",
                                    color = theme.keyText.copy(alpha = 0.48f),
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = effectiveSourceText,
                                onValueChange = {
                                    customSourceOverride = it
                                    localHint = null
                                },
                                singleLine = true,
                                textStyle = TextStyle(color = theme.keyText, fontSize = 12.sp),
                                cursorBrush = SolidColor(theme.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("kb_copilot_popup_source_input")
                            )
                        }
                        if (customSourceOverride != null && customSourceOverride != currentEditorText) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Sync text from editor",
                                tint = theme.accent,
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .size(16.dp)
                                    .clickable { customSourceOverride = null }
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // Row A: Text Enhancement pills
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = "Enhance text",
                            tint = theme.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Enhance:",
                            color = theme.keyText.copy(alpha = 0.72f),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextEnhancement.entries.forEach { enhancement ->
                            val selected = selectedEnhancement == enhancement
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) theme.accent else theme.specialKeyBg)
                                    .clickable {
                                        val src = effectiveSourceText.trim()
                                        if (src.isEmpty()) {
                                            localHint = "Enter or type some text first."
                                        } else {
                                            localHint = null
                                            localOfflineResult = null
                                            showMultiToneCompare = false
                                            selectedEnhancement = enhancement
                                            val run = {
                                                localOfflineResult = null
                                                onEnhanceText(src, enhancement)
                                            }
                                            lastAction = run
                                            run()
                                        }
                                    }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                                    .testTag("kb_copilot_enhance_${enhancement.name}")
                            ) {
                                Text(
                                    text = enhancement.label,
                                    color = if (selected) Color.White else theme.keyText,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(5.dp))

                    // Row B: Tone Adjustment pills + Compare All Tones
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = "Tone:",
                            color = theme.keyText.copy(alpha = 0.72f),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        RewriteTone.entries.forEach { tone ->
                            val selected = !showMultiToneCompare && selectedEnhancement == null && selectedTone == tone
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) theme.accent else theme.keyBg)
                                    .clickable {
                                        val src = effectiveSourceText.trim()
                                        if (src.isEmpty()) {
                                            localHint = "Enter or type some text first."
                                        } else {
                                            localHint = null
                                            localOfflineResult = null
                                            showMultiToneCompare = false
                                            selectedEnhancement = null
                                            selectedTone = tone
                                            val run = {
                                                localOfflineResult = null
                                                onRewriteTone(src, tone)
                                            }
                                            lastAction = run
                                            run()
                                        }
                                    }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                                    .testTag("kb_copilot_tone_${tone.name}")
                            ) {
                                Text(
                                    text = tone.label,
                                    color = if (selected) Color.White else theme.keyText,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (showMultiToneCompare) theme.accent else theme.specialKeyBg)
                                .border(0.8.dp, theme.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .clickable {
                                    val src = effectiveSourceText.trim()
                                    if (src.isEmpty()) {
                                        localHint = "Enter or type some text first."
                                    } else {
                                        localHint = null
                                        localOfflineResult = null
                                        selectedEnhancement = null
                                        showMultiToneCompare = true
                                        val run = {
                                            localOfflineResult = null
                                            onRewriteAllTones(src)
                                        }
                                        lastAction = run
                                        run()
                                    }
                                }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                .testTag("kb_copilot_compare_tones")
                        ) {
                            Text(
                                text = "Compare Tones",
                                color = if (showMultiToneCompare) Color.White else theme.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }

                1 -> {
                    // Compose mode: prompt + format + tone
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.keyBg)
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (promptInput.isEmpty()) {
                                Text(
                                    text = "Describe what Copilot should compose...",
                                    color = theme.keyText.copy(alpha = 0.48f),
                                    fontSize = 12.sp
                                )
                            }
                            BasicTextField(
                                value = promptInput,
                                onValueChange = {
                                    promptInput = it
                                    localHint = null
                                },
                                singleLine = true,
                                textStyle = TextStyle(color = theme.keyText, fontSize = 12.sp),
                                cursorBrush = SolidColor(theme.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("kb_copilot_popup_compose_input")
                            )
                        }
                        IconButton(
                            onClick = {
                                val topic = promptInput.trim().ifEmpty { effectiveSourceText.trim() }
                                if (topic.isEmpty()) {
                                    localHint = "Enter a topic or note to compose."
                                } else {
                                    localHint = null
                                    localOfflineResult = null
                                    val run = {
                                        localOfflineResult = null
                                        onComposeDraft(topic, selectedTone, selectedFormat)
                                    }
                                    lastAction = run
                                    run()
                                }
                            },
                            modifier = Modifier
                                .size(30.dp)
                                .testTag("kb_copilot_popup_compose_send")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Compose draft",
                                tint = theme.accent,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(5.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        ComposeFormat.entries.forEach { fmt ->
                            val active = selectedFormat == fmt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) theme.accent else theme.specialKeyBg)
                                    .clickable { selectedFormat = fmt }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("kb_copilot_format_${fmt.name}")
                            ) {
                                Text(
                                    text = fmt.label,
                                    color = if (active) Color.White else theme.keyText,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        RewriteTone.entries.forEach { tone ->
                            val active = selectedTone == tone
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) theme.accent.copy(alpha = 0.25f) else theme.keyBg)
                                    .clickable { selectedTone = tone }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = tone.label,
                                    color = if (active) theme.accent else theme.keyText,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                else -> {
                    // Ask mode: quick Copilot Q&A
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.keyBg)
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (promptInput.isEmpty()) {
                                Text(
                                    text = "Ask Copilot anything...",
                                    color = theme.keyText.copy(alpha = 0.48f),
                                    fontSize = 12.sp
                                )
                            }
                            BasicTextField(
                                value = promptInput,
                                onValueChange = {
                                    promptInput = it
                                    localHint = null
                                },
                                singleLine = true,
                                textStyle = TextStyle(color = theme.keyText, fontSize = 12.sp),
                                cursorBrush = SolidColor(theme.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("kb_copilot_popup_ask_input")
                            )
                        }
                        IconButton(
                            onClick = {
                                val q = promptInput.trim()
                                if (q.isEmpty()) {
                                    localHint = "Type a question for Copilot."
                                } else {
                                    localHint = null
                                    localOfflineResult = null
                                    val run = {
                                        localOfflineResult = null
                                        onAskCopilot(q)
                                    }
                                    lastAction = run
                                    run()
                                }
                            },
                            modifier = Modifier
                                .size(30.dp)
                                .testTag("kb_copilot_popup_ask_send")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Ask Copilot",
                                tint = theme.accent,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            if (!localHint.isNullOrBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = localHint.orEmpty(),
                    color = theme.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // Multi-Tone Side-by-Side Comparison Cards OR Single Streaming Preview
            if (showMultiToneCompare && mode == 0 && (multiToneLoading || multiToneOutputs.isNotEmpty() || !errorMessage.isNullOrBlank())) {
                Spacer(Modifier.height(6.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 172.dp)
                        .verticalScroll(rememberScrollState())
                        .clip(RoundedCornerShape(12.dp))
                        .background(theme.specialKeyBg)
                        .padding(8.dp)
                        .testTag("kb_copilot_compare_tones_list")
                ) {
                    if (multiToneLoading && multiToneOutputs.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = theme.accent
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Comparing all tones...",
                                color = theme.keyText,
                                fontSize = 11.5.sp
                            )
                        }
                    } else if (!errorMessage.isNullOrBlank() && multiToneOutputs.isEmpty()) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = Color(0xFFFCA5A5),
                            fontSize = 11.sp
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            if (lastAction != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.accent)
                                        .clickable { lastAction?.invoke() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("kb_copilot_compare_retry")
                                ) {
                                    Text("Retry", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (onLocalSpellFix != null && effectiveSourceText.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.keyBg)
                                        .border(0.8.dp, theme.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                        .clickable {
                                            val fixed = onLocalSpellFix(effectiveSourceText)
                                            if (!fixed.isNullOrBlank()) {
                                                showMultiToneCompare = false
                                                localOfflineResult = fixed
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("kb_copilot_free_spellcheck")
                                ) {
                                    Text("Free Offline Spellcheck", color = theme.accent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (onSwitchToFreeTranslator != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.keyBg)
                                        .border(0.8.dp, theme.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                        .clickable { onSwitchToFreeTranslator() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("kb_copilot_free_translate")
                                ) {
                                    Text("Free Google Translate", color = theme.accent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    } else {
                        RewriteTone.entries.forEach { tone ->
                            val rewritten = multiToneOutputs[tone]
                            if (!rewritten.isNullOrBlank()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(theme.keyBg)
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = tone.label,
                                            color = theme.accent,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "Copy",
                                            color = theme.keyText.copy(alpha = 0.78f),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { onCopyOutput(rewritten) }
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Replace",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(theme.accent)
                                                .clickable { onReplaceEditorText(rewritten) }
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                                .testTag("kb_copilot_compare_replace_${tone.name}")
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = rewritten,
                                        color = theme.keyText,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (isLoading || !errorMessage.isNullOrBlank() || effectiveOutput.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(theme.specialKeyBg)
                        .padding(8.dp)
                ) {
                    when {
                        isLoading && effectiveOutput.isBlank() -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = theme.accent
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Copilot is writing...",
                                    color = theme.keyText,
                                    fontSize = 11.5.sp
                                )
                            }
                        }

                        !errorMessage.isNullOrBlank() && effectiveOutput.isBlank() -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = errorMessage.orEmpty(),
                                        color = Color(0xFFFCA5A5),
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (lastAction != null) {
                                        Spacer(Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(theme.accent)
                                                .clickable { lastAction?.invoke() }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                                .testTag("kb_copilot_popup_retry")
                                        ) {
                                            Text("Retry", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                if ((onLocalSpellFix != null && effectiveSourceText.isNotBlank()) || onSwitchToFreeTranslator != null) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState())
                                    ) {
                                        if (onLocalSpellFix != null && effectiveSourceText.isNotBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(theme.keyBg)
                                                    .border(0.8.dp, theme.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        val fixed = onLocalSpellFix(effectiveSourceText)
                                                        if (!fixed.isNullOrBlank()) {
                                                            localOfflineResult = fixed
                                                        }
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                                    .testTag("kb_copilot_free_spellcheck")
                                            ) {
                                                Text("Free Offline Spellcheck", color = theme.accent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                        if (onSwitchToFreeTranslator != null) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(theme.keyBg)
                                                    .border(0.8.dp, theme.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                                    .clickable { onSwitchToFreeTranslator() }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                                    .testTag("kb_copilot_free_translate")
                                            ) {
                                                Text("Free Google Translate", color = theme.accent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        effectiveOutput.isNotBlank() -> {
                            val showProofreadDiff = mode == 0 &&
                                (selectedEnhancement == TextEnhancement.FIX_GRAMMAR || localOfflineResult != null) &&
                                effectiveSourceText.isNotBlank()
                            if (showProofreadDiff) {
                                Text(
                                    text = if (localOfflineResult != null) "Offline Spellcheck (Free)" else "Grammar & spelling check (meaning preserved)",
                                    color = Color(0xFF34D399),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .padding(bottom = 3.dp)
                                        .testTag("kb_copilot_grammar_badge")
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (showProofreadDiff) {
                                    Text(
                                        text = remember(effectiveSourceText, effectiveOutput) {
                                            buildProofreadDiffAnnotatedString(effectiveSourceText, effectiveOutput)
                                        },
                                        color = theme.keyText,
                                        fontSize = 12.sp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 24.dp, max = 84.dp)
                                            .verticalScroll(rememberScrollState())
                                            .testTag("kb_copilot_popup_output")
                                    )
                                } else {
                                    Text(
                                        text = effectiveOutput,
                                        color = theme.keyText,
                                        fontSize = 12.sp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 24.dp, max = 84.dp)
                                            .verticalScroll(rememberScrollState())
                                            .testTag("kb_copilot_popup_output")
                                    )
                                }
                                if (isLoading) {
                                    Spacer(Modifier.width(6.dp))
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        strokeWidth = 1.8.dp,
                                        color = theme.accent
                                    )
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (lastAction != null) {
                                    IconButton(
                                        onClick = { lastAction?.invoke() },
                                        modifier = Modifier.size(28.dp).testTag("kb_copilot_popup_regen")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Regenerate",
                                            tint = theme.keyText.copy(alpha = 0.75f),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onCopyOutput(effectiveOutput) },
                                    modifier = Modifier.size(28.dp).testTag("kb_copilot_popup_copy")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy result",
                                        tint = theme.keyText.copy(alpha = 0.8f),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Button(
                                    onClick = { onInsertOutput(effectiveOutput) },
                                    colors = ButtonDefaults.buttonColors(containerColor = theme.keyBg),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp).testTag("kb_copilot_popup_insert")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = theme.accent, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Insert", color = theme.keyText, fontSize = 10.5.sp)
                                }
                                Button(
                                    onClick = { onReplaceEditorText(effectiveOutput) },
                                    colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp).testTag("kb_copilot_popup_replace")
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Replace", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildProofreadDiffAnnotatedString(original: String, corrected: String): AnnotatedString {
    val origTokens = original.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val corrParts = corrected.split(Regex("(?<=\\s)|(?=\\s)"))
    val corrWordTokens = corrParts.filter { it.isNotBlank() }
    val n = origTokens.size
    val m = corrWordTokens.size
    val dp = Array(n + 1) { IntArray(m + 1) }
    for (i in n - 1 downTo 0) {
        for (j in m - 1 downTo 0) {
            dp[i][j] = if (origTokens[i] == corrWordTokens[j]) {
                1 + dp[i + 1][j + 1]
            } else {
                maxOf(dp[i + 1][j], dp[i][j + 1])
            }
        }
    }
    val matchedCorrIndices = HashSet<Int>()
    var i = 0
    var j = 0
    while (i < n && j < m) {
        when {
            origTokens[i] == corrWordTokens[j] -> {
                matchedCorrIndices.add(j)
                i++
                j++
            }
            dp[i + 1][j] >= dp[i][j + 1] -> i++
            else -> j++
        }
    }
    var tokenIdx = 0
    return buildAnnotatedString {
        for (part in corrParts) {
            if (part.isBlank()) {
                append(part)
            } else {
                if (tokenIdx !in matchedCorrIndices) {
                    withStyle(
                        SpanStyle(
                            color = Color(0xFF34D399),
                            fontWeight = FontWeight.Bold,
                            background = Color(0xFF34D399).copy(alpha = 0.14f)
                        )
                    ) {
                        append(part)
                    }
                } else {
                    append(part)
                }
                tokenIdx++
            }
        }
    }
}
