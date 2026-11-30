package com.chrada.guitar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StageTest {
    @Test fun chordSetRoundTripsAndDropsInvalidEntries() {
        assertEquals(DefaultChordSet, decodeChords(encodeChords(DefaultChordSet)))
        assertEquals(listOf(0 to 1, 11 to 13), decodeChords("0:1,99:0,x:y,11:13,0:1,4:99"))
        assertEquals(DefaultChordSet, decodeChords(null))
        assertEquals(emptyList<Pair<Int, Int>>(), decodeChords(""))
    }

    @Test fun preferredShapesMatchCommonOpenChords() {
        assertEquals(listOf(3, 2, 0, 0, 0, 3), preferredVoicing(Standard, 7, ChordTypes[0])?.frets)
        assertEquals(listOf(-1, 3, 2, 0, 1, 0), preferredVoicing(Standard, 0, ChordTypes[0])?.frets)
        assertEquals(listOf(0, 2, 2, 0, 0, 0), preferredVoicing(Standard, 4, ChordTypes[1])?.frets)
    }

    @Test fun chordSymbolsAreCompact() {
        assertEquals("G", chordSymbol(7, 0))
        assertEquals("Em", chordSymbol(4, 1))
        assertEquals("C7", chordSymbol(0, 2))
        assertEquals("Dmaj7", chordSymbol(2, 3))
        assertEquals("Bm7♭5", chordSymbol(11, 9))
    }

    @Test fun everyDefaultChordHasAPlayableStandardVoicing() {
        for ((root, type) in DefaultChordSet) {
            val shape = checkNotNull(preferredVoicing(Standard, root, ChordTypes[type]))
            assertTrue(chordName(root, type), shape.frets.count { it >= 0 } >= 4)
            val bass = shape.frets.indexOfFirst { it >= 0 }
            assertEquals(chordName(root, type), root, (Standard.notes[bass] + shape.frets[bass]) % 12)
        }
    }
}
