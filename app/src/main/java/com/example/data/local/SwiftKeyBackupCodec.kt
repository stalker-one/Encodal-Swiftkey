package com.example.data.local

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class SwiftKeyClipboardClip(
    val externalId: String,
    val text: String,
    val isPinned: Boolean,
    val createdAt: Long
)

data class SwiftKeyBackupImportResult(
    val wordsImported: Int = 0,
    val wordsSkipped: Int = 0,
    val clipsImported: Int = 0,
    val clipsUpdated: Int = 0
)

/**
 * Parser and serializer for Microsoft SwiftKey OneDrive backup files:
 * - vocabulary.txt (UTF-8 plain text, one word per line, `# ` header comments)
 * - clipboard_sync.json (`saved_text_clips` + `deleted_items` arrays)
 */
object SwiftKeyBackupCodec {

    private const val MAX_WORD_LENGTH = 80
    private const val MAX_CLIP_LENGTH = 8000

    fun parseVocabularyTxt(rawText: String): List<String> {
        if (rawText.isBlank()) return emptyList()
        val seenLower = HashSet<String>(1024)
        val result = ArrayList<String>(1024)

        rawText.lineSequence().forEachIndexed { index, rawLine ->
            val sanitized = if (index == 0) rawLine.removePrefix("\uFEFF") else rawLine
            val trimmed = sanitized.trim()
            if (trimmed.isEmpty()) return@forEachIndexed
            // SwiftKey comment headers start with "# " or are standalone "#"
            if (trimmed == "#" || trimmed.startsWith("# ")) return@forEachIndexed
            if (trimmed.length !in 2..MAX_WORD_LENGTH) return@forEachIndexed
            if (trimmed.none { it.isLetterOrDigit() }) return@forEachIndexed
            if (trimmed.any { it.isISOControl() }) return@forEachIndexed

            val lower = trimmed.lowercase()
            if (seenLower.add(lower)) {
                result.add(trimmed)
            }
        }
        return result
    }

    fun parseClipboardSyncJson(rawJson: String): List<SwiftKeyClipboardClip> {
        val cleaned = rawJson.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) return emptyList()

        val root = JSONObject(cleaned)
        val clipsArray = root.optJSONArray("saved_text_clips") ?: return emptyList()
        val now = System.currentTimeMillis()
        val byText = LinkedHashMap<String, SwiftKeyClipboardClip>(clipsArray.length())

        for (i in 0 until clipsArray.length()) {
            val obj = clipsArray.optJSONObject(i) ?: continue
            val text = obj.optString("text", "").trim().take(MAX_CLIP_LENGTH)
            if (text.isEmpty()) continue

            val pinned = obj.optBoolean("pinned", false)
            val pinnedAt = obj.optLong("pinned_at", 0L)
            val lastModified = obj.optLong("last_modified", 0L)
            val time = obj.optLong("time", 0L)
            val createdAt = when {
                pinnedAt > 0L -> pinnedAt
                lastModified > 0L -> lastModified
                time > 0L -> time
                else -> now
            }
            val externalId = obj.optString("id", "").trim().ifBlank { stableClipId(text) }

            val existing = byText[text]
            if (existing == null) {
                byText[text] = SwiftKeyClipboardClip(
                    externalId = externalId,
                    text = text,
                    isPinned = pinned,
                    createdAt = createdAt
                )
            } else {
                byText[text] = existing.copy(
                    isPinned = existing.isPinned || pinned,
                    createdAt = maxOf(existing.createdAt, createdAt)
                )
            }
        }
        return byText.values.toList()
    }

    fun encodeVocabularyTxt(words: List<LearnedWordEntity>): String {
        val seen = HashSet<String>(words.size)
        return buildString(words.size * 12 + 96) {
            appendLine("# Encodal SwiftKey vocabulary")
            appendLine("# Exported personal learned words")
            words.forEach { entity ->
                val clean = entity.word.trim()
                if (clean.length in 2..MAX_WORD_LENGTH && seen.add(clean.lowercase())) {
                    appendLine(clean)
                }
            }
        }
    }

    fun encodeClipboardSyncJson(clips: List<ClipboardItemEntity>): String {
        val clipsArray = JSONArray()
        clips.forEach { clip ->
            val cleanText = clip.text.trim()
            if (cleanText.isEmpty()) return@forEach
            val obj = JSONObject().apply {
                put("id", stableClipId(cleanText))
                put("text", cleanText)
                put("pinned", clip.isPinned)
                put("time", clip.createdAt)
                if (clip.isPinned) {
                    put("pinned_at", clip.createdAt)
                }
                put("last_modified", clip.createdAt)
            }
            clipsArray.put(obj)
        }
        val root = JSONObject().apply {
            put("saved_text_clips", clipsArray)
            put("deleted_items", JSONArray())
        }
        return root.toString(2)
    }

    private fun stableClipId(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }
}
