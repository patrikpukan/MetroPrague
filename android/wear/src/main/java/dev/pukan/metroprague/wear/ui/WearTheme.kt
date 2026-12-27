package dev.pukan.metroprague.wear.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.wear.compose.foundation.LocalAmbientModeManager
import androidx.wear.compose.foundation.rememberAmbientModeManager
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.dynamicColorScheme
import dev.pukan.metroprague.domain.model.Line

val Line.color: Color get() = Color(colorHex)

/** Reaches 4.5:1 on every line color; white does not on A and B. */
val Line.onColor: Color get() = if (this == Line.C) Color.White else Color.Black

/** The root of every activity: theme, ambient mode, and the scaffold with the clock. */
@Composable
fun WearAppRoot(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAmbientModeManager provides rememberAmbientModeManager()) {
        MaterialTheme(colorScheme = dynamicColorScheme(LocalContext.current) ?: ColorScheme()) {
            AppScaffold { content() }
        }
    }
}
