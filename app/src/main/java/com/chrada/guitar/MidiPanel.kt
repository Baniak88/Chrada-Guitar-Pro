package com.chrada.guitar

import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiInputPort
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import java.io.IOException
import java.util.concurrent.Executors

internal object GuitarMidi {
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private val sender = Executors.newSingleThreadExecutor()
    private var manager: MidiManager? = null
    private var inputDevice: MidiDevice? = null
    private var outputDevice: MidiDevice? = null
    private var receiverPort: MidiOutputPort? = null
    private var senderPort: MidiInputPort? = null
    private var inputRequest = 0
    private var outputRequest = 0
    private val incoming = mutableSetOf<Int>()
    private val outgoing = mutableMapOf<Int, Int>()
    var ports by mutableStateOf(emptyList<Port>())
        private set
    var input by mutableStateOf<Port?>(null)
        private set
    var output by mutableStateOf<Port?>(null)
        private set
    var error by mutableStateOf(false)
        private set

    data class Port(val device: MidiDeviceInfo, val number: Int, val type: Int, val label: String)

    private val deviceEvents = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) = refresh()
        override fun onDeviceRemoved(device: MidiDeviceInfo) {
            if (input?.device?.id == device.id) connectInput(null)
            if (output?.device?.id == device.id) connectOutput(null)
            refresh()
        }
    }

    @Suppress("DEPRECATION")
    fun start(context: Context) {
        if (manager != null) return
        manager = context.getSystemService(MidiManager::class.java)?.also {
            it.registerDeviceCallback(deviceEvents, handler)
        }
        refresh()
    }

    @Suppress("DEPRECATION")
    private fun refresh() {
        val midi = manager ?: return
        val devices = if (Build.VERSION.SDK_INT >= 33) {
            midi.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM).toList()
        } else midi.devices.toList()
        ports = devices.flatMap { device ->
            val product = device.properties.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "MIDI ${device.id}"
            device.ports.map { Port(device, it.portNumber, it.type, "$product · ${it.name.orEmpty().ifBlank { (it.portNumber + 1).toString() }}") }
        }
    }

    fun stop() {
        connectInput(null)
        connectOutput(null)
        manager?.unregisterDeviceCallback(deviceEvents)
        manager = null
        ports = emptyList()
    }

    fun connectInput(port: Port?) {
        val request = ++inputRequest
        runCatching { receiverPort?.close() }
        runCatching { inputDevice?.close() }
        receiverPort = null
        inputDevice = null
        input = port
        incoming.forEach(NativeAudio::release)
        incoming.clear()
        if (port == null) return
        error = false
        manager?.openDevice(port.device, { device ->
            if (request != inputRequest) {
                runCatching { device?.close() }
                return@openDevice
            }
            val opened = device?.openOutputPort(port.number)
            if (opened == null) {
                runCatching { device?.close() }
                input = null
                error = true
            } else {
                inputDevice = device
                receiverPort = opened
                val decoder = MidiDecoder()
                opened.connect(object : MidiReceiver() {
                    override fun onSend(data: ByteArray, offset: Int, count: Int, timestamp: Long) {
                        val events = synchronized(decoder) { decoder.read(data, offset, count) }
                        if (events.isEmpty()) return
                        handler.post {
                            if (request == inputRequest) for (event in events) {
                                val key = 128 + event.channel * 128 + event.note
                                if (event.velocity == 0) {
                                    incoming.remove(key)
                                    NativeAudio.release(key)
                                } else {
                                    incoming.add(key)
                                    NativeAudio.pluck(key, event.note, event.velocity / 127f, GuitarNotes.bank)
                                }
                            }
                        }
                    }
                })
            }
        }, handler)
    }

    fun connectOutput(port: Port?) {
        val request = ++outputRequest
        val previousPort = senderPort
        val previousDevice = outputDevice
        val notes = outgoing.toMap()
        senderPort = null
        outputDevice = null
        output = port
        outgoing.clear()
        if (previousPort != null || previousDevice != null) sender.execute {
            if (previousPort != null) {
                for ((channel, note) in notes) runCatching { send(previousPort, 0x80 or channel, note, 0) }
                runCatching { previousPort.close() }
            }
            runCatching { previousDevice?.close() }
        }
        if (port == null) return
        error = false
        manager?.openDevice(port.device, { device ->
            if (request != outputRequest) {
                runCatching { device?.close() }
                return@openDevice
            }
            senderPort = device?.openInputPort(port.number)
            if (senderPort == null) {
                runCatching { device?.close() }
                output = null
                error = true
            } else outputDevice = device
        }, handler)
    }

    fun noteOn(channel: Int, note: Int, velocity: Int) {
        val port = senderPort ?: return
        val previous = outgoing.put(channel, note)
        sender.execute {
            try {
                if (previous != null) send(port, 0x80 or channel, previous, 0)
                send(port, 0x90 or channel, note, velocity)
            } catch (_: IOException) {
                handler.post { if (senderPort === port) error = true }
            }
        }
    }

    fun noteOff(channel: Int) {
        val port = senderPort ?: return
        val previous = outgoing.remove(channel) ?: return
        sender.execute {
            try {
                send(port, 0x80 or channel, previous, 0)
            } catch (_: IOException) {
                handler.post { if (senderPort === port) error = true }
            }
        }
    }

    private fun send(port: MidiInputPort, status: Int, note: Int, velocity: Int) {
        port.send(byteArrayOf(status.toByte(), note.toByte(), velocity.toByte()), 0, 3)
    }
}

@Composable
internal fun MidiPanel(audioReady: Boolean) {
    Text(stringResource(R.string.midi_devices), style = MaterialTheme.typography.titleLarge)
    val inputs = GuitarMidi.ports.filter { it.type == MidiDeviceInfo.PortInfo.TYPE_OUTPUT }
    val outputs = GuitarMidi.ports.filter { it.type == MidiDeviceInfo.PortInfo.TYPE_INPUT }
    val none = stringResource(R.string.disconnected)
    Text(stringResource(R.string.midi_input))
    Choice(GuitarMidi.input?.label ?: none, listOf(none) + inputs.map { it.label }, audioReady && inputs.isNotEmpty()) {
        GuitarMidi.connectInput(inputs.getOrNull(it - 1))
    }
    Text(stringResource(R.string.midi_output))
    Choice(GuitarMidi.output?.label ?: none, listOf(none) + outputs.map { it.label }, audioReady && outputs.isNotEmpty()) {
        GuitarMidi.connectOutput(outputs.getOrNull(it - 1))
    }
    if (inputs.isEmpty() && outputs.isEmpty()) Text(stringResource(R.string.no_midi_devices))
    if (GuitarMidi.error) Text(stringResource(R.string.midi_error), color = MaterialTheme.colorScheme.error)
}
