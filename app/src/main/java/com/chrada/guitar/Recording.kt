package com.chrada.guitar

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.OutputStream
import kotlin.math.roundToInt

internal data class NoteEvent(val time: Int, val string: Int, val note: Int, val velocity: Int, val bank: Int = 0, val technique: Int = 0)
internal data class Take(val events: List<NoteEvent>, val duration: Int, val effects: List<Float> = emptyList())

internal object GuitarNotes {
    var bank = 0
    private var startedAt = 0L
    private var effects = emptyList<Float>()
    private val events = mutableListOf<NoteEvent>()
    var recording by mutableStateOf(false)
        private set
    var take by mutableStateOf<Take?>(null)
        private set

    fun start() {
        effects = GuitarEffects.snapshot()
        startedAt = SystemClock.elapsedRealtime()
        events.clear()
        recording = true
    }

    fun stop() {
        if (!recording) return
        recording = false
        take = if (events.none { it.velocity > 0 }) null else Take(events.toList(), elapsed(), effects)
        events.clear()
    }

    fun pluck(string: Int, note: Int, velocity: Float, technique: Int = 0) {
        NativeAudio.pluck(string, note, velocity, bank, technique)
        val midiVelocity = (velocity * 127).roundToInt().coerceIn(1, 127)
        GuitarMidi.noteOn(string, note, midiVelocity)
        capture(string, note, midiVelocity, technique)
    }

    fun release(string: Int) {
        NativeAudio.release(string)
        GuitarMidi.noteOff(string)
        capture(string, 0, 0)
    }

    private fun elapsed(): Int = (SystemClock.elapsedRealtime() - startedAt).coerceAtMost(120_000).toInt()

    private fun capture(string: Int, note: Int, velocity: Int, technique: Int = 0) {
        if (!recording) return
        if (elapsed() >= 120_000 || events.size >= 20_000) {
            stop()
        } else {
            events.add(NoteEvent(elapsed(), string, note, velocity, bank, technique))
        }
    }
}

private fun DataOutputStream.variableLength(value: Int) {
    var shift = 21
    while (shift > 0 && value shr shift == 0) shift -= 7
    while (shift > 0) {
        writeByte(0x80 or ((value shr shift) and 127))
        shift -= 7
    }
    writeByte(value and 127)
}

internal fun writeMidi(take: Take, output: OutputStream) {
    val buffer = ByteArrayOutputStream()
    val track = DataOutputStream(buffer)
    val active = mutableMapOf<Int, Int>()
    var last = 0
    fun message(time: Int, status: Int, note: Int, velocity: Int) {
        track.variableLength(time - last)
        track.writeByte(status)
        track.writeByte(note)
        track.writeByte(velocity)
        last = time
    }
    for (event in take.events) {
        val channel = event.string
        active.remove(channel)?.let { message(event.time, 0x80 or channel, it, 0) }
        if (event.velocity > 0) {
            active[channel] = event.note
            message(event.time, 0x90 or channel, event.note, event.velocity)
        }
    }
    for ((channel, note) in active) message(take.duration, 0x80 or channel, note, 0)
    track.variableLength(take.duration - last)
    track.write(byteArrayOf(0xff.toByte(), 0x2f, 0))
    val midi = DataOutputStream(output)
    midi.writeBytes("MThd")
    midi.writeInt(6)
    midi.writeShort(0)
    midi.writeShort(1)
    midi.writeShort(500) // Default tempo is 500,000 microseconds per quarter note.
    midi.writeBytes("MTrk")
    midi.writeInt(buffer.size())
    buffer.writeTo(midi)
    midi.flush()
}

internal interface TakeRenderer {
    fun apply(event: NoteEvent)
    fun render(samples: ShortArray, frames: Int, rate: Int)
}

internal fun renderWav(take: Take, output: OutputStream) {
    val handle = NativeAudio.createRender()
    check(handle != 0L)
    try {
        take.effects.forEachIndexed { index, value -> NativeAudio.setRenderEffect(handle, index, value) }
        writeWav(take, output, object : TakeRenderer {
            override fun apply(event: NoteEvent) {
                NativeAudio.renderEvent(handle, event.string, event.note, event.velocity, event.bank, event.technique)
            }
            override fun render(samples: ShortArray, frames: Int, rate: Int) {
                NativeAudio.renderFrames(handle, samples, frames, rate)
            }
        })
    } finally {
        NativeAudio.destroyRender(handle)
    }
}

internal fun writeWav(take: Take, output: OutputStream, renderer: TakeRenderer) {
    val rate = 44_100
    val samples = (take.duration + 1500) * rate.toLong() / 1000
    val bytes = (samples * 2).toInt()
    val wav = DataOutputStream(output.buffered())
    fun int(value: Int) = wav.writeInt(Integer.reverseBytes(value))
    fun short(value: Int) = wav.writeShort(java.lang.Short.reverseBytes(value.toShort()).toInt())
    wav.writeBytes("RIFF")
    int(36 + bytes)
    wav.writeBytes("WAVEfmt ")
    int(16)
    short(1)
    short(1)
    int(rate)
    int(rate * 2)
    short(2)
    short(16)
    wav.writeBytes("data")
    int(bytes)

    val block = ShortArray(512)
    var eventIndex = 0
    var frame = 0L
    while (frame < samples) {
        while (eventIndex < take.events.size && take.events[eventIndex].time * rate.toLong() / 1000 <= frame) {
            renderer.apply(take.events[eventIndex++])
        }
        val next = take.events.getOrNull(eventIndex)?.let { it.time * rate.toLong() / 1000 } ?: samples
        val count = minOf(block.size.toLong(), next - frame, samples - frame).toInt()
        renderer.render(block, count, rate)
        for (index in 0 until count) short(block[index].toInt())
        frame += count
    }
    wav.flush()
}
