package com.petal.browser.download

import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests for Download Consolidation Stage D:
 * Plugins & Download Sources
 */
class DownloadStageDTest {

    @Test
    fun testDownloadSource_IdentifiersAndValues() {
        assertEquals(DownloadSource.HTTP_MOZILLA, DownloadSource.fromIdentifier("mozilla"))
        assertEquals(DownloadSource.YTDLP, DownloadSource.fromIdentifier("ytdlp"))

        // Case insensitivity
        assertEquals(DownloadSource.HTTP_MOZILLA, DownloadSource.fromIdentifier("MOZILLA"))
        assertEquals(DownloadSource.YTDLP, DownloadSource.fromIdentifier("YtDlp"))

        // Unknown fallback
        assertEquals(DownloadSource.HTTP_MOZILLA, DownloadSource.fromIdentifier("unknown_plugin"))
    }
}
