package com.example

import com.example.core.NomadDownloadService
import com.example.core.PackDownloader
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class DownloadThrottlingTest {

    @Test
    fun bytesToHexMatchesStandardFormatting() {
        val sample = byteArrayOf(0x00, 0x0f, 0x1a, 0x7f, 0x80.toByte(), 0xfe.toByte(), 0xff.toByte())
        val expected = sample.joinToString("") { "%02x".format(it) }
        assertEquals(expected, PackDownloader.bytesToHex(sample))
    }

    @Test
    fun computeFileSha256MatchesDigestAndReportsFinalProgress() = runBlocking {
        val tmp = File.createTempFile("campo_dl_test_", ".bin")
        try {
            // Write > 512 KB so multiple 256 KB buffer reads execute.
            val payload = ByteArray(600 * 1024) { idx -> (idx * 31 + 7).toByte() }
            tmp.writeBytes(payload)

            val expectedSha = PackDownloader.bytesToHex(
                MessageDigest.getInstance("SHA-256").digest(payload)
            )
            val progressCalls = mutableListOf<Pair<Long, Long>>()
            val actualSha = PackDownloader.computeFileSha256(tmp) { hashed, total ->
                progressCalls.add(hashed to total)
            }

            assertEquals(expectedSha, actualSha)
            assertTrue("Expected at least one final progress event", progressCalls.isNotEmpty())
            assertEquals(payload.size.toLong() to payload.size.toLong(), progressCalls.last())
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun packDownloaderProgressThrottleEnforcesIntervalAndForce() {
        val interval = PackDownloader.UI_PROGRESS_INTERVAL_MS
        assertTrue(PackDownloader.shouldEmitProgress(nowMs = 100L, lastEmitMs = 0L))
        assertFalse(PackDownloader.shouldEmitProgress(nowMs = 300L, lastEmitMs = 100L))
        assertFalse(PackDownloader.shouldEmitProgress(nowMs = 100L + interval - 1L, lastEmitMs = 100L))
        assertTrue(PackDownloader.shouldEmitProgress(nowMs = 100L + interval, lastEmitMs = 100L))
        assertTrue(PackDownloader.shouldEmitProgress(nowMs = 120L, lastEmitMs = 100L, force = true))
    }

    @Test
    fun downloadNotificationThrottleSuppressesRapidTicksButAllowsTransitions() {
        val interval = NomadDownloadService.MIN_NOTIFY_INTERVAL_MS

        // Suppress rapid updates in the same phase inside the interval.
        assertFalse(
            NomadDownloadService.shouldUpdateNotification(
                nowMs = 1500L,
                lastMs = 1000L,
                newPercent = 25,
                lastPercent = 24,
                newTitle = "Downloading wiki.zim",
                lastTitle = "Downloading wiki.zim",
                newSubtitle = "Downloading · 250.0 / 1000.0 MB",
                lastSubtitle = "Downloading · 240.0 / 1000.0 MB"
            )
        )

        // Allow update once interval elapsed and content changed.
        assertTrue(
            NomadDownloadService.shouldUpdateNotification(
                nowMs = 1000L + interval,
                lastMs = 1000L,
                newPercent = 25,
                lastPercent = 24,
                newTitle = "Downloading wiki.zim",
                lastTitle = "Downloading wiki.zim",
                newSubtitle = "Downloading · 250.0 / 1000.0 MB",
                lastSubtitle = "Downloading · 240.0 / 1000.0 MB"
            )
        )

        // Allow immediate update on phase change even inside the interval.
        assertTrue(
            NomadDownloadService.shouldUpdateNotification(
                nowMs = 1100L,
                lastMs = 1000L,
                newPercent = 99,
                lastPercent = 99,
                newTitle = "Downloading wiki.zim",
                lastTitle = "Downloading wiki.zim",
                newSubtitle = "Verifying SHA-256 (10%)…",
                lastSubtitle = "Downloading · 990.0 / 1000.0 MB"
            )
        )

        // Allow immediate update on completion (100%).
        assertTrue(
            NomadDownloadService.shouldUpdateNotification(
                nowMs = 1050L,
                lastMs = 1000L,
                newPercent = 100,
                lastPercent = 98,
                newTitle = "Downloading wiki.zim",
                lastTitle = "Downloading wiki.zim",
                newSubtitle = "Downloading · 1000.0 / 1000.0 MB",
                lastSubtitle = "Downloading · 980.0 / 1000.0 MB"
            )
        )

        // Suppress identical update even after interval elapsed.
        assertFalse(
            NomadDownloadService.shouldUpdateNotification(
                nowMs = 1000L + interval * 5,
                lastMs = 1000L,
                newPercent = 25,
                lastPercent = 25,
                newTitle = "Downloading wiki.zim",
                lastTitle = "Downloading wiki.zim",
                newSubtitle = "Downloading · 250.0 / 1000.0 MB",
                lastSubtitle = "Downloading · 250.0 / 1000.0 MB"
            )
        )
    }
}
