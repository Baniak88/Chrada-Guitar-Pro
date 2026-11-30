package com.chrada.guitar

internal fun fretCell(
    x: Float, y: Float, strings: Int, firstFret: Int, visibleFrets: Int, left: Boolean,
): Pair<Int, Int> {
    val column = (x * visibleFrets).toInt().coerceIn(0, visibleFrets - 1)
    val row = (y * strings).toInt().coerceIn(0, strings - 1)
    val fret = firstFret + if (left) visibleFrets - 1 - column else column
    return (strings - 1 - row) to fret
}

internal fun strummedStrings(from: Int?, to: Int, solo: Boolean): IntProgression = when {
    solo || from == null || from == to -> to..to
    from < to -> from + 1..to
    else -> from - 1 downTo to
}
