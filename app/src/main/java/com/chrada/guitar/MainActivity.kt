package com.chrada.guitar

import android.os.Bundle
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.Dp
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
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

    override fun attachBaseContext(base: Context) {
        val tag = base.getSharedPreferences("guitar", Context.MODE_PRIVATE).getString("language", "").orEmpty()
        if (tag.isEmpty()) {
            super.attachBaseContext(base)
        } else {
            val configuration = android.content.res.Configuration(base.resources.configuration)
            configuration.setLocale(java.util.Locale.forLanguageTag(tag))
            super.attachBaseContext(base.createConfigurationContext(configuration))
        }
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
        val options = PlayOptions(preferences)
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
                GuitarApp(active, loadFailed, initialInstrument, initialTuning, initialLeft, options,
                    changeLanguage = { options.changeLanguage(it); recreate() }) { instrument, tuning, left ->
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
    var screen by mutableIntStateOf(SCREEN_PLAY)
    var chordRoot by mutableIntStateOf(0)
    var chordType by mutableIntStateOf(0)
    var shapeIndex by mutableIntStateOf(0)
    var playMode by mutableIntStateOf(0)
    var selectedShape by mutableStateOf<List<Int>?>(null)
    var selectedLabel by mutableStateOf("")
}

internal const val SCREEN_PLAY = 0
internal const val SCREEN_CHORDS = 1
internal const val SCREEN_SCALES = 2
internal const val SCREEN_TOOLS = 3
internal const val SCREEN_EFFECTS = 4
internal const val SCREEN_LEARN = 5
internal const val SCREEN_BACKING = 6
internal const val SCREEN_MORE = 7
private val MoreScreens = setOf(SCREEN_SCALES, SCREEN_TOOLS, SCREEN_EFFECTS)

private class Destination(val screen: Int, @StringRes val title: Int, val icon: ImageVector)

private val DrawerEntries = listOf(
    Destination(SCREEN_PLAY, R.string.play, StudioIcons.Play),
    Destination(SCREEN_CHORDS, R.string.chords, StudioIcons.Chords),
    Destination(SCREEN_SCALES, R.string.scales, StudioIcons.Scales),
    Destination(SCREEN_LEARN, R.string.learn, StudioIcons.Learn),
    Destination(SCREEN_BACKING, R.string.backing, StudioIcons.Backing),
    Destination(SCREEN_EFFECTS, R.string.effects, StudioIcons.Tune),
    Destination(SCREEN_TOOLS, R.string.tools, StudioIcons.Tools),
    Destination(-1, R.string.options, StudioIcons.Settings),
)

private val Destinations = listOf(
    Destination(SCREEN_PLAY, R.string.play, StudioIcons.Play),
    Destination(SCREEN_CHORDS, R.string.chords, StudioIcons.Chords),
    Destination(SCREEN_LEARN, R.string.learn, StudioIcons.Learn),
    Destination(SCREEN_BACKING, R.string.backing, StudioIcons.Backing),
    Destination(SCREEN_MORE, R.string.more, StudioIcons.More),
)

@Composable
private fun GuitarApp(
    audioReady: Boolean, audioFailed: Boolean, initialInstrument: Int, initialTuning: Int,
    initialLeft: Boolean, options: PlayOptions, changeLanguage: (String) -> Unit, save: (Int, Int, Boolean) -> Unit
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
    val configuration = LocalConfiguration.current
    val polish = configuration.locales[0].language == "pl"
    val metronome = remember { MetronomeState() }
    RunMetronome(metronome, audioReady)
    val backing = remember(assets) { BackingPlayer(assets) }
    DisposableEffect(backing) { onDispose(backing::stop) }
    LaunchedEffect(audioReady) { if (!audioReady) backing.stop() }

    BackHandler(enabled = model.screen != SCREEN_PLAY) {
        model.screen = if (model.screen in MoreScreens) SCREEN_MORE else SCREEN_PLAY
    }
    var setup by rememberSaveable { mutableStateOf(false) }
    val titles = Instrument.entries.map { stringResource(it.title) }
    if (setup) {
        AlertDialog(
            onDismissRequest = { setup = false },
            title = { Text(stringResource(R.string.instrument_title)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(stringResource(R.string.instrument), style = MaterialTheme.typography.labelLarge)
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
                    Text(stringResource(R.string.tuning), style = MaterialTheme.typography.labelLarge)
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

    var showOptions by rememberSaveable { mutableStateOf(false) }
    if (showOptions) {
        OptionsDialog(options, left, { left = it; save(instrumentIndex, tuningIndex, left) }, changeLanguage) { showOptions = false }
    }
    if (model.screen == SCREEN_PLAY) {
        val drawerState = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        BackHandler(drawerState.isOpen) { scope.launch { drawerState.close() } }
        ModalNavigationDrawer(drawerState = drawerState, drawerContent = {
            ModalDrawerSheet(Modifier.width(290.dp)) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
                    Text(stringResource(R.string.app_name), Modifier.padding(12.dp),
                        style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    DrawerEntries.forEach { entry ->
                        NavigationDrawerItem(
                            label = { Text(stringResource(entry.title)) },
                            icon = { Icon(entry.icon, null) },
                            selected = entry.screen == model.screen,
                            onClick = {
                                scope.launch { drawerState.close() }
                                if (entry.screen < 0) showOptions = true else model.screen = entry.screen
                            },
                            modifier = Modifier.testTag("nav-${entry.screen}"),
                        )
                    }
                }
            }
        }) {
            StageScreen(model, tuning, instrument, titles[instrumentIndex], left, audioReady, options, backing,
                openMenu = { scope.launch { drawerState.open() } }, openSetup = { setup = true },
                openOptions = { showOptions = true }, navigate = { model.screen = it })
        }
        return
    }
    val sidebar = configuration.screenWidthDp >= 500 && configuration.screenWidthDp > configuration.screenHeightDp
    val selected = if (model.screen in MoreScreens) SCREEN_MORE else model.screen
    val screenTitle = when (model.screen) {
        SCREEN_CHORDS -> R.string.chords
        SCREEN_SCALES -> R.string.scales
        SCREEN_TOOLS -> R.string.tools
        SCREEN_EFFECTS -> R.string.effects
        SCREEN_LEARN -> R.string.learn
        SCREEN_BACKING -> R.string.backing
        SCREEN_MORE -> R.string.more
        else -> R.string.play
    }
    Scaffold(
        bottomBar = {
            if (!sidebar) NavigationBar {
                Destinations.forEach { destination ->
                    NavigationBarItem(
                        selected = selected == destination.screen,
                        onClick = { model.screen = destination.screen },
                        icon = { Icon(destination.icon, null) },
                        label = { Text(stringResource(destination.title), maxLines = 1) },
                        modifier = Modifier.testTag("nav-${destination.screen}"),
                    )
                }
            }
        },
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding)) {
            if (sidebar) NavigationRail(windowInsets = WindowInsets(0)) {
                Spacer(Modifier.weight(1f))
                Destinations.forEach { destination ->
                    NavigationRailItem(
                        selected = selected == destination.screen,
                        onClick = { model.screen = destination.screen },
                        icon = { Icon(destination.icon, null) },
                        label = { Text(stringResource(destination.title), maxLines = 1) },
                        modifier = Modifier.testTag("nav-${destination.screen}"),
                    )
                }
                Spacer(Modifier.weight(1f))
            }
            Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = if (sidebar) 12.dp else 14.dp)) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (model.screen in MoreScreens) {
                        IconButton({ model.screen = SCREEN_MORE }) { Icon(StudioIcons.Back, stringResource(R.string.back)) }
                    }
                    Text(stringResource(screenTitle), Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    if (model.screen <= SCREEN_SCALES) {
                        AssistChip(
                            onClick = { setup = true },
                            label = {
                                Text("${titles[instrumentIndex]} · ${tuning.name}", maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                            },
                            leadingIcon = { Icon(StudioIcons.Tune, null, Modifier.size(18.dp)) },
                            modifier = Modifier.widthIn(max = 280.dp).testTag("setup"),
                        )
                    }
                    }
                }
                if (audioFailed) Text(stringResource(R.string.audio_error), color = MaterialTheme.colorScheme.error)
                val playing = backing.current
                if (playing != null && model.screen != SCREEN_BACKING) {
                    Surface(
                        onClick = { model.screen = SCREEN_BACKING },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(StudioIcons.Backing, null, Modifier.size(18.dp))
                            Text(playing.label(polish), Modifier.weight(1f).padding(horizontal = 8.dp),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(backing::stop) { Icon(StudioIcons.Stop, stringResource(R.string.stop)) }
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    screenState.SaveableStateProvider(model.screen) {
                        when (model.screen) {
                            SCREEN_PLAY -> PlayScreen(model, tuning, left, audioReady, instrument)
                            SCREEN_CHORDS -> ChordPanel(tuning, model, audioReady, instrument, left)
                            SCREEN_SCALES -> ScalePanel(tuning, left, audioReady, instrument)
                            SCREEN_TOOLS -> ToolsPanel(audioReady, metronome)
                            SCREEN_EFFECTS -> EffectsPanel()
                            SCREEN_LEARN -> LessonPanel(audioReady, left)
                            SCREEN_BACKING -> BackingPanel(audioReady, backing)
                            else -> MorePanel(open = { model.screen = it }, setup = { setup = true }, options = { showOptions = true })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MorePanel(open: (Int) -> Unit, setup: () -> Unit, options: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MoreEntry(R.string.scales, R.string.scales_hint) { open(SCREEN_SCALES) }
        MoreEntry(R.string.effects, R.string.effects_hint) { open(SCREEN_EFFECTS) }
        MoreEntry(R.string.tools, R.string.tools_hint) { open(SCREEN_TOOLS) }
        MoreEntry(R.string.instrument_title, R.string.setup_hint, setup)
        MoreEntry(R.string.options, R.string.options_hint, options)
    }
}

@Composable
private fun MoreEntry(@StringRes title: Int, @StringRes hint: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(hint), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(StudioIcons.ChevronRight, null)
        }
    }
}

@Composable
private fun PlayPanel(
    tuning: Tuning, left: Boolean, audioReady: Boolean, scale: Set<Int> = emptySet(),
    instrument: Instrument = Instrument.STEEL, solo: Boolean = false, chord: List<Int>? = null,
    header: @Composable (compact: Boolean) -> Unit = {},
) {
    var first by rememberSaveable { mutableIntStateOf(0) }
    var visible by rememberSaveable { mutableIntStateOf(6) }
    var showNotes by rememberSaveable { mutableStateOf(false) }
    var technique by rememberSaveable { mutableIntStateOf(0) }
    val fretLimit = instrument.frets + 1
    val start = first.coerceIn(0, fretLimit - visible)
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
    val techniques = listOf(R.string.pick, R.string.palm_mute, R.string.slide,
        R.string.legato, R.string.bend, R.string.vibrato).map { stringResource(it) }
    val zoom: @Composable () -> Unit = {
        Row {
            IconButton({
                visible = (visible + 1).coerceAtMost(12)
                first = first.coerceAtMost(fretLimit - visible)
            }, enabled = visible < 12) { Icon(StudioIcons.Minus, stringResource(R.string.zoom_out)) }
            IconButton({ visible = (visible - 1).coerceAtLeast(4) }, enabled = visible > 4) {
                Icon(StudioIcons.Plus, stringResource(R.string.zoom_in))
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 420.dp
        val reserved = if (compact) 108.dp else 210.dp
        val boardHeight = (maxHeight - reserved).coerceIn(150.dp, (tuning.notes.size * 46).coerceAtLeast(220).dp)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
        ) {
            if (compact) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { header(true) }
                    Choice(techniques[technique], techniques) { technique = it }
                    zoom()
                }
            } else {
                header(false)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChipRow(techniques, technique, Modifier.weight(1f)) { technique = it }
                    zoom()
                }
            }
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val lower: @Composable () -> Unit = {
                        SideArrow(if (left) StudioIcons.ChevronRight else StudioIcons.ChevronLeft,
                            stringResource(R.string.move_lower), start > 0, boardHeight) {
                            first = (start - 1).coerceAtLeast(0)
                        }
                    }
                    val higher: @Composable () -> Unit = {
                        SideArrow(if (left) StudioIcons.ChevronLeft else StudioIcons.ChevronRight,
                            stringResource(R.string.move_higher), start < fretLimit - visible, boardHeight) {
                            first = (start + 1).coerceAtMost(fretLimit - visible)
                        }
                    }
                    if (left) higher() else lower()
                    Column(Modifier.weight(1f)) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            val labels = (start until start + visible).let { if (left) it.reversed() else it.toList() }
                            labels.forEach { fret ->
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    Text(fret.toString(), style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Fretboard(tuning, left, start, visible, audioReady, scale, color = Color(instrument.color),
                            solo = solo, chord = chord, technique = technique, height = boardHeight)
                        Spacer(Modifier.height(6.dp))
                    }
                    if (left) lower() else higher()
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
}

@Composable
private fun SideArrow(icon: ImageVector, label: String, enabled: Boolean, height: Dp, onClick: () -> Unit) {
    Box(
        Modifier.width(40.dp).height(height + 30.dp).clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(30.dp), tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.3f))
    }
}

@Composable
private fun ScalePanel(tuning: Tuning, left: Boolean, ready: Boolean, instrument: Instrument) {
    var root by rememberSaveable { mutableIntStateOf(0) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val pitches = Scales[index].intervals.map { (root + it) % 12 }.toSet()
    PlayPanel(tuning, left, ready, pitches, instrument) { compact ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Choice(PitchNames[root], PitchNames) { root = it }
                Choice(Scales[index].name, Scales.map { it.name }) { index = it }
                if (compact) Text(pitches.joinToString(" ") { PitchNames[it] }, color = MaterialTheme.colorScheme.primary)
            }
            if (!compact) {
                Text(Scales[index].intervals.map { PitchNames[(root + it) % 12] }.joinToString(" · "),
                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChordPanel(tuning: Tuning, model: GuitarModel, ready: Boolean, instrument: Instrument, left: Boolean) {
    val database = PlayerDatabase.get(LocalContext.current)
    val scope = rememberCoroutineScope()
    var favorites by remember { mutableStateOf(emptyList<Pair<Int, Int>>()) }
    fun refreshFavorites(): List<Pair<Int, Int>> = database.player().favorites().map { it.root to it.quality }.distinct()
    LaunchedEffect(database) { favorites = withContext(Dispatchers.IO) { refreshFavorites() } }
    var search by rememberSaveable { mutableStateOf("") }
    fun name(root: Int, type: Int) = "${PitchNames[root]} ${ChordTypes[type].name}"
    val label = name(model.chordRoot, model.chordType)
    val matches = remember(search) {
        val query = search.trim()
        if (query.isEmpty()) emptyList() else PitchNames.indices.flatMap { root ->
            ChordTypes.indices.map { type -> root to type }
        }.filter { (root, type) -> name(root, type).contains(query, ignoreCase = true) ||
                "${PitchNames[root]}${ChordTypes[type].name}".contains(query.replace(" ", ""), ignoreCase = true) }
    }
    fun pick(root: Int, type: Int) {
        model.chordRoot = root
        model.chordType = type
        model.shapeIndex = 0
    }
    val root = model.chordRoot
    val type = ChordTypes[model.chordType]
    val chordTuning = if (instrument == Instrument.TWELVE) Standard else tuning
    var shapes by remember(chordTuning, root, type) { mutableStateOf<List<Voicing>?>(null) }
    LaunchedEffect(chordTuning, root, type) {
        shapes = withContext(Dispatchers.Default) { voicings(chordTuning, root, type, instrument.frets) }
    }
    val pickers: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(search, { search = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.search_chords)) }, singleLine = true,
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton({ search = "" }) { Icon(StudioIcons.Close, stringResource(R.string.clear_search)) }
                    }
                })
            if (search.isNotBlank()) {
                if (matches.isEmpty()) Text(stringResource(R.string.no_chords))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    matches.take(48).forEach { (r, t) ->
                        FilterChip(r == root && t == model.chordType, { pick(r, t) }, label = { Text(name(r, t)) })
                    }
                }
            } else {
                Text(stringResource(R.string.chord_root), style = MaterialTheme.typography.labelLarge)
                ChipRow(PitchNames, root) { pick(it, model.chordType) }
                Text(stringResource(R.string.chord_type), style = MaterialTheme.typography.labelLarge)
                ChipRow(ChordTypes.map { it.name }, model.chordType) { pick(root, it) }
                if (favorites.isNotEmpty()) {
                    Text(stringResource(R.string.favorites), style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        favorites.forEach { (r, t) ->
                            FilterChip(r == root && t == model.chordType, { pick(r, t) }, label = { Text(name(r, t)) },
                                leadingIcon = { Icon(StudioIcons.Star, null, Modifier.size(16.dp)) })
                        }
                    }
                }
            }
        }
    }
    val diagram: @Composable () -> Unit = {
        val results = shapes
        StudioCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                val favorite = (root to model.chordType) in favorites
                IconButton(onClick = {
                    val quality = model.chordType
                    scope.launch {
                        favorites = withContext(Dispatchers.IO) {
                            if (favorite) database.player().removeFavorite(root, quality)
                            else database.player().addFavorite(PlayerDatabase.Favorite(root, quality))
                            refreshFavorites()
                        }
                    }
                }) {
                    Icon(if (favorite) StudioIcons.Star else StudioIcons.StarOutline,
                        stringResource(if (favorite) R.string.remove_favorite else R.string.add_favorite),
                        tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (results == null) {
                CircularProgressIndicator()
            } else if (results.isEmpty()) {
                Text(stringResource(R.string.no_shapes))
            } else {
                val index = model.shapeIndex.coerceIn(results.indices)
                val shape = results[index]
                val frets = if (instrument == Instrument.TWELVE) shape.frets.flatMap { listOf(it, it) } else shape.frets
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ model.shapeIndex = index - 1 }, enabled = index > 0) {
                        Icon(StudioIcons.ChevronLeft, stringResource(R.string.previous))
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        ChordDiagram(shape, left)
                        Text(stringResource(R.string.shape_index, index + 1, results.size),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton({ model.shapeIndex = index + 1 }, enabled = index < results.lastIndex) {
                        Icon(StudioIcons.ChevronRight, stringResource(R.string.next))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    shape.frets.forEachIndexed { string, fret ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(pitchLabel(chordTuning.notes[string]), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(when {
                                fret < 0 -> stringResource(R.string.muted)
                                fret == 0 -> "0"
                                else -> stringResource(R.string.fretted, fret, shape.fingers[string])
                            }, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button(enabled = ready, onClick = {
                        frets.forEachIndexed { string, fret ->
                            if (fret >= 0) GuitarNotes.pluck(string, tuning.notes[string] + fret, 0.75f)
                        }
                    }) { Text(stringResource(R.string.play_chord)) }
                    FilledTonalButton(onClick = {
                        model.selectedShape = frets
                        model.selectedLabel = label
                        model.playMode = 2
                        model.screen = SCREEN_PLAY
                    }) { Text(stringResource(R.string.use_chord)) }
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 560.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.weight(1f)) { pickers() }
                    Box(Modifier.weight(1f)) { diagram() }
                }
            } else {
                pickers()
                diagram()
            }
        }
    }
}

@Composable
internal fun Fretboard(
    tuning: Tuning, left: Boolean, first: Int, count: Int, ready: Boolean, scale: Set<Int>,
    targets: Set<TabNote> = emptySet(), color: Color = Color(0xFF503323),
    solo: Boolean = false, chord: List<Int>? = null, technique: Int = 0,
    modifier: Modifier = Modifier, height: Dp? = 172.dp, instrument: Instrument? = null,
    realistic: Boolean = true, noteNames: Boolean = false, letRing: Boolean = false,
    haptics: Boolean = false, capo: Int = 0, onPluck: (Int, Int) -> Unit = { _, _ -> },
) {
    val onPluckLatest by rememberUpdatedState(onPluck)
    val view = LocalView.current
    val active = remember(tuning, left, first, count, ready, solo, chord, technique) { mutableStateMapOf<PointerId, Pair<Int, Int>>() }
    val plucked = remember { mutableStateMapOf<Int, Long>() }
    var pluckCount by remember { mutableIntStateOf(0) }
    var clock by remember { mutableLongStateOf(0L) }
    LaunchedEffect(pluckCount) {
        while (plucked.isNotEmpty()) {
            withFrameNanos { clock = it }
            plucked.filterValues { clock - it > 900_000_000L }.keys.forEach(plucked::remove)
        }
    }
    val description = stringResource(R.string.fretboard)
    val labelPaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    } }
    val sizing = if (height != null) Modifier.fillMaxWidth().height(height) else Modifier.fillMaxSize()
    Canvas(
        modifier.then(sizing).clip(RoundedCornerShape(10.dp)).semantics { contentDescription = description }
            .pointerInput(tuning, left, first, count, ready, solo, chord, technique, letRing, haptics) {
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
                                    if (!letRing && old != null && active.values.none { it.first == old.first }) {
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
                                        var sounded = false
                                        crossed.forEach {
                                            val fret = chord?.get(it) ?: now.second
                                            if (fret >= 0) {
                                                GuitarNotes.pluck(it, tuning.notes[it] + fret, velocity, technique)
                                                plucked[it] = System.nanoTime()
                                                sounded = true
                                                onPluckLatest(it, fret)
                                            }
                                        }
                                        if (sounded) {
                                            pluckCount++
                                            if (haptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                                        }
                                    }
                                }
                                change.consume()
                            }
                        }
                    }
                } finally {
                    if (!letRing) active.values.map { it.first }.distinct().forEach(GuitarNotes::release)
                    active.clear()
                }
            }
    ) {
        val strings = tuning.notes.size
        val cellWidth = size.width / count
        val spacing = size.height / strings
        fun fretAt(column: Int) = first + if (left) count - 1 - column else column
        val maple = color.luminance() > .3f
        // Wood with procedural grain.
        drawRect(Brush.verticalGradient(listOf(lighten(color, .18f), color, darken(color, .25f))))
        if (realistic) {
            for (line in 0 until 70) {
                val y = noise(line * 3 + 1) * size.height
                val shade = if (line % 3 == 0) Color.White.copy(alpha = .05f + noise(line * 7) * .05f)
                else Color.Black.copy(alpha = .08f + noise(line * 5) * .12f)
                val wobble = (noise(line * 11) - .5f) * 6.dp.toPx()
                drawLine(shade, Offset(0f, y), Offset(size.width, y + wobble), (.6f + noise(line * 13) * 1.4f).dp.toPx())
            }
            drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = .35f), .08f to Color.Transparent,
                .92f to Color.Transparent, 1f to Color.Black.copy(alpha = .4f)))
        }
        // Inlays and fret numbers.
        for (column in 0 until count) {
            val fret = fretAt(column)
            val x = (column + .5f) * cellWidth
            if (fret in InlayFrets) {
                val radius = minOf(cellWidth, spacing) * if (realistic) .2f else .1f
                val pearl = if (maple) Brush.radialGradient(listOf(Color(0xFF3A3632), Color(0xFF0E0D0C)), Offset(x, 0f), radius * 2)
                    else Brush.radialGradient(listOf(Color(0xFFFFFBF0), Color(0xFFD8D0C0), Color(0xFF9C9384)))
                fun dot(y: Float) {
                    if (realistic) {
                        drawCircle(Color.Black.copy(alpha = .35f), radius * 1.08f, Offset(x + 1.dp.toPx(), y + 1.5f.dp.toPx()))
                        drawCircle(pearl, radius, Offset(x, y))
                        drawCircle(Color.White.copy(alpha = if (maple) .12f else .5f), radius * .35f,
                            Offset(x - radius * .3f, y - radius * .3f))
                    } else drawCircle(Color(0x55F1DFBA), radius, Offset(x, y))
                }
                if (fret % 12 == 0) {
                    dot(size.height * .3f); dot(size.height * .7f)
                } else dot(size.height * .5f)
            }
            if (realistic && fret > 0) {
                labelPaint.color = if (maple) android.graphics.Color.argb(190, 40, 28, 16)
                    else android.graphics.Color.argb(150, 245, 232, 210)
                labelPaint.textSize = minOf(spacing * .42f, 15.dp.toPx())
                drawContext.canvas.nativeCanvas.drawText(fret.toString(), x, spacing * .9f + labelPaint.textSize / 3, labelPaint)
            }
        }
        // Nut, capo and fret wires at the cell boundaries.
        for (boundary in 0..count) {
            val wire = if (!left) first + boundary - 1 else first + count - 1 - boundary
            if (wire < 0) continue
            val x = (boundary * cellWidth).coerceIn(3.dp.toPx(), size.width - 3.dp.toPx())
            if (wire == 0) {
                val width = 7.dp.toPx()
                val nut = if (capo > 0) listOf(Color(0xFF3A3A3A), Color(0xFF151515), Color(0xFF2E2E2E))
                else listOf(Color(0xFFBFB6A3), Color(0xFFF7F1E3), Color(0xFFCFC6B3))
                drawRect(Color.Black.copy(alpha = .35f), Offset(x - width / 2 + 2.dp.toPx(), 0f), Size(width, size.height))
                drawRect(Brush.horizontalGradient(nut, x - width / 2, x + width / 2), Offset(x - width / 2, 0f), Size(width, size.height))
            } else if (realistic) {
                val width = 3.5f.dp.toPx()
                drawRect(Color.Black.copy(alpha = .4f), Offset(x - width / 2 + 2.dp.toPx(), 0f), Size(width, size.height))
                drawRect(Brush.horizontalGradient(listOf(Color(0xFF6E6E6E), Color(0xFFF2F2F2), Color(0xFFB9B9B9), Color(0xFF5E5E5E)),
                    x - width / 2, x + width / 2), Offset(x - width / 2, 0f), Size(width, size.height))
            } else drawLine(Color(0xFF9F8B78), Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
        }
        // Strings: plain steel, wound bronze or nickel, nylon trebles; plucked strings vibrate.
        val nylon = instrument == Instrument.NYLON
        val bronze = instrument == Instrument.STEEL || instrument == Instrument.TWELVE
        tuning.notes.indices.forEach { string ->
            val y = (tuning.notes.lastIndex - string + 0.5f) * spacing
            val note = tuning.notes[string] - capo
            val wound = note < if (nylon) 50 else 55
            val thickness = if (realistic) (1.1f + (64 - note).coerceAtLeast(0) * 0.075f).dp.toPx()
                else (1f + (tuning.notes.lastIndex - string) * 0.35f).dp.toPx()
            val core = when {
                !realistic -> listOf(Color(0xFFDBCCAE), Color(0xFFDBCCAE))
                nylon && !wound -> listOf(Color(0xFFB9B2A4), Color(0xFFF6F2EA), Color(0xFFC8C1B2))
                wound && bronze -> listOf(Color(0xFF6E5328), Color(0xFFF0D39A), Color(0xFF8A6A35))
                else -> listOf(Color(0xFF6D6D6D), Color(0xFFFAFAFA), Color(0xFF8C8C8C))
            }
            val started = plucked[string]
            val amplitude = if (started != null && clock > 0) {
                val seconds = (clock - started).coerceAtLeast(0) / 1e9f
                minOf(spacing * .14f, 3.dp.toPx()) * kotlin.math.exp(-seconds * 5f) *
                    kotlin.math.cos(seconds * 2 * Math.PI.toFloat() * 17f)
            } else 0f
            val brush = Brush.verticalGradient(core, y - thickness / 2, y + thickness / 2)
            if (kotlin.math.abs(amplitude) > .3f) {
                val path = androidx.compose.ui.graphics.Path()
                for (step in 0..40) {
                    val x = size.width * step / 40f
                    val dy = amplitude * kotlin.math.sin(Math.PI.toFloat() * step / 40f)
                    if (step == 0) path.moveTo(x, y + dy) else path.lineTo(x, y + dy)
                }
                drawPath(path, Color.Black.copy(alpha = .4f), style = Stroke(thickness))
                drawPath(path, core[1], style = Stroke(thickness))
            } else {
                if (realistic) drawLine(Color.Black.copy(alpha = .45f), Offset(0f, y + thickness * .9f + 1.dp.toPx()),
                    Offset(size.width, y + thickness * .9f + 1.dp.toPx()), thickness)
                drawLine(brush, Offset(0f, y), Offset(size.width, y), thickness)
                if (realistic && wound) {
                    drawLine(Color.Black.copy(alpha = .3f), Offset(0f, y), Offset(size.width, y), thickness,
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                            floatArrayOf(1.1f.dp.toPx(), 1.3f.dp.toPx())))
                }
            }
            // Markers.
            for (column in 0 until count) {
                val fret = fretAt(column)
                val center = Offset((column + 0.5f) * cellWidth, y)
                val pitch = (tuning.notes[string] + fret) % 12
                val radius = minOf(spacing * .34f, cellWidth * .3f, 15.dp.toPx())
                val marker = when {
                    active.values.any { it.first == string && it.second == fret } -> Color(0xFFFFC46B)
                    TabNote(string, fret) in targets || chord?.get(string) == fret -> Color(0xFF8BE0B2)
                    pitch in scale -> Color(0xFFE08A4F)
                    else -> null
                }
                if (marker != null) {
                    val r = if (marker == Color(0xFFE08A4F) && !noteNames) radius * .55f else radius
                    drawCircle(Color.Black.copy(alpha = .35f), r, center + Offset(1.dp.toPx(), 1.5f.dp.toPx()))
                    drawCircle(Brush.radialGradient(listOf(lighten(marker, .35f), marker), center, r), r, center)
                }
                if (noteNames && (marker != null || chord == null)) {
                    labelPaint.textSize = minOf(spacing * .36f, 12.dp.toPx())
                    labelPaint.color = if (marker != null) android.graphics.Color.rgb(40, 24, 8)
                        else android.graphics.Color.argb(200, 255, 248, 235)
                    if (marker == null) {
                        drawCircle(Color.Black.copy(alpha = .45f), radius * .8f, center)
                    }
                    drawContext.canvas.nativeCanvas.drawText(PitchNames[pitch], center.x, center.y + labelPaint.textSize / 3, labelPaint)
                }
            }
        }
        if (chord != null && realistic) {
            // Mark muted strings of the selected chord at the nut side.
            tuning.notes.indices.filter { chord[it] < 0 }.forEach { string ->
                val y = (tuning.notes.lastIndex - string + 0.5f) * spacing
                val x = if (left) size.width - 10.dp.toPx() else 10.dp.toPx()
                val arm = minOf(spacing * .2f, 6.dp.toPx())
                drawLine(Color(0xFFE5393A), Offset(x - arm, y - arm), Offset(x + arm, y + arm), 2.5f.dp.toPx())
                drawLine(Color(0xFFE5393A), Offset(x - arm, y + arm), Offset(x + arm, y - arm), 2.5f.dp.toPx())
            }
        }
    }
}

private fun noise(seed: Int): Float {
    var x = seed * 374761393 + 668265263
    x = (x xor (x ushr 13)) * 1274126177
    return ((x xor (x ushr 16)) and 0xFFFF) / 65535f
}

private fun lighten(color: Color, amount: Float) = Color(
    color.red + (1 - color.red) * amount, color.green + (1 - color.green) * amount,
    color.blue + (1 - color.blue) * amount, color.alpha)

private fun darken(color: Color, amount: Float) = Color(
    color.red * (1 - amount), color.green * (1 - amount), color.blue * (1 - amount), color.alpha)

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
