package com.example

import com.example.core.FormatUtils
import com.example.core.NaturalSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoraCoreUnitTest {
    @Test
    fun naturalSortOrdersNumericPagesProperly() {
        val input = listOf("page_10.jpg", "page_2.jpg", "page_1.jpg", "page_20.jpg", "page_3.png")
        val sorted = input.sortedWith(NaturalSort)
        assertEquals(listOf("page_1.jpg", "page_2.jpg", "page_3.png", "page_10.jpg", "page_20.jpg"), sorted)
    }

    @Test
    fun archiveSafetyRejectsTraversalAndSystemEntries() {
        assertTrue(NaturalSort.isSafeArchiveEntry("ch1/page_01.jpg"))
        assertFalse(NaturalSort.isSafeArchiveEntry("../evil.jpg"))
        assertFalse(NaturalSort.isSafeArchiveEntry("/etc/passwd"))
        assertFalse(NaturalSort.isSafeArchiveEntry("a\\..\\b.png"))
        assertFalse(NaturalSort.isImageEntry("__MACOSX/._page1.jpg"))
        assertTrue(NaturalSort.isImageEntry("vol1/001.webp"))
    }

    @Test
    fun formatUtilsFormatsBytesDurationsAndStripsHtml() {
        assertEquals("0 B", FormatUtils.formatBytes(0))
        assertEquals("1.0 KB", FormatUtils.formatBytes(1024))
        assertEquals("1:05", FormatUtils.formatDuration(65_000))
        assertEquals("1:01:05", FormatUtils.formatDuration(3_665_000))
        assertEquals("Hello world", FormatUtils.stripHtml("<p>Hello <b>world</b></p>"))
    }
}
