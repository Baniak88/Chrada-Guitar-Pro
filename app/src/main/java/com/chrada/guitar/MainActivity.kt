package com.chrada.guitar

import android.os.Bundle
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val audioManager by lazy { getSystemService(AudioManager::class.java) }
    private var active by mutableStateOf(false)
    private var loadFailed by mutableStateOf(false)
    private var prepared = false
    private var foreground = false
    private var focused = false

    private fun startAudio() {
        if (prepared && foreground && focused) {
            active = NativeAudio.start()
            loadFailed = !active
            if (active) GuitarEffects.restore()
        }
    }
    private val focusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
            .setOnAudioFocusChangeListener { change ->
                focused = change > 0
                if (focused) startAudio()
                else {
                    active = false
                    NativeAudio.stop()
                }
            }.build()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val preferences = getSharedPreferences("guitar", Context.MODE_PRIVATE)
        val initialInstrument = preferences.getInt("instrument", 0)
        val initialTuning = preferences.getInt("tuning", 0)
        val initialLeft = preferences.getBoolean("left", false)
        GuitarNotes.bank = initialInstrument.coerceIn(Instrument.entries.indices)
        lifecycleScope.launch {
            prepared = withContext(Dispatchers.IO) { NativeAudio.prepare(assets) }
            loadFailed = !prepared
            startAudio()
            while (isActive) {
                delay(750)
                if (foreground && focused && prepared && !NativeAudio.isRunning()) startAudio()
            }
        }
        setContent {
            MaterialTheme(colorScheme = StudioColors) {
                GuitarApp(active, loadFailed, initialInstrument, initialTuning, initialLeft) { instrument, tuning, left ->
                    preferences.edit().putInt("instrument", instrument).putInt("tuning", tuning)
                        .putBoolean("left", left).apply()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        foreground = true
        GuitarMidi.start(this)
        focused = audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (focused) startAudio() else loadFailed = true
    }

    override fun onPause() {
        GuitarNotes.stop()
        GuitarMidi.stop()
        foreground = false
        focused = false
        active = false
        audioManager.abandonAudioFocusRequest(focusRequest)
        NativeAudio.stop()
        super.onPause()
    }
}

internal class GuitarModel : ViewModel() {
    var screen by mutableIntStateOf(0)
    var chordRoot by mutableIntStateOf(0)
    var chordType by mutableIntStateOf(0)
    var shapeIndex by mutableIntStateOf(0)
    var playMode by mutableIntStateOf(0)
    var selectedShape by mutableStateOf<List<Int>?>(null)
}

@Composable
private fun GuitarApp(
    audioReady: Boolean, audioFailed: Boolean, initialInstrument: Int, initialTuning: Int,
    initialLeft: Boolean, save: (Int, Int, Boolean) -> Unit
) {
    val model: GuitarModel = viewModel()
    val screenState = rememberSaveableStateHolder()
    var instrumentIndex by rememberSaveable { mutableIntStateOf(initialInstrument.coerceIn(Instrument.entries.indices)) }
    val instrument = Instrument.entries[instrumentIndex]
    val tunings = instrument.tunings
    var tuningIndex by rememberSaveable { mutableIntStateOf(initialTuning.coerceIn(tunings.indices)) }
    var left by rememberSaveable { mutableStateOf(initialLeft) }
    val tuning = tunings[tuningIndex.coerceIn(tunings.indices)]
    val assets = LocalContext.current.assets
    val metronome = remember { MetronomeState() }
    RunMetronome(metronome, audioReady)
    val backing = remember(assets) { BackingPlayer(assets) }
    DisposableEffect(backing) { onDispose(backing::stop) }
    LaunchedEffect(audioReady) { if (!audioReady) backing.stop() }

    val destinations = listOf(R.string.play, R.string.chords, R.string.scales, R.string.learn,
        R.string.backing, R.string.effects, R.string.tools)
    val screenIds = listOf(0, 1, 2, 5, 6, 4, 3)
    val selection = screenIds.indexOf(model.screen).coerceAtLeast(0)
    var setup by rememberSaveable { mutableStateOf(false) }
    val titles = Instrument.entries.map { stringResource(it.title) }
    if (setup) {
        AlertDialog(
            onDismissRequest = { setup = false },
            title = { Text(stringResource(R.string.instrument_setup)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Choice(titles[instrumentIndex], titles) { index ->
                        if (instrumentIndex != index) {
                            instrumentIndex = index
                            GuitarNotes.bank = index
                            tuningIndex = 0
                            model.shapeIndex = 0
                            model.selectedShape = null
                            save(instrumentIndex, tuningIndex, left)
                        }
                    }
                    Choice(tuning.name, tunings.map { it.name }) {
                        if (tuningIndex != it) {
                            tuningIndex = it
                            model.shapeIndex = 0
                            model.selectedShape = null
                            save(instrumentIndex, tuningIndex, left)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.left_handed), Modifier.weight(1f))
                        val handLabel = stringResource(R.string.left_handed)
                        Switch(left, { left = it; save(instrumentIndex, tuningIndex, left) },
                            Modifier.semantics { contentDescription = handLabel })
                    }
                }
            },
            confirmButton = { TextButton({ setup = false }) { Text(stringResource(R.string.done)) } },
        )
    }

    Scaffold { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val sidebar = maxWidth >= 600.dp && maxHeight < maxWidth
            Row(Modifier.fillMaxSize()) {
                if (sidebar) Surface(color = MaterialTheme.colorScheme.surface) {
                    Column(
                        Modifier.width(120.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        destinations.forEachIndexed { index, title ->
                            FilterChip(selection == index, { model.screen = screenIds[index] },
                                label = { Text(stringResource(title), maxLines = 1) }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    if (!sidebar) {
                        Text(stringResource(R.string.app_name), Modifier.padding(start = 16.dp, top = 9.dp, bottom = 3.dp),
                            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        ScrollableTabRow(selectedTabIndex = selection, edgePadding = 4.dp) {
                            destinations.forEachIndexed { index, title ->
                                Tab(selection == index, { model.screen = screenIds[index] },
                                    text = { Text(stringResource(title), maxLines = 1) })
                            }
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = if (sidebar) 16.dp else 14.dp)) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                StudioHeading(destinations[selection])
                                if (model.screen <= 2) {
                                    Text("${titles[instrumentIndex]} · ${tuning.name}", maxLines = 1,
                                        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (model.screen <= 2) {
                                TextButton({ setup = true }) { Text(stringResource(R.string.instrument_setup)) }
                            }
                        }
                        if (audioFailed) Text(stringResource(R.string.audio_error), color = MaterialTheme.colorScheme.error)
                        screenState.SaveableStateProvider(model.screen) {
                            when (model.screen) {
                                0 -> {
                                    val modes = listOf(R.string.free_play, R.string.solo_mode, R.string.chord_mode).map { stringResource(it) }
                                    if (model.playMode == 2 && model.selectedShape == null) {
                                        StudioCard {
                                            Choice(modes[model.playMode], modes) { model.playMode = it }
                                            Button(onClick = { model.screen = 1 }) { Text(stringResource(R.string.choose_chord)) }
                                        }
                                    } else {
                                        PlayPanel(tuning, left, audioReady, instrument = instrument, solo = model.playMode == 1,
                                            chord = model.selectedShape.takeIf { model.playMode == 2 },
                                            modeControl = { Choice(modes[model.playMode], modes) { model.playMode = it } })
                                    }
                                }
                                1 -> ChordPanel(tuning, model, audioReady, instrument, left)
                                2 -> ScalePanel(tuning, left, audioReady, instrument)
                                3 -> ToolsPanel(audioReady, metronome)
                                4 -> EffectsPanel()
                                5 -> LessonPanel(audioReady, left)
                                6 -> BackingPanel(audioReady, backing)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Choice(label: String, options: List<String>, enabled: Boolean = true, select: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, enabled = enabled) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp))
            Spacer(Modifier.width(8.dp))
            Text("⌄", Modifier.clearAndSetSemantics {})
        }
        DropdownMenu(expanded, { expanded = false }) {
            options.forEachIndexed { i, option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { expanded = false; select(i) })
            }
        }
    }
}

@Composable
private fun PlayPanel(
    tuning: Tuning, left: Boolean, audioReady: Boolean, scale: Set<Int> = emptySet(),
    instrument: Instrument = Instrument.STEEL, solo: Boolean = false, chord: List<Int>? = null,
    modeControl: @Composable () -> Unit = {},
) {
    var first by rememberSaveable { mutableIntStateOf(0) }
    var visible by rememberSaveable { mutableIntStateOf(6) }
    var showNotes by rememberSaveable { mutableStateOf(false) }
    var technique by rememberSaveable { mutableIntStateOf(0) }
    val fretLimit = instrument.frets + 1
    val start = first.coerceAtMost(fretLimit - visible)
    LaunchedEffect(chord) {
        if (chord != null) {
            val sounding = chord.filter { it >= 0 }
            val lowest = sounding.minOrNull() ?: 0
            val focus = if (lowest == 0 && (sounding.maxOrNull() ?: 0) >= visible) {
                sounding.filter { it > 0 }.minOrNull() ?: 0
            } else lowest
            first = focus.coerceAtMost(fretLimit - visible)
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        val techniques = listOf(R.string.pick, R.string.palm_mute, R.string.slide,
            R.string.legato, R.string.bend, R.string.vibrato).map { stringResource(it) }
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            modeControl()
            Choice(techniques[technique], techniques) { technique = it }
        }
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column {
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    val labels = (start until start + visible).let { if (left) it.reversed() else it.toList() }
                    labels.forEach { fret ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(fret.toString(), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Fretboard(tuning, left, start, visible, audioReady, scale, color = Color(instrument.color),
                    solo = solo, chord = chord, technique = technique,
                    height = (tuning.notes.size * 22).coerceIn(166, 264).dp)
            }
        }
        Spacer(Modifier.height(10.dp))
        StudioCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.first_fret, start))
                    Slider(start.toFloat(), { first = it.roundToInt() }, valueRange = 0f..(fretLimit - visible).toFloat())
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.visible_frets, visible))
                    Slider(visible.toFloat(), {
                        visible = it.roundToInt()
                        first = first.coerceAtMost(fretLimit - visible)
                    }, valueRange = 4f..12f, steps = 7)
                }
            }
        }
        TextButton(onClick = { showNotes = !showNotes }) { Text(stringResource(R.string.accessible_notes)) }
        if (showNotes) {
            tuning.notes.indices.reversed().forEach { string ->
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    val positions = if (chord == null) (start until start + visible).toList()
                            else listOf(chord[string]).filter { it >= 0 }
                    for (fret in positions) {
                        val note = tuning.notes[string] + fret
                        val label = stringResource(R.string.note_action, tuning.notes.size - string, fret, pitchLabel(note))
                        TextButton(
                            enabled = audioReady,
                            onClick = { GuitarNotes.pluck(string, note, 0.8f, technique) },
                            modifier = Modifier.semantics { contentDescription = label }
                        ) { Text(pitchLabel(note)) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Fretboard(
    tuning: Tuning, left: Boolean, first: Int, count: Int, ready: Boolean, scale: Set<Int>,
    targets: Set<TabNote> = emptySet(), color: Color = Color(0xFF503323),
    solo: Boolean = false, chord: List<Int>? = null, technique: Int = 0,
    modifier: Modifier = Modifier, height: androidx.compose.ui.unit.Dp = 172.dp, onPluck: (Int, Int) -> Unit = { _, _ -> },
) {
    val onPluckLatest by rememberUpdatedState(onPluck)
    val active = remember(tuning, left, first, count, ready, solo, chord, technique) { mutableStateMapOf<PointerId, Pair<Int, Int>>() }
    val description = stringResource(R.string.fretboard)
    Canvas(
        modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(10.dp)).semantics { contentDescription = description }
            .pointerInput(tuning, left, first, count, ready, solo, chord, technique) {
                if (!ready) return@pointerInput
                fun cell(position: Offset): Pair<Int, Int> {
                    val (string, fret) = fretCell(position.x / size.width, position.y / size.height,
                        tuning.notes.size, first, count, left)
                    return string to (chord?.get(string) ?: fret)
                }
                try {
                    awaitPointerEventScope {
                        while (true) {
                            for (change in awaitPointerEvent().changes) {
                                val old = active[change.id]
                                if (!change.pressed) {
                                    active.remove(change.id)
                                    if (old != null && active.values.none { it.first == old.first }) {
                                        GuitarNotes.release(old.first)
                                    }
                                } else if (old != null || !change.previousPressed || change.position != change.previousPosition) {
                                    val now = cell(change.position)
                                    if (old != now) {
                                        if (solo) {
                                            active.values.map { it.first }.distinct().forEach(GuitarNotes::release)
                                            active.clear()
                                        } else if (old != null && old.first == now.first) {
                                            if (technique != 2 && technique != 3) GuitarNotes.release(old.first)
                                        }
                                        active[change.id] = now
                                        val crossed = strummedStrings(old?.first, now.first, solo)
                                        val travel = (change.position - change.previousPosition).getDistance()
                                        val velocity = if (old == null) {
                                            (0.2f + change.pressure * 0.48f).coerceIn(0.15f, 1.0f)
                                        } else {
                                            (0.35f + travel / size.height).coerceIn(0.15f, 1.0f)
                                        }
                                        crossed.forEach {
                                            val fret = chord?.get(it) ?: now.second
                                            if (fret >= 0) {
                                                GuitarNotes.pluck(it, tuning.notes[it] + fret, velocity, technique)
                                                onPluckLatest(it, fret)
                                            }
                                        }
                                    }
                                }
                                change.consume()
                            }
                        }
                    }
                } finally {
                    active.values.map { it.first }.distinct().forEach(GuitarNotes::release)
                    active.clear()
                }
            }
    ) {
        val cellWidth = size.width / count
        val spacing = size.height / tuning.notes.size
        drawRect(Brush.verticalGradient(listOf(color, Color(0xFF26221C), color.copy(alpha = .78f))))
        for (column in 0 until count) {
            val fret = first + if (left) count - 1 - column else column
            val x = (column + .5f) * cellWidth
            if (fret in listOf(3, 5, 7, 9, 12, 15, 17, 19, 21, 24)) {
                val double = fret % 12 == 0
                drawCircle(Color(0x55F1DFBA), 4.dp.toPx(), Offset(x, size.height * if (double) .32f else .5f))
                if (double) drawCircle(Color(0x55F1DFBA), 4.dp.toPx(), Offset(x, size.height * .68f))
            }
        }
        for (column in 1 until count) {
            val x = column * cellWidth
            drawLine(Color(0xFF9F8B78), Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
        }
        tuning.notes.indices.forEach { string ->
            val y = (tuning.notes.lastIndex - string + 0.5f) * spacing
            drawLine(Color(0xFFDBCCAE), Offset(0f, y), Offset(size.width, y),
                (1f + (tuning.notes.lastIndex - string) * 0.35f).dp.toPx())
            for (column in 0 until count) {
                val fret = first + if (left) count - 1 - column else column
                val center = Offset((column + 0.5f) * cellWidth, y)
                if (active.values.any { it.first == string && it.second == fret }) {
                    drawCircle(Color(0xFFFFC46B), 8.dp.toPx(), center)
                } else if (TabNote(string, fret) in targets || chord?.get(string) == fret) {
                    drawCircle(Color(0xFF8BE0B2), 8.dp.toPx(), center)
                } else if ((tuning.notes[string] + fret) % 12 in scale) {
                    drawCircle(Color(0xFFC9804F), 4.dp.toPx(), center)
                }
            }
        }
    }
}

@Composable
private fun ScalePanel(tuning: Tuning, left: Boolean, ready: Boolean, instrument: Instrument) {
    var root by rememberSaveable { mutableIntStateOf(0) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val pitches = Scales[index].intervals.map { (root + it) % 12 }.toSet()
    Column {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            Choice(PitchNames[root], PitchNames) { root = it }
            Spacer(Modifier.width(8.dp))
            Choice(Scales[index].name, Scales.map { it.name }) { index = it }
        }
        Text(pitches.joinToString(" · ") { PitchNames[it] }, Modifier.padding(bottom = 6.dp),
            color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
        PlayPanel(tuning, left, ready, pitches, instrument)
    }
}

@Composable
private fun ChordPanel(tuning: Tuning, model: GuitarModel, ready: Boolean, instrument: Instrument, left: Boolean) {
    val database = PlayerDatabase.get(LocalContext.current)
    val scope = rememberCoroutineScope()
    var favorites by remember { mutableStateOf(emptySet<Pair<Int, Int>>()) }
    var favoriteOnly by rememberSaveable { mutableStateOf(false) }
    fun refreshFavorites(): Set<Pair<Int, Int>> = database.player().favorites().map { it.root to it.quality }.toSet()
    LaunchedEffect(database) { favorites = withContext(Dispatchers.IO) { refreshFavorites() } }
    var search by rememberSaveable { mutableStateOf("") }
    val label = "${PitchNames[model.chordRoot]} ${ChordTypes[model.chordType].name}"
    val options = remember(search, favoriteOnly, favorites) {
        PitchNames.indices.flatMap { root ->
            ChordTypes.indices.map { type -> Triple(root, type, "${PitchNames[root]} ${ChordTypes[type].name}") }
        }.filter { it.third.contains(search.trim(), ignoreCase = true) &&
                (!favoriteOnly || (it.first to it.second) in favorites) }
    }
    val root = model.chordRoot
    val type = ChordTypes[model.chordType]
    var shapes by remember(tuning, root, type) { mutableStateOf<List<Voicing>?>(null) }
    LaunchedEffect(tuning, root, type) {
        shapes = withContext(Dispatchers.Default) {
            voicings(if (instrument == Instrument.TWELVE) Standard else tuning, root, type, instrument.frets)
        }
    }
    val filters: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(search, { search = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.search_chords)) }, singleLine = true)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(favoriteOnly, { favoriteOnly = !favoriteOnly }, label = { Text(stringResource(R.string.favorites)) })
                val favorite = (root to model.chordType) in favorites
                TextButton(onClick = {
                    val quality = model.chordType
                    scope.launch {
                        favorites = withContext(Dispatchers.IO) {
                            if (favorite) database.player().removeFavorite(root, quality)
                            else database.player().addFavorite(PlayerDatabase.Favorite(root, quality))
                            refreshFavorites()
                        }
                    }
                }) { Text(stringResource(if (favorite) R.string.remove_favorite else R.string.add_favorite)) }
            }
            if (options.isNotEmpty()) {
                Choice(label, options.map { it.third }) {
                    val (root, type) = options[it]
                    model.chordRoot = root
                    model.chordType = type
                    model.shapeIndex = 0
                }
            } else Text(stringResource(R.string.no_chords))
        }
    }
    val diagram: @Composable () -> Unit = {
        val results = shapes
        if (results == null) {
            CircularProgressIndicator()
        } else if (results.isEmpty()) {
            Text(stringResource(R.string.no_shapes))
        } else {
            val index = model.shapeIndex.coerceIn(results.indices)
            val shape = results[index]
            val frets = if (instrument == Instrument.TWELVE) shape.frets.flatMap { listOf(it, it) } else shape.frets
            StudioCard {
                Text(label, style = MaterialTheme.typography.headlineSmall)
                ChordDiagram(shape, left)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    shape.frets.forEachIndexed { string, fret ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(pitchLabel((if (instrument == Instrument.TWELVE) Standard else tuning).notes[string]))
                            Text(when {
                                fret < 0 -> stringResource(R.string.muted)
                                fret == 0 -> "0"
                                else -> stringResource(R.string.fretted, fret, shape.fingers[string])
                            }, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton({ model.shapeIndex = index - 1 }, enabled = index > 0) { Text(stringResource(R.string.previous)) }
                    Text(stringResource(R.string.shape_index, index + 1, results.size))
                    TextButton({ model.shapeIndex = index + 1 }, enabled = index < results.lastIndex) { Text(stringResource(R.string.next)) }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = ready, onClick = {
                        frets.forEachIndexed { string, fret ->
                            if (fret >= 0) GuitarNotes.pluck(string, tuning.notes[string] + fret, 0.75f)
                        }
                    }) { Text(stringResource(R.string.play_chord)) }
                    OutlinedButton(onClick = {
                        model.selectedShape = frets
                        model.playMode = 2
                        model.screen = 0
                    }) { Text(stringResource(R.string.use_chord)) }
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 520.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.weight(0.82f)) { filters() }
                    Box(Modifier.weight(1.18f)) { diagram() }
                }
            } else {
                filters()
                diagram()
            }
        }
    }
}

@Composable
private fun ChordDiagram(shape: Voicing, left: Boolean) {
    val first = shape.frets.filter { it > 0 }.minOrNull() ?: 1
    Text(stringResource(R.string.first_fret, first))
    Canvas(Modifier.width(226.dp).height(122.dp).padding(horizontal = 12.dp, vertical = 6.dp)) {
        val width = size.width / (shape.frets.size - 1)
        val height = size.height / 4
        for (row in 0..4) {
            val y = row * height
            drawLine(Color(0xFF9F8B78), Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
        }
        shape.frets.forEachIndexed { index, fret ->
            val x = (if (left) shape.frets.lastIndex - index else index) * width
            drawLine(Color(0xFFDBCCAE), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
            if (fret > 0) drawCircle(Color(0xFFFFC46B), 6.dp.toPx(), Offset(x, (fret - first + 0.5f) * height))
        }
    }
}
