package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class SwiftKeyLocalRepository(
    private val context: Context,
    private val dao: SwiftKeyDao = SwiftKeyDatabase.getInstance(context).swiftKeyDao()
) {
    val learnedWords: Flow<List<LearnedWordEntity>> = dao.observeAllLearnedWords()
    val topLearnedEmojis: Flow<List<String>> = dao.observeTopLearnedEmojis()
    val clipboardItems: Flow<List<ClipboardItemEntity>> = dao.observeClipboardItems()
    val totalClipboardCount: Flow<Int> = dao.observeTotalClipboardCount()
    val pinnedClipboardCount: Flow<Int> = dao.observePinnedClipboardCount()
    val aiCreations: Flow<List<SavedAiCreationEntity>> = dao.observeAiCreations()
    val textShortcuts: Flow<List<TextShortcutEntity>> = dao.observeTextShortcuts()

    suspend fun recordTypedWord(
        word: String,
        previousWord: String?,
        languageCode: String,
        isSlangOrNickname: Boolean = false
    ) = withContext(Dispatchers.IO) {
        val clean = word.trim()
        if (clean.isEmpty() || (clean.length < 2 && !clean.all(Char::isDigit))) return@withContext
        val lower = clean.lowercase()
        val existing = dao.getLearnedWord(lower, languageCode)
        if (existing != null) {
            dao.upsertLearnedWord(
                existing.copy(
                    word = if (isSlangOrNickname) clean else existing.word,
                    frequency = existing.frequency + 1,
                    isSlangOrNickname = existing.isSlangOrNickname || isSlangOrNickname,
                    lastUsedAt = System.currentTimeMillis()
                )
            )
        } else {
            dao.upsertLearnedWord(
                LearnedWordEntity(
                    word = clean,
                    wordLower = lower,
                    languageCode = languageCode,
                    frequency = 1,
                    isSlangOrNickname = isSlangOrNickname
                )
            )
        }

        val prevClean = previousWord?.trim()?.lowercase()
        if (!prevClean.isNullOrBlank() && prevClean.length >= 2) {
            val existingBigram = dao.getBigram(prevClean, clean, languageCode)
            if (existingBigram != null) {
                dao.upsertBigram(
                    existingBigram.copy(
                        count = existingBigram.count + 1,
                        lastUsedAt = System.currentTimeMillis()
                    )
                )
            } else {
                dao.upsertBigram(
                    BigramEntity(
                        prevWordLower = prevClean,
                        nextWord = clean,
                        languageCode = languageCode
                    )
                )
            }
        }
    }

    suspend fun recordEmojiUsed(emoji: String, precedingWord: String?) = withContext(Dispatchers.IO) {
        val trigger = precedingWord?.trim()?.lowercase().takeUnless { it.isNullOrBlank() } ?: "_general_"
        val existing = dao.getEmojiAffinity(trigger, emoji)
        if (existing != null) {
            dao.upsertEmojiAffinity(existing.copy(count = existing.count + 1))
        } else {
            dao.upsertEmojiAffinity(EmojiAffinityEntity(triggerWordLower = trigger, emoji = emoji, count = 1))
        }
    }

    suspend fun queryLearnedPrefix(prefix: String, limit: Int = 8): List<LearnedWordEntity> = withContext(Dispatchers.IO) {
        dao.searchLearnedWords(prefix.lowercase(), limit)
    }

    suspend fun getLearnedWord(word: String, languageCode: String): LearnedWordEntity? = withContext(Dispatchers.IO) {
        dao.getLearnedWord(word.trim().lowercase(), languageCode)
    }

    /** Merge cloud vocabulary into local prediction storage without discarding stronger local learning. */
    suspend fun mergeCloudLearnedWord(
        word: String,
        languageCode: String,
        frequency: Int,
        isSlangOrNickname: Boolean
    ) = withContext(Dispatchers.IO) {
        val clean = word.trim().take(80)
        val lang = languageCode.trim().take(40).ifBlank { "en_us" }
        if (clean.isEmpty() || (clean.length < 2 && !clean.all(Char::isDigit))) return@withContext
        val lower = clean.lowercase()
        val existing = dao.getLearnedWord(lower, lang)
        val now = System.currentTimeMillis()
        dao.upsertLearnedWord(
            LearnedWordEntity(
                id = existing?.id ?: 0L,
                word = clean,
                wordLower = lower,
                languageCode = lang,
                frequency = maxOf(existing?.frequency ?: 0, frequency.coerceIn(1, 1_000_000)),
                isSlangOrNickname = existing?.isSlangOrNickname == true || isSlangOrNickname,
                lastUsedAt = maxOf(existing?.lastUsedAt ?: 0L, now)
            )
        )
    }

    suspend fun queryNextWords(prevWord: String, limit: Int = 5): List<BigramEntity> = withContext(Dispatchers.IO) {
        dao.getNextWordPredictions(prevWord.lowercase(), limit)
    }


    suspend fun getAllBigramsOnce(): List<BigramEntity> = withContext(Dispatchers.IO) {
        dao.getAllBigramsOnce()
    }

    suspend fun mergeCloudBigram(prevWordLower: String, nextWord: String, languageCode: String, count: Int) = withContext(Dispatchers.IO) {
        val prev = prevWordLower.trim().lowercase().take(80)
        val next = nextWord.trim().take(80)
        val lang = languageCode.trim().take(40).ifBlank { "en_us" }
        if (prev.isBlank() || next.isBlank()) return@withContext
        val existing = dao.getBigram(prev, next, lang)
        dao.upsertBigram(BigramEntity(id = existing?.id ?: 0L, prevWordLower = prev, nextWord = next, languageCode = lang, count = maxOf(existing?.count ?: 0, count.coerceIn(1, 1000000)), lastUsedAt = maxOf(existing?.lastUsedAt ?: 0L, System.currentTimeMillis())))
    }

    suspend fun mergeCloudEmojiAffinity(triggerWordLower: String, emoji: String, count: Int) = withContext(Dispatchers.IO) {
        val trigger = triggerWordLower.trim().lowercase().take(80).ifBlank { "_general_" }
        val cleanEmoji = emoji.trim().take(32)
        if (cleanEmoji.isBlank()) return@withContext
        val existing = dao.getEmojiAffinity(trigger, cleanEmoji)
        dao.upsertEmojiAffinity(EmojiAffinityEntity(id = existing?.id ?: 0L, triggerWordLower = trigger, emoji = cleanEmoji, count = maxOf(existing?.count ?: 0, count.coerceIn(1, 1000000))))
    }

    suspend fun queryLearnedEmojisForWord(word: String): List<String> = withContext(Dispatchers.IO) {
        dao.getEmojisForWord(word.lowercase()).map { it.emoji }
    }

    suspend fun getAllEmojiAffinities(): List<EmojiAffinityEntity> = withContext(Dispatchers.IO) {
        dao.getAllEmojiAffinities()
    }

    suspend fun deleteLearnedWord(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteLearnedWord(id)
    }

    suspend fun deleteWordByText(word: String) = withContext(Dispatchers.IO) {
        val clean = word.trim()
        if (clean.isNotEmpty()) {
            dao.deleteLearnedWordsByLower(clean.lowercase())
            dao.deleteBigramsForNextWord(clean)
        }
    }

    suspend fun clearPersonalDictionary() = withContext(Dispatchers.IO) {
        dao.clearLearnedWords()
        dao.clearBigrams()
    }

    suspend fun saveClipboardText(text: String): ClipboardItemEntity? = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@withContext null
        val existing = dao.getClipboardItemByText(trimmed)
        val now = System.currentTimeMillis()
        if (existing != null) {
            dao.updateClipboardPinnedAndTime(existing.id, existing.isPinned, now)
            existing.copy(createdAt = now)
        } else {
            val entity = ClipboardItemEntity(text = trimmed, createdAt = now)
            val newId = dao.insertClipboardItem(entity)
            dao.pruneUnpinnedClipboardBeyondLimit(MAX_UNPINNED_CLIPS)
            entity.copy(id = newId)
        }
    }

    suspend fun saveOrMergeCloudClip(
        text: String,
        isPinned: Boolean,
        createdAt: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@withContext
        val existing = dao.getClipboardItemByText(trimmed)
        if (existing != null) {
            if (isPinned && !existing.isPinned) {
                dao.setClipboardPinned(existing.id, true)
            }
        } else {
            dao.insertClipboardItem(
                ClipboardItemEntity(
                    text = trimmed,
                    isPinned = isPinned,
                    createdAt = createdAt
                )
            )
        }
    }

    suspend fun restoreCloudItemsBatch(
        words: List<Triple<String, String, Boolean>>,
        clips: List<Triple<String, Boolean, Long>>
    ) = withContext(Dispatchers.IO) {
        words.forEach { (word, lang, isSlang) ->
            val clean = word.trim()
            if (clean.length >= 2 || (clean.isNotEmpty() && clean.all(Char::isDigit))) {
                val lower = clean.lowercase()
                val existing = dao.getLearnedWord(lower, lang)
                if (existing == null) {
                    dao.upsertLearnedWord(
                        LearnedWordEntity(
                            word = clean,
                            wordLower = lower,
                            languageCode = lang,
                            frequency = 1,
                            isSlangOrNickname = isSlang
                        )
                    )
                }
            }
        }
        clips.forEach { (text, isPinned, createdAt) ->
            val trimmed = text.trim()
            if (trimmed.isNotEmpty()) {
                val existing = dao.getClipboardItemByText(trimmed)
                if (existing != null) {
                    if (isPinned && !existing.isPinned) {
                        dao.setClipboardPinned(existing.id, true)
                    }
                } else {
                    dao.insertClipboardItem(
                        ClipboardItemEntity(
                            text = trimmed,
                            isPinned = isPinned,
                            createdAt = createdAt
                        )
                    )
                }
            }
        }
    }

    suspend fun getPinnedClipboardItems(): List<ClipboardItemEntity> = withContext(Dispatchers.IO) {
        dao.getPinnedClipboardItems()
    }

    suspend fun toggleClipboardPin(id: Long, currentPinned: Boolean): ClipboardItemEntity? = withContext(Dispatchers.IO) {
        val nextPinned = !currentPinned
        dao.setClipboardPinned(id, nextPinned)
        dao.getClipboardItemById(id)
    }

    suspend fun deleteClipboardItem(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteClipboardItem(id)
    }

    /** Undo for a single deleted clip; keeps its original time and pin state. */
    suspend fun restoreClipboardItem(clip: ClipboardItemEntity) = withContext(Dispatchers.IO) {
        dao.insertClipboardItem(clip)
        Unit
    }

    suspend fun clearUnpinnedClipboard() = withContext(Dispatchers.IO) {
        dao.clearUnpinnedClipboard()
    }

    suspend fun pruneExpiredUnpinnedClipboard(
        retentionHours: Int,
        nowMs: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        if (retentionHours > 0) {
            val cutoffMs = nowMs - (retentionHours.toLong() * 3_600_000L)
            dao.deleteExpiredUnpinnedClipboard(cutoffMs)
        }
        dao.pruneUnpinnedClipboardBeyondLimit(MAX_UNPINNED_CLIPS)
    }

    suspend fun enforceUnpinnedClipboardCap(maxKeep: Int = MAX_UNPINNED_CLIPS) = withContext(Dispatchers.IO) {
        dao.pruneUnpinnedClipboardBeyondLimit(maxKeep.coerceAtLeast(1))
    }

    suspend fun getAllLearnedWordsOnce(): List<LearnedWordEntity> = withContext(Dispatchers.IO) {
        dao.getAllLearnedWordsOnce()
    }

    suspend fun getAllClipboardItemsOnce(): List<ClipboardItemEntity> = withContext(Dispatchers.IO) {
        dao.getAllClipboardItemsOnce()
    }

    suspend fun importVocabularyWords(
        words: List<String>,
        defaultLanguageCode: String = "en_us"
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        if (words.isEmpty()) return@withContext 0 to 0
        val existingLower = dao.getAllLearnedWordsOnce()
            .mapTo(HashSet()) { it.wordLower }
        val now = System.currentTimeMillis()
        val toInsert = ArrayList<LearnedWordEntity>(words.size)
        var skipped = 0

        for (raw in words) {
            val clean = raw.trim()
            if (clean.length !in 2..80) {
                skipped++
                continue
            }
            val lower = clean.lowercase()
            if (!existingLower.add(lower)) {
                skipped++
                continue
            }
            val detectedLang = if (clean.any { it in '\u0600'..'\u06FF' || it in '\u0750'..'\u077F' }) {
                "ur_pk"
            } else {
                defaultLanguageCode
            }
            toInsert.add(
                LearnedWordEntity(
                    word = clean,
                    wordLower = lower,
                    languageCode = detectedLang,
                    frequency = 2,
                    lastUsedAt = now,
                    isSlangOrNickname = false
                )
            )
        }

        toInsert.chunked(500).forEach { chunk ->
            dao.insertLearnedWordsIgnore(chunk)
        }
        toInsert.size to skipped
    }

    suspend fun importClipboardClips(
        clips: List<SwiftKeyClipboardClip>
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        if (clips.isEmpty()) return@withContext 0 to 0
        val existingByText = dao.getAllClipboardItemsOnce()
            .associateBy { it.text.trim() }
            .toMutableMap()
        val toInsert = ArrayList<ClipboardItemEntity>(clips.size)
        var updated = 0

        for (clip in clips) {
            val cleanText = clip.text.trim()
            if (cleanText.isEmpty()) continue
            val existing = existingByText[cleanText]
            if (existing != null) {
                if (clip.isPinned && !existing.isPinned) {
                    dao.setClipboardPinned(existing.id, true)
                    existingByText[cleanText] = existing.copy(isPinned = true)
                    updated++
                }
            } else {
                val entity = ClipboardItemEntity(
                    text = cleanText,
                    isPinned = clip.isPinned,
                    createdAt = clip.createdAt
                )
                toInsert.add(entity)
                existingByText[cleanText] = entity
            }
        }

        toInsert.chunked(200).forEach { chunk ->
            dao.insertClipboardItems(chunk)
        }
        toInsert.size to updated
    }

    suspend fun saveAiBitmap(
        bitmap: Bitmap,
        prompt: String,
        style: String,
        topCaption: String,
        bottomCaption: String
    ): SavedAiCreationEntity = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "ai_creations").apply { mkdirs() }
        val file = File(dir, "swiftkey_ai_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        val title = if (topCaption.isNotBlank()) topCaption else prompt.take(36)
        val entity = SavedAiCreationEntity(
            title = title,
            prompt = prompt,
            style = style,
            filePath = file.absolutePath,
            topCaption = topCaption,
            bottomCaption = bottomCaption
        )
        val id = dao.insertAiCreation(entity)
        entity.copy(id = id)
    }

    suspend fun deleteAiCreation(entity: SavedAiCreationEntity) {
        withContext(Dispatchers.IO) {
            runCatching { File(entity.filePath).delete() }
        }
        dao.deleteAiCreation(entity.id)
    }

    suspend fun getAllTextShortcuts(): List<TextShortcutEntity> = withContext(Dispatchers.IO) {
        dao.getAllTextShortcuts()
    }

    suspend fun upsertTextShortcut(trigger: String, expandedText: String): TextShortcutEntity? = withContext(Dispatchers.IO) {
        val cleanTrigger = trigger.trim().replace(" ", "")
        val cleanExpanded = expandedText.trim()
        if (cleanTrigger.isEmpty() || cleanExpanded.isEmpty()) return@withContext null
        val lower = cleanTrigger.lowercase()
        val existing = dao.getTextShortcut(lower)
        val entity = existing?.copy(
            trigger = cleanTrigger,
            expandedText = cleanExpanded,
            createdAt = System.currentTimeMillis()
        ) ?: TextShortcutEntity(
            trigger = cleanTrigger,
            triggerLower = lower,
            expandedText = cleanExpanded
        )
        val id = dao.upsertTextShortcut(entity)
        entity.copy(id = if (entity.id == 0L) id else entity.id)
    }

    suspend fun deleteTextShortcut(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteTextShortcut(id)
    }

    companion object {
        const val MAX_UNPINNED_CLIPS = 200
    }
}

