package com.example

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
}

