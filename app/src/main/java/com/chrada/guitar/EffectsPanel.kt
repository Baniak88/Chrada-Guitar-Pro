package com.chrada.guitar

import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.roundToInt
import com.chrada.guitar.Effect.*

internal enum class Effect(val en: String, val pl: String, val controlEn: String, val controlPl: String) {
    OVERDRIVE("Overdrive", "Przester miękki", "Drive", "Wysterowanie"),
    DISTORTION("Distortion", "Przester twardy", "Gain", "Wzmocnienie"),
    FUZZ("Fuzz", "Fuzz", "Saturation", "Nasycenie"),
    COMPRESSOR("Compressor", "Kompresor", "Compression", "Kompresja"),
    EQ("EQ", "Korektor", "Treble boost", "Podbicie góry"),
    GATE("Noise gate", "Bramka szumów", "Threshold", "Próg"),
    CHORUS("Chorus", "Chorus", "Mix", "Domieszka"),
    FLANGER("Flanger", "Flanger", "Mix", "Domieszka"),
    PHASER("Phaser", "Phaser", "Depth", "Głębokość"),
    TREMOLO("Tremolo", "Tremolo", "Depth", "Głębokość"),
    DELAY("Delay", "Echo", "Echo length and mix", "Długość i domieszka echa"),
    REVERB("Reverb", "Pogłos", "Reverb decay and mix", "Czas i domieszka pogłosu"),
    WAH("Auto wah", "Wah automatyczny", "Mix", "Domieszka"),
    AMP("Amp", "Wzmacniacz", "Gain", "Wzmocnienie"),
    CAB("Cabinet", "Kolumna", "Damping", "Tłumienie"),
    OCTAVE("Octave up", "Oktawa w górę", "Octave level", "Poziom oktawy"),
    RING("Ring modulator", "Modulator kołowy", "Mix and frequency", "Domieszka i częstotliwość"),
    CRUSH("Bitcrusher", "Bitcrusher", "Reduction", "Redukcja"),
    VIBE("Pitch vibrato", "Wibrato wysokości", "Depth", "Głębokość"),
    TONE("Tone", "Barwa", "Darkness", "Przyciemnienie"),
}

internal data class FxPreset(val en: String, val pl: String, val chain: Map<Effect, Float>)
private fun preset(en: String, pl: String, vararg chain: Pair<Effect, Int>) =
    FxPreset(en, pl, chain.associate { (effect, percent) -> effect to percent / 100f })

internal val FxPresets =
    listOf(
        preset("Direct", "Czysty sygnał"),
        preset("Fingerstyle balance", "Równy fingerstyle", COMPRESSOR to 21, REVERB to 12),
        preset("Airy acoustic", "Przestrzenna akustyczna", EQ to 27, REVERB to 24),
        preset("Tight acoustic", "Zwarta akustyczna", GATE to 17, COMPRESSOR to 31),
        preset("Acoustic duet", "Duet akustyczny", CHORUS to 20, REVERB to 13),
        preset("Resonant picking", "Dźwięczne kostkowanie", EQ to 36, DELAY to 15),
        preset("Soft room", "Małe pomieszczenie", REVERB to 20, COMPRESSOR to 13),
        preset("Wide hall", "Duża sala", REVERB to 72, DELAY to 17),
        preset("Slapback", "Krótkie odbicie", DELAY to 24, CAB to 16),
        preset("Long echoes", "Długie echo", DELAY to 78, REVERB to 14),
        preset("Tremolo picking", "Kostkowanie z tremolem", TREMOLO to 44, REVERB to 20),
        preset("Deep tremolo", "Głębokie tremolo", TREMOLO to 83, AMP to 12, CAB to 23),
        preset("Organ pulse", "Puls organów", TREMOLO to 68, CHORUS to 46, REVERB to 35),
        preset("Phase sweep", "Przemiatanie fazowe", PHASER to 65, DELAY to 16),
        preset("Phase lead", "Solówka z phaserem", PHASER to 48, OVERDRIVE to 29, CAB to 25),
        preset("Jet sweep", "Mocny flanger", FLANGER to 80, DISTORTION to 26, CAB to 30),
        preset("Tape flange", "Flanger taśmowy", FLANGER to 38, COMPRESSOR to 19),
        preset("Double tracking", "Podwójna ścieżka", CHORUS to 35, FLANGER to 15),
        preset("Chorus clean", "Czysty chorus", CHORUS to 51, COMPRESSOR to 22),
        preset("Slow shimmer", "Powolne migotanie", CHORUS to 68, REVERB to 52),
        preset("Warm ensemble", "Ciepły ensemble", CHORUS to 42, CAB to 29, REVERB to 21),
        preset("Funk filter", "Filtr funk", WAH to 62, COMPRESSOR to 32, GATE to 12),
        preset("Quack rhythm", "Nosowy rytm", WAH to 79, EQ to 32),
        preset("Wah lead", "Solówka wah", WAH to 56, OVERDRIVE to 45, DELAY to 31),
        preset("Soft drive", "Lekki przester", OVERDRIVE to 18, CAB to 24),
        preset("Blues break-up", "Bluesowy przester", OVERDRIVE to 31, AMP to 25, CAB to 21),
        preset("Bright blues", "Jasny blues", OVERDRIVE to 34, EQ to 39, REVERB to 22),
        preset("Lead sustain", "Długa solówka", COMPRESSOR to 43, OVERDRIVE to 56, DELAY to 30),
        preset("Roots rock", "Rock korzenny", OVERDRIVE to 42, TREMOLO to 23, AMP to 33, CAB to 30),
        preset("Indie crunch", "Indie crunch", OVERDRIVE to 52, CHORUS to 28, REVERB to 27),
        preset("Garage drive", "Garażowy przester", DISTORTION to 50, EQ to 23, CAB to 33),
        preset("Hard rhythm", "Ciężki rytm", DISTORTION to 61, GATE to 30, AMP to 30, CAB to 44),
        preset("Attack rhythm", "Rytm z mocnym atakiem", DISTORTION to 67, GATE to 41, EQ to 22),
        preset("Metal lead", "Metalowa solówka", DISTORTION to 72, AMP to 38, CAB to 47, DELAY to 28),
        preset("Compressed lead", "Solówka z kompresją", DISTORTION to 34, COMPRESSOR to 61, CAB to 18),
        preset("Silicon fuzz", "Fuzz krzemowy", FUZZ to 51, EQ to 28, CAB to 23),
        preset("Dark fuzz", "Ciemny fuzz", FUZZ to 62, CAB to 67),
        preset("Gated fuzz", "Fuzz z bramką", FUZZ to 85, GATE to 64, CAB to 37),
        preset("Fuzz cascade", "Fuzz z echem", FUZZ to 41, DELAY to 52, REVERB to 17),
        preset("Psychedelic fuzz", "Fuzz psychodeliczny", FUZZ to 49, PHASER to 64, REVERB to 32),
        preset("Amp clean", "Czysty wzmacniacz", AMP to 16, CAB to 28),
        preset("Amp glow", "Ciepły wzmacniacz", AMP to 37, CAB to 46, COMPRESSOR to 13),
        preset("Bright cabinet", "Jasna kolumna", AMP to 24, CAB to 15, EQ to 54),
        preset("Muted cabinet", "Stłumiona kolumna", AMP to 31, CAB to 73, GATE to 14),
        preset("Ambient wash", "Przestrzenny ambient", CHORUS to 55, DELAY to 61, REVERB to 65),
        preset("Echo swells", "Narastające echo", TREMOLO to 39, DELAY to 64, REVERB to 29),
        preset("Wavering echoes", "Falujące echo", FLANGER to 42, DELAY to 58, CAB to 16),
        preset("Filter echoes", "Echo z filtrem", WAH to 48, DELAY to 40, REVERB to 38),
        preset("Sparse picking", "Oszczędne kostkowanie", GATE to 22, DELAY to 29, EQ to 21),
        preset("Solid rhythm", "Zwarty rytm", COMPRESSOR to 51, EQ to 20, AMP to 19, CAB to 19),
        preset("Octave lead", "Solówka z oktawą", OCTAVE to 55, OVERDRIVE to 38, CAB to 26),
        preset("Octave fuzz", "Fuzz z oktawą", OCTAVE to 72, FUZZ to 46, CAB to 35),
        preset("Bell tones", "Dzwonki", RING to 45, REVERB to 40),
        preset("Robot ring", "Robotyczny ring", RING to 82, DELAY to 22),
        preset("Lo-fi tape", "Taśma lo-fi", CRUSH to 38, TONE to 42, CHORUS to 22),
        preset("8-bit lead", "Solówka 8-bit", CRUSH to 74, DELAY to 26),
        preset("Warbling vibrato", "Falujące wibrato", VIBE to 52, REVERB to 26),
        preset("Seasick chorus", "Chorus z wibratem", VIBE to 34, CHORUS to 41, DELAY to 18),
        preset("Jazz warmth", "Ciepły jazz", TONE to 46, COMPRESSOR to 18, REVERB to 18),
        preset("Dark doom", "Mroczny doom", TONE to 62, DISTORTION to 70, GATE to 30, CAB to 52),
    )

internal object GuitarEffects {
    val levels = mutableStateListOf(*Array(Effect.entries.size) { 0f })
    var bypass by mutableStateOf(false)
        private set

    fun set(effect: Effect, amount: Float) {
        levels[effect.ordinal] = amount
        NativeAudio.setEffect(effect.ordinal, if (bypass) 0f else amount)
    }

    fun changeBypass(value: Boolean) {
        bypass = value
        restore()
    }

    fun restore() {
        levels.forEachIndexed { index, value -> NativeAudio.setEffect(index, if (bypass) 0f else value) }
    }

    fun snapshot() = if (bypass) List(levels.size) { 0f } else levels.toList()
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun EffectsPanel() {
    val polish = LocalConfiguration.current.locales[0].language == "pl"
    val selected = FxPresets.indexOfFirst { preset ->
        Effect.entries.all { (preset.chain[it] ?: 0f) == GuitarEffects.levels[it.ordinal] }
    }
    val editable = !GuitarNotes.recording
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= 840.dp -> 3
            maxWidth >= 520.dp -> 2
            else -> 1
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val names = FxPresets.map { if (polish) it.pl else it.en }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.preset), style = MaterialTheme.typography.labelLarge)
                        Choice(if (selected < 0) stringResource(R.string.custom_fx) else names[selected], names, editable) { index ->
                            Effect.entries.forEach { GuitarEffects.set(it, FxPresets[index].chain[it] ?: 0f) }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val label = stringResource(R.string.bypass)
                        Text(label, style = MaterialTheme.typography.labelMedium)
                        Switch(GuitarEffects.bypass, GuitarEffects::changeBypass,
                            modifier = Modifier.semantics { contentDescription = label }, enabled = editable)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val scope = rememberCoroutineScope()
                    FilledTonalButton({ scope.launch { strumTestChord() } }, Modifier.testTag("fx-test-chord")) {
                        Icon(StudioIcons.Play, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.test_chord))
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(enabled = editable && Effect.entries.any { GuitarEffects.levels[it.ordinal] > 0f },
                        onClick = { Effect.entries.forEach { GuitarEffects.set(it, 0f) } }) {
                        Text(stringResource(R.string.all_effects_off))
                    }
                }
            }
            Effect.entries.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { effect -> PedalCard(effect, polish, editable, Modifier.weight(1f)) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Strums an open E major chord on the current instrument so effect changes can be heard on this screen. */
private suspend fun strumTestChord() {
    val shape = listOf(0, 2, 2, 1, 0, 0)
    Standard.notes.indices.forEach { GuitarNotes.release(it) }
    shape.forEachIndexed { string, fret ->
        GuitarNotes.pluck(string, Standard.notes[string] + fret, 0.72f)
        delay(28)
    }
}

@Composable
private fun PedalCard(effect: Effect, polish: Boolean, editable: Boolean, modifier: Modifier) {
    val level = GuitarEffects.levels[effect.ordinal]
    val on = level > 0f
    val name = if (polish) effect.pl else effect.en
    Surface(
        modifier, shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        color = if (on && !GuitarEffects.bypass) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    Text("${if (polish) effect.controlPl else effect.controlEn} · ${(level * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(on, { GuitarEffects.set(effect, if (it) 0.5f else 0f) }, enabled = editable,
                    modifier = Modifier.semantics { contentDescription = name })
            }
            Slider(level, { GuitarEffects.set(effect, it) }, enabled = editable)
        }
    }
}
