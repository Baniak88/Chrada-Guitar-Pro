package com.chrada.guitar

import org.junit.Assert.assertEquals
import org.junit.Test

class MidiInputTest {
    @Test fun decodesRunningStatusAndInterleavedClockAcrossPackets() {
        val decoder = MidiDecoder()
        fun feed(vararg values: Int) =
            decoder.read(values.map(Int::toByte).toByteArray(), 0, values.size)
        assertEquals(emptyList<MidiNote>(), feed(0x93, 48, 0xf8))
        assertEquals(listOf(MidiNote(3, 48, 112), MidiNote(3, 49, 0)), feed(112, 49, 0))
        assertEquals(listOf(MidiNote(3, 48, 0)), feed(0xf0, 7, 0xf7, 0x83, 48, 64))
        assertEquals(emptyList<MidiNote>(), feed(0xf1, 0, 64, 80))
    }
}
