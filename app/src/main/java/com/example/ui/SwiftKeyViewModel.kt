package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.geometry.Offset
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiArtStyle
import com.example.ai.ComposeFormat
import com.example.ai.ComposeLength
import com.example.ai.RewriteTone
import com.example.ai.SmartFixResult
import com.example.ai.SwiftKeyAiRepository
import com.example.ai.TextEnhancement
import com.example.ai.ensureAppCheckConfigured
import com.example.data.local.ClipboardItemEntity
import com.example.data.local.LearnedWordEntity
import com.example.data.local.SavedAiCreationEntity
import com.example.data.local.SwiftKeyBackupCodec
import com.example.data.local.SwiftKeyLocalRepository
import com.example.data.local.TextShortcutEntity
import com.example.data.prefs.KeyRowPreset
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
import com.example.keyboard.model.ReactionGifSticker
import com.example.ui.components.UpdateCheckUiState
import com.example.update.GitHubReleaseUpdater
import com.example.update.UpdateCheckScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "SwiftKeyViewModel"

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val text: String) : AiStreamState
    data class Success(val text: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

sealed interface ImageGenState {
    data object Idle : ImageGenState
    data object Loading : ImageGenState
    data class Success(val bitmap: Bitmap, val savedEntity: SavedAiCreationEntity?) : ImageGenState
    data class Error(val message: String) : ImageGenState
}

data class CopilotChatMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String
)

data class ImeSystemStatus(
    val isEnabledInSystem: Boolean = false,
    val isSelectedDefault: Boolean = false
)

sealed interface BackupTransferState {
    data object Idle : BackupTransferState
    data class Working(val label: String) : BackupTransferState
    data class Success(val message: String) : BackupTransferState
    data class Error(val message: String) : BackupTransferState
}

class SwiftKeyViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefsRepo = KeyboardPreferencesRepository(appContext)
    private val localRepo = SwiftKeyLocalRepository(appContext)
    private val pinnedClipboardSyncManager = PinnedClipboardSyncManager(appContext, localRepo)
    private val predictionEngine = PredictionAndSwipeEngine(localRepo)
    private val aiRepo = SwiftKeyAiRepository()

    val prefs: StateFlow<KeyboardPreferences> = prefsRepo.preferences.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        KeyboardPreferences()
    )

    val learnedWords: StateFlow<List<LearnedWordEntity>> = localRepo.learnedWords.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val topLearnedEmojis: StateFlow<List<String>> = localRepo.topLearnedEmojis.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val clipboardItems: StateFlow<List<ClipboardItemEntity>> = localRepo.clipboardItems.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val totalClipboardCount: StateFlow<Int> = localRepo.totalClipboardCount.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val pinnedClipboardCount: StateFlow<Int> = localRepo.pinnedClipboardCount.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val aiCreations: StateFlow<List<SavedAiCreationEntity>> = localRepo.aiCreations.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val textShortcuts: StateFlow<List<TextShortcutEntity>> = localRepo.textShortcuts.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _sandboxText = MutableStateFlow("")
    val sandboxText: StateFlow<String> = _sandboxText.asStateFlow()

    private val _sandboxCursor = MutableStateFlow(0)
    val sandboxCursor: StateFlow<Int> = _sandboxCursor.asStateFlow()

    private val _predictions = MutableStateFlow(PredictionResult("The", "I", "Hey"))
    val predictions: StateFlow<PredictionResult> = _predictions.asStateFlow()

    private val _imeStatus = MutableStateFlow(ImeSystemStatus())
    val imeStatus: StateFlow<ImeSystemStatus> = _imeStatus.asStateFlow()

    // Inline keyboard Copilot state
    private val _inlineCopilotOutput = MutableStateFlow("")
    val inlineCopilotOutput: StateFlow<String> = _inlineCopilotOutput.asStateFlow()
    private val _inlineCopilotLoading = MutableStateFlow(false)
    val inlineCopilotLoading: StateFlow<Boolean> = _inlineCopilotLoading.asStateFlow()
    private val _inlineCopilotError = MutableStateFlow<String?>(null)
    val inlineCopilotError: StateFlow<String?> = _inlineCopilotError.asStateFlow()
    private val _inlineMultiToneOutput = MutableStateFlow<Map<RewriteTone, String>>(emptyMap())
    val inlineMultiToneOutput: StateFlow<Map<RewriteTone, String>> = _inlineMultiToneOutput.asStateFlow()
    private val _inlineMultiToneLoading = MutableStateFlow(false)
    val inlineMultiToneLoading: StateFlow<Boolean> = _inlineMultiToneLoading.asStateFlow()

    // Full Copilot Chat state
    private val _chatMessages = MutableStateFlow<List<CopilotChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<CopilotChatMessage>> = _chatMessages.asStateFlow()
    private val _chatState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val chatState: StateFlow<AiStreamState> = _chatState.asStateFlow()

    // Rewrite, Compose & Translate state
    private val _rewriteState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val rewriteState: StateFlow<AiStreamState> = _rewriteState.asStateFlow()
    private val _multiToneResult = MutableStateFlow<Map<RewriteTone, String>>(emptyMap())
    val multiToneResult: StateFlow<Map<RewriteTone, String>> = _multiToneResult.asStateFlow()
    private val _multiToneLoading = MutableStateFlow(false)
    val multiToneLoading: StateFlow<Boolean> = _multiToneLoading.asStateFlow()
    private val _multiToneError = MutableStateFlow<String?>(null)
    val multiToneError: StateFlow<String?> = _multiToneError.asStateFlow()
    private val _composeState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val composeState: StateFlow<AiStreamState> = _composeState.asStateFlow()
    private val _translateState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val translateState: StateFlow<AiStreamState> = _translateState.asStateFlow()

    // SmartFix state
    private val _smartFixResult = MutableStateFlow<SmartFixResult?>(null)
    val smartFixResult: StateFlow<SmartFixResult?> = _smartFixResult.asStateFlow()
    private val _smartFixLoading = MutableStateFlow(false)
    val smartFixLoading: StateFlow<Boolean> = _smartFixLoading.asStateFlow()
    private val _smartFixError = MutableStateFlow<String?>(null)
    val smartFixError: StateFlow<String?> = _smartFixError.asStateFlow()

    // AI Image & Meme state
    private val _imageGenState = MutableStateFlow<ImageGenState>(ImageGenState.Idle)
    val imageGenState: StateFlow<ImageGenState> = _imageGenState.asStateFlow()

    // Voice listening (Gemini Rambler) & Contacts
    private val _isVoiceListening = MutableStateFlow(false)
    val isVoiceListening: StateFlow<Boolean> = _isVoiceListening.asStateFlow()
    private val _ramblerStage = MutableStateFlow(com.example.ime.RamblerDictationStage.IDLE)
    val ramblerStage: StateFlow<com.example.ime.RamblerDictationStage> = _ramblerStage.asStateFlow()
    private val _liveVoiceTranscript = MutableStateFlow("")
    val liveVoiceTranscript: StateFlow<String> = _liveVoiceTranscript.asStateFlow()
    private val _liveFillersRemovedCount = MutableStateFlow(0)
    val liveFillersRemovedCount: StateFlow<Int> = _liveFillersRemovedCount.asStateFlow()
    private val _liveRemovedFillers = MutableStateFlow<List<String>>(emptyList())
    val liveRemovedFillers: StateFlow<List<String>> = _liveRemovedFillers.asStateFlow()
    private val _voiceRmsLevel = MutableStateFlow(0f)
    val voiceRmsLevel: StateFlow<Float> = _voiceRmsLevel.asStateFlow()
    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()
    private val _pendingVoicePolish = MutableStateFlow<String?>(null)
    val pendingVoicePolish: StateFlow<String?> = _pendingVoicePolish.asStateFlow()
    private val voiceRotationGrace = com.example.ime.VoiceRotationGraceController()
    private var voicePolishJob: Job? = null

    // Inline on-device grammar & spelling state
    private val _grammarSuggestion = MutableStateFlow<GrammarSuggestion?>(null)
    val grammarSuggestion: StateFlow<GrammarSuggestion?> = _grammarSuggestion.asStateFlow()
    private val _canUndoGrammar = MutableStateFlow(false)
    val canUndoGrammar: StateFlow<Boolean> = _canUndoGrammar.asStateFlow()
    private val _spellingCandidates = MutableStateFlow<List<String>>(emptyList())
    val spellingCandidates: StateFlow<List<String>> = _spellingCandidates.asStateFlow()
    private val dismissedGrammarKeys = mutableSetOf<String>()
    private var lastGrammarUndoSnapshot: String? = null
    private var lastGrammarUndoCursor: Int = 0
    private var lastVoiceEditorSnapshot: String? = null
    private var inlineCheckJob: Job? = null

    private val _contactSuggestions = MutableStateFlow<List<String>>(emptyList())
    val contactSuggestions: StateFlow<List<String>> = _contactSuggestions.asStateFlow()

    private val _updateCheckState = MutableStateFlow<UpdateCheckUiState>(UpdateCheckUiState.Idle)
    val updateCheckState: StateFlow<UpdateCheckUiState> = _updateCheckState.asStateFlow()
    private val _apkDownloadState = MutableStateFlow<com.example.ui.components.ApkDownloadUiState>(
        com.example.ui.components.ApkDownloadUiState.Idle
    )
    val apkDownloadState: StateFlow<com.example.ui.components.ApkDownloadUiState> = _apkDownloadState.asStateFlow()
    private val _showUpdateModal = MutableStateFlow(false)
    val showUpdateModal: StateFlow<Boolean> = _showUpdateModal.asStateFlow()
    private var apkDownloadJob: Job? = null

    private val _backupTransferState = MutableStateFlow<BackupTransferState>(BackupTransferState.Idle)
    val backupTransferState: StateFlow<BackupTransferState> = _backupTransferState.asStateFlow()

    private val _recentCopiedText = MutableStateFlow<String?>(null)
    val recentCopiedText: StateFlow<String?> = _recentCopiedText.asStateFlow()
    private val systemClipboardManager by lazy {
        appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    }
    private val primaryClipListener = ClipboardManager.OnPrimaryClipChangedListener {
        refreshRecentCopiedClipboard()
    }

    private var speechRecognizer: SpeechRecognizer? = null
    private var lastAutocorrectOriginal: String? = null
    private var lastAutocorrectReplacement: String? = null
    private var lastSwipedWordWithSpace: String? = null
    private var predictionJob: Job? = null
    private var inlineAiJob: Job? = null
    private var chatJob: Job? = null
    private var rewriteJob: Job? = null
    private var composeJob: Job? = null
    private var translateJob: Job? = null
    private var statsFlushJob: Job? = null
    private var pendingWordsDelta = 0
    private var pendingSwipesDelta = 0
    private var pendingSavedKeysDelta = 0

    init {
        viewModelScope.launch(Dispatchers.IO) {
            predictionEngine.warmUp()
        }
        viewModelScope.launch {
            prefsRepo.preferences.collect {
                predictionEngine.setBlockedWords(it.blockedPredictionWords)
            }
        }
        refreshImeStatus()
        refreshRecentCopiedClipboard()
        runCatching { systemClipboardManager?.addPrimaryClipChangedListener(primaryClipListener) }
        refreshPredictions()
        pinnedClipboardSyncManager.startAutoSyncIfSignedIn(viewModelScope)
        viewModelScope.launch {
            val initialPrefs = runCatching { prefsRepo.preferences.first() }.getOrNull()
            if (initialPrefs != null) {
                runCatching { localRepo.pruneExpiredUnpinnedClipboard(initialPrefs.clipboardRetentionHours) }
            }
        }
        autoCheckGitHubReleaseOnStartup()
    }

    private fun autoCheckGitHubReleaseOnStartup() {
        viewModelScope.launch {
            val p = runCatching { prefsRepo.preferences.first() }.getOrNull() ?: return@launch
            val configuredRepo = p.githubRepoSlug
            UpdateCheckScheduler.scheduleOrCancel(
                context = appContext,
                enabled = p.autoCheckUpdatesEnabled,
                repoSlug = configuredRepo
            )
            if (configuredRepo.isBlank() || !p.autoCheckUpdatesEnabled) return@launch
            val eightHoursMs = 8L * 3_600_000L
            val now = System.currentTimeMillis()
            if (now - p.lastUpdateCheckTimestampMs < eightHoursMs) return@launch
            prefsRepo.setLastUpdateCheckTimestamp(now)
            val res = GitHubReleaseUpdater.fetchLatestRelease(configuredRepo)
            res.getOrNull()?.let { release ->
                _updateCheckState.value = UpdateCheckUiState.Available(release)
                if (release.isNewerThanCurrent) {
                    _showUpdateModal.value = true
                }
            }
        }
    }

    fun refreshImeStatus() {
        val imm = appContext.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val enabled = imm?.enabledInputMethodList?.any {
            it.packageName == appContext.packageName
        } == true
        val defaultIme = runCatching {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        }.getOrNull().orEmpty()
        val isDefault = defaultIme.startsWith("${appContext.packageName}/")
        _imeStatus.value = ImeSystemStatus(isEnabledInSystem = enabled, isSelectedDefault = isDefault)
    }

    fun getLayoutRowsForCurrentLanguage(): List<List<String>> {
        val currentPrefs = prefs.value
        val lang = LanguageCatalog.getByCode(currentPrefs.currentLanguageCode)
        return predictionEngine.getLayoutRows(lang.script, currentPrefs.keyRowPreset)
    }

    fun updateSandboxText(newText: String, cursorPos: Int = newText.length) {
        _sandboxText.value = newText
        _sandboxCursor.value = cursorPos.coerceIn(0, newText.length)
        refreshPredictions()
    }

    fun onSandboxKeyText(ch: String) {
        lastAutocorrectOriginal = null
        lastAutocorrectReplacement = null
        val p = prefs.value
        val current = _sandboxText.value
        val cursor = _sandboxCursor.value.coerceIn(0, current.length)
        val before = current.substring(0, cursor)
        val after = current.substring(cursor)
        val isSinglePunct = ch.length == 1 && ch[0] in setOf(',', '.', '!', '?', ';', ':')
        val toInsert = if (p.autoSpaceAfterPunctuation && isSinglePunct && !before.endsWith(" ")) {
            "$ch "
        } else ch
        val updated = before + toInsert + after
        _sandboxText.value = updated
        _sandboxCursor.value = (before.length + toInsert.length).coerceIn(0, updated.length)
        if (ch.length == 1 && !ch[0].isLetterOrDigit()) {
            learnLastWordFromText(before)
        }
        refreshPredictions()
    }

    fun onSandboxBackspace() {
        val current = _sandboxText.value
        val cursor = _sandboxCursor.value.coerceIn(0, current.length)
        val before = current.substring(0, cursor)
        val after = current.substring(cursor)
        val p = prefs.value
        val orig = lastAutocorrectOriginal
        val repl = lastAutocorrectReplacement
        if (p.undoAutocorrectOnBackspace && orig != null && repl != null && before.endsWith(repl)) {
            val restoredBefore = before.dropLast(repl.length) + orig
            _sandboxText.value = restoredBefore + after
            _sandboxCursor.value = restoredBefore.length
            lastAutocorrectOriginal = null
            lastAutocorrectReplacement = null
            refreshPredictions()
            return
        }
        lastAutocorrectOriginal = null
        lastAutocorrectReplacement = null
        if (before.isNotEmpty()) {
            val trimmedBefore = before.dropLast(1)
            _sandboxText.value = trimmedBefore + after
            _sandboxCursor.value = trimmedBefore.length
            refreshPredictions()
        }
    }

    fun onSandboxBackspaceWord() {
        lastAutocorrectOriginal = null
        lastAutocorrectReplacement = null
        val current = _sandboxText.value
        val cursor = _sandboxCursor.value.coerceIn(0, current.length)
        val before = current.substring(0, cursor)
        val after = current.substring(cursor)
        if (before.isEmpty()) return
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
        _sandboxText.value = before.substring(0, i) + after
        _sandboxCursor.value = i
        refreshPredictions()
    }

    fun onSandboxSpace() {
        val current = _sandboxText.value
        val cursor = _sandboxCursor.value.coerceIn(0, current.length)
        val before = current.substring(0, cursor)
        val after = current.substring(cursor)
        val activeToken = extractCurrentToken(before)
        val p = prefs.value
        val pred = _predictions.value

        if (p.doubleSpacePeriod && before.endsWith(" ") && !before.endsWith(". ") && before.length >= 2) {
            lastAutocorrectOriginal = null
            lastAutocorrectReplacement = null
            lastSwipedWordWithSpace = null
            val nextBefore = before.dropLast(1) + ". "
            _sandboxText.value = nextBefore + after
            _sandboxCursor.value = nextBefore.length
            refreshPredictions()
            return
        }

        lastSwipedWordWithSpace = null
        val allowInsertPrediction = p.quickPredictionInsert || p.spacebarBehavior == SpacebarBehavior.INSERT_PREDICTION
        val allowAutocorrect = p.autoCorrectEnabled && p.spacebarBehavior != SpacebarBehavior.PLAIN_SPACE

        if (activeToken.isEmpty() && allowInsertPrediction && pred.center.isNotBlank()) {
            val separator = if (before.isNotEmpty() && !before.endsWith(" ") && !before.endsWith("\n")) " " else ""
            val inserted = "$separator${pred.center} "
            lastAutocorrectOriginal = ""
            lastAutocorrectReplacement = inserted
            val nextBefore = before + inserted
            _sandboxText.value = nextBefore + after
            _sandboxCursor.value = nextBefore.length
            learnWord(pred.center, extractPreviousWord(before))
            refreshPredictions()
            return
        }

        if (allowAutocorrect && pred.isAutocorrectCenter && activeToken.isNotEmpty()) {
            val base = before.dropLast(activeToken.length)
            val replacement = "${pred.center} "
            lastAutocorrectOriginal = activeToken
            lastAutocorrectReplacement = replacement
            val nextBefore = "$base$replacement"
            _sandboxText.value = nextBefore + after
            _sandboxCursor.value = nextBefore.length
            learnWord(pred.center, extractPreviousWord(base))
            if (!p.incognitoMode) {
                queueTypingStats(wordsDelta = 1, savedKeysDelta = 1)
            }
        } else {
            lastAutocorrectOriginal = null
            lastAutocorrectReplacement = null
            val nextBefore = "$before "
            _sandboxText.value = nextBefore + after
            _sandboxCursor.value = nextBefore.length
            if (activeToken.isNotEmpty()) {
                learnWord(activeToken, extractPreviousWord(before.dropLast(activeToken.length)))
            }
        }
        refreshPredictions()
    }

    fun onSandboxEnter() {
        lastAutocorrectOriginal = null
        lastAutocorrectReplacement = null
        lastSwipedWordWithSpace = null
        val current = _sandboxText.value
        val cursor = _sandboxCursor.value.coerceIn(0, current.length)
        val before = current.substring(0, cursor)
        val after = current.substring(cursor)
        learnLastWordFromText(before)
        _sandboxText.value = "$before\n$after"
        _sandboxCursor.value = before.length + 1
        refreshPredictions()
    }

    fun onSandboxPredictionClick(word: String) {
        lastAutocorrectOriginal = null
        lastAutocorrectReplacement = null
        val current = _sandboxText.value
        val cursor = _sandboxCursor.value.coerceIn(0, current.length)
        val before = current.substring(0, cursor)
        val after = current.substring(cursor)
        val activeToken = extractCurrentToken(before)
        val base = when {
            activeToken.isNotEmpty() -> before.dropLast(activeToken.length)
            lastSwipedWordWithSpace != null && before.endsWith(lastSwipedWordWithSpace!!) ->
                before.dropLast(lastSwipedWordWithSpace!!.length)
            else -> before
        }
        lastSwipedWordWithSpace = null
        val separator = if (base.isNotEmpty() && !base.endsWith(" ") && !base.endsWith("\n")) " " else ""
        val nextBefore = "$base$separator$word "
        _sandboxText.value = nextBefore + after
        _sandboxCursor.value = nextBefore.length
        learnWord(word, extractPreviousWord(base))
        if (!prefs.value.incognitoMode) {
            queueTypingStats(
                wordsDelta = 1,
                savedKeysDelta = (word.length - activeToken.length).coerceAtLeast(1)
            )
        }
        refreshPredictions()
    }

    fun onSandboxEmojiClick(emoji: String) {
        val current = _sandboxText.value
        val cursor = _sandboxCursor.value.coerceIn(0, current.length)
        val before = current.substring(0, cursor)
        val after = current.substring(cursor)
        val prevWord = extractPreviousWord(before)
        val nextBefore = before + emoji
        _sandboxText.value = nextBefore + after
        _sandboxCursor.value = nextBefore.length
        if (!prefs.value.incognitoMode) {
            predictionEngine.noteEmojiUsed(emoji, prevWord)
            viewModelScope.launch {
                localRepo.recordEmojiUsed(emoji, prevWord)
            }
        }
    }

    fun onSandboxStickerClick(sticker: ReactionGifSticker) {
        val current = _sandboxText.value
        val cursor = _sandboxCursor.value.coerceIn(0, current.length)
        val before = current.substring(0, cursor)
        val after = current.substring(cursor)
        val insertion = "${sticker.emojiHero} ${sticker.captionText} ${sticker.secondaryEmojis} "
        _sandboxText.value = before + insertion + after
        _sandboxCursor.value = before.length + insertion.length
        refreshPredictions()
    }

    fun onSandboxSwipeFinished(normalizedPoints: List<Offset>) {
        viewModelScope.launch {
            val p = prefs.value
            val matches = predictionEngine.matchSwipePath(normalizedPoints, p.activeLanguageCodes)
            val best = matches.firstOrNull() ?: return@launch
            val current = _sandboxText.value
            val cursor = _sandboxCursor.value.coerceIn(0, current.length)
            val before = current.substring(0, cursor)
            val after = current.substring(cursor)
            val spacer = if (before.isNotEmpty() && !before.endsWith(" ") && !before.endsWith("\n")) " " else ""
            val appended = "$spacer$best "
            lastAutocorrectOriginal = ""
            lastAutocorrectReplacement = appended
            lastSwipedWordWithSpace = appended
            val nextBefore = "$before$appended"
            _sandboxText.value = nextBefore + after
            _sandboxCursor.value = nextBefore.length
            learnWord(best, extractPreviousWord(before))
            if (!p.incognitoMode) {
                queueTypingStats(wordsDelta = 1, swipesDelta = 1, savedKeysDelta = best.length)
            }
            if (p.showPredictionsAfterFlow) {
                _predictions.value = PredictionResult(
                    left = matches.getOrElse(1) { best },
                    center = best,
                    right = matches.getOrElse(2) { "The" }
                )
            }
        }
    }

    fun onSandboxArrowKey(dir: Int) {
        val text = _sandboxText.value
        val cur = _sandboxCursor.value.coerceIn(0, text.length)
        val next = when (dir) {
            0 -> (cur - 1).coerceAtLeast(0)
            3 -> (cur + 1).coerceAtMost(text.length)
            1 -> {
                val lineStart = text.lastIndexOf('\n', cur - 1).let { if (it < 0) 0 else it + 1 }
                if (lineStart == 0) 0 else {
                    val col = cur - lineStart
                    val prevEnd = lineStart - 1
                    val prevStart = text.lastIndexOf('\n', prevEnd - 1).let { if (it < 0) 0 else it + 1 }
                    (prevStart + col).coerceAtMost(prevEnd)
                }
            }
            else -> {
                val lineStart = text.lastIndexOf('\n', cur - 1).let { if (it < 0) 0 else it + 1 }
                val nextBreak = text.indexOf('\n', cur)
                if (nextBreak < 0) text.length else {
                    val col = cur - lineStart
                    val nextLineStart = nextBreak + 1
                    val nextLineEnd = text.indexOf('\n', nextLineStart).let { if (it < 0) text.length else it }
                    (nextLineStart + col).coerceAtMost(nextLineEnd)
                }
            }
        }
        _sandboxCursor.value = next
        refreshPredictions()
    }

    fun moveSandboxCursorHome() {
        val text = _sandboxText.value
        val cur = _sandboxCursor.value.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', cur - 1).let { if (it < 0) 0 else it + 1 }
        _sandboxCursor.value = if (cur == lineStart) 0 else lineStart
        refreshPredictions()
    }

    fun moveSandboxCursorEnd() {
        val text = _sandboxText.value
        val cur = _sandboxCursor.value.coerceIn(0, text.length)
        val lineEnd = text.indexOf('\n', cur).let { if (it < 0) text.length else it }
        _sandboxCursor.value = if (cur == lineEnd) text.length else lineEnd
        refreshPredictions()
    }

    fun refreshRecentCopiedClipboard() {
        val p = prefs.value
        if (p.incognitoMode) {
            _recentCopiedText.value = null
            return
        }
        _recentCopiedText.value = com.example.ime.SystemClipboardMonitor.readCurrentCopiedTextOrLink(appContext)
    }

    fun copySandboxToClipboard() {
        val text = _sandboxText.value
        if (text.isBlank()) return
        systemClipboardManager?.setPrimaryClip(ClipData.newPlainText("Encodal SwiftKey", text))
        val p = prefs.value
        _recentCopiedText.value = if (p.incognitoMode) null else com.example.ime.SystemClipboardMonitor.sanitizeCopiedCandidate(text)
        if (!p.incognitoMode && p.rememberCopiedItems) {
            viewModelScope.launch { localRepo.saveClipboardText(text) }
        }
    }

    fun copyTextToClipboard(text: String) {
        if (text.isBlank()) return
        systemClipboardManager?.setPrimaryClip(ClipData.newPlainText("Encodal SwiftKey", text))
        val p = prefs.value
        _recentCopiedText.value = if (p.incognitoMode) null else com.example.ime.SystemClipboardMonitor.sanitizeCopiedCandidate(text)
        if (!p.incognitoMode && p.rememberCopiedItems) {
            viewModelScope.launch { localRepo.saveClipboardText(text) }
        }
    }

    fun pasteToSandbox(text: String) {
        lastAutocorrectOriginal = null
        lastAutocorrectReplacement = null
        val curText = _sandboxText.value
        val cursor = _sandboxCursor.value.coerceIn(0, curText.length)
        val before = curText.substring(0, cursor)
        val after = curText.substring(cursor)
        val sep = if (before.isNotEmpty() && !before.endsWith(" ") && !before.endsWith("\n")) " " else ""
        val nextBefore = "$before$sep$text"
        _sandboxText.value = nextBefore + after
        _sandboxCursor.value = nextBefore.length
        refreshPredictions()
    }

    fun cutSandboxText() {
        val text = _sandboxText.value
        if (text.isBlank()) return
        copySandboxToClipboard()
        _sandboxText.value = ""
        _sandboxCursor.value = 0
        refreshPredictions()
    }

    fun replaceSandboxText(text: String) {
        lastAutocorrectOriginal = null
        lastAutocorrectReplacement = null
        _sandboxText.value = text
        _sandboxCursor.value = text.length
        refreshPredictions()
    }

    private fun extractCurrentToken(text: String): String {
        if (text.isEmpty() || text.last().isWhitespace()) return ""
        return text.takeLastWhile { !it.isWhitespace() }
    }

    private fun extractPreviousWord(textBeforeToken: String): String? {
        val trimmed = textBeforeToken.trimEnd()
        if (trimmed.isEmpty()) return null
        return trimmed.takeLastWhile { it.isLetterOrDigit() || it == '\'' }.takeIf { it.isNotBlank() }
    }

    private fun learnLastWordFromText(text: String) {
        val token = extractCurrentToken(text)
        if (token.length >= 2) {
            val prev = extractPreviousWord(text.dropLast(token.length))
            learnWord(token, prev)
        }
    }

    private fun learnWord(word: String, prevWord: String?) {
        val p = prefs.value
        if (p.incognitoMode) return
        val lang = p.currentLanguageCode
        predictionEngine.noteLearnedWord(word, prevWord)
        queueTypingStats(wordsDelta = 1)
        viewModelScope.launch {
            localRepo.recordTypedWord(word, prevWord, lang)
        }
    }

    private fun queueTypingStats(wordsDelta: Int = 0, swipesDelta: Int = 0, savedKeysDelta: Int = 0) {
        pendingWordsDelta += wordsDelta
        pendingSwipesDelta += swipesDelta
        pendingSavedKeysDelta += savedKeysDelta
        statsFlushJob?.cancel()
        statsFlushJob = viewModelScope.launch {
            kotlinx.coroutines.delay(2500L)
            flushTypingStats()
        }
    }

    private suspend fun flushTypingStats() {
        val w = pendingWordsDelta
        val s = pendingSwipesDelta
        val k = pendingSavedKeysDelta
        if (w == 0 && s == 0 && k == 0) return
        pendingWordsDelta = 0
        pendingSwipesDelta = 0
        pendingSavedKeysDelta = 0
        prefsRepo.incrementTypingStats(wordsDelta = w, swipesDelta = s, savedKeysDelta = k)
    }

    private fun refreshPredictions() {
        val fullText = _sandboxText.value
        val cursor = _sandboxCursor.value.coerceIn(0, fullText.length)
        val textBeforeCursor = fullText.substring(0, cursor)
        val token = extractCurrentToken(textBeforeCursor)
        val prev = extractPreviousWord(textBeforeCursor.dropLast(token.length))
        val p = prefs.value

        predictionJob?.cancel()
        val ready = predictionEngine.isReady()
        val instant = predictionEngine.predictFast(
            currentToken = token,
            previousWord = prev,
            activeLanguageCodes = p.activeLanguageCodes,
            autoCorrectEnabled = p.autoCorrectEnabled,
            transliterationEnabled = p.transliterationEnabled,
            currentLanguageCode = p.currentLanguageCode
        )
        _predictions.value = instant
        refreshInlineChecks(fullText = fullText, token = token, p = p)

        val needsDbBigramLookup = token.isEmpty() && !predictionEngine.hasCachedBigram(prev)
        val needsRemoteBilingual = token.length >= 2 && p.activeLanguageCodes.size > 1

        if (ready && !needsDbBigramLookup && !needsRemoteBilingual) {
            return
        }

        predictionJob = viewModelScope.launch {
            val next = if (!ready || needsDbBigramLookup) {
                withContext(Dispatchers.Default) {
                    predictionEngine.predict(
                        currentToken = token,
                        previousWord = prev,
                        activeLanguageCodes = p.activeLanguageCodes,
                        autoCorrectEnabled = p.autoCorrectEnabled,
                        transliterationEnabled = p.transliterationEnabled,
                        currentLanguageCode = p.currentLanguageCode
                    )
                }.also { _predictions.value = it }
            } else {
                instant
            }

            if (needsRemoteBilingual) {
                val primaryPrefix = p.currentLanguageCode.substringBefore("_").lowercase()
                val secondaryCode = p.activeLanguageCodes.firstOrNull {
                    it.substringBefore("_").lowercase() != primaryPrefix
                } ?: return@launch
                val secondaryPrefixes = p.activeLanguageCodes
                    .map { it.substringBefore("_").lowercase() }
                    .filter { it != primaryPrefix }
                    .distinct()
                if (!predictionEngine.hasBilingualMatchForToken(token, secondaryPrefixes, primaryPrefix)) {
                    val sourceName = LanguageCatalog.getByCode(p.currentLanguageCode).displayName
                    val targetName = LanguageCatalog.getByCode(secondaryCode).displayName
                    val instantCached = aiRepo.getCachedWordTranslation(token, targetName)
                    if (instantCached != null &&
                        !instantCached.equals(next.center, ignoreCase = true) &&
                        !instantCached.equals(next.left, ignoreCase = true)
                    ) {
                        _predictions.value = next.copy(right = instantCached)
                    } else {
                        kotlinx.coroutines.delay(220L)
                        val translated = aiRepo.translateSingleWordCached(token, targetName, sourceName)
                        if (!translated.isNullOrBlank() &&
                            !translated.equals(next.center, ignoreCase = true) &&
                            !translated.equals(next.left, ignoreCase = true)
                        ) {
                            _predictions.value = next.copy(right = translated)
                        }
                    }
                }
            }
        }
    }

    private fun refreshInlineChecks(fullText: String, token: String, p: KeyboardPreferences) {
        inlineCheckJob?.cancel()
        inlineCheckJob = viewModelScope.launch(Dispatchers.Default) {
            val grammar = if (p.grammarCheckEnabled) {
                InlineGrammarEngine.analyze(
                    text = fullText,
                    languageCode = p.currentLanguageCode,
                    enabled = true,
                    dismissedKeys = dismissedGrammarKeys.toSet(),
                    maxSuggestions = 1
                ).firstOrNull()
            } else {
                null
            }
            val spelling = if (p.inlineSpellingEnabled && token.length >= 2) {
                predictionEngine.suggestSpellingCandidates(
                    word = token,
                    activeLanguageCodes = p.activeLanguageCodes,
                    limit = 3
                )
            } else {
                emptyList()
            }
            _grammarSuggestion.value = grammar
            _spellingCandidates.value = spelling
        }
    }

    fun applyGrammarSuggestion(suggestion: GrammarSuggestion) {
        val current = _sandboxText.value
        val updated = InlineGrammarEngine.applySuggestion(current, suggestion) ?: run {
            _grammarSuggestion.value = null
            return
        }
        lastGrammarUndoSnapshot = current
        lastGrammarUndoCursor = _sandboxCursor.value
        _canUndoGrammar.value = true
        val delta = suggestion.replacement.length - suggestion.original.length
        val nextCursor = if (_sandboxCursor.value > suggestion.endIndex) {
            (_sandboxCursor.value + delta).coerceIn(0, updated.length)
        } else {
            (suggestion.startIndex + suggestion.replacement.length).coerceIn(0, updated.length)
        }
        _grammarSuggestion.value = null
        _sandboxText.value = updated
        _sandboxCursor.value = nextCursor
        refreshPredictions()
    }

    fun dismissGrammarSuggestion(suggestion: GrammarSuggestion) {
        dismissedGrammarKeys.add(suggestion.stableKey)
        if (_grammarSuggestion.value?.stableKey == suggestion.stableKey) {
            _grammarSuggestion.value = null
        }
    }

    fun undoGrammarSuggestion() {
        val snap = lastGrammarUndoSnapshot ?: return
        lastGrammarUndoSnapshot = null
        _canUndoGrammar.value = false
        _sandboxText.value = snap
        _sandboxCursor.value = lastGrammarUndoCursor.coerceIn(0, snap.length)
        refreshPredictions()
    }

    // Inline Keyboard Copilot & Translator
    fun runInlineCopilotAsk(prompt: String) {
        launchInlineAi { aiRepo.streamCopilotChat(emptyList(), prompt) }
    }

    fun runInlineToneRewrite(sourceText: String, tone: RewriteTone) {
        val langName = LanguageCatalog.getByCode(prefs.value.currentLanguageCode).displayName
        launchInlineAi { aiRepo.streamToneRewrite(sourceText, tone, langName) }
    }

    fun runInlineEnhance(sourceText: String, enhancement: TextEnhancement) {
        val langName = LanguageCatalog.getByCode(prefs.value.currentLanguageCode).displayName
        launchInlineAi { aiRepo.streamTextEnhancement(sourceText, enhancement, langName) }
    }

    fun runInlineCompose(topic: String, tone: RewriteTone, format: ComposeFormat = ComposeFormat.MESSAGE) {
        val langName = LanguageCatalog.getByCode(prefs.value.currentLanguageCode).displayName
        launchInlineAi { aiRepo.streamComposeDraft(topic, tone, format, ComposeLength.SHORT, langName) }
    }

    fun runInlineTranslate(
        text: String,
        sourceLang: String,
        targetLang: String,
        preferFreeGoogle: Boolean = false
    ) {
        if (text.isBlank()) {
            inlineAiJob?.cancel()
            _inlineCopilotLoading.value = false
            _inlineCopilotError.value = null
            _inlineCopilotOutput.value = ""
            return
        }
        launchInlineAi(preservePreviousOutput = true) {
            aiRepo.streamTranslation(text, sourceLang, targetLang, preferFreeGoogle)
        }
    }

    fun runInlineRewriteAllTones(sourceText: String) {
        val clean = sourceText.trim()
        if (clean.isEmpty()) return
        val langName = LanguageCatalog.getByCode(prefs.value.currentLanguageCode).displayName
        inlineAiJob?.cancel()
        inlineAiJob = viewModelScope.launch {
            ensureAppCheckConfigured(appContext)
            _inlineMultiToneLoading.value = true
            _inlineCopilotError.value = null
            try {
                _inlineMultiToneOutput.value = aiRepo.rewriteAllTones(clean, langName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Inline multi-tone rewrite failed", e)
                _inlineCopilotError.value = e.localizedMessage ?: "Multi-tone comparison failed."
            } finally {
                _inlineMultiToneLoading.value = false
            }
        }
    }

    private fun launchInlineAi(
        preservePreviousOutput: Boolean = false,
        streamBlock: () -> kotlinx.coroutines.flow.Flow<String>
    ) {
        inlineAiJob?.cancel()
        inlineAiJob = viewModelScope.launch {
            ensureAppCheckConfigured(appContext)
            _inlineCopilotLoading.value = true
            _inlineCopilotError.value = null
            if (!preservePreviousOutput) {
                _inlineCopilotOutput.value = ""
            }
            try {
                streamBlock().collectLatest { _inlineCopilotOutput.value = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Inline Copilot failed", e)
                _inlineCopilotError.value = e.localizedMessage ?: "Copilot request failed."
            } finally {
                _inlineCopilotLoading.value = false
            }
        }
    }

    // Full Copilot Chat
    fun sendCopilotChat(userMessage: String) {
        val trimmed = userMessage.trim()
        if (trimmed.isEmpty()) return
        val priorHistory = _chatMessages.value.map { it.isUser to it.text }
        _chatMessages.value = _chatMessages.value + CopilotChatMessage(isUser = true, text = trimmed)

        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            ensureAppCheckConfigured(appContext)
            _chatState.value = AiStreamState.Loading
            try {
                var finalReply = ""
                aiRepo.streamCopilotChat(priorHistory, trimmed).collectLatest { chunk ->
                    finalReply = chunk
                    _chatState.value = AiStreamState.Streaming(chunk)
                }
                if (finalReply.isNotBlank()) {
                    _chatMessages.value = _chatMessages.value + CopilotChatMessage(isUser = false, text = finalReply)
                    _chatState.value = AiStreamState.Success(finalReply)
                } else {
                    _chatState.value = AiStreamState.Error("Copilot returned an empty response.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Copilot chat failed", e)
                _chatState.value = AiStreamState.Error(e.localizedMessage ?: "Copilot request failed.")
            }
        }
    }

    fun clearCopilotChat() {
        _chatMessages.value = emptyList()
        _chatState.value = AiStreamState.Idle
    }

    // Studio Tone Rewrite
    fun rewriteTone(text: String, tone: RewriteTone) {
        if (text.isBlank()) return
        val langName = LanguageCatalog.getByCode(prefs.value.currentLanguageCode).displayName
        rewriteJob?.cancel()
        rewriteJob = viewModelScope.launch {
            ensureAppCheckConfigured(appContext)
            _rewriteState.value = AiStreamState.Loading
            try {
                var finalOut = ""
                aiRepo.streamToneRewrite(text, tone, langName).collectLatest { chunk ->
                    finalOut = chunk
                    _rewriteState.value = AiStreamState.Streaming(chunk)
                }
                _rewriteState.value = if (finalOut.isNotBlank()) {
                    AiStreamState.Success(finalOut)
                } else {
                    AiStreamState.Error("Model returned an empty rewrite.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Rewrite failed", e)
                _rewriteState.value = AiStreamState.Error(e.localizedMessage ?: "Rewrite failed.")
            }
        }
    }

    fun rewriteAllTonesInStudio(sourceText: String) {
        val clean = sourceText.trim()
        if (clean.isEmpty()) return
        val langName = LanguageCatalog.getByCode(prefs.value.currentLanguageCode).displayName
        rewriteJob?.cancel()
        rewriteJob = viewModelScope.launch {
            ensureAppCheckConfigured(appContext)
            _multiToneLoading.value = true
            _multiToneError.value = null
            try {
                _multiToneResult.value = aiRepo.rewriteAllTones(clean, langName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Multi-tone rewrite failed", e)
                _multiToneError.value = e.localizedMessage ?: "Multi-tone comparison failed."
            } finally {
                _multiToneLoading.value = false
            }
        }
    }

    // Studio Compose
    fun composeDraft(topic: String, tone: RewriteTone, format: ComposeFormat, length: ComposeLength) {
        if (topic.isBlank()) return
        val langName = LanguageCatalog.getByCode(prefs.value.currentLanguageCode).displayName
        composeJob?.cancel()
        composeJob = viewModelScope.launch {
            ensureAppCheckConfigured(appContext)
            _composeState.value = AiStreamState.Loading
            try {
                var finalOut = ""
                aiRepo.streamComposeDraft(topic, tone, format, length, langName).collectLatest { chunk ->
                    finalOut = chunk
                    _composeState.value = AiStreamState.Streaming(chunk)
                }
                _composeState.value = if (finalOut.isNotBlank()) {
                    AiStreamState.Success(finalOut)
                } else {
                    AiStreamState.Error("Model returned an empty draft.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Compose failed", e)
                _composeState.value = AiStreamState.Error(e.localizedMessage ?: "Compose failed.")
            }
        }
    }

    // Studio Translator (All Languages)
    fun translateInStudio(
        text: String,
        sourceLang: String,
        targetLang: String,
        preferFreeGoogle: Boolean = false
    ) {
        if (text.isBlank()) {
            translateJob?.cancel()
            _translateState.value = AiStreamState.Idle
            return
        }
        translateJob?.cancel()
        translateJob = viewModelScope.launch {
            ensureAppCheckConfigured(appContext)
            _translateState.value = AiStreamState.Loading
            try {
                var finalOut = ""
                aiRepo.streamTranslation(text, sourceLang, targetLang, preferFreeGoogle).collectLatest { chunk ->
                    finalOut = chunk
                    _translateState.value = AiStreamState.Streaming(chunk)
                }
                _translateState.value = if (finalOut.isNotBlank()) {
                    AiStreamState.Success(finalOut)
                } else {
                    AiStreamState.Error("Translator returned an empty response.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Translation failed", e)
                _translateState.value = AiStreamState.Error(e.localizedMessage ?: "Translation failed.")
            }
        }
    }

    // SmartFix JSON analysis for sandbox text
    fun runSmartFixOnSandbox() {
        val text = _sandboxText.value.trim()
        if (text.isEmpty()) return
        val langName = LanguageCatalog.getByCode(prefs.value.currentLanguageCode).displayName
        viewModelScope.launch {
            ensureAppCheckConfigured(appContext)
            _smartFixLoading.value = true
            _smartFixError.value = null
            try {
                _smartFixResult.value = aiRepo.analyzeAndSmartFix(text, langName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "SmartFix failed", e)
                _smartFixError.value = e.localizedMessage ?: "Smart check failed."
            } finally {
                _smartFixLoading.value = false
            }
        }
    }

    fun applyOfflineSpellcheck(text: String): String? {
        val clean = text.trim()
        if (clean.isEmpty()) return null
        return predictionEngine.applySpellCorrections(clean, prefs.value.activeLanguageCodes)
            .takeIf { it.isNotBlank() }
    }

    fun dismissSmartFix() {
        _smartFixResult.value = null
        _smartFixError.value = null
    }

    // AI Image & Meme Generator
    fun generateAiMemeOrImage(
        prompt: String,
        style: AiArtStyle,
        topCaption: String,
        bottomCaption: String
    ) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            ensureAppCheckConfigured(appContext)
            _imageGenState.value = ImageGenState.Loading
            try {
                val bitmap = aiRepo.generateImageOrMeme(prompt, style, topCaption, bottomCaption)
                val saved = localRepo.saveAiBitmap(bitmap, prompt, style.label, topCaption, bottomCaption)
                _imageGenState.value = ImageGenState.Success(bitmap, saved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageGenState.value = ImageGenState.Error(e.localizedMessage ?: "Image generation failed.")
            }
        }
    }

    fun applySavedCreationAsTheme(entity: SavedAiCreationEntity) {
        val uri = Uri.fromFile(File(entity.filePath)).toString()
        viewModelScope.launch {
            prefsRepo.setCustomPhotoTheme(uri)
        }
    }

    fun deleteSavedCreation(entity: SavedAiCreationEntity) {
        viewModelScope.launch { localRepo.deleteAiCreation(entity) }
    }

    fun shareSavedCreation(context: Context, filePath: String) {
        val file = File(filePath)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share AI Creation"))
    }

    fun activateVoiceRotationGrace() {
        val active = _isVoiceListening.value ||
            _ramblerStage.value == com.example.ime.RamblerDictationStage.LISTENING ||
            _ramblerStage.value == com.example.ime.RamblerDictationStage.REFINING
        voiceRotationGrace.onConfigurationChanged(isListeningOrFinishing = active)
    }

    private fun releaseVoiceRecognizer(cancelPolishJob: Boolean = true) {
        _isVoiceListening.value = false
        if (cancelPolishJob) {
            voicePolishJob?.cancel()
            voicePolishJob = null
            _ramblerStage.value = com.example.ime.RamblerDictationStage.IDLE
            _liveVoiceTranscript.value = ""
            _liveFillersRemovedCount.value = 0
            _liveRemovedFillers.value = emptyList()
        }
        _voiceRmsLevel.value = 0f
        runCatching { speechRecognizer?.cancel() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }

    fun cancelVoiceRecognition() {
        voiceRotationGrace.clear()
        _voiceError.value = null
        _pendingVoicePolish.value = null
        releaseVoiceRecognizer(cancelPolishJob = true)
    }

    fun retryVoiceRecognition() {
        cancelVoiceRecognition()
        startVoiceRecognition()
    }

    fun applyPendingVoicePolish() {
        val pending = _pendingVoicePolish.value ?: return
        _pendingVoicePolish.value = null
        pasteToSandbox("$pending ")
    }

    fun dismissPendingVoicePolish() {
        _pendingVoicePolish.value = null
    }

    // Voice typing powered by Android SpeechRecognizer + optional Firebase AI Logic cleanup
    fun startVoiceRecognition() {
        if (_isVoiceListening.value || _ramblerStage.value == com.example.ime.RamblerDictationStage.REFINING) {
            runCatching { speechRecognizer?.stopListening() }
            voiceRotationGrace.clear()
            releaseVoiceRecognizer()
            return
        }
        _voiceError.value = null
        _pendingVoicePolish.value = null
        _liveVoiceTranscript.value = ""
        _liveFillersRemovedCount.value = 0
        _liveRemovedFillers.value = emptyList()
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _ramblerStage.value = com.example.ime.RamblerDictationStage.ERROR
            _voiceError.value = "Speech recognition service is not installed on this device."
            return
        }
        val lockedLanguageTag = prefs.value.currentLanguageCode.replace('_', '-')
        val activeLanguageName = LanguageCatalog.getByCode(prefs.value.currentLanguageCode).displayName
        val ramblerEnabled = prefs.value.ramblerVoiceEnabled
        try {
            releaseVoiceRecognizer()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isVoiceListening.value = true
                        _ramblerStage.value = com.example.ime.RamblerDictationStage.LISTENING
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = com.example.ime.RamblerVoiceProcessor.normalizeRmsDb(rmsdB)
                        val prev = _voiceRmsLevel.value
                        _voiceRmsLevel.value = if (normalized > prev) {
                            (prev * 0.25f) + (normalized * 0.75f)
                        } else {
                            (prev * 0.68f) + (normalized * 0.32f)
                        }
                    }
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        // Keep session alive until onResults arrives so rotation grace window preserves transcript
                        _isVoiceListening.value = false
                    }
                    override fun onError(error: Int) {
                        releaseVoiceRecognizer()
                        _ramblerStage.value = com.example.ime.RamblerDictationStage.ERROR
                        _voiceError.value = when (error) {
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard — tap Mic to try again."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Voice input network error."
                            else -> "Voice input unavailable (code $error)."
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val partialRaw = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!partialRaw.isNullOrBlank()) {
                            val live = com.example.ime.RamblerVoiceProcessor.processDetailed(
                                rawTranscript = partialRaw,
                                enabled = ramblerEnabled,
                                languageCode = lockedLanguageTag
                            )
                            _liveVoiceTranscript.value = live.cleanedText
                            _liveFillersRemovedCount.value = live.fillersRemovedCount
                            _liveRemovedFillers.value = live.removedFillers
                        }
                    }
                    override fun onResults(results: Bundle?) {
                        val rawSpoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (rawSpoken.isNullOrBlank()) {
                            releaseVoiceRecognizer()
                            return
                        }
                        val command = com.example.ime.RamblerVoiceProcessor.parseVoiceCommand(
                            rawTranscript = rawSpoken,
                            languageCode = lockedLanguageTag
                        )
                        when (command.type) {
                            com.example.ime.VoiceCommandType.DELETE_LAST_WORD -> {
                                releaseVoiceRecognizer()
                                val next = com.example.ime.RamblerVoiceProcessor.deleteLastWord(_sandboxText.value)
                                updateSandboxText(next, next.length)
                                return
                            }
                            com.example.ime.VoiceCommandType.DELETE_LAST_SENTENCE -> {
                                releaseVoiceRecognizer()
                                val next = com.example.ime.RamblerVoiceProcessor.deleteLastSentence(_sandboxText.value)
                                updateSandboxText(next, next.length)
                                return
                            }
                            com.example.ime.VoiceCommandType.NEW_LINE -> {
                                releaseVoiceRecognizer()
                                onSandboxEnter()
                                return
                            }
                            com.example.ime.VoiceCommandType.NEW_PARAGRAPH -> {
                                releaseVoiceRecognizer()
                                onSandboxEnter()
                                onSandboxEnter()
                                return
                            }
                            com.example.ime.VoiceCommandType.AI_REWRITE -> {
                                releaseVoiceRecognizer()
                                val current = _sandboxText.value
                                if (current.isNotBlank()) {
                                    runInlineCopilotAsk("${command.payload}: $current")
                                }
                                return
                            }
                            com.example.ime.VoiceCommandType.NONE -> Unit
                        }

                        val detailed = com.example.ime.RamblerVoiceProcessor.processDetailed(
                            rawTranscript = rawSpoken,
                            enabled = ramblerEnabled,
                            languageCode = lockedLanguageTag
                        )
                        _liveVoiceTranscript.value = detailed.cleanedText
                        _liveFillersRemovedCount.value = detailed.fillersRemovedCount
                        _liveRemovedFillers.value = detailed.removedFillers
                        val baseText = detailed.cleanedText
                        if (baseText.isBlank()) {
                            releaseVoiceRecognizer()
                            return
                        }
                        if (!com.example.ime.RamblerVoiceProcessor.shouldUseGeminiPolish(detailed, ramblerEnabled)) {
                            releaseVoiceRecognizer()
                            pasteToSandbox("$baseText ")
                            return
                        }
                        val snapshotBeforePolish = _sandboxText.value
                        lastVoiceEditorSnapshot = snapshotBeforePolish
                        releaseVoiceRecognizer(cancelPolishJob = false)
                        _ramblerStage.value = com.example.ime.RamblerDictationStage.REFINING
                        voicePolishJob?.cancel()
                        voicePolishJob = viewModelScope.launch {
                            try {
                                ensureAppCheckConfigured(appContext)
                                val polished = aiRepo.polishRamblerTranscript(
                                    transcript = baseText,
                                    languageName = activeLanguageName
                                )
                                val finalText = polished.ifBlank { baseText }
                                if (com.example.ime.VoiceEditGuard.canAutoApply(snapshotBeforePolish, _sandboxText.value)) {
                                    pasteToSandbox("$finalText ")
                                } else {
                                    _pendingVoicePolish.value = finalText
                                }
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (e: Exception) {
                                Log.w("SwiftKeyViewModel", "Voice AI polish failed; using cleaned transcript", e)
                                if (com.example.ime.VoiceEditGuard.canAutoApply(snapshotBeforePolish, _sandboxText.value)) {
                                    pasteToSandbox("$baseText ")
                                } else {
                                    _pendingVoicePolish.value = baseText
                                }
                            } finally {
                                _ramblerStage.value = com.example.ime.RamblerDictationStage.IDLE
                                _liveVoiceTranscript.value = ""
                                _liveFillersRemovedCount.value = 0
                                _liveRemovedFillers.value = emptyList()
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
            _isVoiceListening.value = true
            _ramblerStage.value = com.example.ime.RamblerDictationStage.LISTENING
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            releaseVoiceRecognizer()
            _ramblerStage.value = com.example.ime.RamblerDictationStage.ERROR
            _voiceError.value = e.localizedMessage ?: "Unable to start microphone."
        }
    }

    // Contacts lookup (called after READ_CONTACTS permission granted)
    fun loadContactsForQuickInsert() {
        viewModelScope.launch {
            val names = withContext(Dispatchers.IO) {
                val list = mutableListOf<String>()
                runCatching {
                    appContext.contentResolver.query(
                        ContactsContract.Contacts.CONTENT_URI,
                        arrayOf(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY),
                        null,
                        null,
                        "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} ASC"
                    )?.use { cursor ->
                        val idx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                        while (cursor.moveToNext() && list.size < 25) {
                            if (idx >= 0) {
                                cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { list.add(it) }
                            }
                        }
                    }
                }
                list
            }
            _contactSuggestions.value = names
        }
    }

    // Preferences & Room actions
    fun selectTheme(themeId: String) {
        viewModelScope.launch { prefsRepo.setTheme(themeId) }
    }

    fun setCustomPhotoTheme(uriString: String) {
        viewModelScope.launch { prefsRepo.setCustomPhotoTheme(uriString) }
    }

    fun updateCustomPhotoTuning(dim: Float, keyOpacity: Float) {
        viewModelScope.launch { prefsRepo.updateCustomPhotoTuning(dim, keyOpacity) }
    }

    fun toggleLanguage(code: String, onLimitReached: () -> Unit) {
        viewModelScope.launch {
            val ok = prefsRepo.toggleActiveLanguage(code)
            if (!ok && code !in prefs.value.activeLanguageCodes) {
                onLimitReached()
            }
            refreshPredictions()
        }
    }

    fun setCurrentLanguage(code: String) {
        viewModelScope.launch {
            prefsRepo.setCurrentLanguage(code)
            refreshPredictions()
        }
    }

    fun cycleLanguage() {
        viewModelScope.launch {
            prefsRepo.cycleNextLanguage()
            refreshPredictions()
        }
    }

    fun setHeightScale(scale: Float) {
        viewModelScope.launch { prefsRepo.setHeightScale(scale) }
    }

    fun setKeyboardSizeAndPosition(heightScale: Float? = null, widthScale: Float? = null, offsetRatio: Float? = null) {
        viewModelScope.launch { prefsRepo.setKeyboardSizeAndPosition(heightScale, widthScale, offsetRatio) }
    }

    fun resetKeyboardSizeAndPosition() {
        viewModelScope.launch { prefsRepo.resetKeyboardSizeAndPosition() }
    }

    fun setLayoutMode(mode: KeyboardLayoutMode) {
        viewModelScope.launch { prefsRepo.setLayoutMode(mode) }
    }

    fun setKeyRowPreset(preset: KeyRowPreset) {
        viewModelScope.launch { prefsRepo.setKeyRowPreset(preset) }
    }

    fun setEmojiFontStyle(style: String) {
        viewModelScope.launch { prefsRepo.setEmojiFontStyle(style) }
    }

    fun updateToggles(
        showNumberRow: Boolean? = null,
        showArrowKeys: Boolean? = null,
        showKeyBorders: Boolean? = null,
        swipeToTypeEnabled: Boolean? = null,
        autoCorrectEnabled: Boolean? = null,
        autoCapitalizeEnabled: Boolean? = null,
        doubleSpacePeriod: Boolean? = null,
        soundOnKeypress: Boolean? = null,
        hapticOnKeypress: Boolean? = null,
        emojiPredictionsEnabled: Boolean? = null,
        showQuickEmojiStrip: Boolean? = null,
        dedicatedEmojiKey: Boolean? = null,
        emojiOnEnterKey: Boolean? = null,
        transliterationEnabled: Boolean? = null,
        undoAutocorrectOnBackspace: Boolean? = null,
        quickPredictionInsert: Boolean? = null,
        autoSpaceAfterPunctuation: Boolean? = null,
        spacebarCursorControl: Boolean? = null,
        quickDeleteEnabled: Boolean? = null,
        showPredictionsAfterFlow: Boolean? = null,
        grammarCheckEnabled: Boolean? = null,
        inlineSpellingEnabled: Boolean? = null,
        incognitoMode: Boolean? = null,
        showAlternateSymbolRow: Boolean? = null
    ) {
        viewModelScope.launch {
            prefsRepo.updateTypingToggles(
                showNumberRow = showNumberRow,
                showArrowKeys = showArrowKeys,
                showKeyBorders = showKeyBorders,
                swipeToTypeEnabled = swipeToTypeEnabled,
                autoCorrectEnabled = autoCorrectEnabled,
                autoCapitalizeEnabled = autoCapitalizeEnabled,
                doubleSpacePeriod = doubleSpacePeriod,
                soundOnKeypress = soundOnKeypress,
                hapticOnKeypress = hapticOnKeypress,
                emojiPredictionsEnabled = emojiPredictionsEnabled,
                showQuickEmojiStrip = showQuickEmojiStrip,
                dedicatedEmojiKey = dedicatedEmojiKey,
                emojiOnEnterKey = emojiOnEnterKey,
                transliterationEnabled = transliterationEnabled,
                undoAutocorrectOnBackspace = undoAutocorrectOnBackspace,
                quickPredictionInsert = quickPredictionInsert,
                autoSpaceAfterPunctuation = autoSpaceAfterPunctuation,
                spacebarCursorControl = spacebarCursorControl,
                quickDeleteEnabled = quickDeleteEnabled,
                showPredictionsAfterFlow = showPredictionsAfterFlow,
                grammarCheckEnabled = grammarCheckEnabled,
                inlineSpellingEnabled = inlineSpellingEnabled,
                incognitoMode = incognitoMode,
                showAlternateSymbolRow = showAlternateSymbolRow
            )
            refreshPredictions()
        }
    }

    fun setFeedbackTuning(
        hapticIntensityLevel: Int? = null,
        soundVolume: Float? = null,
        longPressDelayMs: Int? = null,
        soundProfile: String? = null
    ) {
        viewModelScope.launch {
            prefsRepo.setFeedbackTuning(hapticIntensityLevel, soundVolume, longPressDelayMs, soundProfile)
        }
    }

    fun moveToolbarItem(fromIndex: Int, toIndex: Int) {
        viewModelScope.launch { prefsRepo.moveToolbarItem(fromIndex, toIndex) }
    }

    fun toggleToolbarItem(toolId: String) {
        viewModelScope.launch { prefsRepo.toggleToolbarItem(toolId) }
    }

    fun resetToolbarOrder() {
        viewModelScope.launch { prefsRepo.resetToolbarOrder() }
    }

    fun addCustomLearnedSlang(word: String) {
        val clean = word.trim()
        if (clean.length < 2) return
        viewModelScope.launch {
            localRepo.recordTypedWord(clean, null, prefs.value.currentLanguageCode, isSlangOrNickname = true)
            predictionEngine.invalidateLearnedCache()
            refreshPredictions()
        }
    }

    fun deleteLearnedWord(id: Long) {
        viewModelScope.launch {
            localRepo.deleteLearnedWord(id)
            predictionEngine.invalidateLearnedCache()
            refreshPredictions()
        }
    }

    fun removePredictionWord(word: String) {
        val clean = word.trim()
        if (clean.isEmpty()) return
        predictionEngine.blockWord(clean)
        viewModelScope.launch {
            localRepo.deleteWordByText(clean)
            prefsRepo.addBlockedPredictionWord(clean)
            refreshPredictions()
        }
    }

    fun setTranslatorLanguages(sourceLang: String? = null, targetLang: String? = null) {
        viewModelScope.launch {
            prefsRepo.setTranslatorLanguages(sourceLang = sourceLang, targetLang = targetLang)
        }
    }

    fun setActiveFontStyle(styleId: String) {
        viewModelScope.launch {
            prefsRepo.setActiveFontStyle(styleId)
        }
    }

    fun setAmoledPureBlackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAmoledPureBlackEnabled(enabled)
        }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setDynamicColorEnabled(enabled)
        }
    }

    fun setRoundedKeycapsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setRoundedKeycapsEnabled(enabled)
        }
    }

    fun setRamblerVoiceEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setRamblerVoiceEnabled(enabled)
        }
    }

    fun setAutoCheckUpdatesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoCheckUpdatesEnabled(enabled)
            UpdateCheckScheduler.scheduleOrCancel(
                context = appContext,
                enabled = enabled,
                repoSlug = prefs.value.githubRepoSlug
            )
        }
    }

    fun setUpdateNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setUpdateNotificationsEnabled(enabled)
        }
    }

    fun clearPersonalDictionary() {
        viewModelScope.launch {
            localRepo.clearPersonalDictionary()
            prefsRepo.clearBlockedPredictionWords()
            predictionEngine.invalidateLearnedCache()
            refreshPredictions()
        }
    }

    fun toggleClipboardPin(clip: ClipboardItemEntity) {
        viewModelScope.launch {
            val updated = localRepo.toggleClipboardPin(clip.id, clip.isPinned)
            if (updated != null && prefs.value.syncClipboardHistory) {
                pinnedClipboardSyncManager.pushClipboardPinChange(updated)
            }
        }
    }

    fun deleteClipboardItem(clip: ClipboardItemEntity) {
        viewModelScope.launch {
            localRepo.deleteClipboardItem(clip.id)
            pinnedClipboardSyncManager.pushClipboardDeleted(clip)
        }
    }

    fun restoreClipboardItem(clip: ClipboardItemEntity) {
        viewModelScope.launch { localRepo.restoreClipboardItem(clip) }
    }

    fun clearUnpinnedClipboard() {
        viewModelScope.launch { localRepo.clearUnpinnedClipboard() }
    }

    fun saveCustomClipboardClip(text: String, pinImmediately: Boolean = false) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val saved = localRepo.saveClipboardText(clean)
            if (saved != null && pinImmediately && !saved.isPinned) {
                val pinned = localRepo.toggleClipboardPin(saved.id, false)
                if (pinned != null && prefs.value.syncClipboardHistory) {
                    pinnedClipboardSyncManager.pushClipboardPinChange(pinned)
                }
            }
        }
    }

    fun updateClipboardSettings(
        rememberCopiedItems: Boolean? = null,
        rememberScreenshots: Boolean? = null,
        clipboardSingleColumn: Boolean? = null,
        clipboardSortOrder: String? = null,
        syncClipboardHistory: Boolean? = null,
        showLastClipOnPredictionBar: Boolean? = null,
        clipboardRetentionHours: Int? = null
    ) {
        viewModelScope.launch {
            prefsRepo.updateClipboardSettings(
                rememberCopiedItems = rememberCopiedItems,
                rememberScreenshots = rememberScreenshots,
                clipboardSingleColumn = clipboardSingleColumn,
                clipboardSortOrder = clipboardSortOrder,
                syncClipboardHistory = syncClipboardHistory,
                showLastClipOnPredictionBar = showLastClipOnPredictionBar,
                clipboardRetentionHours = clipboardRetentionHours
            )
            if (clipboardRetentionHours != null) {
                runCatching { localRepo.pruneExpiredUnpinnedClipboard(clipboardRetentionHours) }
            }
        }
    }

    fun updateBackupSettings(
        syncPredictionsBackup: Boolean? = null,
        syncPinnedAndShortcutsBackup: Boolean? = null,
        backupWifiOnly: Boolean? = null,
        syncClipboardHistory: Boolean? = null
    ) {
        viewModelScope.launch {
            prefsRepo.updateBackupSettings(
                syncPredictionsBackup = syncPredictionsBackup,
                syncPinnedAndShortcutsBackup = syncPinnedAndShortcutsBackup,
                backupWifiOnly = backupWifiOnly,
                syncClipboardHistory = syncClipboardHistory
            )
        }
    }

    fun clearBackupTransferState() {
        _backupTransferState.value = BackupTransferState.Idle
    }

    fun importSwiftKeyVocabulary(uri: Uri) {
        viewModelScope.launch {
            _backupTransferState.value = BackupTransferState.Working("Importing vocabulary.txt...")
            try {
                val (imported, skipped) = withContext(Dispatchers.IO) {
                    val raw = appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: throw IllegalStateException("Could not open selected vocabulary file.")
                    val parsedWords = SwiftKeyBackupCodec.parseVocabularyTxt(raw)
                    if (parsedWords.isEmpty()) {
                        return@withContext 0 to 0
                    }
                    val result = localRepo.importVocabularyWords(
                        words = parsedWords,
                        defaultLanguageCode = prefs.value.currentLanguageCode
                    )
                    predictionEngine.notifyBulkVocabularyImported()
                    result
                }
                refreshPredictions()
                val msg = if (imported == 0 && skipped == 0) {
                    "No valid words found in selected file."
                } else {
                    "Imported $imported words" + if (skipped > 0) " ($skipped already saved or skipped)" else ""
                }
                _backupTransferState.value = BackupTransferState.Success(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vocabulary import failed", e)
                _backupTransferState.value = BackupTransferState.Error(e.localizedMessage ?: "Failed to import vocabulary.txt")
            }
        }
    }

    fun importSwiftKeyClipboard(uri: Uri) {
        viewModelScope.launch {
            _backupTransferState.value = BackupTransferState.Working("Importing clipboard_sync.json...")
            try {
                val (imported, updated) = withContext(Dispatchers.IO) {
                    val raw = appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: throw IllegalStateException("Could not open selected clipboard JSON file.")
                    val parsedClips = SwiftKeyBackupCodec.parseClipboardSyncJson(raw)
                    if (parsedClips.isEmpty()) {
                        return@withContext 0 to 0
                    }
                    localRepo.importClipboardClips(parsedClips)
                }
                val msg = when {
                    imported == 0 && updated == 0 -> "No new clipboard items found in selected file."
                    updated > 0 -> "Imported $imported clips ($updated pinned)"
                    else -> "Imported $imported clipboard clips"
                }
                _backupTransferState.value = BackupTransferState.Success(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Clipboard import failed", e)
                _backupTransferState.value = BackupTransferState.Error(e.localizedMessage ?: "Failed to import clipboard_sync.json")
            }
        }
    }

    fun exportSwiftKeyVocabulary(uri: Uri) {
        viewModelScope.launch {
            _backupTransferState.value = BackupTransferState.Working("Exporting vocabulary.txt...")
            try {
                val count = withContext(Dispatchers.IO) {
                    val words = localRepo.getAllLearnedWordsOnce()
                    val encoded = SwiftKeyBackupCodec.encodeVocabularyTxt(words)
                    appContext.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
                        writer.write(encoded)
                    } ?: throw IllegalStateException("Could not write to selected destination.")
                    words.size
                }
                _backupTransferState.value = BackupTransferState.Success("Exported $count words to vocabulary.txt")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vocabulary export failed", e)
                _backupTransferState.value = BackupTransferState.Error(e.localizedMessage ?: "Failed to export vocabulary.txt")
            }
        }
    }

    fun exportSwiftKeyClipboard(uri: Uri) {
        viewModelScope.launch {
            _backupTransferState.value = BackupTransferState.Working("Exporting clipboard_sync.json...")
            try {
                val count = withContext(Dispatchers.IO) {
                    val clips = localRepo.getAllClipboardItemsOnce()
                    val encoded = SwiftKeyBackupCodec.encodeClipboardSyncJson(clips)
                    appContext.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
                        writer.write(encoded)
                    } ?: throw IllegalStateException("Could not write to selected destination.")
                    clips.size
                }
                _backupTransferState.value = BackupTransferState.Success("Exported $count clips to clipboard_sync.json")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Clipboard export failed", e)
                _backupTransferState.value = BackupTransferState.Error(e.localizedMessage ?: "Failed to export clipboard_sync.json")
            }
        }
    }

    fun setSpacebarBehavior(behavior: SpacebarBehavior) {
        viewModelScope.launch {
            prefsRepo.setSpacebarBehavior(behavior)
            refreshPredictions()
        }
    }

    fun saveTextShortcut(trigger: String, expandedText: String) {
        viewModelScope.launch {
            localRepo.upsertTextShortcut(trigger, expandedText)
            predictionEngine.invalidateShortcutsCache()
            refreshPredictions()
        }
    }

    fun deleteTextShortcut(id: Long) {
        viewModelScope.launch {
            localRepo.deleteTextShortcut(id)
            predictionEngine.invalidateShortcutsCache()
            refreshPredictions()
        }
    }

    fun openUpdateModal() {
        _showUpdateModal.value = true
        val configuredRepo = prefs.value.githubRepoSlug
        // Always refresh on opening the modal so cached release metadata cannot hide a newer release.
        if (configuredRepo.isNotBlank()) {
            checkForGitHubUpdate(configuredRepo, forceRefresh = true)
        }
    }

    fun dismissUpdateModal() {
        _showUpdateModal.value = false
    }

    fun checkForGitHubUpdate(repoSlugInput: String) {
        checkForGitHubUpdate(repoSlugInput, forceRefresh = true)
    }

    private fun checkForGitHubUpdate(repoSlugInput: String, forceRefresh: Boolean) {
        val clean = repoSlugInput.trim()
        viewModelScope.launch {
            prefsRepo.setGithubRepoSlug(clean)
            UpdateCheckScheduler.scheduleOrCancel(
                context = appContext,
                enabled = prefs.value.autoCheckUpdatesEnabled,
                repoSlug = clean
            )
            _updateCheckState.value = UpdateCheckUiState.Checking
            val res = GitHubReleaseUpdater.fetchLatestRelease(clean, appContext, forceRefresh = forceRefresh)
            _updateCheckState.value = res.fold(
                onSuccess = { release ->
                    val existingApk = GitHubReleaseUpdater.getExistingDownloadedApk(
                        context = appContext,
                        apkFileName = release.apkAssetName,
                        expectedSizeBytes = release.apkSizeBytes
                    )
                    if (existingApk != null && _apkDownloadState.value !is com.example.ui.components.ApkDownloadUiState.Downloading) {
                        val check = GitHubReleaseUpdater.inspectDownloadedApk(appContext, existingApk)
                        _apkDownloadState.value = com.example.ui.components.ApkDownloadUiState.ReadyToInstall(
                            fileName = existingApk.name,
                            filePath = existingApk.absolutePath,
                            sizeBytes = existingApk.length(),
                            isMatchingPackage = check.isMatchingPackage,
                            archivePackageName = check.archivePackageName,
                            archiveVersionName = check.archiveVersionName
                        )
                    } else if (_apkDownloadState.value !is com.example.ui.components.ApkDownloadUiState.Downloading) {
                        _apkDownloadState.value = com.example.ui.components.ApkDownloadUiState.Idle
                    }
                    UpdateCheckUiState.Available(release)
                },
                onFailure = { UpdateCheckUiState.Error(it.localizedMessage ?: "Failed to check GitHub releases") }
            )
        }
    }

    fun startInAppApkDownload(release: com.example.update.ReleaseUpdateInfo, forceRedownload: Boolean = false) {
        val url = release.apkDownloadUrl?.takeIf { it.isNotBlank() } ?: return
        val fileName = GitHubReleaseUpdater.sanitizeApkFileName(release.apkAssetName)
        if (!forceRedownload) {
            val cached = GitHubReleaseUpdater.getExistingDownloadedApk(
                context = appContext,
                apkFileName = fileName,
                expectedSizeBytes = release.apkSizeBytes
            )
            if (cached != null) {
                val check = GitHubReleaseUpdater.inspectDownloadedApk(appContext, cached)
                _apkDownloadState.value = com.example.ui.components.ApkDownloadUiState.ReadyToInstall(
                    fileName = cached.name,
                    filePath = cached.absolutePath,
                    sizeBytes = cached.length(),
                    isMatchingPackage = check.isMatchingPackage,
                    archivePackageName = check.archivePackageName,
                    archiveVersionName = check.archiveVersionName
                )
                return
            }
        }

        apkDownloadJob?.cancel()
        apkDownloadJob = viewModelScope.launch {
            _apkDownloadState.value = com.example.ui.components.ApkDownloadUiState.Downloading(
                fileName = fileName,
                bytesDownloaded = 0L,
                totalBytes = release.apkSizeBytes
            )
            val result = GitHubReleaseUpdater.downloadApkInApp(
                context = appContext,
                apkUrl = url,
                apkFileName = fileName,
                expectedSizeBytes = release.apkSizeBytes,
                expectedSha256 = release.sha256Digest,
                onSpeedProgress = { down, total, speedBps ->
                    _apkDownloadState.value = com.example.ui.components.ApkDownloadUiState.Downloading(
                        fileName = fileName,
                        bytesDownloaded = down,
                        totalBytes = total,
                        speedBytesPerSec = speedBps
                    )
                }
            )
            _apkDownloadState.value = result.fold(
                onSuccess = { file ->
                    val check = GitHubReleaseUpdater.inspectDownloadedApk(appContext, file)
                    com.example.ui.components.ApkDownloadUiState.ReadyToInstall(
                        fileName = file.name,
                        filePath = file.absolutePath,
                        sizeBytes = file.length(),
                        isMatchingPackage = check.isMatchingPackage && check.isMatchingSignature,
                        archivePackageName = check.archivePackageName,
                        archiveVersionName = check.archiveVersionName
                    )
                },
                onFailure = { err ->
                    com.example.ui.components.ApkDownloadUiState.Error(
                        err.localizedMessage ?: "Failed to download update inside the app."
                    )
                }
            )
        }
    }

    fun cancelInAppApkDownload() {
        apkDownloadJob?.cancel()
        apkDownloadJob = null
        _apkDownloadState.value = com.example.ui.components.ApkDownloadUiState.Idle
    }

    fun installDownloadedApk(filePath: String) {
        val apkFile = java.io.File(filePath)
        when (val res = GitHubReleaseUpdater.launchInAppApkInstaller(appContext, apkFile)) {
            is com.example.update.InstallLaunchResult.Launched -> Unit
            is com.example.update.InstallLaunchResult.NeedsPermission -> {
                _apkDownloadState.value = com.example.ui.components.ApkDownloadUiState.NeedsInstallPermission(
                    fileName = apkFile.name,
                    filePath = apkFile.absolutePath
                )
            }
            is com.example.update.InstallLaunchResult.Failed -> {
                _apkDownloadState.value = com.example.ui.components.ApkDownloadUiState.Error(res.message)
            }
        }
    }

    fun onResumeCheckInstallPermission() {
        val pending = _apkDownloadState.value as? com.example.ui.components.ApkDownloadUiState.NeedsInstallPermission
            ?: return
        val file = java.io.File(pending.filePath)
        if (!file.exists()) {
            _apkDownloadState.value = com.example.ui.components.ApkDownloadUiState.Idle
            return
        }
        val check = GitHubReleaseUpdater.inspectDownloadedApk(appContext, file)
        _apkDownloadState.value = com.example.ui.components.ApkDownloadUiState.ReadyToInstall(
            fileName = file.name,
            filePath = file.absolutePath,
            sizeBytes = file.length(),
            isMatchingPackage = check.isMatchingPackage,
            archivePackageName = check.archivePackageName,
            archiveVersionName = check.archiveVersionName
        )
        if (GitHubReleaseUpdater.canInstallUnknownApps(appContext)) {
            installDownloadedApk(file.absolutePath)
        }
    }

    override fun onCleared() {
        runCatching { systemClipboardManager?.removePrimaryClipChangedListener(primaryClipListener) }
        voiceRotationGrace.clear()
        releaseVoiceRecognizer()
        val w = pendingWordsDelta
        val s = pendingSwipesDelta
        val k = pendingSavedKeysDelta
        if (w > 0 || s > 0 || k > 0) {
            pendingWordsDelta = 0
            pendingSwipesDelta = 0
            pendingSavedKeysDelta = 0
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                runCatching { prefsRepo.incrementTypingStats(w, s, k) }
            }
        }
        super.onCleared()
    }
}
