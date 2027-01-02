package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SwiftKeyDao {
    // Learned words
    @Query("SELECT * FROM learned_words ORDER BY frequency DESC, lastUsedAt DESC")
    fun observeAllLearnedWords(): Flow<List<LearnedWordEntity>>

    @Query("SELECT * FROM learned_words WHERE wordLower = :wordLower AND languageCode = :languageCode LIMIT 1")
    suspend fun getLearnedWord(wordLower: String, languageCode: String): LearnedWordEntity?

    @Query("SELECT * FROM learned_words WHERE wordLower LIKE :prefix || '%' ORDER BY frequency DESC LIMIT :limit")
    suspend fun searchLearnedWords(prefix: String, limit: Int = 10): List<LearnedWordEntity>

    @Query("SELECT * FROM learned_words ORDER BY frequency DESC, lastUsedAt DESC")
    suspend fun getAllLearnedWordsOnce(): List<LearnedWordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLearnedWord(entity: LearnedWordEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLearnedWordsIgnore(entities: List<LearnedWordEntity>)

    @Query("DELETE FROM learned_words WHERE id = :id")
    suspend fun deleteLearnedWord(id: Long)

    @Query("DELETE FROM learned_words WHERE wordLower = :wordLower")
    suspend fun deleteLearnedWordsByLower(wordLower: String)

    @Query("DELETE FROM learned_words")
    suspend fun clearLearnedWords()

    // Bigrams
    @Query("SELECT * FROM bigrams WHERE prevWordLower = :prevWordLower AND nextWord = :nextWord AND languageCode = :languageCode LIMIT 1")
    suspend fun getBigram(prevWordLower: String, nextWord: String, languageCode: String): BigramEntity?

    @Query("SELECT * FROM bigrams WHERE prevWordLower = :prevWordLower ORDER BY count DESC, lastUsedAt DESC LIMIT :limit")
    suspend fun getNextWordPredictions(prevWordLower: String, limit: Int = 5): List<BigramEntity>

    @Query("SELECT * FROM bigrams ORDER BY count DESC, lastUsedAt DESC")
    suspend fun getAllBigramsOnce(): List<BigramEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBigram(entity: BigramEntity)

    @Query("DELETE FROM bigrams WHERE nextWord = :word COLLATE NOCASE")
    suspend fun deleteBigramsForNextWord(word: String)

    @Query("DELETE FROM bigrams")
    suspend fun clearBigrams()

    // Emoji affinities
    @Query("SELECT * FROM emoji_affinities WHERE triggerWordLower = :wordLower AND emoji = :emoji LIMIT 1")
    suspend fun getEmojiAffinity(wordLower: String, emoji: String): EmojiAffinityEntity?

    @Query("SELECT * FROM emoji_affinities WHERE triggerWordLower = :wordLower ORDER BY count DESC LIMIT 4")
    suspend fun getEmojisForWord(wordLower: String): List<EmojiAffinityEntity>

    @Query("SELECT * FROM emoji_affinities ORDER BY count DESC")
    suspend fun getAllEmojiAffinities(): List<EmojiAffinityEntity>

    @Query("SELECT emoji FROM emoji_affinities GROUP BY emoji ORDER BY SUM(count) DESC LIMIT 24")
    fun observeTopLearnedEmojis(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmojiAffinity(entity: EmojiAffinityEntity)

    // Clipboard
    @Query("SELECT * FROM clipboard_items ORDER BY createdAt DESC, id DESC")
    fun observeClipboardItems(): Flow<List<ClipboardItemEntity>>

    @Query("SELECT COUNT(*) FROM clipboard_items")
    fun observeTotalClipboardCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM clipboard_items WHERE isPinned = 1")
    fun observePinnedClipboardCount(): Flow<Int>

    @Query("SELECT * FROM clipboard_items ORDER BY createdAt DESC, id DESC")
    suspend fun getAllClipboardItemsOnce(): List<ClipboardItemEntity>

    @Query("SELECT * FROM clipboard_items WHERE id = :id LIMIT 1")
    suspend fun getClipboardItemById(id: Long): ClipboardItemEntity?

    @Query("SELECT * FROM clipboard_items WHERE lower(trim(text)) = lower(trim(:text)) ORDER BY createdAt DESC, id DESC LIMIT 1")
    suspend fun getClipboardItemByText(text: String): ClipboardItemEntity?

    @Query("SELECT * FROM clipboard_items WHERE isPinned = 1 ORDER BY createdAt DESC, id DESC")
    suspend fun getPinnedClipboardItems(): List<ClipboardItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClipboardItem(item: ClipboardItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClipboardItems(items: List<ClipboardItemEntity>)

    @Query("UPDATE clipboard_items SET isPinned = :pinned WHERE id = :id")
    suspend fun setClipboardPinned(id: Long, pinned: Boolean)

    @Query("UPDATE clipboard_items SET isPinned = :pinned, createdAt = :createdAt WHERE id = :id")
    suspend fun updateClipboardPinnedAndTime(id: Long, pinned: Boolean, createdAt: Long)

    @Query("DELETE FROM clipboard_items WHERE id = :id")
    suspend fun deleteClipboardItem(id: Long)

    @Query("DELETE FROM clipboard_items WHERE isPinned = 0")
    suspend fun clearUnpinnedClipboard()

    @Query("DELETE FROM clipboard_items WHERE isPinned = 0 AND createdAt < :cutoffMs")
    suspend fun deleteExpiredUnpinnedClipboard(cutoffMs: Long)

    @Query(
        "DELETE FROM clipboard_items WHERE isPinned = 0 AND id NOT IN (" +
            "SELECT id FROM clipboard_items WHERE isPinned = 0 ORDER BY createdAt DESC LIMIT :maxKeep" +
        ")"
    )
    suspend fun pruneUnpinnedClipboardBeyondLimit(maxKeep: Int)

    // Saved AI Creations
    @Query("SELECT * FROM saved_ai_creations ORDER BY createdAt DESC")
    fun observeAiCreations(): Flow<List<SavedAiCreationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiCreation(entity: SavedAiCreationEntity): Long

    @Query("DELETE FROM saved_ai_creations WHERE id = :id")
    suspend fun deleteAiCreation(id: Long)

    // Text Shortcuts
    @Query("SELECT * FROM text_shortcuts ORDER BY createdAt DESC")
    fun observeTextShortcuts(): Flow<List<TextShortcutEntity>>

    @Query("SELECT * FROM text_shortcuts ORDER BY createdAt DESC")
    suspend fun getAllTextShortcuts(): List<TextShortcutEntity>

    @Query("SELECT * FROM text_shortcuts WHERE triggerLower = :triggerLower LIMIT 1")
    suspend fun getTextShortcut(triggerLower: String): TextShortcutEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTextShortcut(entity: TextShortcutEntity): Long

    @Query("DELETE FROM text_shortcuts WHERE id = :id")
    suspend fun deleteTextShortcut(id: Long)
}

