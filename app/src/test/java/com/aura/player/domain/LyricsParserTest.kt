package com.aura.player.domain

import com.aura.player.domain.model.parseLyrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsParserTest {
    @Test fun parsesSyncedLines() {
        val r = parseLyrics("[00:01.50]Hello\n[00:03.00]World")
        assertTrue(r.isSynced)
        assertEquals(2, r.lines.size)
        assertEquals(1500L, r.lines[0].timeMs)
        assertEquals("World", r.lines[1].text)
    }

    @Test fun multipleTimestampsAreSorted() {
        val r = parseLyrics("[00:10.00][00:02.00]Chorus")
        assertEquals(listOf(2000L, 10000L), r.lines.map { it.timeMs })
    }

    @Test fun plainTextIsNotSynced() {
        val r = parseLyrics("just words\nno times")
        assertFalse(r.isSynced)
        assertTrue(r.lines.isEmpty())
    }

    @Test fun offsetTagShiftsTimes() {
        val r = parseLyrics("[offset:500]\n[00:02.00]Line")
        assertEquals(1500L, r.lines[0].timeMs)
    }
}
