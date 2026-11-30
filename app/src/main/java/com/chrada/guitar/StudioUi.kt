package com.chrada.guitar

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal val StudioColors = darkColorScheme(
    primary = Color(0xFFFFC780),
    onPrimary = Color(0xFF402600),
    primaryContainer = Color(0xFF51381C),
    onPrimaryContainer = Color(0xFFFFDBAD),
    secondaryContainer = Color(0xFF34453D),
    onSecondaryContainer = Color(0xFFC1E5D1),
    background = Color(0xFF121513),
    onBackground = Color(0xFFECEDE5),
    surface = Color(0xFF181D19),
    onSurface = Color(0xFFECEDE5),
    surfaceVariant = Color(0xFF282F29),
    onSurfaceVariant = Color(0xFFC0C9BD),
    surfaceContainer = Color(0xFF202621),
    surfaceContainerHigh = Color(0xFF29312B),
    outline = Color(0xFF8A988D),
    outlineVariant = Color(0xFF404B42),
)

@Composable
internal fun StudioHeading(@StringRes title: Int) {
    Text(
        stringResource(title),
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
    )
}

@Composable
internal fun StudioCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

// Navigation glyphs use path data from Google's Material icons (Apache License 2.0); see ASSETS.md.
private fun glyph(name: String, path: String) = androidx.compose.ui.graphics.vector.ImageVector.Builder(
    name, 24.dp, 24.dp, 24f, 24f,
).addPath(androidx.compose.ui.graphics.vector.addPathNodes(path), fill = androidx.compose.ui.graphics.SolidColor(Color.Black))
    .build()

internal object StudioIcons {
    val Play = glyph("play", "M8,5v14l11,-7z")
    val Chords = glyph("chords", "M4,8h4V4H4v4zM10,20h4v-4h-4v4zM4,20h4v-4H4v4zM4,14h4v-4H4v4zM10,14h4v-4h-4v4zM16,4v4h4V4h-4zM10,8h4V4h-4v4zM16,14h4v-4h-4v4zM16,20h4v-4h-4v4z")
    val Learn = glyph("learn", "M5,13.18v4L12,21l7,-3.82v-4L12,17l-7,-3.82zM12,3L1,9l11,6 9,-4.91V17h2V9L12,3z")
    val Backing = glyph("backing", "M12,3v10.55c-0.59,-0.34 -1.27,-0.55 -2,-0.55 -2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4V7h4V3h-6z")
    val More = glyph("more", "M6,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM18,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM12,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z")
    val Tune = glyph("tune", "M3,17v2h6v-2H3zM3,5v2h10V5H3zM13,21v-2h8v-2h-8v-2h-2v6h2zM7,9v2H3v2h4v2h2V9H7zM21,13v-2H11v2h10zM15,9h2V7h4V5h-4V3h-2v6z")
    val Back = glyph("back", "M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z")
    val Stop = glyph("stop", "M6,6h12v12H6z")
    val Star = glyph("star", "M12,17.27L18.18,21l-1.64,-7.03L22,9.24l-7.19,-0.61L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21z")
    val StarOutline = glyph("star-outline", "M22,9.24l-7.19,-0.62L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21 12,17.27 18.18,21l-1.63,-7.03L22,9.24zM12,15.4l-3.76,2.27 1,-4.28 -3.32,-2.88 4.38,-0.38L12,6.1l1.71,4.04 4.38,0.38 -3.32,2.88 1,4.28L12,15.4z")
    val ChevronLeft = glyph("chevron-left", "M15.41,7.41L14,6l-6,6 6,6 1.41,-1.41L10.83,12z")
    val ChevronRight = glyph("chevron-right", "M10,6L8.59,7.41 13.17,12l-4.58,4.59L10,18l6,-6z")
    val Plus = glyph("plus", "M19,13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z")
    val Close = glyph("close", "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z")
    val Minus = glyph("minus", "M19,13H5v-2h14v2z")
}

/** Single-choice row of large, always-visible options; replaces drop-down menus for short lists. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Segments(options: List<String>, selected: Int, modifier: Modifier = Modifier, select: (Int) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = index == selected,
                onClick = { select(index) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                icon = {},
                label = { Text(option, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
            )
        }
    }
}

/** Horizontally scrolling single-choice chips for longer lists. */
@Composable
internal fun ChipRow(
    options: List<String>, selected: Int, modifier: Modifier = Modifier, enabled: Boolean = true, select: (Int) -> Unit,
) {
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEachIndexed { index, option ->
            FilterChip(index == selected, { select(index) }, label = { Text(option, maxLines = 1) }, enabled = enabled)
        }
    }
}

/** Compact drop-down for long lists (instruments, tunings, scales, lessons). */
@Composable
internal fun Choice(label: String, options: List<String>, enabled: Boolean = true, select: (Int) -> Unit) {
    var expanded by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, enabled = enabled) {
            Text(label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 220.dp))
            Spacer(Modifier.width(8.dp))
            Text("⌄", Modifier.clearAndSetSemantics {})
        }
        DropdownMenu(expanded, { expanded = false }) {
            options.forEachIndexed { i, option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { expanded = false; select(i) })
            }
        }
    }
}
