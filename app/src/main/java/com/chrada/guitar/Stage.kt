package com.chrada.guitar

import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Persistent playing options shown in the stage's options dialog. */
internal class PlayOptions(private val preferences: SharedPreferences) {
    var capo by mutableIntStateOf(preferences.getInt("capo", 0).coerceIn(0, 12))
        private set
    var noteNames by mutableStateOf(preferences.getBoolean("note_names", false))
        private set
    var letRing by mutableStateOf(preferences.getBoolean("let_ring", true))
        private set
    var haptics by mutableStateOf(preferences.getBoolean("haptics", true))
        private set
    var noteButtons by mutableStateOf(preferences.getBoolean("note_buttons", false))
        private set
    var chords by mutableStateOf(decodeChords(preferences.getString("chord_set", null)))
        private set
    /** Number of fret cells shown on the stage; the instrument's own fret count caps it when drawn. */
    var zoom by mutableIntStateOf(preferences.getInt("zoom", 7).coerceIn(MinZoom, MaxZoom))
        private set
    val language: String get() = preferences.getString("language", "") ?: ""

    fun changeCapo(value: Int) { capo = value.coerceIn(0, 12); preferences.edit().putInt("capo", capo).apply() }
    fun changeNoteNames(value: Boolean) { noteNames = value; preferences.edit().putBoolean("note_names", value).apply() }
    fun changeLetRing(value: Boolean) { letRing = value; preferences.edit().putBoolean("let_ring", value).apply() }
    fun changeHaptics(value: Boolean) { haptics = value; preferences.edit().putBoolean("haptics", value).apply() }
    fun changeNoteButtons(value: Boolean) { noteButtons = value; preferences.edit().putBoolean("note_buttons", value).apply() }
    fun changeZoom(value: Int) { zoom = value.coerceIn(MinZoom, MaxZoom); preferences.edit().putInt("zoom", zoom).apply() }
    fun changeLanguage(tag: String) { preferences.edit().putString("language", tag).commit() }
    fun addChord(chord: Pair<Int, Int>) { if (chord !in chords) saveChords(chords + chord) }
    fun removeChord(chord: Pair<Int, Int>) { saveChords(chords - chord) }

    private fun saveChords(value: List<Pair<Int, Int>>) {
        chords = value
        preferences.edit().putString("chord_set", encodeChords(value)).apply()
    }
}

internal const val MinZoom = 4
/** Fret cells of the longest neck (open string plus 24 frets). */
internal const val MaxZoom = 25

/** −/+ buttons around a button that shows the visible fret count and opens the zoom slider dialog. */
@Composable
internal fun ZoomControls(visible: Int, limit: Int, change: (Int) -> Unit) {
    var dialog by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton({ change(visible + 1) }, enabled = visible < limit) {
            Icon(StudioIcons.Minus, stringResource(R.string.zoom_out))
        }
        TextButton({ dialog = true }, Modifier.testTag("zoom"), contentPadding = PaddingValues(horizontal = 6.dp)) {
            Icon(StudioIcons.Zoom, stringResource(R.string.zoom_title), Modifier.size(20.dp))
            Spacer(Modifier.width(3.dp))
            Text(if (visible >= limit) "∞" else visible.toString(), fontWeight = FontWeight.Bold)
        }
        IconButton({ change(visible - 1) }, enabled = visible > MinZoom) {
            Icon(StudioIcons.Plus, stringResource(R.string.zoom_in))
        }
    }
    if (dialog) ZoomDialog(visible, limit, change) { dialog = false }
}

/** "Choose zoom level": a slider from four frets up to the whole neck. */
@Composable
internal fun ZoomDialog(visible: Int, limit: Int, change: (Int) -> Unit, close: () -> Unit) {
    var value by remember { mutableFloatStateOf(visible.coerceIn(MinZoom, limit).toFloat()) }
    val frets = value.roundToInt()
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.zoom_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (frets >= limit) stringResource(R.string.whole_neck) else stringResource(R.string.visible_frets, frets),
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                )
                Slider(value, { value = it }, Modifier.testTag("zoom-slider"),
                    valueRange = MinZoom.toFloat()..limit.toFloat(), steps = (limit - MinZoom - 1).coerceAtLeast(0))
                Row(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.zoom_close), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.whole_neck), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = { TextButton({ change(frets); close() }, Modifier.testTag("zoom-ok")) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(close) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The default chord panel: the open-position chords most songs start with. */
internal val DefaultChordSet = listOf(7 to 0, 0 to 0, 2 to 0, 4 to 1, 9 to 1, 5 to 0, 4 to 0, 9 to 0, 2 to 1, 7 to 2)

internal fun encodeChords(chords: List<Pair<Int, Int>>) = chords.joinToString(",") { "${it.first}:${it.second}" }

internal fun decodeChords(text: String?): List<Pair<Int, Int>> {
    if (text == null) return DefaultChordSet
    return text.split(',').mapNotNull { item ->
        val parts = item.split(':')
        val root = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
        val type = parts.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
        if (root in PitchNames.indices && type in ChordTypes.indices) root to type else null
    }.distinct()
}

/** Compact chord symbol such as "G", "Em", "C7" or "Dm7♭5". */
internal fun chordSymbol(root: Int, type: Int): String = PitchNames[root] + when (ChordTypes[type].name) {
    "Major" -> ""
    "Minor" -> "m"
    "Dim" -> "dim"
    "Aug" -> "aug"
    "Sus2" -> "sus2"
    "Sus4" -> "sus4"
    "Add9" -> "add9"
    "Dim7" -> "dim7"
    "Maj7" -> "maj7"
    else -> ChordTypes[type].name
}

internal fun chordName(root: Int, type: Int) = "${PitchNames[root]} ${ChordTypes[type].name}"

/** Full-screen playing surface: toolbar, neck overview, optional chord column and the fretboard. */
@Composable
internal fun StageScreen(
    model: GuitarModel, tuning: Tuning, instrument: Instrument, instrumentTitle: String, left: Boolean,
    audioReady: Boolean, options: PlayOptions, backing: BackingPlayer,
    openMenu: () -> Unit, openSetup: () -> Unit, openOptions: () -> Unit, navigate: (Int) -> Unit,
) {
    val context = LocalContext.current
    val playTuning = remember(tuning, options.capo) { Tuning(tuning.name, tuning.notes.map { it + options.capo }) }
    var first by remember { mutableIntStateOf(0) }
    var technique by remember { mutableIntStateOf(0) }
    val fretLimit = instrument.frets + 1
    val visible = options.zoom.coerceIn(MinZoom, fretLimit)
    val start = first.coerceIn(0, fretLimit - visible)
    val chordMode = model.playMode == 2
    val chord = model.selectedShape.takeIf { chordMode }
    LaunchedEffect(chord) {
        if (chord != null) {
            val fretted = chord.filter { it > 0 }
            val high = fretted.maxOrNull() ?: 0
            if (high >= start + visible || (fretted.minOrNull() ?: 0) < start) {
                first = (if (high < visible) 0 else (fretted.minOrNull() ?: 0) - 1).coerceIn(0, fretLimit - visible)
            }
        }
    }
    val modes = listOf(R.string.free_play, R.string.solo_mode, R.string.chord_mode).map { stringResource(it) }
    val techniques = listOf(R.string.pick, R.string.palm_mute, R.string.slide,
        R.string.legato, R.string.bend, R.string.vibrato).map { stringResource(it) }
    val savedMessage = stringResource(R.string.record_saved)
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B0D0C), Color(0xFF1A1E1B))))
    ) {
        val wide = maxWidth > maxHeight
        val roomy = maxWidth >= 760.dp
        val view = LocalView.current
        DisposableEffect(wide) {
            var context = view.context
            while (context !is android.app.Activity && context is android.content.ContextWrapper) context = context.baseContext
            val controller = (context as? android.app.Activity)?.let { WindowCompat.getInsetsController(it.window, view) }
            if (wide && controller != null) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
            onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolButton(StudioIcons.Menu, stringResource(R.string.menu), onClick = openMenu)
                ToolButton(StudioIcons.Guitar, stringResource(R.string.instrument_title), Color(0xFFE0614B),
                    Modifier.testTag("setup"), openSetup)
                ToolButton(StudioIcons.Chords, stringResource(R.string.chords), Color(0xFF7DD69A)) { navigate(SCREEN_CHORDS) }
                ToolButton(StudioIcons.Backing, stringResource(R.string.backing), Color(0xFF6FA8FF)) { navigate(SCREEN_BACKING) }
                if (backing.current != null) {
                    ToolButton(StudioIcons.Stop, stringResource(R.string.stop_backing), Color(0xFF6FA8FF), onClick = backing::stop)
                }
                RecordButton(audioReady) {
                    if (GuitarNotes.recording) {
                        GuitarNotes.stop()
                        if (GuitarNotes.take != null) Toast.makeText(context, savedMessage, Toast.LENGTH_LONG).show()
                    } else GuitarNotes.start()
                }
                ToolButton(StudioIcons.Tune, stringResource(R.string.effects), Color(0xFFFFC780)) { navigate(SCREEN_EFFECTS) }
                if (wide && roomy) {
                    val capo = if (options.capo > 0) " · " + stringResource(R.string.capo_short, options.capo) else ""
                    Text("$instrumentTitle · ${tuning.name}$capo", Modifier.weight(1f).padding(horizontal = 8.dp),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Segments(modes, model.playMode, Modifier.width(270.dp)) { model.playMode = it }
                } else if (wide) {
                    Spacer(Modifier.weight(1f))
                    Segments(modes, model.playMode, Modifier.width(236.dp)) { model.playMode = it }
                } else Spacer(Modifier.weight(1f))
                ToolButton(StudioIcons.Settings, stringResource(R.string.options), onClick = openOptions)
            }
            if (!wide) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Segments(modes, model.playMode, Modifier.weight(1f)) { model.playMode = it }
                    Choice(techniques[technique], techniques) { technique = it }
                }
            }
            Row(
                Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (wide) Choice(techniques[technique], techniques) { technique = it }
                NeckOverview(instrument.frets, start, visible, left, Modifier.weight(1f).fillMaxHeight().padding(vertical = 6.dp)) {
                    first = it.coerceIn(0, fretLimit - visible)
                }
                ZoomControls(visible, fretLimit) {
                    val zoom = it.coerceIn(MinZoom, fretLimit)
                    options.changeZoom(zoom)
                    first = first.coerceIn(0, fretLimit - zoom)
                }
            }
            Row(Modifier.weight(1f).fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 6.dp)) {
                if (chordMode) {
                    ChordColumn(model, tuning, instrument, options, Modifier.width(if (wide) 92.dp else 78.dp).fillMaxHeight())
                    Spacer(Modifier.width(6.dp))
                }
                Fretboard(playTuning, left, start, visible, audioReady, emptySet(), color = Color(instrument.color),
                    solo = model.playMode == 1, chord = chord, technique = technique, height = null,
                    instrument = instrument, realistic = true, noteNames = options.noteNames,
                    letRing = options.letRing, haptics = options.haptics, capo = options.capo,
                    modifier = Modifier.weight(1f).fillMaxHeight())
            }
            if (options.noteButtons) NoteButtons(playTuning, start, visible, chord, technique, audioReady)
        }
    }
}

@Composable
private fun ToolButton(
    icon: ImageVector, label: String, tint: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    IconButton(onClick, modifier) { Icon(icon, label, tint = tint, modifier = Modifier.size(28.dp)) }
}

@Composable
private fun RecordButton(audioReady: Boolean, onClick: () -> Unit) {
    val recording = GuitarNotes.recording
    val pulse by rememberInfiniteTransition(label = "record").animateFloat(
        initialValue = 1f, targetValue = if (recording) 0.35f else 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "pulse",
    )
    IconButton(onClick, enabled = audioReady || recording) {
        Icon(
            if (recording) StudioIcons.Stop else StudioIcons.Record,
            stringResource(if (recording) R.string.stop_recording else R.string.record),
            tint = Color(0xFFE5393A).copy(alpha = if (recording) pulse else if (audioReady) 1f else 0.4f),
            modifier = Modifier.size(28.dp),
        )
    }
}

/** Miniature neck with the visible window highlighted; tap or drag to move along the neck. */
@Composable
private fun NeckOverview(frets: Int, first: Int, visible: Int, left: Boolean, modifier: Modifier, move: (Int) -> Unit) {
    val moveLatest by rememberUpdatedState(move)
    val visibleLatest by rememberUpdatedState(visible)
    val cells = frets + 1
    val description = stringResource(R.string.neck_position, first, first + visible - 1)
    Canvas(
        modifier
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(first.toFloat(), 0f..(cells - visible).toFloat(), (cells - visible - 1).coerceAtLeast(0))
                setProgress { value -> moveLatest(value.roundToInt()); true }
            }
            .pointerInput(cells, left) {
                fun at(x: Float) {
                    val column = (x / size.width * cells).coerceIn(0f, cells - 0.001f)
                    val fret = if (left) cells - 1 - column else column
                    moveLatest((fret - visibleLatest / 2f).roundToInt())
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    at(down.position.x)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        at(change.position.x)
                        change.consume()
                    }
                }
            }
    ) {
        val cell = size.width / cells
        val corner = CornerRadius(8.dp.toPx())
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFF4EEE2), Color(0xFFCFC6B6))), cornerRadius = corner)
        for (index in 1 until cells) {
            val x = index * cell
            drawLine(Color(0xFF8E8676), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
        }
        for (fret in 0 until cells) {
            val column = if (left) cells - 1 - fret else fret
            val x = (column + .5f) * cell
            if (fret in InlayFrets) {
                val radius = minOf(cell, size.height) * 0.13f
                if (fret % 12 == 0) {
                    drawCircle(Color(0xFF3B3833), radius, Offset(x, size.height * .32f))
                    drawCircle(Color(0xFF3B3833), radius, Offset(x, size.height * .68f))
                } else drawCircle(Color(0xFF3B3833), radius, Offset(x, size.height / 2))
            }
        }
        val windowStart = (if (left) cells - first - visible else first) * cell
        drawRoundRect(Color(0x55E5393A), Offset(windowStart, 0f), Size(visible * cell, size.height), corner)
        drawRoundRect(Color(0xFFE5393A), Offset(windowStart, 0f), Size(visible * cell, size.height), corner,
            style = Stroke(2.5f.dp.toPx()))
    }
}

internal val InlayFrets = setOf(3, 5, 7, 9, 12, 15, 17, 19, 21, 24)

/** Vertical list of the player's chords. Tap to select, long-press to remove, + to add. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChordColumn(model: GuitarModel, tuning: Tuning, instrument: Instrument, options: PlayOptions, modifier: Modifier) {
    val chordTuning = if (instrument == Instrument.TWELVE) Standard else tuning
    val shapes by produceState(emptyMap<Pair<Int, Int>, List<Int>?>(), options.chords, chordTuning, instrument) {
        value = withContext(Dispatchers.Default) {
            options.chords.associateWith { (root, type) ->
                preferredVoicing(chordTuning, root, ChordTypes[type], instrument.frets)?.frets?.let { frets ->
                    if (instrument == Instrument.TWELVE) frets.flatMap { listOf(it, it) } else frets
                }
            }
        }
    }
    fun select(chord: Pair<Int, Int>) {
        val frets = shapes[chord] ?: return
        model.selectedShape = frets
        model.selectedLabel = chordName(chord.first, chord.second)
    }
    LaunchedEffect(shapes) {
        if (shapes.isEmpty()) return@LaunchedEffect
        val current = options.chords.firstOrNull { chordName(it.first, it.second) == model.selectedLabel }
        val expected = chordTuning.notes.size * (if (instrument == Instrument.TWELVE) 2 else 1)
        when {
            current != null && shapes[current] != null -> select(current)
            model.selectedShape == null || model.selectedShape?.size != expected ->
                options.chords.firstOrNull { shapes[it] != null }?.let(::select)
        }
    }
    var adding by remember { mutableStateOf(false) }
    if (adding) AddChordDialog(close = { adding = false }) { options.addChord(it) }
    val inPanel = options.chords.any { chordName(it.first, it.second) == model.selectedLabel }
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!inPanel && model.selectedShape != null && model.selectedLabel.isNotEmpty()) {
            item { ChordKey(model.selectedLabel, true, enabled = true, onClick = {}, onLongClick = null) }
        }
        items(options.chords, key = { "${it.first}:${it.second}" }) { chord ->
            val name = chordName(chord.first, chord.second)
            val removeLabel = stringResource(R.string.remove_chord, name)
            ChordKey(chordSymbol(chord.first, chord.second), name == model.selectedLabel, shapes[chord] != null,
                onClick = { select(chord) }, onLongClick = { options.removeChord(chord) }, removeLabel = removeLabel,
                description = name)
        }
        item {
            OutlinedButton({ adding = true }, Modifier.fillMaxWidth().height(48.dp), contentPadding = PaddingValues(0.dp)) {
                Icon(StudioIcons.Plus, stringResource(R.string.add_chord))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChordKey(
    label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit, onLongClick: (() -> Unit)?,
    removeLabel: String = "", description: String = label,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) Brush.verticalGradient(listOf(Color(0xFFFFD79A), Color(0xFFE79B3F)))
                else Brush.verticalGradient(listOf(Color(0xFF3A403B), Color(0xFF252A26)))
            )
            .combinedClickable(enabled = enabled, role = Role.Button, onLongClickLabel = removeLabel.ifEmpty { null },
                onClick = onClick, onLongClick = onLongClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1,
            color = if (selected) Color(0xFF3A2200) else if (enabled) colors.onSurface else colors.outline)
    }
}

@Composable
private fun AddChordDialog(close: () -> Unit, add: (Pair<Int, Int>) -> Unit) {
    var root by remember { mutableIntStateOf(0) }
    var type by remember { mutableIntStateOf(0) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.add_chord)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(chordName(root, type), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.chord_root), style = MaterialTheme.typography.labelLarge)
                ChipRow(PitchNames, root) { root = it }
                Text(stringResource(R.string.chord_type), style = MaterialTheme.typography.labelLarge)
                ChipRow(ChordTypes.map { it.name }, type) { type = it }
                Text(stringResource(R.string.remove_chord_hint), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton({ add(root to type); close() }) { Text(stringResource(R.string.add)) } },
        dismissButton = { TextButton(close) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun NoteButtons(tuning: Tuning, start: Int, visible: Int, chord: List<Int>?, technique: Int, audioReady: Boolean) {
    Column(Modifier.fillMaxWidth().heightIn(max = 150.dp).verticalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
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

/** Capo, display, feel and language options for the playing surface. */
@Composable
internal fun OptionsDialog(options: PlayOptions, left: Boolean, changeLeft: (Boolean) -> Unit, changeLanguage: (String) -> Unit, close: () -> Unit) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.options)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.capo, options.capo), Modifier.weight(1f))
                    IconButton({ options.changeCapo(options.capo - 1) }, enabled = options.capo > 0) {
                        Icon(StudioIcons.Minus, stringResource(R.string.capo_down))
                    }
                    IconButton({ options.changeCapo(options.capo + 1) }, enabled = options.capo < 12) {
                        Icon(StudioIcons.Plus, stringResource(R.string.capo_up))
                    }
                }
                OptionSwitch(R.string.note_names, options.noteNames, options::changeNoteNames)
                OptionSwitch(R.string.let_ring, options.letRing, options::changeLetRing)
                OptionSwitch(R.string.haptics, options.haptics, options::changeHaptics)
                OptionSwitch(R.string.left_handed, left, changeLeft)
                OptionSwitch(R.string.note_buttons, options.noteButtons, options::changeNoteButtons)
                Text(stringResource(R.string.language), style = MaterialTheme.typography.labelLarge)
                val tags = listOf("", "en", "pl")
                Segments(listOf(stringResource(R.string.language_system), "English", "Polski"),
                    tags.indexOf(options.language).coerceAtLeast(0)) { changeLanguage(tags[it]) }
            }
        },
        confirmButton = { TextButton(close) { Text(stringResource(R.string.done)) } },
    )
}

@Composable
private fun OptionSwitch(title: Int, value: Boolean, change: (Boolean) -> Unit) {
    val label = stringResource(title)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(value, change, Modifier.semantics { contentDescription = label })
    }
}
