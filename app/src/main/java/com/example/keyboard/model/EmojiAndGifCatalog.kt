package com.example.keyboard.model

import androidx.compose.ui.graphics.Color

enum class EmojiCategory(val label: String, val iconEmoji: String) {
    SMILEYS("Smileys", "😀"),
    GESTURES("People", "👍"),
    HEARTS("Hearts", "❤️"),
    ANIMALS("Nature", "🔥"),
    FOOD("Food", "☕"),
    ACTIVITIES("Celebrate", "🎉"),
    OBJECTS("Objects", "💡"),
    SYMBOLS("Symbols", "✨")
}

data class EmojiEntry(
    val emoji: String,
    val name: String,
    val keywords: List<String>,
    val category: EmojiCategory
)

data class ReactionGifSticker(
    val id: String,
    val title: String,
    val tag: String,
    val emojiHero: String,
    val secondaryEmojis: String,
    val captionText: String,
    val startColor: Color,
    val endColor: Color
)

object EmojiAndGifCatalog {

    val emojis: List<EmojiEntry> = listOf(
        // Smileys
        EmojiEntry("😀", "grinning smile", listOf("happy", "smile", "joy", "hello"), EmojiCategory.SMILEYS),
        EmojiEntry("😂", "tears of joy", listOf("laugh", "lol", "haha", "funny"), EmojiCategory.SMILEYS),
        EmojiEntry("🤣", "rofl", listOf("laugh", "hilarious", "lmao"), EmojiCategory.SMILEYS),
        EmojiEntry("😊", "smiling blush", listOf("sweet", "thanks", "warm", "good"), EmojiCategory.SMILEYS),
        EmojiEntry("😍", "heart eyes", listOf("love", "amazing", "cute", "crush"), EmojiCategory.SMILEYS),
        EmojiEntry("🥰", "smiling hearts", listOf("love", "adore", "sweet"), EmojiCategory.SMILEYS),
        EmojiEntry("😎", "sunglasses cool", listOf("cool", "chill", "awesome", "boss"), EmojiCategory.SMILEYS),
        EmojiEntry("🤩", "star struck", listOf("wow", "excited", "incredible"), EmojiCategory.SMILEYS),
        EmojiEntry("🥳", "partying face", listOf("party", "birthday", "congrats", "celebrate"), EmojiCategory.SMILEYS),
        EmojiEntry("🤔", "thinking face", listOf("think", "hmm", "wonder", "question"), EmojiCategory.SMILEYS),
        EmojiEntry("😅", "sweat smile", listOf("whew", "nervous", "awkward"), EmojiCategory.SMILEYS),
        EmojiEntry("😭", "loudly crying", listOf("cry", "sad", "sob", "omg"), EmojiCategory.SMILEYS),
        EmojiEntry("🥺", "pleading face", listOf("please", "cute", "puppy"), EmojiCategory.SMILEYS),
        EmojiEntry("🤯", "mind blown", listOf("mindblown", "shock", "woah"), EmojiCategory.SMILEYS),
        EmojiEntry("🙌", "raising hands", listOf("yay", "praise", "hooray", "yes"), EmojiCategory.SMILEYS),
        EmojiEntry("😉", "winking face", listOf("wink", "flirt", "joke"), EmojiCategory.SMILEYS),
        EmojiEntry("😴", "sleeping face", listOf("sleep", "tired", "night", "zzz"), EmojiCategory.SMILEYS),
        EmojiEntry("🤗", "hugging face", listOf("hug", "care", "support"), EmojiCategory.SMILEYS),
        // Gestures
        EmojiEntry("👍", "thumbs up", listOf("ok", "yes", "good", "agree", "nice"), EmojiCategory.GESTURES),
        EmojiEntry("👏", "clapping hands", listOf("clap", "bravo", "congrats", "great"), EmojiCategory.GESTURES),
        EmojiEntry("🙏", "folded hands", listOf("please", "thanks", "thank", "pray", "grateful"), EmojiCategory.GESTURES),
        EmojiEntry("🤝", "handshake", listOf("deal", "agree", "meet", "welcome"), EmojiCategory.GESTURES),
        EmojiEntry("💪", "flexed biceps", listOf("strong", "gym", "workout", "power"), EmojiCategory.GESTURES),
        EmojiEntry("👌", "ok hand", listOf("perfect", "ok", "exact"), EmojiCategory.GESTURES),
        EmojiEntry("✌️", "victory hand", listOf("peace", "bye", "chill"), EmojiCategory.GESTURES),
        EmojiEntry("👋", "waving hand", listOf("hi", "hello", "hey", "bye"), EmojiCategory.GESTURES),
        EmojiEntry("🫶", "heart hands", listOf("love", "care", "support"), EmojiCategory.GESTURES),
        EmojiEntry("🫡", "saluting face", listOf("sir", "roger", "respect"), EmojiCategory.GESTURES),
        // Hearts
        EmojiEntry("❤️", "red heart", listOf("love", "heart", "miss"), EmojiCategory.HEARTS),
        EmojiEntry("💙", "blue heart", listOf("swiftkey", "blue", "trust"), EmojiCategory.HEARTS),
        EmojiEntry("💜", "purple heart", listOf("purple", "love"), EmojiCategory.HEARTS),
        EmojiEntry("💖", "sparkling heart", listOf("love", "sparkle"), EmojiCategory.HEARTS),
        EmojiEntry("💯", "hundred points", listOf("100", "facts", "perfect", "agree"), EmojiCategory.HEARTS),
        // Animals & Nature
        EmojiEntry("🔥", "fire", listOf("fire", "lit", "hot", "awesome", "amazing"), EmojiCategory.ANIMALS),
        EmojiEntry("⚡", "high voltage", listOf("fast", "energy", "quick", "lightning"), EmojiCategory.ANIMALS),
        EmojiEntry("🌟", "glowing star", listOf("star", "shine", "great"), EmojiCategory.ANIMALS),
        EmojiEntry("🌈", "rainbow", listOf("rainbow", "colorful", "pride"), EmojiCategory.ANIMALS),
        EmojiEntry("🐶", "dog face", listOf("dog", "puppy", "pet"), EmojiCategory.ANIMALS),
        EmojiEntry("🐱", "cat face", listOf("cat", "kitty", "meow"), EmojiCategory.ANIMALS),
        EmojiEntry("🦋", "butterfly", listOf("butterfly", "pretty", "nature"), EmojiCategory.ANIMALS),
        // Food
        EmojiEntry("☕", "hot coffee", listOf("coffee", "morning", "cafe", "tea"), EmojiCategory.FOOD),
        EmojiEntry("🍕", "pizza", listOf("pizza", "food", "dinner", "hungry"), EmojiCategory.FOOD),
        EmojiEntry("🍔", "burger", listOf("burger", "lunch", "food"), EmojiCategory.FOOD),
        EmojiEntry("🎂", "birthday cake", listOf("cake", "birthday", "sweet"), EmojiCategory.FOOD),
        EmojiEntry("🍩", "doughnut", listOf("donut", "sweet", "snack"), EmojiCategory.FOOD),
        EmojiEntry("🌮", "taco", listOf("taco", "mexican", "food"), EmojiCategory.FOOD),
        // Activities
        EmojiEntry("🎉", "party popper", listOf("party", "congrats", "celebrate", "happy"), EmojiCategory.ACTIVITIES),
        EmojiEntry("🚀", "rocket", listOf("launch", "ship", "fast", "moon", "startup"), EmojiCategory.ACTIVITIES),
        EmojiEntry("🏆", "trophy", listOf("win", "winner", "champion", "best"), EmojiCategory.ACTIVITIES),
        EmojiEntry("🎵", "musical note", listOf("music", "song", "listen"), EmojiCategory.ACTIVITIES),
        EmojiEntry("🎮", "video game", listOf("game", "play", "gaming"), EmojiCategory.ACTIVITIES),
        EmojiEntry("⚽", "soccer ball", listOf("soccer", "football", "goal"), EmojiCategory.ACTIVITIES),
        // Objects
        EmojiEntry("💡", "light bulb", listOf("idea", "smart", "think", "tip"), EmojiCategory.OBJECTS),
        EmojiEntry("📱", "mobile phone", listOf("phone", "call", "text", "app"), EmojiCategory.OBJECTS),
        EmojiEntry("💻", "laptop", listOf("work", "code", "computer"), EmojiCategory.OBJECTS),
        EmojiEntry("📅", "calendar", listOf("meeting", "schedule", "date", "tomorrow"), EmojiCategory.OBJECTS),
        EmojiEntry("🪄", "magic wand", listOf("ai", "magic", "create", "meme"), EmojiCategory.OBJECTS),
        // Symbols
        EmojiEntry("✨", "sparkles", listOf("ai", "magic", "shine", "new", "clean"), EmojiCategory.SYMBOLS),
        EmojiEntry("✅", "check mark", listOf("done", "yes", "complete", "ok"), EmojiCategory.SYMBOLS),
        EmojiEntry("💬", "speech balloon", listOf("chat", "talk", "message"), EmojiCategory.SYMBOLS),
        EmojiEntry("👀", "eyes", listOf("look", "see", "watch", "tea"), EmojiCategory.SYMBOLS)
    )

    val reactionStickers: List<ReactionGifSticker> = listOf(
        ReactionGifSticker("gif_1", "Mind Blown", "Hype", "🤯", "✨💥", "WAIT WHAT?!", Color(0xFF4F46E5), Color(0xFF06B6D4)),
        ReactionGifSticker("gif_2", "On Fire", "Hype", "🔥", "⚡🚀", "PURE FIRE", Color(0xFFEA580C), Color(0xFFDC2626)),
        ReactionGifSticker("gif_3", "LOL Dying", "Laugh", "😂", "💀🤣", "I CAN'T BREATHE", Color(0xFFF59E0B), Color(0xFFEC4899)),
        ReactionGifSticker("gif_4", "Sending Love", "Love", "🫶", "💖✨", "APPRECIATE YOU", Color(0xFFDB2777), Color(0xFF9333EA)),
        ReactionGifSticker("gif_5", "Let's Go!", "Hype", "🚀", "💯🏆", "LET'S GOOO!", Color(0xFF155EEF), Color(0xFF00B4FF)),
        ReactionGifSticker("gif_6", "Coffee First", "Work", "☕", "💻⚡", "NEED COFFEE", Color(0xFF78350F), Color(0xFFD97706)),
        ReactionGifSticker("gif_7", "Big Brain", "Work", "💡", "🧠✨", "GENIUS MOVE", Color(0xFF0D9488), Color(0xFF10B981)),
        ReactionGifSticker("gif_8", "Congrats!", "Celebrate", "🥳", "🎉🎈", "SO PROUD!", Color(0xFF7C3AED), Color(0xFFEC4899)),
        ReactionGifSticker("gif_9", "Deal Done", "Work", "🤝", "✅💼", "LOCKED IN", Color(0xFF1E293B), Color(0xFF3B82F6)),
        ReactionGifSticker("gif_10", "Chill Vibes", "Vibes", "😎", "🌴🌊", "ALL GOOD", Color(0xFF0284C7), Color(0xFF2DD4BF)),
        ReactionGifSticker("gif_11", "Good Morning", "Vibes", "☀️", "🥐☕", "MORNING!", Color(0xFFD97706), Color(0xFFFBBF24)),
        ReactionGifSticker("gif_12", "Good Night", "Vibes", "🌙", "😴✨", "SLEEP WELL", Color(0xFF1E1B4B), Color(0xFF4338CA))
    )

    val kaomojiList: List<Pair<String, String>> = listOf(
        "(づ｡◕‿‿◕｡)づ" to "Hug",
        "¯\\_(ツ)_/¯" to "Shrug",
        "(╯°□°)╯︵ ┻━┻" to "Table Flip",
        "ʕ•ᴥ•ʔ" to "Bear",
        "(ﾉ◕ヮ◕)ﾉ*:･ﾟ✧" to "Magic",
        "(⌐■_■)" to "Deal With It",
        "(ಥ﹏ಥ)" to "Cry",
        "♥‿♥" to "Love"
    )

    fun searchEmojis(query: String): List<EmojiEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emojis
        return emojis.filter { entry ->
            entry.name.contains(q) || entry.keywords.any { it.contains(q) } || entry.emoji == q
        }
    }

    fun searchStickers(query: String): List<ReactionGifSticker> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return reactionStickers
        return reactionStickers.filter {
            it.title.lowercase().contains(q) ||
                it.tag.lowercase().contains(q) ||
                it.captionText.lowercase().contains(q)
        }
    }
}
