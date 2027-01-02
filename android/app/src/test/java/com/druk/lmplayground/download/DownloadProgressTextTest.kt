package com.druk.lmplayground.download

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class DownloadProgressTextTest {

    @Test
    fun `time left is in whole minutes, then steps of five seconds`() {
        assertEquals(180L, DownloadProgressText.roundEta(178))
        assertEquals(180L, DownloadProgressText.roundEta(182))
        assertEquals(60L, DownloadProgressText.roundEta(60))
        assertEquals(45L, DownloadProgressText.roundEta(41))
        assertEquals(50L, DownloadProgressText.roundEta(46))
        assertEquals(5L, DownloadProgressText.roundEta(1))
    }

    @Test
    fun `size keeps its shape as it counts up`() {
        val shapes = listOf(1L, 5_000_000L, 950_000_000L, 1_200_000_000L, 3_110_000_000L).map {
            DownloadProgressText.size(it, 3_110_000_000L, Locale.US).replace(Regex("\\d"), "0")
        }
        assertEquals(setOf("0.00 / 0.00 GB"), shapes.toSet())
    }

    @Test
    fun `small downloads count in megabytes`() {
        assertEquals("200.5 / 484.0 MB", DownloadProgressText.size(200_500_000L, 484_000_000L, Locale.US))
    }

    @Test
    fun `pace has speed and time left once known`() {
        assertEquals("", DownloadProgressText.pace(0, -1, Locale.US))
        assertEquals("24.3 MB/s", DownloadProgressText.pace(24_300_000, -1, Locale.US))
        assertEquals("24.3 MB/s \u00B7 3m", DownloadProgressText.pace(24_300_000, 178, Locale.US))
    }
}
