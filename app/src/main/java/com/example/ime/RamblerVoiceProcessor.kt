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
    val appliedSelfCorrection: Boolean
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
        pattern = "(?i)(?:^|(?<=\\s|,|\\.|!|\\?))(?:uh+|um+|er+|erm+|ah+|hmm+|mm+)(?=$|\\s|,|\\.|!|\\?)"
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

    private val REPLACE_COMMAND_REGEX = Regex(
        pattern = "(?i)^(.+?)\\s*,?\\s*\\breplace\\s+([\\p{L}\\p{N}'\\-]+(?:\\s+[\\p{L}\\p{N}'\\-]+){0,2})\\s+with\\s+([\\p{L}\\p{N}'\\-]+(?:\\s+[\\p{L}\\p{N}'\\-]+){0,2})\\s*$"
    )

    private val SPOKEN_PUNCTUATION_RULES: List<Pair<Regex, String>> = listOf(
        Regex("(?i)\\b(?:new paragraph|next paragraph)\\b") to "\n\n",
        Regex("(?i)\\b(?:new line|next line)\\b") to "\n",
        Regex("(?i)\\bquestion mark\\b") to "?",
        Regex("(?i)\\b(?:exclamation mark|exclamation point)\\b") to "!",
        Regex("(?i)\\bsemicolon\\b") to ";",
        Regex("(?i)\\bcolon\\b") to ":",
        Regex("(?i)\\bcomma\\b") to ",",
        Regex("(?i)\\bfull stop\\b|\\bperiod\\b") to "."
    )

    private val MULTI_SPACE_REGEX = Regex("[ \\t]{2,}")
    private val SPACE_BEFORE_PUNCT_REGEX = Regex("[ \\t]+([,.!?;:])")
    private val SPACE_AROUND_NEWLINE_REGEX = Regex("[ \\t]*\\n[ \\t]*")
    private val DOUBLE_PUNCT_REGEX = Regex(",\\s*,+")
    private val LEADING_PUNCT_REGEX = Regex("^[,;:\\s]+")

    fun parseVoiceCommand(rawTranscript: String): VoiceCommandResult {
        val normalized = rawTranscript.trim().lowercase().trimEnd('.', '!', '?').replace(Regex("\\s+"), " ")
        return when {
            normalized == "delete last word" ||
                normalized == "delete previous word" ||
                normalized == "remove last word" ||
                normalized == "scratch that word" -> VoiceCommandResult(VoiceCommandType.DELETE_LAST_WORD)

            normalized == "delete last sentence" ||
                normalized == "delete previous sentence" ||
                normalized == "remove last sentence" ||
                normalized == "clear last sentence" -> VoiceCommandResult(VoiceCommandType.DELETE_LAST_SENTENCE)

            normalized == "new line" || normalized == "next line" ->
                VoiceCommandResult(VoiceCommandType.NEW_LINE)

            normalized == "new paragraph" || normalized == "next paragraph" ->
                VoiceCommandResult(VoiceCommandType.NEW_PARAGRAPH)

            normalized.startsWith("rewrite this ") ||
                normalized.startsWith("rewrite as ") ||
                normalized.startsWith("make it sound ") ||
                normalized == "rewrite this" ||
                normalized == "polish this" ->
                VoiceCommandResult(
                    type = VoiceCommandType.AI_REWRITE,
                    payload = rawTranscript.trim()
                )

            else -> VoiceCommandResult(VoiceCommandType.NONE)
        }
    }

    fun applySpokenPunctuation(input: String): String {
        var result = input
        for ((regex, symbol) in SPOKEN_PUNCTUATION_RULES) {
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
        val searchEnd = if (trimmedEnd.last() in ".!?\n") trimmedEnd.length - 2 else trimmedEnd.length - 1
        if (searchEnd < 0) return ""
        val prevBoundary = (searchEnd downTo 0).firstOrNull { trimmedEnd[it] in ".!?\n" } ?: -1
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

    fun process(rawTranscript: String, enabled: Boolean = true): String {
        return processDetailed(rawTranscript, enabled).cleanedText
    }

    fun processDetailed(rawTranscript: String, enabled: Boolean = true): RamblerProcessResult {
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
        var selfCorrected = false

        // 1. Strip hesitation fillers safely at word boundaries and track exact count
        text = FILLER_REGEX.replace(text) {
            fillersRemoved++
            " "
        }
        text = HESITATION_LIKE_REGEX.replace(text) {
            fillersRemoved++
            ", "
        }
        text = YOU_KNOW_FILLER_REGEX.replace(text) {
            fillersRemoved++
            " "
        }
        text = applySpokenPunctuation(text)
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

        // 3. Apply mid-sentence self-correction: "let's meet at 4, actually make it 5"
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

        return RamblerProcessResult(
            cleanedText = cleanupSpacing(text),
            fillersRemovedCount = fillersRemoved,
            appliedSelfCorrection = selfCorrected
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
            .replace(DOUBLE_PUNCT_REGEX, ",")
            .replace(SPACE_BEFORE_PUNCT_REGEX, "$1")
            .replace(SPACE_AROUND_NEWLINE_REGEX, "\n")
            .replace(MULTI_SPACE_REGEX, " ")
            .replace(LEADING_PUNCT_REGEX, "")
            .trim()
    }
}
