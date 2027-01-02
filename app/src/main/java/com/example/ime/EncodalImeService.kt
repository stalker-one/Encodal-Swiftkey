package com.example.ime

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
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
import com.example.ai.ensureAppCheckConfigured
import com.example.data.local.ClipboardItemEntity
import com.example.data.local.SwiftKeyLocalRepository
import com.example.data.prefs.KeyboardLayoutMode
import com.example.data.prefs.KeyboardPreferences
import com.example.data.prefs.KeyboardPreferencesRepository
import com.example.data.prefs.SpacebarBehavior
import com.example.data.remote.PinnedClipboardSyncManager
import com.example.keyboard.engine.GrammarSuggestion
import com.example.keyboard.engine.InlineGrammarEngine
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
import java.io.File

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
    private var lastSwipedWordWithSpace: String? = null
    private var activeEditorInfo: EditorInfo? = null
    private var isSensitiveField by mutableStateOf(false)
    private var isNoLearningField by mutableStateOf(false)
    private var predictionsState by mutableStateOf(PredictionResult("The", "I", "Hey"))
    private var currentEditorPreview by mutableStateOf("")
    private var copilotOutput by mutableStateOf("")
    private var copilotLoading by mutableStateOf(false)
    private var copilotError by mutableStateOf<String?>(null)
    private var multiToneOutput by mutableStateOf<Map<RewriteTone, String>>(emptyMap())
    private var multiToneLoading by mutableStateOf(false)
    private var isVoiceListening by mutableStateOf(false)
    private var ramblerStage by mutableStateOf(RamblerDictationStage.IDLE)
    private var liveVoiceTranscript by mutableStateOf("")
    private var liveFillersRemovedCount by mutableStateOf(0)
    private var liveRemovedFillers by mutableStateOf<List<String>>(emptyList())
    private var voiceRmsLevel by mutableStateOf(0f)
    private var voiceErrorHint by mutableStateOf<String?>(null)
    private var pendingVoicePolish by mutableStateOf<String?>(null)
    private var grammarSuggestion by mutableStateOf<GrammarSuggestion?>(null)
    private var canUndoGrammar by mutableStateOf(false)
    private val editHistory = com.example.ime.TextEditHistory()
    private var canUndoEdit by mutableStateOf(false)
    private var canRedoEdit by mutableStateOf(false)
    private var spellingCandidates by mutableStateOf<List<String>>(emptyList())
    private val dismissedGrammarKeys = mutableSetOf<String>()
    private var lastGrammarUndoOriginal: String? = null
    private var lastGrammarUndoReplacement: String? = null
    private var lastGrammarUndoStartIndex: Int = 0
    private var inlineCheckJob: Job? = null
    private var voicePolishJob: Job? = null
    private var predictionJob: Job? = null
    private var previewSyncJob: Job? = null
    private var aiJob: Job? = null
    private var statsFlushJob: Job? = null
    private var pendingWordsDelta = 0
    private var pendingSwipesDelta = 0
    private var pendingSavedKeysDelta = 0
    private var speechRecognizer: SpeechRecognizer? = null
    private val voiceRotationGrace = VoiceRotationGraceController()
    private var latestPrefs: KeyboardPreferences = KeyboardPreferences()
    private var recentCopiedText by mutableStateOf<String?>(null)
    private var clipboardManager: ClipboardManager? = null
    private val primaryClipListener = ClipboardManager.OnPrimaryClipChangedListener {
        refreshRecentCopiedClip(saveToHistoryIfAllowed = true)
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        ensureAppCheckConfigured(applicationContext)

        prefsRepo = KeyboardPreferencesRepository(applicationContext)
        localRepo = SwiftKeyLocalRepository(applicationContext)
        pinnedClipboardSyncManager = PinnedClipboardSyncManager(applicationContext, localRepo) {
            if (::predictionEngine.isInitialized) {
                predictionEngine.invalidateLearnedCache()
                refreshPredictions()
            }
        }
        predictionEngine = PredictionAndSwipeEngine(localRepo)
        serviceScope.launch(Dispatchers.IO) {
            predictionEngine.warmUp()
        }
        pinnedClipboardSyncManager.startAutoSyncIfSignedIn(serviceScope)
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        runCatching { clipboardManager?.addPrimaryClipChangedListener(primaryClipListener) }
    }

    override fun onCreateInputView(): View {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        window?.window?.let { win ->
            WindowCompat.setDecorFitsSystemWindows(win, false)
            win.decorView.setViewTreeLifecycleOwner(this)
            win.decorView.setViewTreeViewModelStoreOwner(this)
            win.decorView.setViewTreeSavedStateRegistryOwner(this)
        }

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@EncodalImeService)
            setViewTreeViewModelStoreOwner(this@EncodalImeService)
            setViewTreeSavedStateRegistryOwner(this@EncodalImeService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)

            setContent {
                val prefs by prefsRepo.preferences.collectAsStateWithLifecycle(initialValue = KeyboardPreferences())
                latestPrefs = prefs
                LaunchedEffect(prefs.blockedPredictionWords) {
                    predictionEngine.setBlockedWords(prefs.blockedPredictionWords)
                }
                val clipboardItems by localRepo.clipboardItems.collectAsStateWithLifecycle(initialValue = emptyList())
                val displayClipboardItems = remember(clipboardItems, prefs.clipboardSortOrder) {
                    when (prefs.clipboardSortOrder) {
                        "oldest" -> clipboardItems.sortedWith(compareBy<com.example.data.local.ClipboardItemEntity> { it.createdAt }.thenBy { it.id })
                        "pinned" -> clipboardItems.sortedWith(compareByDescending<com.example.data.local.ClipboardItemEntity> { it.isPinned }.thenByDescending { it.createdAt }.thenByDescending { it.id })
                        else -> clipboardItems.sortedWith(compareByDescending<com.example.data.local.ClipboardItemEntity> { it.createdAt }.thenByDescending { it.id })
                    }
                }
                val topEmojis by localRepo.topLearnedEmojis.collectAsStateWithLifecycle(initialValue = emptyList())
                val aiCreations by localRepo.aiCreations.collectAsStateWithLifecycle(initialValue = emptyList())
                val rows = remember(prefs.currentLanguageCode, prefs.keyRowPreset) {
                    val lang = LanguageCatalog.getByCode(prefs.currentLanguageCode)
                    predictionEngine.getLayoutRows(lang.script, prefs.keyRowPreset)
                }
                val callbacks = remember { createCallbacks() }

                EncodalSwiftKeyTheme(dynamicColor = prefs.dynamicColorEnabled) {
                    SwiftKeyKeyboardSurface(
                        prefs = prefs,
                        predictions = predictionsState,
                        currentEditorText = currentEditorPreview,
                        clipboardItems = displayClipboardItems,
                        topLearnedEmojis = topEmojis,
                        copilotOutput = copilotOutput,
                        copilotLoading = copilotLoading,
                        copilotError = copilotError,
                        multiToneOutputs = multiToneOutput,
                        multiToneLoading = multiToneLoading,
                        isVoiceListening = isVoiceListening,
                        isVoiceRefining = ramblerStage == RamblerDictationStage.REFINING,
                        liveVoiceTranscript = liveVoiceTranscript,
                        liveFillersRemovedCount = liveFillersRemovedCount,
                        liveRemovedFillers = liveRemovedFillers,
                        voiceRmsLevel = voiceRmsLevel,
                        voiceErrorHint = voiceErrorHint,
                        pendingVoicePolish = pendingVoicePolish,
                        grammarSuggestion = grammarSuggestion,
                        canUndoGrammar = canUndoGrammar,
                        canUndoEdit = canUndoEdit,
                        canRedoEdit = canRedoEdit,
                        spellingCandidates = spellingCandidates,
                        recentCopiedText = if (isSensitiveField || prefs.incognitoMode) null else recentCopiedText,
                        letterRows = rows,
                        callbacks = callbacks,
                        isSystemImeHost = true,
                        isSensitiveField = isSensitiveField,
                        aiCreations = aiCreations,
                        onDismissKeyboard = { requestHideSelf(0) }
                    )
                }
            }
        }
        return composeView
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        activeEditorInfo = editorInfo
        editHistory.clear()
        canUndoEdit = false
        canRedoEdit = false
        val privacy = RichContentCommitHelper.inspectEditorPrivacy(editorInfo)
        isSensitiveField = privacy.isPasswordField
        isNoLearningField = privacy.isNoPersonalizedLearning
        currentWordBuffer.clear()
        lastAutocorrectOriginal = null
        lastAutocorrectReplacement = null
        lastSwipedWordWithSpace = null
        if (isSensitiveField) {
            aiJob?.cancel()
            inlineCheckJob?.cancel()
            copilotOutput = ""
            copilotError = null
            copilotLoading = false
            grammarSuggestion = null
            spellingCandidates = emptyList()
            canUndoGrammar = false
            pendingVoicePolish = null
            recentCopiedText = null
        }
        if ((isVoiceListening || ramblerStage == RamblerDictationStage.REFINING) && !voiceRotationGrace.shouldPreserveSession()) {
            releaseVoiceRecognizer()
        }
        predictionEngine.invalidateShortcutsCache()
        pinnedClipboardSyncManager.startAutoSyncIfSignedIn(serviceScope)
        if (!isSensitiveField && !isNoLearningField && !latestPrefs.incognitoMode) {
            if (latestPrefs.rememberCopiedItems) {
                serviceScope.launch {
                    runCatching { localRepo.pruneExpiredUnpinnedClipboard(latestPrefs.clipboardRetentionHours) }
                }
            }
            refreshRecentCopiedClip(saveToHistoryIfAllowed = true)
        } else {
            recentCopiedText = null
        }
        syncEditorPreview()
        refreshPredictions()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        val activeVoice = isVoiceListening || ramblerStage == RamblerDictationStage.LISTENING || ramblerStage == RamblerDictationStage.REFINING
        voiceRotationGrace.onConfigurationChanged(isListeningOrFinishing = activeVoice)
        super.onConfigurationChanged(newConfig)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        flushTypingStatsAsync()
        val activeVoice = isVoiceListening || ramblerStage == RamblerDictationStage.REFINING
        if (activeVoice && !voiceRotationGrace.shouldPreserveSession()) {
            releaseVoiceRecognizer()
        }
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        runCatching { clipboardManager?.removePrimaryClipChangedListener(primaryClipListener) }
        flushTypingStatsBlockingSafe()
        voiceRotationGrace.clear()
        releaseVoiceRecognizer()
        serviceScope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }

    private fun releaseVoiceRecognizer(cancelPolishJob: Boolean = true) {
        isVoiceListening = false
        if (cancelPolishJob) {
            voicePolishJob?.cancel()
            voicePolishJob = null
            ramblerStage = RamblerDictationStage.IDLE
            liveVoiceTranscript = ""
            liveFillersRemovedCount = 0
            liveRemovedFillers = emptyList()
        }
        voiceRmsLevel = 0f
        runCatching { speechRecognizer?.cancel() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }

    private fun refreshRecentCopiedClip(saveToHistoryIfAllowed: Boolean) {
        if (isSensitiveField || isNoLearningField || latestPrefs.incognitoMode) {
            recentCopiedText = null
            return
        }
        val copied = SystemClipboardMonitor.readCurrentCopiedTextOrLink(this)
        recentCopiedText = copied
        if (saveToHistoryIfAllowed && latestPrefs.rememberCopiedItems && !copied.isNullOrBlank()) {
            serviceScope.launch {
                localRepo.saveClipboardText(copied)
            }
        }
    }

    private fun queueTypingStats(wordsDelta: Int = 0, swipesDelta: Int = 0, savedKeysDelta: Int = 0) {
        pendingWordsDelta += wordsDelta
        pendingSwipesDelta += swipesDelta
        pendingSavedKeysDelta += savedKeysDelta
        statsFlushJob?.cancel()
        statsFlushJob = serviceScope.launch {
            delay(2500L)
            flushTypingStatsNow()
        }
    }

    private suspend fun flushTypingStatsNow() {
        val w = pendingWordsDelta
        val s = pendingSwipesDelta
        val k = pendingSavedKeysDelta
        if (w == 0 && s == 0 && k == 0) return
        pendingWordsDelta = 0
        pendingSwipesDelta = 0
        pendingSavedKeysDelta = 0
        runCatching {
            prefsRepo.incrementTypingStats(wordsDelta = w, swipesDelta = s, savedKeysDelta = k)
        }
    }

    private fun flushTypingStatsAsync() {
        val w = pendingWordsDelta
        val s = pendingSwipesDelta
        val k = pendingSavedKeysDelta
        if (w == 0 && s == 0 && k == 0) return
        pendingWordsDelta = 0
        pendingSwipesDelta = 0
        pendingSavedKeysDelta = 0
        statsFlushJob?.cancel()
        serviceScope.launch {
            runCatching { prefsRepo.incrementTypingStats(wordsDelta = w, swipesDelta = s, savedKeysDelta = k) }
        }
    }

    private fun flushTypingStatsBlockingSafe() {
        val w = pendingWordsDelta
        val s = pendingSwipesDelta
        val k = pendingSavedKeysDelta
        if (w == 0 && s == 0 && k == 0) return
        pendingWordsDelta = 0
        pendingSwipesDelta = 0
        pendingSavedKeysDelta = 0
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { prefsRepo.incrementTypingStats(wordsDelta = w, swipesDelta = s, savedKeysDelta = k) }
        }
    }

    private fun createCallbacks(): KeyboardCallbacks = KeyboardCallbacks(
        onKeyText = { ch ->
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            lastAutocorrectOriginal = null
            lastAutocorrectReplacement = null
            lastSwipedWordWithSpace = null
            val prefs = latestPrefs
            val effectivePrivate = prefs.incognitoMode || isSensitiveField || isNoLearningField
            val isSinglePunct = ch.length == 1 && (
                ch[0] == ',' || ch[0] == '.' || ch[0] == '!' ||
                    ch[0] == '?' || ch[0] == ';' || ch[0] == ':'
                )
            val textToCommit = if (!isSensitiveField && prefs.autoSpaceAfterPunctuation && isSinglePunct) {
                val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
                if (!before.endsWith(" ")) "$ch " else ch
            } else ch
            trackEditorEdit(ic) { ic.commitText(textToCommit, 1) }
            if (ch.length == 1 && ch[0].isLetterOrDigit()) {
                currentWordBuffer.append(ch)
            } else {
                commitWordAndLearn(prefs.currentLanguageCode, effectivePrivate)
            }
            scheduleEditorPreviewSync(immediate = false)
            refreshPredictions(prefs)
        },
        onBackspace = {
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            val prefs = latestPrefs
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
            trackEditorEdit(ic) { ic.deleteSurroundingText(1, 0) }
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
            refreshPredictions(latestPrefs)
        },
        onEnter = {
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            val prefs = latestPrefs
            lastAutocorrectOriginal = null
            lastAutocorrectReplacement = null
            val effectivePrivate = prefs.incognitoMode || isSensitiveField || isNoLearningField
            commitWordAndLearn(prefs.currentLanguageCode, effectivePrivate)
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
            scheduleEditorPreviewSync(immediate = false)
            refreshPredictions(prefs)
        },
        onSpace = {
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            val prefs = latestPrefs
            lastSwipedWordWithSpace = null
            val effectivePrivate = prefs.incognitoMode || isSensitiveField || isNoLearningField
            val before2 = if (!isSensitiveField && prefs.doubleSpacePeriod) {
                ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
            } else ""
            if (!isSensitiveField && prefs.doubleSpacePeriod && before2.endsWith(" ") && !before2.endsWith(". ") && before2.length >= 2) {
                lastAutocorrectOriginal = null
                lastAutocorrectReplacement = null
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                scheduleEditorPreviewSync(immediate = false)
                refreshPredictions(prefs)
                return@KeyboardCallbacks
            }
            val allowInsertPrediction = !isSensitiveField &&
                (prefs.quickPredictionInsert || prefs.spacebarBehavior == SpacebarBehavior.INSERT_PREDICTION)
            val allowAutocorrect = !isSensitiveField &&
                prefs.autoCorrectEnabled &&
                prefs.spacebarBehavior != SpacebarBehavior.PLAIN_SPACE

            if (currentWordBuffer.isEmpty() && allowInsertPrediction && predictionsState.center.isNotBlank()) {
                val repl = "${predictionsState.center} "
                ic.commitText(repl, 1)
                lastAutocorrectOriginal = ""
                lastAutocorrectReplacement = repl
                currentWordBuffer.append(predictionsState.center)
                commitWordAndLearn(prefs.currentLanguageCode, effectivePrivate)
            } else if (allowAutocorrect && predictionsState.isAutocorrectCenter && currentWordBuffer.isNotEmpty()) {
                val orig = currentWordBuffer.toString()
                val repl = "${predictionsState.center} "
                ic.deleteSurroundingText(orig.length, 0)
                ic.commitText(repl, 1)
                lastAutocorrectOriginal = orig
                lastAutocorrectReplacement = repl
                currentWordBuffer.clear()
                currentWordBuffer.append(predictionsState.center)
                commitWordAndLearn(prefs.currentLanguageCode, effectivePrivate)
            } else {
                lastAutocorrectOriginal = null
                lastAutocorrectReplacement = null
                commitWordAndLearn(prefs.currentLanguageCode, effectivePrivate)
                ic.commitText(" ", 1)
            }
            scheduleEditorPreviewSync(immediate = false)
            refreshPredictions(prefs)
        },
        onPredictionClick = { word ->
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            val prefs = latestPrefs
            val effectivePrivate = prefs.incognitoMode || isSensitiveField || isNoLearningField
            lastAutocorrectOriginal = null
            lastAutocorrectReplacement = null
            if (currentWordBuffer.isNotEmpty()) {
                ic.deleteSurroundingText(currentWordBuffer.length, 0)
            } else {
                val swiped = lastSwipedWordWithSpace
                if (swiped != null) {
                    val before = ic.getTextBeforeCursor(swiped.length + 2, 0)?.toString().orEmpty()
                    if (before.endsWith(swiped)) {
                        ic.deleteSurroundingText(swiped.length, 0)
                    }
                }
            }
            lastSwipedWordWithSpace = null
            ic.commitText("$word ", 1)
            currentWordBuffer.clear()
            currentWordBuffer.append(word)
            commitWordAndLearn(prefs.currentLanguageCode, effectivePrivate)
            if (!effectivePrivate) {
                queueTypingStats(savedKeysDelta = (word.length - 1).coerceAtLeast(1))
            }
            scheduleEditorPreviewSync(immediate = false)
            refreshPredictions(prefs)
        },
        onEmojiClick = { emoji ->
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            trackEditorEdit(ic) { ic.commitText(emoji, 1) }
            val prev = previousCommittedWord
            if (!latestPrefs.incognitoMode && !isSensitiveField && !isNoLearningField) {
                predictionEngine.noteEmojiUsed(emoji, prev)
                serviceScope.launch { localRepo.recordEmojiUsed(emoji, prev) }
            }
        },
        onStickerClick = { sticker ->
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            val committedRich = RichContentCommitHelper.commitStickerImageIfSupported(
                context = applicationContext,
                ic = ic,
                editorInfo = activeEditorInfo,
                sticker = sticker
            )
            if (!committedRich) {
                ic.commitText("${sticker.emojiHero} ${sticker.captionText} ${sticker.secondaryEmojis}", 1)
            }
        },
        onSwipePathFinished = { points ->
            if (isSensitiveField) return@KeyboardCallbacks
            val prefs = latestPrefs
            val effectivePrivate = prefs.incognitoMode || isNoLearningField
            serviceScope.launch {
                val matches = predictionEngine.matchSwipePath(points, prefs.activeLanguageCodes)
                val best = matches.firstOrNull() ?: return@launch
                val committed = "$best "
                currentInputConnection?.commitText(committed, 1)
                currentWordBuffer.clear()
                lastAutocorrectOriginal = ""
                lastAutocorrectReplacement = committed
                lastSwipedWordWithSpace = committed
                val prev = previousCommittedWord
                previousCommittedWord = best
                if (!effectivePrivate) {
                    predictionEngine.noteLearnedWord(best, prev)
                    queueTypingStats(wordsDelta = 1, swipesDelta = 1, savedKeysDelta = best.length)
                    localRepo.recordTypedWord(best, prev, prefs.currentLanguageCode)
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
            ensureAppCheckConfigured(applicationContext)
            runAiFlow { aiRepo.streamCopilotChat(emptyList(), prompt) }
        },
        onRewriteTone = { text, tone ->
            ensureAppCheckConfigured(applicationContext)
            val langName = LanguageCatalog.getByCode(latestPrefs.currentLanguageCode).displayName
            runAiFlow { aiRepo.streamToneRewrite(text, tone, langName) }
        },
        onRewriteAllTones = { text ->
            ensureAppCheckConfigured(applicationContext)
            val langName = LanguageCatalog.getByCode(latestPrefs.currentLanguageCode).displayName
            rewriteAllTones(text, langName)
        },
        onEnhanceText = { text, enhancement ->
            ensureAppCheckConfigured(applicationContext)
            val langName = LanguageCatalog.getByCode(latestPrefs.currentLanguageCode).displayName
            runAiFlow { aiRepo.streamTextEnhancement(text, enhancement, langName) }
        },
        onComposeDraft = { topic, tone ->
            ensureAppCheckConfigured(applicationContext)
            val langName = LanguageCatalog.getByCode(latestPrefs.currentLanguageCode).displayName
            runAiFlow {
                aiRepo.streamComposeDraft(topic, tone, ComposeFormat.MESSAGE, ComposeLength.SHORT, langName)
            }
        },
        onComposeDraftWithFormat = { topic, tone, format ->
            ensureAppCheckConfigured(applicationContext)
            val langName = LanguageCatalog.getByCode(latestPrefs.currentLanguageCode).displayName
            runAiFlow {
                aiRepo.streamComposeDraft(topic, tone, format, ComposeLength.SHORT, langName)
            }
        },
        onCopyText = { text ->
            if (text.isNotBlank()) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Encodal SwiftKey", text))
                val p = latestPrefs
                if (!p.incognitoMode && p.rememberCopiedItems && !isSensitiveField && !isNoLearningField) {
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
            val before = ic.getTextBeforeCursor(20000, 0)?.length ?: 0
            val after = ic.getTextAfterCursor(20000, 0)?.length ?: 0
            trackEditorEdit(ic) {
                ic.deleteSurroundingText(before, after)
                ic.commitText(newText, 1)
            }
            syncEditorPreview()
        },
        onSelectAll = {
            currentInputConnection?.performContextMenuAction(android.R.id.selectAll)
        },
        onCopyAll = {
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            val selected = ic.getSelectedText(0)?.toString()
            val text = if (!selected.isNullOrBlank()) selected else ic.getTextBeforeCursor(20000, 0)?.toString().orEmpty()
            ic.performContextMenuAction(android.R.id.copy)
            val p = latestPrefs
            if (text.isNotBlank() && !p.incognitoMode && p.rememberCopiedItems && !isSensitiveField && !isNoLearningField) {
                serviceScope.launch { localRepo.saveClipboardText(text) }
            }
        },
        onCutAll = {
            val ic = currentInputConnection ?: return@KeyboardCallbacks
            val selected = ic.getSelectedText(0)?.toString()
            val text = if (!selected.isNullOrBlank()) selected else ic.getTextBeforeCursor(20000, 0)?.toString().orEmpty()
            val performed = ic.performContextMenuAction(android.R.id.cut)
            if (!performed || selected.isNullOrBlank()) {
                val before = ic.getTextBeforeCursor(20000, 0)?.length ?: 0
                val after = ic.getTextAfterCursor(20000, 0)?.length ?: 0
                if (before + after > 0) ic.deleteSurroundingText(before, after)
            }
            if (text.isNotBlank()) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Encodal SwiftKey", text))
                val p = latestPrefs
                if (!p.incognitoMode && p.rememberCopiedItems && !isSensitiveField && !isNoLearningField) {
                    serviceScope.launch { localRepo.saveClipboardText(text) }
                }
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
                if (updated != null && latestPrefs.syncClipboardHistory) {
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
            startActivity(com.example.security.ClipboardSecurityActivity.clearUnpinnedIntent(this))
        },
        onRestoreClipboard = { clip ->
            serviceScope.launch {
                localRepo.restoreClipboardItem(clip)
                if (clip.isPinned && latestPrefs.syncClipboardHistory) {
                    pinnedClipboardSyncManager.pushClipboardPinChange(clip)
                }
            }
        },
        onAddClipboardClip = { text ->
            val clean = text.trim()
            if (clean.isNotEmpty()) {
                serviceScope.launch { localRepo.saveClipboardText(clean) }
            }
        },
        onOpenClipboardSettings = {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra("open_tab", "settings")
                putExtra("open_section", "clipboard")
            }
            startActivity(intent)
        },
        onOpenAiStudio = {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra("open_tab", "ai")
            }
            startActivity(intent)
        },
        onApplyAiCreationTheme = { entity ->
            val uri = Uri.fromFile(File(entity.filePath)).toString()
            serviceScope.launch { prefsRepo.setCustomPhotoTheme(uri) }
        },
        onShareAiCreation = { entity ->
            runCatching {
                val file = File(entity.filePath)
                if (file.exists()) {
                    val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(shareIntent, "Share AI Creation").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(chooser)
                }
            }
        },
        onInsertAiCreation = { entity ->
            val ic = currentInputConnection
            val committed = if (ic != null) {
                RichContentCommitHelper.commitAiCreationImageIfSupported(
                    context = applicationContext,
                    ic = ic,
                    editorInfo = activeEditorInfo,
                    filePath = entity.filePath,
                    label = entity.title
                )
            } else false
            if (!committed) {
                val fallback = listOf(entity.topCaption, entity.title, entity.bottomCaption)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" ")
                ic?.commitText(fallback.ifBlank { entity.prompt }, 1)
            }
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
            serviceScope.launch { prefsRepo.updateTypingToggles(showNumberRow = !latestPrefs.showNumberRow) }
        },
        onToggleAlternateSymbolRow = {
            serviceScope.launch { prefsRepo.updateTypingToggles(showAlternateSymbolRow = !latestPrefs.showAlternateSymbolRow) }
        },
        onToggleArrows = {
            serviceScope.launch { prefsRepo.updateTypingToggles(showArrowKeys = !latestPrefs.showArrowKeys) }
        },
        onToggleQuickEmojiStrip = {
            serviceScope.launch { prefsRepo.updateTypingToggles(showQuickEmojiStrip = !latestPrefs.showQuickEmojiStrip) }
        },
        onLocalSpellFix = { text ->
            val clean = text.trim()
            if (clean.isEmpty()) null
            else predictionEngine.applySpellCorrections(clean, latestPrefs.activeLanguageCodes)
                .takeIf { it.isNotBlank() }
        },
        onToggleTransliteration = {
            serviceScope.launch {
                prefsRepo.updateTypingToggles(transliterationEnabled = !latestPrefs.transliterationEnabled)
            }
        },
        onToggleAutoCorrect = {
            serviceScope.launch {
                prefsRepo.updateTypingToggles(autoCorrectEnabled = !latestPrefs.autoCorrectEnabled)
            }
        },
        onToggleIncognito = {
            serviceScope.launch {
                prefsRepo.updateTypingToggles(incognitoMode = !latestPrefs.incognitoMode)
            }
        },
        onAddCustomWord = { word ->
            val clean = word.trim()
            val prefs = latestPrefs
            if (clean.length >= 2 && !prefs.incognitoMode && !isSensitiveField && !isNoLearningField) {
                predictionEngine.noteLearnedWord(clean, null)
                serviceScope.launch {
                    localRepo.recordTypedWord(clean, null, prefs.currentLanguageCode, isSlangOrNickname = true)
                    refreshPredictions(prefs)
                }
            }
        },
        onRemovePrediction = { word ->
            predictionEngine.blockWord(word)
            serviceScope.launch {
                localRepo.deleteWordByText(word)
                prefsRepo.addBlockedPredictionWord(word)
                refreshPredictions(latestPrefs)
            }
        },
        onTranslatorLanguagesChange = { src, tgt ->
            serviceScope.launch {
                prefsRepo.setTranslatorLanguages(sourceLang = src, targetLang = tgt)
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
        },
        onSendKitchenSticker = { file, label ->
            val ic = currentInputConnection
            val committed = if (ic != null) {
                RichContentCommitHelper.commitKitchenStickerIfSupported(
                    context = applicationContext,
                    ic = ic,
                    editorInfo = activeEditorInfo,
                    stickerFile = file,
                    label = label
                )
            } else false
            if (!committed) {
                runCatching {
                    val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(shareIntent, label).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(chooser)
                }.onFailure {
                    ic?.commitText(label, 1)
                }
            }
        },
        onSetActiveFontStyle = { styleId ->
            serviceScope.launch { prefsRepo.setActiveFontStyle(styleId) }
        },
        onCancelVoice = {
            voiceRotationGrace.clear()
            voiceErrorHint = null
            pendingVoicePolish = null
            releaseVoiceRecognizer(cancelPolishJob = true)
        },
        onRetryVoice = {
            voiceRotationGrace.clear()
            voiceErrorHint = null
            pendingVoicePolish = null
            releaseVoiceRecognizer(cancelPolishJob = true)
            startVoiceInput()
        },
        onOpenOcr = {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(MainActivity.EXTRA_OPEN_OCR, true)
            }
            startActivity(intent)
        },
        onApplyGrammarSuggestion = { suggestion ->
            applyInlineGrammarSuggestion(suggestion)
        },
        onDismissGrammarSuggestion = { suggestion ->
            dismissedGrammarKeys.add(suggestion.stableKey)
            if (grammarSuggestion?.stableKey == suggestion.stableKey) {
                grammarSuggestion = null
            }
        },
        onUndoGrammarSuggestion = {
            undoInlineGrammarSuggestion()
        },
        onUndoEdit = { applyEditorHistory(undo = true) },
        onRedoEdit = { applyEditorHistory(undo = false) },
        onApplyPendingVoicePolish = {
            val pending = pendingVoicePolish ?: return@KeyboardCallbacks
            pendingVoicePolish = null
            currentInputConnection?.commitText("$pending ", 1)
            syncEditorPreview()
            refreshPredictions(latestPrefs)
        },
        onDismissPendingVoicePolish = {
            pendingVoicePolish = null
        }
    )

    private fun captureEditorSnapshot(ic: android.view.inputmethod.InputConnection): com.example.ime.EditorSnapshot? {
        if (!ic.getSelectedText(0).isNullOrEmpty()) return null
        val before = ic.getTextBeforeCursor(20000, 0)?.toString() ?: return null
        val after = ic.getTextAfterCursor(20000, 0)?.toString() ?: return null
        // If either side reaches the cap, it may be truncated. Never offer destructive undo then.
        if (before.length >= 20000 || after.length >= 20000) return null
        return com.example.ime.EditorSnapshot(before, after)
    }

    private fun trackEditorEdit(ic: android.view.inputmethod.InputConnection, edit: () -> Unit) {
        if (isSensitiveField || isNoLearningField || latestPrefs.incognitoMode) {
            edit()
            return
        }
        val before = captureEditorSnapshot(ic)
        edit()
        val after = captureEditorSnapshot(ic)
        if (before != null && after != null) {
            editHistory.record(before, after)
            canUndoEdit = editHistory.canUndo
            canRedoEdit = editHistory.canRedo
        }
    }

    private fun applyEditorHistory(undo: Boolean) {
        val ic = currentInputConnection ?: return
        if (isSensitiveField || isNoLearningField || latestPrefs.incognitoMode) return
        val current = captureEditorSnapshot(ic) ?: return
        val target = if (undo) editHistory.undo(current) else editHistory.redo(current)
        if (target == null) {
            canUndoEdit = editHistory.canUndo
            canRedoEdit = editHistory.canRedo
            return
        }
        ic.deleteSurroundingText(current.beforeCursor.length, current.afterCursor.length)
        ic.commitText(target.beforeCursor + target.afterCursor, 1)
        val cursor = target.beforeCursor.length
        ic.setSelection(cursor, cursor)
        canUndoEdit = editHistory.canUndo
        canRedoEdit = editHistory.canRedo
        syncEditorPreview()
        refreshPredictions(latestPrefs)
    }

    private fun commitWordAndLearn(langCode: String, incognito: Boolean = false) {
        val word = currentWordBuffer.toString().trim()
        val canStoreTypedText = word.isNotEmpty() &&
            latestPrefs.rememberCopiedItems &&
            !incognito &&
            !latestPrefs.incognitoMode &&
            !isSensitiveField &&
            !isNoLearningField

        // Keep completed keyboard-typed words in the app's 24-hour clipboard history,
        // but never replace recentCopiedText: that state represents the actual Android
        // system clipboard. This keeps the user's copied link/text pinned to the active
        // quick-paste slot while typed words enter the history in newest-first order.
        if (canStoreTypedText) {
            serviceScope.launch {
                // Expire old unpinned entries before adding a newly completed word.
                // Pinned clips are preserved by the repository's pruning contract.
                runCatching { localRepo.pruneExpiredUnpinnedClipboard(latestPrefs.clipboardRetentionHours) }
                runCatching { localRepo.saveClipboardText(word) }
            }
        }

        if (word.length >= 2 || (word.isNotEmpty() && word.all(Char::isDigit))) {
            val prev = previousCommittedWord
            previousCommittedWord = word
            if (!incognito && !isSensitiveField && !isNoLearningField && !latestPrefs.incognitoMode) {
                predictionEngine.noteLearnedWord(word, prev)
                queueTypingStats(wordsDelta = 1)
                serviceScope.launch {
                    localRepo.recordTypedWord(word, prev, langCode)
                    localRepo.getLearnedWord(word, langCode)?.let { learned ->
                        pinnedClipboardSyncManager.pushLearnedWord(learned)
                    }
                }
            }
        }
        currentWordBuffer.clear()
    }

    private fun refreshPredictions(prefs: KeyboardPreferences? = null) {
        if (isSensitiveField) {
            predictionJob?.cancel()
            predictionsState = PredictionResult("", "", "")
            return
        }
        val activePrefs = prefs ?: latestPrefs
        val token = currentWordBuffer.toString()
        val prev = previousCommittedWord
        val activeLangs = activePrefs.activeLanguageCodes
        val currentLangCode = activePrefs.currentLanguageCode
        val autoCorrect = activePrefs.autoCorrectEnabled
        val translit = activePrefs.transliterationEnabled

        predictionJob?.cancel()
        val ready = predictionEngine.isReady()
        val instant = predictionEngine.predictFast(
            currentToken = token,
            previousWord = prev,
            activeLanguageCodes = activeLangs,
            autoCorrectEnabled = autoCorrect,
            transliterationEnabled = translit,
            currentLanguageCode = currentLangCode
        )
        predictionsState = instant
        scheduleInlineChecks(token = token, prefs = activePrefs)

        val needsDbBigramLookup = token.isEmpty() && !predictionEngine.hasCachedBigram(prev)
        val needsRemoteBilingual = token.length >= 2 && activeLangs.size > 1

        if (ready && !needsDbBigramLookup && !needsRemoteBilingual) {
            return
        }

        predictionJob = serviceScope.launch {
            val next = if (!ready || needsDbBigramLookup) {
                withContext(Dispatchers.Default) {
                    predictionEngine.predict(
                        currentToken = token,
                        previousWord = prev,
                        activeLanguageCodes = activeLangs,
                        autoCorrectEnabled = autoCorrect,
                        transliterationEnabled = translit,
                        currentLanguageCode = currentLangCode
                    )
                }.also { predictionsState = it }
            } else {
                instant
            }

            if (needsRemoteBilingual) {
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
        if (isSensitiveField) {
            currentEditorPreview = ""
            return
        }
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
        if (isSensitiveField) {
            currentEditorPreview = ""
            grammarSuggestion = null
            spellingCandidates = emptyList()
            return
        }
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(400, 0)?.toString().orEmpty()
        val after = ic.getTextAfterCursor(200, 0)?.toString().orEmpty()
        currentEditorPreview = before + after
        scheduleInlineChecks(token = currentWordBuffer.toString(), prefs = latestPrefs)
    }

    private fun scheduleInlineChecks(token: String, prefs: KeyboardPreferences) {
        if (isSensitiveField || isNoLearningField) {
            inlineCheckJob?.cancel()
            grammarSuggestion = null
            spellingCandidates = emptyList()
            return
        }
        val textSnapshot = currentEditorPreview
        inlineCheckJob?.cancel()
        inlineCheckJob = serviceScope.launch(Dispatchers.Default) {
            val grammar = if (prefs.grammarCheckEnabled) {
                InlineGrammarEngine.analyze(
                    text = textSnapshot,
                    languageCode = prefs.currentLanguageCode,
                    enabled = true,
                    dismissedKeys = dismissedGrammarKeys.toSet(),
                    maxSuggestions = 1
                ).firstOrNull()
            } else {
                null
            }
            val spelling = if (prefs.inlineSpellingEnabled && token.length >= 2) {
                predictionEngine.suggestSpellingCandidates(
                    word = token,
                    activeLanguageCodes = prefs.activeLanguageCodes,
                    limit = 3
                )
            } else {
                emptyList()
            }
            withContext(Dispatchers.Main) {
                grammarSuggestion = grammar
                spellingCandidates = spelling
            }
        }
    }

    private fun applyInlineGrammarSuggestion(suggestion: GrammarSuggestion) {
        val ic = currentInputConnection ?: return
        if (isSensitiveField || isNoLearningField) return
        val before = ic.getTextBeforeCursor(400, 0)?.toString().orEmpty()
        val after = ic.getTextAfterCursor(200, 0)?.toString().orEmpty()
        val combined = before + after
        if (InlineGrammarEngine.applySuggestion(combined, suggestion) == null) {
            grammarSuggestion = null
            return
        }
        val cursorPos = before.length
        ic.beginBatchEdit()
        try {
            val moveBefore = (cursorPos - suggestion.startIndex)
            val moveAfter = (suggestion.endIndex - cursorPos)
            if (moveBefore >= 0 && moveAfter >= 0) {
                ic.deleteSurroundingText(moveBefore, moveAfter)
                ic.commitText(suggestion.replacement, 1)
            } else {
                // Suggestion lies completely before or after cursor: adjust via composing region replacement
                val newCursor = suggestion.endIndex
                ic.setSelection(newCursor, newCursor)
                ic.deleteSurroundingText(suggestion.original.length, 0)
                ic.commitText(suggestion.replacement, 1)
            }
            lastGrammarUndoOriginal = suggestion.original
            lastGrammarUndoReplacement = suggestion.replacement
            lastGrammarUndoStartIndex = suggestion.startIndex
            canUndoGrammar = true
            grammarSuggestion = null
        } finally {
            ic.endBatchEdit()
        }
        syncEditorPreview()
    }

    private fun undoInlineGrammarSuggestion() {
        val orig = lastGrammarUndoOriginal ?: return
        val repl = lastGrammarUndoReplacement ?: return
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(repl.length + 10, 0)?.toString().orEmpty()
        if (before.endsWith(repl)) {
            ic.deleteSurroundingText(repl.length, 0)
            ic.commitText(orig, 1)
        }
        lastGrammarUndoOriginal = null
        lastGrammarUndoReplacement = null
        canUndoGrammar = false
        syncEditorPreview()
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

    private fun rewriteAllTones(text: String, languageName: String) {
        aiJob?.cancel()
        aiJob = serviceScope.launch {
            multiToneLoading = true
            copilotError = null
            try {
                multiToneOutput = aiRepo.rewriteAllTones(text, languageName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("EncodalImeService", "IME multi-tone rewrite failed", e)
                copilotError = e.localizedMessage ?: "Multi-tone comparison failed."
            } finally {
                multiToneLoading = false
            }
        }
    }

    private fun startVoiceInput() {
        if (isVoiceListening || ramblerStage == RamblerDictationStage.REFINING) {
            runCatching { speechRecognizer?.stopListening() }
            voiceRotationGrace.clear()
            releaseVoiceRecognizer()
            return
        }
        val micGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!micGranted) {
            copilotError = "Microphone permission needed for Voice-to-Text."
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra("open_tab", "home")
            }
            startActivity(intent)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            copilotError = "Speech recognition is not available on this device."
            ramblerStage = RamblerDictationStage.ERROR
            return
        }
        copilotError = null
        voiceErrorHint = null
        pendingVoicePolish = null
        liveVoiceTranscript = ""
        liveFillersRemovedCount = 0
        liveRemovedFillers = emptyList()
        val lockedLanguageTag = latestPrefs.currentLanguageCode.replace('_', '-')
        val activeLanguageName = LanguageCatalog.getByCode(latestPrefs.currentLanguageCode).displayName
        try {
            releaseVoiceRecognizer()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isVoiceListening = true
                        ramblerStage = RamblerDictationStage.LISTENING
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = RamblerVoiceProcessor.normalizeRmsDb(rmsdB)
                        val prev = voiceRmsLevel
                        voiceRmsLevel = if (normalized > prev) {
                            // Responsive rise on speech onset
                            (prev * 0.25f) + (normalized * 0.75f)
                        } else {
                            // Silky decay between syllables
                            (prev * 0.68f) + (normalized * 0.32f)
                        }
                    }
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        // Keep recognizer alive until onResults arrives so rotation grace window stays intact
                        isVoiceListening = false
                    }
                    override fun onError(error: Int) {
                        releaseVoiceRecognizer()
                        ramblerStage = RamblerDictationStage.ERROR
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard — tap Retry to try again."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Voice input network error."
                            else -> "Voice input unavailable (code $error)."
                        }
                        copilotError = msg
                        voiceErrorHint = msg
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val partialRaw = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!partialRaw.isNullOrBlank()) {
                            val liveResult = RamblerVoiceProcessor.processDetailed(
                                rawTranscript = partialRaw,
                                enabled = latestPrefs.ramblerVoiceEnabled,
                                languageCode = lockedLanguageTag
                            )
                            liveVoiceTranscript = liveResult.cleanedText
                            liveFillersRemovedCount = liveResult.fillersRemovedCount
                            liveRemovedFillers = liveResult.removedFillers
                        }
                    }
                    override fun onResults(results: Bundle?) {
                        val rawSpoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (rawSpoken.isNullOrBlank()) {
                            releaseVoiceRecognizer()
                            return
                        }
                        val command = RamblerVoiceProcessor.parseVoiceCommand(
                            rawTranscript = rawSpoken,
                            languageCode = lockedLanguageTag
                        )
                        when (command.type) {
                            VoiceCommandType.DELETE_LAST_WORD -> {
                                releaseVoiceRecognizer()
                                val ic = currentInputConnection ?: return
                                val before = ic.getTextBeforeCursor(80, 0)?.toString().orEmpty()
                                val trimmed = RamblerVoiceProcessor.deleteLastWord(before)
                                val deleteLen = before.length - trimmed.length
                                if (deleteLen > 0) ic.deleteSurroundingText(deleteLen, 0)
                                syncEditorPreview()
                                refreshPredictions(latestPrefs)
                                return
                            }
                            VoiceCommandType.DELETE_LAST_SENTENCE -> {
                                releaseVoiceRecognizer()
                                val ic = currentInputConnection ?: return
                                val before = ic.getTextBeforeCursor(400, 0)?.toString().orEmpty()
                                val trimmed = RamblerVoiceProcessor.deleteLastSentence(before)
                                val deleteLen = before.length - trimmed.length
                                if (deleteLen > 0) ic.deleteSurroundingText(deleteLen, 0)
                                syncEditorPreview()
                                refreshPredictions(latestPrefs)
                                return
                            }
                            VoiceCommandType.NEW_LINE -> {
                                releaseVoiceRecognizer()
                                currentInputConnection?.commitText("\n", 1)
                                syncEditorPreview()
                                return
                            }
                            VoiceCommandType.NEW_PARAGRAPH -> {
                                releaseVoiceRecognizer()
                                currentInputConnection?.commitText("\n\n", 1)
                                syncEditorPreview()
                                return
                            }
                            VoiceCommandType.AI_REWRITE -> {
                                releaseVoiceRecognizer()
                                if (!isSensitiveField && currentEditorPreview.isNotBlank()) {
                                    ensureAppCheckConfigured(applicationContext)
                                    runAiFlow {
                                        aiRepo.streamCopilotChat(
                                            emptyList(),
                                            "${command.payload}: $currentEditorPreview"
                                        )
                                    }
                                }
                                return
                            }
                            VoiceCommandType.NONE -> Unit
                        }

                        val detailed = RamblerVoiceProcessor.processDetailed(
                            rawTranscript = rawSpoken,
                            enabled = latestPrefs.ramblerVoiceEnabled,
                            languageCode = lockedLanguageTag
                        )
                        liveVoiceTranscript = detailed.cleanedText
                        liveFillersRemovedCount = detailed.fillersRemovedCount
                        liveRemovedFillers = detailed.removedFillers
                        val baseText = detailed.cleanedText
                        if (baseText.isBlank()) {
                            releaseVoiceRecognizer()
                            return
                        }

                        if (!RamblerVoiceProcessor.shouldUseGeminiPolish(detailed, latestPrefs.ramblerVoiceEnabled)) {
                            releaseVoiceRecognizer()
                            currentInputConnection?.commitText("$baseText ", 1)
                            syncEditorPreview()
                            refreshPredictions(latestPrefs)
                            return
                        }

                        val snapshotBeforePolish = currentEditorPreview
                        releaseVoiceRecognizer(cancelPolishJob = false)
                        ramblerStage = RamblerDictationStage.REFINING
                        voicePolishJob?.cancel()
                        voicePolishJob = serviceScope.launch {
                            try {
                                ensureAppCheckConfigured(applicationContext)
                                val polished = aiRepo.polishRamblerTranscript(
                                    transcript = baseText,
                                    languageName = activeLanguageName
                                )
                                val finalText = polished.ifBlank { baseText }
                                if (VoiceEditGuard.canAutoApply(snapshotBeforePolish, currentEditorPreview)) {
                                    currentInputConnection?.commitText("$finalText ", 1)
                                    syncEditorPreview()
                                    refreshPredictions(latestPrefs)
                                } else {
                                    pendingVoicePolish = finalText
                                }
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (e: Exception) {
                                Log.w("EncodalImeService", "Voice AI polish failed; committing cleaned transcript", e)
                                if (VoiceEditGuard.canAutoApply(snapshotBeforePolish, currentEditorPreview)) {
                                    currentInputConnection?.commitText("$baseText ", 1)
                                    syncEditorPreview()
                                    refreshPredictions(latestPrefs)
                                } else {
                                    pendingVoicePolish = baseText
                                }
                            } finally {
                                ramblerStage = RamblerDictationStage.IDLE
                                liveVoiceTranscript = ""
                                liveFillersRemovedCount = 0
                                liveRemovedFillers = emptyList()
                            }
                        }
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lockedLanguageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lockedLanguageTag)
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, lockedLanguageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            isVoiceListening = true
            ramblerStage = RamblerDictationStage.LISTENING
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            releaseVoiceRecognizer()
            ramblerStage = RamblerDictationStage.ERROR
            copilotError = e.localizedMessage ?: "Unable to start voice input."
            Log.e("EncodalImeService", "Voice input error", e)
        }
    }
}
