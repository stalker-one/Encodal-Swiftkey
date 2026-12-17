package com.example.keyboard.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.LastPage
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.prefs.KeyboardPreferences
import com.example.keyboard.model.KeyboardThemeSpec
import com.example.keyboard.model.LanguageCatalog
import kotlinx.coroutines.delay

@Composable
fun TranslatorInlinePanel(
    theme: KeyboardThemeSpec,
    currentEditorText: String,
    sourceLang: String,
    targetLang: String,
    preferFreeGoogle: Boolean,
    liveBarEnabled: Boolean,
    aiOutput: String,
    isLoading: Boolean,
    errorMessage: String?,
    onSourceLangChange: (String) -> Unit,
    onTargetLangChange: (String) -> Unit,
    onTogglePreferFreeGoogle: () -> Unit,
    onToggleLiveBar: () -> Unit,
    onTranslate: (text: String, sourceLang: String, targetLang: String, preferFreeGoogle: Boolean) -> Unit,
    onInsertOutput: (String) -> Unit,
    onReplaceEditorText: (String) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(286.dp)
            .background(theme.bgStart.copy(alpha = 0.97f))
            .padding(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onClose, modifier = Modifier.size(34.dp).testTag("kb_translate_close")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = theme.keyText)
            }
            Icon(Icons.Default.Translate, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Real-Time Translator (${LanguageCatalog.allLanguages.size}+)",
                color = theme.keyText,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(4.dp))

        RealTimeTranslatorContent(
            theme = theme,
            currentEditorText = currentEditorText,
            sourceLang = sourceLang,
            targetLang = targetLang,
            preferFreeGoogle = preferFreeGoogle,
            liveBarEnabled = liveBarEnabled,
            aiOutput = aiOutput,
            isLoading = isLoading,
            errorMessage = errorMessage,
            onSourceLangChange = onSourceLangChange,
            onTargetLangChange = onTargetLangChange,
            onTogglePreferFreeGoogle = onTogglePreferFreeGoogle,
            onToggleLiveBar = onToggleLiveBar,
            onTranslate = onTranslate,
            onInsertOutput = onInsertOutput,
            onReplaceEditorText = onReplaceEditorText,
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
    }
}

@Composable
fun RealTimeTranslatorContent(
    theme: KeyboardThemeSpec,
    currentEditorText: String,
    sourceLang: String,
    targetLang: String,
    preferFreeGoogle: Boolean,
    liveBarEnabled: Boolean,
    aiOutput: String,
    isLoading: Boolean,
    errorMessage: String?,
    onSourceLangChange: (String) -> Unit,
    onTargetLangChange: (String) -> Unit,
    onTogglePreferFreeGoogle: () -> Unit,
    onToggleLiveBar: () -> Unit,
    onTranslate: (text: String, sourceLang: String, targetLang: String, preferFreeGoogle: Boolean) -> Unit,
    onInsertOutput: (String) -> Unit,
    onReplaceEditorText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var customInput by remember { mutableStateOf<String?>(null) }
    val effectiveInput = customInput ?: currentEditorText
    var liveAutoTranslate by remember { mutableStateOf(true) }
    var pickingFor by remember { mutableStateOf<String?>(null) } // "source" | "target" | null
    var langQuery by remember { mutableStateOf("") }

    val latestTranslate by rememberUpdatedState(onTranslate)

    val quickTargets = remember {
        listOf("Spanish (ES)", "Hindi", "Urdu", "Arabic", "French", "German", "Japanese", "Portuguese (BR)")
    }

    LaunchedEffect(effectiveInput, sourceLang, targetLang, preferFreeGoogle, liveAutoTranslate) {
        if (effectiveInput.isBlank()) {
            latestTranslate("", sourceLang, targetLang, preferFreeGoogle)
        } else if (liveAutoTranslate) {
            delay(420)
            latestTranslate(effectiveInput, sourceLang, targetLang, preferFreeGoogle)
        }
    }

    val filteredLangs = remember(langQuery) {
        val base = LanguageCatalog.allLanguages
        val q = langQuery.trim()
        if (q.isEmpty()) {
            base.take(120)
        } else {
            base.filter {
                it.displayName.contains(q, ignoreCase = true) ||
                    it.nativeName.contains(q, ignoreCase = true) ||
                    it.region.contains(q, ignoreCase = true) ||
                    it.code.contains(q, ignoreCase = true)
            }.take(120)
        }
    }

    Column(modifier = modifier) {
        if (pickingFor != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = { pickingFor = null }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = theme.keyText)
                }
                Text(
                    text = if (pickingFor == "source") "Source (${LanguageCatalog.allLanguages.size}+)" else "Target (${LanguageCatalog.allLanguages.size}+ Languages)",
                    color = theme.keyText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
                Icon(Icons.Default.Search, contentDescription = null, tint = theme.specialKeyText, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (langQuery.isEmpty()) {
                        Text(
                            "Search ${LanguageCatalog.allLanguages.size}+ languages...",
                            color = theme.keyText.copy(alpha = 0.5f),
                            fontSize = 12.sp
                        )
                    }
                    BasicTextField(
                        value = langQuery,
                        onValueChange = { langQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = theme.keyText, fontSize = 12.sp),
                        cursorBrush = SolidColor(theme.accent),
                        modifier = Modifier.fillMaxWidth().testTag("kb_translate_lang_search")
                    )
                }
                if (langQuery.isNotEmpty()) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear search",
                        tint = theme.keyText.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp).clickable { langQuery = "" }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                if (pickingFor == "source" && langQuery.isBlank()) {
                    item(key = "__auto__") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.accent.copy(alpha = 0.2f))
                                .clickable {
                                    onSourceLangChange("Auto-Detect")
                                    pickingFor = null
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("Auto-Detect Language", color = theme.accent, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }
                items(
                    items = filteredLangs,
                    key = { it.code },
                    contentType = { "translate_lang" }
                ) { lang ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.keyBg)
                            .clickable {
                                val nextSrc = if (pickingFor == "source") lang.displayName else sourceLang
                                val nextTgt = if (pickingFor == "target") lang.displayName else targetLang
                                if (pickingFor == "source") onSourceLangChange(lang.displayName)
                                else onTargetLangChange(lang.displayName)
                                pickingFor = null
                                if (effectiveInput.isNotBlank()) {
                                    onTranslate(effectiveInput, nextSrc, nextTgt, preferFreeGoogle)
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(lang.displayName, color = theme.keyText, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            Text("${lang.nativeName} • ${lang.region}", color = theme.keyText.copy(alpha = 0.55f), fontSize = 10.5.sp)
                        }
                    }
                }
            }
            return@Column
        }

        // Row 1: Language selector + Translate action
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.keyBg)
                    .clickable { langQuery = ""; pickingFor = "source" }
                    .padding(horizontal = 6.dp)
                    .testTag("kb_translate_src")
            ) {
                Text(sourceLang, color = theme.keyText, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(
                onClick = {
                    val newSrc: String
                    val newTgt: String
                    if (sourceLang != "Auto-Detect") {
                        newSrc = targetLang
                        newTgt = sourceLang
                    } else {
                        newSrc = targetLang
                        newTgt = "English (US)"
                    }
                    onSourceLangChange(newSrc)
                    onTargetLangChange(newTgt)
                    if (effectiveInput.isNotBlank()) {
                        onTranslate(effectiveInput, newSrc, newTgt, preferFreeGoogle)
                    }
                },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = "Swap languages", tint = theme.accent, modifier = Modifier.size(17.dp))
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.accent.copy(alpha = 0.22f))
                    .clickable { langQuery = ""; pickingFor = "target" }
                    .padding(horizontal = 6.dp)
                    .testTag("kb_translate_tgt")
            ) {
                Text(targetLang, color = theme.accent, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = {
                    if (effectiveInput.isNotBlank()) {
                        onTranslate(effectiveInput, sourceLang, targetLang, preferFreeGoogle)
                    }
                },
                enabled = effectiveInput.isNotBlank() && !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                modifier = Modifier.height(30.dp).testTag("kb_translate_go")
            ) {
                Text("Go", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        // Row 2: Real-time toggle + Free Google toggle + Live Top Bar pin + Quick targets
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 5.dp)
        ) {
            TranslatorPillChip(
                label = if (liveAutoTranslate) "Live ON" else "Live OFF",
                selected = liveAutoTranslate,
                theme = theme,
                onClick = { liveAutoTranslate = !liveAutoTranslate },
                modifier = Modifier.testTag("kb_translate_live_auto")
            )
            TranslatorPillChip(
                label = if (preferFreeGoogle) "Free Google" else "AI + Free",
                selected = preferFreeGoogle,
                theme = theme,
                onClick = onTogglePreferFreeGoogle,
                modifier = Modifier.testTag("kb_translate_engine_chip")
            )
            TranslatorPillChip(
                label = if (liveBarEnabled) "Top Bar ON" else "Pin Top Bar",
                selected = liveBarEnabled,
                theme = theme,
                onClick = onToggleLiveBar,
                modifier = Modifier.testTag("kb_translate_live_bar_toggle")
            )
            quickTargets.forEach { lang ->
                TranslatorPillChip(
                    label = lang.substringBefore(" ("),
                    selected = targetLang == lang,
                    theme = theme,
                    onClick = {
                        onTargetLangChange(lang)
                        if (effectiveInput.isNotBlank()) {
                            onTranslate(effectiveInput, sourceLang, lang, preferFreeGoogle)
                        }
                    }
                )
            }
        }

        // Row 3: Text input bar (auto-syncs with editor text until edited; tap Sync to re-attach)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(theme.keyBg)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (effectiveInput.isEmpty()) {
                    Text("Type in editor or here for live translation...", color = theme.keyText.copy(alpha = 0.5f), fontSize = 12.sp)
                }
                val srcIsRtl = LanguageCatalog.isRtlLanguage(sourceLang)
                BasicTextField(
                    value = effectiveInput,
                    onValueChange = { customInput = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = theme.keyText,
                        fontSize = 12.sp,
                        textDirection = if (srcIsRtl) TextDirection.ContentOrRtl else TextDirection.Content
                    ),
                    cursorBrush = SolidColor(theme.accent),
                    modifier = Modifier.fillMaxWidth().testTag("kb_translate_input")
                )
            }
            if (customInput != null && customInput != currentEditorText) {
                Icon(
                    Icons.Default.Sync,
                    contentDescription = "Sync from editor",
                    tint = theme.accent,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .size(16.dp)
                        .clickable { customInput = null }
                )
            }
            if (effectiveInput.isNotEmpty()) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Clear",
                    tint = theme.keyText.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp).clickable { customInput = "" }
                )
            }
        }

        Spacer(Modifier.height(5.dp))

        // Row 4: Real-time output box
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(theme.specialKeyBg)
                .padding(8.dp)
        ) {
            when {
                effectiveInput.isBlank() -> {
                    Text(
                        text = "Type text above to translate to $targetLang",
                        color = theme.keyText.copy(alpha = 0.45f),
                        fontSize = 11.5.sp,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                isLoading && aiOutput.isBlank() -> {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.Center)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = theme.accent)
                        Spacer(Modifier.width(8.dp))
                        Text("Translating to $targetLang...", color = theme.keyText, fontSize = 12.sp)
                    }
                }
                !errorMessage.isNullOrBlank() && aiOutput.isBlank() -> {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Text(errorMessage, color = Color(0xFFFCA5A5), fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = {
                                if (effectiveInput.isNotBlank()) {
                                    onTranslate(effectiveInput, sourceLang, targetLang, true)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(26.dp)
                        ) {
                            Text("Retry via Free Google", fontSize = 10.5.sp, color = Color.White)
                        }
                    }
                }
                aiOutput.isNotBlank() -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            val tgtIsRtl = LanguageCatalog.isRtlLanguage(targetLang)
                            Box(modifier = Modifier.weight(1f)) {
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides if (tgtIsRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                                ) {
                                    Text(
                                        text = aiOutput,
                                        color = theme.keyText,
                                        fontSize = 12.5.sp,
                                        style = TextStyle(
                                            textDirection = if (tgtIsRtl) TextDirection.Rtl else TextDirection.Content
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .verticalScroll(rememberScrollState())
                                            .testTag("kb_translate_output")
                                    )
                                }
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        ) {
                            Button(
                                onClick = { onReplaceEditorText(aiOutput) },
                                colors = ButtonDefaults.buttonColors(containerColor = theme.keyBg),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(26.dp).testTag("kb_translate_replace")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = theme.accent, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Replace", color = theme.keyText, fontSize = 10.5.sp)
                            }
                            Button(
                                onClick = { onInsertOutput(aiOutput) },
                                colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(26.dp).testTag("kb_translate_insert")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Insert", color = Color.White, fontSize = 10.5.sp)
                            }
                        }
                    }
                }
                else -> {
                    Text(
                        "Real-time translation across ${LanguageCatalog.allLanguages.size}+ languages. Start typing to translate automatically.",
                        color = theme.keyText.copy(alpha = 0.55f),
                        fontSize = 11.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun TranslatorPillChip(
    label: String,
    selected: Boolean,
    theme: KeyboardThemeSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) theme.accent else theme.keyBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else theme.keyText.copy(alpha = 0.85f),
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun TextEditInlinePanel(
    theme: KeyboardThemeSpec,
    toolbarOrder: List<String>,
    initialTab: Int = 0,
    currentEditorText: String,
    translatorSourceLang: String,
    translatorTargetLang: String,
    translatorPreferFreeGoogle: Boolean,
    liveTranslateBarEnabled: Boolean,
    aiOutput: String,
    isLoading: Boolean,
    errorMessage: String?,
    onSourceLangChange: (String) -> Unit,
    onTargetLangChange: (String) -> Unit,
    onTogglePreferFreeGoogle: () -> Unit,
    onToggleLiveBar: () -> Unit,
    onTranslate: (text: String, sourceLang: String, targetLang: String, preferFreeGoogle: Boolean) -> Unit,
    onInsertOutput: (String) -> Unit,
    onReplaceEditorText: (String) -> Unit,
    onArrowKey: (Int) -> Unit,
    onMoveCursorHome: () -> Unit,
    onMoveCursorEnd: () -> Unit,
    onSelectAll: () -> Unit,
    onCopyAll: () -> Unit,
    onCutAll: () -> Unit,
    onPasteFromClipboard: () -> Unit,
    onBackspaceWord: () -> Unit,
    onClearAllText: () -> Unit,
    onMoveToolbarItem: (Int, Int) -> Unit,
    onToggleToolbarItem: (String) -> Unit,
    onResetToolbarOrder: () -> Unit,
    onClose: () -> Unit
) {
    var subTab by remember(initialTab) { mutableIntStateOf(initialTab) } // 0 = Edit, 1 = Translate (700+), 2 = Top Bar

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (subTab == 1) 288.dp else 264.dp)
            .background(theme.bgStart.copy(alpha = 0.97f))
            .padding(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onClose, modifier = Modifier.size(34.dp).testTag("kb_edit_close")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = theme.keyText)
            }
            Icon(Icons.Default.Edit, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = "Edit Menu",
                color = theme.keyText,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            listOf("Edit", "Translate", "Top Bar").forEachIndexed { idx, label ->
                val active = subTab == idx
                Box(
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) theme.accent else theme.specialKeyBg)
                        .clickable { subTab = idx }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                        .testTag("kb_edit_tab_$idx")
                ) {
                    Text(
                        label,
                        color = if (active) Color.White else theme.keyText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        when (subTab) {
            0 -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    // Left column: Cursor D-Pad
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f).fillMaxSize()
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            EditActionButton(theme, Icons.Default.FirstPage, "Start", onMoveCursorHome, Modifier.weight(1f))
                            EditActionButton(theme, Icons.Default.KeyboardArrowUp, "Up", { onArrowKey(1) }, Modifier.weight(1f))
                            EditActionButton(theme, Icons.AutoMirrored.Filled.LastPage, "End", onMoveCursorEnd, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            EditActionButton(theme, Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Left", { onArrowKey(0) }, Modifier.weight(1f))
                            EditActionButton(theme, Icons.Default.KeyboardArrowDown, "Down", { onArrowKey(2) }, Modifier.weight(1f))
                            EditActionButton(theme, Icons.AutoMirrored.Filled.KeyboardArrowRight, "Right", { onArrowKey(3) }, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            EditActionButton(theme, Icons.AutoMirrored.Filled.Backspace, "Del Word", onBackspaceWord, Modifier.weight(1f))
                            EditActionButton(theme, Icons.Default.DeleteSweep, "Clear", onClearAllText, Modifier.weight(1f))
                            EditActionButton(theme, Icons.Default.Translate, "Translate", { subTab = 1 }, Modifier.weight(1f))
                        }
                    }

                    // Right column: Select / Copy / Cut / Paste
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.width(114.dp).fillMaxSize()
                    ) {
                        EditActionButton(theme, Icons.Default.SelectAll, "Select All", onSelectAll, Modifier.weight(1f).fillMaxWidth())
                        EditActionButton(theme, Icons.Default.ContentCopy, "Copy", onCopyAll, Modifier.weight(1f).fillMaxWidth())
                        EditActionButton(theme, Icons.Default.ContentCut, "Cut", onCutAll, Modifier.weight(1f).fillMaxWidth())
                        EditActionButton(theme, Icons.Default.ContentPaste, "Paste", onPasteFromClipboard, Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }

            1 -> {
                RealTimeTranslatorContent(
                    theme = theme,
                    currentEditorText = currentEditorText,
                    sourceLang = translatorSourceLang,
                    targetLang = translatorTargetLang,
                    preferFreeGoogle = translatorPreferFreeGoogle,
                    liveBarEnabled = liveTranslateBarEnabled,
                    aiOutput = aiOutput,
                    isLoading = isLoading,
                    errorMessage = errorMessage,
                    onSourceLangChange = onSourceLangChange,
                    onTargetLangChange = onTargetLangChange,
                    onTogglePreferFreeGoogle = onTogglePreferFreeGoogle,
                    onToggleLiveBar = onToggleLiveBar,
                    onTranslate = onTranslate,
                    onInsertOutput = onInsertOutput,
                    onReplaceEditorText = onReplaceEditorText,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }

            else -> {
                // Top Bar Customize: Show/Hide + Reorder tools
                val orderedWithHidden = remember(toolbarOrder) {
                    toolbarOrder + KeyboardPreferences.ALL_TOOLBAR_TOOLS.filter { it !in toolbarOrder }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                ) {
                    Text("Toggle & reorder top bar icons", color = theme.keyText.copy(alpha = 0.7f), fontSize = 11.5.sp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.specialKeyBg)
                            .clickable { onResetToolbarOrder() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", color = theme.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    items(orderedWithHidden, key = { it }) { toolId ->
                        val enabled = toolId in toolbarOrder
                        val visibleIdx = toolbarOrder.indexOf(toolId)
                        val (icon, title) = toolbarToolMeta(toolId)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (enabled) theme.keyBg else theme.specialKeyBg.copy(alpha = 0.5f))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(icon, contentDescription = title, tint = if (enabled) theme.accent else theme.keyText.copy(alpha = 0.4f), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = title,
                                color = if (enabled) theme.keyText else theme.keyText.copy(alpha = 0.45f),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            if (enabled && visibleIdx > 0) {
                                IconButton(
                                    onClick = { onMoveToolbarItem(visibleIdx, visibleIdx - 1) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = theme.keyText, modifier = Modifier.size(15.dp))
                                }
                            }
                            if (enabled && visibleIdx in 0 until toolbarOrder.lastIndex) {
                                IconButton(
                                    onClick = { onMoveToolbarItem(visibleIdx, visibleIdx + 1) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = theme.keyText, modifier = Modifier.size(15.dp))
                                }
                            }
                            IconButton(
                                onClick = { onToggleToolbarItem(toolId) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (enabled) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (enabled) "Hide $title" else "Show $title",
                                    tint = if (enabled) theme.accent else theme.keyText.copy(alpha = 0.45f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditActionButton(
    theme: KeyboardThemeSpec,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(theme.keyBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = theme.accent, modifier = Modifier.size(17.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = theme.keyText, fontSize = 10.5.sp, maxLines = 1)
    }
}

fun toolbarToolMeta(id: String): Pair<ImageVector, String> = when (id) {
    "copilot" -> Icons.Default.AutoAwesome to "Copilot"
    "translate" -> Icons.Default.Translate to "Translate"
    "edit" -> Icons.Default.Edit to "Edit"
    "tone" -> Icons.Default.Tune to "Tone"
    "compose" -> Icons.Default.EditNote to "Compose"
    "emoji" -> Icons.Default.EmojiEmotions to "Emoji"
    "gif" -> Icons.Default.GifBox to "GIF"
    "stickers" -> Icons.AutoMirrored.Filled.StickyNote2 to "Stickers"
    "clipboard" -> Icons.Default.ContentPaste to "Clip"
    "voice" -> Icons.Default.Mic to "Voice"
    "autocorrect" -> Icons.Default.AutoFixHigh to "Autocorrect"
    "theme" -> Icons.Default.Palette to "Theme"
    "resize" -> Icons.Default.Height to "Size"
    "translit" -> Icons.Default.Translate to "Translit (aあ)"
    else -> Icons.Default.AutoAwesome to id.replaceFirstChar { it.uppercase() }
}

