package com.chrada.guitar

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class FormatsTest {
    private val take = Take(listOf(NoteEvent(0, 0, 52, 104), NoteEvent(250, 0, 0, 0)), 500)

    @Test fun midiUsesMillisecondTimingAndClosesNotes() {
        val output = ByteArrayOutputStream()
        writeMidi(take, output)
        val bytes = output.toByteArray()
        assertEquals("MThd", bytes.decodeToString(0, 4))
        assertEquals("MTrk", bytes.decodeToString(14, 18))
        val header = ByteBuffer.wrap(bytes)
        assertEquals(500, header.getShort(12).toInt())
        assertEquals(14, header.getInt(18))
        assertArrayEquals(
            intArrayOf(0, 0x90, 52, 104, 0x81, 0x7a, 0x80, 52, 0, 0x81, 0x7a, 0xff, 0x2f, 0)
                .map(Int::toByte).toByteArray(),
            bytes.copyOfRange(22, bytes.size)
        )
    }

    @Test fun wavDecodesWithCorrectDurationAndAudibleSignal() {
        val output = ByteArrayOutputStream()
        val received = mutableListOf<NoteEvent>()
        writeWav(take, output, object : TakeRenderer {
            override fun apply(event: NoteEvent) { received.add(event) }
            override fun render(samples: ShortArray, frames: Int, rate: Int) {
                samples.fill(if (received.last().velocity > 0) 1000 else 0)
            }
        })
        assertEquals(take.events, received)
        val bytes = output.toByteArray()
        val wav = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", bytes.decodeToString(0, 4))
        assertEquals("WAVE", bytes.decodeToString(8, 12))
        assertEquals(44100, wav.getInt(24))
        assertEquals(1, wav.getShort(22).toInt())
        assertEquals(176400, wav.getInt(40))
        assertEquals(176444, bytes.size)
        assertEquals(1000, wav.getShort(44).toInt())
        assertEquals(0, wav.getShort(44 + 11025 * 2).toInt())
    }

    @Test fun tabKeepsChordsAndTwoDigitFrets() {
        val input = "e|-12-|\nB|-0--|\nG|----|\nD|----|\nA|----|\nE|0---|"
        val score = checkNotNull(parseTab(input))
        assertEquals(listOf(TabStep(0, listOf(TabNote(0, 0))),
            TabStep(1, listOf(TabNote(5, 12), TabNote(4, 0)))), score.steps)
        assertNull(parseTab(input.replace("12", "23")))
        assertNull(parseTab(input.replace("12", "h2")))
    }
}
