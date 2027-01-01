package com.example.ime

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build

/**
 * Extracts only the currently copied text or web link from the Android system clipboard.
 *
 * Saved, pinned, or imported Room clipboard history items are intentionally NOT returned here so
 * the keyboard suggestion strip only offers what the user actually copied.
 */
object SystemClipboardMonitor {

    const val MAX_CLIP_LENGTH = 4000

    private val LINK_REGEX = Regex(
        pattern = "^(?:https?://|www\\.)\\S+$|^[a-zA-Z0-9][a-zA-Z0-9.-]*\\.[a-zA-Z]{2,}(?:/\\S*)?$",
        option = RegexOption.IGNORE_CASE
    )

    fun readCurrentCopiedTextOrLink(context: Context): String? {
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            extractCopiedTextOrLink(cm?.primaryClip, context)
        }.getOrNull()
    }

    fun extractCopiedTextOrLink(clipData: ClipData?, context: Context? = null): String? {
        if (clipData == null || clipData.itemCount <= 0) return null
        if (isSensitiveClip(clipData.description)) return null

        val item = clipData.getItemAt(0) ?: return null
        val uriCandidate = item.uri?.toString()?.trim()?.takeIf { uri ->
            uri.startsWith("http://", ignoreCase = true) ||
                uri.startsWith("https://", ignoreCase = true) ||
                uri.startsWith("mailto:", ignoreCase = true) ||
                uri.startsWith("tel:", ignoreCase = true)
        }
        val raw = item.text?.toString()
            ?: uriCandidate
            ?: context?.let { ctx -> runCatching { item.coerceToText(ctx)?.toString() }.getOrNull() }
        return sanitizeCopiedCandidate(raw)
    }

    fun sanitizeCopiedCandidate(raw: String?): String? {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty() || clean.length > MAX_CLIP_LENGTH) return null
        return clean
    }

    fun isLink(text: String?): Boolean {
        val clean = text?.trim().orEmpty()
        if (clean.isEmpty() || clean.any { it.isWhitespace() }) return false
        return LINK_REGEX.matches(clean)
    }

    const val RECENT_SNIPPET_WINDOW_MS = 24L * 3_600_000L

    /**
     * Selects up to [maxCount] distinct recent unpinned clipboard snippets for instant pasting
     * in the candidate strip. Pinned or expired saved notes are intentionally excluded.
     */
    fun selectRecentClipboardSnippets(
        items: List<com.example.data.local.ClipboardItemEntity>,
        activeCopiedText: String?,
        nowMs: Long = System.currentTimeMillis(),
        maxCount: Int = 3,
        maxAgeMs: Long = RECENT_SNIPPET_WINDOW_MS
    ): List<String> {
        if (maxCount <= 0 || items.isEmpty()) return emptyList()
        val activeNormalized = activeCopiedText?.trim()?.lowercase()
        val cutoff = nowMs - maxAgeMs
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        for (item in items.sortedByDescending { it.createdAt }) {
            if (item.isPinned) continue
            if (item.createdAt < cutoff) continue
            val clean = sanitizeCopiedCandidate(item.text) ?: continue
            val key = clean.lowercase()
            if (activeNormalized != null && key == activeNormalized) continue
            if (seen.add(key)) {
                result.add(clean)
                if (result.size >= maxCount) break
            }
        }
        return result
    }

    private fun isSensitiveClip(description: ClipDescription?): Boolean {
        if (description == null) return false
        val extras = description.extras ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false)
        } else {
            extras.getBoolean("android.content.extra.IS_SENSITIVE", false)
        }
    }
}
