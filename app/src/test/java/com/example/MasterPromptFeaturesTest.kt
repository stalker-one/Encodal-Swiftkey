package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ClipboardItemEntity
import com.example.data.local.SwiftKeyDatabase
import com.example.data.local.SwiftKeyLocalRepository
import com.example.data.prefs.KeyboardPreferences
import com.example.ime.SystemClipboardMonitor
import com.example.ime.RamblerVoiceProcessor
import com.example.ime.EditorSnapshot
import com.example.ime.TextEditHistory
import com.example.ime.VoiceCommandType
import com.example.ime.VoiceEditGuard
import com.example.keyboard.engine.InlineGrammarEngine
import com.example.keyboard.engine.PredictionAndSwipeEngine
import com.example.keyboard.model.EmojiAndGifCatalog
import com.example.ocr.OcrRecognitionResult
import com.example.ocr.OcrTextRecognizerHelper
import com.example.update.GitHubReleaseUpdater
import com.example.update.UpdateCheckScheduler
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MasterPromptFeaturesTest {

    private lateinit var context: Context
    private lateinit var db: SwiftKeyDatabase
    private lateinit var localRepo: SwiftKeyLocalRepository
    private lateinit var predictionEngine: PredictionAndSwipeEngine

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SwiftKeyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        localRepo = SwiftKeyLocalRepository(context, db.swiftKeyDao())
        predictionEngine = PredictionAndSwipeEngine(localRepo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun textEditHistory_preservesCursorContextAndRejectsStaleUndoRedo() {
        val history = TextEditHistory(maxEntries = 3)
        val before = EditorSnapshot("hello ", "world")
        val after = EditorSnapshot("hello brave ", "world")
        history.record(before, after)
        assertTrue(history.canUndo)
        assertFalse(history.canRedo)
        assertEquals(before, history.undo(after))
        assertFalse(history.canUndo)
        assertTrue(history.canRedo)
        assertEquals(after, history.redo(before))
        assertTrue(history.canUndo)
        assertNull(history.undo(EditorSnapshot("unrelated", "text")))
        assertTrue(history.canUndo)
    }

    @Test
    fun textEditHistory_boundsEntriesAndClearsRedoOnNewEdit() {
        val history = TextEditHistory(maxEntries = 2)
        val a = EditorSnapshot("", "a")
        val b = EditorSnapshot("a", "")
        val c = EditorSnapshot("b", "")
        val d = EditorSnapshot("c", "")
        history.record(a, b)
        history.record(b, c)
        history.record(c, d)
        assertEquals(2, history.undoCount)
        assertEquals(c, history.undo(d))
        history.record(c, EditorSnapshot("new", ""))
        assertFalse(history.canRedo)
    }

    // --- A. Voice commands, spoken punctuation & edit guard ---

    @Test
    fun ramblerVoiceProcessor_parsesVoiceEditingAndAiCommands() {
        assertEquals(
            VoiceCommandType.DELETE_LAST_WORD,
            RamblerVoiceProcessor.parseVoiceCommand("delete last word").type
        )
        assertEquals(
            VoiceCommandType.DELETE_LAST_WORD,
            RamblerVoiceProcessor.parseVoiceCommand("Scratch that word.").type
        )
        assertEquals(
            VoiceCommandType.DELETE_LAST_SENTENCE,
            RamblerVoiceProcessor.parseVoiceCommand("delete last sentence").type
        )
        assertEquals(
            VoiceCommandType.NEW_LINE,
            RamblerVoiceProcessor.parseVoiceCommand("new line").type
        )
        assertEquals(
            VoiceCommandType.NEW_PARAGRAPH,
            RamblerVoiceProcessor.parseVoiceCommand("Next paragraph").type
        )
        val rewrite = RamblerVoiceProcessor.parseVoiceCommand("rewrite this more polite")
        assertEquals(VoiceCommandType.AI_REWRITE, rewrite.type)
        assertTrue(rewrite.payload.contains("polite"))
        assertEquals(
            VoiceCommandType.NONE,
            RamblerVoiceProcessor.parseVoiceCommand("hello how are you").type
        )
    }

    @Test
    fun ramblerVoiceProcessor_appliesSpokenPunctuationAndDeletesWordsOrSentences() {
        assertEquals(
            "Hello, world?",
            RamblerVoiceProcessor.process("hello comma world question mark")
                .replaceFirstChar { it.uppercaseChar() }
        )
        assertEquals(
            "First sentence.\nSecond line",
            RamblerVoiceProcessor.process("First sentence period new line Second line")
        )

        assertEquals("Hello ", RamblerVoiceProcessor.deleteLastWord("Hello world"))
        assertEquals("", RamblerVoiceProcessor.deleteLastWord("singleword"))
        assertEquals(
            "First sentence. ",
            RamblerVoiceProcessor.deleteLastSentence("First sentence. Second sentence")
        )
        assertEquals(
            "First sentence. ",
            RamblerVoiceProcessor.deleteLastSentence("First sentence. Second sentence.")
        )
        assertEquals("", RamblerVoiceProcessor.deleteLastSentence("Only one sentence"))
    }

    @Test
    fun voiceEditGuard_preventsOverwritingManualEditsDuringAsyncPolish() {
        assertTrue(VoiceEditGuard.canAutoApply("hello world", "hello world"))
        assertFalse(VoiceEditGuard.canAutoApply("hello world", "hello world edited"))
        assertFalse(VoiceEditGuard.canAutoApply("draft", ""))
    }

    // --- B & C. Inline spelling candidates & on-device grammar checker ---

    @Test
    fun inlineGrammarEngine_detectsCommonEnglishIssuesAndRespectsDismissAndLanguage() {
        val repeated = InlineGrammarEngine.analyze("This is the the test", languageCode = "en_us")
        assertTrue(repeated.any { it.original.equals("the the", ignoreCase = true) && it.replacement.equals("the", ignoreCase = true) })

        val agreement = InlineGrammarEngine.analyze("He go to work", languageCode = "en_us")
        assertTrue(agreement.any { it.replacement == "He goes" })

        val extraSpace = InlineGrammarEngine.analyze("Hello , world  today", languageCode = "en_us")
        assertTrue(extraSpace.any { it.reason == "Extra space before punctuation" })
        assertTrue(extraSpace.any { it.reason == "Extra space" })

        val apostrophe = InlineGrammarEngine.analyze("i dont know", languageCode = "en_us")
        assertTrue(apostrophe.any { it.original == "dont" && it.replacement == "don't" })
        assertTrue(apostrophe.any { it.original == "i" && it.replacement == "I" })

        // Lowercase "id" must not be rewritten automatically
        val idCheck = InlineGrammarEngine.analyze("show your id card", languageCode = "en_us")
        assertTrue(idCheck.none { it.original.equals("id", ignoreCase = true) })

        // Non-English language skips English grammar rules
        val urdu = InlineGrammarEngine.analyze("the the dont", languageCode = "ur_pk")
        assertTrue(urdu.isEmpty())

        // Dismiss key suppresses suggestion & applySuggestion returns null on stale text
        val first = repeated.first()
        val afterDismiss = InlineGrammarEngine.analyze(
            text = "This is the the test",
            languageCode = "en_us",
            dismissedKeys = setOf(first.stableKey)
        )
        assertTrue(afterDismiss.none { it.stableKey == first.stableKey })
        assertEquals("This is the test", InlineGrammarEngine.applySuggestion("This is the the test", first))
        assertNull(InlineGrammarEngine.applySuggestion("Changed completely", first))
    }

    @Test
    fun inlineGrammarEngine_appliesSafeRepeatedWordAndSpacingRulesOutsideEnglish() {
        val spanish = InlineGrammarEngine.analyze("Esto es muy muy bueno", languageCode = "es_es")
        assertTrue("Expected a repeated-word cleanup for Spanish: $spanish", spanish.any {
            it.original == "muy muy" && it.replacement == "muy" && it.reason == "Repeated word"
        })

        val french = InlineGrammarEngine.analyze("Bonjour  , monde", languageCode = "fr_fr")
        assertTrue("Expected conservative spacing cleanup for French: $french", french.any {
            it.reason == "Extra space before punctuation"
        })

        // English-only grammar rules must not leak into other language profiles.
        val german = InlineGrammarEngine.analyze("i dont know", languageCode = "de_de")
        assertTrue(german.none { it.replacement == "I" || it.replacement == "don't" })
    }

    @Test
    fun predictionEngine_suggestSpellingCandidatesReturnsRankedFixesForTypos() {
        val candidates = predictionEngine.suggestSpellingCandidates("recieved", listOf("en_us"), limit = 3)
        assertTrue("Expected 'received' in $candidates", candidates.any { it.equals("received", ignoreCase = true) })

        val mesageCandidates = predictionEngine.suggestSpellingCandidates("mesage", listOf("en_us"), limit = 3)
        assertTrue("Expected 'message' in $mesageCandidates", mesageCandidates.any { it.equals("message", ignoreCase = true) })

        val cleanWord = predictionEngine.suggestSpellingCandidates("hello", listOf("en_us"), limit = 3)
        assertTrue("Expected empty candidates for already-correct word, got $cleanWord", cleanWord.isEmpty())
    }

    @Test
    fun clipboardSuggestions_keepSystemClipboardSeparateAndSortHistoryNewestFirst() {
        val now = System.currentTimeMillis()
        val items = listOf(
            ClipboardItemEntity(id = 11L, text = "older typed word", createdAt = now - 2_000L),
            ClipboardItemEntity(id = 12L, text = "copied link https://example.com", createdAt = now - 3_000L),
            ClipboardItemEntity(id = 13L, text = "newest typed word", createdAt = now - 1_000L),
            ClipboardItemEntity(id = 15L, text = "same-time newer id", createdAt = now - 1_000L),
            ClipboardItemEntity(id = 14L, text = "same-time older id", createdAt = now - 1_000L)
        )

        val snippets = SystemClipboardMonitor.selectRecentClipboardSnippets(
            items = items,
            activeCopiedText = "copied link https://example.com",
            nowMs = now
        )

        assertEquals(listOf("same-time newer id", "same-time older id", "newest typed word"), snippets)
        assertFalse(snippets.contains("copied link https://example.com"))
    }

    @Test
    fun learnedVocabulary_supportsNumericTokensAndPredictsThemByPrefix() = runTest {
        localRepo.recordTypedWord("2027", null, "en_us")
        localRepo.recordTypedWord("7", null, "en_us")
        assertNotNull("Multi-digit values should be learned", localRepo.getLearnedWord("2027", "en_us"))
        assertNotNull("Single-digit values should be learned", localRepo.getLearnedWord("7", "en_us"))

        predictionEngine.noteLearnedWord("2027")
        predictionEngine.noteLearnedWord("7")
        val twoZero = predictionEngine.predictFast(
            currentToken = "20",
            previousWord = null,
            activeLanguageCodes = listOf("en_us"),
            autoCorrectEnabled = false,
            currentLanguageCode = "en_us"
        )
        assertTrue("Expected learned numeric completion in $twoZero", listOf(twoZero.left, twoZero.center, twoZero.right).any { it == "2027" })
    }

    @Test
    fun clipboardRepository_preservesLargeTextWithoutTruncatingAndSupportsExpiry() = runTest {
        val largeText = buildString {
            repeat(120_000) { append(('a'.code + (it % 26)).toChar()) }
        }
        val saved = localRepo.saveClipboardText(largeText)
        assertNotNull(saved)
        assertEquals("Large clipboard entry must remain intact", largeText.length, saved!!.text.length)
        assertEquals("Large clipboard content must not be truncated", largeText, saved.text)

        val old = localRepo.saveClipboardText("expired unpinned item")!!
        db.swiftKeyDao().updateClipboardPinnedAndTime(old.id, false, System.currentTimeMillis() - 72L * 3_600_000L)
        localRepo.pruneExpiredUnpinnedClipboard(retentionHours = 24)
        assertNull(db.swiftKeyDao().getClipboardItemById(old.id))
    }

    // --- D. Clipboard storage cap preserving pinned items ---

    @Test
    fun clipboardCap_prunesOldUnpinnedBeyond200WhilePreservingAllPinned() = runTest {
        val dao = db.swiftKeyDao()
        val baseTime = 1_750_000_000_000L

        // Insert 5 pinned clips that are older than every unpinned clip
        repeat(5) { idx ->
            dao.insertClipboardItem(
                ClipboardItemEntity(
                    text = "pinned_$idx",
                    isPinned = true,
                    createdAt = baseTime + idx
                )
            )
        }
        // Insert 215 unpinned clips
        repeat(215) { idx ->
            dao.insertClipboardItem(
                ClipboardItemEntity(
                    text = "unpinned_$idx",
                    isPinned = false,
                    createdAt = baseTime + 1_000L + idx
                )
            )
        }

        localRepo.enforceUnpinnedClipboardCap(maxKeep = SwiftKeyLocalRepository.MAX_UNPINNED_CLIPS)

        val remaining = dao.getAllClipboardItemsOnce()
        val pinned = remaining.filter { it.isPinned }
        val unpinned = remaining.filter { !it.isPinned }
        assertEquals(5, pinned.size)
        assertEquals(SwiftKeyLocalRepository.MAX_UNPINNED_CLIPS, unpinned.size)
        assertTrue(unpinned.any { it.text == "unpinned_214" })
        assertFalse(unpinned.any { it.text == "unpinned_0" })
    }

    // --- E. OCR helper result mapping ---

    @Test
    fun ocrTextRecognizerHelper_mapsRecognizedTextAndErrorsCleanly() {
        val success = OcrTextRecognizerHelper.mapRecognizedText("  Hello OCR  ", blockCount = 2)
        assertTrue(success is OcrRecognitionResult.Success)
        success as OcrRecognitionResult.Success
        assertEquals("Hello OCR", success.text)
        assertEquals(2, success.blockCount)

        assertEquals(OcrRecognitionResult.Empty, OcrTextRecognizerHelper.mapRecognizedText("   \n  ", blockCount = 0))

        val error = OcrTextRecognizerHelper.mapThrowableToError(IllegalStateException("Decoder failed"))
        assertTrue(error.message.contains("Decoder failed"))
    }

    // --- F. Emoji synonym search & skin-tone variants (including ZWJ) ---

    @Test
    fun emojiCatalog_synonymSearchAndSkinToneVariantsWorkProperly() {
        val happyResults = EmojiAndGifCatalog.searchEmojis("happy")
        assertTrue("Expected smile emoji for 'happy' synonym search", happyResults.isNotEmpty())

        val laughResults = EmojiAndGifCatalog.searchEmojis("laugh")
        assertTrue("Expected laugh results", laughResults.isNotEmpty())

        val thumbsVariants = EmojiAndGifCatalog.skinToneVariantsFor("👍")
        assertTrue("Expected base + 5 skin tone variants for 👍, got ${thumbsVariants.size}", thumbsVariants.size == 6)
        assertEquals("👍", thumbsVariants.first())
        assertTrue(thumbsVariants.drop(1).all { it.startsWith("👍") && it.length > 2 })

        // ZWJ sequence keeps tail after applying skin tone modifier to lead code point
        val zwjSample = "🤷\u200D♂\uFE0F"
        val zwjVariants = EmojiAndGifCatalog.skinToneVariantsFor(zwjSample)
        if (zwjVariants.isNotEmpty()) {
            assertEquals(6, zwjVariants.size)
            assertTrue(zwjVariants.drop(1).all { it.contains("\u200D♂") })
        }

        // Unsupported non-human emoji returns empty variants list
        assertTrue(EmojiAndGifCatalog.skinToneVariantsFor("🔥").isEmpty())
    }

    // --- G & H. Preferences defaults, WorkManager constants & updater version comparison ---

    @Test
    fun keyboardPreferencesAndUpdateScheduler_exposeExpectedDefaults() {
        val defaults = KeyboardPreferences()
        assertTrue(defaults.inlineSpellingEnabled)
        assertFalse(defaults.dynamicColorEnabled)
        assertTrue(defaults.roundedKeycapsEnabled)
        assertTrue(defaults.updateNotificationsEnabled)

        assertEquals("encodal_updates", UpdateCheckScheduler.NOTIFICATION_CHANNEL_ID)
        assertEquals(8L, UpdateCheckScheduler.REPEAT_INTERVAL_HOURS)
        assertTrue(GitHubReleaseUpdater.isRemoteVersionNewer(remoteTag = "v2.0.0", currentVersion = "1.9.9"))
        assertFalse(GitHubReleaseUpdater.isRemoteVersionNewer(remoteTag = "v1.0.0", currentVersion = "1.0.0"))
        assertNotNull(UpdateCheckScheduler.UNIQUE_WORK_NAME)
    }

    @Test
    fun systemClipboardMonitor_extractsTextAndLinksAndSkipsSensitiveOrBlankClips() {
        val plain = android.content.ClipData.newPlainText("copied", "  Hello copied text  ")
        assertEquals("Hello copied text", com.example.ime.SystemClipboardMonitor.extractCopiedTextOrLink(plain, context))
        assertFalse(com.example.ime.SystemClipboardMonitor.isLink("Hello copied text"))

        val urlClip = android.content.ClipData.newPlainText("url", "https://example.com/page")
        assertEquals("https://example.com/page", com.example.ime.SystemClipboardMonitor.extractCopiedTextOrLink(urlClip, context))
        assertTrue(com.example.ime.SystemClipboardMonitor.isLink("https://example.com/page"))
        assertTrue(com.example.ime.SystemClipboardMonitor.isLink("www.example.com"))

        val blankClip = android.content.ClipData.newPlainText("blank", "   \n  ")
        assertNull(com.example.ime.SystemClipboardMonitor.extractCopiedTextOrLink(blankClip, context))

        val hugeClip = android.content.ClipData.newPlainText("huge", "a".repeat(com.example.ime.SystemClipboardMonitor.MAX_CLIP_LENGTH + 1))
        assertNull(com.example.ime.SystemClipboardMonitor.extractCopiedTextOrLink(hugeClip, context))

        val sensitiveClip = android.content.ClipData.newPlainText("secret", "my-password-123").apply {
            description.extras = android.os.PersistableBundle().apply {
                putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        assertNull(com.example.ime.SystemClipboardMonitor.extractCopiedTextOrLink(sensitiveClip, context))
    }

    @Test
    fun systemClipboardMonitor_selectsOnlyRecentDistinctUnpinnedSnippets() {
        val now = 1_750_000_000_000L
        val items = listOf(
            ClipboardItemEntity(id = 1, text = "Old pinned note", isPinned = true, createdAt = now - 60_000L),
            ClipboardItemEntity(id = 2, text = "Active duplicate", isPinned = false, createdAt = now - 30_000L),
            ClipboardItemEntity(id = 3, text = "Expired clip", isPinned = false, createdAt = now - (30L * 3_600_000L)),
            ClipboardItemEntity(id = 4, text = "Newest snippet", isPinned = false, createdAt = now - 10_000L),
            ClipboardItemEntity(id = 5, text = "Second snippet", isPinned = false, createdAt = now - 20_000L),
            ClipboardItemEntity(id = 6, text = "newest snippet", isPinned = false, createdAt = now - 25_000L)
        )
        val snippets = com.example.ime.SystemClipboardMonitor.selectRecentClipboardSnippets(
            items = items,
            activeCopiedText = "active duplicate",
            nowMs = now,
            maxCount = 3
        )
        assertEquals(listOf("Newest snippet", "Second snippet"), snippets)

        val extendedRetention = com.example.ime.SystemClipboardMonitor.selectRecentClipboardSnippets(
            items = listOf(
                ClipboardItemEntity(id = 7, text = "Yesterday saved clip", createdAt = now - (30L * 3_600_000L))
            ),
            activeCopiedText = null,
            nowMs = now,
            maxCount = 3,
            maxAgeMs = 168L * 3_600_000L
        )
        assertEquals(listOf("Yesterday saved clip"), extendedRetention)
    }

    @Test
    fun ramblerVoiceProcessor_normalizesRmsDbSafely() {
        assertEquals(0f, RamblerVoiceProcessor.normalizeRmsDb(-5f), 0.001f)
        assertEquals(0f, RamblerVoiceProcessor.normalizeRmsDb(Float.NaN), 0.001f)
        assertEquals(0.5f, RamblerVoiceProcessor.normalizeRmsDb(4f), 0.001f)
        assertEquals(1f, RamblerVoiceProcessor.normalizeRmsDb(15f), 0.001f)
    }

    // --- I. Multilingual voice commands, fillers & RTL sentence deletion ---

    @Test
    fun ramblerVoiceProcessor_supportsUrduArabicAndRomanUrduCommandsAndCleanup() {
        // Urdu commands & spoken punctuation
        assertEquals(
            VoiceCommandType.DELETE_LAST_WORD,
            RamblerVoiceProcessor.parseVoiceCommand("آخری لفظ مٹاؤ", "ur_pk").type
        )
        assertEquals(
            VoiceCommandType.DELETE_LAST_SENTENCE,
            RamblerVoiceProcessor.parseVoiceCommand("آخری جملہ حذف کرو", "ur_pk").type
        )
        assertEquals(
            VoiceCommandType.NEW_LINE,
            RamblerVoiceProcessor.parseVoiceCommand("نئی لائن", "ur_pk").type
        )
        assertEquals(
            VoiceCommandType.AI_REWRITE,
            RamblerVoiceProcessor.parseVoiceCommand("اسے دوبارہ لکھو", "ur_pk").type
        )
        val urduClean = RamblerVoiceProcessor.processDetailed("امم آپ کیسے ہیں سوالیہ نشان", enabled = true, languageCode = "ur_pk")
        assertTrue("Expected Urdu filler removed", urduClean.fillersRemovedCount >= 1)
        assertEquals("آپ کیسے ہیں؟", urduClean.cleanedText)

        // Arabic commands & spoken punctuation
        assertEquals(
            VoiceCommandType.DELETE_LAST_WORD,
            RamblerVoiceProcessor.parseVoiceCommand("احذف الكلمة الأخيرة", "ar_sa").type
        )
        assertEquals(
            VoiceCommandType.NEW_PARAGRAPH,
            RamblerVoiceProcessor.parseVoiceCommand("فقرة جديدة", "ar_sa").type
        )
        val arabicPunct = RamblerVoiceProcessor.applySpokenPunctuation("مرحبا فاصلة كيف حالك علامة استفهام", "ar_sa")
        assertTrue(arabicPunct.contains("،") && arabicPunct.contains("؟"))

        // Roman Urdu commands & discourse filler cleanup
        assertEquals(
            VoiceCommandType.DELETE_LAST_WORD,
            RamblerVoiceProcessor.parseVoiceCommand("aakhri lafz hatao", "ur_pk").type
        )
        assertEquals(
            VoiceCommandType.NEW_LINE,
            RamblerVoiceProcessor.parseVoiceCommand("nayi line", "ur_pk").type
        )
        val romanCleaned = RamblerVoiceProcessor.processDetailed("main kal aaunga, yani, shaam ko", enabled = true, languageCode = "ur_pk")
        assertTrue(romanCleaned.fillersRemovedCount >= 1)
        assertFalse(romanCleaned.cleanedText.contains("yani"))

        // RTL sentence deletion handles Urdu khatma (۔) & Arabic/Urdu question mark (؟)
        assertEquals(
            "پہلا جملہ۔ ",
            RamblerVoiceProcessor.deleteLastSentence("پہلا جملہ۔ دوسرا جملہ")
        )
        assertEquals(
            "کیا حال ہے؟ ",
            RamblerVoiceProcessor.deleteLastSentence("کیا حال ہے؟ میں ٹھیک ہوں۔")
        )
    }

    // --- J. Expanded grammar rules, protected technical tokens & Urdu/Arabic checks ---

    @Test
    fun inlineGrammarEngine_handlesExpandedRulesProtectedSpansAndRtlChecks() {
        // Articles, contextual homophones, contractions, duplicate punctuation, newline cap
        val article = InlineGrammarEngine.analyze("I ate a apple and an car", "en_us", maxSuggestions = 5)
        assertTrue(article.any { it.replacement == "an apple" })
        assertTrue(article.any { it.replacement == "a car" })

        val homophone = InlineGrammarEngine.analyze("I could of gone, your welcome", "en_us", maxSuggestions = 5)
        assertTrue(homophone.any { it.replacement == "could have" })
        assertTrue(homophone.any { it.replacement == "you're welcome" })

        val dupPunct = InlineGrammarEngine.analyze("Hello,, world??\nsecond line", "en_us", maxSuggestions = 5)
        assertTrue(dupPunct.any { it.reason == "Duplicate punctuation" && it.replacement == "," })
        assertTrue(dupPunct.any { it.reason == "Duplicate punctuation" && it.replacement == "?" })
        assertTrue(dupPunct.any { it.reason == "Capitalize sentence" && it.replacement == "S" })

        // Exception words must NOT trigger false positives for a/an
        val exceptions = InlineGrammarEngine.analyze("a university and an hour", "en_us", maxSuggestions = 5)
        assertTrue("Unexpected article fix in $exceptions", exceptions.none { it.reason.contains("vowel") || it.reason.contains("consonant") })

        // Protected technical tokens, URLs, emails, handles, hashtags, acronyms
        assertTrue(InlineGrammarEngine.isProtectedToken("https://example.com/a/b"))
        assertTrue(InlineGrammarEngine.isProtectedToken("dev@example.com"))
        assertTrue(InlineGrammarEngine.isProtectedToken("@stalker_one"))
        assertTrue(InlineGrammarEngine.isProtectedToken("#EncodalSwiftKey"))
        assertTrue(InlineGrammarEngine.isProtectedToken("camelCaseVar"))
        assertTrue(InlineGrammarEngine.isProtectedToken("snake_case_name"))
        assertTrue(InlineGrammarEngine.isProtectedToken("OCR"))
        assertFalse(InlineGrammarEngine.isProtectedToken("recieved"))

        val techSentence = "Visit https://example.com?id=1 and contact dev@example.com about myApi_key"
        val techIssues = InlineGrammarEngine.analyze(techSentence, "en_us", maxSuggestions = 5)
        assertTrue("Protected spans should be ignored, got $techIssues", techIssues.isEmpty())

        // Spelling engine skips protected identifiers & acronyms
        assertTrue(predictionEngine.suggestSpellingCandidates("OCR", listOf("en_us")).isEmpty())
        assertTrue(predictionEngine.suggestSpellingCandidates("GitHub", listOf("en_us")).isEmpty())
        assertTrue(predictionEngine.suggestSpellingCandidates("swiftKeyMode", listOf("en_us")).isEmpty())

        // Urdu / Arabic repeated words & space before Urdu comma
        val urduIssues = InlineGrammarEngine.analyze("یہ یہ کتاب اچھی ہے ، شکریہ", "ur_pk", maxSuggestions = 5)
        assertTrue("Expected Urdu repeated word fix in $urduIssues", urduIssues.any { it.replacement == "یہ" })
        assertTrue("Expected Urdu punctuation spacing fix in $urduIssues", urduIssues.any { it.reason == "Extra space before punctuation" })
    }

    // --- K. Urdu / Arabic OCR script modes & RTL detection ---

    @Test
    fun ocrTextRecognizerHelper_detectsRtlScriptsAndComputesSampleSize() {
        assertTrue(OcrTextRecognizerHelper.isRtlText("السلام علیکم"))
        assertTrue(OcrTextRecognizerHelper.isRtlText("Mixed English and اردو"))
        assertFalse(OcrTextRecognizerHelper.isRtlText("Hello Encodal SwiftKey 123"))

        val rtlSuccess = OcrTextRecognizerHelper.mapRecognizedText(
            rawText = "  یہ اردو ٹیکسٹ ہے  ",
            blockCount = 1,
            engineLabel = "Firebase AI Vision"
        ) as OcrRecognitionResult.Success
        assertTrue(rtlSuccess.isRtlDetected)
        assertEquals("Firebase AI Vision", rtlSuccess.engineLabel)

        assertEquals(1, OcrTextRecognizerHelper.calculateInSampleSize(1200, 900, 1600))
        assertEquals(4, OcrTextRecognizerHelper.calculateInSampleSize(4000, 3000, 1600))
        assertTrue(com.example.ocr.OcrScriptMode.URDU_ARABIC_AI.requiresCloudVision)
        assertFalse(com.example.ocr.OcrScriptMode.LATIN_ON_DEVICE.requiresCloudVision)
    }

    // --- L. Emoji catalog completeness, Urdu/Roman Urdu search & multi-token ranking ---

    @Test
    fun emojiCatalog_supportsUrduRomanUrduAndMultiTokenSearchWithoutDuplicates() {
        val all = EmojiAndGifCatalog.emojis
        assertEquals("Emoji catalogue must not contain duplicate entries", all.size, all.map { it.emoji }.toSet().size)
        assertTrue("Expected rich emoji catalog", all.size >= 300)

        assertTrue("Roman Urdu 'pyar' should match love/heart emojis", EmojiAndGifCatalog.searchEmojis("pyar").isNotEmpty())
        assertTrue("Urdu 'خوشی' should match happy emojis", EmojiAndGifCatalog.searchEmojis("خوشی").isNotEmpty())
        assertTrue("Roman Urdu 'shukriya' should match thank/pray emojis", EmojiAndGifCatalog.searchEmojis("shukriya").isNotEmpty())
        assertTrue("Roman Urdu 'chai' should match tea/coffee emojis", EmojiAndGifCatalog.searchEmojis("chai").isNotEmpty())

        val multiToken = EmojiAndGifCatalog.searchEmojis("flag pakistan")
        assertTrue("Multi-token search 'flag pakistan' should find Pakistan flag", multiToken.any { it.emoji == "🇵🇰" })
    }

    // --- M. Hardened GitHubReleaseUpdater integrity, host allowlist, semver & cert checks ---

    @Test
    fun gitHubReleaseUpdater_enforcesAllowedHostsSemVerPrereleaseSha256AndCertMatch() {
        // Allowed HTTPS GitHub release hosts
        assertTrue(GitHubReleaseUpdater.isAllowedDownloadUrl("https://github.com/stalker-one/Encodal-Swiftkey/releases/download/v2.0/app.apk"))
        assertTrue(GitHubReleaseUpdater.isAllowedDownloadUrl("https://objects.githubusercontent.com/abc/app.apk"))
        assertTrue(GitHubReleaseUpdater.isAllowedDownloadUrl("https://release-assets.githubusercontent.com/github-production-release-asset/123"))
        assertFalse(GitHubReleaseUpdater.isAllowedDownloadUrl("http://github.com/stalker-one/Encodal-Swiftkey/releases/download/v2.0/app.apk"))
        assertFalse(GitHubReleaseUpdater.isAllowedDownloadUrl("https://evil.example.com/app.apk"))

        // SemVer including prerelease tags
        assertTrue(GitHubReleaseUpdater.isRemoteVersionNewer("2.0.0", "2.0.0-beta.1"))
        assertTrue(GitHubReleaseUpdater.isRemoteVersionNewer("2.0.0-rc.1", "2.0.0-beta.2"))
        assertTrue(GitHubReleaseUpdater.isRemoteVersionNewer("2.0.0-beta.2", "2.0.0-beta.1"))
        assertFalse(GitHubReleaseUpdater.isRemoteVersionNewer("2.0.0-beta.1", "2.0.0"))
        assertFalse(GitHubReleaseUpdater.isRemoteVersionNewer("v2.0.0+build.5", "2.0.0"))

        // SHA-256 parsing & file integrity verification
        val fakeApk = java.io.File.createTempFile("encodal_test_", ".apk", context.cacheDir)
        try {
            fakeApk.writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x01, 0x02, 0x03, 0x04))
            val actualHash = GitHubReleaseUpdater.computeSha256(fakeApk)
            assertEquals(actualHash, GitHubReleaseUpdater.parseExpectedSha256("sha256:$actualHash"))
            assertNull(GitHubReleaseUpdater.parseExpectedSha256("sha256:not-a-valid-hash"))

            assertTrue(GitHubReleaseUpdater.verifyFileIntegrity(fakeApk, expectedSizeBytes = 8L, expectedSha256 = "sha256:$actualHash").isSuccess)
            assertTrue(GitHubReleaseUpdater.verifyFileIntegrity(fakeApk, expectedSizeBytes = 99L, expectedSha256 = actualHash).isFailure)
            assertTrue(GitHubReleaseUpdater.verifyFileIntegrity(fakeApk, expectedSizeBytes = 8L, expectedSha256 = "0".repeat(64)).isFailure)
        } finally {
            fakeApk.delete()
        }

        // Signing certificate matching
        assertTrue(GitHubReleaseUpdater.doCertFingerprintsMatch(setOf("aaa", "bbb"), setOf("bbb", "ccc")))
        assertFalse(GitHubReleaseUpdater.doCertFingerprintsMatch(setOf("aaa"), setOf("bbb")))
        assertFalse(GitHubReleaseUpdater.doCertFingerprintsMatch(emptySet(), setOf("aaa")))
    }

    @Test
    fun systemClipboardMonitor_classifiesAndFormatsLinksEmailsPhonesTextAndRejectsRawMetadata() {
        // Reject raw internal provider/file metadata URIs
        assertNull(com.example.ime.SystemClipboardMonitor.sanitizeCopiedCandidate("content://media/external/images/42"))
        assertNull(com.example.ime.SystemClipboardMonitor.sanitizeCopiedCandidate("file:///storage/emulated/0/Download/a.png"))
        assertNull(com.example.ime.SystemClipboardMonitor.sanitizeCopiedCandidate("android.resource://com.example/drawable/ic"))
        assertEquals(
            "Clean text",
            com.example.ime.SystemClipboardMonitor.sanitizeCopiedCandidate("\u200B  Clean\uFEFF text  \u0007")
        )

        // Classification
        assertEquals(
            com.example.ime.ClipboardSnippetKind.LINK,
            com.example.ime.SystemClipboardMonitor.classifyClip("https://www.github.com/stalker-one/Encodal-Swiftkey")
        )
        assertEquals(
            com.example.ime.ClipboardSnippetKind.EMAIL,
            com.example.ime.SystemClipboardMonitor.classifyClip("mailto:hello@example.com")
        )
        assertEquals(
            com.example.ime.ClipboardSnippetKind.PHONE,
            com.example.ime.SystemClipboardMonitor.classifyClip("tel:+1 (555) 123-4567")
        )
        assertEquals(
            com.example.ime.ClipboardSnippetKind.TEXT,
            com.example.ime.SystemClipboardMonitor.classifyClip("Meet me at 5pm\nnear the station")
        )

        // Display preview formatting (keeps caller's raw paste value untouched)
        assertEquals(
            "github.com/stalker-one/Enco…",
            com.example.ime.SystemClipboardMonitor.formatClipPreview(
                "https://www.github.com/stalker-one/Encodal-Swiftkey",
                maxChars = 28
            )
        )
        assertEquals(
            "hello@example.com",
            com.example.ime.SystemClipboardMonitor.formatClipPreview("mailto:hello@example.com", maxChars = 28)
        )
        assertEquals(
            "+1 (555) 123-4567",
            com.example.ime.SystemClipboardMonitor.formatClipPreview("tel:+1 (555) 123-4567", maxChars = 28)
        )
        assertEquals(
            "Line one line two",
            com.example.ime.SystemClipboardMonitor.formatClipPreview("\u200BLine one\n\n   line two", maxChars = 28)
        )
        val longPreview = com.example.ime.SystemClipboardMonitor.formatClipPreview(
            "This is a very long copied sentence that should truncate cleanly",
            maxChars = 28
        )
        assertTrue(longPreview.endsWith("…"))
        assertTrue(longPreview.length <= 28)
    }

    @Test
    fun ramblerVoiceProcessor_recordsRemovedFillerTokens() {
        val enResult = RamblerVoiceProcessor.processDetailed("uh hello um world, like, ok", enabled = true, languageCode = "en_us")
        assertTrue("Expected at least 3 fillers removed, got ${enResult.fillersRemovedCount}", enResult.fillersRemovedCount >= 3)
        assertTrue("Expected 'uh' in ${enResult.removedFillers}", enResult.removedFillers.contains("uh"))
        assertTrue("Expected 'um' in ${enResult.removedFillers}", enResult.removedFillers.contains("um"))
        assertTrue("Expected 'like' in ${enResult.removedFillers}", enResult.removedFillers.contains("like"))

        val urResult = RamblerVoiceProcessor.processDetailed("امم سلام کیسے ہیں", enabled = true, languageCode = "ur_pk")
        assertTrue("Expected Urdu filler removed", urResult.fillersRemovedCount >= 1)
        assertTrue("Expected 'امم' in ${urResult.removedFillers}", urResult.removedFillers.contains("امم"))
    }
 
    @Test
    fun ramblerVoiceProcessor_selectsSingleRtlPunctuationRuleSet() {
        assertEquals(
            "یہ ؟",
            RamblerVoiceProcessor.applySpokenPunctuation("یہ سوالیہ نشان", languageCode = "ur_pk")
        )
        assertEquals(
            "هذا ؟",
            RamblerVoiceProcessor.applySpokenPunctuation("هذا علامة استفهام", languageCode = "ar_sa")
        )
        // When no RTL locale is selected, Urdu-specific letters should select Urdu rules
        // instead of running Urdu and Arabic rule lists over the same transcript.
        assertEquals(
            "یہ ؟",
            RamblerVoiceProcessor.applySpokenPunctuation("یہ سوالیہ نشان", languageCode = "en_us")
        )
    }
}
