package com.example.data.remote

import com.example.data.local.SwiftKeyLocalRepository
import com.example.data.prefs.KeyboardLayoutMode
import com.example.data.prefs.KeyboardPreferencesRepository
import kotlinx.coroutines.flow.first

/** Restores an account's cloud backup into local storage. Merges; never deletes local data. */
class CloudRestorer(
    private val cloudRepo: SwiftKeyCloudRepository,
    private val localRepo: SwiftKeyLocalRepository,
    private val prefsRepo: KeyboardPreferencesRepository
) {
    data class Summary(val words: Int, val clips: Int, val bigrams: Int, val emojis: Int, val shortcuts: Int)

    suspend fun restore(uid: String): Result<Summary> {
        val core = cloudRepo.fetchCoreBackup().getOrElse { return Result.failure(it) }
        core.profile?.let { profile ->
            prefsRepo.restorePreferencesSnapshot(profile.preferencesSnapshot)
            prefsRepo.setTheme(profile.activeThemeId)
            prefsRepo.setHeightScale(profile.heightScale.toFloat())
            prefsRepo.setLayoutMode(
                enumValues<KeyboardLayoutMode>().firstOrNull { it.name == profile.layoutMode }
                    ?: KeyboardLayoutMode.STANDARD
            )
            prefsRepo.updateTypingToggles(
                swipeToTypeEnabled = profile.swipeToTypeEnabled,
                autoCorrectEnabled = profile.autoCorrectEnabled
            )
            if (profile.currentLanguageCode.isNotBlank()) {
                prefsRepo.setCurrentLanguage(profile.currentLanguageCode)
            }
        }
        core.words.forEach {
            localRepo.mergeCloudLearnedWord(
                word = it.word,
                languageCode = it.languageCode,
                frequency = it.frequency.coerceIn(1L, 1_000_000L).toInt(),
                isSlangOrNickname = it.slangOrNickname
            )
        }
        localRepo.restoreCloudItemsBatch(
            words = emptyList(),
            clips = core.clips.map {
                Triple(it.text, it.pinned, it.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            }
        )
        val extra = cloudRepo.restoreAdditionalPersonalData().getOrElse { return Result.failure(it) }
        extra.bigrams.forEach { localRepo.mergeCloudBigram(it.prevWordLower, it.nextWord, it.languageCode, it.count.toInt()) }
        extra.emojiAffinities.forEach { localRepo.mergeCloudEmojiAffinity(it.triggerWordLower, it.emoji, it.count.toInt()) }
        extra.shortcuts.forEach { localRepo.upsertTextShortcut(it.trigger, it.expandedText) }
        prefsRepo.setCloudLinkedUid(uid)
        return Result.success(
            Summary(core.words.size, core.clips.size, extra.bigrams.size, extra.emojiAffinities.size, extra.shortcuts.size)
        )
    }

    /**
     * Must succeed before any upload. Otherwise a freshly installed device would replace
     * the account's saved settings with its own defaults.
     */
    suspend fun ensureLinked(uid: String): Result<Unit> {
        val linked = prefsRepo.cloudLinkedUid()
        if (linked == uid) return Result.success(Unit)
        // Installs that already backed up before this check existed are treated as linked.
        if (linked.isBlank() && prefsRepo.preferences.first().lastBackupTimestampMs > 0L) {
            prefsRepo.setCloudLinkedUid(uid)
            return Result.success(Unit)
        }
        return restore(uid).map { }
    }
}
