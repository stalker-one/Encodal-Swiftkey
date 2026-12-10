package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.ClipboardItemEntity
import com.example.data.local.LearnedWordEntity
import com.example.data.prefs.KeyboardLayoutMode
import com.example.data.prefs.KeyboardPreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SwiftKeyCloudRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProfile(userId: String): Flow<CloudKeyboardProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docRef = db.collection("users").document(uid).collection("profile").document("settings")
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(CloudKeyboardProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeLearnedWords(userId: String): Flow<List<CloudLearnedWord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val colRef = db.collection("users").document(uid).collection("learned_words")
        emitAll(
            colRef.snapshots()
                .map { snap ->
                    snap.toObjects(CloudLearnedWord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeClipboardClips(userId: String): Flow<List<CloudClipboardClip>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val colRef = db.collection("users").document(uid).collection("clipboard_clips")
        emitAll(
            colRef.snapshots()
                .map { snap ->
                    snap.toObjects(CloudClipboardClip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncProfile(prefs: KeyboardPreferences): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profile/settings"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("profile").document("settings")
            docPath = docRef.path

            val safeTheme = if (prefs.activeThemeId == "custom_photo") "swiftkey_cobalt" else prefs.activeThemeId.take(100).ifBlank { "swiftkey_cobalt" }
            val safeLangs = prefs.activeLanguageCodes.take(5).ifEmpty { listOf("en_us") }
            val safeCurLang = prefs.currentLanguageCode.takeIf { it in safeLangs } ?: safeLangs.first()
            val safeLayout = runCatching { KeyboardLayoutMode.valueOf(prefs.layoutMode.name).name }.getOrDefault("STANDARD")
            val safeHeight = prefs.heightScale.toDouble().coerceIn(0.5, 2.0)

            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "activeThemeId" to safeTheme,
                        "activeLanguageCodes" to safeLangs,
                        "currentLanguageCode" to safeCurLang,
                        "heightScale" to safeHeight,
                        "layoutMode" to safeLayout,
                        "swipeToTypeEnabled" to prefs.swipeToTypeEnabled,
                        "autoCorrectEnabled" to prefs.autoCorrectEnabled,
                        "totalWordsTyped" to prefs.totalWordsTyped.coerceAtLeast(0).toLong(),
                        "totalSwipesCompleted" to prefs.totalSwipesCompleted.coerceAtLeast(0).toLong(),
                        "totalKeystrokesSaved" to prefs.totalKeystrokesSaved.coerceAtLeast(0).toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "activeThemeId" to safeTheme,
                        "activeLanguageCodes" to safeLangs,
                        "currentLanguageCode" to safeCurLang,
                        "heightScale" to safeHeight,
                        "layoutMode" to safeLayout,
                        "swipeToTypeEnabled" to prefs.swipeToTypeEnabled,
                        "autoCorrectEnabled" to prefs.autoCorrectEnabled,
                        "totalWordsTyped" to prefs.totalWordsTyped.coerceAtLeast(0).toLong(),
                        "totalSwipesCompleted" to prefs.totalSwipesCompleted.coerceAtLeast(0).toLong(),
                        "totalKeystrokesSaved" to prefs.totalKeystrokesSaved.coerceAtLeast(0).toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncAllBatch(
        prefs: KeyboardPreferences,
        words: List<LearnedWordEntity>,
        clips: List<ClipboardItemEntity>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/batch_sync"
        return try {
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)
            docPath = userDoc.path
            val batch = db.batch()

            val safeTheme = if (prefs.activeThemeId == "custom_photo") "swiftkey_cobalt" else prefs.activeThemeId.take(100).ifBlank { "swiftkey_cobalt" }
            val safeLangs = prefs.activeLanguageCodes.take(5).ifEmpty { listOf("en_us") }
            val safeCurLang = prefs.currentLanguageCode.takeIf { it in safeLangs } ?: safeLangs.first()
            val safeLayout = runCatching { KeyboardLayoutMode.valueOf(prefs.layoutMode.name).name }.getOrDefault("STANDARD")
            val safeHeight = prefs.heightScale.toDouble().coerceIn(0.5, 2.0)

            val profileRef = userDoc.collection("profile").document("settings")
            batch.set(
                profileRef,
                mapOf(
                    "userId" to uid,
                    "activeThemeId" to safeTheme,
                    "activeLanguageCodes" to safeLangs,
                    "currentLanguageCode" to safeCurLang,
                    "heightScale" to safeHeight,
                    "layoutMode" to safeLayout,
                    "swipeToTypeEnabled" to prefs.swipeToTypeEnabled,
                    "autoCorrectEnabled" to prefs.autoCorrectEnabled,
                    "totalWordsTyped" to prefs.totalWordsTyped.coerceAtLeast(0).toLong(),
                    "totalSwipesCompleted" to prefs.totalSwipesCompleted.coerceAtLeast(0).toLong(),
                    "totalKeystrokesSaved" to prefs.totalKeystrokesSaved.coerceAtLeast(0).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )

            words.take(100).forEach { entity ->
                val cleanWord = entity.word.trim().take(80)
                if (cleanWord.isNotEmpty()) {
                    val docId = sanitizeDocId("${entity.languageCode}_${entity.wordLower}")
                    val ref = userDoc.collection("learned_words").document(docId)
                    batch.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "word" to cleanWord,
                            "languageCode" to entity.languageCode.take(40),
                            "frequency" to entity.frequency.coerceIn(1, 1_000_000).toLong(),
                            "slangOrNickname" to entity.isSlangOrNickname,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                }
            }

            clips.take(50).forEach { clip ->
                val cleanText = clip.text.trim().take(2000)
                if (cleanText.isNotEmpty()) {
                    val docId = clipDocIdForText(cleanText)
                    val ref = userDoc.collection("clipboard_clips").document(docId)
                    batch.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "text" to cleanText,
                            "pinned" to clip.isPinned,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncLearnedWord(entity: LearnedWordEntity): Result<Unit> {
        val docId = sanitizeDocId("${entity.languageCode}_${entity.wordLower}")
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/learned_words/$docId"
        return try {
            val uid = requireUserId()
            val cleanWord = entity.word.trim().take(80)
            require(cleanWord.isNotEmpty()) { "Word must not be blank" }
            val docRef = db.collection("users").document(uid).collection("learned_words").document(docId)
            docPath = docRef.path

            val freq = entity.frequency.coerceIn(1, 1_000_000).toLong()
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "word" to cleanWord,
                        "languageCode" to entity.languageCode.take(40),
                        "frequency" to freq,
                        "slangOrNickname" to entity.isSlangOrNickname,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "word" to cleanWord,
                        "languageCode" to entity.languageCode.take(40),
                        "frequency" to freq,
                        "slangOrNickname" to entity.isSlangOrNickname,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudLearnedWord(wordId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/learned_words/$wordId"
        return try {
            val uid = requireUserId()
            require(wordId.isNotBlank()) { "Word ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("learned_words").document(wordId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncClipboardClip(clip: ClipboardItemEntity): Result<Unit> {
        val cleanText = clip.text.trim().take(2000)
        val docId = clipDocIdForText(cleanText)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/clipboard_clips/$docId"
        return try {
            val uid = requireUserId()
            require(cleanText.isNotEmpty()) { "Clipboard text must not be blank" }
            val docRef = db.collection("users").document(uid).collection("clipboard_clips").document(docId)
            docPath = docRef.path

            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "text" to cleanText,
                        "pinned" to clip.isPinned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "text" to cleanText,
                        "pinned" to clip.isPinned,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudClipboardClipByText(text: String): Result<Unit> {
        val cleanText = text.trim().take(2000)
        if (cleanText.isEmpty()) return Result.success(Unit)
        return deleteCloudClipboardClip(clipDocIdForText(cleanText))
    }

    suspend fun deleteCloudClipboardClip(clipId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/clipboard_clips/$clipId"
        return try {
            val uid = requireUserId()
            require(clipId.isNotBlank()) { "Clip ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("clipboard_clips").document(clipId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { "item_${System.currentTimeMillis()}" }
    }

    companion object {
        fun clipDocIdForText(text: String): String {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest(text.trim().toByteArray(Charsets.UTF_8))
            val hex = digest.joinToString("") { "%02x".format(it) }.take(32)
            return "clip_$hex"
        }
    }
}
