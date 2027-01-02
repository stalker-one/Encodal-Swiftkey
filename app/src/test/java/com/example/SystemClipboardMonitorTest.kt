package com.example

import com.example.data.local.ClipboardItemEntity
import com.example.ime.SystemClipboardMonitor
import org.junit.Assert.assertEquals
import org.junit.Test

class SystemClipboardMonitorTest {
    @Test
    fun recentClipboardSnippetsRespectNewestAndOldestSortOrders() {
        val now = 10_000_000L
        val items = listOf(
            ClipboardItemEntity(id = 1, text = "older clip", createdAt = now - 2_000L),
            ClipboardItemEntity(id = 2, text = "newer clip", createdAt = now - 1_000L)
        )

        assertEquals(
            listOf("newer clip", "older clip"),
            SystemClipboardMonitor.selectRecentClipboardSnippets(
                items = items, activeCopiedText = null, nowMs = now,
                maxAgeMs = 10_000L, sortOrder = "newest"
            )
        )
        assertEquals(
            listOf("older clip", "newer clip"),
            SystemClipboardMonitor.selectRecentClipboardSnippets(
                items = items, activeCopiedText = null, nowMs = now,
                maxAgeMs = 10_000L, sortOrder = "oldest"
            )
        )
    }

    @Test
    fun recentClipboardSnippetsDeduplicateWithoutRepeatingActiveClipboard() {
        val now = 10_000_000L
        val items = listOf(
            ClipboardItemEntity(id = 1, text = "https://example.com", createdAt = now - 1_000L),
            ClipboardItemEntity(id = 2, text = "https://EXAMPLE.com", createdAt = now - 500L),
            ClipboardItemEntity(id = 3, text = "another item", createdAt = now - 250L)
        )

        assertEquals(
            listOf("another item"),
            SystemClipboardMonitor.selectRecentClipboardSnippets(
                items = items, activeCopiedText = "https://example.com", nowMs = now,
                maxAgeMs = 10_000L
            )
        )
    }
}
