package com.example.ime

/**
 * State machine stages for the conversational voice typing engine
 * (Android SpeechRecognizer + optional Firebase AI Logic cleanup).
 */
enum class RamblerDictationStage {
    IDLE,
    LISTENING,
    REFINING,
    ERROR
}

/**
 * Actionable voice editing commands recognized directly in transcripts.
 */
enum class VoiceCommandType {
    NONE,
    DELETE_LAST_WORD,
    DELETE_LAST_SENTENCE,
    NEW_LINE,
    NEW_PARAGRAPH,
    AI_REWRITE
}

data class VoiceCommandResult(
    val type: VoiceCommandType,
    val payload: String = ""
)

/**
 * Structured output from real-time on-device conversational transcript cleanup.
 */
data class RamblerProcessResult(
    val cleanedText: String,
    val fillersRemovedCount: Int,
    val appliedSelfCorrection: Boolean,
    val removedFillers: List<String> = emptyList()
)

/**
 * Guards async AI voice polishing so it never overwrites text the user manually edited
 * while a remote Firebase AI Logic refinement call was in flight.
 */
object VoiceEditGuard {
    fun canAutoApply(snapshotBeforePolish: String, currentText: String): Boolean {
        return snapshotBeforePolish == currentText
    }
}

/**
 * Manages the screen rotation grace period for active voice dictation sessions
 * so orientation transitions do not prematurely cancel or destroy SpeechRecognizer.
 */
class VoiceRotationGraceController(
    private val graceDurationMs: Long = DEFAULT_GRACE_DURATION_MS
) {
    @Volatile
    private var graceUntilMs: Long = 0L

    fun onConfigurationChanged(isListeningOrFinishing: Boolean, nowMs: Long = System.currentTimeMillis()) {
        if (isListeningOrFinishing) {
            graceUntilMs = nowMs + graceDurationMs
        }
    }

    fun shouldPreserveSession(nowMs: Long = System.currentTimeMillis()): Boolean {
        return nowMs < graceUntilMs
    }

    fun remainingGraceMs(nowMs: Long = System.currentTimeMillis()): Long {
        return (graceUntilMs - nowMs).coerceAtLeast(0L)
    }

    fun clear() {
        graceUntilMs = 0L
    }

    companion object {
        const val DEFAULT_GRACE_DURATION_MS = 1_800L
    }
}

/**
 * Conversational voice dictation post-processor.
 *
 * Performs fast, real-time on-device cleanup for BOTH streaming partial results
 * and final transcripts before optional Firebase AI Logic refinement:
 * - Removes hesitation fillers ('uh', 'um', 'er', 'erm', 'ah', 'hmm', 'mm', hesitation ', like,', 'you know')
 * - Counts every removed filler for live UI feedback
 * - Converts spoken punctuation ("period", "comma", "question mark", "exclamation mark", etc.)
 * - Detects editing voice commands ("delete last word", "delete last sentence", "new line", "new paragraph", "rewrite this ...")
 * - Applies mid-sentence self-corrections (e.g. "let's meet at 4, actually make it 5" -> "let's meet at 5")
 * - Handles explicit voice replace commands ("... replace X with Y")
 * - Normalizes whitespace and punctuation spacing without disturbing Urdu/Arabic or other scripts.
 */
object RamblerVoiceProcessor {

    private val FILLER_REGEX = Regex(
        pattern = "(?i)(?:^|(?<=\\s|,|\\.|!|\\?|،|۔|؟))(?:uh+|um+|er+|erm+|ah+|hmm+|mm+|umm+|uhh+)(?=$|\\s|,|\\.|!|\\?|،|۔|؟)"
    )

    private val URDU_ARABIC_FILLER_REGEX = Regex(
        pattern = "(?:^|(?<=\\s|،|۔|؟|,|\\.|!|\\?))(?:امم+|اہم+|اہ+|آہ+|آه+|ہمم+|همم+)(?=$|\\s|،|۔|؟|,|\\.|!|\\?)"
    )

    private val URDU_ARABIC_DISCOURSE_FILLER_REGEX = Regex(
        pattern = "(?:،|,)\\s*(?:یعنی کہ|یعنی|مطلب یہ کہ|مطلب|يعني)\\s*(?:،|,)"
    )

    private val ROMAN_URDU_DISCOURSE_FILLER_REGEX = Regex(
        pattern = "(?i)(?:,\\s*(?:yani|yaani|matlab)\\s*,|\\b(?:yani ke|matlab ye ke)\\b)"
    )

    private val YOU_KNOW_FILLER_REGEX = Regex(
        pattern = "(?i),?\\s*\\byou know\\b\\s*,?"
    )

    private val HESITATION_LIKE_REGEX = Regex(
        pattern = "(?i),\\s*\\blike\\b\\s*,"
    )

    private val ACTUALLY_MAKE_IT_REGEX = Regex(
        pattern = "(?i)(.+?)\\s*,?\\s+(?:actually|sorry|no)\\s*,?\\s+(?:make it|make that|change it to)\\s+([^,.!?]+)"
    )

    private val NO_WAIT_REGEX = Regex(
        pattern = "(?i)^(.+?)\\b(\\S+)\\s*,?\\s+(?:no wait|wait no|i mean)\\s*,?\\s+([^,.!?]+)(.*)$"
    )

    private val URDU_CORRECTION_REGEX = Regex(
        pattern = "(.+?)\\s*[،,]?\\s+(?:نہیں رکو|بلکہ|میرا مطلب|دراصل)\\s*[،,]?\\s+([^،۔؟,.!?]+)"
    )

    private val ARABIC_CORRECTION_REGEX = Regex(
        pattern = "(.+?)\\s*[،,]?\\s+(?:لا انتظر|أقصد|اقصد|بل)\\s*[،,]?\\s+([^،۔؟,.!?]+)"
    )

    private val ROMAN_URDU_CORRECTION_REGEX = Regex(
        pattern = "(?i)(.+?)\\s*,?\\s+(?:nahi ruko|mera matlab|balkay|balki)\\s*,?\\s+([^,.!?]+)"
    )

    private val REPLACE_COMMAND_REGEX = Regex(
        pattern = "(?i)^(.+?)\\s*,?\\s*\\breplace\\s+([\\p{L}\\p{N}'\\-]+(?:\\s+[\\p{L}\\p{N}'\\-]+){0,2})\\s+with\\s+([\\p{L}\\p{N}'\\-]+(?:\\s+[\\p{L}\\p{N}'\\-]+){0,2})\\s*$"
    )

    private val ENGLISH_SPOKEN_PUNCTUATION_RULES: List<Pair<Regex, String>> = listOf(
        Regex("(?i)\\b(?:new paragraph|next paragraph)\\b") to "\n\n",
        Regex("(?i)\\b(?:new line|next line)\\b") to "\n",
        Regex("(?i)\\bquestion mark\\b") to "?",
        Regex("(?i)\\b(?:exclamation mark|exclamation point)\\b") to "!",
        Regex("(?i)\\bsemicolon\\b") to ";",
        Regex("(?i)\\bcolon\\b") to ":",
        Regex("(?i)\\bcomma\\b") to ",",
        Regex("(?i)\\bfull stop\\b|\\bperiod\\b") to "."
    )

    private val URDU_SPOKEN_PUNCTUATION_RULES: List<Pair<Regex, String>> = listOf(
        Regex("نیا پیراگراف|اگلا پیراگراف") to "\n\n",
        Regex("نئی لائن|نئ لائن|اگلی لائن") to "\n",
        Regex("سوالیہ نشان") to "؟",
        Regex("ندائیہ نشان|فجائیہ نشان") to "!",
        Regex("ختمہ|فل اسٹاپ") to "۔",
        Regex("کاما") to "،",
        Regex("سیمی کولن") to "؛",
        Regex("کولن") to ":"
    )

    private val ARABIC_SPOKEN_PUNCTUATION_RULES: List<Pair<Regex, String>> = listOf(
        Regex("فقرة جديدة|فقرة تالية") to "\n\n",
        Regex("سطر جديد|السطر التالي") to "\n",
        Regex("علامة استفهام") to "؟",
        Regex("علامة تعجب") to "!",
        Regex("فاصلة منقوطة") to "؛",
        Regex("نقطتان رأسيتان|نقطتين") to ":",
        Regex("فاصلة") to "،",
        Regex("نقطة") to "."
    )

    private val ROMAN_URDU_SPOKEN_PUNCTUATION_RULES: List<Pair<Regex, String>> = listOf(
        Regex("(?i)\\b(?:naya paragraph|agla paragraph)\\b") to "\n\n",
        Regex("(?i)\\b(?:nayi line|nai line|agli line)\\b") to "\n",
        Regex("(?i)\\b(?:sawal ka nishan|sawalia nishan)\\b") to "?",
        Regex("(?i)\\b(?:khatma)\\b") to "."
    )

    private val MULTI_SPACE_REGEX = Regex("[ \\t]{2,}")
    private val SPACE_BEFORE_PUNCT_REGEX = Regex("[ \\t]+([,.!?;:،۔؟؛])")
    private val SPACE_AROUND_NEWLINE_REGEX = Regex("[ \\t]*\\n[ \\t]*")
    private val DOUBLE_PUNCT_REGEX = Regex("[,،]\\s*[,،]+")
    private val LEADING_PUNCT_REGEX = Regex("^[,;:\\s،؛]+")

    private val SENTENCE_TERMINATORS = charArrayOf('.', '!', '?', '\n', '۔', '؟')

    private fun isUrduLanguage(languageCode: String): Boolean =
        languageCode.lowercase().startsWith("ur")

    private fun isArabicLanguage(languageCode: String): Boolean =
        languageCode.lowercase().startsWith("ar")

    private val URDU_SPECIFIC_CHARS = setOf(
        '\u067E', '\u0686', '\u0688', '\u0691', '\u0698', '\u06AF',
        '\u06BA', '\u06BE', '\u06C1', '\u06D2', '\u06D3', '\u0679'
    )

    private fun isRtlScriptPresent(text: String): Boolean =
        text.any { it in '\u0600'..'\u06FF' || it in '\u0750'..'\u077F' || it in '\uFB50'..'\uFDFF' || it in '\uFE70'..'\uFEFF' }

    private fun isUrduScriptPresent(text: String): Boolean =
        text.any { it in URDU_SPECIFIC_CHARS }

    /**
     * Prefer an explicit keyboard language. When no Urdu/Arabic locale is selected,
     * use Urdu-specific letters to distinguish Urdu from otherwise ambiguous Arabic-script text.
     */
    private fun shouldApplyUrdu(languageCode: String, text: String): Boolean {
        if (isUrduLanguage(languageCode)) return true
        if (isArabicLanguage(languageCode)) return false
        return isUrduScriptPresent(text)
    }

    private fun shouldApplyArabic(languageCode: String, text: String): Boolean {
        if (isArabicLanguage(languageCode)) return true
        if (isUrduLanguage(languageCode)) return false
        return isRtlScriptPresent(text) && !isUrduScriptPresent(text)
    }

    fun parseVoiceCommand(
        rawTranscript: String,
        languageCode: String = "en_us"
    ): VoiceCommandResult {
        val normalized = rawTranscript.trim()
            .lowercase()
            .trimEnd('.', '!', '?', '۔', '؟', '،', ',')
            .replace(Regex("\\s+"), " ")
        val isUrdu = shouldApplyUrdu(languageCode, normalized)
        val isArabic = shouldApplyArabic(languageCode, normalized)

        return when {
            // English editing commands
            normalized == "delete last word" ||
                normalized == "delete previous word" ||
                normalized == "remove last word" ||
                normalized == "scratch that word" ||
                normalized == "aakhri lafz hatao" ||
                normalized == "aakhri lafz mitao" ||
                normalized == "pichla lafz hatao" ||
                normalized == "last word delete" -> VoiceCommandResult(VoiceCommandType.DELETE_LAST_WORD)

            // Urdu / Arabic delete last word
            (isUrdu && (
                normalized == "آخری لفظ مٹاؤ" ||
                    normalized == "آخری لفظ ہٹاؤ" ||
                    normalized == "آخری لفظ حذف کرو" ||
                    normalized == "پچھلا لفظ مٹاؤ" ||
                    normalized == "پچھلا لفظ ہٹاؤ"
                )) ||
                (isArabic && (
                    normalized == "احذف الكلمة الأخيرة" ||
                        normalized == "امسح الكلمة الأخيرة" ||
                        normalized == "حذف الكلمة الأخيرة" ||
                        normalized == "احذف اخر كلمة" ||
                        normalized == "احذف آخر كلمة"
                    )) -> VoiceCommandResult(VoiceCommandType.DELETE_LAST_WORD)

            // English / Roman Urdu delete last sentence
            normalized == "delete last sentence" ||
                normalized == "delete previous sentence" ||
                normalized == "remove last sentence" ||
                normalized == "clear last sentence" ||
                normalized == "aakhri jumla hatao" ||
                normalized == "aakhri jumla mitao" ||
                normalized == "pichla jumla hatao" -> VoiceCommandResult(VoiceCommandType.DELETE_LAST_SENTENCE)

            // Urdu / Arabic delete last sentence
            (isUrdu && (
                normalized == "آخری جملہ مٹاؤ" ||
                    normalized == "آخری جملہ ہٹاؤ" ||
                    normalized == "آخری جملہ حذف کرو" ||
                    normalized == "پچھلا جملہ مٹاؤ"
                )) ||
                (isArabic && (
                    normalized == "احذف الجملة الأخيرة" ||
                        normalized == "امسح الجملة الأخيرة" ||
                        normalized == "احذف آخر جملة" ||
                        normalized == "احذف اخر جملة"
                    )) -> VoiceCommandResult(VoiceCommandType.DELETE_LAST_SENTENCE)

            // New line (EN / Roman Urdu / Urdu / Arabic)
            normalized == "new line" ||
                normalized == "next line" ||
                normalized == "nayi line" ||
                normalized == "nai line" ||
                normalized == "agli line" ||
                normalized == "نئی لائن" ||
                normalized == "نئ لائن" ||
                normalized == "اگلی لائن" ||
                normalized == "سطر جديد" ||
                normalized == "السطر التالي" -> VoiceCommandResult(VoiceCommandType.NEW_LINE)

            // New paragraph (EN / Roman Urdu / Urdu / Arabic)
            normalized == "new paragraph" ||
                normalized == "next paragraph" ||
                normalized == "naya paragraph" ||
                normalized == "agla paragraph" ||
                normalized == "نیا پیراگراف" ||
                normalized == "اگلا پیراگراف" ||
                normalized == "فقرة جديدة" ||
                normalized == "فقرة تالية" -> VoiceCommandResult(VoiceCommandType.NEW_PARAGRAPH)

            // AI rewrite (EN / Roman Urdu / Urdu / Arabic)
            normalized.startsWith("rewrite this ") ||
                normalized.startsWith("rewrite as ") ||
                normalized.startsWith("make it sound ") ||
                normalized == "rewrite this" ||
                normalized == "polish this" ||
                normalized == "ise dobara likho" ||
                normalized.startsWith("ise dobara likho ") ||
                normalized == "اسے دوبارہ لکھو" ||
                normalized.startsWith("اسے دوبارہ لکھو ") ||
                normalized == "دوبارہ لکھو" ||
                normalized == "أعد صياغة" ||
                normalized.startsWith("أعد صياغة ") ||
                normalized == "اعد صياغة" ||
                normalized.startsWith("اعد صياغة ") ->
                VoiceCommandResult(
                    type = VoiceCommandType.AI_REWRITE,
                    payload = rawTranscript.trim()
                )

            else -> VoiceCommandResult(VoiceCommandType.NONE)
        }
    }

    fun applySpokenPunctuation(
        input: String,
        languageCode: String = "en_us"
    ): String {
        var result = input
        val applyUrdu = shouldApplyUrdu(languageCode, input)
        val applyArabic = shouldApplyArabic(languageCode, input)

        if (applyUrdu) {
            for ((regex, symbol) in URDU_SPOKEN_PUNCTUATION_RULES) {
                result = regex.replace(result, symbol)
            }
        }
        if (applyArabic) {
            for ((regex, symbol) in ARABIC_SPOKEN_PUNCTUATION_RULES) {
                result = regex.replace(result, symbol)
            }
        }
        for ((regex, symbol) in ROMAN_URDU_SPOKEN_PUNCTUATION_RULES) {
            result = regex.replace(result, symbol)
        }
        for ((regex, symbol) in ENGLISH_SPOKEN_PUNCTUATION_RULES) {
            result = regex.replace(result, symbol)
        }
        return result
    }

    fun deleteLastWord(text: String): String {
        if (text.isEmpty()) return ""
        val trimmedEnd = text.trimEnd()
        if (trimmedEnd.isEmpty()) return ""
        val lastBreak = trimmedEnd.indexOfLast { it.isWhitespace() }
        return if (lastBreak < 0) "" else trimmedEnd.substring(0, lastBreak + 1)
    }

    fun deleteLastSentence(text: String): String {
        if (text.isEmpty()) return ""
        val trimmedEnd = text.trimEnd()
        if (trimmedEnd.isEmpty()) return ""
        val searchEnd = if (trimmedEnd.last() in SENTENCE_TERMINATORS) trimmedEnd.length - 2 else trimmedEnd.length - 1
        if (searchEnd < 0) return ""
        val prevBoundary = (searchEnd downTo 0).firstOrNull { trimmedEnd[it] in SENTENCE_TERMINATORS } ?: -1
        return if (prevBoundary < 0) {
            ""
        } else {
            val keep = trimmedEnd.substring(0, prevBoundary + 1)
            if (keep.endsWith('\n')) keep else "$keep "
        }
    }

    fun normalizeRmsDb(rmsdB: Float): Float {
        if (rmsdB.isNaN() || rmsdB.isInfinite()) return 0f
        return ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
    }

    fun process(
        rawTranscript: String,
        enabled: Boolean = true,
        languageCode: String = "en_us"
    ): String {
        return processDetailed(rawTranscript, enabled, languageCode).cleanedText
    }

    fun processDetailed(
        rawTranscript: String,
        enabled: Boolean = true,
        languageCode: String = "en_us"
    ): RamblerProcessResult {
        val initial = rawTranscript.trim()
        if (initial.isEmpty() || !enabled) {
            return RamblerProcessResult(
                cleanedText = initial,
                fillersRemovedCount = 0,
                appliedSelfCorrection = false
            )
        }

        var text = initial
        var fillersRemoved = 0
        val removedTokens = mutableListOf<String>()
        var selfCorrected = false
        val hasRtl = isRtlScriptPresent(initial)
        val isUrduOrArabic = isUrduLanguage(languageCode) || isArabicLanguage(languageCode) || hasRtl

        // 1. Strip hesitation fillers safely at word boundaries and track exact count + tokens
        text = FILLER_REGEX.replace(text) { match ->
            fillersRemoved++
            val token = match.value.trim().lowercase()
            if (token.isNotEmpty()) removedTokens.add(token)
            " "
        }
        if (isUrduOrArabic) {
            text = URDU_ARABIC_FILLER_REGEX.replace(text) { match ->
                fillersRemoved++
                val token = match.value.trim()
                if (token.isNotEmpty()) removedTokens.add(token)
                " "
            }
            text = URDU_ARABIC_DISCOURSE_FILLER_REGEX.replace(text) { match ->
                fillersRemoved++
                val token = match.value.trim('،', ',', ' ')
                if (token.isNotEmpty()) removedTokens.add(token)
                "، "
            }
        }
        text = ROMAN_URDU_DISCOURSE_FILLER_REGEX.replace(text) { match ->
            fillersRemoved++
            val token = match.value.trim(',', ' ').lowercase()
            if (token.isNotEmpty()) removedTokens.add(token)
            ", "
        }
        text = HESITATION_LIKE_REGEX.replace(text) {
            fillersRemoved++
            removedTokens.add("like")
            ", "
        }
        text = YOU_KNOW_FILLER_REGEX.replace(text) {
            fillersRemoved++
            removedTokens.add("you know")
            " "
        }
        text = applySpokenPunctuation(text, languageCode)
        text = cleanupSpacing(text)

        // 2. Apply explicit voice "replace X with Y" command
        val replaceMatch = REPLACE_COMMAND_REGEX.find(text)
        if (replaceMatch != null) {
            val body = replaceMatch.groupValues[1]
            val target = replaceMatch.groupValues[2].trim()
            val replacement = replaceMatch.groupValues[3].trim()
            if (target.isNotEmpty() && body.contains(target, ignoreCase = true)) {
                val targetPattern = Regex("(?i)\\b${Regex.escape(target)}\\b")
                text = if (targetPattern.containsMatchIn(body)) {
                    targetPattern.replaceFirst(body, replacement)
                } else {
                    body.replace(target, replacement, ignoreCase = true)
                }
                selfCorrected = true
            } else {
                text = body
            }
            text = cleanupSpacing(text)
        }

        // 3. Apply mid-sentence self-correction: English "let's meet at 4, actually make it 5"
        val makeItMatch = ACTUALLY_MAKE_IT_REGEX.find(text)
        if (makeItMatch != null) {
            val prefix = makeItMatch.groupValues[1].trim().trimEnd(',', ';')
            val replacement = makeItMatch.groupValues[2].trim()
            val remainder = text.substring(makeItMatch.range.last + 1)
            val updatedPrefix = replaceTrailingToken(prefix, replacement)
            text = cleanupSpacing("$updatedPrefix$remainder")
            selfCorrected = true
        }

        // 4. Apply mid-sentence "X, no wait, Y" / "X, I mean Y"
        val noWaitMatch = NO_WAIT_REGEX.find(text)
        if (noWaitMatch != null) {
            val before = noWaitMatch.groupValues[1]
            val replacement = noWaitMatch.groupValues[3].trim()
            val tail = noWaitMatch.groupValues[4]
            text = cleanupSpacing("${before.trimEnd()} $replacement$tail")
            selfCorrected = true
        }

        // 5. Apply Urdu / Arabic / Roman Urdu mid-sentence self-corrections
        if (!selfCorrected && (isUrduLanguage(languageCode) || hasRtl)) {
            val urduMatch = URDU_CORRECTION_REGEX.find(text)
            if (urduMatch != null) {
                val prefix = urduMatch.groupValues[1].trim().trimEnd('،', ',')
                val replacement = urduMatch.groupValues[2].trim()
                val remainder = text.substring(urduMatch.range.last + 1)
                val updatedPrefix = replaceTrailingToken(prefix, replacement)
                text = cleanupSpacing("$updatedPrefix$remainder")
                selfCorrected = true
            }
        }
        if (!selfCorrected && (isArabicLanguage(languageCode) || hasRtl)) {
            val arabicMatch = ARABIC_CORRECTION_REGEX.find(text)
            if (arabicMatch != null) {
                val prefix = arabicMatch.groupValues[1].trim().trimEnd('،', ',')
                val replacement = arabicMatch.groupValues[2].trim()
                val remainder = text.substring(arabicMatch.range.last + 1)
                val updatedPrefix = replaceTrailingToken(prefix, replacement)
                text = cleanupSpacing("$updatedPrefix$remainder")
                selfCorrected = true
            }
        }
        if (!selfCorrected) {
            val romanUrduMatch = ROMAN_URDU_CORRECTION_REGEX.find(text)
            if (romanUrduMatch != null) {
                val prefix = romanUrduMatch.groupValues[1].trim().trimEnd(',', ';')
                val replacement = romanUrduMatch.groupValues[2].trim()
                val remainder = text.substring(romanUrduMatch.range.last + 1)
                val updatedPrefix = replaceTrailingToken(prefix, replacement)
                text = cleanupSpacing("$updatedPrefix$remainder")
                selfCorrected = true
            }
        }

        return RamblerProcessResult(
            cleanedText = cleanupSpacing(text),
            fillersRemovedCount = fillersRemoved,
            appliedSelfCorrection = selfCorrected,
            removedFillers = removedTokens.distinct().takeLast(4)
        )
    }

    /**
     * Returns true when a transcript benefits from cloud Firebase AI Logic conversational polish
     * (punctuation, capitalization, natural phrasing, complex self-corrections).
     * Short 1-3 word commands commit instantly with zero network latency.
     */
    fun shouldUseGeminiPolish(result: RamblerProcessResult, enabled: Boolean): Boolean {
        if (!enabled) return false
        val words = result.cleanedText.split(Regex("\\s+")).filter { it.isNotBlank() }
        return words.size >= 4 || result.appliedSelfCorrection
    }

    private fun replaceTrailingToken(prefix: String, replacement: String): String {
        val trimmed = prefix.trim()
        if (trimmed.isEmpty()) return replacement
        val lastSpace = trimmed.lastIndexOf(' ')
        return if (lastSpace == -1) {
            replacement
        } else {
            val head = trimmed.substring(0, lastSpace).trimEnd()
            "$head $replacement"
        }
    }

    private fun cleanupSpacing(input: String): String {
        return input
            .replace(DOUBLE_PUNCT_REGEX) { match ->
                if (match.value.contains('،')) "،" else ","
            }
            .replace(SPACE_BEFORE_PUNCT_REGEX, "$1")
            .replace(SPACE_AROUND_NEWLINE_REGEX, "\n")
            .replace(MULTI_SPACE_REGEX, " ")
            .replace(LEADING_PUNCT_REGEX, "")
            .trim()
    }
}
