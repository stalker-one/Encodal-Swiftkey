package com.example

import com.example.data.remote.SwiftKeyCloudRepository
import com.example.update.GitHubReleaseUpdater
import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseNotesAndBackupTest {
    @Test
    fun cleanReleaseNotes_keepsOnlyTheChanges() {
        val body = """
            ## What's New in v1.0.9

            - Fix **cloud restore**

            ### Direct APK Installation
            Download `app.apk` from the Assets section below.

            **Full Changelog**: https://github.com/o/r/compare/a...b
        """.trimIndent()
        assertEquals("• Fix cloud restore", GitHubReleaseUpdater.cleanReleaseNotes(body))
    }

    @Test
    fun clipCreatedAt_keepsCopyTimeAndNeverExceedsNow() {
        val now = 10_000_000L
        assertEquals(1_000_000L, SwiftKeyCloudRepository.clipCreatedAt(1_000_000L, now).toDate().time)
        assertEquals(now - 60_000L, SwiftKeyCloudRepository.clipCreatedAt(now + 5_000L, now).toDate().time)
    }
}
