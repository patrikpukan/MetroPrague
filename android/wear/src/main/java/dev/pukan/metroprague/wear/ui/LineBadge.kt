package dev.pukan.metroprague.wear.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import dev.pukan.metroprague.domain.model.Line
import dev.pukan.metroprague.wear.R

@Composable
fun LineBadge(line: Line, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.line_label, line.name)
    Box(
        modifier = modifier
            // Grows with the font size, so the letter always fits.
            .size(with(LocalDensity.current) { 20.sp.toDp() })
            .background(line.color, CircleShape)
            .clearAndSetSemantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = line.name, color = line.onColor, style = MaterialTheme.typography.labelMedium)
    }
}
