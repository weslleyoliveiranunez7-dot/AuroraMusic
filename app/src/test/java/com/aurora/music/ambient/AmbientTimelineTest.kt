package com.aurora.music.ambient

import com.aurora.music.lyrics.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientTimelineTest {

    private val lrc = "[00:01.00]hello big world\n[00:05.00]second line\n[00:08.00]"

    @Test
    fun plainTextHasNoTimeline() {
        assertNull(AmbientTimeline.from(LrcParser.parse("sรณ texto\nsem tempo"), 10_000))
    }

    @Test
    fun positionFollowsLineAndWord() {
        val tl = AmbientTimeline.from(LrcParser.parse(lrc), 10_000)!!
        assertEquals(AmbientTimeline.Pos(-1, -1), tl.posAt(500))
        assertEquals(AmbientTimeline.Pos(0, 0), tl.posAt(1_000))
        assertEquals(1, tl.posAt(1_600).word)
        assertEquals(2, tl.posAt(2_000).word)
        assertEquals(2, tl.posAt(4_900).word)
        assertEquals(1, tl.posAt(5_100).line)
    }

    @Test
    fun blankLineHasNoWords() {
        val tl = AmbientTimeline.from(LrcParser.parse(lrc), 10_000)!!
        assertTrue(tl.lines[2].words.isEmpty())
    }

    @Test
    fun wordsStayInsideLine() {
        val tl = AmbientTimeline.from(LrcParser.parse(lrc), 10_000)!!
        tl.lines.forEach { l -> l.words.forEach { w -> assertTrue(w.startMs in l.startMs until l.endMs) } }
    }
}
