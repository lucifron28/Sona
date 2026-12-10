package com.example.sona.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsParserTest {
    @Test
    fun parseLyrics_parsesSyncedLrcAndExpandsMultiTimestamps() {
        val raw = """
            [ti:Midnight]
            [ar:Sona]
            [00:12.50][00:45.00] Chorus line
            [00:05.2] First verse
        """.trimIndent()

        val parsed = parseLyrics(raw)

        assertTrue(parsed.isSynced)
        assertEquals(3, parsed.lines.size)
        assertEquals(5_200L, parsed.lines[0].timestampMs)
        assertEquals("First verse", parsed.lines[0].text)
        assertEquals(12_500L, parsed.lines[1].timestampMs)
        assertEquals("Chorus line", parsed.lines[1].text)
        assertEquals(45_000L, parsed.lines[2].timestampMs)
        assertEquals("Chorus line", parsed.lines[2].text)

        assertEquals(-1, activeLyricLineIndex(parsed, 1_000L))
        assertEquals(0, activeLyricLineIndex(parsed, 5_200L))
        assertEquals(1, activeLyricLineIndex(parsed, 20_000L))
        assertEquals(2, activeLyricLineIndex(parsed, 60_000L))
    }

    @Test
    fun parseLyrics_fallsBackToUnsyncedPlainText() {
        val raw = "Line one\n\nLine two"

        val parsed = parseLyrics(raw)

        assertFalse(parsed.isSynced)
        assertEquals(listOf("Line one", "Line two"), parsed.lines.map { it.text })
        assertEquals(-1, activeLyricLineIndex(parsed, 10_000L))
    }
}
