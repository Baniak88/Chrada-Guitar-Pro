package com.chrada.guitar

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal class MetronomeState {
    var tempo by mutableIntStateOf(96)
    var running by mutableStateOf(false)
    var beat by mutableIntStateOf(0)
}

@Composable
internal fun RunMetronome(state: MetronomeState, audioReady: Boolean) {
    LaunchedEffect(audioReady, state.running, state.tempo) {
        if (!audioReady || !state.running) {
            state.beat = 0
            if (!audioReady) state.running = false
            return@LaunchedEffect
        }
        val period = 60_000.0 / state.tempo
        val start = SystemClock.elapsedRealtime()
        var tick = 0L
        while (isActive) {
            state.beat = (tick % 4).toInt() + 1
            NativeAudio.tick(state.beat == 1)
            tick++
            val elapsed = SystemClock.elapsedRealtime() - start
            if (elapsed > tick * period) tick = (elapsed / period).toLong() + 1
            delay((tick * period - elapsed).toLong().coerceAtLeast(1))
        }
    }
}

@Composable
internal fun ToolsPanel(audioReady: Boolean, metronome: MetronomeState) {
    var tool by rememberSaveable { mutableIntStateOf(0) }
    val names = listOf(R.string.tuner_short, R.string.metronome, R.string.recording, R.string.tab_short, R.string.midi_short)
        .map { stringResource(it) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChipRow(names, tool) { tool = it }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (tool) {
                0 -> StudioCard { TunerPanel(audioReady) }
                1 -> StudioCard {
                    StudioHeading(R.string.metronome)
                    Text(stringResource(R.string.tempo, metronome.tempo), style = MaterialTheme.typography.displaySmall)
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        OutlinedButton({ metronome.tempo = (metronome.tempo - 1).coerceAtLeast(35) }) { Text("−1") }
                        Slider(metronome.tempo.toFloat(), { metronome.tempo = it.roundToInt() }, Modifier.weight(1f).padding(horizontal = 8.dp),
                            valueRange = 35f..220f)
                        OutlinedButton({ metronome.tempo = (metronome.tempo + 1).coerceAtMost(220) }) { Text("+1") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Button(onClick = { metronome.running = !metronome.running }, enabled = audioReady) {
                            Text(stringResource(if (metronome.running) R.string.stop else R.string.start))
                        }
                        if (metronome.beat > 0) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (beat in 1..4) {
                                    Surface(Modifier.size(18.dp), shape = androidx.compose.foundation.shape.CircleShape,
                                        color = if (beat == metronome.beat) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant) {}
                                }
                            }
                            Text(stringResource(R.string.beat, metronome.beat))
                        }
                    }
                }
                2 -> StudioCard { RecordingPanel(audioReady) }
                3 -> StudioCard { TabPanel(audioReady) }
                else -> StudioCard { MidiPanel(audioReady) }
            }
        }
    }
}

@Composable
private fun TunerPanel(foregroundAudio: Boolean) {
    val context = LocalContext.current
    var listening by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    var reading by remember { mutableStateOf<Reading?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        listening = granted
        error = if (granted) null else R.string.microphone_denied
    }
    LaunchedEffect(listening, foregroundAudio) {
        reading = null
        if (!listening || !foregroundAudio) return@LaunchedEffect
        val available = listenForPitch { detected ->
            withContext(Dispatchers.Main) { reading = detected }
        }
        if (!available) {
            error = R.string.microphone_error
            listening = false
        }
    }
    StudioHeading(R.string.tuner)
    Button(enabled = foregroundAudio, onClick = {
        if (listening) {
            listening = false
        } else if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            error = null
            listening = true
        } else {
            permission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }) { Text(stringResource(if (listening) R.string.stop else R.string.start)) }
    error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
    if (listening && foregroundAudio) {
        val detected = reading
        Text(if (detected == null) stringResource(R.string.play_single_note)
        else stringResource(R.string.tuner_reading, pitchLabel(detected.note), detected.cents, detected.frequency))
    }
}

@SuppressLint("MissingPermission")
private suspend fun listenForPitch(report: suspend (Reading?) -> Unit): Boolean = withContext(Dispatchers.IO) {
    val rate = 16_000
    val samples = ShortArray(2048)
    val minBytes = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
    if (minBytes <= 0) return@withContext false
    val input = try {
        AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, maxOf(minBytes, samples.size * 4))
    } catch (_: SecurityException) {
        return@withContext false
    } catch (_: IllegalArgumentException) {
        return@withContext false
    }
    try {
        if (input.state != AudioRecord.STATE_INITIALIZED) return@withContext false
        input.startRecording()
        if (input.recordingState != AudioRecord.RECORDSTATE_RECORDING) return@withContext false
        while (currentCoroutineContext().isActive) {
            val count = input.read(samples, 0, samples.size, AudioRecord.READ_BLOCKING)
            if (count < 0) return@withContext false
            if (count == samples.size) report(detectPitch(samples, rate))
        }
        true
    } catch (_: IllegalStateException) {
        false
    } finally {
        input.release()
    }
}

@Composable
private fun RecordingPanel(audioReady: Boolean) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var playing by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var exportStatus by remember { mutableStateOf<Int?>(null) }
    val take = GuitarNotes.take

    suspend fun saveTake(uri: android.net.Uri, snapshot: Take, midi: Boolean): Int =
        withContext(Dispatchers.IO) {
            try {
                val output = checkNotNull(context.contentResolver.openOutputStream(uri))
                output.use { if (midi) writeMidi(snapshot, it) else renderWav(snapshot, it) }
                R.string.export_ok
            } catch (_: java.io.IOException) {
                R.string.export_error
            } catch (_: SecurityException) {
                R.string.export_error
            } catch (_: IllegalStateException) {
                R.string.export_error
            }
        }

    val wavFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri ->
        if (uri != null && take != null) scope.launch {
            exporting = true
            try { exportStatus = saveTake(uri, take, false) } finally { exporting = false }
        }
    }
    val midiFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/midi")) { uri ->
        if (uri != null && take != null) scope.launch {
            exporting = true
            try { exportStatus = saveTake(uri, take, true) } finally { exporting = false }
        }
    }
    LaunchedEffect(audioReady, playing) {
        if (!audioReady) playing = false
        if (!audioReady || !playing || take == null) return@LaunchedEffect
        val start = SystemClock.elapsedRealtime()
        take.effects.forEachIndexed { index, value -> NativeAudio.setEffect(index, value) }
        try {
            for (event in take.events) {
                delay((event.time - (SystemClock.elapsedRealtime() - start)).coerceAtLeast(0))
                if (event.velocity == 0) NativeAudio.release(event.string + 16)
                else NativeAudio.pluck(event.string + 16, event.note, event.velocity / 127f, event.bank, event.technique)
            }
            delay((take.duration - (SystemClock.elapsedRealtime() - start)).coerceAtLeast(0) + 1500)
            playing = false
        } finally {
            take.events.map { it.string }.distinct().forEach { NativeAudio.release(it + 16) }
            GuitarEffects.restore()
        }
    }
    StudioHeading(R.string.recording)
    Text(stringResource(R.string.record_hint))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = {
            if (GuitarNotes.recording) GuitarNotes.stop() else GuitarNotes.start()
        }, enabled = audioReady && !playing && !exporting) {
            Text(stringResource(if (GuitarNotes.recording) R.string.stop else R.string.record))
        }
        OutlinedButton(onClick = { playing = !playing }, enabled = audioReady && take != null && !GuitarNotes.recording) {
            Text(stringResource(if (playing) R.string.stop else R.string.play))
        }
    }
    if (take != null && !GuitarNotes.recording) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { wavFile.launch("Chrada.wav") }, enabled = !exporting) { Text("WAV") }
            OutlinedButton(onClick = { midiFile.launch("Chrada.mid") }, enabled = !exporting) { Text("MIDI") }
        }
    }
    exportStatus?.let { Text(stringResource(it)) }
}

@Composable
private fun TabPanel(audioReady: Boolean) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var score by remember { mutableStateOf<TabScore?>(null) }
    var failed by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var tempo by rememberSaveable { mutableIntStateOf(96) }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val bytes = ByteArray(16_385)
                        var length = 0
                        while (length < bytes.size) {
                            val read = input.read(bytes, length, bytes.size - length)
                            if (read <= 0) break
                            length += read
                        }
                        if (length == bytes.size) null else parseTab(bytes.decodeToString(0, length))
                    }
                } catch (_: java.io.IOException) {
                    null
                } catch (_: SecurityException) {
                    null
                }
            }
            failed = parsed == null
            if (parsed != null) score = parsed
        }
    }
    LaunchedEffect(playing, audioReady, score) {
        val current = score
        if (!audioReady) playing = false
        if (!playing || !audioReady || current == null) return@LaunchedEffect
        val started = SystemClock.elapsedRealtime()
        val millisPerColumn = 15_000.0 / tempo
        try {
            for (step in current.steps) {
                val at = (step.column * millisPerColumn).toLong()
                delay((at - (SystemClock.elapsedRealtime() - started)).coerceAtLeast(0))
                for (note in step.notes) {
                    NativeAudio.release(32 + note.string)
                    NativeAudio.pluck(32 + note.string, Standard.notes[note.string] + note.fret, 0.75f)
                }
            }
            delay(800)
        } finally {
            Standard.notes.indices.forEach { NativeAudio.release(32 + it) }
        }
        playing = false
    }
    StudioHeading(R.string.tab_import)
    Text(stringResource(R.string.tab_format))
    Button(onClick = { importFile.launch(arrayOf("text/plain")) }, enabled = !playing) {
        Text(stringResource(R.string.open_tab))
    }
    if (failed) Text(stringResource(R.string.tab_error), color = MaterialTheme.colorScheme.error)
    score?.let {
        Text(it.text, Modifier.horizontalScroll(rememberScrollState()), fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
        Text(stringResource(R.string.tempo, tempo))
        Slider(tempo.toFloat(), { value -> tempo = value.roundToInt() }, valueRange = 35f..220f, enabled = !playing)
        OutlinedButton(onClick = { playing = !playing }, enabled = audioReady) {
            Text(stringResource(if (playing) R.string.stop else R.string.play))
        }
    }
}
