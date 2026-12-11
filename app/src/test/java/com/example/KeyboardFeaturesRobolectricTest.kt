package com.example

import android.content.Context
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SwiftKeyDatabase
import com.example.data.local.SwiftKeyLocalRepository
import com.example.ime.RichContentCommitHelper
import com.example.keyboard.engine.PredictionAndSwipeEngine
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
@Config(sdk = [34])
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
}
