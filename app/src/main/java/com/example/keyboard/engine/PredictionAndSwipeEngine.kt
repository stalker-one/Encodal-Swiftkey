package com.example.keyboard.engine

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import com.example.data.local.SwiftKeyLocalRepository
import com.example.data.prefs.KeyRowPreset
import com.example.keyboard.model.EmojiAndGifCatalog
import com.example.keyboard.model.KeyboardLayoutScript
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

@Immutable
data class PredictionResult(
    val left: String,
    val center: String,
    val right: String,
    val emojiHint: String? = null,
    val isAutocorrectCenter: Boolean = false
)

class PredictionAndSwipeEngine(
    private val localRepo: SwiftKeyLocalRepository
) {
    private val emojiKeywordMap: Map<String, String> by lazy {
        buildMap {
            for (entry in EmojiAndGifCatalog.emojis) {
                for (kw in entry.keywords) {
                    putIfAbsent(kw, entry.emoji)
                }
            }
        }
    }
    private val coreWordsByLang: Map<String, List<String>> = mapOf(
        "en" to listOf(
            "the", "be", "to", "of", "and", "a", "in", "that", "have", "i", "it", "for", "not", "on", "with",
            "he", "as", "you", "do", "at", "this", "but", "his", "by", "from", "they", "we", "say", "her",
            "she", "or", "an", "will", "my", "one", "all", "would", "there", "their", "what", "so", "up",
            "out", "if", "about", "who", "get", "which", "go", "me", "when", "make", "can", "like", "time",
            "no", "just", "him", "know", "take", "people", "into", "year", "your", "good", "some", "could",
            "them", "see", "other", "than", "then", "now", "look", "only", "come", "its", "over", "think",
            "also", "back", "after", "use", "two", "how", "our", "work", "first", "well", "way", "even",
            "new", "want", "because", "any", "these", "give", "day", "most", "us", "hello", "hey", "hi",
            "thanks", "thank", "please", "sorry", "great", "awesome", "amazing", "happy", "love", "morning",
            "night", "today", "tomorrow", "meeting", "message", "keyboard", "swiftkey", "copilot", "smart",
            "quick", "swipe", "typing", "perfect", "ready", "going", "coffee", "lunch", "dinner", "weekend",
            "project", "design", "update", "email", "reply", "sure", "sounds", "cool", "fire", "funny",
            "friend", "family", "home", "office", "phone", "camera", "photo", "sticker", "meme", "theme"
        ),
        "es" to listOf(
            "hola", "buenos", "días", "gracias", "por", "favor", "cómo", "estás", "bien", "que", "para",
            "con", "una", "pero", "todo", "muy", "genial", "perfecto", "mañana", "hoy", "noche", "café",
            "amigo", "familia", "trabajo", "mensaje", "teclado", "rápido", "amor", "feliz", "claro", "vale"
        ),
        "fr" to listOf(
            "bonjour", "salut", "merci", "beaucoup", "oui", "non", "avec", "pour", "dans", "tout", "bien",
            "super", "génial", "demain", "aujourd'hui", "soir", "café", "ami", "famille", "travail", "clavier"
        ),
        "de" to listOf(
            "hallo", "danke", "bitte", "guten", "morgen", "abend", "super", "toll", "heute", "morgen", "mit",
            "und", "oder", "aber", "nicht", "sehr", "kaffee", "freund", "arbeit", "tastatur", "schnell"
        ),
        "pt" to listOf(
            "olá", "oi", "obrigado", "obrigada", "tudo", "bem", "bom", "dia", "noite", "com", "para", "muito",
            "ótimo", "perfeito", "amanhã", "hoje", "café", "amigo", "trabalho", "teclado", "rápido"
        ),
        "tr" to listOf(
            "merhaba", "selam", "teşekkürler", "lütfen", "günaydın", "iyiyim", "harika", "tamam", "bugün",
            "yarın", "kahve", "arkadaş", "klavye", "hızlı", "güzel", "evet", "hayır"
        ),
        "it" to listOf(
            "ciao", "grazie", "prego", "buongiorno", "buonasera", "bene", "molto", "perfetto", "domani",
            "oggi", "caffè", "amico", "lavoro", "tastiera", "veloce", "amore"
        ),
        "pl" to listOf(
            "cześć", "dziękuję", "proszę", "dobrze", "świetnie", "dzisiaj", "jutro", "kawa", "przyjaciel",
            "praca", "klawiatura", "szybko", "tak", "nie"
        )
    )

    private val nextWordStarterMap: Map<String, List<String>> = mapOf(
        "how" to listOf("are", "is", "about"),
        "are" to listOf("you", "we", "they"),
        "good" to listOf("morning", "night", "luck"),
        "thank" to listOf("you", "you!", "goodness"),
        "thanks" to listOf("so", "for", "a"),
        "see" to listOf("you", "ya", "the"),
        "sounds" to listOf("good", "great", "awesome"),
        "i" to listOf("am", "will", "love"),
        "i'm" to listOf("good", "on", "ready"),
        "on" to listOf("my", "the", "it"),
        "my" to listOf("way", "friend", "phone"),
        "let's" to listOf("go", "meet", "do"),
        "happy" to listOf("birthday", "weekend", "to"),
        "buenos" to listOf("días", "noches", "tardes"),
        "guten" to listOf("morgen", "tag", "abend"),
        "merci" to listOf("beaucoup", "pour", "bien")
    )

    private val transliterationMapByLang: Map<String, Map<String, List<String>>> = mapOf(
        "ur" to mapOf(
            "salam" to listOf("السلام", "سلام"),
            "assalam" to listOf("السلام علیکم", "السلام"),
            "alaikum" to listOf("علیکم"),
            "mein" to listOf("میں", "مین"),
            "main" to listOf("میں"),
            "aap" to listOf("آپ"),
            "ap" to listOf("آپ"),
            "tum" to listOf("تم"),
            "kya" to listOf("کیا"),
            "kaise" to listOf("کیسے", "کیسی"),
            "hai" to listOf("ہے"),
            "hain" to listOf("ہیں"),
            "hoon" to listOf("ہوں"),
            "hun" to listOf("ہوں"),
            "theek" to listOf("ٹھیک"),
            "thik" to listOf("ٹھیک"),
            "shukriya" to listOf("شکریہ"),
            "meherbani" to listOf("مہربانی"),
            "khuda" to listOf("خدا"),
            "allah" to listOf("اللہ"),
            "hafiz" to listOf("حافظ"),
            "acha" to listOf("اچھا"),
            "accha" to listOf("اچھا"),
            "haan" to listOf("ہاں"),
            "han" to listOf("ہاں"),
            "nahi" to listOf("نہیں"),
            "na" to listOf("نہ"),
            "ji" to listOf("جی"),
            "bhai" to listOf("بھائی"),
            "dost" to listOf("دوست"),
            "pyar" to listOf("پیار"),
            "dil" to listOf("دل"),
            "waqt" to listOf("وقت"),
            "aaj" to listOf("آج"),
            "kal" to listOf("کل"),
            "ghar" to listOf("گھر"),
            "kaam" to listOf("کام"),
            "naam" to listOf("نام"),
            "urdu" to listOf("اردو"),
            "pakistan" to listOf("پاکستان"),
            "subah" to listOf("صبح"),
            "raat" to listOf("رات"),
            "khush" to listOf("خوش"),
            "bohat" to listOf("بہت"),
            "bahut" to listOf("بہت"),
            "chalo" to listOf("چلو")
        ),
        "ar" to mapOf(
            "salam" to listOf("السلام", "سلام"),
            "marhaba" to listOf("مرحبا"),
            "shukran" to listOf("شكرا"),
            "afwan" to listOf("عفوا"),
            "habibi" to listOf("حبيبي"),
            "ahlan" to listOf("أهلا"),
            "yalla" to listOf("يلا"),
            "inshallah" to listOf("إن شاء الله"),
            "mashallah" to listOf("ما شاء الله"),
            "sabah" to listOf("صباح"),
            "khair" to listOf("خير"),
            "masa" to listOf("مساء"),
            "kaifa" to listOf("كيف"),
            "tamam" to listOf("تمام"),
            "ana" to listOf("أنا"),
            "anta" to listOf("أنت"),
            "naam" to listOf("نعم"),
            "la" to listOf("لا"),
            "allah" to listOf("الله")
        ),
        "hi" to mapOf(
            "namaste" to listOf("नमस्ते"),
            "namaskar" to listOf("नमस्कार"),
            "kaise" to listOf("कैसे"),
            "kya" to listOf("क्या"),
            "hai" to listOf("है"),
            "hain" to listOf("हैं"),
            "main" to listOf("मैं"),
            "mein" to listOf("में", "मैं"),
            "aap" to listOf("आप"),
            "theek" to listOf("ठीक"),
            "shukriya" to listOf("शुक्रिया"),
            "dhanyavad" to listOf("धन्यवाद"),
            "haan" to listOf("हाँ"),
            "nahi" to listOf("नहीं"),
            "dost" to listOf("दोस्त"),
            "bhai" to listOf("भाई"),
            "pyar" to listOf("प्यार"),
            "aaj" to listOf("आज"),
            "kal" to listOf("कल"),
            "ghar" to listOf("घर"),
            "naam" to listOf("नाम"),
            "bharat" to listOf("भारत"),
            "accha" to listOf("अच्छा"),
            "chalo" to listOf("चलो")
        ),
        "ru" to mapOf(
            "privet" to listOf("привет"),
            "spasibo" to listOf("спасибо"),
            "kak" to listOf("как"),
            "dela" to listOf("дела"),
            "khorosho" to listOf("хорошо"),
            "da" to listOf("да"),
            "net" to listOf("нет"),
            "poka" to listOf("пока"),
            "drug" to listOf("друг")
        )
    )

    private val keyNormalizedPositions: Map<Char, Offset> by lazy {
        val rows = listOf(
            "qwertyuiop",
            "asdfghjkl",
            "zxcvbnm"
        )
        val map = mutableMapOf<Char, Offset>()
        rows.forEachIndexed { rowIdx, row ->
            val y = (rowIdx + 0.5f) / 3f
            val offset = when (rowIdx) {
                1 -> 0.05f
                2 -> 0.14f
                else -> 0f
            }
            val span = 1f - offset * 2f
            row.forEachIndexed { colIdx, ch ->
                val x = offset + ((colIdx + 0.5f) / row.length) * span
                map[ch] = Offset(x, y)
            }
        }
        map
    }

    fun getLayoutRows(
        script: KeyboardLayoutScript,
        preset: KeyRowPreset = KeyRowPreset.AUTO
    ): List<List<String>> {
        when (preset) {
            KeyRowPreset.QWERTY -> return listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("z", "x", "c", "v", "b", "n", "m")
            )
            KeyRowPreset.QWERTZ -> return listOf(
                listOf("q", "w", "e", "r", "t", "z", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("y", "x", "c", "v", "b", "n", "m")
            )
            KeyRowPreset.AZERTY -> return listOf(
                listOf("a", "z", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("q", "s", "d", "f", "g", "h", "j", "k", "l", "m"),
                listOf("w", "x", "c", "v", "b", "n")
            )
            KeyRowPreset.COLEMAK -> return listOf(
                listOf("q", "w", "f", "p", "g", "j", "l", "u", "y"),
                listOf("a", "r", "s", "t", "d", "h", "n", "e", "i", "o"),
                listOf("z", "x", "c", "v", "b", "k", "m")
            )
            KeyRowPreset.DVORAK -> return listOf(
                listOf("'", ",", ".", "p", "y", "f", "g", "c", "r", "l"),
                listOf("a", "o", "e", "u", "i", "d", "h", "t", "n", "s"),
                listOf(";", "q", "j", "k", "x", "b", "m", "w", "v", "z")
            )
            KeyRowPreset.AUTO -> Unit
        }
        return when (script) {
            KeyboardLayoutScript.QWERTZ -> listOf(
                listOf("q", "w", "e", "r", "t", "z", "u", "i", "o", "p", "ü"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ö", "ä"),
                listOf("y", "x", "c", "v", "b", "n", "m")
            )
            KeyboardLayoutScript.AZERTY -> listOf(
                listOf("a", "z", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("q", "s", "d", "f", "g", "h", "j", "k", "l", "m"),
                listOf("w", "x", "c", "v", "b", "n")
            )
            KeyboardLayoutScript.SPANISH -> listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ñ"),
                listOf("z", "x", "c", "v", "b", "n", "m")
            )
            KeyboardLayoutScript.TURKISH -> listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "ı", "o", "p", "ğ", "ü"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ş", "i"),
                listOf("z", "x", "c", "v", "b", "n", "m", "ö", "ç")
            )
            KeyboardLayoutScript.ARABIC -> listOf(
                listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج"),
                listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"),
                listOf("ئ", "ء", "ؤ", "ر", "لا", "ى", "ة", "و", "ز", "ظ")
            )
            KeyboardLayoutScript.CYRILLIC -> listOf(
                listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х"),
                listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э"),
                listOf("я", "ч", "с", "м", "и", "т", "ь", "б", "ю")
            )
            KeyboardLayoutScript.DEVANAGARI -> listOf(
                listOf("ौ", "ै", "ा", "ी", "ू", "ब", "ह", "ग", "द", "ज", "ड"),
                listOf("ो", "े", "्", "ि", "ु", "प", "र", "क", "त", "च", "ट"),
                listOf("ॉ", "ं", "म", "न", "व", "ल", "स", "य")
            )
            KeyboardLayoutScript.KOREAN -> listOf(
                listOf("ㅂ", "ㅈ", "ㄷ", "ㄱ", "ㅅ", "ㅛ", "ㅕ", "ㅑ", "ㅐ", "ㅔ"),
                listOf("ㅁ", "ㄴ", "ㅇ", "ㄹ", "ㅎ", "ㅗ", "ㅓ", "ㅏ", "ㅣ"),
                listOf("ㅋ", "ㅌ", "ㅊ", "ㅍ", "ㅠ", "ㅜ", "ㅡ")
            )
            else -> listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("z", "x", "c", "v", "b", "n", "m")
            )
        }
    }

    suspend fun predict(
        currentToken: String,
        previousWord: String?,
        activeLanguageCodes: List<String>,
        autoCorrectEnabled: Boolean,
        transliterationEnabled: Boolean = false
    ): PredictionResult {
        val token = currentToken.trim()
        val langPrefixes = activeLanguageCodes.map { it.substringBefore("_") }.distinct()
        val lexicon = langPrefixes.flatMap { coreWordsByLang[it].orEmpty() }
            .ifEmpty { coreWordsByLang["en"].orEmpty() }

        if (token.isEmpty()) {
            val prev = previousWord?.trim()?.lowercase().orEmpty()
            val learnedNext = if (prev.isNotEmpty()) {
                localRepo.queryNextWords(prev, limit = 3).map { it.nextWord }
            } else emptyList()
            val starterNext = nextWordStarterMap[prev].orEmpty()
            val translitDefaults = if (transliterationEnabled) {
                when {
                    "ur" in langPrefixes || "ar" in langPrefixes -> listOf("السلام", "میں", "آپ")
                    "hi" in langPrefixes -> listOf("नमस्ते", "मैं", "आप")
                    else -> emptyList()
                }
            } else emptyList()
            val defaults = translitDefaults + listOf("I", "The", "Hey")
            val merged = (learnedNext + starterNext + defaults).distinct()
            val emojiHint = suggestEmoji(prev)
            return PredictionResult(
                left = merged.getOrElse(1) { "The" },
                center = merged.getOrElse(0) { "I" },
                right = merged.getOrElse(2) { "Hey" },
                emojiHint = emojiHint,
                isAutocorrectCenter = false
            )
        }

        val lower = token.lowercase()
        val translitCandidates = if (transliterationEnabled) {
            findTransliterations(lower, langPrefixes)
        } else emptyList()

        val learnedPrefixMatches = localRepo.queryLearnedPrefix(lower, limit = 6).map { it.word }
        val lexiconPrefixMatches = lexicon.filter { it.startsWith(lower) }
        val exactMatch = (learnedPrefixMatches + lexicon).firstOrNull { it.equals(lower, ignoreCase = true) }

        val fuzzyMatches = if (exactMatch == null && lower.length >= 2) {
            lexicon
                .map { candidate -> candidate to editDistance(lower, candidate) }
                .filter { (candidate, dist) ->
                    dist <= 2 && abs(candidate.length - lower.length) <= 2
                }
                .sortedBy { it.second }
                .map { it.first }
        } else emptyList()

        val candidates = (translitCandidates + learnedPrefixMatches + lexiconPrefixMatches + fuzzyMatches).distinct()

        val center = when {
            translitCandidates.isNotEmpty() -> translitCandidates.first()
            exactMatch != null -> preserveCase(token, exactMatch)
            autoCorrectEnabled && candidates.isNotEmpty() -> preserveCase(token, candidates.first())
            else -> token
        }
        val left = when {
            translitCandidates.size >= 2 -> translitCandidates[1]
            translitCandidates.isNotEmpty() -> token
            exactMatch != null || candidates.isEmpty() -> token
            else -> candidates.getOrElse(1) { token }
        }
        val right = candidates.firstOrNull { !it.equals(center, ignoreCase = true) && !it.equals(left, ignoreCase = true) }
            ?: if (translitCandidates.isNotEmpty()) token else candidates.getOrElse(2) { token }

        val emojiHint = suggestEmoji(lower)
        return PredictionResult(
            left = left,
            center = center,
            right = right,
            emojiHint = emojiHint,
            isAutocorrectCenter = (autoCorrectEnabled || translitCandidates.isNotEmpty()) && !center.equals(token, ignoreCase = true)
        )
    }

    private fun findTransliterations(lowerToken: String, langPrefixes: List<String>): List<String> {
        if (lowerToken.length < 2) return emptyList()
        val results = mutableListOf<String>()
        for (lang in langPrefixes) {
            val map = transliterationMapByLang[lang] ?: continue
            map[lowerToken]?.let { results.addAll(it) }
            if (results.isEmpty()) {
                map.entries
                    .filter { it.key.startsWith(lowerToken) }
                    .take(2)
                    .forEach { results.addAll(it.value) }
            }
        }
        return results.distinct()
    }

    suspend fun matchSwipePath(
        normalizedPoints: List<Offset>,
        activeLanguageCodes: List<String>
    ): List<String> {
        if (normalizedPoints.size < 2) return emptyList()
        val start = normalizedPoints.first()
        val end = normalizedPoints.last()
        val startChar = nearestKeyChar(start)
        val endChar = nearestKeyChar(end)

        val langPrefixes = activeLanguageCodes.map { it.substringBefore("_") }.distinct()
        val lexicon = (langPrefixes.flatMap { coreWordsByLang[it].orEmpty() } +
            localRepo.queryLearnedPrefix("", limit = 40).map { it.word })
            .distinct()
            .filter { it.length >= 2 }

        val sampledStroke = resampleStroke(normalizedPoints, 12)

        val scored = lexicon.mapNotNull { word ->
            val lower = word.lowercase().filter { it in keyNormalizedPositions }
            if (lower.length < 2) return@mapNotNull null

            val firstPos = keyNormalizedPositions[lower.first()] ?: return@mapNotNull null
            val lastPos = keyNormalizedPositions[lower.last()] ?: return@mapNotNull null

            val startDist = hypot((start.x - firstPos.x).toDouble(), (start.y - firstPos.y).toDouble())
            val endDist = hypot((end.x - lastPos.x).toDouble(), (end.y - lastPos.y).toDouble())
            if (startDist > 0.34 && lower.first() != startChar) return@mapNotNull null
            if (endDist > 0.34 && lower.last() != endChar) return@mapNotNull null

            val wordPoints = lower.mapNotNull { keyNormalizedPositions[it] }
            val sampledWord = resampleStroke(wordPoints, 12)
            var shapeError = 0.0
            for (i in sampledStroke.indices) {
                val p1 = sampledStroke[i]
                val p2 = sampledWord[i]
                shapeError += hypot((p1.x - p2.x).toDouble(), (p1.y - p2.y).toDouble())
            }
            val avgShapeError = shapeError / sampledStroke.size
            val totalScore = startDist * 1.4 + endDist * 1.4 + avgShapeError
            word to totalScore
        }.sortedBy { it.second }

        return scored.take(3).map { it.first }
    }

    private suspend fun suggestEmoji(wordLower: String): String? {
        if (wordLower.isBlank()) return null
        val learned = localRepo.queryLearnedEmojisForWord(wordLower).firstOrNull()
        if (learned != null) return learned
        return emojiKeywordMap[wordLower]
    }

    private fun nearestKeyChar(point: Offset): Char {
        return keyNormalizedPositions.minByOrNull { (_, pos) ->
            hypot((point.x - pos.x).toDouble(), (point.y - pos.y).toDouble())
        }?.key ?: 'a'
    }

    private fun resampleStroke(points: List<Offset>, count: Int): List<Offset> {
        if (points.size <= 1) return List(count) { points.firstOrNull() ?: Offset.Zero }
        return List(count) { i ->
            val t = i.toFloat() / (count - 1).coerceAtLeast(1)
            val idxFloat = t * (points.size - 1)
            val idx0 = idxFloat.toInt().coerceIn(0, points.lastIndex)
            val idx1 = (idx0 + 1).coerceIn(0, points.lastIndex)
            val frac = idxFloat - idx0
            Offset(
                x = points[idx0].x + (points[idx1].x - points[idx0].x) * frac,
                y = points[idx0].y + (points[idx1].y - points[idx0].y) * frac
            )
        }
    }

    private fun preserveCase(typed: String, suggestion: String): String {
        return when {
            typed.isNotEmpty() && typed.all { it.isUpperCase() } -> suggestion.uppercase()
            typed.firstOrNull()?.isUpperCase() == true -> suggestion.replaceFirstChar { it.uppercase() }
            else -> suggestion
        }
    }

    private fun editDistance(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = min(
                    min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[a.length][b.length]
    }
}
