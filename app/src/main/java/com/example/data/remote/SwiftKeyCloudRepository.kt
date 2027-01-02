package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.ClipboardItemEntity
import com.example.data.local.LearnedWordEntity
import com.example.data.local.BigramEntity
import com.example.data.local.EmojiAffinityEntity
import com.example.data.local.TextShortcutEntity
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
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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

            val safeTheme = if (prefs.activeThemeId == "custom_photo") "swiftkey_cobalt" else prefs.activeThemeId.trim().take(100).ifBlank { "swiftkey_cobalt" }
            val safeLangs = prefs.activeLanguageCodes.map { it.trim() }.filter { it.length in 2..40 }.distinct().take(5).ifEmpty { listOf("en_us") }
            val safeCurLang = prefs.currentLanguageCode.trim().takeIf { it in safeLangs } ?: safeLangs.first()
            val safeLayout = runCatching { KeyboardLayoutMode.valueOf(prefs.layoutMode.name).name }.getOrDefault("STANDARD")
            val safeHeight = prefs.heightScale.toDouble().coerceIn(0.5, 2.0)

            val snap = docRef.get().await()
            if (snap.exists()) {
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

    data class SyncBatchSummary(
        val wordsWritten: Int,
        val wordsTotal: Int,
        val clipsWritten: Int,
        val clipsTotal: Int
    )

    suspend fun syncAllBatch(
        prefs: KeyboardPreferences,
        words: List<LearnedWordEntity>,
        clips: List<ClipboardItemEntity>,
        preferencesSnapshot: String = "",
        onProgress: (String) -> Unit = {}
    ): Result<SyncBatchSummary> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/batch_sync"
        return try {
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)
            docPath = userDoc.path
            val profileRef = userDoc.collection("profile").document("settings")
            val wordsCol = userDoc.collection("learned_words")
            val clipsCol = userDoc.collection("clipboard_clips")

            onProgress("Checking cloud backup...")
            val (profileExists, existingWordsById, existingClipsById) = coroutineScope {
                val pDeferred = async {
                    profileRef.get().await().exists()
                }
                val wDeferred = async {
                    wordsCol.get().await().documents.associate { doc ->
                        val w = doc.getString("word").orEmpty()
                        val freq = doc.getLong("frequency") ?: 1L
                        val lang = doc.getString("languageCode").orEmpty()
                        doc.id to Triple(w, freq, lang)
                    }
                }
                val cDeferred = async {
                    clipsCol.get().await().documents.associate { doc ->
                        val text = doc.getString("text").orEmpty()
                        val pinned = doc.getBoolean("pinned") ?: false
                        doc.id to (text to pinned)
                    }
                }
                Triple(pDeferred.await(), wDeferred.await(), cDeferred.await())
            }

            // Prepare profile update first
            val safeTheme = if (prefs.activeThemeId == "custom_photo") "swiftkey_cobalt" else prefs.activeThemeId.trim().take(100).ifBlank { "swiftkey_cobalt" }
            val safeLangs = prefs.activeLanguageCodes.map { it.trim() }.filter { it.length in 2..40 }.distinct().take(5).ifEmpty { listOf("en_us") }
            val safeCurLang = prefs.currentLanguageCode.trim().takeIf { it in safeLangs } ?: safeLangs.first()
            val safeLayout = runCatching { KeyboardLayoutMode.valueOf(prefs.layoutMode.name).name }.getOrDefault("STANDARD")
            val safeHeight = prefs.heightScale.toDouble().coerceIn(0.5, 2.0)

            val pendingOps = ArrayList<((com.google.firebase.firestore.WriteBatch) -> Unit)>(words.size + clips.size + 1)
            pendingOps.add { batch ->
                if (profileExists) {
                    batch.update(
                        profileRef,
                        mapOf(
                            "activeThemeId" to safeTheme,
                            "activeLanguageCodes" to safeLangs,
                            "currentLanguageCode" to safeCurLang,
                            "heightScale" to safeHeight,
                            "layoutMode" to safeLayout,
                            "swipeToTypeEnabled" to prefs.swipeToTypeEnabled,
                            "autoCorrectEnabled" to prefs.autoCorrectEnabled,
                            "preferencesSnapshot" to preferencesSnapshot.take(60000),
                            "totalWordsTyped" to prefs.totalWordsTyped.coerceAtLeast(0).toLong(),
                            "totalSwipesCompleted" to prefs.totalSwipesCompleted.coerceAtLeast(0).toLong(),
                            "totalKeystrokesSaved" to prefs.totalKeystrokesSaved.coerceAtLeast(0).toLong(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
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
                            "preferencesSnapshot" to preferencesSnapshot.take(60000),
                            "totalWordsTyped" to prefs.totalWordsTyped.coerceAtLeast(0).toLong(),
                            "totalSwipesCompleted" to prefs.totalSwipesCompleted.coerceAtLeast(0).toLong(),
                            "totalKeystrokesSaved" to prefs.totalKeystrokesSaved.coerceAtLeast(0).toLong(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            // Prepare ALL words (skip unchanged docs so subsequent backups are near-instant!)
            val uniqueWords = words
                .mapNotNull { entity ->
                    val cleanWord = entity.word.trim().take(80)
                    if (cleanWord.isEmpty()) return@mapNotNull null
                    val safeLang = entity.languageCode.trim().take(40).let { if (it.length < 2) "en_us" else it }
                    val docId = wordDocIdForEntity(safeLang, entity.wordLower.ifBlank { cleanWord.lowercase() })
                    Triple(docId, safeLang, entity to cleanWord)
                }
                .distinctBy { it.first }

            var wordsWritten = 0
            uniqueWords.forEach { (docId, safeLang, pair) ->
                val (entity, cleanWord) = pair
                val freq = entity.frequency.coerceIn(1, 1_000_000).toLong()
                val existing = existingWordsById[docId]
                if (existing != null && existing.first == cleanWord && existing.second == freq && existing.third == safeLang) {
                    return@forEach
                }
                wordsWritten++
                val ref = wordsCol.document(docId)
                pendingOps.add { batch ->
                    if (existing != null) {
                        batch.update(
                            ref,
                            mapOf(
                                "word" to cleanWord,
                                "languageCode" to safeLang,
                                "frequency" to freq,
                                "slangOrNickname" to entity.isSlangOrNickname,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        batch.set(
                            ref,
                            mapOf(
                                "userId" to uid,
                                "word" to cleanWord,
                                "languageCode" to safeLang,
                                "frequency" to freq,
                                "slangOrNickname" to entity.isSlangOrNickname,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }

            // Prepare ALL clips (skip unchanged docs)
            val uniqueClips = clips
                .mapNotNull { clip ->
                    val cleanText = clip.text.trim().take(2000)
                    if (cleanText.isEmpty()) return@mapNotNull null
                    Triple(clipDocIdForText(cleanText), cleanText, clip)
                }
                .distinctBy { it.first }

            var clipsWritten = 0
            uniqueClips.forEach { (docId, cleanText, clip) ->
                val isPinned = clip.isPinned
                val existing = existingClipsById[docId]
                if (existing != null && existing.first == cleanText && existing.second == isPinned) {
                    return@forEach
                }
                clipsWritten++
                val ref = clipsCol.document(docId)
                pendingOps.add { batch ->
                    if (existing != null) {
                        batch.update(
                            ref,
                            mapOf(
                                "text" to cleanText,
                                "pinned" to isPinned,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        batch.set(
                            ref,
                            mapOf(
                                "userId" to uid,
                                "text" to cleanText,
                                "pinned" to isPinned,
                                "createdAt" to clipCreatedAt(clip.createdAt),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }

            // Commit in safe chunks of 350 operations (well below Firestore's 500-op hard limit)
            val chunks = pendingOps.chunked(350)
            var doneOps = 0
            chunks.forEachIndexed { idx, chunk ->
                val batch = db.batch()
                chunk.forEach { op -> op(batch) }
                batch.commit().await()
                doneOps += chunk.size
                if (chunks.size > 1) {
                    onProgress("Syncing batch ${idx + 1}/${chunks.size} ($doneOps/${pendingOps.size})...")
                }
            }

            Result.success(
                SyncBatchSummary(
                    wordsWritten = wordsWritten,
                    wordsTotal = uniqueWords.size,
                    clipsWritten = clipsWritten,
                    clipsTotal = uniqueClips.size
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }


    suspend fun syncAdditionalPersonalData(
        bigrams: List<BigramEntity>,
        emojiAffinities: List<EmojiAffinityEntity>,
        shortcuts: List<TextShortcutEntity>
    ): Result<Int> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val user = db.collection("users").document(uid)
        return try {
            fun stableId(value: String): String = java.security.MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { byte -> "%02x".format(byte) }
            val ops = ArrayList<((com.google.firebase.firestore.WriteBatch) -> Unit)>()
            bigrams.distinctBy { it.languageCode.lowercase() + "|" + it.prevWordLower.lowercase() + "|" + it.nextWord.lowercase() }.forEach { item ->
                val prev = item.prevWordLower.trim().lowercase().take(80)
                val next = item.nextWord.trim().take(80)
                val lang = item.languageCode.trim().take(40).ifBlank { "en_us" }
                if (prev.isNotBlank() && next.isNotBlank()) {
                    val ref = user.collection("learned_bigrams").document(stableId("$lang|$prev|$next"))
                    ops.add { batch -> batch.set(ref, mapOf("prevWordLower" to prev, "nextWord" to next, "languageCode" to lang, "count" to item.count.coerceIn(1, 1000000).toLong(), "updatedAt" to FieldValue.serverTimestamp()), SetOptions.merge()) }
                }
            }
            emojiAffinities.distinctBy { it.triggerWordLower.lowercase() + "|" + it.emoji }.forEach { item ->
                val trigger = item.triggerWordLower.trim().lowercase().take(80).ifBlank { "_general_" }
                val emoji = item.emoji.trim().take(32)
                if (emoji.isNotBlank()) {
                    val ref = user.collection("emoji_affinities").document(stableId("$trigger|$emoji"))
                    ops.add { batch -> batch.set(ref, mapOf("triggerWordLower" to trigger, "emoji" to emoji, "count" to item.count.coerceIn(1, 1000000).toLong(), "updatedAt" to FieldValue.serverTimestamp()), SetOptions.merge()) }
                }
            }
            shortcuts.distinctBy { it.triggerLower.trim().lowercase() }.forEach { item ->
                val trigger = item.trigger.trim().take(80)
                val lower = item.triggerLower.trim().lowercase().take(80).ifBlank { trigger.lowercase() }
                val expanded = item.expandedText.take(10000)
                if (trigger.isNotBlank() && expanded.isNotBlank()) {
                    val ref = user.collection("text_shortcuts").document(stableId(lower))
                    ops.add { batch -> batch.set(ref, mapOf("trigger" to trigger, "triggerLower" to lower, "expandedText" to expanded, "updatedAt" to FieldValue.serverTimestamp()), SetOptions.merge()) }
                }
            }
            ops.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { op -> op(batch) }
                batch.commit().await()
            }
            Result.success(ops.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, user.path)
            Result.failure(e)
        }
    }

    data class AdditionalPersonalData(val bigrams: List<CloudBigram>, val emojiAffinities: List<CloudEmojiAffinity>, val shortcuts: List<CloudTextShortcut>)

    suspend fun restoreAdditionalPersonalData(): Result<AdditionalPersonalData> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val user = db.collection("users").document(uid)
        return try {
            val bigrams = user.collection("learned_bigrams").get().await().documents.mapNotNull { doc ->
                val prev = doc.getString("prevWordLower") ?: return@mapNotNull null
                val next = doc.getString("nextWord") ?: return@mapNotNull null
                CloudBigram(prev, next, doc.getString("languageCode") ?: "en_us", doc.getLong("count") ?: 1L)
            }
            val emojis = user.collection("emoji_affinities").get().await().documents.mapNotNull { doc ->
                val emoji = doc.getString("emoji") ?: return@mapNotNull null
                CloudEmojiAffinity(doc.getString("triggerWordLower") ?: "_general_", emoji, doc.getLong("count") ?: 1L)
            }
            val shortcuts = user.collection("text_shortcuts").get().await().documents.mapNotNull { doc ->
                val trigger = doc.getString("trigger") ?: return@mapNotNull null
                val expanded = doc.getString("expandedText") ?: return@mapNotNull null
                CloudTextShortcut(trigger, doc.getString("triggerLower") ?: trigger.lowercase(), expanded)
            }
            Result.success(AdditionalPersonalData(bigrams, emojis, shortcuts))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, user.path)
            Result.failure(e)
        }
    }


    suspend fun syncLearnedWord(entity: LearnedWordEntity): Result<Unit> {
        val safeLang = entity.languageCode.trim().take(40).let { if (it.length < 2) "en_us" else it }
        val cleanWord = entity.word.trim().take(80)
        val docId = wordDocIdForEntity(safeLang, entity.wordLower.ifBlank { cleanWord.lowercase() })
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/learned_words/$docId"
        return try {
            val uid = requireUserId()
            require(cleanWord.isNotEmpty()) { "Word must not be blank" }
            val docRef = db.collection("users").document(uid).collection("learned_words").document(docId)
            docPath = docRef.path

            val freq = entity.frequency.coerceIn(1, 1_000_000).toLong()
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "word" to cleanWord,
                        "languageCode" to safeLang,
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
                        "languageCode" to safeLang,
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

    data class CoreBackup(
        val profile: CloudKeyboardProfile?,
        val words: List<CloudLearnedWord>,
        val clips: List<CloudClipboardClip>
    )

    /** One-time read of the signed-in account's backup, used for restore. */
    suspend fun fetchCoreBackup(): Result<CoreBackup> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val user = db.collection("users").document(uid)
        return try {
            val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            // Source.SERVER: an empty offline cache must never look like an empty backup.
            val profile = user.collection("profile").document("settings").get(Source.SERVER).await()
                .toObject(CloudKeyboardProfile::class.java, estimate)
            val words = user.collection("learned_words").get(Source.SERVER).await()
                .toObjects(CloudLearnedWord::class.java, estimate)
            val clips = user.collection("clipboard_clips").get(Source.SERVER).await()
                .toObjects(CloudClipboardClip::class.java, estimate)
            Result.success(CoreBackup(profile, words, clips))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, user.path)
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

            val snap = docRef.get().await()
            if (snap.exists()) {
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
                        "createdAt" to clipCreatedAt(clip.createdAt),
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

    companion object {
        /**
         * Keeps the copy time so newest-first order survives a restore. Rules require
         * createdAt <= server time, so leave a margin for a fast device clock.
         */
        fun clipCreatedAt(localMs: Long, nowMs: Long = System.currentTimeMillis()): com.google.firebase.Timestamp =
            com.google.firebase.Timestamp(java.util.Date(minOf(localMs, nowMs - 60_000L)))

        fun wordDocIdForEntity(languageCode: String, wordLower: String): String {
            val safeLang = languageCode.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(24).ifBlank { "lang" }
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest("${languageCode.trim()}:${wordLower.trim()}".toByteArray(Charsets.UTF_8))
            val hex = digest.joinToString("") { "%02x".format(it) }.take(24)
            return "w_${safeLang}_$hex"
        }

        fun clipDocIdForText(text: String): String {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest(text.trim().toByteArray(Charsets.UTF_8))
            val hex = digest.joinToString("") { "%02x".format(it) }.take(32)
            return "clip_$hex"
        }
    }
}
