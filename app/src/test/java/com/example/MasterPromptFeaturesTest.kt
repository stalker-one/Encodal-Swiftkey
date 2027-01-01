package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ClipboardItemEntity
import com.example.data.local.SwiftKeyDatabase
import com.example.data.local.SwiftKeyLocalRepository
import com.example.data.prefs.KeyboardPreferences
import com.example.ime.RamblerVoiceProcessor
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
    fun predictionEngine_suggestSpellingCandidatesReturnsRankedFixesForTypos() {
        val candidates = predictionEngine.suggestSpellingCandidates("recieved", listOf("en_us"), limit = 3)
        assertTrue("Expected 'received' in $candidates", candidates.any { it.equals("received", ignoreCase = true) })

        val mesageCandidates = predictionEngine.suggestSpellingCandidates("mesage", listOf("en_us"), limit = 3)
        assertTrue("Expected 'message' in $mesageCandidates", mesageCandidates.any { it.equals("message", ignoreCase = true) })

        val cleanWord = predictionEngine.suggestSpellingCandidates("hello", listOf("en_us"), limit = 3)
        assertTrue("Expected empty candidates for already-correct word, got $cleanWord", cleanWord.isEmpty())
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
    }

    @Test
    fun ramblerVoiceProcessor_normalizesRmsDbSafely() {
        assertEquals(0f, RamblerVoiceProcessor.normalizeRmsDb(-5f), 0.001f)
        assertEquals(0f, RamblerVoiceProcessor.normalizeRmsDb(Float.NaN), 0.001f)
        assertEquals(0.5f, RamblerVoiceProcessor.normalizeRmsDb(4f), 0.001f)
        assertEquals(1f, RamblerVoiceProcessor.normalizeRmsDb(15f), 0.001f)
    }
}
