package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ai.AiArtStyle
import com.example.ai.ComposeFormat
import com.example.ai.ComposeLength
import com.example.ai.RewriteTone
import com.example.keyboard.model.LanguageCatalog
import com.example.ui.AiStreamState
import com.example.ui.ImageGenState
import com.example.ui.SwiftKeyViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiStudioScreen(
    viewModel: SwiftKeyViewModel,
    onInsertToSandboxAndGoHome: (String) -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Copilot", "Translate", "Tone", "Compose", "Art")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("ai_tab_$idx")
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 700.dp)
                .align(Alignment.CenterHorizontally)
        ) {
            when (selectedTab) {
                0 -> CopilotChatTab(viewModel, onInsertToSandboxAndGoHome, onShowSnackbar, onOpenFreeTranslate = { selectedTab = 1 })
                1 -> TranslateStudioTab(viewModel, onInsertToSandboxAndGoHome, onShowSnackbar)
                2 -> ToneRewriteTab(viewModel, onInsertToSandboxAndGoHome, onShowSnackbar, onOpenFreeTranslate = { selectedTab = 1 })
                3 -> ComposeDraftTab(viewModel, onInsertToSandboxAndGoHome, onShowSnackbar)
                4 -> MemeAndImageTab(viewModel, onShowSnackbar)
            }
        }
    }
}

@Composable
private fun CopilotChatTab(
    viewModel: SwiftKeyViewModel,
    onInsert: (String) -> Unit,
    onShowSnackbar: (String) -> Unit,
    onOpenFreeTranslate: () -> Unit = {}
) {
    val messages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }

    val quickPrompts = listOf(
        "Write a warm birthday wish",
        "Summarize: busy today, let's sync tomorrow",
        "Translate 'Where is the best coffee?' to Spanish",
        "Give 3 polite ways to decline a meeting"
    )

    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Copilot Companion", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (messages.isNotEmpty()) {
                IconButton(onClick = viewModel::clearCopilotChat) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Clear chat")
                }
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            items(quickPrompts) { prompt ->
                AssistChip(
                    onClick = { viewModel.sendCopilotChat(prompt) },
                    label = { Text(prompt, maxLines = 1, fontSize = 12.sp) }
                )
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            if (messages.isEmpty() && chatState is AiStreamState.Idle) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("Ask Copilot anything", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Draft replies, brainstorm ideas, translate across supported target languages, or polish messages — ready to insert with one tap.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                Column(
                    horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (msg.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = msg.text,
                            color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    if (!msg.isUser) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                            Text(
                                "Insert",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable { onInsert(msg.text) }.padding(4.dp)
                            )
                            Text(
                                "Copy",
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable {
                                    viewModel.copyTextToClipboard(msg.text)
                                    onShowSnackbar("Copied to clipboard")
                                }.padding(4.dp)
                            )
                        }
                    }
                }
            }

            when (val s = chatState) {
                is AiStreamState.Loading -> item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Copilot is thinking...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is AiStreamState.Streaming -> item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(s.text, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is AiStreamState.Error -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(
                            onClick = onOpenFreeTranslate,
                            modifier = Modifier.testTag("ai_error_free_translate_btn")
                        ) {
                            Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Use Free Google Translate")
                        }
                    }
                }
                else -> {}
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask Copilot anything...") },
                maxLines = 3,
                modifier = Modifier.weight(1f).testTag("copilot_chat_input")
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    val msg = input.trim()
                    if (msg.isNotEmpty()) {
                        viewModel.sendCopilotChat(msg)
                        input = ""
                    }
                },
                modifier = Modifier.height(52.dp).testTag("copilot_chat_send")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
    }
}

@Composable
private fun TranslateStudioTab(
    viewModel: SwiftKeyViewModel,
    onInsert: (String) -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val sandboxText by viewModel.sandboxText.collectAsStateWithLifecycle()
    val translateState by viewModel.translateState.collectAsStateWithLifecycle()
    var inputText by remember(sandboxText) { mutableStateOf(sandboxText) }
    val sourceLang = prefs.translateSourceLanguage
    val targetLang = prefs.translateTargetLanguage
    var preferFreeGoogle by remember { mutableStateOf(false) }
    var liveAutoTranslate by remember { mutableStateOf(true) }
    var pickingFor by remember { mutableStateOf<String?>(null) } // "source" or "target"
    var searchQuery by remember { mutableStateOf("") }

    val quickTargets = listOf("Urdu", "Spanish (ES)", "Hindi", "French", "Arabic", "German", "Japanese", "Korean", "Russian")

    LaunchedEffect(inputText, sourceLang, targetLang, preferFreeGoogle, liveAutoTranslate) {
        if (inputText.isBlank()) {
            viewModel.translateInStudio("", sourceLang, targetLang, preferFreeGoogle)
        } else if (liveAutoTranslate) {
            kotlinx.coroutines.delay(450)
            viewModel.translateInStudio(inputText, sourceLang, targetLang, preferFreeGoogle)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("AI Translator (${LanguageCatalog.allLanguages.size}+ Languages)", style = MaterialTheme.typography.titleLarge)

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            FilterChip(
                selected = liveAutoTranslate,
                onClick = { liveAutoTranslate = !liveAutoTranslate },
                label = { Text(if (liveAutoTranslate) "Live Translate ON" else "Live Translate OFF") }
            )
            FilterChip(
                selected = !preferFreeGoogle,
                onClick = { preferFreeGoogle = false },
                label = { Text("AI + Free Fallback") }
            )
            FilterChip(
                selected = preferFreeGoogle,
                onClick = { preferFreeGoogle = true },
                label = { Text("Free Google Translate") }
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = { searchQuery = ""; pickingFor = "source" },
                modifier = Modifier.weight(1f).testTag("studio_translate_src")
            ) {
                Text(sourceLang, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(
                onClick = {
                    val nextSrc: String
                    val nextTgt: String
                    if (sourceLang != "Auto-Detect") {
                        nextSrc = targetLang
                        nextTgt = sourceLang
                    } else {
                        nextSrc = targetLang
                        nextTgt = "English (US)"
                    }
                    viewModel.setTranslatorLanguages(sourceLang = nextSrc, targetLang = nextTgt)
                }
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = "Swap languages")
            }
            Button(
                onClick = { searchQuery = ""; pickingFor = "target" },
                modifier = Modifier.weight(1f).testTag("studio_translate_tgt")
            ) {
                Text(targetLang, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            quickTargets.forEach { lang ->
                FilterChip(
                    selected = targetLang == lang,
                    onClick = {
                        viewModel.setTranslatorLanguages(targetLang = lang)
                        if (inputText.isNotBlank()) {
                            viewModel.translateInStudio(inputText, sourceLang, lang, preferFreeGoogle)
                        }
                    },
                    label = { Text(lang) }
                )
            }
        }

        OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it },
            label = { Text("Text to translate") },
            placeholder = { Text("Type in any language for real-time translation...") },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth().testTag("studio_translate_input")
        )

        Button(
            onClick = { viewModel.translateInStudio(inputText, sourceLang, targetLang, preferFreeGoogle) },
            enabled = inputText.isNotBlank() && translateState !is AiStreamState.Loading,
            modifier = Modifier.fillMaxWidth().testTag("studio_translate_btn")
        ) {
            Icon(Icons.Default.Translate, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Translate to $targetLang")
        }

        if (inputText.isNotBlank()) {
            AiResultBox(
                state = translateState,
                onApply = { onInsert(it) },
                onCopy = {
                    viewModel.copyTextToClipboard(it)
                    onShowSnackbar("Copied translation")
                }
            )
        }
    }

    if (pickingFor != null) {
        val filtered = remember(searchQuery) {
            val q = searchQuery.trim()
            val all = LanguageCatalog.allLanguages
            if (q.isEmpty()) all else all.filter {
                it.displayName.contains(q, ignoreCase = true) ||
                    it.nativeName.contains(q, ignoreCase = true) ||
                    it.region.contains(q, ignoreCase = true)
            }
        }
        AlertDialog(
            onDismissRequest = { pickingFor = null },
            title = {
                Text(if (pickingFor == "source") "Select Source Language" else "Select Target Language (700+)")
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth().height(360.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search any language...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (pickingFor == "source" && searchQuery.isBlank()) {
                            item(key = "__auto__") {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                        .clickable {
                                            viewModel.setTranslatorLanguages(sourceLang = "Auto-Detect")
                                            pickingFor = null
                                        }
                                ) {
                                    Text(
                                        "Auto-Detect Language",
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                        items(filtered.take(120), key = { it.code }) { lang ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (pickingFor == "source") {
                                            viewModel.setTranslatorLanguages(sourceLang = lang.displayName)
                                        } else {
                                            viewModel.setTranslatorLanguages(targetLang = lang.displayName)
                                        }
                                        pickingFor = null
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Text(lang.displayName, fontWeight = FontWeight.Medium)
                                Text(
                                    "${lang.nativeName} • ${lang.region}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                OutlinedButton(onClick = { pickingFor = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun ToneRewriteTab(
    viewModel: SwiftKeyViewModel,
    onInsert: (String) -> Unit,
    onShowSnackbar: (String) -> Unit,
    onOpenFreeTranslate: () -> Unit = {}
) {
    val sandboxText by viewModel.sandboxText.collectAsStateWithLifecycle()
    val rewriteState by viewModel.rewriteState.collectAsStateWithLifecycle()
    val multiToneResult by viewModel.multiToneResult.collectAsStateWithLifecycle()
    val multiToneLoading by viewModel.multiToneLoading.collectAsStateWithLifecycle()
    val multiToneError by viewModel.multiToneError.collectAsStateWithLifecycle()
    var draft by remember(sandboxText) { mutableStateOf(sandboxText.ifBlank { "Hey can we push the meeting to tomorrow morning? Kinda swamped rn." }) }
    var selectedTone by remember { mutableStateOf(RewriteTone.PROFESSIONAL) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Rewrite Tone", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            label = { Text("Text to rewrite") },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth().testTag("tone_source_input")
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            RewriteTone.entries.forEach { tone ->
                FilterChip(
                    selected = selectedTone == tone,
                    onClick = {
                        selectedTone = tone
                        viewModel.rewriteTone(draft, tone)
                    },
                    label = { Text(tone.label) }
                )
            }
        }

        Button(
            onClick = { viewModel.rewriteTone(draft, selectedTone) },
            enabled = draft.isNotBlank() && rewriteState !is AiStreamState.Loading,
            modifier = Modifier.fillMaxWidth().testTag("tone_rewrite_btn")
        ) {
            Icon(Icons.Default.Tune, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Rewrite in ${selectedTone.label} Tone")
        }

        OutlinedButton(
            onClick = { viewModel.rewriteAllTonesInStudio(draft) },
            enabled = draft.isNotBlank() && !multiToneLoading,
            modifier = Modifier.fillMaxWidth().testTag("tone_compare_all_btn")
        ) {
            if (multiToneLoading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Comparing All 4 Tones...")
            } else {
                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Compare All Tones")
            }
        }

        AiResultBox(
            state = rewriteState,
            onApply = { onInsert(it) },
            onCopy = {
                viewModel.copyTextToClipboard(it)
                onShowSnackbar("Copied rewritten text")
            }
        )

        if (!multiToneError.isNullOrBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = multiToneError.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedButton(
                    onClick = {
                        val fixed = viewModel.applyOfflineSpellcheck(draft)
                        if (!fixed.isNullOrBlank()) {
                            onInsert(fixed)
                            onShowSnackbar("Applied offline spellcheck")
                        }
                    },
                    modifier = Modifier.testTag("tone_error_offline_spellcheck_btn")
                ) {
                    Text("Run Free Offline Spellcheck")
                }
                OutlinedButton(
                    onClick = onOpenFreeTranslate,
                    modifier = Modifier.testTag("tone_error_free_translate_btn")
                ) {
                    Text("Use Free Google Translate")
                }
            }
        }

        if (multiToneResult.isNotEmpty()) {
            Text(
                text = "Tone Comparison",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            RewriteTone.entries.forEach { tone ->
                val rewritten = multiToneResult[tone]
                if (!rewritten.isNullOrBlank()) {
                    ElevatedCard(
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("tone_compare_card_${tone.name}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = tone.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = rewritten,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.copyTextToClipboard(rewritten)
                                        onShowSnackbar("Copied ${tone.label} rewrite")
                                    }
                                ) {
                                    Text("Copy")
                                }
                                Button(onClick = { onInsert(rewritten) }) {
                                    Text("Insert")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposeDraftTab(
    viewModel: SwiftKeyViewModel,
    onInsert: (String) -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val composeState by viewModel.composeState.collectAsStateWithLifecycle()
    var topic by remember { mutableStateOf("") }
    var tone by remember { mutableStateOf(RewriteTone.PROFESSIONAL) }
    var format by remember { mutableStateOf(ComposeFormat.EMAIL) }
    var length by remember { mutableStateOf(ComposeLength.MEDIUM) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("AI Compose", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text("What should Copilot write about?") },
            placeholder = { Text("e.g., Thanking the team for launching the update ahead of schedule") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("compose_topic_input")
        )

        Text("Format", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            ComposeFormat.entries.forEach { f ->
                FilterChip(selected = format == f, onClick = { format = f }, label = { Text(f.label) })
            }
        }

        Text("Tone", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            RewriteTone.entries.forEach { t ->
                FilterChip(selected = tone == t, onClick = { tone = t }, label = { Text(t.label) })
            }
        }

        Text("Length", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ComposeLength.entries.forEach { l ->
                FilterChip(selected = length == l, onClick = { length = l }, label = { Text(l.label) })
            }
        }

        Button(
            onClick = { viewModel.composeDraft(topic, tone, format, length) },
            enabled = topic.isNotBlank() && composeState !is AiStreamState.Loading,
            modifier = Modifier.fillMaxWidth().testTag("compose_generate_btn")
        ) {
            Icon(Icons.Default.EditNote, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Generate Draft")
        }

        AiResultBox(
            state = composeState,
            onApply = { onInsert(it) },
            onCopy = {
                viewModel.copyTextToClipboard(it)
                onShowSnackbar("Copied draft")
            }
        )
    }
}

@Composable
private fun MemeAndImageTab(
    viewModel: SwiftKeyViewModel,
    onShowSnackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val imageState by viewModel.imageGenState.collectAsStateWithLifecycle()
    val savedCreations by viewModel.aiCreations.collectAsStateWithLifecycle()

    var prompt by remember { mutableStateOf("") }
    var style by remember { mutableStateOf(AiArtStyle.MEME) }
    var topCaption by remember { mutableStateOf("") }
    var bottomCaption by remember { mutableStateOf("") }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("AI Images & Memes", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Describe image or meme scene") },
            placeholder = { Text("e.g., A cat wearing tiny sunglasses typing furiously on a glowing laptop") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("meme_prompt_input")
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = topCaption,
                onValueChange = { topCaption = it },
                label = { Text("Top caption (optional)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = bottomCaption,
                onValueChange = { bottomCaption = it },
                label = { Text("Bottom caption") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            AiArtStyle.entries.forEach { s ->
                FilterChip(selected = style == s, onClick = { style = s }, label = { Text(s.label) })
            }
        }

        Button(
            onClick = { viewModel.generateAiMemeOrImage(prompt, style, topCaption, bottomCaption) },
            enabled = prompt.isNotBlank() && imageState !is ImageGenState.Loading,
            modifier = Modifier.fillMaxWidth().testTag("meme_generate_btn")
        ) {
            Icon(Icons.Default.Image, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Create with Gemini AI")
        }

        when (val s = imageState) {
            is ImageGenState.Loading -> {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth().padding(24.dp)
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(10.dp))
                        Text("Generating AI artwork (30–60s)...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is ImageGenState.Success -> {
                ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Image(
                            bitmap = s.bitmap.asImageBitmap(),
                            contentDescription = "Generated AI meme or image",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            s.savedEntity?.let { saved ->
                                Button(
                                    onClick = { viewModel.shareSavedCreation(context, saved.filePath) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share")
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.applySavedCreationAsTheme(saved)
                                        onShowSnackbar("Applied as Keyboard Background Theme!")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Wallpaper, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Use as Theme")
                                }
                            }
                        }
                    }
                }
            }
            is ImageGenState.Error -> {
                Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            ImageGenState.Idle -> {}
        }

        if (savedCreations.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Saved Creations (${savedCreations.size})", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(savedCreations, key = { it.id }) { item ->
                    ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.width(165.dp)) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            AsyncImage(
                                model = File(item.filePath),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(item.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                IconButton(onClick = { viewModel.shareSavedCreation(context, item.filePath) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Share, contentDescription = "Share", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        viewModel.applySavedCreationAsTheme(item)
                                        onShowSnackbar("Applied as Keyboard Theme!")
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Wallpaper, contentDescription = "Set theme", modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { viewModel.deleteSavedCreation(item) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiResultBox(
    state: AiStreamState,
    onApply: (String) -> Unit,
    onCopy: (String) -> Unit
) {
    when (state) {
        AiStreamState.Idle -> {}
        AiStreamState.Loading -> {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Generating with Gemini...", style = MaterialTheme.typography.bodyMedium)
            }
        }
        is AiStreamState.Streaming -> {
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Text(state.text, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
        is AiStreamState.Success -> {
            ElevatedCard(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(state.text, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onApply(state.text) }, modifier = Modifier.weight(1f)) {
                            Text("Insert in Playground")
                        }
                        OutlinedButton(onClick = { onCopy(state.text) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                    }
                }
            }
        }
        is AiStreamState.Error -> {
            Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
