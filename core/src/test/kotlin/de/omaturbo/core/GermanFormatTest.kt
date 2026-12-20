package de.omaturbo.core

import org.junit.Assert.assertEquals
import org.junit.Test

class GermanFormatTest {
    @Test
    fun bytes() {
        assertEquals("512 Byte", GermanFormat.bytes(512))
        assertEquals("1,5 KB", GermanFormat.bytes(1_500))
        assertEquals("12,3 MB", GermanFormat.bytes(12_340_000))
        assertEquals("350 MB", GermanFormat.bytes(350_000_000))
        assertEquals("2,0 GB", GermanFormat.bytes(2_000_000_000))
        assertEquals("0 Byte", GermanFormat.bytes(-5))
    }

    @Test
    fun daysAgo() {
        assertEquals("heute", GermanFormat.daysAgo(0))
        assertEquals("gestern", GermanFormat.daysAgo(1))
        assertEquals("vor 12 Tagen", GermanFormat.daysAgo(12))
        assertEquals("vor 3 Monaten", GermanFormat.daysAgo(95))
        assertEquals("vor über einem Jahr", GermanFormat.daysAgo(400))
        assertEquals("vor über 2 Jahren", GermanFormat.daysAgo(800))
    }
}
