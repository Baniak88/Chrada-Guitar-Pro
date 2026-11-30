package com.chrada.guitar

import android.os.SystemClock
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun LessonPanel(audioReady: Boolean, left: Boolean) {
    val fretboard = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val database = PlayerDatabase.get(LocalContext.current)
    val polish = LocalConfiguration.current.locales[0].language == "pl"
    var lessonIndex by rememberSaveable { mutableIntStateOf(0) }
    var exercise by rememberSaveable { mutableIntStateOf(0) }
    var tempo by rememberSaveable { mutableIntStateOf(Lessons.first().tempo) }
    var mode by remember { mutableIntStateOf(0) }
    var beat by remember { mutableIntStateOf(-4) }
    var targets by remember { mutableStateOf(emptySet<TabNote>()) }
    var result by remember { mutableStateOf<ExerciseResult?>(null) }
    var best by remember(lessonIndex, exercise) { mutableIntStateOf(0) }
    LaunchedEffect(lessonIndex, exercise) {
        val lessonId = lessonIndex
        val exerciseId = exercise
        best = withContext(Dispatchers.IO) { database.player().score(lessonId, exerciseId) ?: 0 }
    }
    var session by remember { mutableStateOf<ExerciseSession?>(null) }
    var origin by remember { mutableLongStateOf(0L) }
    val lesson = Lessons[lessonIndex]
    val phrase = lesson.exercises[exercise]
    val titles = Lessons.map { if (polish) it.titlePl else it.title }
    LaunchedEffect(mode, audioReady, lessonIndex, exercise, tempo) {
        if (!audioReady) mode = 0
        if (!audioReady || mode == 0) return@LaunchedEffect
        val demo = mode == 1
        val period = 30_000.0 / tempo
        origin = SystemClock.elapsedRealtime() + (period * 4).toLong()
        val practice = if (demo) null else ExerciseSession(phrase, period)
        session = practice
        result = null
        try {
            for (step in -4..(phrase.last().eighth + 1)) {
                val at = origin + (period * step).toLong()
                delay((at - SystemClock.elapsedRealtime()).coerceAtLeast(0))
                beat = step
                val cue = phrase.firstOrNull { it.eighth == step }
                targets = cue?.notes.orEmpty()
                if (step % 2 == 0) NativeAudio.tick(step % 8 == 0)
                if (demo) {
                    cue?.notes?.forEach {
                        NativeAudio.pluck(48 + it.string, Standard.notes[it.string] + it.fret, 0.68f, technique = lesson.technique)
                    }
                }
            }
            practice?.result()?.let { score ->
                result = score
                if (score.score > best) {
                    best = score.score
                    val lessonId = lessonIndex
                    val exerciseId = exercise
                    withContext(Dispatchers.IO) {
                        database.runInTransaction {
                            database.player().insertScore(PlayerDatabase.Score(lessonId, exerciseId, score.score))
                            database.player().updateScore(lessonId, exerciseId, score.score)
                        }
                    }
                }
            }
        } finally {
            session = null
            targets = emptySet()
            if (demo) Standard.notes.indices.forEach { NativeAudio.release(48 + it) }
        }
        mode = 0
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Choice(titles[lessonIndex], titles, mode == 0) {
            lessonIndex = it
            exercise = 0
            tempo = Lessons[it].tempo
            result = null
        }
        StudioCard {
            Text(if (polish) lesson.instructionPl else lesson.instruction,
                style = MaterialTheme.typography.bodyLarge)
        }
        val exerciseNames = lesson.exercises.indices.map { stringResource(R.string.exercise, it + 1) }
        Choice(exerciseNames[exercise], exerciseNames, mode == 0) { exercise = it; result = null }
        StudioCard {
            Text(lessonTab(phrase), Modifier.horizontalScroll(rememberScrollState()), fontFamily = FontFamily.Monospace)
        }
        Text(stringResource(R.string.tempo, tempo))
        Slider(tempo.toFloat(), { tempo = it.roundToInt() }, valueRange = 40f..160f, enabled = mode == 0)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { mode = if (mode == 1) 0 else 1 }, enabled = audioReady && mode != 2) {
                Text(stringResource(if (mode == 1) R.string.stop else R.string.listen))
            }
            Button(onClick = {
                mode = if (mode == 2) 0 else 2
                if (mode == 2) scope.launch { fretboard.bringIntoView() }
            }, enabled = audioReady && mode != 1) {
                Text(stringResource(if (mode == 2) R.string.stop else R.string.practice))
            }
        }
        if (mode != 0) {
            Text(if (beat < 0) stringResource(R.string.count_in) else stringResource(R.string.eighth, beat + 1))
        }
        result?.let { Text(stringResource(R.string.exercise_result, it.correct, it.total, it.extra)) }
        Text(stringResource(R.string.best_score, best))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            val columns = if (left) 9 downTo 0 else 0..9
            columns.forEach { Text(it.toString()) }
        }
        Fretboard(Standard, left, 0, 10, audioReady && mode != 1, emptySet(), targets,
            technique = lesson.technique, modifier = Modifier.bringIntoViewRequester(fretboard)) { string, fret ->
            session?.attempt(TabNote(string, fret), SystemClock.elapsedRealtime() - origin)
        }
    }
}
