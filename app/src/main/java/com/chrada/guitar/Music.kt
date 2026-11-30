package com.chrada.guitar

import kotlin.math.pow

internal data class Tuning(val name: String, val notes: List<Int>)

internal val Standard = Tuning("E standard", listOf(40, 45, 50, 55, 59, 64))
internal val Tunings = listOf(
    Standard,
    Tuning("Drop D", listOf(38, 45, 50, 55, 59, 64)),
    Tuning("Double Drop D", listOf(38, 45, 50, 55, 59, 62)),
    Tuning("D standard", listOf(38, 43, 48, 53, 57, 62)),
    Tuning("E♭ standard", listOf(39, 44, 49, 54, 58, 63)),
    Tuning("C standard", listOf(36, 41, 46, 51, 55, 60)),
    Tuning("Drop C", listOf(36, 43, 48, 53, 57, 62)),
    Tuning("Drop B", listOf(35, 42, 47, 52, 56, 61)),
    Tuning("Open D", listOf(38, 45, 50, 54, 57, 62)),
    Tuning("Open E", listOf(40, 47, 52, 56, 59, 64)),
    Tuning("Open G", listOf(38, 43, 50, 55, 59, 62)),
    Tuning("Open A", listOf(40, 45, 52, 57, 61, 64)),
    Tuning("Open C", listOf(36, 43, 48, 55, 60, 64)),
    Tuning("Open D minor", listOf(38, 45, 50, 53, 57, 62)),
    Tuning("DADGAD", listOf(38, 45, 50, 55, 57, 62)),
    Tuning("Open G minor", listOf(38, 43, 50, 55, 58, 62)),
    Tuning("All fourths", listOf(40, 45, 50, 55, 60, 65)),
    Tuning("Major thirds", listOf(40, 44, 48, 52, 56, 60)),
    Tuning("New standard", listOf(36, 43, 50, 57, 64, 67)),
    Tuning("Seven-string B standard", listOf(35, 40, 45, 50, 55, 59, 64)),
    Tuning("Four-string bass standard", listOf(28, 33, 38, 43)),
    Tuning("Baritone B standard", listOf(35, 40, 45, 50, 54, 59)),
    Tuning("Twelve-string E standard", listOf(40, 52, 45, 57, 50, 62, 55, 67, 59, 59, 64, 64))
)

internal val PitchNames = listOf("C", "C♯", "D", "E♭", "E", "F", "F♯", "G", "A♭", "A", "B♭", "B")
internal fun frequency(note: Int): Double = 440 * 2.0.pow((note - 69) / 12.0)
internal fun pitchLabel(note: Int): String = PitchNames[note % 12] + (note / 12 - 1)

internal data class Pattern(val name: String, val intervals: List<Int>)
private fun pattern(name: String, vararg intervals: Int) = Pattern(name, intervals.toList())

internal val Scales = listOf(
    pattern("Ionian / major", 0,2,4,5,7,9,11), pattern("Dorian", 0,2,3,5,7,9,10),
    pattern("Phrygian", 0,1,3,5,7,8,10), pattern("Lydian", 0,2,4,6,7,9,11),
    pattern("Mixolydian", 0,2,4,5,7,9,10), pattern("Aeolian / natural minor", 0,2,3,5,7,8,10),
    pattern("Locrian", 0,1,3,5,6,8,10), pattern("Harmonic minor", 0,2,3,5,7,8,11),
    pattern("Melodic minor (ascending)", 0,2,3,5,7,9,11), pattern("Major pentatonic", 0,2,4,7,9),
    pattern("Minor pentatonic", 0,3,5,7,10), pattern("Minor blues", 0,3,5,6,7,10),
    pattern("Major blues", 0,2,3,4,7,9), pattern("Whole tone", 0,2,4,6,8,10),
    pattern("Half-whole diminished", 0,1,3,4,6,7,9,10), pattern("Whole-half diminished", 0,2,3,5,6,8,9,11),
    pattern("Phrygian dominant", 0,1,4,5,7,8,10), pattern("Double harmonic major", 0,1,4,5,7,8,11),
    pattern("Hungarian minor", 0,2,3,6,7,8,11), pattern("Harmonic major", 0,2,4,5,7,8,11),
    pattern("Lydian dominant", 0,2,4,6,7,9,10), pattern("Altered", 0,1,3,4,6,8,10),
    pattern("Locrian natural 2", 0,2,3,5,6,8,10), pattern("Mixolydian flat 6", 0,2,4,5,7,8,10),
    pattern("Lydian augmented", 0,2,4,6,8,9,11), pattern("Dorian flat 2", 0,1,3,5,7,9,10),
    pattern("Hungarian major", 0,3,4,6,7,9,10), pattern("Neapolitan minor", 0,1,3,5,7,8,11),
    pattern("Neapolitan major", 0,1,3,5,7,9,11), pattern("Chromatic", *IntArray(12) { it }),
    pattern("Enigmatic", 0,1,4,6,8,10,11), pattern("Prometheus", 0,2,4,6,9,10)
)

internal val ChordTypes = listOf(
    pattern("Major", 0,4,7), pattern("Minor", 0,3,7), pattern("7", 0,4,7,10),
    pattern("Maj7", 0,4,7,11), pattern("m7", 0,3,7,10), pattern("Sus2", 0,2,7),
    pattern("Sus4", 0,5,7), pattern("Dim", 0,3,6), pattern("Aug", 0,4,8),
    pattern("m7♭5", 0,3,6,10), pattern("Dim7", 0,3,6,9),
    pattern("6", 0,4,7,9), pattern("m6", 0,3,7,9), pattern("Add9", 0,2,4,7)
)

internal data class Voicing(val frets: List<Int>, val fingers: List<Int>)

// One fingertip per stopped string, with no assumed barre. Fretted tones fit within four frets.
internal fun voicings(tuning: Tuning, root: Int, type: Pattern, fretCount: Int = 22): List<Voicing> {
    val target = type.intervals.fold(0) { mask, interval -> mask or (1 shl ((root + interval) % 12)) }
    val choices = tuning.notes.map { note ->
        (-1..fretCount).filter { it == -1 || (target and (1 shl ((note + it) % 12))) != 0 }
    }
    val frets = IntArray(choices.size)
    val found = mutableListOf<Voicing>()
    fun visit(string: Int, mask: Int, low: Int, high: Int, stopped: Int) {
        if (string == choices.size) {
            if (mask != target) return
            val order = frets.indices.filter { frets[it] > 0 }.sortedBy { frets[it] }
            val fingers = List(frets.size) { index -> order.indexOf(index) + 1 }
            found.add(Voicing(frets.toList(), fingers))
            return
        }
        for (fret in choices[string]) {
            val nextLow = if (fret > 0) minOf(low, fret) else low
            val nextHigh = if (fret > 0) maxOf(high, fret) else high
            val nextStopped = stopped + if (fret > 0) 1 else 0
            if (nextHigh - nextLow > 3 || nextStopped > 4) continue
            frets[string] = fret
            val bit = if (fret < 0) 0 else 1 shl ((tuning.notes[string] + fret) % 12)
            visit(string + 1, mask or bit, nextLow, nextHigh, nextStopped)
        }
    }
    visit(0, 0, fretCount + 1, 0, 0)
    return found.sortedWith(compareBy({ it.frets.max() }, { it.frets.count { fret -> fret < 0 } }, { it.frets.sum() }))
}

/** The shape a player would reach for first: root in the bass, most sounding strings, lowest position. */
internal fun preferredVoicing(tuning: Tuning, root: Int, type: Pattern, fretCount: Int = 22): Voicing? {
    val all = voicings(tuning, root, type, fretCount)
    val low = all.filter { it.frets.max() <= 5 }.ifEmpty { all }
    fun bass(voicing: Voicing): Int {
        val string = voicing.frets.indexOfFirst { it >= 0 }
        return if (string < 0) 1 else if ((tuning.notes[string] + voicing.frets[string]) % 12 == root) 0 else 1
    }
    return low.minWithOrNull(compareBy<Voicing>({ bass(it) }, { -it.frets.count { fret -> fret >= 0 } },
        { it.frets.max() }, { it.frets.sum() }))
}
