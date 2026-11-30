package com.chrada.guitar

import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal data class Reading(val note: Int, val cents: Int, val frequency: Double)

// YIN difference over an equal-width window for each lag.
internal fun detectPitch(samples: ShortArray, rate: Int): Reading? {
    val maxLag = minOf(rate / 30, samples.size / 2)
    val minLag = maxOf(2, rate / 1300)
    if (maxLag <= minLag + 1) return null
    val length = samples.size - maxLag
    val mean = samples.take(length).average()
    var energy = 0.0
    for (i in 0 until length) {
        val centered = samples[i] - mean
        energy += centered * centered
    }
    if (sqrt(energy / length) < 70) return null
    val normalized = DoubleArray(maxLag + 1) { 1.0 }
    var accumulated = 0.0
    for (lag in 1..maxLag) {
        var difference = 0.0
        for (i in 0 until length) {
            val delta = (samples[i] - samples[i + lag]).toDouble()
            difference += delta * delta
        }
        accumulated += difference
        if (accumulated > 0) normalized[lag] = difference * lag / accumulated
    }
    var best = minLag
    while (best < maxLag && normalized[best] > 0.16) best++
    if (best >= maxLag) return null
    while (best + 1 < maxLag && normalized[best + 1] < normalized[best]) best++
    val left = normalized[best - 1]
    val center = normalized[best]
    val right = normalized[best + 1]
    val curvature = left - 2 * center + right
    val offset = if (curvature > 0) ((left - right) / (2 * curvature)).coerceIn(-0.5, 0.5) else 0.0
    val hz = rate / (best + offset)
    val midi = 69 + 12 * ln(hz / 440) / ln(2.0)
    val note = midi.roundToInt()
    return Reading(note, ((midi - note) * 100).roundToInt(), hz)
}
