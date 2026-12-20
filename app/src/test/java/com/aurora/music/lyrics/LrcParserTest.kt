package com.aurora.music.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parsesTimedLinesAndIgnoresMetadata() {
        val doc = LrcParser.parse("[ar:Fulano]\n[ti:Musica]\n[00:12.50]Primeira\n[00:15.5]Segunda\n")
        assertTrue(doc.synced)
        assertEquals(listOf("Primeira", "Segunda"), doc.lines.map { it.text })
        assertEquals(listOf(12_500L, 15_500L), doc.lines.map { it.startMs })
    }

    @Test
    fun multipleStampsAreSorted() {
        val doc = LrcParser.parse("[00:30.00][00:10.00]Refrão\n[00:20.00]Verso")
        assertEquals(listOf("Refrão", "Verso", "Refrão"), doc.lines.map { it.text })
        assertEquals(listOf(10_000L, 20_000L, 30_000L), doc.lines.map { it.startMs })
    }

    @Test
    fun offsetTagShiftsLyricsEarlier() {
        val doc = LrcParser.parse("[offset:+500]\n[00:10.00]Oi")
        assertEquals(9_500L, doc.lines[0].startMs)
    }

    @Test
    fun wordTimingsAreParsed() {
        val doc = LrcParser.parse("[00:10.00]<00:10.00>Ola <00:10.50>mundo")
        val line = doc.lines[0]
        assertEquals("Ola mundo", line.text)
        assertEquals(listOf(10_000L, 10_500L), line.words.map { it.startMs })
    }

    @Test
    fun textWithoutTimestampsIsPlain() {
        val doc = LrcParser.parse("\nLinha um\nLinha dois\n\n")
        assertFalse(doc.synced)
        assertEquals(listOf("Linha um", "Linha dois"), doc.lines.map { it.text })
    }

    @Test
    fun lineIndexLookup() {
        val doc = LrcParser.parse("[00:10.00]a\n[00:20.00]b")
        assertEquals(-1, LyricsEngine.lineIndexAt(doc.lines, 5_000))
        assertEquals(0, LyricsEngine.lineIndexAt(doc.lines, 10_000))
        assertEquals(1, LyricsEngine.lineIndexAt(doc.lines, 25_000))
    }
}
