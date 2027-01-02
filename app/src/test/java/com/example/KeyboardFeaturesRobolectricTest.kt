package com.example

import android.app.Application
import android.content.Context
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.RewriteTone
import com.example.ai.SmartFixResult
import com.example.ai.TextEnhancement
import com.example.data.local.SwiftKeyDatabase
import com.example.data.local.SwiftKeyLocalRepository
import com.example.data.prefs.KeyboardPreferences
import com.example.data.prefs.KeyboardPreferencesRepository
import com.example.ime.RichContentCommitHelper
import com.example.keyboard.engine.PredictionAndSwipeEngine
import com.example.keyboard.model.KeyboardLayoutScript
import com.example.keyboard.model.KeyboardThemeCatalog
import com.example.keyboard.model.LanguageCatalog
import com.example.ui.SwiftKeyViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KeyboardFeaturesRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: SwiftKeyDatabase
    private lateinit var localRepo: SwiftKeyLocalRepository
    private lateinit var engine: PredictionAndSwipeEngine

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SwiftKeyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        localRepo = SwiftKeyLocalRepository(context, db.swiftKeyDao())
        engine = PredictionAndSwipeEngine(localRepo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun cloudVocabularyMerge_preservesLanguageAndMakesWordAvailableLocally() = runTest {
        localRepo.mergeCloudLearnedWord(
            word = "ZqCloudVocabulary",
            languageCode = "en_us",
            frequency = 12,
            isSlangOrNickname = true
        )

        val learned = localRepo.getLearnedWord("zqcloudvocabulary", "en_us")
        assertEquals("ZqCloudVocabulary", learned?.word)
        assertEquals("en_us", learned?.languageCode)
        assertEquals(12, learned?.frequency)
        assertTrue(learned?.isSlangOrNickname == true)
    }

    @Test
    fun inspectEditorPrivacy_detectsPasswordsAndNoPersonalizedLearning() {
        val none = RichContentCommitHelper.inspectEditorPrivacy(null)
        assertFalse(none.isPasswordField)
        assertFalse(none.isNoPersonalizedLearning)

        val standardText = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEND
        }
        val standardFlags = RichContentCommitHelper.inspectEditorPrivacy(standardText)
        assertFalse(standardFlags.isPasswordField)
        assertFalse(standardFlags.isNoPersonalizedLearning)

        val textPassword = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val textPasswordFlags = RichContentCommitHelper.inspectEditorPrivacy(textPassword)
        assertTrue(textPasswordFlags.isPasswordField)
        assertTrue(textPasswordFlags.isNoPersonalizedLearning)

        val pinPassword = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val pinFlags = RichContentCommitHelper.inspectEditorPrivacy(pinPassword)
        assertTrue(pinFlags.isPasswordField)
        assertTrue(pinFlags.isNoPersonalizedLearning)

        val incognitoField = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        }
        val incognitoFlags = RichContentCommitHelper.inspectEditorPrivacy(incognitoField)
        assertFalse(incognitoFlags.isPasswordField)
        assertTrue(incognitoFlags.isNoPersonalizedLearning)
    }

    @Test
    fun predict_returnsBilingualUrduSuggestionForEnglishWord() = runTest {
        val result = engine.predict(
            currentToken = "hello",
            previousWord = null,
            activeLanguageCodes = listOf("en_us", "ur_pk"),
            autoCorrectEnabled = true,
            transliterationEnabled = false,
            currentLanguageCode = "en_us"
        )
        assertEquals("hello", result.center)
        assertEquals("ہیلو", result.right)
        assertNull(result.shortcutExpansion)
    }

    @Test
    fun predict_returnsUrduTransliterationWhenEnabled() = runTest {
        val result = engine.predict(
            currentToken = "salam",
            previousWord = null,
            activeLanguageCodes = listOf("en_us", "ur_pk"),
            autoCorrectEnabled = true,
            transliterationEnabled = true,
            currentLanguageCode = "en_us"
        )
        assertEquals("السلام", result.center)
        assertTrue(result.isAutocorrectCenter)
    }

    @Test
    fun predict_expandsUserSavedTextShortcut() = runTest {
        localRepo.upsertTextShortcut(trigger = "omw", expandedText = "On my way!")
        engine.invalidateShortcutsCache()

        val result = engine.predict(
            currentToken = "omw",
            previousWord = null,
            activeLanguageCodes = listOf("en_us", "ur_pk"),
            autoCorrectEnabled = true,
            transliterationEnabled = false,
            currentLanguageCode = "en_us"
        )
        assertEquals("omw", result.shortcutTrigger)
        assertEquals("On my way!", result.shortcutExpansion)
    }

    @Test
    fun sandboxCursor_movesWithArrowsHomeEndAndInsertsAtCursor() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = SwiftKeyViewModel(app)
        vm.updateSandboxText("hello\nworld")
        assertEquals(11, vm.sandboxCursor.value)

        // Left arrow moves back 1 char before 'd'
        vm.onSandboxArrowKey(0)
        assertEquals(10, vm.sandboxCursor.value)

        // Home moves to start of line 2 ("world") -> index 6
        vm.moveSandboxCursorHome()
        assertEquals(6, vm.sandboxCursor.value)

        // Up arrow moves to start of line 1 -> index 0
        vm.onSandboxArrowKey(1)
        assertEquals(0, vm.sandboxCursor.value)

        // End moves to end of line 1 -> index 5
        vm.moveSandboxCursorEnd()
        assertEquals(5, vm.sandboxCursor.value)

        // Typing at cursor inserts between "hello" and "\nworld"
        vm.onSandboxKeyText("!")
        assertEquals("hello!\nworld", vm.sandboxText.value)
        assertEquals(6, vm.sandboxCursor.value)

        // Backspace at cursor deletes '!'
        vm.onSandboxBackspace()
        assertEquals("hello\nworld", vm.sandboxText.value)
        assertEquals(5, vm.sandboxCursor.value)
    }

    @Test
    fun themeCatalog_providesOver100Themes() {
        assertTrue(KeyboardThemeCatalog.allThemes.size >= 100)
    }

    @Test
    fun urduLayout_containsDedicatedUrduScriptCharacters() {
        val rows = engine.getLayoutRows(KeyboardLayoutScript.URDU)
        val flat = rows.flatten().toSet()
        assertTrue(flat.contains("پ"))
        assertTrue(flat.contains("چ"))
        assertTrue(flat.contains("گ"))
        assertTrue(flat.contains("ن"))
        assertTrue(flat.contains("ے"))
    }

    @Test
    fun predict_tracksActivelyTypingDailyWordsAndBlockedWords() = runTest {
        val idle = engine.predict(
            currentToken = "",
            previousWord = null,
            activeLanguageCodes = listOf("en_us", "ur_pk"),
            autoCorrectEnabled = true,
            transliterationEnabled = false,
            currentLanguageCode = "en_us"
        )
        assertFalse(idle.isActivelyTyping)

        val typingYou = engine.predict(
            currentToken = "yo",
            previousWord = null,
            activeLanguageCodes = listOf("en_us", "ur_pk"),
            autoCorrectEnabled = true,
            transliterationEnabled = false,
            currentLanguageCode = "en_us"
        )
        assertTrue(typingYou.isActivelyTyping)
        val combinedBeforeBlock = listOf(typingYou.left, typingYou.center, typingYou.right)
            .map { it.lowercase() }
        assertTrue(combinedBeforeBlock.any { it.startsWith("yo") })

        val fullYou = engine.predict(
            currentToken = "you",
            previousWord = null,
            activeLanguageCodes = listOf("en_us", "ur_pk"),
            autoCorrectEnabled = true,
            transliterationEnabled = false,
            currentLanguageCode = "en_us"
        )
        val fullCombined = listOf(fullYou.left, fullYou.center, fullYou.right)
        assertTrue("youtube" in fullCombined.map { it.lowercase() } || "آپ" in fullCombined)

        engine.blockWord("youtube")
        val afterBlock = engine.predict(
            currentToken = "yout",
            previousWord = null,
            activeLanguageCodes = listOf("en_us", "ur_pk"),
            autoCorrectEnabled = true,
            transliterationEnabled = false,
            currentLanguageCode = "en_us"
        )
        val afterList = listOf(afterBlock.left, afterBlock.center, afterBlock.right).map { it.lowercase() }
        assertFalse("youtube" in afterList)
    }

    @Test
    fun keyboardPreferences_defaultsToUrduTargetAndCenterClipboardSuggestion() {
        val defaults = KeyboardPreferences()
        assertEquals("Urdu", defaults.translateTargetLanguage)
        assertTrue(defaults.showLastClipOnPredictionBar)
    }

    @Test
    fun application_usesEncodalApplicationSubclass() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        assertTrue(app is EncodalApplication)
    }

    @Test
    fun predict_supportsRomanUrduTypingAndNextWordBigrams() = runTest {
        val typingShukriya = engine.predict(
            currentToken = "shuk",
            previousWord = null,
            activeLanguageCodes = listOf("en_us", "ur_pk"),
            autoCorrectEnabled = true,
            transliterationEnabled = false,
            currentLanguageCode = "en_us"
        )
        val combined = listOf(typingShukriya.left, typingShukriya.center, typingShukriya.right)
            .map { it.lowercase() }
        assertTrue("shukriya" in combined)

        val nextAfterKya = engine.predict(
            currentToken = "",
            previousWord = "kya",
            activeLanguageCodes = listOf("en_us", "ur_pk"),
            autoCorrectEnabled = true,
            transliterationEnabled = false,
            currentLanguageCode = "en_us"
        )
        val nextWords = listOf(nextAfterKya.left, nextAfterKya.center, nextAfterKya.right)
            .map { it.lowercase() }
        assertTrue("haal" in nextWords)
    }

    @Test
    fun rewriteTone_exposesFlagshipSwiftKeyTones() {
        val labels = RewriteTone.entries.map { it.label }
        assertTrue("Professional" in labels)
        assertTrue("Casual" in labels)
        assertTrue("Funny" in labels)
        assertTrue("Social Post" in labels)
    }

    @Test
    fun spellChecker_accuratelyCorrectsRecievedTehMesageWithoutMiscorrectingTeh() = runTest {
        val recievedPred = engine.predict(
            currentToken = "recieved",
            previousWord = "I",
            activeLanguageCodes = listOf("en_us"),
            autoCorrectEnabled = true,
            transliterationEnabled = false,
            currentLanguageCode = "en_us"
        )
        assertEquals("received", recievedPred.center)

        val tehPred = engine.predict(
            currentToken = "teh",
            previousWord = "received",
            activeLanguageCodes = listOf("en_us"),
            autoCorrectEnabled = true,
            transliterationEnabled = false,
            currentLanguageCode = "en_us"
        )
        assertEquals("the", tehPred.center)
        assertFalse("tea".equals(tehPred.center, ignoreCase = true))

        val mesagePred = engine.predict(
            currentToken = "mesage",
            previousWord = "the",
            activeLanguageCodes = listOf("en_us"),
            autoCorrectEnabled = true,
            transliterationEnabled = false,
            currentLanguageCode = "en_us"
        )
        assertEquals("message", mesagePred.center)

        val issues = engine.checkSpelling("I recieved teh mesage", listOf("en_us"))
        assertEquals(3, issues.size)
        assertEquals("recieved", issues[0].original)
        assertEquals("received", issues[0].suggestion)
        assertEquals("teh", issues[1].original)
        assertEquals("the", issues[1].suggestion)
        assertEquals("mesage", issues[2].original)
        assertEquals("message", issues[2].suggestion)

        val fixed = engine.applySpellCorrections("I recieved teh mesage", listOf("en_us"))
        assertEquals("I received the message", fixed)
    }

    @Test
    fun grammarChecker_contractsPreserveMeaningAndExposeExplanation() {
        assertTrue(TextEnhancement.FIX_GRAMMAR.instruction.contains("preserving", ignoreCase = true))
        val sample = SmartFixResult(
            correctedText = "She went to school yesterday",
            grammarExplanation = "Changed 'go' to past tense 'went' to match 'yesterday'.",
            quickReplies = listOf("Sounds good!"),
            suggestedEmojis = listOf("📚")
        )
        assertEquals("She went to school yesterday", sample.correctedText)
        assertTrue(sample.grammarExplanation.contains("went"))
    }

    @Test
    fun languageCatalog_detectsRtlTargetsAndTranslateCodesAccurately() {
        assertEquals("ur", LanguageCatalog.resolveTranslateCode("Urdu"))
        assertEquals("ar", LanguageCatalog.resolveTranslateCode("Arabic"))
        assertEquals("en", LanguageCatalog.resolveTranslateCode("English (US)"))

        assertTrue(LanguageCatalog.isRtlLanguage("Urdu"))
        assertTrue(LanguageCatalog.isRtlLanguage("Arabic"))
        assertTrue(LanguageCatalog.isRtlLanguage("ur_pk"))
        assertFalse(LanguageCatalog.isRtlLanguage("English (US)"))
        assertFalse(LanguageCatalog.isRtlLanguage("Spanish (ES)"))
    }

    @Test
    fun predictionEngine_runsWithLowLatencyAcrossKeystrokes() = runTest {
        // Warm cache once
        engine.predict("h", null, listOf("en_us", "ur_pk"), autoCorrectEnabled = true)
        val tokens = listOf("t", "th", "the", "m", "me", "mes", "mesage", "recieved", "teh", "salam")
        val startNs = System.nanoTime()
        repeat(5) {
            for (tok in tokens) {
                engine.predict(tok, null, listOf("en_us", "ur_pk"), autoCorrectEnabled = true)
            }
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        assertTrue("Expected 50 predictions under 1500ms, took ${elapsedMs}ms", elapsedMs < 1500L)
    }

    @Test
    fun preferencesRepository_clampsLongPressDelayToZeroThrough500AndPersistsAltSymbolRow() = runTest {
        val prefsRepo = KeyboardPreferencesRepository(context)
        assertFalse(prefsRepo.preferences.first().showAlternateSymbolRow)

        prefsRepo.setFeedbackTuning(longPressDelayMs = 0)
        assertEquals(0, prefsRepo.preferences.first().longPressDelayMs)

        prefsRepo.setFeedbackTuning(longPressDelayMs = 500)
        assertEquals(500, prefsRepo.preferences.first().longPressDelayMs)

        prefsRepo.setFeedbackTuning(longPressDelayMs = 900)
        assertEquals(500, prefsRepo.preferences.first().longPressDelayMs)

        prefsRepo.setFeedbackTuning(longPressDelayMs = -50)
        assertEquals(0, prefsRepo.preferences.first().longPressDelayMs)

        prefsRepo.updateTypingToggles(showAlternateSymbolRow = true)
        assertTrue(prefsRepo.preferences.first().showAlternateSymbolRow)
    }

    @Test
    fun viewModel_applyOfflineSpellcheckFixesCommonTypos() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = SwiftKeyViewModel(app)
        assertEquals("I received the message", vm.applyOfflineSpellcheck("I recieved teh mesage"))
        assertNull(vm.applyOfflineSpellcheck("   "))
    }

    @Test
    fun predictFast_handlesWarmUpAndEverydayContractionsAtLowLatency() = runTest {
        engine.warmUp()
        assertTrue(engine.isReady())

        val imResult = engine.predictFast(
            currentToken = "im",
            previousWord = null,
            activeLanguageCodes = listOf("en_us"),
            autoCorrectEnabled = true
        )
        assertEquals("I'm", imResult.center)
        assertTrue(imResult.isAutocorrectCenter)

        val dontResult = engine.predictFast(
            currentToken = "dont",
            previousWord = null,
            activeLanguageCodes = listOf("en_us"),
            autoCorrectEnabled = true
        )
        assertEquals("don't", dontResult.center)
        assertTrue(dontResult.isAutocorrectCenter)
    }

    @Test
    fun predictFast_worksSynchronouslyBeforeWarmupCompletes() {
        val coldEngine = PredictionAndSwipeEngine(localRepo)
        assertFalse(coldEngine.isReady())

        val result = coldEngine.predictFast(
            currentToken = "yo",
            previousWord = null,
            activeLanguageCodes = listOf("en_us"),
            autoCorrectEnabled = true
        )
        assertTrue(result.isActivelyTyping)
        val suggestions = listOf(result.left, result.center, result.right)
        assertTrue(suggestions.any { it.equals("you", ignoreCase = true) || it.startsWith("you", ignoreCase = true) })
    }

    @Test
    fun appCheckDiagnostics_configuresAutomaticallyWithoutManualTokenEntry() {
        if (!BuildConfig.DEBUG) return
        val intent = android.content.Intent()
        com.example.ai.configureAppCheck(context, intent)

        val diag = com.example.ai.getAppCheckDiagnostics(context)
        // Pull request builds have no google-services.json, so there is no Firebase app to check.
        org.junit.Assume.assumeTrue(com.google.firebase.FirebaseApp.getApps(context).isNotEmpty())
        assertTrue(diag.isDebugBuild)
        assertEquals("Auto Debug Active", diag.modeLabel)
        assertTrue(diag.isConfigured)
        assertFalse(diag.guidance.contains("Console", ignoreCase = true))
        assertFalse(diag.guidance.contains("paste", ignoreCase = true))
    }

    @Test
    fun swiftKeyBackupCodec_parsesVocabularyTxtSkippingHeadersAndDeduplicating() {
        val sample = """
            # Your SwiftKey vocabulary
            # Learn more: https://example.com
            #
            Shukriya
            shukriya
            آپ
            #viral
            a
            ...
            Encodal
        """.trimIndent()

        val parsed = com.example.data.local.SwiftKeyBackupCodec.parseVocabularyTxt(sample)
        assertEquals(listOf("Shukriya", "آپ", "#viral", "Encodal"), parsed)
    }

    @Test
    fun swiftKeyBackupCodec_parsesAndEncodesClipboardSyncJson() {
        val rawJson = """
            {
              "saved_text_clips": [
                { "id": "c1", "text": "Hello team", "pinned": false, "time": 1000 },
                { "id": "c2", "text": "Hello team", "pinned": true, "time": 2000, "pinned_at": 3000 },
                { "id": "c3", "text": "   ", "pinned": true, "time": 4000 },
                { "id": "c4", "text": "السلام علیکم", "pinned": true, "time": 5000 }
              ],
              "deleted_items": []
            }
        """.trimIndent()

        val parsed = com.example.data.local.SwiftKeyBackupCodec.parseClipboardSyncJson(rawJson)
        assertEquals(2, parsed.size)
        val first = parsed.first { it.text == "Hello team" }
        assertTrue(first.isPinned)
        assertEquals(3000L, first.createdAt)
        assertTrue(parsed.any { it.text == "السلام علیکم" && it.isPinned })

        val reEncoded = com.example.data.local.SwiftKeyBackupCodec.encodeClipboardSyncJson(
            parsed.mapIndexed { idx, clip ->
                com.example.data.local.ClipboardItemEntity(
                    id = idx + 1L,
                    text = clip.text,
                    isPinned = clip.isPinned,
                    createdAt = clip.createdAt
                )
            }
        )
        val roundTripped = com.example.data.local.SwiftKeyBackupCodec.parseClipboardSyncJson(reEncoded)
        assertEquals(2, roundTripped.size)
        assertTrue(roundTripped.all { it.isPinned })
    }

    @Test
    fun localRepoAndEngine_importVocabularyAndPredictViaPrefixIndex() = runTest {
        val (imported, skipped) = localRepo.importVocabularyWords(
            listOf("Zabarfastword", "zabarfastword", "خوشخبریاں", "x")
        )
        assertEquals(2, imported)
        assertEquals(2, skipped)

        engine.notifyBulkVocabularyImported()
        val result = engine.predictFast(
            currentToken = "zabarf",
            previousWord = null,
            activeLanguageCodes = listOf("en_us", "ur_pk"),
            autoCorrectEnabled = true
        )
        val suggestions = listOf(result.left, result.center, result.right)
        assertTrue("Expected Zabarfastword in $suggestions", suggestions.any { it.equals("Zabarfastword", ignoreCase = true) })

        val (clipAdded, clipUpdated) = localRepo.importClipboardClips(
            listOf(
                com.example.data.local.SwiftKeyClipboardClip("id1", "Pinned sample note", true, 5000L),
                com.example.data.local.SwiftKeyClipboardClip("id2", "Regular sample note", false, 4000L)
            )
        )
        assertEquals(2, clipAdded)
        assertEquals(0, clipUpdated)

        val (_, clipPinUpgraded) = localRepo.importClipboardClips(
            listOf(com.example.data.local.SwiftKeyClipboardClip("id2", "Regular sample note", true, 6000L))
        )
        assertEquals(1, clipPinUpgraded)
    }

    @Test
    fun predictFast_returnsUniqueColumnsWithoutDuplicatesForPos() {
        val result = engine.predictFast(
            currentToken = "Pos",
            previousWord = null,
            activeLanguageCodes = listOf("en_us"),
            autoCorrectEnabled = true
        )
        val nonBlank = listOf(result.left, result.center, result.right).filter { it.isNotBlank() }
        val distinctLower = nonBlank.map { it.lowercase() }.toSet()
        assertEquals("Expected unique prediction columns, got $nonBlank", nonBlank.size, distinctLower.size)
        assertTrue(
            "Expected Positive/Possible completion in $nonBlank",
            nonBlank.any { it.equals("Positive", ignoreCase = true) || it.equals("Possible", ignoreCase = true) }
        )
    }

    @Test
    fun urduLayoutRows_matchReferenceKeyboard() {
        val rows = engine.getLayoutRows(
            script = com.example.keyboard.model.KeyboardLayoutScript.URDU,
            preset = com.example.data.prefs.KeyRowPreset.AUTO
        )
        assertEquals(
            listOf(
                listOf("ق", "و", "ع", "ر", "ت", "ے", "ء", "ی", "ہ", "پ"),
                listOf("ا", "س", "د", "ف", "گ", "ھ", "ج", "ک", "ل"),
                listOf(";", "-", "ز", "ش", "چ", "ط", "ب", "ن", "م")
            ),
            rows
        )
    }

    @Test
    fun mechanicalKeyFeedbackEngine_synthesizesValidWavForAllProfilesAndTypes() {
        for (profile in com.example.keyboard.audio.KeySoundProfile.entries) {
            for (type in com.example.keyboard.audio.KeySoundType.entries) {
                val wav = com.example.keyboard.audio.MechanicalKeyFeedbackEngine.synthesizeKeyWavBytes(profile, type)
                assertTrue("WAV too short for $profile/$type", wav.size > 44)
                assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
                assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
            }
        }
    }

    @Test
    fun preferencesRepository_persistsMechanicalSoundProfile() = runTest {
        val prefsRepo = KeyboardPreferencesRepository(context)
        prefsRepo.setFeedbackTuning(soundProfile = "clicky")
        assertEquals("clicky", prefsRepo.preferences.first().soundProfile)
        prefsRepo.setFeedbackTuning(soundProfile = "soft")
        assertEquals("soft", prefsRepo.preferences.first().soundProfile)
    }

    @Test
    fun gitHubReleaseUpdater_validatesApkHeaderSanitizesNameAndFindsCachedApk() {
        assertEquals("encodal-swiftkey-release.apk", com.example.update.GitHubReleaseUpdater.sanitizeApkFileName(""))
        assertEquals("Encodal_v2.apk", com.example.update.GitHubReleaseUpdater.sanitizeApkFileName("Encodal v2"))
        assertEquals("app-release.apk", com.example.update.GitHubReleaseUpdater.sanitizeApkFileName("app-release.apk"))

        assertTrue(
            com.example.update.GitHubReleaseUpdater.isValidApkHeaderBytes(
                byteArrayOf(0x50, 0x4B, 0x03, 0x04),
                4
            )
        )
        assertFalse(
            com.example.update.GitHubReleaseUpdater.isValidApkHeaderBytes(
                "<!DO".toByteArray(),
                4
            )
        )

        val updatesDir = com.example.update.GitHubReleaseUpdater.getUpdatesDirectory(context)
        val cachedApk = java.io.File(updatesDir, "test-update.apk")
        cachedApk.writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x01, 0x02))
        org.junit.Assert.assertNotNull(
            com.example.update.GitHubReleaseUpdater.getExistingDownloadedApk(
                context = context,
                apkFileName = "test-update.apk",
                expectedSizeBytes = 6L
            )
        )
        assertNull(
            com.example.update.GitHubReleaseUpdater.getExistingDownloadedApk(
                context = context,
                apkFileName = "test-update.apk",
                expectedSizeBytes = 999L
            )
        )
        cachedApk.delete()
    }

    @Test
    fun fancyFontCatalog_hasOver100UniqueStylesAndTransformsText() {
        val styles = com.example.keyboard.model.FancyFontCatalog.styles
        assertTrue("Expected 100+ font styles, found ${styles.size}", styles.size >= 100)
        assertEquals(styles.size, styles.map { it.id }.distinct().size)
        assertEquals("Hello 123", com.example.keyboard.model.FancyFontCatalog.transform("normal", "Hello 123"))

        // Non-normal styles across categories transform ASCII while preserving Urdu script untouched
        com.example.keyboard.model.FancyFontCategory.entries
            .filter { it != com.example.keyboard.model.FancyFontCategory.ALL }
            .forEach { cat ->
                val catStyles = com.example.keyboard.model.FancyFontCatalog.byCategory(cat)
                assertTrue("Category ${cat.name} should have styles", catStyles.isNotEmpty())
                val sample = catStyles.firstOrNull { it.id != "normal" } ?: return@forEach
                val out = sample.transform("Hello")
                assertTrue("Style ${sample.id} should transform Hello", out.isNotBlank() && out != "Hello")
                val urduOut = sample.transform("سلام")
                if (cat == com.example.keyboard.model.FancyFontCategory.SYMBOLS) {
                    assertTrue("Framed style ${sample.id} should preserve Urdu text", urduOut.contains("سلام"))
                } else {
                    assertEquals("Style ${sample.id} must not mutate Urdu characters", "سلام", urduOut)
                }
            }
    }

    @Test
    fun emojiCatalog_hasNoDuplicateKeysAndIncludesWorldFlags() {
        val emojis = com.example.keyboard.model.EmojiAndGifCatalog.emojis
        assertTrue("Expected >= 450 emojis, found ${emojis.size}", emojis.size >= 450)
        assertEquals(
            "Duplicate emojis would crash LazyVerticalGrid key uniqueness",
            emojis.size,
            emojis.map { it.emoji }.distinct().size
        )
        assertTrue(emojis.any { it.emoji == "🇵🇰" })
        assertTrue(emojis.any { it.emoji == "🇺🇸" })
        assertTrue(emojis.any { it.emoji == "🇯🇵" })
        assertTrue(emojis.any { it.emoji == "🫓" })
        assertTrue(emojis.any { it.emoji == "🕋" })
    }

    @Test
    fun emojiKitchenEngine_rendersAllStylesAndSavesNonEmptyPng() {
        com.example.keyboard.emoji.EmojiMixStyle.entries.forEach { style ->
            val bmp = com.example.keyboard.emoji.EmojiKitchenEngine.renderStickerBitmap(
                leftEmoji = "😂",
                rightEmoji = "🔥",
                style = style,
                sizePx = 512
            )
            assertEquals(512, bmp.width)
            assertEquals(512, bmp.height)
            bmp.recycle()
        }

        val saved = com.example.keyboard.emoji.EmojiKitchenEngine.saveStickerToFile(
            context = context,
            leftEmoji = "😍",
            rightEmoji = "👑",
            style = com.example.keyboard.emoji.EmojiMixStyle.ROYAL_CROWN
        )
        assertTrue(saved.exists() && saved.length() > 0L)
        saved.delete()
    }

    @Test
    fun ramblerVoiceProcessor_removesFillersAndAppliesCorrections() {
        val cleaned = com.example.ime.RamblerVoiceProcessor.process("uh I think um we should, you know, ship it today er yes")
        assertEquals("I think we should ship it today yes", cleaned)

        val corrected = com.example.ime.RamblerVoiceProcessor.process("let's meet at 4, actually make it 5")
        assertEquals("let's meet at 5", corrected)

        val noWait = com.example.ime.RamblerVoiceProcessor.process("I want tea, no wait, coffee")
        assertEquals("I want coffee", noWait)

        val replaced = com.example.ime.RamblerVoiceProcessor.process("send the report on Friday replace Friday with Monday")
        assertEquals("send the report on Monday", replaced)

        val passthrough = com.example.ime.RamblerVoiceProcessor.process("uh keep raw words", enabled = false)
        assertEquals("uh keep raw words", passthrough)
    }

    @Test
    fun expressiveThemesAndAmoledOverride_workProperly() {
        val allNames = com.example.keyboard.model.KeyboardThemeCatalog.allThemes.map { it.name }
        assertTrue(allNames.contains("Blush Lilac"))
        assertTrue(allNames.contains("Sunset Peach"))
        assertTrue(allNames.contains("Fresh Mint"))
        assertTrue(allNames.contains("AMOLED Pure Black"))

        val cobalt = com.example.keyboard.model.KeyboardThemeCatalog.getById("swiftkey_cobalt")
        assertTrue(cobalt.isDark)
        val amoledCobalt = com.example.keyboard.model.KeyboardThemeCatalog.applyAmoledOverride(cobalt, enabled = true)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF000000), amoledCobalt.bgStart)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF000000), amoledCobalt.bgEnd)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF000000), amoledCobalt.barBg)

        // Light themes must remain unchanged even when AMOLED Pure Black is enabled
        val blush = com.example.keyboard.model.KeyboardThemeCatalog.getById("expressive_blush_lilac")
        assertFalse(blush.isDark)
        val unchangedBlush = com.example.keyboard.model.KeyboardThemeCatalog.applyAmoledOverride(blush, enabled = true)
        assertEquals(blush.bgStart, unchangedBlush.bgStart)
    }

    @Test
    fun clipboardRetention_defaultsTo24hAndPrunesExpiredUnpinnedOnly() = runTest {
        val defaultPrefs = com.example.data.prefs.KeyboardPreferences()
        assertEquals(24, defaultPrefs.clipboardRetentionHours)
        assertTrue(defaultPrefs.ramblerVoiceEnabled)
        assertTrue(defaultPrefs.autoCheckUpdatesEnabled)
        assertEquals(5, com.example.data.prefs.KeyboardPreferences.CLIPBOARD_RETENTION_STEPS.size)

        val localDao = db.swiftKeyDao()
        val now = 1_750_000_000_000L
        val oldTime = now - (30L * 3_600_000L) // 30 hours ago
        val recentTime = now - (2L * 3_600_000L) // 2 hours ago
        localDao.insertClipboardItem(com.example.data.local.ClipboardItemEntity(text = "old_unpinned", isPinned = false, createdAt = oldTime))
        localDao.insertClipboardItem(com.example.data.local.ClipboardItemEntity(text = "old_pinned", isPinned = true, createdAt = oldTime))
        localDao.insertClipboardItem(com.example.data.local.ClipboardItemEntity(text = "recent_unpinned", isPinned = false, createdAt = recentTime))

        localRepo.pruneExpiredUnpinnedClipboard(retentionHours = 24, nowMs = now)

        val remaining = localDao.getAllClipboardItemsOnce().map { it.text }.toSet()
        assertFalse("Expired unpinned clip should be removed", remaining.contains("old_unpinned"))
        assertTrue("Pinned clip must never be pruned", remaining.contains("old_pinned"))
        assertTrue("Recent unpinned clip must stay", remaining.contains("recent_unpinned"))

        // Never (-1) leaves even very old unpinned clips untouched
        localDao.insertClipboardItem(com.example.data.local.ClipboardItemEntity(text = "ancient_keep", isPinned = false, createdAt = now - 900L * 3_600_000L))
        localRepo.pruneExpiredUnpinnedClipboard(retentionHours = -1, nowMs = now)
        assertTrue(localDao.getAllClipboardItemsOnce().any { it.text == "ancient_keep" })
    }

    @Test
    fun rewriteToneIncludesEmotiveAndSpeedFormatterFormatsMbps() {
        assertTrue(com.example.ai.RewriteTone.entries.any { it == com.example.ai.RewriteTone.EMOTIVE })
        assertEquals("", com.example.update.GitHubReleaseUpdater.formatSpeedMbps(0L))
        assertEquals("49 KB/s", com.example.update.GitHubReleaseUpdater.formatSpeedMbps(50_000L))
        val mbps = com.example.update.GitHubReleaseUpdater.formatSpeedMbps(1_250_000L) // 10.0 Mbps
        assertEquals("10.0 Mbps", mbps)
    }

    @Test
    fun ramblerVoiceProcessor_countsFillersPreservesRealWordsAndDecidesGeminiPolish() {
        val result = com.example.ime.RamblerVoiceProcessor.processDetailed(
            "uh I need um an umbrella this summer, like, for a human friend er yes"
        )
        assertEquals("I need an umbrella this summer, for a human friend yes", result.cleanedText)
        assertEquals(4, result.fillersRemovedCount)
        assertFalse(result.appliedSelfCorrection)
        assertTrue(com.example.ime.RamblerVoiceProcessor.shouldUseGeminiPolish(result, enabled = true))
        assertFalse(com.example.ime.RamblerVoiceProcessor.shouldUseGeminiPolish(result, enabled = false))

        val shortCmd = com.example.ime.RamblerVoiceProcessor.processDetailed("um open settings")
        assertEquals("open settings", shortCmd.cleanedText)
        assertEquals(1, shortCmd.fillersRemovedCount)
        assertFalse(com.example.ime.RamblerVoiceProcessor.shouldUseGeminiPolish(shortCmd, enabled = true))

        val selfFix = com.example.ime.RamblerVoiceProcessor.processDetailed("call 4, actually make it 5")
        assertTrue(selfFix.appliedSelfCorrection)
        assertTrue(com.example.ime.RamblerVoiceProcessor.shouldUseGeminiPolish(selfFix, enabled = true))

        val urdu = com.example.ime.RamblerVoiceProcessor.processDetailed("السلام علیکم آپ کیسے ہیں")
        assertEquals("السلام علیکم آپ کیسے ہیں", urdu.cleanedText)
        assertEquals(0, urdu.fillersRemovedCount)
    }

    @Test
    fun voiceRotationGraceController_preservesSessionWithinGraceWindow() {
        val grace = com.example.ime.VoiceRotationGraceController(graceDurationMs = 1_800L)
        assertFalse(grace.shouldPreserveSession(nowMs = 1_000L))

        // Rotating while idle must NOT arm the grace window
        grace.onConfigurationChanged(isListeningOrFinishing = false, nowMs = 1_000L)
        assertFalse(grace.shouldPreserveSession(nowMs = 1_100L))
        assertEquals(0L, grace.remainingGraceMs(nowMs = 1_100L))

        // Rotating while listening preserves session for the full grace period
        grace.onConfigurationChanged(isListeningOrFinishing = true, nowMs = 2_000L)
        assertTrue(grace.shouldPreserveSession(nowMs = 2_500L))
        assertEquals(1_300L, grace.remainingGraceMs(nowMs = 2_500L))
        assertTrue(grace.shouldPreserveSession(nowMs = 3_799L))
        assertFalse(grace.shouldPreserveSession(nowMs = 3_800L))

        // Manual stop clears grace window immediately
        grace.onConfigurationChanged(isListeningOrFinishing = true, nowMs = 5_000L)
        assertTrue(grace.shouldPreserveSession(nowMs = 5_200L))
        grace.clear()
        assertFalse(grace.shouldPreserveSession(nowMs = 5_200L))
    }
}



