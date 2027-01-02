package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudKeyboardProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val activeThemeId: String = "swiftkey_cobalt",
    val activeLanguageCodes: List<String> = listOf("en_us", "es_es"),
    val currentLanguageCode: String = "en_us",
    val heightScale: Double = 1.0,
    val layoutMode: String = "STANDARD",
    val swipeToTypeEnabled: Boolean = true,
    val autoCorrectEnabled: Boolean = true,
    val preferencesSnapshot: String = "",
    val totalWordsTyped: Long = 0L,
    val totalSwipesCompleted: Long = 0L,
    val totalKeystrokesSaved: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudLearnedWord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val word: String = "",
    val languageCode: String = "en_us",
    val frequency: Long = 1L,
    val slangOrNickname: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudClipboardClip(
    @DocumentId val id: String = "",
    val userId: String = "",
    val text: String = "",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)


@Keep
@IgnoreExtraProperties
data class CloudBigram(val prevWordLower: String = "", val nextWord: String = "", val languageCode: String = "en_us", val count: Long = 1L)

@Keep
@IgnoreExtraProperties
data class CloudEmojiAffinity(val triggerWordLower: String = "_general_", val emoji: String = "", val count: Long = 1L)

@Keep
@IgnoreExtraProperties
data class CloudTextShortcut(val trigger: String = "", val triggerLower: String = "", val expandedText: String = "")
