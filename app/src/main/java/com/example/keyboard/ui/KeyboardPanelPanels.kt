package com.example.keyboard.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.RewriteTone
import com.example.data.local.ClipboardItemEntity
import com.example.data.prefs.KeyRowPreset
import com.example.data.prefs.KeyboardLayoutMode
import com.example.data.prefs.KeyboardPreferences
import com.example.keyboard.model.EmojiAndGifCatalog
import com.example.keyboard.model.EmojiCategory
import com.example.keyboard.model.KeyboardThemeSpec
import com.example.keyboard.model.ReactionGifSticker

enum class KeyboardInlinePanel {
    NONE,
    EMOJI_GIF,
    CLIPBOARD,
    COPILOT_INLINE,
    TRANSLATOR,
    TEXT_EDIT,
    MORE_TOOLS,
    RESIZE_LAYOUT
}

@Composable
fun EmojiGifStickerPanel(
    theme: KeyboardThemeSpec,
    topLearnedEmojis: List<String>,
    longPressDelayMs: Int = 300,
    onEmojiTap: (String) -> Unit,
    onStickerTap: (ReactionGifSticker) -> Unit,
    onKaomojiTap: (String) -> Unit,
    onBackspace: () -> Unit,
    onBackspaceWord: () -> Unit = onBackspace,
    onClose: () -> Unit
) {
    var tab by remember { mutableStateOf(0) } // 0 = Emoji, 1 = GIFs/Stickers, 2 = Kaomoji
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<EmojiCategory?>(null) }

    val filteredEmojis = remember(query, selectedCategory) {
        val searched = EmojiAndGifCatalog.searchEmojis(query)
        if (selectedCategory != null && query.isBlank()) {
            searched.filter { it.category == selectedCategory }
        } else searched
    }
    val filteredStickers = remember(query) { EmojiAndGifCatalog.searchStickers(query) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(252.dp)
            .background(theme.bgStart.copy(alpha = 0.96f))
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("kb_emoji_drawer")
    ) {
        // Header: Back, Search, Mode Switch
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(40.dp).testTag("kb_emoji_close")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to keys", tint = theme.keyText)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(theme.keyBg)
                    .padding(horizontal = 12.dp)
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = theme.specialKeyText, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = if (tab == 1) "Search GIFs & stickers..." else "Search emojis...",
                            color = theme.keyText.copy(alpha = 0.5f),
                            fontSize = 13.sp
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = theme.keyText, fontSize = 13.sp),
                        cursorBrush = SolidColor(theme.accent),
                        modifier = Modifier.fillMaxWidth().testTag("kb_emoji_search_input")
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear search",
                        tint = theme.keyText.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp).clickable { query = "" }
                    )
                }
            }

            Spacer(Modifier.width(6.dp))
            RepeatableBackspaceKey(
                bgColor = theme.specialKeyBg,
                iconTint = theme.specialKeyText,
                longPressDelayMs = longPressDelayMs,
                onSingleDelete = onBackspace,
                onWordDeleteRepeat = onBackspaceWord,
                modifier = Modifier.size(40.dp).testTag("kb_emoji_backspace")
            )
        }

        // Tabs: Emoji | GIFs & Stickers | Kaomoji
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            listOf("Emoji", "GIFs & Stickers", "Kaomoji").forEachIndexed { idx, label ->
                val active = tab == idx
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(if (active) theme.accent else theme.specialKeyBg)
                        .clickable { tab = idx }
                        .testTag("kb_rich_tab_$idx")
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.White else theme.keyText,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        when (tab) {
            0 -> {
                if (topLearnedEmojis.isNotEmpty() && query.isBlank()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                    ) {
                        item {
                            Text(
                                "Adaptive:",
                                color = theme.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 6.dp, end = 4.dp)
                            )
                        }
                        items(topLearnedEmojis.take(10)) { emoji ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(theme.keyBg)
                                    .clickable { onEmojiTap(emoji) }
                            ) {
                                Text(emoji, fontSize = 18.sp)
                            }
                        }
                    }
                }
                // Category strip
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selectedCategory == null) theme.accent.copy(alpha = 0.25f) else Color.Transparent)
                            .clickable { selectedCategory = null }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text("All", fontSize = 11.sp, color = theme.keyText, fontWeight = FontWeight.Medium)
                    }
                    EmojiCategory.entries.forEach { cat ->
                        val selected = selectedCategory == cat
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) theme.accent.copy(alpha = 0.28f) else Color.Transparent)
                                .clickable { selectedCategory = cat }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("${cat.iconEmoji} ${cat.label}", fontSize = 11.sp, color = theme.keyText)
                        }
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 42.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(2.dp)
                ) {
                    items(filteredEmojis, key = { it.emoji }) { entry ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onEmojiTap(entry.emoji) }
                        ) {
                            Text(entry.emoji, fontSize = 23.sp)
                        }
                    }
                }
            }

            1 -> {
                val pulseTransition = rememberInfiniteTransition(label = "gifPulse")
                val pulseScale by pulseTransition.animateFloat(
                    initialValue = 0.96f,
                    targetValue = 1.07f,
                    animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
                    label = "gifScale"
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    items(filteredStickers, key = { it.id }) { sticker ->
                        Box(
                            modifier = Modifier
                                .height(80.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(listOf(sticker.startColor, sticker.endColor)))
                                .clickable { onStickerTap(sticker) }
                                .padding(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Text(
                                    text = sticker.emojiHero,
                                    fontSize = 30.sp,
                                    modifier = Modifier.scale(pulseScale)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = sticker.captionText,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${sticker.secondaryEmojis} • GIF",
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    items(EmojiAndGifCatalog.kaomojiList) { (kaomoji, label) ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .height(58.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(theme.keyBg)
                                .clickable { onKaomojiTap(kaomoji) }
                                .padding(6.dp)
                        ) {
                            Text(kaomoji, color = theme.keyText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(label, color = theme.specialKeyText, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ClipboardInlinePanel(
    theme: KeyboardThemeSpec,
    items: List<ClipboardItemEntity>,
    onPasteItem: (String) -> Unit,
    onTogglePin: (ClipboardItemEntity) -> Unit,
    onDeleteItem: (ClipboardItemEntity) -> Unit,
    onClearUnpinned: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(248.dp)
            .background(theme.bgStart.copy(alpha = 0.96f))
            .padding(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = theme.keyText)
            }
            Icon(Icons.Default.ContentPaste, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Clipboard", color = theme.keyText, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = onClearUnpinned, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.DeleteSweep, contentDescription = "Clear unpinned", tint = theme.specialKeyText)
            }
        }

        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Your copied snippets and pinned clips appear here.",
                    color = theme.keyText.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                items(items, key = { it.id }) { clip ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(theme.keyBg)
                            .clickable { onPasteItem(clip.text) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = clip.text,
                                color = theme.keyText,
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (clip.isPinned) {
                                Text("PINNED • CLOUD SAVED", color = theme.accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        IconButton(onClick = { onTogglePin(clip) }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Default.PushPin,
                                contentDescription = "Pin",
                                tint = if (clip.isPinned) theme.accent else theme.keyText.copy(alpha = 0.45f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = { onDeleteItem(clip) }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete",
                                tint = theme.keyText.copy(alpha = 0.5f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CopilotInlinePanel(
    theme: KeyboardThemeSpec,
    currentEditorText: String,
    initialMode: Int,
    aiOutput: String,
    isLoading: Boolean,
    errorMessage: String?,
    onAskCopilot: (String) -> Unit,
    onRewriteTone: (String, RewriteTone) -> Unit,
    onComposeDraft: (String, RewriteTone) -> Unit,
    onInsertOutput: (String) -> Unit,
    onReplaceEditorText: (String) -> Unit,
    onClose: () -> Unit
) {
    var mode by remember(initialMode) { mutableStateOf(initialMode) } // 0=Ask, 1=Tone, 2=Compose
    var promptInput by remember { mutableStateOf("") }
    var selectedTone by remember { mutableStateOf(RewriteTone.PROFESSIONAL) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(265.dp)
            .background(theme.bgStart.copy(alpha = 0.97f))
            .padding(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onClose, modifier = Modifier.size(38.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = theme.keyText)
            }
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copilot AI", color = theme.keyText, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))

            listOf("Ask", "Tone", "Compose").forEachIndexed { idx, label ->
                val active = mode == idx
                Box(
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) theme.accent else theme.specialKeyBg)
                        .clickable { mode = idx }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("kb_copilot_mode_$idx")
                ) {
                    Text(label, color = if (active) Color.White else theme.keyText, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        if (mode == 1) {
            // Tone picker for current editor text
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                RewriteTone.entries.forEach { tone ->
                    val selected = selectedTone == tone
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) theme.accent else theme.keyBg)
                            .clickable {
                                selectedTone = tone
                                if (currentEditorText.isNotBlank()) {
                                    onRewriteTone(currentEditorText, tone)
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(tone.label, color = if (selected) Color.White else theme.keyText, fontSize = 11.5.sp)
                    }
                }
            }
            if (currentEditorText.isBlank()) {
                Text(
                    "Type a sentence first, then tap any tone above to rewrite it instantly.",
                    color = theme.keyText.copy(alpha = 0.65f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        } else {
            // Ask or Compose input bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.keyBg)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (promptInput.isEmpty()) {
                        Text(
                            text = if (mode == 0) "Ask Copilot anything..." else "Describe what to compose...",
                            color = theme.keyText.copy(alpha = 0.5f),
                            fontSize = 13.sp
                        )
                    }
                    BasicTextField(
                        value = promptInput,
                        onValueChange = { promptInput = it },
                        singleLine = true,
                        textStyle = TextStyle(color = theme.keyText, fontSize = 13.sp),
                        cursorBrush = SolidColor(theme.accent),
                        modifier = Modifier.fillMaxWidth().testTag("kb_copilot_prompt_input")
                    )
                }
                IconButton(
                    onClick = {
                        if (promptInput.isNotBlank()) {
                            if (mode == 0) onAskCopilot(promptInput)
                            else onComposeDraft(promptInput, selectedTone)
                        }
                    },
                    modifier = Modifier.size(34.dp).testTag("kb_copilot_send")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = theme.accent)
                }
            }
            if (mode == 2) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp)
                ) {
                    RewriteTone.entries.take(4).forEach { tone ->
                        val selected = selectedTone == tone
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) theme.accent.copy(alpha = 0.25f) else theme.specialKeyBg)
                                .clickable { selectedTone = tone }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(tone.label, color = theme.keyText, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(theme.specialKeyBg)
                .padding(10.dp)
        ) {
            when {
                isLoading && aiOutput.isBlank() -> {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.Center)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = theme.accent)
                        Spacer(Modifier.width(8.dp))
                        Text("Copilot is thinking...", color = theme.keyText, fontSize = 12.5.sp)
                    }
                }
                !errorMessage.isNullOrBlank() -> {
                    Text(errorMessage, color = Color(0xFFFCA5A5), fontSize = 12.sp)
                }
                aiOutput.isNotBlank() -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = aiOutput,
                            color = theme.keyText,
                            fontSize = 12.5.sp,
                            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
                        )
                        Row(
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        ) {
                            if (mode == 1) {
                                Button(
                                    onClick = { onReplaceEditorText(aiOutput) },
                                    colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Replace Text", fontSize = 11.sp)
                                }
                            } else {
                                Button(
                                    onClick = { onInsertOutput(aiOutput) },
                                    colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Insert", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
                else -> {
                    Text(
                        "Powered by Gemini AI. Ask a question, change your tone, or draft a message right from your keyboard.",
                        color = theme.keyText.copy(alpha = 0.55f),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ResizeAndLayoutInlinePanel(
    theme: KeyboardThemeSpec,
    prefs: KeyboardPreferences,
    onHeightChange: (Float) -> Unit,
    onWidthChange: (Float) -> Unit = {},
    onResetResize: () -> Unit = {},
    onOpenInteractiveResize: () -> Unit = {},
    onLayoutChange: (KeyboardLayoutMode) -> Unit,
    onKeyRowPresetChange: (KeyRowPreset) -> Unit,
    onToggleArrows: () -> Unit,
    onToggleNumberRow: () -> Unit,
    onToggleQuickEmojiStrip: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(276.dp)
            .background(theme.bgStart.copy(alpha = 0.97f))
            .verticalScroll(rememberScrollState())
            .padding(10.dp)
            .testTag("kb_resize_layout_panel")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onClose, modifier = Modifier.size(38.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = theme.keyText)
            }
            Icon(Icons.Default.Height, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Key Rows, Size & Modes", color = theme.keyText, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, modifier = Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.accent)
                    .clickable(onClick = onOpenInteractiveResize)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("kb_launch_interactive_resize")
            ) {
                Icon(Icons.Default.OpenWith, contentDescription = "Drag to resize", tint = Color.White, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Select size", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "Height: ${(prefs.heightScale * 100).toInt()}% • Width: ${(prefs.keyboardWidthScale * 100).toInt()}%",
                color = theme.keyText,
                fontSize = 12.sp
            )
            Text(
                "Reset",
                color = theme.accent,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onResetResize)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        Slider(
            value = prefs.heightScale,
            onValueChange = onHeightChange,
            valueRange = 0.78f..1.35f,
            colors = SliderDefaults.colors(thumbColor = theme.accent, activeTrackColor = theme.accent)
        )
        Slider(
            value = prefs.keyboardWidthScale,
            onValueChange = onWidthChange,
            valueRange = 0.72f..1.0f,
            colors = SliderDefaults.colors(thumbColor = theme.accent, activeTrackColor = theme.accent)
        )

        Text("Key Row Arrangement", color = theme.keyText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            KeyRowPreset.entries.forEach { preset ->
                val selected = prefs.keyRowPreset == preset
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) theme.accent else theme.keyBg)
                        .clickable { onKeyRowPresetChange(preset) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("kb_key_layout_chip_${preset.name}")
                ) {
                    Text(preset.label, color = if (selected) Color.White else theme.keyText, fontSize = 11.5.sp)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("Layout Mode", color = theme.keyText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            KeyboardLayoutMode.entries.forEach { mode ->
                val selected = prefs.layoutMode == mode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) theme.accent else theme.keyBg)
                        .clickable { onLayoutChange(mode) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(mode.label, color = if (selected) Color.White else theme.keyText, fontSize = 11.5.sp)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            FilterChip(
                selected = prefs.showNumberRow,
                onClick = onToggleNumberRow,
                label = { Text("Number Row", fontSize = 11.5.sp) }
            )
            FilterChip(
                selected = prefs.showQuickEmojiStrip,
                onClick = onToggleQuickEmojiStrip,
                label = { Text("Emoji Strip", fontSize = 11.5.sp) }
            )
            FilterChip(
                selected = prefs.showArrowKeys,
                onClick = onToggleArrows,
                label = { Text("Arrow Keys", fontSize = 11.5.sp) }
            )
        }
    }
}

private data class GridToolItem(
    val id: String,
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val isActive: Boolean = false
)

@Composable
fun MoreToolsInlinePanel(
    theme: KeyboardThemeSpec,
    prefs: KeyboardPreferences,
    accountLabel: String = "Account",
    onAction: (String) -> Unit,
    onReorderItems: () -> Unit,
    onClose: () -> Unit
) {
    val shortAccount = remember(accountLabel) {
        if (accountLabel.length > 12) accountLabel.take(10) + "…" else accountLabel
    }
    val tools = listOf(
        GridToolItem("account", shortAccount, Icons.Default.PersonOutline),
        GridToolItem("translate", "Translate", Icons.Default.Translate),
        GridToolItem("gif", "GIF", Icons.Default.GifBox),
        GridToolItem("edit", "Edit", Icons.Default.Edit),
        GridToolItem("emoji", "Stickers", Icons.Default.StickyNote2),
        GridToolItem("settings", "Settings", Icons.Default.Settings),
        GridToolItem("languages", "Languages", Icons.Default.Language),
        GridToolItem("modes", "Layouts", Icons.Default.Keyboard),
        GridToolItem("incognito", "Incognito", Icons.Default.VisibilityOff, isActive = prefs.incognitoMode),
        GridToolItem("resize", "Resize", Icons.Default.OpenWith),
        GridToolItem("theme", "Themes", Icons.Default.Palette),
        GridToolItem("copilot", "Copilot AI", Icons.Default.AutoAwesome)
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .height(254.dp)
            .background(theme.bgStart.copy(alpha = 0.98f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("kb_more_tools_grid")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(34.dp).testTag("kb_more_tools_close")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = theme.keyText)
            }
            Spacer(Modifier.weight(1f))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, theme.keyText.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                    .clickable(onClick = onReorderItems)
                    .padding(horizontal = 22.dp, vertical = 6.dp)
                    .testTag("kb_reorder_items_btn")
            ) {
                Text(
                    text = "Reorder items",
                    color = theme.keyText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(34.dp))
        }

        Spacer(Modifier.height(6.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            items(tools, key = { it.id }) { tool ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .height(62.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (tool.isActive) theme.accent.copy(alpha = 0.22f)
                            else theme.keyBg.copy(alpha = 0.42f)
                        )
                        .clickable { onAction(tool.id) }
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("kb_grid_tool_${tool.id}")
                ) {
                    Icon(
                        imageVector = tool.icon,
                        contentDescription = tool.title,
                        tint = if (tool.isActive) theme.accent else theme.keyText.copy(alpha = 0.86f),
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tool.title,
                        color = if (tool.isActive) theme.accent else theme.keyText,
                        fontSize = 11.sp,
                        fontWeight = if (tool.isActive) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
