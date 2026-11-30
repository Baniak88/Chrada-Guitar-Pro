package com.chrada.guitar

import androidx.annotation.StringRes

internal enum class Instrument(
    @StringRes val title: Int, val strings: Int, val frets: Int, val color: Long
) {
    STEEL(R.string.steel_guitar, 6, 22, 0xFF503323),
    NYLON(R.string.nylon_guitar, 6, 22, 0xFF63402F),
    ELECTRIC(R.string.electric_guitar, 6, 22, 0xFF314155),
    JAZZ(R.string.jazz_guitar, 6, 22, 0xFF573634),
    BASS(R.string.bass_guitar, 4, 24, 0xFF413954),
    TWELVE(R.string.twelve_guitar, 12, 22, 0xFF4A422C),
    SEVEN(R.string.seven_guitar, 7, 24, 0xFF353947),
    ARCHTOP(R.string.archtop_guitar, 6, 22, 0xFF442F29);

    val tunings: List<Tuning> get() = Tunings.filter { it.notes.size == strings }
}
