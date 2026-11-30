package com.chrada.guitar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicTest {
    @Test fun standardPitchAndContent() {
        assertEquals(440.0, frequency(69), 0.0001)
        assertEquals("E2", pitchLabel(Standard.notes.first()))
        assertTrue(Tunings.map { it.notes }.distinct().size >= 21)
        assertTrue(Scales.map { it.intervals }.distinct().size >= 31)
        assertTrue(Scales.all { it.intervals == it.intervals.distinct().sorted() && it.intervals.all { pitch -> pitch in 0..11 } })
    }

    @Test fun generatedVoicingsUseExactlyTheChordTonesAndFitFourFingers() {
        val distinct = mutableSetOf<List<Int>>()
        for (root in 0..11) for (type in ChordTypes) {
            val target = type.intervals.map { (root + it) % 12 }.toSet()
            val shapes = voicings(Standard, root, type)
            assertTrue(shapes.isNotEmpty())
            for (shape in shapes) {
                assertEquals(target, shape.frets.mapIndexedNotNull { string, fret ->
                    if (fret < 0) null else (Standard.notes[string] + fret) % 12
                }.toSet())
                val positive = shape.frets.filter { it > 0 }
                assertTrue(positive.size <= 4)
                assertTrue(positive.isEmpty() || positive.max() - positive.min() <= 3)
                assertEquals(positive.size, shape.fingers.filter { it > 0 }.distinct().size)
                distinct.add(shape.frets)
            }
        }
        assertTrue("Only ${distinct.size} distinct shapes", distinct.size >= 2500)
    }
}
