package com.chrada.guitar

internal data class MidiNote(val channel: Int, val note: Int, val velocity: Int)

internal class MidiDecoder {
    private var status = 0
    private var first = -1
    private var systemExclusive = false

    fun read(data: ByteArray, offset: Int, count: Int): List<MidiNote> {
        val notes = mutableListOf<MidiNote>()
        for (index in offset until offset + count) {
            val byte = data[index].toInt() and 255
            when {
                byte >= 0xF8 -> continue
                byte == 0xF0 -> { systemExclusive = true; status = 0; first = -1 }
                byte == 0xF7 -> { systemExclusive = false; status = 0; first = -1 }
                byte >= 0xF0 -> { status = 0; first = -1 }
                byte >= 0x80 && !systemExclusive -> { status = byte; first = -1 }
                systemExclusive || status == 0 -> continue
                status and 0xE0 == 0xC0 -> continue // Program change and channel pressure use one data byte.
                first < 0 -> first = byte
                else -> {
                    val command = status and 0xF0
                    if (command == 0x80 || command == 0x90) {
                        notes.add(MidiNote(status and 15, first, if (command == 0x80) 0 else byte))
                    }
                    first = -1
                }
            }
        }
        return notes
    }
}
