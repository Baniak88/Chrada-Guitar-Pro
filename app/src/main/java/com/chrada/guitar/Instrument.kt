package com.chrada.guitar

import androidx.annotation.StringRes

internal enum class Instrument(
    @StringRes val title: Int, val strings: Int, val frets: Int, val color: Long
) {
    STEEL(R.string.steel_guitar, 6, 22, 0xFF4A2D1D),
    NYLON(R.string.nylon_guitar, 6, 22, 0xFF3A2318),
    ELECTRIC(R.string.electric_guitar, 6, 22, 0xFFCB9D5E),
    JAZZ(R.string.jazz_guitar, 6, 22, 0xFF2B1E18),
    BASS(R.string.bass_guitar, 4, 24, 0xFFC49254),
    TWELVE(R.string.twelve_guitar, 12, 22, 0xFF553420),
    SEVEN(R.string.seven_guitar, 7, 24, 0xFF231B17),
    ARCHTOP(R.string.archtop_guitar, 6, 22, 0xFF3C2619);

    val tunings: List<Tuning> get() = Tunings.filter { it.notes.size == strings }
}
