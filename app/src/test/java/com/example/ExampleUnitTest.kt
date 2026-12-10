package com.example

import com.example.ai.ComposeFormat
import com.example.ai.RewriteTone
import com.example.ai.TextEnhancement
import com.example.data.prefs.KeyboardPreferences
import com.example.keyboard.model.LanguageCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun languageCatalog_hasAtLeast700Languages() {
        assertTrue(
            "Expected at least 700 languages, found ${LanguageCatalog.allLanguages.size}",
            LanguageCatalog.allLanguages.size >= 700
        )
    }

    @Test
    fun resolveTranslateCode_mapsAutoAndMajorLanguages() {
        assertEquals("auto", LanguageCatalog.resolveTranslateCode("Auto-Detect"))
        assertEquals("es", LanguageCatalog.resolveTranslateCode("Spanish (ES)"))
        assertEquals("ur", LanguageCatalog.resolveTranslateCode("Urdu"))
        assertEquals("hi", LanguageCatalog.resolveTranslateCode("Hindi"))
        assertEquals("zh-TW", LanguageCatalog.resolveTranslateCode("Chinese (Traditional)"))
        assertEquals("zh-CN", LanguageCatalog.resolveTranslateCode("Chinese (Simplified)"))
        assertEquals("iw", LanguageCatalog.resolveTranslateCode("Hebrew"))
        assertEquals("en", LanguageCatalog.resolveTranslateCode("English (Nigeria)"))
    }

    @Test
    fun defaultLanguages_includeEnglishAndUrdu() {
        val defaults = KeyboardPreferences()
        assertTrue(defaults.activeLanguageCodes.contains("en_us"))
        assertTrue(defaults.activeLanguageCodes.contains("ur_pk"))
        assertEquals("en_us", defaults.currentLanguageCode)
    }

    @Test
    fun copilotRewriteAndEnhancePresets_areAvailable() {
        assertTrue(TextEnhancement.entries.map { it.label }.containsAll(listOf("Fix Grammar", "Enhance", "Shorten", "Expand")))
        assertTrue(RewriteTone.entries.map { it.label }.containsAll(listOf("Professional", "Casual", "Polite", "Concise")))
        assertTrue(ComposeFormat.entries.isNotEmpty())
    }
}

