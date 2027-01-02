package com.example.ime

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build

enum class ClipboardSnippetKind {
    LINK,
    EMAIL,
    PHONE,
    TEXT
}

/**
 * Extracts and formats only actual copied text, links, emails, or phone numbers
 * from the Android system clipboard.
 *
 * Raw generic metadata (e.g., `content://` URIs, empty/whitespace clips, sensitive flags,
 * or saved/pinned Room notes) are intentionally excluded so the candidate strip only shows
 * clean, recognizable snippets ready for one-tap insertion.
 */
object SystemClipboardMonitor {

    const val MAX_CLIP_LENGTH = 4000
    const val RECENT_SNIPPET_WINDOW_MS = 24L * 3_600_000L

    private val LINK_REGEX = Regex(
        pattern = "^(?:https?://|www\\.)\\S+$|^[a-zA-Z0-9][a-zA-Z0-9.-]*\\.[a-zA-Z]{2,}(?:/\\S*)?$",
        option = RegexOption.IGNORE_CASE
    )

    private val EMAIL_REGEX = Regex(
        pattern = "^(?:mailto:)?[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$",
        option = RegexOption.IGNORE_CASE
    )

    private val PHONE_REGEX = Regex(
        pattern = "^(?:tel:)?[+]?[\\d\\s()\\-]{7,20}$",
        option = RegexOption.IGNORE_CASE
    )

    private val INVISIBLE_CHARS_REGEX = Regex("[\\u200B-\\u200D\\uFEFF\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]")
    private val COLLAPSE_WHITESPACE_REGEX = Regex("\\s+")
    private val PROTOCOL_PREFIX_REGEX = Regex("^(?:https?://)?(?:www\\.)?", RegexOption.IGNORE_CASE)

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
            ?: context?.let { ctx ->
                runCatching { item.coerceToText(ctx)?.toString() }.getOrNull()
            }
        return sanitizeCopiedCandidate(raw)
    }

    fun sanitizeCopiedCandidate(raw: String?): String? {
        val clean = raw
            ?.replace(INVISIBLE_CHARS_REGEX, "")
            ?.trim()
            .orEmpty()
        if (clean.isEmpty() || clean.length > MAX_CLIP_LENGTH) return null
        // Never surface raw Android provider/file metadata URIs as pasteable text snippets
        if (clean.startsWith("content://", ignoreCase = true) ||
            clean.startsWith("file://", ignoreCase = true) ||
            clean.startsWith("android.resource://", ignoreCase = true)
        ) {
            return null
        }
        return clean
    }

    fun classifyClip(text: String?): ClipboardSnippetKind {
        val clean = text?.trim().orEmpty()
        if (clean.isEmpty()) return ClipboardSnippetKind.TEXT
        return when {
            EMAIL_REGEX.matches(clean) -> ClipboardSnippetKind.EMAIL
            isLink(clean) -> ClipboardSnippetKind.LINK
            PHONE_REGEX.matches(clean) && clean.count(Char::isDigit) >= 7 -> ClipboardSnippetKind.PHONE
            else -> ClipboardSnippetKind.TEXT
        }
    }

    fun isLink(text: String?): Boolean {
        val clean = text?.trim().orEmpty()
        if (clean.isEmpty() || clean.any { it.isWhitespace() }) return false
        return LINK_REGEX.matches(clean)
    }

    /**
     * Formats copied content for compact, recognizable display inside the keyboard candidate strip
     * while callers continue inserting the exact original full string on tap.
     *
     * Examples:
     * - `"https://github.com/stalker-one/Encodal-Swiftkey"` -> `"github.com/stalker-one/…"`
     * - `"mailto:hello@example.com"` -> `"hello@example.com"`
     * - `"Line one\n\n   line two"` -> `"Line one line two"`
     */
    fun formatClipPreview(raw: String, maxChars: Int = 28): String {
        val stripped = raw
            .replace(INVISIBLE_CHARS_REGEX, "")
            .trim()
        if (stripped.isEmpty()) return ""
        val kind = classifyClip(stripped)
        val displayBase = when (kind) {
            ClipboardSnippetKind.LINK -> stripped.replace(PROTOCOL_PREFIX_REGEX, "").trimEnd('/')
            ClipboardSnippetKind.EMAIL -> stripped.removePrefix("mailto:").removePrefix("MAILTO:").trim()
            ClipboardSnippetKind.PHONE -> stripped.removePrefix("tel:").removePrefix("TEL:").trim()
            ClipboardSnippetKind.TEXT -> stripped.replace(COLLAPSE_WHITESPACE_REGEX, " ").trim()
        }
        if (displayBase.length <= maxChars) return displayBase
        val cutLimit = (maxChars - 1).coerceAtLeast(4)
        val candidate = displayBase.substring(0, cutLimit)
        val smartEnd = if (kind == ClipboardSnippetKind.TEXT) {
            val lastSpace = candidate.lastIndexOf(' ')
            if (lastSpace >= cutLimit / 2) lastSpace else cutLimit
        } else {
            cutLimit
        }
        return displayBase.substring(0, smartEnd).trimEnd('/', '.', ',', '-', ' ') + "…"
    }

    /**
     * Selects up to [maxCount] distinct recent unpinned clipboard snippets for instant pasting
     * in the candidate strip. Pinned or expired saved notes are intentionally excluded.
     */
    fun selectRecentClipboardSnippets(
        items: List<com.example.data.local.ClipboardItemEntity>,
        activeCopiedText: String?,
        nowMs: Long = System.currentTimeMillis(),
        maxCount: Int = 3,
        maxAgeMs: Long = RECENT_SNIPPET_WINDOW_MS,
        sortOrder: String = "newest"
    ): List<String> {
        if (maxCount <= 0 || items.isEmpty()) return emptyList()
        val activeNormalized = activeCopiedText?.trim()?.lowercase()
        val cutoff = nowMs - maxAgeMs
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        val orderedItems = when (sortOrder) {
            "oldest" -> items.sortedWith(compareBy<com.example.data.local.ClipboardItemEntity> { it.createdAt }.thenBy { it.id })
            "pinned" -> items.sortedWith(compareByDescending<com.example.data.local.ClipboardItemEntity> { it.isPinned }.thenByDescending { it.createdAt }.thenByDescending { it.id })
            else -> items.sortedWith(compareByDescending<com.example.data.local.ClipboardItemEntity> { it.createdAt }.thenByDescending { it.id })
        }
        for (item in orderedItems) {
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
