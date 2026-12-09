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
    val aiCreations: Flow<List<SavedAiCreationEntity>> = dao.observeAiCreations()

    suspend fun recordTypedWord(
        word: String,
        previousWord: String?,
        languageCode: String,
        isSlangOrNickname: Boolean = false
    ) {
        val clean = word.trim()
        if (clean.length < 2) return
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

    suspend fun recordEmojiUsed(emoji: String, precedingWord: String?) {
        val trigger = precedingWord?.trim()?.lowercase().takeUnless { it.isNullOrBlank() } ?: "_general_"
        val existing = dao.getEmojiAffinity(trigger, emoji)
        if (existing != null) {
            dao.upsertEmojiAffinity(existing.copy(count = existing.count + 1))
        } else {
            dao.upsertEmojiAffinity(EmojiAffinityEntity(triggerWordLower = trigger, emoji = emoji, count = 1))
        }
    }

    suspend fun queryLearnedPrefix(prefix: String, limit: Int = 8): List<LearnedWordEntity> =
        dao.searchLearnedWords(prefix.lowercase(), limit)

    suspend fun queryNextWords(prevWord: String, limit: Int = 5): List<BigramEntity> =
        dao.getNextWordPredictions(prevWord.lowercase(), limit)

    suspend fun queryLearnedEmojisForWord(word: String): List<String> =
        dao.getEmojisForWord(word.lowercase()).map { it.emoji }

    suspend fun deleteLearnedWord(id: Long) = dao.deleteLearnedWord(id)

    suspend fun clearPersonalDictionary() {
        dao.clearLearnedWords()
        dao.clearBigrams()
    }

    suspend fun saveClipboardText(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        dao.insertClipboardItem(ClipboardItemEntity(text = trimmed))
    }

    suspend fun toggleClipboardPin(id: Long, currentPinned: Boolean) {
        dao.setClipboardPinned(id, !currentPinned)
    }

    suspend fun deleteClipboardItem(id: Long) = dao.deleteClipboardItem(id)

    suspend fun clearUnpinnedClipboard() = dao.clearUnpinnedClipboard()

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
}
