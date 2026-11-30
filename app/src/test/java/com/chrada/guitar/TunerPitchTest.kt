package com.chrada.guitar

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class TunerPitchTest {
    @Test fun silenceHasNoPitch() {
        assertNull(detectPitch(ShortArray(2048), 16000))
        assertNull(detectPitch(ShortArray(2048) { 1000 }, 16000))
    }

    @Test fun detectsBassAndStandardGuitarNotesWithSecondHarmonic() {
        for (note in listOf(28, 40, 45, 50, 55, 59, 64, 69)) {
            val phase = 2 * PI * frequency(note) / 16000
            val samples = ShortArray(2048) { i ->
                (3500 * sin(i * phase) + 5000 * sin(i * phase * 2)).toInt().toShort()
            }
            val result = checkNotNull(detectPitch(samples, 16000))
            assertEquals(note, result.note)
            assertTrue(kotlin.math.abs(result.cents) < 4)
        }
    }
}
