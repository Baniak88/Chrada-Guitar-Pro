package com.chrada.guitar

internal data class TabNote(val string: Int, val fret: Int)
internal data class TabStep(val column: Int, val notes: List<TabNote>)
internal data class TabScore(val text: String, val steps: List<TabStep>)

// Standard six-line ASCII tab, high E through low E. Bars and blank columns preserve rhythm.
internal fun parseTab(text: String): TabScore? {
    val input = text.trim().lines().map { it.trim() }
    if (input.size != 6) return null
    val names = listOf("e", "B", "G", "D", "A", "E")
    val rows = input.mapIndexed { index, row ->
        if (!row.startsWith("${names[index]}|", ignoreCase = true)) return null
        row.substring(2).trimEnd('|')
    }
    if (rows.any { it.isEmpty() || it.length != rows.first().length }) return null
    val notes = sortedMapOf<Int, MutableList<TabNote>>()
    val numbers = Regex("[0-9]+")
    rows.forEachIndexed { index, row ->
        if (row.any { it !in "-| 0123456789" }) return null
        for (match in numbers.findAll(row)) {
            val fret = match.value.toIntOrNull()?.takeIf { it in 0..22 } ?: return null
            notes.getOrPut(match.range.first) { mutableListOf() }.add(TabNote(5 - index, fret))
        }
    }
    return if (notes.isEmpty()) null else TabScore(input.joinToString("\n"), notes.map { TabStep(it.key, it.value) })
}
