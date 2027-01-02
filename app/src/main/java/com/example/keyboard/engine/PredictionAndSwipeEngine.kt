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
    val isAutocorrectCenter: Boolean = false,
    val shortcutTrigger: String? = null,
    val shortcutExpansion: String? = null,
    val isActivelyTyping: Boolean = false
)

class PredictionAndSwipeEngine(
    private val localRepo: SwiftKeyLocalRepository
) {
    @Volatile
    private var isWarmedUp: Boolean = false
    @Volatile
    private var cachedLearnedWords: List<String> = emptyList()
    @Volatile
    private var learnedPrefix1: Map<Char, List<String>> = emptyMap()
    @Volatile
    private var learnedPrefix2: Map<String, List<String>> = emptyMap()
    @Volatile
    private var blockedWordsLower: Set<String> = emptySet()
    @Volatile
    private var lastCacheRefreshMs: Long = 0L
    @Volatile
    private var lastShortcutRefreshMs: Long = 0L
    private val shortcutCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val bigramCache = java.util.concurrent.ConcurrentHashMap<String, List<String>>()
    private val emojiAffinityCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val predictionResultCache = java.util.concurrent.ConcurrentHashMap<String, PredictionResult>()

    fun isReady(): Boolean = isWarmedUp

    fun hasCachedBigram(prevWord: String?): Boolean {
        val clean = prevWord?.trim()?.lowercase().orEmpty()
        return clean.length < 2 || bigramCache.containsKey(clean)
    }

    suspend fun warmUp() {
        ensureCachesWarm()
    }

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
            "he", "as", "you", "your", "youtube", "yours", "yourself", "you're", "you've", "you'll",
            "yes", "yesterday", "yeah", "young", "year", "years",
            "do", "at", "this", "but", "his", "by", "from", "they", "we", "say", "her",
            "she", "or", "an", "will", "my", "one", "all", "would", "there", "their", "what", "so", "up",
            "out", "if", "about", "who", "get", "which", "go", "me", "when", "make", "can", "like", "time",
            "no", "just", "him", "know", "take", "people", "into", "good", "some", "could",
            "them", "see", "other", "than", "then", "now", "look", "only", "come", "its", "over", "think",
            "also", "back", "after", "use", "two", "how", "our", "work", "first", "well", "way", "even",
            "new", "want", "because", "any", "these", "give", "day", "most", "us", "hello", "hey", "hi",
            "thanks", "thank", "please", "sorry", "great", "awesome", "amazing", "happy", "love", "morning",
            "night", "evening", "afternoon", "today", "tomorrow", "meeting", "message", "keyboard", "swiftkey", "copilot", "smart",
            "quick", "swipe", "typing", "perfect", "ready", "going", "coffee", "tea", "lunch", "dinner", "weekend",
            "project", "design", "update", "email", "reply", "sure", "sounds", "cool", "fire", "funny",
            "friend", "friends", "family", "home", "house", "office", "phone", "call", "camera", "photo", "video",
            "sticker", "meme", "theme", "send", "sending", "sent", "wait", "waiting", "welcome", "help", "need",
            "start", "started", "finish", "finished", "done", "check", "checked", "share", "shared", "save", "saved",
            "open", "close", "clean", "clear", "fast", "faster", "best", "better", "nice", "fine", "okay",
            "really", "actually", "probably", "always", "never", "sometimes", "maybe", "already", "still", "here",
            "where", "why", "everything", "nothing", "something", "someone", "everyone", "anyone", "always", "right",
            "left", "center", "top", "bottom", "next", "last", "very", "much", "more", "many", "lot", "little",
            "big", "small", "long", "short", "hard", "easy", "late", "early", "busy", "free", "miss", "missed",
            "smile", "happy", "glad", "sad", "tired", "sleep", "eat", "drink", "water", "food", "money", "pay",
            "buy", "shop", "drive", "car", "bus", "train", "flight", "travel", "school", "class", "study", "book",
            "read", "write", "listen", "watch", "play", "game", "music", "song", "party", "birthday", "congrats",
            "brother", "sister", "mother", "father", "mom", "dad", "baby", "kid", "child", "boss", "team",
            "whatsapp", "instagram", "google", "android", "mobile", "screen", "internet", "wifi", "battery", "charge",
            "received", "receive", "receiving", "went", "believe", "separate", "definitely", "until", "occurred", "weird",
            "grammar", "sentence", "spelling", "address", "different", "important", "imagine", "available", "recommend", "experience",
            "remember", "question", "answer", "through", "though", "thought", "enough", "almost", "they're", "cannot",
            "didn't", "doesn't", "wasn't", "weren't", "isn't", "aren't", "don't", "can't", "won't", "i'm", "i've", "i'll",
            "that's", "what's", "let's", "it's", "he's", "she's", "we're", "they've", "messages", "received", "corrected", "explanation",
            "positive", "possible", "possibly", "position", "post", "poster", "posted", "posting", "power", "point", "popular", "problem",
            "program", "progress", "profile", "promise", "protect", "public", "person", "personal", "picture", "present", "pretty", "price",
            "print", "privacy", "private", "process", "produce", "product", "provide", "purpose", "plan", "plans", "place", "please"
        ).distinct(),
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
        ),
        "ur" to listOf(
            "السلام", "علیکم", "سلام", "ہیلو", "شکریہ", "آپ", "تم", "ہم", "وہ", "میں", "مجھے", "میرا", "آپ کا",
            "کیا", "کیسے", "کیسی", "ہیں", "ہے", "ہوں", "تھا", "تھی", "تھے", "ہو", "گا", "گی", "گے",
            "ٹھیک", "اچھا", "بہت", "خوب", "ہاں", "جی", "نہیں", "نہ", "ضرور", "ابھی", "پھر", "بھی", "اور",
            "دوست", "بھائی", "بہن", "ماں", "والد", "خاندان", "گھر", "دفتر", "اسکول", "کام",
            "وقت", "دن", "آج", "کل", "صبح", "شام", "رات", "محبت", "پیار", "خوش", "اداس", "مدد",
            "پانی", "کھانا", "چائے", "کافی", "نام", "کہاں", "کب", "کیوں", "کون", "کیسا", "کتنا",
            "پاکستان", "اردو", "انگریزی", "زبان", "فون", "پیغام", "ملاقات", "تصویر", "تیار", "تیز",
            "خوبصورت", "لاجواب", "شاندار", "بہترین", "زبردست", "خدا حافظ", "انشاءاللہ",
            "ماشاءاللہ", "الحمدللہ", "جزاک اللہ", "معاف کیجیے", "براہ کرم", "خوش آمدید", "پلیز", "اوکے"
        )
    )

    private val prefix1ByLang: Map<String, Map<Char, List<String>>> by lazy {
        coreWordsByLang.mapValues { (_, words) ->
            words.groupBy { it.firstOrNull()?.lowercaseChar() ?: '\u0000' }
        }
    }

    private val prefix2ByLang: Map<String, Map<String, List<String>>> by lazy {
        coreWordsByLang.mapValues { (_, words) ->
            words.filter { it.length >= 2 }.groupBy { it.substring(0, 2).lowercase() }
        }
    }

    private val lengthBucketByLang: Map<String, Map<Int, List<String>>> by lazy {
        coreWordsByLang.mapValues { (_, words) ->
            words.groupBy { it.length }
        }
    }

    private val englishFrequencyRank: Map<String, Int> by lazy {
        coreWordsByLang["en"].orEmpty()
            .mapIndexed { idx, w -> w.lowercase() to idx }
            .toMap()
    }

    private val commonTypoCorrections: Map<String, String> = mapOf(
        "teh" to "the",
        "hte" to "the",
        "im" to "I'm",
        "ive" to "I've",
        "dont" to "don't",
        "cant" to "can't",
        "wont" to "won't",
        "didnt" to "didn't",
        "doesnt" to "doesn't",
        "isnt" to "isn't",
        "arent" to "aren't",
        "wasnt" to "wasn't",
        "werent" to "weren't",
        "youre" to "you're",
        "youve" to "you've",
        "youll" to "you'll",
        "theyre" to "they're",
        "thats" to "that's",
        "whats" to "what's",
        "lets" to "let's",
        "bcz" to "because",
        "plz" to "please",
        "thx" to "thanks",
        "recieved" to "received",
        "recieve" to "receive",
        "recieving" to "receiving",
        "mesage" to "message",
        "messege" to "message",
        "messge" to "message",
        "thier" to "their",
        "seperate" to "separate",
        "definately" to "definitely",
        "untill" to "until",
        "occured" to "occurred",
        "occurence" to "occurrence",
        "wierd" to "weird",
        "becuase" to "because",
        "beacuse" to "because",
        "tommorow" to "tomorrow",
        "tomorow" to "tomorrow",
        "freind" to "friend",
        "beleive" to "believe",
        "adress" to "address",
        "acommodate" to "accommodate",
        "langauge" to "language",
        "keybaord" to "keyboard",
        "shcool" to "school",
        "yestarday" to "yesterday",
        "yesterady" to "yesterday",
        "grammer" to "grammar",
        "sentance" to "sentence",
        "speling" to "spelling",
        "wich" to "which",
        "woudl" to "would",
        "shoudl" to "should",
        "coudl" to "could",
        "taht" to "that",
        "waht" to "what",
        "jsut" to "just",
        "knwo" to "know",
        "liek" to "like",
        "mkae" to "make",
        "tiem" to "time",
        "wehn" to "when",
        "htis" to "this",
        "tihs" to "this",
        "nad" to "and",
        "adn" to "and",
        "diferent" to "different",
        "importent" to "important",
        "availabe" to "available",
        "recomend" to "recommend",
        "experiance" to "experience",
        "remembr" to "remember",
        "queston" to "question",
        "answr" to "answer",
        "thruogh" to "through",
        "enogh" to "enough",
        "almst" to "almost"
    )

    private val romanUrduWords: List<String> = listOf(
        "salam", "assalam", "alaikum", "kya", "haal", "hai", "hain", "kaise", "kaisi", "aap",
        "main", "mein", "hum", "tum", "theek", "thik", "hoon", "hun", "achha", "acha",
        "bohat", "bahut", "shukriya", "meherbani", "bhai", "behen", "dost", "yaar", "ghar",
        "kaam", "abhi", "phir", "kal", "aaj", "zaroor", "bilkul", "matlab", "samajh", "baat",
        "waqt", "khuda", "hafiz", "inshallah", "mashallah", "alhamdulillah", "jazakallah",
        "subah", "shaam", "raat", "chai", "khana", "paani", "pyar", "dil", "khush", "mubarak",
        "chalo", "batao", "suno", "dekho", "karo", "raha", "rahi", "rahe", "mera", "meri",
        "mere", "tera", "aapka", "hamara", "sab", "kuch", "nahi", "haan", "ji", "kyun",
        "kahan", "kaun", "kab", "kitna", "milte", "chalte", "socho", "bhejo", "madad",
        "waqai", "behtareen", "zabardast", "shandar", "assalamualaikum", "khair", "dua", "ameen"
    )

    private val bilingualWordMapByLang: Map<String, Map<String, String>> = mapOf(
        "ur" to mapOf(
            "hello" to "ہیلو",
            "hi" to "سلام",
            "hey" to "ہیلو",
            "thanks" to "شکریہ",
            "thank" to "شکریہ",
            "sorry" to "معاف کیجیے",
            "please" to "براہ کرم",
            "yes" to "ہاں",
            "no" to "نہیں",
            "ok" to "ٹھیک ہے",
            "okay" to "ٹھیک ہے",
            "good" to "اچھا",
            "great" to "زبردست",
            "awesome" to "شاندار",
            "amazing" to "لاجواب",
            "bad" to "برا",
            "morning" to "صبح",
            "evening" to "شام",
            "night" to "رات",
            "today" to "آج",
            "tomorrow" to "کل",
            "yesterday" to "کل",
            "now" to "اب",
            "later" to "بعد میں",
            "soon" to "جلد",
            "time" to "وقت",
            "day" to "دن",
            "week" to "ہفتہ",
            "month" to "مہینہ",
            "year" to "سال",
            "how" to "کیسے",
            "what" to "کیا",
            "where" to "کہاں",
            "when" to "کب",
            "why" to "کیوں",
            "who" to "کون",
            "i" to "میں",
            "me" to "مجھے",
            "my" to "میرا",
            "you" to "آپ",
            "your" to "آپ کا",
            "we" to "ہم",
            "they" to "وہ",
            "love" to "محبت",
            "like" to "پسند",
            "friend" to "دوست",
            "family" to "خاندان",
            "brother" to "بھائی",
            "sister" to "بہن",
            "mother" to "ماں",
            "father" to "والد",
            "home" to "گھر",
            "house" to "گھر",
            "work" to "کام",
            "office" to "دفتر",
            "school" to "اسکول",
            "water" to "پانی",
            "food" to "کھانا",
            "coffee" to "کافی",
            "tea" to "چائے",
            "lunch" to "دوپہر کا کھانا",
            "dinner" to "رات کا کھانا",
            "happy" to "خوش",
            "sad" to "اداس",
            "ready" to "تیار",
            "help" to "مدد",
            "come" to "آؤ",
            "go" to "جاؤ",
            "going" to "جا رہا",
            "wait" to "رکو",
            "look" to "دیکھو",
            "think" to "سوچو",
            "know" to "جانتا",
            "want" to "چاہیے",
            "give" to "دو",
            "take" to "لو",
            "make" to "بناؤ",
            "new" to "نیا",
            "old" to "پرانا",
            "big" to "بڑا",
            "small" to "چھوٹا",
            "quick" to "تیز",
            "fast" to "تیز",
            "nice" to "اچھا",
            "cool" to "زبردست",
            "funny" to "مزاحیہ",
            "beautiful" to "خوبصورت",
            "peace" to "امن",
            "welcome" to "خوش آمدید",
            "bye" to "خدا حافظ",
            "goodbye" to "خدا حافظ",
            "name" to "نام",
            "phone" to "فون",
            "message" to "پیغام",
            "email" to "ای میل",
            "photo" to "تصویر",
            "camera" to "کیمرہ",
            "keyboard" to "کی بورڈ",
            "language" to "زبان",
            "urdu" to "اردو",
            "english" to "انگریزی",
            "pakistan" to "پاکستان",
            "allah" to "اللہ",
            "god" to "اللہ",
            "meeting" to "ملاقات",
            "project" to "منصوبہ",
            "update" to "اپ ڈیٹ",
            "design" to "ڈیزائن",
            "weekend" to "ہفتے کا آخر",
            "sure" to "ضرور",
            "perfect" to "بہترین",
            "send" to "بھیجیں",
            "call" to "کال",
            "video" to "ویڈیو",
            "youtube" to "یوٹیوب",
            "yours" to "آپ کا",
            "miss" to "یاد",
            "sleep" to "نیند",
            "busy" to "مصروف",
            "free" to "فارغ",
            "need" to "ضرورت",
            "right" to "صحیح",
            "done" to "ہو گیا",
            "best" to "بہترین",
            "better" to "بہتر",
            "happy birthday" to "سالگرہ مبارک",
            "congrats" to "مبارک ہو",
            "money" to "پیسے",
            "weather" to "موسم",
            "travel" to "سفر",
            "book" to "کتاب",
            "music" to "موسیقی",
            "game" to "کھیل",
            "story" to "کہانی"
        ),
        "es" to mapOf(
            "hello" to "hola", "hi" to "hola", "thanks" to "gracias", "thank" to "gracias",
            "sorry" to "perdón", "please" to "por favor", "yes" to "sí", "no" to "no",
            "good" to "bueno", "morning" to "mañana", "night" to "noche", "love" to "amor",
            "friend" to "amigo", "family" to "familia", "home" to "casa", "work" to "trabajo",
            "water" to "agua", "food" to "comida", "time" to "tiempo", "today" to "hoy",
            "tomorrow" to "mañana", "happy" to "feliz", "welcome" to "bienvenido", "bye" to "adiós",
            "help" to "ayuda", "name" to "nombre", "how" to "cómo", "what" to "qué"
        ),
        "ar" to mapOf(
            "hello" to "مرحبا", "hi" to "أهلا", "thanks" to "شكرا", "thank" to "شكرا",
            "sorry" to "آسف", "please" to "من فضلك", "yes" to "نعم", "no" to "لا",
            "good" to "جيد", "morning" to "صباح", "night" to "ليلة", "love" to "حب",
            "friend" to "صديق", "family" to "عائلة", "home" to "بيت", "work" to "عمل",
            "water" to "ماء", "food" to "طعام", "time" to "وقت", "today" to "اليوم",
            "tomorrow" to "غدا", "happy" to "سعيد", "welcome" to "أهلا وسهلا", "bye" to "مع السلامة",
            "help" to "مساعدة", "name" to "اسم", "how" to "كيف", "what" to "ماذا"
        ),
        "hi" to mapOf(
            "hello" to "नमस्ते", "hi" to "नमस्ते", "thanks" to "धन्यवाद", "thank" to "धन्यवाद",
            "sorry" to "माफ़ करें", "please" to "कृपया", "yes" to "हाँ", "no" to "नहीं",
            "good" to "अच्छा", "morning" to "सुबह", "night" to "रात", "love" to "प्यार",
            "friend" to "दोस्त", "family" to "परिवार", "home" to "घर", "work" to "काम",
            "water" to "पानी", "food" to "खाना", "time" to "समय", "today" to "आज",
            "tomorrow" to "कल", "happy" to "खुश", "welcome" to "स्वागत", "bye" to "अलविदा",
            "help" to "मदद", "name" to "नाम", "how" to "कैसे", "what" to "क्या"
        ),
        "fr" to mapOf(
            "hello" to "bonjour", "hi" to "salut", "thanks" to "merci", "sorry" to "pardon",
            "please" to "s'il vous plaît", "yes" to "oui", "no" to "non", "good" to "bon",
            "morning" to "matin", "night" to "nuit", "love" to "amour", "friend" to "ami",
            "water" to "eau", "food" to "nourriture", "today" to "aujourd'hui", "tomorrow" to "demain",
            "happy" to "heureux", "welcome" to "bienvenue", "bye" to "au revoir", "help" to "aide"
        ),
        "de" to mapOf(
            "hello" to "hallo", "hi" to "hallo", "thanks" to "danke", "sorry" to "entschuldigung",
            "please" to "bitte", "yes" to "ja", "no" to "nein", "good" to "gut",
            "morning" to "morgen", "night" to "nacht", "love" to "liebe", "friend" to "freund",
            "water" to "wasser", "food" to "essen", "today" to "heute", "tomorrow" to "morgen",
            "happy" to "glücklich", "welcome" to "willkommen", "bye" to "tschüss", "help" to "hilfe"
        ),
        "tr" to mapOf(
            "hello" to "merhaba", "hi" to "selam", "thanks" to "teşekkürler", "sorry" to "özür",
            "please" to "lütfen", "yes" to "evet", "no" to "hayır", "good" to "iyi",
            "morning" to "sabah", "night" to "gece", "love" to "aşk", "friend" to "arkadaş",
            "water" to "su", "food" to "yemek", "today" to "bugün", "tomorrow" to "yarın",
            "happy" to "mutlu", "welcome" to "hoş geldiniz", "bye" to "hoşça kal", "help" to "yardım"
        ),
        "pt" to mapOf(
            "hello" to "olá", "hi" to "oi", "thanks" to "obrigado", "sorry" to "desculpa",
            "please" to "por favor", "yes" to "sim", "no" to "não", "good" to "bom",
            "morning" to "manhã", "night" to "noite", "love" to "amor", "friend" to "amigo",
            "water" to "água", "food" to "comida", "today" to "hoje", "tomorrow" to "amanhã",
            "happy" to "feliz", "welcome" to "bem-vindo", "bye" to "tchau", "help" to "ajuda"
        ),
        "it" to mapOf(
            "hello" to "ciao", "hi" to "ciao", "thanks" to "grazie", "sorry" to "scusa",
            "please" to "per favore", "yes" to "sì", "no" to "no", "good" to "buono",
            "morning" to "mattina", "night" to "notte", "love" to "amore", "friend" to "amico",
            "water" to "acqua", "food" to "cibo", "today" to "oggi", "tomorrow" to "domani",
            "happy" to "felice", "welcome" to "benvenuto", "bye" to "arrivederci", "help" to "aiuto"
        ),
        "ru" to mapOf(
            "hello" to "привет", "hi" to "привет", "thanks" to "спасибо", "sorry" to "извини",
            "please" to "пожалуйста", "yes" to "да", "no" to "нет", "good" to "хорошо",
            "morning" to "утро", "night" to "ночь", "love" to "любовь", "friend" to "друг",
            "water" to "вода", "food" to "еда", "today" to "сегодня", "tomorrow" to "завтра",
            "happy" to "счастливый", "welcome" to "добро пожаловать", "bye" to "пока", "help" to "помощь"
        )
    )

    private val reverseNativeToEnglishMap: Map<String, String> by lazy {
        buildMap {
            for ((_, langMap) in bilingualWordMapByLang) {
                for ((eng, nativeWord) in langMap) {
                    putIfAbsent(nativeWord.lowercase(), eng.replaceFirstChar { it.uppercase() })
                }
            }
        }
    }

    private val nextWordStarterMap: Map<String, List<String>> = mapOf(
        "how" to listOf("are", "is", "about"),
        "are" to listOf("you", "we", "they"),
        "you" to listOf("are", "can", "know"),
        "your" to listOf("name", "message", "time"),
        "do" to listOf("you", "not", "it"),
        "can" to listOf("you", "we", "i"),
        "what" to listOf("is", "are", "about"),
        "where" to listOf("are", "is", "did"),
        "good" to listOf("morning", "night", "luck"),
        "thank" to listOf("you", "you!", "goodness"),
        "thanks" to listOf("so", "for", "a"),
        "see" to listOf("you", "soon", "tomorrow"),
        "sounds" to listOf("good", "great", "awesome"),
        "i" to listOf("am", "have", "will"),
        "i'm" to listOf("good", "on", "ready"),
        "on" to listOf("my", "the", "it"),
        "my" to listOf("way", "friend", "phone"),
        "let's" to listOf("go", "meet", "do"),
        "let" to listOf("me", "us", "know"),
        "please" to listOf("send", "let", "check"),
        "check" to listOf("your", "this", "out"),
        "love" to listOf("you", "it", "this"),
        "miss" to listOf("you", "it", "that"),
        "call" to listOf("me", "you", "back"),
        "send" to listOf("me", "it", "the"),
        "need" to listOf("to", "help", "you"),
        "want" to listOf("to", "you", "some"),
        "have" to listOf("a", "to", "you"),
        "will" to listOf("be", "do", "call"),
        "it" to listOf("is", "was", "will"),
        "that" to listOf("is", "was", "would"),
        "this" to listOf("is", "morning", "week"),
        "happy" to listOf("birthday", "weekend", "to"),
        "buenos" to listOf("días", "noches", "tardes"),
        "guten" to listOf("morgen", "tag", "abend"),
        "merci" to listOf("beaucoup", "pour", "bien"),
        "السلام" to listOf("علیکم", "دوست", "کیسے"),
        "کیا" to listOf("حال", "ہو", "بات"),
        "آپ" to listOf("کیسے", "کا", "کہاں"),
        "میں" to listOf("ٹھیک", "ابھی", "گھر"),
        "ٹھیک" to listOf("ہوں", "ہے", "تھا"),
        "assalam" to listOf("alaikum", "o", "bhai"),
        "salam" to listOf("bhai", "dost", "kaise"),
        "alaikum" to listOf("kaise", "kya", "bhai"),
        "kya" to listOf("haal", "baat", "hua"),
        "haal" to listOf("hai", "hain", "chal"),
        "kaise" to listOf("ho", "hain", "aap"),
        "theek" to listOf("hoon", "hai", "tha"),
        "bohat" to listOf("shukriya", "achha", "khub"),
        "bahut" to listOf("shukriya", "achha", "khub"),
        "aap" to listOf("kaise", "kahan", "ka"),
        "main" to listOf("theek", "abhi", "ghar"),
        "khuda" to listOf("hafiz")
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
            "hello" to listOf("ہیلو", "سلام"),
            "thanks" to listOf("شکریہ"),
            "sorry" to listOf("معاف کیجیے"),
            "welcome" to listOf("خوش آمدید"),
            "bye" to listOf("خدا حافظ"),
            "chalo" to listOf("چلو"),
            "tumhara" to listOf("تمہارا"),
            "mera" to listOf("میرا"),
            "hamara" to listOf("ہمارا"),
            "sab" to listOf("سب"),
            "kuch" to listOf("کچھ"),
            "abhi" to listOf("ابھی"),
            "phir" to listOf("پھر"),
            "kahan" to listOf("کہاں"),
            "kyun" to listOf("کیوں"),
            "kaun" to listOf("کون"),
            "kab" to listOf("کب"),
            "mashallah" to listOf("ماشاءاللہ"),
            "inshallah" to listOf("انشاءاللہ"),
            "alhamdulillah" to listOf("الحمدللہ"),
            "jazakallah" to listOf("جزاک اللہ"),
            "behtareen" to listOf("بہترین"),
            "zabardast" to listOf("زبردست"),
            "shandar" to listOf("شاندار"),
            "mohabbat" to listOf("محبت"),
            "paigham" to listOf("پیغام"),
            "zaroor" to listOf("ضرور"),
            "madad" to listOf("مدد"),
            "paani" to listOf("پانی"),
            "khana" to listOf("کھانا"),
            "chai" to listOf("چائے"),
            "duniya" to listOf("دنیا"),
            "waqai" to listOf("واقعی"),
            "mubarak" to listOf("مبارک")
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
            KeyboardLayoutScript.URDU -> listOf(
                listOf("ق", "و", "ع", "ر", "ت", "ے", "ء", "ی", "ہ", "پ"),
                listOf("ا", "س", "د", "ف", "گ", "ھ", "ج", "ک", "ل"),
                listOf(";", "-", "ز", "ش", "چ", "ط", "ب", "ن", "م")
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

    fun setBlockedWords(words: Set<String>) {
        val normalized = words.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        if (normalized != blockedWordsLower) {
            blockedWordsLower = normalized
            predictionResultCache.clear()
        }
    }

    fun blockWord(word: String) {
        val clean = word.trim().lowercase()
        if (clean.isEmpty()) return
        blockedWordsLower = blockedWordsLower + clean
        predictionResultCache.clear()
        cachedLearnedWords = cachedLearnedWords.filterNot { it.equals(clean, ignoreCase = true) }
        bigramCache.forEach { (k, list) ->
            val filtered = list.filterNot { it.equals(clean, ignoreCase = true) }
            if (filtered.size != list.size) {
                bigramCache[k] = filtered
            }
        }
    }

    private fun isBlocked(word: String): Boolean {
        val clean = word.trim().lowercase()
        return clean.isNotEmpty() && clean in blockedWordsLower
    }

    fun noteEmojiUsed(emoji: String, precedingWord: String?) {
        val trigger = precedingWord?.trim()?.lowercase().takeUnless { it.isNullOrBlank() } ?: "_general_"
        emojiAffinityCache[trigger] = emoji
        predictionResultCache.clear()
    }

    fun invalidateLearnedCache() {
        // Cloud imports and database learning must become visible immediately, not after
        // the old 15-second cache window. Force the next suspend prediction to rebuild indexes.
        isWarmedUp = false
        cachedLearnedWords = emptyList()
        learnedPrefix1 = emptyMap()
        learnedPrefix2 = emptyMap()
        lastCacheRefreshMs = 0L
        lastShortcutRefreshMs = 0L
        bigramCache.clear()
        emojiAffinityCache.clear()
        predictionResultCache.clear()
    }

    fun invalidateShortcutsCache() {
        lastShortcutRefreshMs = 0L
        predictionResultCache.clear()
    }

    suspend fun notifyBulkVocabularyImported() {
        invalidateLearnedCache()
        ensureCachesWarm()
    }

    private fun rebuildLearnedIndexes(words: List<String>) {
        if (words.isEmpty()) {
            learnedPrefix1 = emptyMap()
            learnedPrefix2 = emptyMap()
            return
        }
        val p1 = HashMap<Char, MutableList<String>>(64)
        val p2 = HashMap<String, MutableList<String>>(512)
        for (w in words) {
            val lower = w.lowercase()
            if (lower.isEmpty()) continue
            val firstList = p1.getOrPut(lower[0]) { ArrayList(12) }
            if (firstList.size < 40) firstList.add(w)
            if (lower.length >= 2) {
                val two = lower.substring(0, 2)
                val secondList = p2.getOrPut(two) { ArrayList(8) }
                if (secondList.size < 24) secondList.add(w)
            }
        }
        learnedPrefix1 = p1
        learnedPrefix2 = p2
    }

    fun noteLearnedWord(word: String, previousWord: String? = null) {
        val clean = word.trim()
        if (clean.isEmpty() || (clean.length < 2 && !clean.all(Char::isDigit)) || isBlocked(clean)) return
        val existing = cachedLearnedWords
        if (existing.isEmpty() || !existing.first().equals(clean, ignoreCase = false)) {
            val next = ArrayList<String>(minOf(existing.size + 1, 2000))
            next.add(clean)
            for (item in existing) {
                if (!item.equals(clean, ignoreCase = true)) {
                    next.add(item)
                    if (next.size >= 2000) break
                }
            }
            cachedLearnedWords = next
            val lower = clean.lowercase()
            val p1Copy = HashMap(learnedPrefix1)
            val c1 = lower[0]
            p1Copy[c1] = (listOf(clean) + p1Copy[c1].orEmpty().filterNot { it.equals(clean, ignoreCase = true) }).take(40)
            learnedPrefix1 = p1Copy
            if (lower.length >= 2) {
                val p2Copy = HashMap(learnedPrefix2)
                val key2 = lower.substring(0, 2)
                p2Copy[key2] = (listOf(clean) + p2Copy[key2].orEmpty().filterNot { it.equals(clean, ignoreCase = true) }).take(24)
                learnedPrefix2 = p2Copy
            }
        }
        val prev = previousWord?.trim()?.lowercase()
        if (!prev.isNullOrBlank() && prev.length >= 2) {
            val prevNext = bigramCache[prev].orEmpty()
            val updated = (listOf(clean) + prevNext.filterNot { it.equals(clean, ignoreCase = true) }).take(4)
            bigramCache[prev] = updated
        }
        predictionResultCache.clear()
    }

    private suspend fun ensureCachesWarm() {
        // Pre-warm lazy in-memory prediction indexes on background thread before first tap
        prefix1ByLang.size
        prefix2ByLang.size
        lengthBucketByLang.size
        englishFrequencyRank.size
        emojiKeywordMap.size
        keyNormalizedPositions.size

        val now = System.currentTimeMillis()
        var changed = false
        if (now - lastCacheRefreshMs > 15000L) {
            val loadedWords = localRepo.queryLearnedPrefix("", limit = 10_000)
                .map { it.word }
                .filterNot { isBlocked(it) }
            cachedLearnedWords = loadedWords
            rebuildLearnedIndexes(loadedWords)
            val emojiRows = localRepo.getAllEmojiAffinities()
            emojiAffinityCache.clear()
            emojiRows.forEach { entity ->
                emojiAffinityCache.putIfAbsent(entity.triggerWordLower, entity.emoji)
            }
            lastCacheRefreshMs = now
            changed = true
        }
        if (now - lastShortcutRefreshMs > 15000L) {
            val shortcuts = localRepo.getAllTextShortcuts()
            shortcutCache.clear()
            shortcuts.forEach { shortcutCache[it.triggerLower] = it.expandedText }
            lastShortcutRefreshMs = now
            changed = true
        }
        if (changed) {
            predictionResultCache.clear()
        }
        isWarmedUp = true
    }

    suspend fun predict(
        currentToken: String,
        previousWord: String?,
        activeLanguageCodes: List<String>,
        autoCorrectEnabled: Boolean,
        transliterationEnabled: Boolean = false,
        currentLanguageCode: String = activeLanguageCodes.firstOrNull() ?: "en_us"
    ): PredictionResult {
        ensureCachesWarm()
        val token = currentToken.trim()
        if (token.isEmpty()) {
            val prev = previousWord?.trim()?.lowercase().orEmpty()
            if (prev.length >= 2 && bigramCache[prev] == null) {
                val dbNext = localRepo.queryNextWords(prev, limit = 3).map { it.nextWord }
                if (bigramCache.size > 160) bigramCache.clear()
                bigramCache[prev] = dbNext
            }
        }
        return predictFast(
            currentToken = currentToken,
            previousWord = previousWord,
            activeLanguageCodes = activeLanguageCodes,
            autoCorrectEnabled = autoCorrectEnabled,
            transliterationEnabled = transliterationEnabled,
            currentLanguageCode = currentLanguageCode
        )
    }

    fun predictFast(
        currentToken: String,
        previousWord: String?,
        activeLanguageCodes: List<String>,
        autoCorrectEnabled: Boolean,
        transliterationEnabled: Boolean = false,
        currentLanguageCode: String = activeLanguageCodes.firstOrNull() ?: "en_us"
    ): PredictionResult {
        val token = currentToken.trim()
        val prev = previousWord?.trim()?.lowercase().orEmpty()
        val cacheKey = buildString(64) {
            append(token).append('|').append(prev).append('|')
            append(currentLanguageCode).append('|')
            append(if (autoCorrectEnabled) '1' else '0')
            append(if (transliterationEnabled) '1' else '0').append('|')
            activeLanguageCodes.forEach { append(it).append(',') }
        }
        predictionResultCache[cacheKey]?.let { return it }

        val langPrefixes = activeLanguageCodes.map { it.substringBefore("_").lowercase() }.distinct()
        val primaryPrefix = currentLanguageCode.substringBefore("_").lowercase()
        val secondaryPrefixes = langPrefixes.filter { it != primaryPrefix }

        val result = if (token.isEmpty()) {
            predictNextWordFast(prev, primaryPrefix, secondaryPrefixes)
        } else {
            predictActiveTokenFast(token, primaryPrefix, secondaryPrefixes, langPrefixes, autoCorrectEnabled, transliterationEnabled)
        }

        if (predictionResultCache.size > 320) {
            predictionResultCache.clear()
        }
        predictionResultCache[cacheKey] = result
        return result
    }

    private fun predictNextWordFast(
        prev: String,
        primaryPrefix: String,
        secondaryPrefixes: List<String>
    ): PredictionResult {
        val learnedNext = if (prev.length >= 2) bigramCache[prev].orEmpty() else emptyList()
        val starterNext = nextWordStarterMap[prev].orEmpty()
        val secondaryStarter = secondaryPrefixes.mapNotNull { sec ->
            when (sec) {
                "ur", "ar" -> "السلام"
                "hi" -> "नमस्ते"
                "es" -> "Hola"
                "fr" -> "Bonjour"
                "de" -> "Hallo"
                "tr" -> "Merhaba"
                "pt" -> "Olá"
                "it" -> "Ciao"
                "ru" -> "Привет"
                else -> coreWordsByLang[sec]?.firstOrNull()?.replaceFirstChar { it.uppercase() }
            }
        }.firstOrNull()
        val primaryDefaults = when (primaryPrefix) {
            "ur", "ar" -> listOf("السلام", "میں", "آپ")
            "hi" -> listOf("नमस्ते", "मैं", "आप")
            else -> listOf("I", "The", "Hey")
        }
        val merged = ArrayList<String>(8)
        fun addUnique(list: List<String>) {
            for (w in list) {
                if (!isBlocked(w) && merged.none { it.equals(w, ignoreCase = true) }) {
                    merged.add(w)
                }
            }
        }
        addUnique(learnedNext)
        addUnique(starterNext)
        addUnique(primaryDefaults)
        if (merged.isEmpty()) {
            addUnique(listOf("I", "The", "Hey"))
        }

        val emojiHint = suggestEmoji(prev)
        val rightSlot = if (secondaryStarter != null &&
            !isBlocked(secondaryStarter) &&
            !secondaryStarter.equals(merged.getOrElse(0) { "" }, ignoreCase = true) &&
            !secondaryStarter.equals(merged.getOrElse(1) { "" }, ignoreCase = true)
        ) {
            secondaryStarter
        } else {
            merged.getOrElse(2) { "Hey" }
        }
        val deduped = ArrayList<String>(3)
        for (item in listOf(merged.getOrElse(1) { "The" }, merged.getOrElse(0) { "I" }, rightSlot)) {
            if (item.isNotBlank() && deduped.none { it.equals(item, ignoreCase = true) }) {
                deduped.add(item)
            }
        }
        val finalCenter = deduped.getOrElse(1) { merged.getOrElse(0) { "I" } }
        val finalLeft = deduped.getOrElse(0) { "" }.takeUnless { it.equals(finalCenter, ignoreCase = true) }.orEmpty()
        val finalRight = deduped.getOrElse(2) { "" }
            .takeUnless { it.equals(finalCenter, ignoreCase = true) || it.equals(finalLeft, ignoreCase = true) }
            .orEmpty()
        return PredictionResult(
            left = finalLeft,
            center = finalCenter,
            right = finalRight,
            emojiHint = emojiHint,
            isAutocorrectCenter = false,
            isActivelyTyping = false
        )
    }

    private fun lookupPrefixMatches(lang: String, lower: String): List<String> {
        val bucket = if (lower.length >= 2) {
            prefix2ByLang[lang]?.get(lower.substring(0, 2)).orEmpty()
        } else if (lower.length == 1) {
            prefix1ByLang[lang]?.get(lower[0]).orEmpty()
        } else emptyList()
        if (bucket.isEmpty()) return emptyList()
        val out = ArrayList<String>(minOf(bucket.size, 8))
        for (w in bucket) {
            if (w.startsWith(lower) && !isBlocked(w)) {
                out.add(w)
                if (out.size >= 8) break
            }
        }
        return out
    }

    private fun predictActiveTokenFast(
        token: String,
        primaryPrefix: String,
        secondaryPrefixes: List<String>,
        langPrefixes: List<String>,
        autoCorrectEnabled: Boolean,
        transliterationEnabled: Boolean
    ): PredictionResult {
        val lower = token.lowercase()
        if (lower.isNotEmpty() && lower.all(Char::isDigit)) {
            val numericMatches = cachedLearnedWords.asSequence()
                .filter { it.isNotEmpty() && it.all(Char::isDigit) && it.startsWith(lower) && !it.equals(lower, ignoreCase = true) && !isBlocked(it) }
                .distinctBy { it.lowercase() }.take(3).toList()
            val center = if (autoCorrectEnabled) numericMatches.firstOrNull() ?: token else token
            val remaining = numericMatches.filterNot { it.equals(center, ignoreCase = true) }
            return PredictionResult(
                left = if (!center.equals(token, ignoreCase = true)) token else remaining.getOrNull(0).orEmpty(),
                center = center,
                right = remaining.getOrNull(if (center.equals(token, ignoreCase = true)) 1 else 0).orEmpty(),
                isActivelyTyping = true
            )
        }
        val resolvedPrimaryLang = if (coreWordsByLang.containsKey(primaryPrefix)) primaryPrefix else "en"

        val learnedBucket = if (lower.length >= 2) {
            learnedPrefix2[lower.substring(0, 2)].orEmpty()
        } else if (lower.length == 1) {
            learnedPrefix1[lower[0]].orEmpty()
        } else emptyList()
        val learnedPrefixMatches = ArrayList<String>(6)
        for (w in learnedBucket) {
            if (w.startsWith(lower, ignoreCase = true) && !isBlocked(w)) {
                learnedPrefixMatches.add(w)
                if (learnedPrefixMatches.size >= 6) break
            }
        }

        val primaryPrefixMatches = lookupPrefixMatches(resolvedPrimaryLang, lower)
        val romanUrduPrefixMatches = if ("ur" in langPrefixes && lower.isNotEmpty()) {
            romanUrduWords.filter { it.startsWith(lower) && !isBlocked(it) }
        } else emptyList()
        val secondaryPrefixMatches = if (secondaryPrefixes.isEmpty()) emptyList() else {
            secondaryPrefixes.flatMap { sec -> lookupPrefixMatches(sec, lower) }
        }

        val lexiconPrefixMatches = ArrayList<String>(12)
        fun appendUnique(src: List<String>) {
            for (item in src) {
                if (lexiconPrefixMatches.none { it.equals(item, ignoreCase = true) }) {
                    lexiconPrefixMatches.add(item)
                }
            }
        }
        appendUnique(primaryPrefixMatches)
        appendUnique(romanUrduPrefixMatches)
        appendUnique(secondaryPrefixMatches)

        val exactPrimaryMatch = learnedPrefixMatches.firstOrNull { it.equals(lower, ignoreCase = true) }
            ?: primaryPrefixMatches.firstOrNull { it.equals(lower, ignoreCase = true) }
        val exactMatch = exactPrimaryMatch
            ?: lexiconPrefixMatches.firstOrNull { it.equals(lower, ignoreCase = true) }

        val translitCandidates = if (transliterationEnabled) {
            findTransliterations(lower, langPrefixes).filterNot { isBlocked(it) }
        } else emptyList()

        val typoFix = if (exactMatch == null && "en" in langPrefixes) {
            commonTypoCorrections[lower]?.takeUnless { isBlocked(it) }
        } else null

        val fuzzyMatches = if (exactMatch == null && lower.length >= 2 && (lexiconPrefixMatches.size < 3 || typoFix != null)) {
            val len = lower.length
            val pool = ArrayList<String>(64)
            val buckets = lengthBucketByLang[resolvedPrimaryLang].orEmpty()
            for (dLen in (len - 2).coerceAtLeast(2)..(len + 2)) {
                buckets[dLen]?.forEach { if (!isBlocked(it)) pool.add(it) }
            }
            if ("ur" in langPrefixes) {
                for (w in romanUrduWords) {
                    if (abs(w.length - len) <= 2 && !isBlocked(w)) pool.add(w)
                }
            }
            for (sec in secondaryPrefixes) {
                val secBuckets = lengthBucketByLang[sec].orEmpty()
                for (dLen in (len - 1).coerceAtLeast(2)..(len + 1)) {
                    secBuckets[dLen]?.forEach { if (!isBlocked(it)) pool.add(it) }
                }
            }
            val scored = pool
                .asSequence()
                .distinct()
                .mapNotNull { candidate ->
                    val dist = editDistance(lower, candidate)
                    if (dist <= 2) {
                        val proximity = keyboardProximityPenalty(lower, candidate)
                        val firstMatch = if (candidate.firstOrNull() == lower.firstOrNull()) 0 else 1
                        val lastMatch = if (candidate.lastOrNull() == lower.lastOrNull()) 0 else 1
                        val lenDiff = abs(candidate.length - len)
                        val freq = englishFrequencyRank[candidate] ?: 9999
                        val total = dist * 1000 + proximity * 10 + firstMatch * 120 + lastMatch * 80 + lenDiff * 40 + (freq / 10)
                        candidate to total
                    } else null
                }
                .sortedBy { it.second }
                .take(4)
                .map { it.first }
                .toList()
            if (typoFix != null) (listOf(typoFix) + scored).distinct() else scored
        } else if (typoFix != null) {
            listOf(typoFix)
        } else emptyList()

        val bestLookupKey = (exactPrimaryMatch ?: primaryPrefixMatches.firstOrNull() ?: typoFix ?: lower).lowercase()
        val bilingualMatches = findBilingualSuggestions(
            typedLower = lower,
            lookupWordLower = bestLookupKey,
            primaryPrefix = primaryPrefix,
            secondaryPrefixes = secondaryPrefixes
        ).filterNot { isBlocked(it) }

        val candidates = ArrayList<String>(14)
        fun addCandidate(w: String?) {
            if (w != null && !isBlocked(w) && candidates.none { it.equals(w, ignoreCase = true) }) {
                candidates.add(w)
            }
        }
        addCandidate(typoFix)
        learnedPrefixMatches.forEach(::addCandidate)
        lexiconPrefixMatches.forEach(::addCandidate)
        fuzzyMatches.forEach(::addCandidate)

        val preferTranslitCenter = translitCandidates.isNotEmpty() && exactPrimaryMatch == null

        // Build strictly unique completions (never repeat the same word across two columns)
        val completionPool = ArrayList<String>(12)
        fun addCompletion(raw: String?) {
            if (raw.isNullOrBlank() || isBlocked(raw)) return
            val cased = if (translitCandidates.any { it.equals(raw, ignoreCase = true) }) raw else preserveCase(token, raw)
            if (completionPool.none { it.equals(cased, ignoreCase = true) }) {
                completionPool.add(cased)
            }
        }
        candidates.forEach(::addCompletion)
        bilingualMatches.forEach(::addCompletion)
        translitCandidates.forEach(::addCompletion)

        // Longer prefix completions (e.g. typing "Pos" -> "Positive", "Possible", "Position")
        val longerCompletions = completionPool.filter {
            !it.equals(token, ignoreCase = true) && it.startsWith(lower, ignoreCase = true)
        }
        val otherSuggestions = completionPool.filter {
            !it.equals(token, ignoreCase = true) && !it.startsWith(lower, ignoreCase = true)
        }

        val used = HashSet<String>(4)
        fun claim(word: String?): String? {
            if (word.isNullOrBlank()) return null
            return if (used.add(word.lowercase())) word else null
        }

        val center = when {
            preferTranslitCenter -> claim(translitCandidates.first())
            typoFix != null && exactMatch == null && autoCorrectEnabled -> claim(preserveCase(token, typoFix))
            exactMatch != null -> claim(preserveCase(token, exactMatch))
            autoCorrectEnabled && longerCompletions.isNotEmpty() -> claim(longerCompletions.first())
            autoCorrectEnabled && otherSuggestions.isNotEmpty() -> claim(otherSuggestions.first())
            else -> claim(token)
        } ?: claim(token) ?: token

        val secondarySuggestion = bilingualMatches.firstOrNull { !it.equals(center, ignoreCase = true) }
            ?: translitCandidates.firstOrNull { !it.equals(center, ignoreCase = true) }

        val reservedRight = claim(secondarySuggestion?.takeIf { it.lowercase() !in used })

        val left = when {
            !center.equals(token, ignoreCase = true) -> claim(token)
            else -> claim(longerCompletions.firstOrNull { it.lowercase() !in used })
                ?: claim(otherSuggestions.firstOrNull { it.lowercase() !in used })
                ?: ""
        } ?: ""

        val right = reservedRight
            ?: claim(longerCompletions.firstOrNull { it.lowercase() !in used })
            ?: claim(otherSuggestions.firstOrNull { it.lowercase() !in used })
            ?: ""

        // Guard: if exact token is in center and we found a better longer match for left, swap nicely
        val resolvedLeft = if (left.isNotBlank() && left.equals(center, ignoreCase = true)) "" else left
        val resolvedRight = if (right.isNotBlank() && (right.equals(center, ignoreCase = true) || right.equals(resolvedLeft, ignoreCase = true))) "" else right

        val emojiHint = suggestEmoji(lower)
        val matchedShortcut = shortcutCache[lower]
        return PredictionResult(
            left = resolvedLeft,
            center = center,
            right = resolvedRight,
            emojiHint = emojiHint,
            isAutocorrectCenter = (autoCorrectEnabled || preferTranslitCenter) && !center.equals(token, ignoreCase = true),
            shortcutTrigger = if (matchedShortcut != null) token else null,
            shortcutExpansion = matchedShortcut,
            isActivelyTyping = true
        )
    }

    private fun keyboardProximityPenalty(a: String, b: String): Int {
        if (a.length != b.length) return 15
        var penalty = 0
        for (i in a.indices) {
            if (a[i] != b[i]) {
                val p1 = keyNormalizedPositions[a[i]]
                val p2 = keyNormalizedPositions[b[i]]
                penalty += if (p1 != null && p2 != null) {
                    val dist = hypot((p1.x - p2.x).toDouble(), (p1.y - p2.y).toDouble())
                    (dist * 30).toInt()
                } else 12
            }
        }
        return penalty
    }

    fun hasBilingualMatchForToken(token: String, secondaryPrefixes: List<String>, primaryPrefix: String): Boolean {
        val lower = token.trim().lowercase()
        if (lower.isEmpty()) return false
        return findBilingualSuggestions(lower, lower, primaryPrefix, secondaryPrefixes).isNotEmpty()
    }

    private fun findBilingualSuggestions(
        typedLower: String,
        lookupWordLower: String,
        primaryPrefix: String,
        secondaryPrefixes: List<String>
    ): List<String> {
        if (secondaryPrefixes.isEmpty()) return emptyList()
        val results = mutableListOf<String>()
        for (sec in secondaryPrefixes) {
            val map = bilingualWordMapByLang[sec]
            if (map != null) {
                map[typedLower]?.let { results.add(it) }
                if (lookupWordLower != typedLower) {
                    map[lookupWordLower]?.let { results.add(it) }
                }
            }
            if (sec == "en" && primaryPrefix != "en") {
                reverseNativeToEnglishMap[typedLower]?.let { results.add(it) }
            }
        }
        return results.distinct()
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

        ensureCachesWarm()
        val langPrefixes = activeLanguageCodes.map { it.substringBefore("_") }.distinct()
        val lexicon = (langPrefixes.flatMap { coreWordsByLang[it].orEmpty() } +
            cachedLearnedWords.take(60))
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

    private fun suggestEmoji(wordLower: String): String? {
        if (wordLower.length < 2) return null
        val learned = emojiAffinityCache[wordLower]
        return learned ?: emojiKeywordMap[wordLower]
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

    data class SpellCheckIssue(
        val original: String,
        val suggestion: String,
        val startIndex: Int,
        val endIndex: Int
    )

    fun checkSpelling(
        text: String,
        activeLanguageCodes: List<String> = listOf("en_us")
    ): List<SpellCheckIssue> {
        if (text.isBlank()) return emptyList()
        val langPrefixes = activeLanguageCodes.map { it.substringBefore("_").lowercase() }.distinct()
        val lexicon = (langPrefixes.flatMap { coreWordsByLang[it].orEmpty() } +
            romanUrduWords.takeIf { "ur" in langPrefixes }.orEmpty() +
            cachedLearnedWords).distinct()
        val lexiconLower = lexicon.map { it.lowercase() }.toHashSet()

        val issues = mutableListOf<SpellCheckIssue>()
        val wordRegex = Regex("[A-Za-z']+")
        for (match in wordRegex.findAll(text)) {
            val word = match.value
            val lower = word.lowercase()
            if (lower.length < 2 || lower in lexiconLower || isBlocked(lower)) continue
            val typo = commonTypoCorrections[lower]?.takeUnless { isBlocked(it) }
            val suggestion = typo ?: lexicon
                .asSequence()
                .filter { abs(it.length - lower.length) <= 2 && !isBlocked(it) }
                .map { candidate -> candidate to editDistance(lower, candidate.lowercase()) }
                .filter { (_, dist) -> dist <= 2 }
                .sortedWith(
                    compareBy<Pair<String, Int>>(
                        { it.second },
                        { if (it.first.firstOrNull()?.lowercaseChar() == lower.firstOrNull()) 0 else 1 },
                        { if (it.first.lastOrNull()?.lowercaseChar() == lower.lastOrNull()) 0 else 1 },
                        { abs(it.first.length - lower.length) },
                        { englishFrequencyRank[it.first.lowercase()] ?: Int.MAX_VALUE }
                    )
                )
                .firstOrNull()
                ?.first
            if (suggestion != null && !suggestion.equals(word, ignoreCase = true)) {
                issues.add(
                    SpellCheckIssue(
                        original = word,
                        suggestion = preserveCase(word, suggestion),
                        startIndex = match.range.first,
                        endIndex = match.range.last + 1
                    )
                )
            }
        }
        return issues
    }

    fun applySpellCorrections(
        text: String,
        activeLanguageCodes: List<String> = listOf("en_us")
    ): String {
        val issues = checkSpelling(text, activeLanguageCodes)
        if (issues.isEmpty()) return text
        val sb = StringBuilder(text)
        for (issue in issues.asReversed()) {
            sb.replace(issue.startIndex, issue.endIndex, issue.suggestion)
        }
        return sb.toString()
    }

    /**
     * Returns up to [limit] ranked spelling correction candidates for a single word token,
     * or an empty list if the word is already spelled correctly in the active languages.
     */
    fun suggestSpellingCandidates(
        word: String,
        activeLanguageCodes: List<String> = listOf("en_us"),
        limit: Int = 3
    ): List<String> {
        val clean = word.trim()
        if (clean.length < 2 || limit <= 0) return emptyList()
        if (InlineGrammarEngine.isProtectedToken(clean)) return emptyList()
        if (clean.any { !it.isLetter() && it != '\'' }) return emptyList()
        val lower = clean.lowercase()
        if (isBlocked(lower)) return emptyList()

        val langPrefixes = activeLanguageCodes.map { it.substringBefore("_").lowercase() }.distinct()
        val lexicon = (langPrefixes.flatMap { coreWordsByLang[it].orEmpty() } +
            romanUrduWords.takeIf { "ur" in langPrefixes }.orEmpty() +
            cachedLearnedWords).distinct()
        val lexiconLower = lexicon.map { it.lowercase() }.toHashSet()
        if (lower in lexiconLower) return emptyList()

        val results = LinkedHashSet<String>()
        commonTypoCorrections[lower]
            ?.takeUnless { isBlocked(it) }
            ?.let { results.add(preserveCase(clean, it)) }

        lexicon
            .asSequence()
            .filter { abs(it.length - lower.length) <= 2 && !isBlocked(it) }
            .map { candidate -> candidate to editDistance(lower, candidate.lowercase()) }
            .filter { (_, dist) -> dist in 1..2 }
            .sortedWith(
                compareBy<Pair<String, Int>>(
                    { it.second },
                    { if (it.first.firstOrNull()?.lowercaseChar() == lower.firstOrNull()) 0 else 1 },
                    { if (it.first.lastOrNull()?.lowercaseChar() == lower.lastOrNull()) 0 else 1 },
                    { abs(it.first.length - lower.length) },
                    { englishFrequencyRank[it.first.lowercase()] ?: Int.MAX_VALUE }
                )
            )
            .map { preserveCase(clean, it.first) }
            .forEach { candidate ->
                if (results.size < limit && !candidate.equals(clean, ignoreCase = true)) {
                    results.add(candidate)
                }
            }

        return results.toList().take(limit)
    }

    private fun editDistance(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        if (m == 0) return n
        if (n == 0) return m
        var prevPrev = IntArray(n + 1)
        var prev = IntArray(n + 1) { it }
        var curr = IntArray(n + 1)
        for (i in 1..m) {
            curr[0] = i
            val ca = a[i - 1]
            for (j in 1..n) {
                val cb = b[j - 1]
                val cost = if (ca == cb) 0 else 1
                val del = prev[j] + 1
                val ins = curr[j - 1] + 1
                val sub = prev[j - 1] + cost
                var best = min(min(del, ins), sub)
                if (i > 1 && j > 1 && ca == b[j - 2] && a[i - 2] == cb) {
                    val trans = prevPrev[j - 2] + 1
                    if (trans < best) best = trans
                }
                curr[j] = best
            }
            val tmp = prevPrev
            prevPrev = prev
            prev = curr
            curr = tmp
        }
        return prev[n]
    }
}
