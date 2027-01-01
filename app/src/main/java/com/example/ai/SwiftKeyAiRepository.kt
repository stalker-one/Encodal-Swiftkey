package com.example.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.Log
import com.example.keyboard.model.LanguageCatalog
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.mlkit.nl.translate.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private const val TAG = "SwiftKeyAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class RewriteTone(val label: String, val instruction: String) {
    PROFESSIONAL("Professional", "Clear, executive, polished, and business-appropriate"),
    CASUAL("Casual", "Friendly, relaxed, everyday conversational tone"),
    WITTY("Funny", "Clever, playful, witty, lighthearted humor"),
    SOCIAL("Social Post", "Engaging, punchy, expressive with tasteful emojis"),
    POLITE("Polite", "Warm, courteous, empathetic, and tactful"),
    CONCISE("Concise", "Direct, brief, punchy, removing filler words"),
    EMOTIVE("Emotive", "Warm, expressive, heartfelt, and emotionally resonant")
}

enum class TextEnhancement(val label: String, val instruction: String) {
    FIX_GRAMMAR("Fix Grammar", "Fix grammar, verb tense, subject-verb agreement, spelling, and punctuation errors while strictly preserving the user's exact intended meaning and voice"),
    ENHANCE("Enhance", "Improve clarity, flow, and word choice so the message sounds polished and natural"),
    SHORTEN("Shorten", "Make the message notably shorter and more concise while keeping the core meaning"),
    EXPAND("Expand", "Expand with helpful context and smooth phrasing while keeping it natural for messaging")
}

enum class ComposeFormat(val label: String) {
    MESSAGE("Message"),
    EMAIL("Email"),
    PARAGRAPH("Paragraph"),
    SOCIAL_POST("Social Post"),
    BULLET_POINTS("Bullet Points")
}

enum class ComposeLength(val label: String, val guidance: String) {
    SHORT("Short", "2 to 3 crisp sentences"),
    MEDIUM("Medium", "1 well-structured paragraph (4 to 6 sentences)"),
    LONG("Long", "2 to 3 thorough paragraphs")
}

enum class AiArtStyle(val label: String, val promptSuffix: String) {
    MEME("Viral Meme", "expressive hilarious internet meme style, vibrant colors, crisp composition"),
    STICKER("Keyboard Sticker", "cute die-cut vinyl sticker illustration with thick white outline on clean solid dark background"),
    RENDER_3D("3D Render", "glossy playful 3D Pixar-style render, studio lighting, rich colors"),
    PIXEL_ART("Pixel Art", "crisp retro 16-bit pixel art aesthetic, vibrant palette"),
    COMIC("Comic Pop", "bold comic book pop-art illustration, dynamic ink lines and halftone shading"),
    WATERCOLOR("Watercolor", "expressive modern digital watercolor painting, luminous colors")
}

data class SmartFixResult(
    val correctedText: String,
    val grammarExplanation: String = "",
    val quickReplies: List<String>,
    val suggestedEmojis: List<String>
)

class SwiftKeyAiRepository {

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemInstructionText) }
    )

    private val primaryCopilotModel by lazy {
        createTextModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemInstructionText = "You are Copilot inside Encodal SwiftKey, an intelligent mobile keyboard AI companion. Give crisp, helpful, ready-to-send answers tailored to messaging, writing, summarizing, and translating on mobile."
        )
    }

    private val fallbackCopilotModel by lazy {
        createTextModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemInstructionText = "You are Copilot inside Encodal SwiftKey, an intelligent mobile keyboard AI companion. Give crisp, helpful, ready-to-send answers tailored to messaging, writing, summarizing, and translating on mobile."
        )
    }

    private val smartFixSchema = Schema.obj(
        properties = mapOf(
            "correctedText" to Schema.string(description = "Proofread and grammar-corrected version of the user's text preserving original meaning"),
            "grammarExplanation" to Schema.string(description = "Concise 1-sentence explanation of the grammar, tense, or spelling changes made, or 'No grammar or spelling errors found.'"),
            "quickReplies" to Schema.array(
                items = Schema.string(),
                description = "Three short, natural reply or continuation suggestions"
            ),
            "suggestedEmojis" to Schema.array(
                items = Schema.string(),
                description = "Four fitting single emojis for the message"
            )
        ),
        optionalProperties = listOf("grammarExplanation")
    )

    private fun smartFixConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = smartFixSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primarySmartFixModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = smartFixConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackSmartFixModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = smartFixConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val multiToneSchema = Schema.obj(
        properties = mapOf(
            "professional" to Schema.string(description = "Professional, polished business rewrite"),
            "casual" to Schema.string(description = "Friendly, relaxed conversational rewrite"),
            "witty" to Schema.string(description = "Funny, clever, playful, lighthearted rewrite"),
            "social" to Schema.string(description = "Engaging social post rewrite with tasteful emojis"),
            "polite" to Schema.string(description = "Warm, courteous, tactful rewrite"),
            "emotive" to Schema.string(description = "Warm, heartfelt, emotionally resonant rewrite")
        )
    )

    private fun multiToneConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = multiToneSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryMultiToneModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = multiToneConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackMultiToneModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = multiToneConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryRamblerModel by lazy {
        createTextModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemInstructionText = "You are Gemini Rambler, an ultra-fast conversational voice dictation engine inside a mobile keyboard. Clean the spoken transcript by removing any remaining hesitation fillers (uh, um, er, ah, hmm, stutters, repeated false starts), applying any mid-sentence self-corrections, and adding natural punctuation and capitalization. Keep the speaker's exact language, script, meaning, and tone. Return ONLY the final cleaned text with no quotes, markdown, labels, or explanations."
        )
    }

    private val fallbackRamblerModel by lazy {
        createTextModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemInstructionText = "You are Gemini Rambler, an ultra-fast conversational voice dictation engine inside a mobile keyboard. Clean the spoken transcript by removing any remaining hesitation fillers (uh, um, er, ah, hmm, stutters, repeated false starts), applying any mid-sentence self-corrections, and adding natural punctuation and capitalization. Keep the speaker's exact language, script, meaning, and tone. Return ONLY the final cleaned text with no quotes, markdown, labels, or explanations."
        )
    }

    private val primaryOcrModel by lazy {
        createTextModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemInstructionText = "You are an accurate multilingual OCR engine supporting Urdu (Nastaliq and Naskh), Arabic, English, numbers, and mixed RTL/LTR documents. Transcribe ALL visible text faithfully, preserving exact script, diacritics if legible, reading order, and line breaks. Output ONLY the extracted text with zero preamble, markdown fences, labels, or commentary. If no text is legible, return an empty string."
        )
    }

    private val fallbackOcrModel by lazy {
        createTextModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemInstructionText = "You are an accurate multilingual OCR engine supporting Urdu (Nastaliq and Naskh), Arabic, English, numbers, and mixed RTL/LTR documents. Transcribe ALL visible text faithfully, preserving exact script, reading order, and line breaks. Output ONLY the extracted text with zero preamble, markdown fences, labels, or commentary. If no text is legible, return an empty string."
        )
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val freeTranslateClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    private val wordTranslationCache = ConcurrentHashMap<String, String>()

    fun getCachedWordTranslation(word: String, targetLanguageName: String): String? {
        val clean = word.trim().lowercase()
        val tl = LanguageCatalog.resolveTranslateCode(targetLanguageName)
        if (clean.isEmpty() || tl == "auto") return null
        return wordTranslationCache["$clean|$tl"]
    }

    suspend fun translateSingleWordCached(
        word: String,
        targetLanguageName: String,
        sourceLanguageName: String = "Auto-Detect"
    ): String? {
        val clean = word.trim()
        if (clean.length < 2 || clean.length > 40) return null
        val tl = LanguageCatalog.resolveTranslateCode(targetLanguageName)
        if (tl == "auto") return null
        val key = "${clean.lowercase()}|$tl"
        wordTranslationCache[key]?.let { return it }

        return runCatching {
            withTimeout(2800L) {
                val translated = translateViaFreeGoogle(clean, sourceLanguageName, targetLanguageName).trim()
                if (translated.isNotBlank() &&
                    translated.length <= 40 &&
                    !translated.equals(clean, ignoreCase = true)
                ) {
                    if (wordTranslationCache.size > 500) {
                        wordTranslationCache.clear()
                    }
                    wordTranslationCache[key] = translated
                    translated
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun formatAiException(e: Exception): Exception {
        val msg = e.message.orEmpty()
        if ("app check" in msg.lowercase() || "appcheck" in msg.lowercase()) {
            return IllegalStateException(
                "Cloud AI attestation is currently unavailable for this build. Automatic App Check is active; Free Google Translate and offline keyboard tools remain available.",
                e
            )
        }
        return e
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryCopilotModel,
        fallback: GenerativeModel = fallbackCopilotModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw formatAiException(e)
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return try {
            withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw formatAiException(e)
        }
    }

    fun streamCopilotChat(
        history: List<Pair<Boolean, String>>,
        userMessage: String
    ): Flow<String> = flow {
        val sdkHistory: List<Content> = history.map { (isUser, text) ->
            content(if (isUser) "user" else "model") { text(text) }
        }
        val accumulated = StringBuilder()
        var emittedFromPrimary = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val chat = primaryCopilotModel.startChat(history = sdkHistory)
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedFromPrimary = true
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (emittedFromPrimary && accumulated.isNotBlank()) return@flow
            Log.w(TAG, "Copilot primary timed out; falling back", e)
            val fallbackAccumulated = StringBuilder()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallbackCopilotModel.startChat(history = sdkHistory)
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        fallbackAccumulated.append(delta)
                        emit(fallbackAccumulated.toString())
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Copilot Firebase AI unavailable; trying secondary model & free AI fallback", e)
            var fallbackSucceeded = false
            if (isTransientAiFailure(e) && !(emittedFromPrimary && accumulated.isNotBlank())) {
                val fallbackAccumulated = StringBuilder()
                try {
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        val chat = fallbackCopilotModel.startChat(history = sdkHistory)
                        chat.sendMessageStream(userMessage).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                fallbackSucceeded = true
                                fallbackAccumulated.append(delta)
                                emit(fallbackAccumulated.toString())
                            }
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (fallbackErr: Exception) {
                    Log.w(TAG, "Secondary Firebase AI model failed; switching to free Pollinations AI", fallbackErr)
                }
            }
            if (!fallbackSucceeded && !(emittedFromPrimary && accumulated.isNotBlank())) {
                val freeReply = queryFreeCopilotAi(
                    systemPrompt = "You are a crisp, helpful mobile keyboard writing assistant. Keep replies clear, accurate, and ready to send.",
                    userPrompt = buildString {
                        history.takeLast(6).forEach { (isUser, msg) ->
                            append(if (isUser) "User: " else "Assistant: ")
                            appendLine(msg)
                        }
                        append("User: ").append(userMessage)
                    }
                )
                emit(freeReply)
            }
        }
    }

    suspend fun polishRamblerTranscript(
        transcript: String,
        languageName: String = "English"
    ): String {
        val clean = transcript.trim()
        if (clean.isEmpty()) return ""
        val prompt = "Language: $languageName\nSpoken transcript:\n$clean"
        return try {
            val refined = try {
                withTimeout(5_500L) {
                    val buffer = StringBuilder()
                    primaryRamblerModel.generateContentStream(prompt).collect { chunk ->
                        chunk.text?.let(buffer::append)
                    }
                    buffer.toString()
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Rambler primary timed out; failing over to flash-lite", e)
                withTimeout(7_500L) {
                    val buffer = StringBuilder()
                    fallbackRamblerModel.generateContentStream(prompt).collect { chunk ->
                        chunk.text?.let(buffer::append)
                    }
                    buffer.toString()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (isTransientAiFailure(e)) {
                    withTimeout(7_500L) {
                        val buffer = StringBuilder()
                        fallbackRamblerModel.generateContentStream(prompt).collect { chunk ->
                            chunk.text?.let(buffer::append)
                        }
                        buffer.toString()
                    }
                } else {
                    throw e
                }
            }
            refined.trim().removeSurrounding("\"").ifBlank { clean }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Gemini Rambler polish unavailable; keeping real-time cleaned transcript", e)
            runCatching {
                withTimeout(5_000L) {
                    queryFreeCopilotAi(
                        systemPrompt = "Clean spoken voice dictation: remove filler words (uh, um, er, ah), apply self-corrections, add punctuation and capitalization. Keep original language and meaning. Return ONLY the cleaned text.",
                        userPrompt = prompt
                    ).trim().removeSurrounding("\"")
                }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: clean
        }
    }

    fun streamToneRewrite(
        sourceText: String,
        tone: RewriteTone,
        languageName: String = "English"
    ): Flow<String> = flow {
        val prompt = """
            Rewrite the following text in $languageName using a ${tone.label} tone (${tone.instruction}).
            Return ONLY the rewritten text without quotes, labels, or explanation.
            
            Text:
            $sourceText
        """.trimIndent()

        emitStreamedPrompt(prompt) { emit(it) }
    }

    suspend fun rewriteAllTones(
        sourceText: String,
        languageName: String = "English"
    ): Map<RewriteTone, String> {
        val prompt = """
            Rewrite the text below in $languageName into 6 distinct tones:
            - professional: polished, clear, business-appropriate
            - casual: friendly, relaxed everyday speech
            - witty: funny, clever, playful, lighthearted
            - social: engaging social post style with tasteful emojis
            - polite: warm, courteous, empathetic
            - emotive: heartfelt, expressive, emotionally resonant
            Keep meaning intact and return only the rewritten versions.

            Text:
            $sourceText
        """.trimIndent()

        val jsonString = try {
            runWithFallback(
                primary = primaryMultiToneModel,
                fallback = fallbackMultiToneModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Firebase multi-tone unavailable, falling back to free AI", e)
            val raw = queryFreeCopilotAi(
                systemPrompt = "Return valid raw JSON with keys professional, casual, witty, social, polite, emotive only.",
                userPrompt = prompt
            )
            extractJsonObjectString(raw)
        }

        val json = JSONObject(jsonString)
        return linkedMapOf(
            RewriteTone.PROFESSIONAL to json.optString("professional").trim(),
            RewriteTone.CASUAL to json.optString("casual").trim(),
            RewriteTone.WITTY to json.optString("witty").trim(),
            RewriteTone.SOCIAL to json.optString("social").trim(),
            RewriteTone.POLITE to json.optString("polite").trim(),
            RewriteTone.EMOTIVE to json.optString("emotive").trim()
        ).filterValues { it.isNotEmpty() }
    }

    fun streamTextEnhancement(
        sourceText: String,
        enhancement: TextEnhancement,
        languageName: String = "English"
    ): Flow<String> = flow {
        val prompt = """
            ${enhancement.instruction}.
            Keep the output in $languageName (matching the input language if different).
            Return ONLY the improved text without quotes, labels, or explanation.
            
            Text:
            $sourceText
        """.trimIndent()

        emitStreamedPrompt(prompt) { emit(it) }
    }

    fun streamComposeDraft(
        topic: String,
        tone: RewriteTone,
        format: ComposeFormat,
        length: ComposeLength,
        languageName: String = "English"
    ): Flow<String> = flow {
        val prompt = """
            Write a polished ${format.label} in $languageName about the topic below.
            Tone: ${tone.label} (${tone.instruction}).
            Length: ${length.label} (${length.guidance}).
            Return ONLY the ready-to-send draft with no extra commentary.
            
            Topic / Notes:
            $topic
        """.trimIndent()

        emitStreamedPrompt(prompt) { emit(it) }
    }

    fun streamTranslation(
        text: String,
        sourceLanguageName: String,
        targetLanguageName: String,
        preferFreeGoogle: Boolean = false
    ): Flow<String> = flow {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            emit("")
            return@flow
        }

        if (preferFreeGoogle) {
            val translated = translateViaFreeGoogle(cleanText, sourceLanguageName, targetLanguageName)
            emit(translated)
            return@flow
        }

        val sourceInstruction = if (sourceLanguageName.equals("Auto-Detect", ignoreCase = true)) {
            "Automatically detect the source language"
        } else {
            "Translate from $sourceLanguageName"
        }
        val prompt = """
            $sourceInstruction and translate the following text accurately into $targetLanguageName.
            Preserve the natural tone, meaning, proper names, numbers, mixed-language phrasing, punctuation, emojis, and natural script direction (including RTL scripts like Urdu or Arabic).
            Return ONLY the translated text without quotes, labels, pronunciation notes, or explanation.

            Text:
            $cleanText
        """.trimIndent()

        var emittedAny = false
        var aiFailure: Exception? = null
        val isFirebaseConfigured = runCatching {
            FirebaseApp.getInstance()
            true
        }.getOrDefault(false)

        if (isFirebaseConfigured) {
            try {
                emitStreamedPrompt(prompt) { chunk ->
                    if (chunk.isNotBlank()) {
                        emittedAny = true
                        emit(chunk)
                    }
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                aiFailure = e
                Log.w(TAG, "AI translation timed out, falling back to free Google Translator", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                aiFailure = e
                Log.w(TAG, "AI translation failed, falling back to free Google Translator", e)
            }
        }

        if (!emittedAny) {
            try {
                val googleResult = translateViaFreeGoogle(cleanText, sourceLanguageName, targetLanguageName)
                if (googleResult.isNotBlank()) {
                    emit(googleResult)
                    return@flow
                }
            } catch (fallbackErr: CancellationException) {
                throw fallbackErr
            } catch (fallbackErr: Exception) {
                Log.e(TAG, "Free Google Translator fallback failed; trying on-device translation", fallbackErr)
                try {
                    val offlineResult = translateOffline(cleanText, sourceLanguageName, targetLanguageName)
                    if (offlineResult.isNotBlank()) {
                        emit(offlineResult)
                        return@flow
                    }
                } catch (offlineErr: CancellationException) {
                    throw offlineErr
                } catch (offlineErr: Exception) {
                    Log.w(TAG, "On-device translation is unavailable for this language pair", offlineErr)
                    throw IllegalStateException(
                        "Online translation failed and offline translation is not ready for this language pair. " +
                            "For offline use, select a specific source language and download its model while online. " +
                            (aiFailure?.localizedMessage ?: fallbackErr.localizedMessage ?: offlineErr.localizedMessage ?: "Translation unavailable."),
                        offlineErr
                    )
                }
            }
            if (aiFailure != null) throw aiFailure
        }
    }

    /**
     * On-device translation fallback. Models are downloaded on first use and cached by ML Kit;
     * subsequent translations can run without a network connection. Auto-detect is intentionally
     * not guessed here because ML Kit Translate requires an explicit source language.
     */
    suspend fun translateOffline(
        text: String,
        sourceLanguageName: String,
        targetLanguageName: String
    ): String = withContext(Dispatchers.IO) {
        val sourceCode = toMlKitLanguageCode(LanguageCatalog.resolveTranslateCode(sourceLanguageName))
        val targetCode = toMlKitLanguageCode(LanguageCatalog.resolveTranslateCode(targetLanguageName))
        require(sourceCode != null && sourceCode != "auto") {
            "Choose a source language for offline translation; Auto-Detect requires an online service."
        }
        require(targetCode != null && targetCode != "auto") {
            "This target language is not supported by the on-device translator."
        }
        require(sourceCode != targetCode) { "Source and target languages must be different." }
        val translator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(sourceCode)
                .setTargetLanguage(targetCode)
                .build()
        )
        try {
            Tasks.await(translator.downloadModelIfNeeded(DownloadConditions.Builder().build()))
            val chunks = splitTranslationText(text, 3500)
            val result = StringBuilder()
            chunks.forEachIndexed { index, chunk ->
                if (index > 0) result.append("")
                result.append(Tasks.await(translator.translate(chunk)))
            }
            result.toString()
        } finally {
            translator.close()
        }
    }

    private fun toMlKitLanguageCode(code: String): String? {
        val normalized = when (code.lowercase()) {
            "auto" -> "auto"
            "iw" -> "he"
            "jw" -> "jv"
            "zh-tw", "zh-cn" -> "zh"
            "tl" -> "tl"
            else -> code.lowercase().substringBefore('-')
        }
        return if (normalized == "auto") normalized else TranslateLanguage.fromLanguageTag(normalized)
    }

    private fun splitTranslationText(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val chunks = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            var end = minOf(start + maxChars, text.length)
            if (end < text.length) {
                val newline = text.lastIndexOf('\\n', end)
                val space = text.lastIndexOf(' ', end)
                val boundary = maxOf(newline, space)
                if (boundary > start + maxChars / 2) end = boundary + 1
            }
            if (end <= start) end = minOf(start + maxChars, text.length)
            chunks += text.substring(start, end)
            start = end
        }
        return chunks
    }

    suspend fun translateViaFreeGoogle(
        text: String,
        sourceLanguageName: String,
        targetLanguageName: String
    ): String = withContext(Dispatchers.IO) {
        val sl = LanguageCatalog.resolveTranslateCode(sourceLanguageName)
        val tl = LanguageCatalog.resolveTranslateCode(targetLanguageName)
        val encodedQ = URLEncoder.encode(text, "UTF-8")
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$sl&tl=$tl&dt=t&q=$encodedQ"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Android)")
            .get()
            .build()

        freeTranslateClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Google Translator HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) {
                throw IllegalStateException("Google Translator returned empty response")
            }
            val root = JSONArray(body)
            val clauses = root.optJSONArray(0)
                ?: throw IllegalStateException("Unexpected Google Translator response format")
            val result = StringBuilder()
            for (i in 0 until clauses.length()) {
                val clause = clauses.optJSONArray(i) ?: continue
                val piece = clause.optString(0)
                if (piece.isNotEmpty() && piece != "null") {
                    result.append(piece)
                }
            }
            val finalStr = result.toString().trim()
            if (finalStr.isBlank()) {
                throw IllegalStateException("Google Translator returned blank translation")
            }
            finalStr
        }
    }

    private suspend fun emitStreamedPrompt(
        prompt: String,
        onAccumulated: suspend (String) -> Unit
    ) {
        val accumulated = StringBuilder()
        var emittedPrimary = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryCopilotModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedPrimary = true
                        accumulated.append(delta)
                        onAccumulated(accumulated.toString())
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (emittedPrimary && accumulated.isNotBlank()) return
            val fallbackAccumulated = StringBuilder()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                fallbackCopilotModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        fallbackAccumulated.append(delta)
                        onAccumulated(fallbackAccumulated.toString())
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (emittedPrimary && accumulated.isNotBlank()) return
            var fallbackSucceeded = false
            if (isTransientAiFailure(e)) {
                val fallbackAccumulated = StringBuilder()
                try {
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        fallbackCopilotModel.generateContentStream(prompt).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                fallbackSucceeded = true
                                fallbackAccumulated.append(delta)
                                onAccumulated(fallbackAccumulated.toString())
                            }
                        }
                    }
                } catch (fallbackErr: CancellationException) {
                    throw fallbackErr
                } catch (fallbackErr: Exception) {
                    Log.w(TAG, "Fallback Firebase model failed; switching to free Pollinations AI", fallbackErr)
                }
            }
            if (!fallbackSucceeded) {
                val freeReply = queryFreeCopilotAi(
                    systemPrompt = "Return only the requested text with no extra commentary or markdown fences.",
                    userPrompt = prompt
                )
                onAccumulated(freeReply)
            }
        }
    }

    suspend fun queryFreeCopilotAi(
        systemPrompt: String,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("model", "openai")
            put(
                "messages",
                JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", systemPrompt))
                    put(JSONObject().put("role", "user").put("content", userPrompt))
                }
            )
            put("private", true)
        }
        val request = Request.Builder()
            .url("https://text.pollinations.ai/openai")
            .header("Content-Type", "application/json")
            .header("User-Agent", "EncodalSwiftKey-Android")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val longClient = freeTranslateClient.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()

        longClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Free AI backup HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty().trim()
            if (body.isBlank()) throw IllegalStateException("Free AI backup returned empty text.")
            val root = runCatching { JSONObject(body) }.getOrNull()
            val content = root
                ?.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                ?.trim()
            content?.takeIf { it.isNotBlank() } ?: body
        }
    }

    suspend fun checkGrammarViaLanguageTool(
        text: String,
        languageCode: String = "en-US"
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder()
            .add("text", text)
            .add("language", languageCode)
            .build()
        val request = Request.Builder()
            .url("https://api.languagetool.org/v2/check")
            .header("User-Agent", "EncodalSwiftKey-Android")
            .post(formBody)
            .build()

        freeTranslateClient.newBuilder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
            .newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("LanguageTool HTTP ${response.code}")
                }
                val root = JSONObject(response.body?.string().orEmpty())
                val matches = root.optJSONArray("matches") ?: JSONArray()
                if (matches.length() == 0) {
                    return@withContext text to "No grammar or spelling errors found."
                }
                val edits = mutableListOf<Triple<Int, Int, String>>()
                val explanations = mutableListOf<String>()
                for (i in 0 until matches.length()) {
                    val m = matches.optJSONObject(i) ?: continue
                    val offset = m.optInt("offset", -1)
                    val length = m.optInt("length", 0)
                    val replacements = m.optJSONArray("replacements")
                    val best = replacements?.optJSONObject(0)?.optString("value").orEmpty()
                    val msg = m.optString("message").trim()
                    if (offset >= 0 && length > 0 && best.isNotBlank()) {
                        edits.add(Triple(offset, length, best))
                    }
                    if (msg.isNotBlank() && explanations.size < 2) {
                        explanations.add(msg)
                    }
                }
                var corrected = text
                // Apply from back to front so character offsets stay accurate
                edits.sortedByDescending { it.first }.forEach { (offset, length, repl) ->
                    val end = (offset + length).coerceAtMost(corrected.length)
                    if (offset in 0..corrected.length && end > offset) {
                        corrected = corrected.substring(0, offset) + repl + corrected.substring(end)
                    }
                }
                val summary = explanations.joinToString(" ")
                    .ifBlank { "Applied grammar and spelling refinements." }
                corrected to summary
            }
    }

    private fun extractJsonObjectString(raw: String): String {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        return if (start >= 0 && end > start) raw.substring(start, end + 1) else raw
    }

    suspend fun analyzeAndSmartFix(text: String, activeLanguageName: String): SmartFixResult {
        val prompt = """
            Analyze this mobile keyboard message in $activeLanguageName:
            "$text"
            1. Provide a grammar, verb-tense, and spelling corrected version ("correctedText") while strictly preserving the user's intended meaning.
            2. Provide a concise 1-sentence explanation ("grammarExplanation") describing why any grammar, tense, or spelling fix was made (e.g., verb tense matching time markers), or "No grammar or spelling errors found." if already correct.
            3. Provide 3 concise natural next-reply or continuation phrases ("quickReplies") and 4 fitting emojis ("suggestedEmojis").
        """.trimIndent()

        val firebaseResult = runCatching {
            val jsonString = runWithFallback(
                primary = primarySmartFixModel,
                fallback = fallbackSmartFixModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            val json = JSONObject(jsonString)
            val corrected = json.optString("correctedText", text)
            val explanation = json.optString("grammarExplanation", "").trim()
            val repliesArr = json.optJSONArray("quickReplies")
            val replies = buildList {
                if (repliesArr != null) {
                    for (i in 0 until repliesArr.length()) add(repliesArr.getString(i))
                }
            }
            val emojisArr = json.optJSONArray("suggestedEmojis")
            val emojis = buildList {
                if (emojisArr != null) {
                    for (i in 0 until emojisArr.length()) add(emojisArr.getString(i))
                }
            }
            SmartFixResult(corrected, explanation, replies, emojis)
        }
        if (firebaseResult.isSuccess) return firebaseResult.getOrThrow()

        // Free LanguageTool + Pollinations fallback so Smart Fix always works
        val ltResult = runCatching {
            val ltLang = if (activeLanguageName.contains("English", ignoreCase = true)) "en-US" else "auto"
            checkGrammarViaLanguageTool(text, ltLang)
        }.getOrNull()

        val aiJsonFallback = runCatching {
            val raw = queryFreeCopilotAi(
                systemPrompt = "Return valid raw JSON with keys correctedText (string), grammarExplanation (string), quickReplies (array of 3 short strings), suggestedEmojis (array of 4 emojis).",
                userPrompt = prompt
            )
            JSONObject(extractJsonObjectString(raw))
        }.getOrNull()

        if (ltResult != null || aiJsonFallback != null) {
            val corrected = ltResult?.first?.takeIf { it.isNotBlank() && it != text }
                ?: aiJsonFallback?.optString("correctedText", text)?.takeIf { it.isNotBlank() }
                ?: ltResult?.first
                ?: text
            val explanation = ltResult?.second?.takeIf { it.isNotBlank() }
                ?: aiJsonFallback?.optString("grammarExplanation", "").orEmpty()
            val replies = buildList {
                val arr = aiJsonFallback?.optJSONArray("quickReplies")
                if (arr != null) {
                    for (i in 0 until arr.length()) add(arr.optString(i))
                }
            }.filter { it.isNotBlank() }
            val emojis = buildList {
                val arr = aiJsonFallback?.optJSONArray("suggestedEmojis")
                if (arr != null) {
                    for (i in 0 until arr.length()) add(arr.optString(i))
                }
            }.filter { it.isNotBlank() }
            return SmartFixResult(
                correctedText = corrected,
                grammarExplanation = explanation,
                quickReplies = replies,
                suggestedEmojis = emojis
            )
        }

        throw firebaseResult.exceptionOrNull() ?: IllegalStateException("Grammar check unavailable right now.")
    }

    suspend fun generateImageOrMeme(
        prompt: String,
        style: AiArtStyle,
        topCaption: String,
        bottomCaption: String
    ): Bitmap {
        val fullPrompt = "$prompt, ${style.promptSuffix}, no text or watermarks in the image"
        val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
            val response = imageModel.generateContent(fullPrompt)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException("No image was returned by the model.")
        }
        return if (topCaption.isNotBlank() || bottomCaption.isNotBlank()) {
            overlayMemeCaptions(bitmap, topCaption.trim(), bottomCaption.trim())
        } else {
            bitmap
        }
    }

    suspend fun extractMultilingualTextFromImage(
        bitmap: Bitmap,
        scriptHint: String
    ): String {
        val prompt = content {
            image(bitmap)
            text(
                "Extract all visible text from this image.\n" +
                    "Script focus: $scriptHint.\n" +
                    "Preserve original spelling, line breaks, numbers, and RTL reading order. " +
                    "Return ONLY the extracted text with no commentary or markdown fences."
            )
        }
        val response = runWithFallback(
            primary = primaryOcrModel,
            fallback = fallbackOcrModel
        ) { model ->
            model.generateContent(prompt)
        }
        return response.text.orEmpty().trim()
    }

    private fun overlayMemeCaptions(source: Bitmap, top: String, bottom: String): Bitmap {
        val mutable = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(mutable)
        val w = mutable.width.toFloat()
        val h = mutable.height.toFloat()
        val textSize = (w * 0.085f).coerceIn(36f, 110f)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.textSize = textSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val strokePaint = Paint(fillPaint).apply {
            color = Color.BLACK
            this.style = Paint.Style.STROKE
            strokeWidth = (textSize * 0.14f).coerceAtLeast(4f)
            strokeJoin = Paint.Join.ROUND
        }

        fun drawWrappedLine(text: String, startY: Float, isBottom: Boolean) {
            val upper = text.uppercase()
            val words = upper.split(" ")
            val lines = mutableListOf<String>()
            var currentLine = StringBuilder()
            val maxWidth = w * 0.9f
            for (word in words) {
                val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
                if (fillPaint.measureText(candidate) <= maxWidth) {
                    currentLine = StringBuilder(candidate)
                } else {
                    if (currentLine.isNotEmpty()) lines.add(currentLine.toString())
                    currentLine = StringBuilder(word)
                }
            }
            if (currentLine.isNotEmpty()) lines.add(currentLine.toString())

            val lineHeight = textSize * 1.15f
            val baseY = if (isBottom) {
                startY - (lines.size - 1) * lineHeight
            } else {
                startY
            }

            lines.forEachIndexed { index, line ->
                val y = baseY + index * lineHeight
                canvas.drawText(line, w / 2f, y, strokePaint)
                canvas.drawText(line, w / 2f, y, fillPaint)
            }
        }

        if (top.isNotBlank()) {
            drawWrappedLine(top, textSize * 1.25f, isBottom = false)
        }
        if (bottom.isNotBlank()) {
            drawWrappedLine(bottom, h - textSize * 0.45f, isBottom = true)
        }
        return mutable
    }
}
