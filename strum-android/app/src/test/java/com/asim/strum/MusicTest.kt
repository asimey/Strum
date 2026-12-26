package com.asim.strum

import org.junit.Assert.*
import org.junit.Test

class MusicTest {
    @Test fun everyVoicingUsesOnlyChordTonesAndOmitsAtMostTheFifth() {
        for (root in 0..11) for (q in Quality.entries) {
            val c = Chord(root, q)
            val tones = pitches(c.frets, 0).filter { it != X }.map { (it - root + 120) % 12 }.toSet()
            assertTrue(c.name, q.intervals.containsAll(tones))
            assertTrue(c.name, tones.containsAll(q.intervals - 7))
        }
    }
    @Test fun capoRaisesEveryPlayedStringAndKeepsMutes() {
        val f = Chord(2, Quality.MAJOR).frets
        assertArrayEquals(intArrayOf(X, X, 52, 59, 64, 68), pitches(f, 2))
    }
    @Test fun capoNames() {
        assertEquals("A", Chord(7, Quality.MAJOR).concert(2))
        assertEquals("D", Chord(0, Quality.MAJOR).concert(2))
        assertEquals("E", Chord(2, Quality.MAJOR).concert(2))
    }
}
