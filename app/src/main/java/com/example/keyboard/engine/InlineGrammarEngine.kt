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
 * uploaded automatically. Safe spacing, punctuation, and repeated-word checks apply across supported writing systems; English-specific capitalization, apostrophe, and agreement rules run only for English.
 */
object InlineGrammarEngine {

    private val DOUBLE_SPACE_REGEX = Regex("[ \\t]{2,}")
    private val SPACE_BEFORE_PUNCT_REGEX = Regex("(\\S)[ \\t]+([,.!?;:،۔؟؛])")
    private val DUPLICATE_PUNCT_REGEX = Regex("(?<!\\.)\\.\\.(?!\\.)|,,+|\\?\\?+|،،+")
    private val REPEATED_WORD_REGEX = Regex("(?iu)\\b([\\p{L}]{2,})\\s+\\1\\b")
    private val REPEATED_RTL_WORD_REGEX = Regex("([\\u0600-\\u06FF]{2,})\\s+\\1(?=\\s|[،۔؟؛,.!?]|$)")
    private val STANDALONE_I_REGEX = Regex("(?<=^|[\\s(\\[])i(?=$|[\\s.,!?;:)'\"])")
    private val SENTENCE_CAP_REGEX = Regex("(^|[.!?]\\s+|\\n+)([a-z])")

    // Protected spans: URLs, emails, @handles, #hashtags, inline code `...`, snake_case / camelCase / file paths
    private val PROTECTED_SPAN_REGEX = Regex(
        """https?://\S+|www\.\S+|[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}|[@#][A-Za-z0-9_]+|`[^`]+`|\b\w+_\w+\b|\b[a-z]+[A-Z][A-Za-z0-9]*\b|\b[A-Z][a-z]+[A-Z][A-Za-z0-9]*\b|\b[A-Za-z0-9\-]+\.(?:kt|java|py|js|ts|json|xml|apk|md|html|css|gradle|kts)\b"""
    )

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
        "shouldve" to "should've",
        "wouldve" to "would've",
        "couldve" to "could've",
        "youre" to "you're",
        "youll" to "you'll",
        "youve" to "you've",
        "theyre" to "they're",
        "theyll" to "they'll",
        "theyve" to "they've",
        "weve" to "we've",
        "thats" to "that's",
        "whats" to "what's",
        "theres" to "there's",
        "heres" to "here's",
        "whos" to "who's"
    )

    private val SUBJECT_VERB_RULES: List<Triple<Regex, String, String>> = listOf(
        Triple(Regex("(?i)\\b(he|she|it)\\s+go\\b"), "goes", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(he|she|it)\\s+do\\b"), "does", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(he|she|it)\\s+say\\b"), "says", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(he|she|it)\\s+don't\\b"), "doesn't", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(he|she|it)\\s+have\\b"), "has", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(he|she|it)\\s+were\\b"), "was", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(they|we|you)\\s+is\\b"), "are", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(they|we|you)\\s+was\\b"), "were", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(they|we|you)\\s+has\\b"), "have", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(they|we|you)\\s+doesn't\\b"), "don't", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(I)\\s+is\\b"), "am", "Subject-verb agreement"),
        Triple(Regex("(?i)\\b(I)\\s+are\\b"), "am", "Subject-verb agreement")
    )

    // High-confidence contextual homophone & phrase fixes (only unambiguous contexts)
    private val CONTEXTUAL_PHRASE_RULES: List<Triple<Regex, String, String>> = listOf(
        Triple(Regex("(?i)\\bcould of\\b"), "could have", "Use 'have' instead of 'of'"),
        Triple(Regex("(?i)\\bwould of\\b"), "would have", "Use 'have' instead of 'of'"),
        Triple(Regex("(?i)\\bshould of\\b"), "should have", "Use 'have' instead of 'of'"),
        Triple(Regex("(?i)\\bmust of\\b"), "must have", "Use 'have' instead of 'of'"),
        Triple(Regex("(?i)\\balot\\b"), "a lot", "Two words: 'a lot'"),
        Triple(Regex("(?i)\\byour\\s+(welcome|right|wrong|going|doing|awesome|amazing|late|early)\\b"), "you're $1", "Use contraction 'you're'"),
        Triple(Regex("(?i)\\btheir\\s+(is|are|was|were)\\b"), "there $1", "Use 'there' for existence"),
        Triple(Regex("(?i)\\bto\\s+(much|many|late|early|fast|slow|hard|easy|big|small|good|bad|far)\\b"), "too $1", "Use 'too' for excess"),
        Triple(Regex("(?i)\\bthen\\s+(me|him|her|us|them|mine|yours|before|ever|expected|usual)\\b"), "than $1", "Use 'than' for comparisons")
    )

    private val ARTICLE_A_BEFORE_VOWEL = Regex("(?i)\\b(a)\\s+([aeiou][a-z]{2,})\\b")
    private val ARTICLE_AN_BEFORE_CONSONANT = Regex("(?i)\\b(an)\\s+([bcdfgjklmnpqrstvwxyz][a-z]{2,})\\b")
    private val VOWEL_CONSONANT_SOUND_EXCEPTIONS = setOf(
        "uni", "use", "usu", "eur", "one", "onc", "ufo", "url", "usb"
    )
    private val CONSONANT_SILENT_H_EXCEPTIONS = setOf(
        "hour", "honest", "honor", "honour", "heir", "herb"
    )

    private val WORD_REGEX = Regex("\\b[A-Za-z]+\\b")

    /**
     * Returns true for tokens that should never be flagged by spelling or grammar checkers
     * (URLs, emails, handles, hashtags, camelCase/snake_case code identifiers, ALL-CAPS acronyms).
     */
    fun isProtectedToken(token: String): Boolean {
        val clean = token.trim()
        if (clean.isEmpty()) return true
        if (clean.startsWith("http://", ignoreCase = true) ||
            clean.startsWith("https://", ignoreCase = true) ||
            clean.startsWith("www.", ignoreCase = true) ||
            clean.startsWith("@") ||
            clean.startsWith("#") ||
            clean.contains('@') ||
            clean.contains('_') ||
            clean.contains('/') ||
            clean.contains("://")
        ) return true
        // ALL-CAPS acronyms of 2+ letters (API, OCR, JSON, APK, USA)
        if (clean.length >= 2 && clean.all { it.isUpperCase() || it.isDigit() }) return true
        // Mixed-case code/brand identifiers (camelCase, PascalCase, iPhone, GitHub, SwiftKey)
        if (clean.length >= 3) {
            val hasUpperAfterFirst = clean.drop(1).any { it.isUpperCase() }
            val hasLower = clean.any { it.isLowerCase() }
            if (hasUpperAfterFirst && hasLower) return true
        }
        // Contains digits (v2, 4k, MP3)
        if (clean.any { it.isDigit() }) return true
        return false
    }

    /**
     * Checks [text] for inline grammar issues if [enabled] is true.
     * Applies conservative language-independent cleanup and repeated-word checks across languages,
     * with additional English-only rules and Urdu/Arabic repeated-word handling. All checks are
     * strictly on-device. Results exclude dismissed keys and protected spans.
     */
    fun analyze(
        text: String,
        languageCode: String = "en_us",
        enabled: Boolean = true,
        dismissedKeys: Set<String> = emptySet(),
        maxSuggestions: Int = 3
    ): List<GrammarSuggestion> {
        if (!enabled || text.isBlank() || maxSuggestions <= 0) return emptyList()
        val lang = languageCode.lowercase()
        val isEnglish = lang.startsWith("en")
        val isUrduOrArabic = lang.startsWith("ur") || lang.startsWith("ar") ||
            text.any { it in '\u0600'..'\u06FF' }

        val protectedRanges = PROTECTED_SPAN_REGEX.findAll(text).map { it.range }.toList()
        val found = mutableListOf<GrammarSuggestion>()

        fun isProtected(start: Int, end: Int): Boolean {
            return protectedRanges.any { start < it.last + 1 && end > it.first }
        }

        fun tryAdd(suggestion: GrammarSuggestion) {
            if (suggestion.original == suggestion.replacement) return
            if (suggestion.stableKey in dismissedKeys) return
            if (isProtected(suggestion.startIndex, suggestion.endIndex)) return
            val overlaps = found.any {
                suggestion.startIndex < it.endIndex && suggestion.endIndex > it.startIndex
            }
            if (!overlaps) {
                found.add(suggestion)
            }
        }

        // Common to EN, UR, AR: space before punctuation & duplicate punctuation & double spaces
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

        for (match in DUPLICATE_PUNCT_REGEX.findAll(text)) {
            val single = match.value.first().toString()
            tryAdd(
                GrammarSuggestion(
                    original = match.value,
                    replacement = single,
                    startIndex = match.range.first,
                    endIndex = match.range.last + 1,
                    reason = "Duplicate punctuation"
                )
            )
        }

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

        // Urdu / Arabic repeated words (on-device)
        if (isUrduOrArabic) {
            for (match in REPEATED_RTL_WORD_REGEX.findAll(text)) {
                val first = match.groupValues[1]
                tryAdd(
                    GrammarSuggestion(
                        original = match.value,
                        replacement = first,
                        startIndex = match.range.first,
                        endIndex = match.range.last + 1,
                        reason = if (lang.startsWith("ar")) "كلمة مكررة" else "دہرایا گیا لفظ"
                    )
                )
            }
        }

        // Unicode-aware repeated adjacent words for non-RTL languages (e.g. "muy muy",
        // "très très", or "das das"). Do not apply Latin token rules to Urdu/Arabic text.
        if (!isUrduOrArabic) {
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
        }

        if (!isEnglish) {
            return found.sortedBy { it.startIndex }.take(maxSuggestions)
        }

        // English-only rules
        // 1. Subject-verb agreement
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

        // 3. Unambiguous contextual phrase/homophone fixes
        for ((regex, template, reason) in CONTEXTUAL_PHRASE_RULES) {
            for (match in regex.findAll(text)) {
                var repl = template
                if (match.groupValues.size > 1) {
                    repl = repl.replace("$1", match.groupValues[1])
                }
                if (match.value.firstOrNull()?.isUpperCase() == true) {
                    repl = repl.replaceFirstChar { it.uppercaseChar() }
                }
                tryAdd(
                    GrammarSuggestion(
                        original = match.value,
                        replacement = repl,
                        startIndex = match.range.first,
                        endIndex = match.range.last + 1,
                        reason = reason
                    )
                )
            }
        }

        // 4. Articles: "a apple" -> "an apple", "an car" -> "a car"
        for (match in ARTICLE_A_BEFORE_VOWEL.findAll(text)) {
            val article = match.groupValues[1]
            val nextWord = match.groupValues[2]
            val lowerNext = nextWord.lowercase()
            if (VOWEL_CONSONANT_SOUND_EXCEPTIONS.any { lowerNext.startsWith(it) }) continue
            if (isProtectedToken(nextWord)) continue
            val fixedArticle = if (article.first().isUpperCase()) "An" else "an"
            tryAdd(
                GrammarSuggestion(
                    original = match.value,
                    replacement = "$fixedArticle $nextWord",
                    startIndex = match.range.first,
                    endIndex = match.range.last + 1,
                    reason = "Use 'an' before a vowel sound"
                )
            )
        }
        for (match in ARTICLE_AN_BEFORE_CONSONANT.findAll(text)) {
            val article = match.groupValues[1]
            val nextWord = match.groupValues[2]
            val lowerNext = nextWord.lowercase()
            if (CONSONANT_SILENT_H_EXCEPTIONS.any { lowerNext.startsWith(it) }) continue
            if (isProtectedToken(nextWord)) continue
            val fixedArticle = if (article.first().isUpperCase()) "A" else "a"
            tryAdd(
                GrammarSuggestion(
                    original = match.value,
                    replacement = "$fixedArticle $nextWord",
                    startIndex = match.range.first,
                    endIndex = match.range.last + 1,
                    reason = "Use 'a' before a consonant sound"
                )
            )
        }

        // 5. Missing apostrophes ("dont" -> "don't")
        for (match in WORD_REGEX.findAll(text)) {
            if (isProtectedToken(match.value)) continue
            val lower = match.value.lowercase()
            val fixed = MISSING_APOSTROPHE_MAP[lower] ?: continue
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

        // 7. Sentence & newline start capitalization (skip if >= 2 chars check fails or inside protected span)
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
