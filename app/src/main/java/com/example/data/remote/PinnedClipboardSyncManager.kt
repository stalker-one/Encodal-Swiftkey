package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.ClipboardItemEntity
import com.example.data.local.LearnedWordEntity
import com.example.data.local.SwiftKeyLocalRepository
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private const val TAG = "PinnedClipSync"

/**
 * Coordinates automatic real-time & permanent cloud sync of pinned clipboard clips
 * whenever a user is signed in with Google, shared across both the companion app and IME service.
 */
class PinnedClipboardSyncManager(
    context: Context,
    private val localRepo: SwiftKeyLocalRepository,
    private val onVocabularyUpdated: () -> Unit = {}
) {
    private val appContext = context.applicationContext
    private var syncJob: Job? = null
    private var activeUid: String? = null

    private fun resolveCloudRepo(): Pair<SwiftKeyCloudRepository, String>? {
        return runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) return null
            val uid = Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return null
            val dbId = appContext.getString(R.string.firestore_database_id)
            if (dbId.isBlank()) return null
            SwiftKeyCloudRepository(FirebaseFirestore.getInstance(dbId)) to uid
        }.getOrNull()
    }

    fun startAutoSyncIfSignedIn(scope: CoroutineScope) {
        val pair = resolveCloudRepo() ?: return
        val (cloudRepo, uid) = pair
        if (activeUid == uid && syncJob?.isActive == true) return
        syncJob?.cancel()
        activeUid = uid

        syncJob = scope.launch {
            // 1. Push any locally pinned clips that aren't yet backed up
            runCatching {
                val localPinned = localRepo.getPinnedClipboardItems()
                for (clip in localPinned) {
                    cloudRepo.syncClipboardClip(clip.copy(isPinned = true))
                }
            }

            // 2. Restore the signed-in user's vocabulary into the local prediction database.
            // This runs independently of clipboard sync so one listener cannot block the other.
            launch {
                cloudRepo.observeLearnedWords(uid)
                    .catch { error ->
                        if (error is CancellationException) throw error
                        Log.w(TAG, "Auto-sync cloud vocabulary listener paused: ${error.message}")
                    }
                    .collectLatest { words ->
                        var mergedAny = false
                        for (word in words) {
                            if (word.word.isNotBlank()) {
                                localRepo.mergeCloudLearnedWord(
                                    word = word.word,
                                    languageCode = word.languageCode,
                                    frequency = word.frequency.coerceIn(1L, 1_000_000L).toInt(),
                                    isSlangOrNickname = word.slangOrNickname
                                )
                                mergedAny = true
                            }
                        }
                        // Tell the live IME to rebuild prediction indexes as soon as cloud
                        // vocabulary arrives; otherwise the cached keyboard can miss it.
                        if (mergedAny) onVocabularyUpdated()
                    }
            }

            // 3. Listen continuously to cloud clipboard clips and persist pinned ones locally.
            launch {
                cloudRepo.observeClipboardClips(uid)
                    .catch { error ->
                        if (error is CancellationException) throw error
                        Log.w(TAG, "Auto-sync cloud clipboard listener paused: ${error.message}")
                    }
                    .collectLatest { cloudClips ->
                        for (cc in cloudClips) {
                            if (cc.pinned && cc.text.isNotBlank()) {
                                localRepo.saveOrMergeCloudClip(
                                    text = cc.text,
                                    isPinned = true,
                                    createdAt = cc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                                )
                            }
                        }
                    }
            }
        }
    }

    suspend fun pushLearnedWord(word: LearnedWordEntity) {
        val (cloudRepo, _) = resolveCloudRepo() ?: return
        runCatching { cloudRepo.syncLearnedWord(word) }
            .onFailure {
                if (it is CancellationException) throw it
                Log.w(TAG, "Failed to sync learned vocabulary", it)
            }
    }

    suspend fun pushClipboardPinChange(clip: ClipboardItemEntity) {
        val (cloudRepo, _) = resolveCloudRepo() ?: return
        runCatching {
            if (clip.isPinned) {
                cloudRepo.syncClipboardClip(clip.copy(isPinned = true))
            } else {
                // Keep cloud pinned collection clean when explicitly unpinned
                cloudRepo.deleteCloudClipboardClipByText(clip.text)
            }
        }.onFailure {
            if (it is CancellationException) throw it
            Log.w(TAG, "Failed to sync pinned clip change", it)
        }
    }

    suspend fun pushClipboardDeleted(clip: ClipboardItemEntity) {
        val (cloudRepo, _) = resolveCloudRepo() ?: return
        runCatching {
            cloudRepo.deleteCloudClipboardClipByText(clip.text)
            if (clip.id > 0) {
                cloudRepo.deleteCloudClipboardClip("clip_${clip.id}")
            }
        }.onFailure {
            if (it is CancellationException) throw it
            Log.w(TAG, "Failed to delete cloud clip", it)
        }
    }
}
