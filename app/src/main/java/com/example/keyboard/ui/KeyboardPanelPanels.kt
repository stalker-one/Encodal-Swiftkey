package com.example.keyboard.ui

import android.content.Intent
import android.net.Uri

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SentimentSatisfied
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import coil.compose.AsyncImage
import com.example.data.local.SavedAiCreationEntity
import androidx.compose.ui.layout.ContentScale
import java.io.File
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.RewriteTone
import com.example.data.local.ClipboardItemEntity
import com.example.data.prefs.KeyRowPreset
import com.example.data.prefs.KeyboardLayoutMode
import com.example.data.prefs.KeyboardPreferences
import com.example.keyboard.emoji.EmojiKitchenEngine
import com.example.keyboard.emoji.EmojiMixStyle
import com.example.keyboard.model.EmojiAndGifCatalog
import com.example.keyboard.model.EmojiCategory
import com.example.keyboard.model.FancyFontCatalog
import com.example.keyboard.model.FancyFontCategory
import com.example.keyboard.model.KeyboardThemeSpec
import com.example.keyboard.model.ReactionGifSticker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class KeyboardInlinePanel {
    NONE,
    EMOJI_GIF,
    CLIPBOARD,
    COPILOT_INLINE,
    TRANSLATOR,
    TEXT_EDIT,
    MORE_TOOLS,
    RESIZE_LAYOUT,
    FONTS
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmojiGifStickerPanel(
    theme: KeyboardThemeSpec,
    topLearnedEmojis: List<String>,
    longPressDelayMs: Int = 300,
    initialTab: Int = 0, // 0=Emoji, 1=GIF, 2=Stickers, 3=Kaomoji, 4=Clipboard, 5=AI creations, 6=Kitchen
    clipboardItems: List<ClipboardItemEntity> = emptyList(),
    clipboardSingleColumn: Boolean = false,
    aiCreations: List<SavedAiCreationEntity> = emptyList(),
    panelHeight: Dp = 292.dp,
    onEmojiTap: (String) -> Unit,
    onStickerTap: (ReactionGifSticker) -> Unit,
    onKaomojiTap: (String) -> Unit,
    onSendKitchenSticker: (File, String) -> Unit = { _, _ -> },
    onPasteClipboard: (String) -> Unit = { onKaomojiTap(it) },
    onToggleClipboardPin: (ClipboardItemEntity) -> Unit = {},
    onDeleteClipboard: (ClipboardItemEntity) -> Unit = {},
    onAddCustomClip: (String) -> Unit = {},
    onOpenClipboardSettings: () -> Unit = {},
    onApplyAiCreationTheme: (SavedAiCreationEntity) -> Unit = {},
    onShareAiCreation: (SavedAiCreationEntity) -> Unit = {},
    onInsertAiCreation: (SavedAiCreationEntity) -> Unit = {},
    onOpenAiStudio: () -> Unit = {},
    onBackspace: () -> Unit,
    onBackspaceWord: () -> Unit = onBackspace,
    onClose: () -> Unit
) {
    var tab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var query by remember { mutableStateOf("") }
    var showAddClipRow by remember { mutableStateOf(false) }
    var newClipText by remember { mutableStateOf("") }
    var skinToneChoices by remember { mutableStateOf<List<String>>(emptyList()) }
    val coroutineScope = rememberCoroutineScope()

    // 10 swipeable emoji pages: 0=Recent (default), 1..9=EmojiCategory.entries
    val emojiPageCount = 1 + EmojiCategory.entries.size
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { emojiPageCount })

    val filteredEmojis = remember(query) { EmojiAndGifCatalog.searchEmojis(query) }
    val filteredStickers = remember(query) { EmojiAndGifCatalog.searchStickers(query) }
    val filteredClips = remember(clipboardItems, query) {
        val q = query.trim()
        if (q.isEmpty()) clipboardItems
        else clipboardItems.filter { it.text.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(panelHeight)
            .background(theme.bgStart.copy(alpha = 0.98f))
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag("kb_emoji_drawer")
    ) {
        // Row 1: Top Header Matching Screenshot (< | Emoji | GIF | Stickers | Kaomoji | Clipboard | [AI creations])
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(36.dp).testTag("kb_emoji_close")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to keys", tint = theme.keyText, modifier = Modifier.size(20.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
            ) {
                val topTabs = listOf(
                    Triple(0, "Emoji", Icons.Default.EmojiEmotions),
                    Triple(6, "Kitchen", Icons.Default.AutoFixHigh),
                    Triple(1, "GIF", Icons.Default.GifBox),
                    Triple(2, "Stickers", Icons.AutoMirrored.Filled.StickyNote2),
                    Triple(3, "Kaomoji", Icons.Default.SentimentSatisfied),
                    Triple(4, "Clips", Icons.Default.ContentPaste)
                )
                topTabs.forEach { (idx, label, icon) ->
                    val active = tab == idx
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { tab = idx; query = "" }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                            .testTag("kb_rich_tab_$idx")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (active) theme.accent else theme.keyText.copy(alpha = 0.72f),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = label,
                                color = if (active) theme.accent else theme.keyText.copy(alpha = 0.78f),
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .width(if (active) 36.dp else 0.dp)
                                .height(2.dp)
                                .background(if (active) theme.accent else Color.Transparent)
                        )
                    }
                }
            }

            Spacer(Modifier.width(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (tab == 5) theme.accent else Color.Transparent)
                    .border(
                        width = 1.dp,
                        color = if (tab == 5) theme.accent else theme.keyText.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clickable { tab = 5 }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("kb_rich_tab_ai_creations")
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "Create",
                    tint = if (tab == 5) Color.White else theme.accent,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "Create",
                    color = if (tab == 5) Color.White else theme.accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        // Row 2: Search pill + circular right arrow button (hidden on Create & Kitchen mixer tabs)
        if (tab != 0 && tab != 5 && tab != 6) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp, horizontal = 2.dp)
            ) {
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
                                text = when (tab) {
                                    1, 2 -> "Search GIFs & stickers"
                                    3 -> "Search kaomoji"
                                    4 -> "Search clips"
                                    else -> "Search emojis"
                                },
                                color = theme.keyText.copy(alpha = 0.55f),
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

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (query.isNotBlank()) theme.accent else theme.keyText.copy(alpha = 0.35f))
                        .clickable {
                            if (tab == 0 && filteredEmojis.isNotEmpty()) {
                                onEmojiTap(filteredEmojis.first().emoji)
                            } else if ((tab == 1 || tab == 2) && filteredStickers.isNotEmpty()) {
                                // Search action inserts the first sticker's emoji into the text field.
                                onEmojiTap(filteredStickers.first().emojiHero)
                            } else if (tab == 4 && filteredClips.isNotEmpty()) {
                                onPasteClipboard(filteredClips.first().text)
                            }
                        }
                        .testTag("kb_emoji_search_go")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Insert top match",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        // Main Body
        when (tab) {
            0 -> {
                if (skinToneChoices.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(theme.keyBg)
                            .border(1.dp, theme.accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("kb_emoji_skin_tone_bar")
                    ) {
                        skinToneChoices.forEach { variant ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        onEmojiTap(variant)
                                        skinToneChoices = emptyList()
                                    }
                            ) {
                                Text(variant, fontSize = 22.sp)
                            }
                        }
                        IconButton(
                            onClick = { skinToneChoices = emptyList() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close skin tone picker",
                                tint = theme.keyText.copy(alpha = 0.7f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
                if (query.isNotBlank()) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(8),
                        modifier = Modifier.weight(1f).fillMaxWidth().testTag("kb_emoji_search_grid"),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(
                            items = filteredEmojis,
                            key = { it.emoji },
                            contentType = { "emoji" }
                        ) { entry ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .combinedClickable(
                                        onClick = { onEmojiTap(entry.emoji) },
                                        onLongClick = {
                                            val variants = EmojiAndGifCatalog.skinToneVariantsFor(entry.emoji)
                                            if (variants.isNotEmpty()) skinToneChoices = variants
                                        }
                                    )
                            ) {
                                Text(entry.emoji, fontSize = 24.sp)
                            }
                        }
                    }
                } else {
                    val activePage = pagerState.currentPage
                    val activePageTitle = if (activePage == 0) "Recent & Frequent" else EmojiCategory.entries[activePage - 1].label
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = activePageTitle,
                            color = theme.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("kb_emoji_page_label")
                        )
                        Text(
                            text = "Swipe • Hold for tones • ${EmojiAndGifCatalog.emojis.size}+",
                            color = theme.keyText.copy(alpha = 0.5f),
                            fontSize = 10.sp
                        )
                    }

                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        flingBehavior = PagerDefaults.flingBehavior(
                            state = pagerState,
                            snapPositionalThreshold = 0.3f
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("kb_emoji_pager")
                    ) { page ->
                        val pageEmojis = remember(page, topLearnedEmojis) {
                            if (page == 0) {
                                val recentSet = (topLearnedEmojis + listOf("😂", "❤️", "👍", "🔥", "😍", "🙏", "🎉", "✨", "😎", "😊", "🥳", "🤣", "🫶", "💯", "😭", "🫡"))
                                    .distinct()
                                recentSet.mapNotNull { em ->
                                    EmojiAndGifCatalog.emojis.firstOrNull { it.emoji == em }
                                }.ifEmpty { EmojiAndGifCatalog.emojis.take(24) }
                            } else {
                                val category = EmojiCategory.entries[page - 1]
                                EmojiAndGifCatalog.emojis.filter { it.category == category }
                            }
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(8),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            items(
                                items = pageEmojis,
                                key = { "${page}_${it.emoji}" },
                                contentType = { "emoji" }
                            ) { entry ->
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .combinedClickable(
                                            onClick = { onEmojiTap(entry.emoji) },
                                            onLongClick = {
                                                val variants = EmojiAndGifCatalog.skinToneVariantsFor(entry.emoji)
                                                if (variants.isNotEmpty()) skinToneChoices = variants
                                            }
                                        )
                                ) {
                                    Text(entry.emoji, fontSize = 24.sp)
                                }
                            }
                        }
                    }
                }

                // Bottom Category Bar synced bidirectionally with HorizontalPager
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .background(theme.barBg)
                        .padding(horizontal = 2.dp)
                        .testTag("kb_emoji_bottom_bar")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onClose)
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("kb_emoji_abc_btn")
                    ) {
                        Text("abc", color = theme.keyText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }

                    val catSlots = listOf(
                        Triple(0, Icons.Default.AccessTime, "Recent"),
                        Triple(1, Icons.Default.SentimentSatisfied, "Smileys"),
                        Triple(2, Icons.Default.PersonOutline, "People"),
                        Triple(3, Icons.Default.Favorite, "Hearts"),
                        Triple(4, Icons.Default.Pets, "Nature"),
                        Triple(5, Icons.Default.LocalCafe, "Food"),
                        Triple(6, Icons.Default.DirectionsCar, "Travel"),
                        Triple(7, Icons.Default.EmojiEvents, "Celebrate"),
                        Triple(8, Icons.Default.Lightbulb, "Objects"),
                        Triple(9, Icons.Default.Flag, "Symbols & Flags")
                    )

                    catSlots.forEach { (pageIdx, icon, desc) ->
                        val active = query.isBlank() && pagerState.currentPage == pageIdx
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    query = ""
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(pageIdx)
                                    }
                                }
                                .padding(vertical = 3.dp)
                                .testTag("kb_emoji_cat_$pageIdx")
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = desc,
                                tint = if (active) theme.accent else theme.keyText.copy(alpha = 0.72f),
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .width(16.dp)
                                    .height(2.dp)
                                    .background(if (active) theme.accent else Color.Transparent)
                            )
                        }
                    }

                    RepeatableBackspaceKey(
                        bgColor = Color.Transparent,
                        iconTint = theme.keyText,
                        longPressDelayMs = longPressDelayMs,
                        onSingleDelete = onBackspace,
                        onWordDeleteRepeat = onBackspaceWord,
                        modifier = Modifier.size(34.dp).testTag("kb_emoji_backspace")
                    )
                }
            }

            1, 2 -> {
                val itemsToShow = remember(filteredStickers, tab) {
                    if (tab == 1) filteredStickers else filteredStickers.reversed()
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    items(
                        items = itemsToShow,
                        key = { it.id },
                        contentType = { "gif_sticker" }
                    ) { sticker ->
                        Box(
                            modifier = Modifier
                                .height(78.dp)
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
                                    fontSize = 28.sp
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
                                        text = "${sticker.secondaryEmojis} • ${if (tab == 1) "GIF" else "STICKER"}",
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    items(
                        items = EmojiAndGifCatalog.kaomojiList,
                        key = { it.first },
                        contentType = { "kaomoji" }
                    ) { (kaomoji, label) ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .height(56.dp)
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

            4 -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showAddClipRow = !showAddClipRow }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add clip", color = theme.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onOpenClipboardSettings, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Settings, contentDescription = "Clipboard settings", tint = theme.specialKeyText, modifier = Modifier.size(16.dp))
                    }
                }
                if (showAddClipRow) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.keyBg)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            if (newClipText.isEmpty()) {
                                Text("Enter new clip...", color = theme.keyText.copy(alpha = 0.5f), fontSize = 12.sp)
                            }
                            BasicTextField(
                                value = newClipText,
                                onValueChange = { newClipText = it },
                                singleLine = true,
                                textStyle = TextStyle(color = theme.keyText, fontSize = 12.sp),
                                cursorBrush = SolidColor(theme.accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.accent)
                                .clickable {
                                    if (newClipText.isNotBlank()) {
                                        onAddCustomClip(newClipText.trim())
                                        newClipText = ""
                                        showAddClipRow = false
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Save", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (filteredClips.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            "No saved clips yet. Copied items appear here automatically.",
                            color = theme.keyText.copy(alpha = 0.6f),
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (clipboardSingleColumn) 1 else 2),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        items(
                            items = filteredClips,
                            key = { it.id },
                            contentType = { "clipboard_card" }
                        ) { clip ->
                            ClipboardGridCard(
                                clip = clip,
                                theme = theme,
                                onPaste = { onPasteClipboard(clip.text) },
                                onTogglePin = { onToggleClipboardPin(clip) },
                                onDelete = { onDeleteClipboard(clip) }
                            )
                        }
                    }
                }
            }

            6 -> {
                EmojiKitchenMixerView(
                    theme = theme,
                    onSendSticker = onSendKitchenSticker,
                    onInsertEmoji = onEmojiTap,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }

            else -> {
                // Tab 5: Create AI stickers, memes & gallery
                if (aiCreations.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = theme.accent, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Create custom AI stickers, memes & artwork with Copilot.",
                            color = theme.keyText.copy(alpha = 0.78f),
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = onOpenAiStudio,
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            modifier = Modifier.testTag("kb_create_open_studio_btn")
                        ) {
                            Text("Create AI Sticker / Meme", color = Color.White, fontSize = 12.sp)
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = "Saved AI Creations (${aiCreations.size})",
                            color = theme.keyText.copy(alpha = 0.8f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(theme.accent)
                                .clickable(onClick = onOpenAiStudio)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("kb_create_open_studio_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text("New Sticker / Meme", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        items(aiCreations, key = { it.id }) { item ->
                            Box(
                                modifier = Modifier
                                    .height(104.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(theme.keyBg)
                                    .clickable { onInsertAiCreation(item) }
                            ) {
                                AsyncImage(
                                    model = File(item.filePath),
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(theme.accent)
                                        .clickable { onInsertAiCreation(item) }
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text("Insert", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .background(Color.Black.copy(alpha = 0.6f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.title,
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Palette,
                                            contentDescription = "Use as theme",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { onApplyAiCreationTheme(item) }
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Share,
                                            contentDescription = "Share AI creation",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { onShareAiCreation(item) }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClipboardGridCard(
    clip: ClipboardItemEntity,
    theme: KeyboardThemeSpec,
    onPaste: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    var showActions by remember(clip.id) { mutableStateOf(false) }
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(theme.keyBg)
            .border(0.6.dp, theme.keyText.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onPaste, onLongClick = { showActions = true })
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = clip.text,
            color = theme.keyText,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(start = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.PushPin,
                contentDescription = if (clip.isPinned) "Unpin" else "Pin",
                tint = if (clip.isPinned) theme.accent else theme.keyText.copy(alpha = 0.72f),
                modifier = Modifier.size(23.dp).clickable(onClick = onTogglePin)
            )
            Box {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "More clipboard actions",
                    tint = theme.keyText.copy(alpha = 0.78f),
                    modifier = Modifier.size(26.dp).clickable { showActions = true }
                )
                DropdownMenu(expanded = showActions, onDismissRequest = { showActions = false }) {
                    DropdownMenuItem(
                        text = { Text(if (clip.isPinned) "Unpin" else "Pin") },
                        onClick = { showActions = false; onTogglePin() },
                        leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text("Paste") },
                        onClick = { showActions = false; onPaste() },
                        leadingIcon = { Icon(Icons.Default.ContentPaste, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text("Search the web") },
                        onClick = {
                            showActions = false
                            val query = Uri.encode(clip.text.take(500))
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$query")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        onClick = { showActions = false; onDelete() },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) }
                    )
                }
            }
        }
    }
}

@Composable
fun ClipboardInlinePanel(
    theme: KeyboardThemeSpec,
    items: List<ClipboardItemEntity>,
    singleColumnView: Boolean = false,
    onPasteItem: (String) -> Unit,
    onTogglePin: (ClipboardItemEntity) -> Unit,
    onDeleteItem: (ClipboardItemEntity) -> Unit,
    onAddClip: (String) -> Unit = {},
    onClearUnpinned: () -> Unit,
    onRestoreItem: (ClipboardItemEntity) -> Unit = {},
    onOpenClipboardSettings: () -> Unit = {},
    onClose: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showAddInput by remember { mutableStateOf(false) }
    var newClipDraft by remember { mutableStateOf("") }
    var lastDeleted by remember { mutableStateOf<ClipboardItemEntity?>(null) }
    LaunchedEffect(lastDeleted) {
        if (lastDeleted != null) {
            kotlinx.coroutines.delay(5_000L)
            lastDeleted = null
        }
    }

    val visibleItems = remember(items, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) items else items.filter { it.text.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(276.dp)
            .background(theme.bgStart.copy(alpha = 0.97f))
            .padding(8.dp)
            .testTag("kb_clipboard_panel")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = theme.keyText)
            }
            Icon(Icons.Default.ContentPaste, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Clipboard", color = theme.keyText, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = { showAddInput = !showAddInput }, modifier = Modifier.size(34.dp).testTag("kb_clip_add_toggle")) {
                Icon(Icons.Default.Add, contentDescription = "Add clip", tint = theme.accent)
            }
            IconButton(onClick = onClearUnpinned, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.DeleteSweep, contentDescription = "Clear unpinned", tint = theme.specialKeyText)
            }
            IconButton(onClick = onOpenClipboardSettings, modifier = Modifier.size(34.dp).testTag("kb_clip_settings_btn")) {
                Icon(Icons.Default.Settings, contentDescription = "Clipboard settings", tint = theme.specialKeyText)
            }
        }

        if (showAddInput) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.keyBg)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    if (newClipDraft.isEmpty()) {
                        Text("Add a new clip...", color = theme.keyText.copy(alpha = 0.5f), fontSize = 12.sp)
                    }
                    BasicTextField(
                        value = newClipDraft,
                        onValueChange = { newClipDraft = it },
                        singleLine = true,
                        textStyle = TextStyle(color = theme.keyText, fontSize = 12.sp),
                        cursorBrush = SolidColor(theme.accent),
                        modifier = Modifier.fillMaxWidth().testTag("kb_clip_add_input")
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.accent)
                        .clickable {
                            if (newClipDraft.isNotBlank()) {
                                onAddClip(newClipDraft.trim())
                                newClipDraft = ""
                                showAddInput = false
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("Save", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(theme.keyBg)
                .padding(horizontal = 10.dp)
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = theme.specialKeyText, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text("Search clips", color = theme.keyText.copy(alpha = 0.5f), fontSize = 12.sp)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = theme.keyText, fontSize = 12.sp),
                    cursorBrush = SolidColor(theme.accent),
                    modifier = Modifier.fillMaxWidth().testTag("kb_clip_search")
                )
            }
            if (searchQuery.isNotEmpty()) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Clear search",
                    tint = theme.keyText.copy(alpha = 0.6f),
                    modifier = Modifier.size(15.dp).clickable { searchQuery = "" }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        lastDeleted?.let { deleted ->
            Text(
                text = "Undo delete",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.accent)
                    .clickable {
                        onRestoreItem(deleted)
                        lastDeleted = null
                    }
                    .padding(vertical = 7.dp)
                    .testTag("kb_clip_undo_delete")
            )
        }

        if (visibleItems.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "Your copied snippets and pinned clips appear here.",
                    color = theme.keyText.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (singleColumnView) 1 else 2),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                items(visibleItems, key = { it.id }) { clip ->
                    ClipboardGridCard(
                        clip = clip,
                        theme = theme,
                        onPaste = { onPasteItem(clip.text) },
                        onTogglePin = { onTogglePin(clip) },
                        onDelete = {
                            lastDeleted = clip
                            onDeleteItem(clip)
                        }
                    )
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
    onClose: () -> Unit,
    onToggleAlternateSymbolRow: () -> Unit = {}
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
                label = { Text("Number Row", fontSize = 11.5.sp) },
                modifier = Modifier.testTag("kb_toggle_number_row")
            )
            FilterChip(
                selected = prefs.showAlternateSymbolRow,
                onClick = onToggleAlternateSymbolRow,
                label = { Text("Symbol Row", fontSize = 11.5.sp) },
                modifier = Modifier.testTag("kb_toggle_alt_symbol_row")
            )
            FilterChip(
                selected = prefs.showQuickEmojiStrip,
                onClick = onToggleQuickEmojiStrip,
                label = { Text("Emoji Strip", fontSize = 11.5.sp) },
                modifier = Modifier.testTag("kb_toggle_emoji_strip")
            )
            FilterChip(
                selected = prefs.showArrowKeys,
                onClick = onToggleArrows,
                label = { Text("Arrow Keys", fontSize = 11.5.sp) },
                modifier = Modifier.testTag("kb_toggle_arrow_keys")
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
        GridToolItem("fonts", "Fonts (100+)", Icons.Default.FontDownload, isActive = prefs.activeFontStyleId != "normal"),
        GridToolItem("kitchen", "Emoji Mix", Icons.Default.AutoFixHigh),
        GridToolItem("account", shortAccount, Icons.Default.PersonOutline),
        GridToolItem("translate", "Translate", Icons.Default.Translate),
        GridToolItem("gif", "GIF", Icons.Default.GifBox),
        GridToolItem("edit", "Edit", Icons.Default.Edit),
        GridToolItem("stickers", "Stickers", Icons.AutoMirrored.Filled.StickyNote2),
        GridToolItem("clipboard", "Clipboard", Icons.Default.ContentPaste),
        GridToolItem("settings", "Settings", Icons.Default.Settings),
        GridToolItem("languages", "Languages", Icons.Default.Language),
        GridToolItem("modes", "Layouts", Icons.Default.Keyboard),
        GridToolItem("incognito", "Incognito", Icons.Default.VisibilityOff, isActive = prefs.incognitoMode),
        GridToolItem("resize", "Resize", Icons.Default.OpenWith),
        GridToolItem("theme", "Themes", Icons.Default.Palette),
        GridToolItem("autocorrect", "Autocorrect", Icons.Default.Check, isActive = prefs.autoCorrectEnabled),
        GridToolItem("search", "Search", Icons.Default.Search),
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

@Composable
fun EmojiKitchenMixerView(
    theme: KeyboardThemeSpec,
    onSendSticker: (File, String) -> Unit,
    onInsertEmoji: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var leftEmoji by remember { mutableStateOf("😂") }
    var rightEmoji by remember { mutableStateOf("🔥") }
    var activeSlot by remember { mutableIntStateOf(0) } // 0=left, 1=right
    var selectedStyle by remember { mutableStateOf(EmojiMixStyle.AURA_BURST) }
    var isSaving by remember { mutableStateOf(false) }

    val previewBitmap = remember(leftEmoji, rightEmoji, selectedStyle) {
        EmojiKitchenEngine.renderStickerBitmap(leftEmoji, rightEmoji, selectedStyle, sizePx = 280)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag("kb_emoji_kitchen_panel")
    ) {
        // Top preview + controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(theme.keyBg)
                    .border(1.dp, theme.accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(4.dp)
            ) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "Mixed sticker $leftEmoji and $rightEmoji",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().testTag("kb_kitchen_preview_image")
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (activeSlot == 0) theme.accent.copy(alpha = 0.22f) else theme.keyBg)
                            .border(
                                width = if (activeSlot == 0) 1.5.dp else 0.7.dp,
                                color = if (activeSlot == 0) theme.accent else theme.keyText.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { activeSlot = 0 }
                            .testTag("kb_kitchen_slot_left")
                    ) {
                        Text(leftEmoji, fontSize = 21.sp)
                    }
                    Text("+", color = theme.keyText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (activeSlot == 1) theme.accent.copy(alpha = 0.22f) else theme.keyBg)
                            .border(
                                width = if (activeSlot == 1) 1.5.dp else 0.7.dp,
                                color = if (activeSlot == 1) theme.accent else theme.keyText.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { activeSlot = 1 }
                            .testTag("kb_kitchen_slot_right")
                    ) {
                        Text(rightEmoji, fontSize = 21.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(theme.specialKeyBg)
                            .clickable {
                                leftEmoji = EmojiKitchenEngine.quickBaseEmojis.random()
                                rightEmoji = EmojiKitchenEngine.quickMixEmojis.random()
                                selectedStyle = EmojiMixStyle.entries.random()
                            }
                            .testTag("kb_kitchen_shuffle_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = "Shuffle emoji mix",
                            tint = theme.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { onInsertEmoji("$leftEmoji$rightEmoji") },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
                        modifier = Modifier.weight(0.9f).height(34.dp).testTag("kb_kitchen_insert_emoji_btn")
                    ) {
                        Text("Insert Emoji", fontSize = 11.sp, maxLines = 1)
                    }
                    Button(
                    onClick = {
                        if (!isSaving) {
                            isSaving = true
                            val l = leftEmoji
                            val r = rightEmoji
                            val s = selectedStyle
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    EmojiKitchenEngine.saveStickerToFile(context, l, r, s)
                                }
                                isSaving = false
                                onSendSticker(file, "$l + $r Sticker")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .testTag("kb_kitchen_send_btn")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Send Sticker", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    }
                }
            }
        }

        // Mashup style selector chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            EmojiMixStyle.entries.forEach { style ->
                val active = selectedStyle == style
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) theme.accent else theme.keyBg)
                        .clickable { selectedStyle = style }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("kb_kitchen_style_${style.name}")
                ) {
                    Text(
                        text = style.label,
                        color = if (active) Color.White else theme.keyText,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        // Featured recipes strip
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(EmojiKitchenEngine.featuredRecipes, key = { it.title }) { recipe ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.specialKeyBg)
                        .clickable {
                            leftEmoji = recipe.leftEmoji
                            rightEmoji = recipe.rightEmoji
                            selectedStyle = recipe.style
                        }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text("${recipe.leftEmoji}${recipe.rightEmoji}", fontSize = 13.sp)
                    Text(recipe.title, color = theme.keyText, fontSize = 10.sp, maxLines = 1)
                }
            }
        }

        // Quick emoji picker strip for active slot
        val pickerList = if (activeSlot == 0) EmojiKitchenEngine.quickBaseEmojis else EmojiKitchenEngine.quickMixEmojis
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(pickerList, key = { "${activeSlot}_$it" }) { emoji ->
                val isSelected = (activeSlot == 0 && emoji == leftEmoji) || (activeSlot == 1 && emoji == rightEmoji)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) theme.accent.copy(alpha = 0.24f) else theme.keyBg)
                        .clickable {
                            if (activeSlot == 0) leftEmoji = emoji else rightEmoji = emoji
                        }
                ) {
                    Text(emoji, fontSize = 22.sp)
                }
            }
        }
    }
}

@Composable
fun FancyFontsInlinePanel(
    theme: KeyboardThemeSpec,
    activeStyleId: String,
    panelHeight: Dp = 276.dp,
    onSelectStyle: (String) -> Unit,
    onClose: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf(FancyFontCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    val visibleStyles = remember(selectedCategory, searchQuery) {
        val base = FancyFontCatalog.byCategory(selectedCategory)
        val q = searchQuery.trim()
        if (q.isEmpty()) base
        else base.filter { it.name.contains(q, ignoreCase = true) || it.id.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(panelHeight)
            .background(theme.bgStart.copy(alpha = 0.98f))
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("kb_fonts_panel")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(34.dp).testTag("kb_fonts_close")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to keys", tint = theme.keyText)
            }
            Icon(Icons.Default.FontDownload, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Font Styles (${FancyFontCatalog.styles.size})",
                    color = theme.keyText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
            if (activeStyleId != "normal") {
                Text(
                    text = "Reset",
                    color = theme.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectStyle("normal") }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("kb_fonts_reset_btn")
                )
            }
        }

        // Category chips + quick search
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp)
        ) {
            FancyFontCategory.entries.forEach { cat ->
                val active = selectedCategory == cat
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) theme.accent else theme.keyBg)
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("kb_fonts_cat_${cat.name}")
                ) {
                    Text(
                        text = cat.label,
                        color = if (active) Color.White else theme.keyText,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(theme.keyBg)
                .padding(horizontal = 10.dp)
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = theme.specialKeyText, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text("Search 100+ styles (bold, script, gothic, bubble...)", color = theme.keyText.copy(alpha = 0.5f), fontSize = 11.5.sp)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = theme.keyText, fontSize = 11.5.sp),
                    cursorBrush = SolidColor(theme.accent),
                    modifier = Modifier.fillMaxWidth().testTag("kb_fonts_search_input")
                )
            }
            if (searchQuery.isNotEmpty()) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Clear search",
                    tint = theme.keyText.copy(alpha = 0.6f),
                    modifier = Modifier.size(15.dp).clickable { searchQuery = "" }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            items(
                items = visibleStyles,
                key = { it.id },
                contentType = { "font_style" }
            ) { style ->
                val isSelected = activeStyleId == style.id
                Column(
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) theme.accent.copy(alpha = 0.2f) else theme.keyBg)
                        .border(
                            width = if (isSelected) 1.5.dp else 0.6.dp,
                            color = if (isSelected) theme.accent else theme.keyText.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectStyle(style.id) }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("kb_font_item_${style.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = style.name,
                            color = if (isSelected) theme.accent else theme.specialKeyText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected font",
                                tint = theme.accent,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = style.preview("Hello 123"),
                        color = theme.keyText,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
