package com.example.keyboard.engine

/**
 * Represents a single non-destructive inline grammar suggestion detected locally on-device.
 */
data class GrammarSuggestion(
    val original: String,
    val replacement: String,
    val startIndex: Int,
    val endIndex: Int,
    val reason: String
) {
    val stableKey: String
        get() = "$startIndex:$endIndex:${original.lowercase()}->${replacement.lowercase()}"
}

/**
 * Fast, pure-Kotlin, language-scoped inline grammar checker.
 *
 * Strictly runs on-device with zero network or external AI calls so sensitive text is never
 * uploaded automatically. Rules currently cover English (`en*`) capitalization, spacing,
 * punctuation spacing, common missing apostrophes, repeated words, and subject-verb agreement.
 */
object InlineGrammarEngine {

    private val DOUBLE_SPACE_REGEX = Regex("[ \\t]{2,}")
    private val SPACE_BEFORE_PUNCT_REGEX = Regex("(\\S)[ \\t]+([,.!?;:])")
    private val REPEATED_WORD_REGEX = Regex("(?i)\\b([a-z]{2,})\\s+\\1\\b")
    private val STANDALONE_I_REGEX = Regex("(?<=^|[\\s(\\[])i(?=$|[\\s.,!?;:)'\"])")
    private val SENTENCE_CAP_REGEX = Regex("(^|[.!?]\\s+)([a-z])")

    private val MISSING_APOSTROPHE_MAP: Map<String, String> = linkedMapOf(
        "dont" to "don't",
        "cant" to "can't",
        "wont" to "won't",
        "im" to "I'm",
        "ive" to "I've",
        "id" to "I'd",
        "ill" to "I'll",
        "didnt" to "didn't",
        "doesnt" to "doesn't",
        "isnt" to "isn't",
        "arent" to "aren't",
        "wasnt" to "wasn't",
        "werent" to "weren't",
        "havent" to "haven't",
        "hasnt" to "hasn't",
        "hadnt" to "hadn't",
        "shouldnt" to "shouldn't",
        "wouldnt" to "wouldn't",
        "couldnt" to "couldn't",
        "youre" to "you're",
        "theyre" to "they're",
        "thats" to "that's",
        "whats" to "what's",
        "theres" to "there's"
    )

    private val SUBJECT_VERB_RULES: List<Triple<Regex, String, String>> = listOf(
        Triple(Regex("(?i)\\b(he|she|it)\\s+go\\b"), "goes", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(he|she|it)\\s+don't\\b"), "doesn't", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(he|she|it)\\s+have\\b"), "has", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(he|she|it)\\s+were\\b"), "was", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(they|we|you)\\s+is\\b"), "are", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(they|we|you)\\s+was\\b"), "were", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(they|we|you)\\s+has\\b"), "have", "Subject-verb agreement")
    )

    private val WORD_REGEX = Regex("\\b[A-Za-z]+\\b")

    /**
     * Checks [text] for inline grammar issues if [enabled] is true and [languageCode] is English.
     * Results are ordered by start index and filtered against [dismissedKeys].
     */
    fun analyze(
        text: String,
        languageCode: String = "en_us",
        enabled: Boolean = true,
        dismissedKeys: Set<String> = emptySet(),
        maxSuggestions: Int = 3
    ): List<GrammarSuggestion> {
        if (!enabled || text.isBlank() || maxSuggestions <= 0) return emptyList()
        if (!languageCode.lowercase().startsWith("en")) return emptyList()

        val found = mutableListOf<GrammarSuggestion>()

        fun tryAdd(suggestion: GrammarSuggestion) {
            if (suggestion.original == suggestion.replacement) return
            if (suggestion.stableKey in dismissedKeys) return
            val overlaps = found.any {
                suggestion.startIndex < it.endIndex && suggestion.endIndex > it.startIndex
            }
            if (!overlaps) {
                found.add(suggestion)
            }
        }

        // 1. Repeated adjacent words ("the the" -> "the")
        for (match in REPEATED_WORD_REGEX.findAll(text)) {
            val first = match.groupValues[1]
            tryAdd(
                GrammarSuggestion(
                    original = match.value,
                    replacement = first,
                    startIndex = match.range.first,
                    endIndex = match.range.last + 1,
                    reason = "Repeated word"
                )
            )
        }

        // 2. Subject-verb agreement ("he go" -> "he goes", "they is" -> "they are")
        for ((regex, verbReplacement, reason) in SUBJECT_VERB_RULES) {
            for (match in regex.findAll(text)) {
                val subject = match.groupValues[1]
                tryAdd(
                    GrammarSuggestion(
                        original = match.value,
                        replacement = "$subject $verbReplacement",
                        startIndex = match.range.first,
                        endIndex = match.range.last + 1,
                        reason = reason
                    )
                )
            }
        }

        // 3. Space before punctuation ("hello ," -> "hello,")
        for (match in SPACE_BEFORE_PUNCT_REGEX.findAll(text)) {
            val wordChar = match.groupValues[1]
            val punct = match.groupValues[2]
            tryAdd(
                GrammarSuggestion(
                    original = match.value,
                    replacement = "$wordChar$punct",
                    startIndex = match.range.first,
                    endIndex = match.range.last + 1,
                    reason = "Extra space before punctuation"
                )
            )
        }

        // 4. Double spaces ("hello  world" -> "hello world")
        for (match in DOUBLE_SPACE_REGEX.findAll(text)) {
            tryAdd(
                GrammarSuggestion(
                    original = match.value,
                    replacement = " ",
                    startIndex = match.range.first,
                    endIndex = match.range.last + 1,
                    reason = "Extra space"
                )
            )
        }

        // 5. Missing apostrophes ("dont" -> "don't")
        for (match in WORD_REGEX.findAll(text)) {
            val lower = match.value.lowercase()
            val fixed = MISSING_APOSTROPHE_MAP[lower] ?: continue
            // Avoid rewriting pronoun/noun "id" when lowercase unless clearly mid-sentence context is ambiguous
            if (lower == "id" && !match.value.first().isUpperCase()) continue
            val replacement = if (match.value.first().isUpperCase() && !fixed.startsWith("I")) {
                fixed.replaceFirstChar { it.uppercaseChar() }
            } else {
                fixed
            }
            tryAdd(
                GrammarSuggestion(
                    original = match.value,
                    replacement = replacement,
                    startIndex = match.range.first,
                    endIndex = match.range.last + 1,
                    reason = "Contraction apostrophe"
                )
            )
        }

        // 6. Standalone lowercase "i" -> "I"
        for (match in STANDALONE_I_REGEX.findAll(text)) {
            tryAdd(
                GrammarSuggestion(
                    original = "i",
                    replacement = "I",
                    startIndex = match.range.first,
                    endIndex = match.range.last + 1,
                    reason = "Capitalize pronoun 'I'"
                )
            )
        }

        // 7. Sentence start capitalization (only when at least 2 chars exist to avoid annoying mid-first-letter)
        if (text.length >= 2) {
            for (match in SENTENCE_CAP_REGEX.findAll(text)) {
                val prefix = match.groupValues[1]
                val letter = match.groupValues[2]
                val start = match.range.first + prefix.length
                val upper = letter.uppercase()
                tryAdd(
                    GrammarSuggestion(
                        original = letter,
                        replacement = upper,
                        startIndex = start,
                        endIndex = start + letter.length,
                        reason = "Capitalize sentence"
                    )
                )
            }
        }

        return found
            .sortedBy { it.startIndex }
            .take(maxSuggestions)
    }

    /**
     * Safely applies a single [suggestion] if the slice still matches [GrammarSuggestion.original].
     * Returns null if the text changed before the tap.
     */
    fun applySuggestion(text: String, suggestion: GrammarSuggestion): String? {
        if (suggestion.startIndex < 0 || suggestion.endIndex > text.length || suggestion.startIndex >= suggestion.endIndex) {
            return null
        }
        val slice = text.substring(suggestion.startIndex, suggestion.endIndex)
        if (slice != suggestion.original) {
            return null
        }
        return text.substring(0, suggestion.startIndex) +
            suggestion.replacement +
            text.substring(suggestion.endIndex)
    }
}
