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

    fun syncLocalToCloud() {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = null
            try {
                val prefs = prefsRepo.preferences.first()
                val profileRes = cloudRepo.syncProfile(prefs)
                if (profileRes.isFailure) {
                    _syncMessage.value = profileRes.exceptionOrNull()?.localizedMessage ?: "Profile sync failed"
                    return@launch
                }

                val localWords = localRepo.learnedWords.first().take(40)
                for (w in localWords) {
                    val res = cloudRepo.syncLearnedWord(w)
                    if (res.isFailure) {
                        _syncMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Dictionary sync failed"
                        return@launch
                    }
                }

                val localClips = localRepo.clipboardItems.first().take(25)
                for (c in localClips) {
                    val res = cloudRepo.syncClipboardClip(c)
                    if (res.isFailure) {
                        _syncMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Clipboard sync failed"
                        return@launch
                    }
                }

                _syncMessage.value = "Synced settings, ${localWords.size} words & ${localClips.size} clips to cloud."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Sync to cloud failed", e)
                _syncMessage.value = e.localizedMessage ?: "Cloud sync failed."
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun restoreCloudToLocal() {
        viewModelScope.launch {
            val current = (syncState.value as? CloudUiState.Success)?.data
            if (current == null) {
                _syncMessage.value = "No cloud snapshot loaded yet."
                return@launch
            }
            _isSyncing.value = true
            try {
                current.profile?.let { profile ->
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
                current.cloudWords.forEach { cw ->
                    localRepo.recordTypedWord(
                        word = cw.word,
                        previousWord = null,
                        languageCode = cw.languageCode,
                        isSlangOrNickname = cw.slangOrNickname
                    )
                }
                current.cloudClips.forEach { cc ->
                    localRepo.saveOrMergeCloudClip(
                        text = cc.text,
                        isPinned = cc.pinned,
                        createdAt = cc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
                _syncMessage.value = "Restored ${current.cloudWords.size} words & ${current.cloudClips.size} clips from cloud."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _syncMessage.value = e.localizedMessage ?: "Restore failed."
            } finally {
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
