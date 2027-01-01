package com.example

import com.example.keyboard.model.LanguageCatalog
import org.junit.Assert.assertFalse
import org.junit.Test

class LanguageCatalogCoverageTest {
    @Test
    fun catalogDoesNotInventRegionalPaddingEntries() {
        val codes = LanguageCatalog.allLanguages.map { it.code }

        assertFalse("Synthetic regional padding must not be generated", codes.any { "_reg_" in it })
        assertFalse("Synthetic dialect padding must not be generated", codes.any { it.startsWith("dialect_") })
    }
}
