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
import com.example.data.prefs.KeyboardPreferences
import com.example.data.prefs.KeyboardPreferencesRepository
import com.example.data.remote.CloudClipboardClip
import com.example.data.remote.CloudKeyboardProfile
import com.example.data.remote.CloudLearnedWord
import com.example.data.remote.CloudRestorer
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
                CloudRestorer(cloudRepo, localRepo, prefsRepo).ensureLinked(currentUserId).getOrElse { error ->
                    _syncMessage.value = "Backup paused: this account's existing backup could not be restored first. " + (error.localizedMessage ?: "")
                    return@launch
                }
                // Read again: restoring may have changed the settings.
                val restoredPrefs = prefsRepo.preferences.first()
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
                    prefs = restoredPrefs,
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
                val summary = CloudRestorer(cloudRepo, localRepo, prefsRepo).restore(currentUserId).getOrElse { error ->
                    _syncMessage.value = "Restore failed: " + (error.localizedMessage ?: "restore error")
                    return@launch
                }
                _syncMessage.value = "Restored " + summary.words + " words, " + summary.clips + " clips, " + summary.bigrams + " word pairs, " + summary.emojis + " emoji associations, and " + summary.shortcuts + " shortcuts."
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
