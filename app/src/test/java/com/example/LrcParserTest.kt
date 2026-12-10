package com.example

import com.example.model.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun `parses standard timed LRC and rejects untimed lines`() {
        val raw = """
            [ar:Studio Artist]
            [ti:Midnight Echo]
            [00:12.50]First line plays here
            [00:25.00]Second line follows
        """.trimIndent()

        val state = LrcParser.parse("song_1", raw, "Zing Studio")
        assertTrue(state.isAvailable)
        assertTrue(state.isSynchronized)
        assertFalse(state.hasWordTiming)
        assertEquals(2, state.lines.size)
        assertEquals(12_500L, state.lines[0].timeMs)
        assertEquals("First line plays here", state.lines[0].text)
        assertEquals(0, LrcParser.activeLineIndex(state.lines, 13_000L))
        assertEquals(1, LrcParser.activeLineIndex(state.lines, 25_000L))
    }

    @Test
    fun `parses enhanced word-timed LRC`() {
        val raw = "[00:05.00]<00:05.00>Golden <00:05.60>waves <00:06.20>roll"
        val state = LrcParser.parse("song_2", raw)
        assertTrue(state.isAvailable)
        assertTrue(state.hasWordTiming)
        assertEquals(1, state.lines.size)
        assertEquals(3, state.lines[0].words.size)
        assertEquals(5_600L, state.lines[0].words[1].startTimeMs)
    }

    @Test
    fun `rejects untimed plain lyrics so they are not shown as synced`() {
        val plain = "Line one without timing\nLine two without timing"
        val state = LrcParser.parse("song_3", plain)
        assertFalse(state.isAvailable)
        assertFalse(state.isSynchronized)
        assertTrue(state.lines.isEmpty())
    }
}
