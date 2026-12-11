package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "learned_words",
    indices = [Index(value = ["wordLower", "languageCode"], unique = true)]
)
data class LearnedWordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val word: String,
    val wordLower: String,
    val languageCode: String,
    val frequency: Int = 1,
    val isSlangOrNickname: Boolean = false,
    val lastUsedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bigrams",
    indices = [Index(value = ["prevWordLower", "nextWord", "languageCode"], unique = true)]
)
data class BigramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val prevWordLower: String,
    val nextWord: String,
    val languageCode: String,
    val count: Int = 1,
    val lastUsedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "emoji_affinities",
    indices = [Index(value = ["triggerWordLower", "emoji"], unique = true)]
)
data class EmojiAffinityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val triggerWordLower: String,
    val emoji: String,
    val count: Int = 1
)

@Entity(tableName = "clipboard_items")
data class ClipboardItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_ai_creations")
data class SavedAiCreationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val prompt: String,
    val style: String,
    val filePath: String,
    val topCaption: String = "",
    val bottomCaption: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "text_shortcuts",
    indices = [Index(value = ["triggerLower"], unique = true)]
)
data class TextShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trigger: String,
    val triggerLower: String,
    val expandedText: String,
    val createdAt: Long = System.currentTimeMillis()
)

