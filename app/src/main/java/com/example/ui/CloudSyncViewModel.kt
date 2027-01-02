package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.local.ClipboardItemEntity
import com.example.data.local.LearnedWordEntity
import com.example.data.local.SwiftKeyLocalRepository
import com.example.data.prefs.KeyboardLayoutMode
import com.example.data.prefs.KeyboardPreferences
import com.example.data.prefs.KeyboardPreferencesRepository
import com.example.data.remote.CloudClipboardClip
import com.example.data.remote.CloudKeyboardProfile
import com.example.data.remote.CloudLearnedWord
import com.example.data.remote.SwiftKeyCloudRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "CloudSyncVM"

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

data class CloudSyncSnapshot(
    val profile: CloudKeyboardProfile?,
    val cloudWords: List<CloudLearnedWord>,
    val cloudClips: List<CloudClipboardClip>
)

class CloudSyncViewModel(
    private val cloudRepo: SwiftKeyCloudRepository,
    private val localRepo: SwiftKeyLocalRepository,
    private val prefsRepo: KeyboardPreferencesRepository,
    private val currentUserId: String
) : ViewModel() {

    val syncState: StateFlow<CloudUiState<CloudSyncSnapshot>> = combine(
        cloudRepo.observeProfile(currentUserId),
        cloudRepo.observeLearnedWords(currentUserId),
        cloudRepo.observeClipboardClips(currentUserId)
    ) { profile, words, clips ->
        CloudSyncSnapshot(profile, words, clips)
    }
        .map<CloudSyncSnapshot, CloudUiState<CloudSyncSnapshot>> { CloudUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing cloud sync", rootError)
            emit(CloudUiState.Error(rootError.message ?: "Failed to observe cloud sync"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = CloudUiState.Loading
        )

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncProgressLabel = MutableStateFlow<String?>(null)
    val syncProgressLabel: StateFlow<String?> = _syncProgressLabel.asStateFlow()

    fun syncLocalToCloud(isWifiConnected: Boolean = true) {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = null
            _syncProgressLabel.value = "Preparing backup..."
            try {
                val prefs = prefsRepo.preferences.first()
                if (prefs.backupWifiOnly && !isWifiConnected) {
                    _syncMessage.value = "Wi-Fi only is enabled. Connect to Wi-Fi or turn it off to back up."
                    return@launch
                }
                val localWords = if (prefs.syncPredictionsBackup) {
                    localRepo.getAllLearnedWordsOnce()
                } else emptyList()
                val allClips = localRepo.getAllClipboardItemsOnce()
                val localClips = when {
                    prefs.syncClipboardHistory && prefs.syncPinnedAndShortcutsBackup -> allClips
                    prefs.syncPinnedAndShortcutsBackup -> allClips.filter { it.isPinned }
                    prefs.syncClipboardHistory -> allClips.filterNot { it.isPinned }
                    else -> emptyList()
                }
                val res = cloudRepo.syncAllBatch(
                    prefs = prefs,
                    words = localWords,
                    clips = localClips,
                    preferencesSnapshot = prefsRepo.exportPreferencesSnapshot(),
                    onProgress = { label -> _syncProgressLabel.value = label }
                )
                val summary = res.getOrElse { err ->
                    _syncMessage.value = err.localizedMessage ?: "Cloud sync failed"
                    return@launch
                }
                val extraResult = cloudRepo.syncAdditionalPersonalData(
                    bigrams = if (prefs.syncPredictionsBackup) localRepo.getAllBigramsOnce() else emptyList(),
                    emojiAffinities = if (prefs.syncPredictionsBackup) localRepo.getAllEmojiAffinities() else emptyList(),
                    shortcuts = if (prefs.syncPinnedAndShortcutsBackup) localRepo.getAllTextShortcuts() else emptyList()
                )
                extraResult.exceptionOrNull()?.let { error ->
                    _syncMessage.value = "Words and clips backed up, but additional personal data failed: " + (error.localizedMessage ?: "sync error")
                    return@launch
                }
                prefsRepo.setLastBackupTimestamp(System.currentTimeMillis())
                _syncMessage.value = "Backup complete: " + summary.wordsTotal + " words, " + summary.clipsTotal + " clips, " + (if (prefs.syncPredictionsBackup) localRepo.getAllBigramsOnce().size else 0) + " learned word pairs, " + (if (prefs.syncPredictionsBackup) localRepo.getAllEmojiAffinities().size else 0) + " emoji associations, and " + (if (prefs.syncPinnedAndShortcutsBackup) localRepo.getAllTextShortcuts().size else 0) + " shortcuts."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Sync to cloud failed", e)
                _syncMessage.value = e.localizedMessage ?: "Cloud sync failed."
            } finally {
                _syncProgressLabel.value = null
                _isSyncing.value = false
            }
        }
    }

    fun restoreCloudToLocal() {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = null
            _syncProgressLabel.value = "Loading cloud backup..."
            try {
                // Wait for account-scoped Firestore streams after sign-in; don't fail
                // simply because the first snapshot has not arrived yet.
                val loadedState = kotlinx.coroutines.withTimeoutOrNull(20_000L) {
                    syncState.first { it is CloudUiState.Success }
                }
                val current = (loadedState as? CloudUiState.Success)?.data
                if (current == null) {
                    _syncMessage.value = "Cloud restore could not load a snapshot. Check your connection and try again."
                    return@launch
                }
                _syncProgressLabel.value = "Restoring settings and personal data..."
                current.profile?.let { profile ->
                    prefsRepo.restorePreferencesSnapshot(profile.preferencesSnapshot)
                    prefsRepo.setTheme(profile.activeThemeId)
                    prefsRepo.setHeightScale(profile.heightScale.toFloat())
                    val layout = enumValues<KeyboardLayoutMode>()
                        .firstOrNull { it.name == profile.layoutMode } ?: KeyboardLayoutMode.STANDARD
                    prefsRepo.setLayoutMode(layout)
                    prefsRepo.updateTypingToggles(
                        swipeToTypeEnabled = profile.swipeToTypeEnabled,
                        autoCorrectEnabled = profile.autoCorrectEnabled
                    )
                    if (profile.currentLanguageCode.isNotBlank()) {
                        prefsRepo.setCurrentLanguage(profile.currentLanguageCode)
                    }
                }
                localRepo.restoreCloudItemsBatch(
                    words = current.cloudWords.map { Triple(it.word, it.languageCode, it.slangOrNickname) },
                    clips = current.cloudClips.map {
                        Triple(it.text, it.pinned, it.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    }
                )
                val extra = cloudRepo.restoreAdditionalPersonalData().getOrElse { error ->
                    _syncMessage.value = "Core data restored, but learned pairs, emoji associations, or shortcuts could not be restored: " + (error.localizedMessage ?: "restore error")
                    return@launch
                }
                extra.bigrams.forEach { item -> localRepo.mergeCloudBigram(item.prevWordLower, item.nextWord, item.languageCode, item.count.toInt()) }
                extra.emojiAffinities.forEach { item -> localRepo.mergeCloudEmojiAffinity(item.triggerWordLower, item.emoji, item.count.toInt()) }
                extra.shortcuts.forEach { item -> localRepo.upsertTextShortcut(item.trigger, item.expandedText) }
                _syncMessage.value = "Restored " + current.cloudWords.size + " words, " + current.cloudClips.size + " clips, " + extra.bigrams.size + " word pairs, " + extra.emojiAffinities.size + " emoji associations, and " + extra.shortcuts.size + " shortcuts."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _syncMessage.value = e.localizedMessage ?: "Restore failed."
            } finally {
                _syncProgressLabel.value = null
                _isSyncing.value = false
            }
        }
    }

    fun deleteCloudWord(wordId: String) {
        viewModelScope.launch {
            val res = cloudRepo.deleteCloudLearnedWord(wordId)
            if (res.isFailure) {
                _syncMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to delete word"
            }
        }
    }

    fun deleteCloudClip(clipId: String) {
        viewModelScope.launch {
            val res = cloudRepo.deleteCloudClipboardClip(clipId)
            if (res.isFailure) {
                _syncMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to delete clip"
            }
        }
    }

    companion object {
        fun provideFactory(currentUserId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CloudSyncViewModel(
                    cloudRepo = SwiftKeyCloudRepository(db),
                    localRepo = SwiftKeyLocalRepository(app),
                    prefsRepo = KeyboardPreferencesRepository(app),
                    currentUserId = currentUserId
                )
            }
        }
    }
}
