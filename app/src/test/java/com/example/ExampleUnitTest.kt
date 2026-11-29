package com.example

import androidx.compose.ui.graphics.toArgb
import com.example.domain.model.CategoryCounts
import com.example.domain.model.RecoveryProgressState
import com.example.domain.model.ScanProgressState
import com.example.ui.theme.DarkMainBackground
import com.example.ui.theme.LightMainBackground
import com.example.ui.theme.ThemeMode
import com.example.util.Formatters
import com.example.util.LocaleHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ExampleUnitTest {
    @Test
    fun themeMode_parsesAndDefaultsSafely() {
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey("dark"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("light"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("system"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("unknown"))
        assertEquals(0xFF080D1C.toInt(), DarkMainBackground.toArgb())
        assertTrue(DarkMainBackground != LightMainBackground)
    }

    @Test
    fun formatters_formatSizesAndDurationsAccurately() {
        assertEquals("0 B", Formatters.formatBytes(0))
        assertEquals("512 B", Formatters.formatBytes(512))
        assertEquals("1.0 KB", Formatters.formatBytes(1024))
        assertEquals("2.5 MB", Formatters.formatBytes((2.5 * 1024 * 1024).toLong()))
        assertEquals("01:05", Formatters.formatDurationMs(65_000L))
    }

    @Test
    fun localeHelper_detectsUrduRtlInAllCases() {
        assertTrue(LocaleHelper.isRtlLanguage("ur"))
        assertFalse(LocaleHelper.isRtlLanguage("en"))
        assertTrue(LocaleHelper.isRtlLanguage("system", Locale.forLanguageTag("ur")))
        assertFalse(LocaleHelper.isRtlLanguage("system", Locale.forLanguageTag("en")))
    }

    @Test
    fun progressStates_computeTotalsAndFractions() {
        val counts = CategoryCounts(photos = 10, videos = 4, documents = 7, audio = 3)
        assertEquals(24, counts.total)

        val scan = ScanProgressState(photosFound = 5, videosFound = 2, documentsFound = 3, audioFound = 1)
        assertEquals(11, scan.totalFound)

        val rec = RecoveryProgressState(totalCount = 4, processedCount = 2, successCount = 2, failedCount = 0)
        assertEquals(0.5f, rec.progressFraction, 0.001f)
    }
}
