package com.example.ime

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.ai.ComposeFormat
import com.example.ai.ComposeLength
import com.example.ai.RewriteTone
import com.example.ai.SwiftKeyAiRepository
import com.example.ai.TextEnhancement
import com.example.ai.configureAppCheck
import com.example.data.local.ClipboardItemEntity
import com.example.data.local.SwiftKeyLocalRepository
import com.example.data.prefs.KeyboardLayoutMode
import com.example.data.prefs.KeyboardPreferences
import com.example.data.prefs.KeyboardPreferencesRepository
import com.example.data.remote.PinnedClipboardSyncManager
import com.example.keyboard.engine.PredictionAndSwipeEngine
import com.example.keyboard.engine.PredictionResult
import com.example.keyboard.model.LanguageCatalog
import com.example.keyboard.ui.KeyboardCallbacks
import com.example.keyboard.ui.SwiftKeyKeyboardSurface
import com.example.ui.theme.EncodalSwiftKeyTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EncodalImeService :
    InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private lateinit var prefsRepo: KeyboardPreferencesRepository
    private lateinit var localRepo: SwiftKeyLocalRepository
    private lateinit var pinnedClipboardSyncManager: PinnedClipboardSyncManager
    private lateinit var predictionEngine: PredictionAndSwipeEngine
    private val aiRepo by lazy { SwiftKeyAiRepository() }

    private var currentWordBuffer = StringBuilder()
    private var previousCommittedWord: String? = null
    private var lastAutocorrectOriginal: String? = null
    private var lastAutocorrectReplacement: String? = null
    private var predictionsState by mutableStateOf(PredictionResult("The", "I", "Hey"))
    private var currentEditorPreview by mutableStateOf("")
    private var copilotOutput by mutableStateOf("")
    private var copilotLoading by mutableStateOf(false)
    private var copilotError by mutableStateOf<String?>(null)
    private var isVoiceListening by mutableStateOf(false)
    private var predictionJob: Job? = null
    private var previewSyncJob: Job? = null
    private var aiJob: Job? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var latestPrefs: KeyboardPreferences = KeyboardPreferences()

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        configureAppCheck(applicationContext, null)

        prefsRepo = KeyboardPreferencesRepository(applicationContext)
        localRepo = SwiftKeyLocalRepository(applicationContext)
        pinnedClipboardSyncManager = PinnedClipboardSyncManager(applicationContext, localRepo)
        predictionEngine = PredictionAndSwipeEngine(localRepo)
        pinnedClipboardSyncManager.startAutoSyncIfSignedIn(serviceScope)
    }

    override fun onCreateInputView(): View {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@EncodalImeService)
            setViewTreeViewModelStoreOwner(this@EncodalImeService)
            setViewTreeSavedStateRegistryOwner(this@EncodalImeService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)

            setContent {
                val prefs by prefsRepo.preferences.collectAsStateWithLifecycle(initialValue = KeyboardPreferences())
                latestPrefs = prefs
                val clipboardItems by localRepo.clipboardItems.collectAsStateWithLifecycle(initialValue = emptyList())
                val topEmojis by localRepo.topLearnedEmojis.collectAsStateWithLifecycle(initialValue = emptyList())
                val rows = remember(prefs.currentLanguageCode, prefs.keyRowPreset) {
                    val lang = LanguageCatalog.getByCode(prefs.currentLanguageCode)
                    predictionEngine.getLayoutRows(lang.script, prefs.keyRowPreset)
                }
                val callbacks = remember(prefs) { createCallbacks(prefs) }

                EncodalSwiftKeyTheme {
                    SwiftKeyKeyboardSurface(
                        prefs = prefs,
                        predictions = predictionsState,
                        currentEditorText = currentEditorPreview,
                        clipboardItems = clipboardItems,
                        topLearnedEmojis = topEmojis,
                        copilotOutput = copilotOutput,
                        copilotLoading = copilotLoading,
                        copilotError = copilotError,
                        isVoiceListening = isVoiceListening,
                        letterRows = rows,
                        callbacks = callbacks
                    )
                }
            }
        }
        return composeView
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        currentWordBuffer.clear()
        pinnedClipboardSyncManager.startAutoSyncIfSignedIn(serviceScope)
        syncEditorPreview()
        refreshPredictions()
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        serviceScope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }

    private fun createCallbacks(prefs: KeyboardPreferences): KeyboardCallbacks = KeyboardCallbacks(
        onKeyText = { ch ->
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            lastAutocorrectOriginal = null
            lastAutocorrectReplacement = null
            val isSinglePunct = ch.length == 1 && (
                ch[0] == ',' || ch[0] == '.' || ch[0] == '!' ||
                    ch[0] == '?' || ch[0] == ';' || ch[0] == ':'
                )
            val textToCommit = if (prefs.autoSpaceAfterPunctuation && isSinglePunct) {
                val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
                if (!before.endsWith(" ")) "$ch " else ch
            } else ch
            ic.commitText(textToCommit, 1)
            if (ch.length == 1 && ch[0].isLetterOrDigit()) {
                currentWordBuffer.append(ch)
            } else {
                commitWordAndLearn(prefs.currentLanguageCode, prefs.incognitoMode)
            }
            scheduleEditorPreviewSync(immediate = false)
            refreshPredictions(prefs)
        },
        onBackspace = {
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            val orig = lastAutocorrectOriginal
            val repl = lastAutocorrectReplacement
            if (prefs.undoAutocorrectOnBackspace && orig != null && repl != null) {
                val before = ic.getTextBeforeCursor(repl.length + 2, 0)?.toString().orEmpty()
                if (before.endsWith(repl)) {
                    ic.deleteSurroundingText(repl.length, 0)
                    ic.commitText(orig, 1)
                    currentWordBuffer.clear()
                    currentWordBuffer.append(orig)
                    lastAutocorrectOriginal = null
                    lastAutocorrectReplacement = null
                    scheduleEditorPreviewSync(immediate = false)
                    refreshPredictions(prefs)
                    return@KeyboardCallbacks
                }
            }
            lastAutocorrectOriginal = null
            lastAutocorrectReplacement = null
            ic.deleteSurroundingText(1, 0)
            if (currentWordBuffer.isNotEmpty()) {
                currentWordBuffer.deleteCharAt(currentWordBuffer.lastIndex)
            }
            scheduleEditorPreviewSync(immediate = false)
            refreshPredictions(prefs)
        },
        onBackspaceWord = {
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            lastAutocorrectOriginal = null
            lastAutocorrectReplacement = null
            val before = ic.getTextBeforeCursor(80, 0)?.toString().orEmpty()
            if (before.isNotEmpty()) {
                var i = before.length
                while (i > 0 && before[i - 1].isWhitespace()) {
                    i--
                }
                if (i > 0) {
                    val isWordChar = before[i - 1].isLetterOrDigit() || before[i - 1] == '\''
                    if (isWordChar) {
                        while (i > 0 && (before[i - 1].isLetterOrDigit() || before[i - 1] == '\'')) {
                            i--
                        }
                    } else {
                        i--
                    }
                }
                val delCount = (before.length - i).coerceAtLeast(1)
                ic.deleteSurroundingText(delCount, 0)
            } else {
                ic.deleteSurroundingText(1, 0)
            }
            currentWordBuffer.clear()
            scheduleEditorPreviewSync(immediate = false)
            refreshPredictions(prefs)
        },
        onEnter = {
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            lastAutocorrectOriginal = null
            lastAutocorrectReplacement = null
            commitWordAndLearn(prefs.currentLanguageCode, prefs.incognitoMode)
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
            scheduleEditorPreviewSync(immediate = false)
            refreshPredictions(prefs)
        },
        onSpace = {
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            val before2 = if (prefs.doubleSpacePeriod) {
                ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
            } else ""
            if (prefs.doubleSpacePeriod && before2.endsWith(" ") && !before2.endsWith(". ") && before2.length >= 2) {
                lastAutocorrectOriginal = null
                lastAutocorrectReplacement = null
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                scheduleEditorPreviewSync(immediate = false)
                refreshPredictions(prefs)
                return@KeyboardCallbacks
            }
            if (currentWordBuffer.isEmpty() && prefs.quickPredictionInsert && predictionsState.center.isNotBlank()) {
                val repl = "${predictionsState.center} "
                ic.commitText(repl, 1)
                lastAutocorrectOriginal = ""
                lastAutocorrectReplacement = repl
                currentWordBuffer.append(predictionsState.center)
                commitWordAndLearn(prefs.currentLanguageCode, prefs.incognitoMode)
            } else if (prefs.autoCorrectEnabled && predictionsState.isAutocorrectCenter && currentWordBuffer.isNotEmpty()) {
                val orig = currentWordBuffer.toString()
                val repl = "${predictionsState.center} "
                ic.deleteSurroundingText(orig.length, 0)
                ic.commitText(repl, 1)
                lastAutocorrectOriginal = orig
                lastAutocorrectReplacement = repl
                currentWordBuffer.clear()
                currentWordBuffer.append(predictionsState.center)
                commitWordAndLearn(prefs.currentLanguageCode, prefs.incognitoMode)
            } else {
                lastAutocorrectOriginal = null
                lastAutocorrectReplacement = null
                commitWordAndLearn(prefs.currentLanguageCode, prefs.incognitoMode)
                ic.commitText(" ", 1)
            }
            scheduleEditorPreviewSync(immediate = false)
            refreshPredictions(prefs)
        },
        onPredictionClick = { word ->
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            lastAutocorrectOriginal = null
            lastAutocorrectReplacement = null
            if (currentWordBuffer.isNotEmpty()) {
                ic.deleteSurroundingText(currentWordBuffer.length, 0)
            }
            ic.commitText("$word ", 1)
            currentWordBuffer.clear()
            currentWordBuffer.append(word)
            commitWordAndLearn(prefs.currentLanguageCode, prefs.incognitoMode)
            if (!prefs.incognitoMode) {
                serviceScope.launch { prefsRepo.incrementTypingStats(wordsDelta = 1, savedKeysDelta = (word.length - 1).coerceAtLeast(1)) }
            }
            scheduleEditorPreviewSync(immediate = false)
            refreshPredictions(prefs)
        },
        onEmojiClick = { emoji ->
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            ic.commitText(emoji, 1)
            val prev = previousCommittedWord
            if (!prefs.incognitoMode) {
                serviceScope.launch { localRepo.recordEmojiUsed(emoji, prev) }
            }
        },
        onStickerClick = { sticker ->
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            ic.commitText("${sticker.emojiHero} ${sticker.captionText} ${sticker.secondaryEmojis}", 1)
        },
        onSwipePathFinished = { points ->
            serviceScope.launch {
                val matches = predictionEngine.matchSwipePath(points, prefs.activeLanguageCodes)
                val best = matches.firstOrNull() ?: return@launch
                currentInputConnection?.commitText("$best ", 1)
                currentWordBuffer.clear()
                previousCommittedWord = best
                if (!prefs.incognitoMode) {
                    localRepo.recordTypedWord(best, previousCommittedWord, prefs.currentLanguageCode)
                    prefsRepo.incrementTypingStats(wordsDelta = 1, swipesDelta = 1, savedKeysDelta = best.length)
                }
                if (prefs.showPredictionsAfterFlow) {
                    predictionsState = PredictionResult(
                        left = matches.getOrElse(1) { best },
                        center = best,
                        right = matches.getOrElse(2) { "The" }
                    )
                }
                syncEditorPreview()
            }
        },
        onCycleLanguage = {
            serviceScope.launch { prefsRepo.cycleNextLanguage() }
        },
        onVoiceClick = {
            startVoiceInput()
        },
        onArrowKey = { dir ->
            val code = when (dir) {
                0 -> KeyEvent.KEYCODE_DPAD_LEFT
                1 -> KeyEvent.KEYCODE_DPAD_UP
                2 -> KeyEvent.KEYCODE_DPAD_DOWN
                else -> KeyEvent.KEYCODE_DPAD_RIGHT
            }
            sendDownUpKeyEvents(code)
        },
        onOpenThemesHub = {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra("open_tab", "themes")
            }
            startActivity(intent)
        },
        onAskCopilot = { prompt ->
            configureAppCheck(applicationContext, null)
            runAiFlow { aiRepo.streamCopilotChat(emptyList(), prompt) }
        },
        onRewriteTone = { text, tone ->
            configureAppCheck(applicationContext, null)
            val langName = LanguageCatalog.getByCode(prefs.currentLanguageCode).displayName
            runAiFlow { aiRepo.streamToneRewrite(text, tone, langName) }
        },
        onEnhanceText = { text, enhancement ->
            configureAppCheck(applicationContext, null)
            val langName = LanguageCatalog.getByCode(prefs.currentLanguageCode).displayName
            runAiFlow { aiRepo.streamTextEnhancement(text, enhancement, langName) }
        },
        onComposeDraft = { topic, tone ->
            configureAppCheck(applicationContext, null)
            val langName = LanguageCatalog.getByCode(prefs.currentLanguageCode).displayName
            runAiFlow {
                aiRepo.streamComposeDraft(topic, tone, ComposeFormat.MESSAGE, ComposeLength.SHORT, langName)
            }
        },
        onComposeDraftWithFormat = { topic, tone, format ->
            configureAppCheck(applicationContext, null)
            val langName = LanguageCatalog.getByCode(prefs.currentLanguageCode).displayName
            runAiFlow {
                aiRepo.streamComposeDraft(topic, tone, format, ComposeLength.SHORT, langName)
            }
        },
        onCopyText = { text ->
            if (text.isNotBlank()) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Encodal SwiftKey", text))
                if (!prefs.incognitoMode) {
                    serviceScope.launch { localRepo.saveClipboardText(text) }
                }
            }
        },
        onTranslateText = { text, sourceLang, targetLang, preferFreeGoogle ->
            if (text.isBlank()) {
                aiJob?.cancel()
                copilotLoading = false
                copilotError = null
                copilotOutput = ""
            } else {
                runAiFlow(preservePreviousOutput = true) {
                    aiRepo.streamTranslation(text, sourceLang, targetLang, preferFreeGoogle)
                }
            }
        },
        onReplaceEditorText = { newText ->
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            val before = ic.getTextBeforeCursor(2000, 0)?.length ?: 0
            val after = ic.getTextAfterCursor(2000, 0)?.length ?: 0
            ic.deleteSurroundingText(before, after)
            ic.commitText(newText, 1)
            syncEditorPreview()
        },
        onSelectAll = {
            currentInputConnection?.performContextMenuAction(android.R.id.selectAll)
        },
        onCopyAll = {
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            val selected = ic.getSelectedText(0)?.toString()
            val text = if (!selected.isNullOrBlank()) selected else ic.getTextBeforeCursor(2000, 0)?.toString().orEmpty()
            ic.performContextMenuAction(android.R.id.copy)
            if (text.isNotBlank()) {
                serviceScope.launch { localRepo.saveClipboardText(text) }
            }
        },
        onCutAll = {
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            val selected = ic.getSelectedText(0)?.toString()
            val text = if (!selected.isNullOrBlank()) selected else ic.getTextBeforeCursor(2000, 0)?.toString().orEmpty()
            val performed = ic.performContextMenuAction(android.R.id.cut)
            if (!performed || selected.isNullOrBlank()) {
                val before = ic.getTextBeforeCursor(2000, 0)?.length ?: 0
                val after = ic.getTextAfterCursor(2000, 0)?.length ?: 0
                if (before + after > 0) ic.deleteSurroundingText(before, after)
            }
            if (text.isNotBlank()) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Encodal SwiftKey", text))
                serviceScope.launch { localRepo.saveClipboardText(text) }
            }
            syncEditorPreview()
        },
        onMoveCursorHome = { sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_HOME) },
        onMoveCursorEnd = { sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_END) },
        onMoveToolbarItem = { from, to ->
            serviceScope.launch { prefsRepo.moveToolbarItem(from, to) }
        },
        onToggleToolbarItem = { toolId ->
            serviceScope.launch { prefsRepo.toggleToolbarItem(toolId) }
        },
        onResetToolbarOrder = {
            serviceScope.launch { prefsRepo.resetToolbarOrder() }
        },
        onPasteClipboard = { text ->
            currentInputConnection?.commitText(text, 1)
            syncEditorPreview()
        },
        onToggleClipboardPin = { clip ->
            serviceScope.launch {
                val updated = localRepo.toggleClipboardPin(clip.id, clip.isPinned)
                if (updated != null) {
                    pinnedClipboardSyncManager.pushClipboardPinChange(updated)
                }
            }
        },
        onDeleteClipboard = { clip ->
            serviceScope.launch {
                localRepo.deleteClipboardItem(clip.id)
                pinnedClipboardSyncManager.pushClipboardDeleted(clip)
            }
        },
        onClearUnpinnedClipboard = {
            serviceScope.launch { localRepo.clearUnpinnedClipboard() }
        },
        onHeightChange = { h ->
            serviceScope.launch { prefsRepo.setHeightScale(h) }
        },
        onResizeDimensions = { h, w, offset ->
            serviceScope.launch { prefsRepo.setKeyboardSizeAndPosition(h, w, offset) }
        },
        onResetResizeDimensions = {
            serviceScope.launch { prefsRepo.resetKeyboardSizeAndPosition() }
        },
        onLayoutChange = { mode ->
            serviceScope.launch { prefsRepo.setLayoutMode(mode) }
        },
        onKeyRowPresetChange = { preset ->
            serviceScope.launch { prefsRepo.setKeyRowPreset(preset) }
        },
        onToggleNumberRow = {
            serviceScope.launch { prefsRepo.updateTypingToggles(showNumberRow = !prefs.showNumberRow) }
        },
        onToggleArrows = {
            serviceScope.launch { prefsRepo.updateTypingToggles(showArrowKeys = !prefs.showArrowKeys) }
        },
        onToggleQuickEmojiStrip = {
            serviceScope.launch { prefsRepo.updateTypingToggles(showQuickEmojiStrip = !prefs.showQuickEmojiStrip) }
        },
        onToggleTransliteration = {
            serviceScope.launch {
                prefsRepo.updateTypingToggles(transliterationEnabled = !prefs.transliterationEnabled)
            }
        },
        onToggleIncognito = {
            serviceScope.launch {
                prefsRepo.updateTypingToggles(incognitoMode = !prefs.incognitoMode)
            }
        },
        onAddCustomWord = { word ->
            val clean = word.trim()
            if (clean.length >= 2 && !prefs.incognitoMode) {
                serviceScope.launch {
                    localRepo.recordTypedWord(clean, null, prefs.currentLanguageCode, isSlangOrNickname = true)
                    predictionEngine.invalidateLearnedCache()
                    refreshPredictions(prefs)
                }
            }
        },
        onOpenSettings = {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra("open_tab", "settings")
            }
            startActivity(intent)
        },
        onOpenLanguages = {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra("open_tab", "languages")
            }
            startActivity(intent)
        },
        onOpenAccount = {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra("open_tab", "settings")
            }
            startActivity(intent)
        }
    )

    private fun commitWordAndLearn(langCode: String, incognito: Boolean = false) {
        val word = currentWordBuffer.toString().trim()
        if (word.length >= 2) {
            val prev = previousCommittedWord
            previousCommittedWord = word
            if (!incognito) {
                serviceScope.launch {
                    localRepo.recordTypedWord(word, prev, langCode)
                    predictionEngine.invalidateLearnedCache()
                    prefsRepo.incrementTypingStats(wordsDelta = 1)
                }
            }
        }
        currentWordBuffer.clear()
    }

    private fun refreshPredictions(prefs: KeyboardPreferences? = null) {
        val activePrefs = prefs ?: latestPrefs
        val token = currentWordBuffer.toString()
        val prev = previousCommittedWord
        val activeLangs = activePrefs.activeLanguageCodes
        val currentLangCode = activePrefs.currentLanguageCode
        val autoCorrect = activePrefs.autoCorrectEnabled
        val translit = activePrefs.transliterationEnabled
        predictionJob?.cancel()
        predictionJob = serviceScope.launch {
            val next = withContext(Dispatchers.Default) {
                predictionEngine.predict(
                    currentToken = token,
                    previousWord = prev,
                    activeLanguageCodes = activeLangs,
                    autoCorrectEnabled = autoCorrect,
                    transliterationEnabled = translit,
                    currentLanguageCode = currentLangCode
                )
            }
            predictionsState = next

            if (token.length >= 2 && activeLangs.size > 1) {
                val primaryPrefix = currentLangCode.substringBefore("_").lowercase()
                val secondaryCode = activeLangs.firstOrNull {
                    it.substringBefore("_").lowercase() != primaryPrefix
                } ?: return@launch
                val secondaryPrefixes = activeLangs
                    .map { it.substringBefore("_").lowercase() }
                    .filter { it != primaryPrefix }
                    .distinct()
                if (!predictionEngine.hasBilingualMatchForToken(token, secondaryPrefixes, primaryPrefix)) {
                    val sourceName = LanguageCatalog.getByCode(currentLangCode).displayName
                    val targetName = LanguageCatalog.getByCode(secondaryCode).displayName
                    val instantCached = aiRepo.getCachedWordTranslation(token, targetName)
                    if (instantCached != null &&
                        !instantCached.equals(next.center, ignoreCase = true) &&
                        !instantCached.equals(next.left, ignoreCase = true)
                    ) {
                        predictionsState = next.copy(right = instantCached)
                    } else {
                        delay(220L)
                        val translated = aiRepo.translateSingleWordCached(token, targetName, sourceName)
                        if (!translated.isNullOrBlank() &&
                            !translated.equals(next.center, ignoreCase = true) &&
                            !translated.equals(next.left, ignoreCase = true)
                        ) {
                            predictionsState = next.copy(right = translated)
                        }
                    }
                }
            }
        }
    }

    private fun scheduleEditorPreviewSync(immediate: Boolean = false) {
        previewSyncJob?.cancel()
        if (immediate) {
            syncEditorPreview()
            return
        }
        previewSyncJob = serviceScope.launch {
            delay(150L)
            syncEditorPreview()
        }
    }

    private fun syncEditorPreview() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(400, 0)?.toString().orEmpty()
        val after = ic.getTextAfterCursor(200, 0)?.toString().orEmpty()
        currentEditorPreview = before + after
    }

    private fun runAiFlow(
        preservePreviousOutput: Boolean = false,
        streamProvider: () -> kotlinx.coroutines.flow.Flow<String>
    ) {
        aiJob?.cancel()
        aiJob = serviceScope.launch {
            copilotLoading = true
            copilotError = null
            if (!preservePreviousOutput) {
                copilotOutput = ""
            }
            try {
                streamProvider().collectLatest { text ->
                    copilotOutput = text
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("EncodalImeService", "IME Copilot failed", e)
                copilotError = e.localizedMessage ?: "AI request failed."
            } finally {
                copilotLoading = false
            }
        }
    }

    private fun startVoiceInput() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            copilotError = "Speech recognition is not available on this device."
            return
        }
        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { isVoiceListening = true }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { isVoiceListening = false }
                    override fun onError(error: Int) { isVoiceListening = false }
                    override fun onResults(results: Bundle?) {
                        isVoiceListening = false
                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!spoken.isNullOrBlank()) {
                            currentInputConnection?.commitText("$spoken ", 1)
                            syncEditorPreview()
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            }
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            isVoiceListening = false
            Log.e("EncodalImeService", "Voice input error", e)
        }
    }
}
