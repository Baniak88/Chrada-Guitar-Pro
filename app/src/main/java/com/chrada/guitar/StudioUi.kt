package com.chrada.guitar

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
