package dev.pukan.metroprague.ui.screens.search

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.pukan.metroprague.R
import dev.pukan.metroprague.domain.model.Line

/**
 * Single-select connected button group for the line filter. A selected line fills with its own
 * line color; unselected lines show the color as a small dot.
 *
 * Unselected lines show only their letter so all four buttons fit on narrow screens; the selected
 * line widens and spells out "Line A". Screen readers always hear the full "Line A" name.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LineFilterButtonGroup(
    selectedLine: Line?,
    onLineFilterChange: (Line?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.testTag("LineFilterButtonGroup"),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        LineFilterButton(
            checked = selectedLine == null,
            onClick = { onLineFilterChange(null) },
            shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
            colors = ToggleButtonDefaults.toggleButtonColors(),
            label = stringResource(R.string.search_filter_all),
            accessibilityLabel = stringResource(R.string.search_filter_all),
            testTag = "LineFilter_All",
            dotColor = null,
        )
        Line.entries.forEachIndexed { index, line ->
            val lineColor = Color(line.colorHex)
            LineFilterButton(
                checked = selectedLine == line,
                onClick = { onLineFilterChange(line) },
                shapes = if (index == Line.entries.lastIndex) {
                    ButtonGroupDefaults.connectedTrailingButtonShapes()
                } else {
                    ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.toggleButtonColors(
                    checkedContainerColor = lineColor,
                    checkedContentColor = line.contentColor(),
                ),
                label = if (selectedLine == line) {
                    stringResource(R.string.search_filter_line, line.name)
                } else {
                    line.name
                },
                accessibilityLabel = stringResource(R.string.search_filter_line, line.name),
                expandsWhenChecked = true,
                testTag = "LineFilter_${line.name}",
                dotColor = lineColor,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RowScope.LineFilterButton(
    checked: Boolean,
    onClick: () -> Unit,
    shapes: ToggleButtonShapes,
    colors: ToggleButtonColors,
    label: String,
    accessibilityLabel: String,
    testTag: String,
    dotColor: Color?,
    expandsWhenChecked: Boolean = false,
) {
    // The group shares its width by weight; animating the weight lets the selected line grow and
    // its neighbors shrink together with the expressive spatial spring.
    val weight by animateFloatAsState(
        targetValue = if (expandsWhenChecked && checked) SELECTED_LINE_WEIGHT else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "lineFilterWeight",
    )
    ToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        shapes = shapes,
        colors = colors,
        modifier = Modifier
            .weight(weight.coerceAtLeast(MIN_WEIGHT))
            .testTag(testTag)
            .semantics {
                role = Role.RadioButton
                contentDescription = accessibilityLabel
            },
    ) {
        if (dotColor != null && !checked) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(dotColor, CircleShape)
                    .align(Alignment.CenterVertically),
            )
            Spacer(Modifier.size(6.dp))
        }
        val labelFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        AnimatedContent(
            targetState = label,
            transitionSpec = { fadeIn(labelFadeSpec) togetherWith fadeOut(labelFadeSpec) },
            label = "lineFilterLabel",
        ) { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

private const val SELECTED_LINE_WEIGHT = 1.7f
private const val MIN_WEIGHT = 0.5f

/** Black reads at 4.5:1 or better on the green A and yellow B; white does on the red C. */
private fun Line.contentColor(): Color = when (this) {
    Line.A, Line.B -> Color.Black
    Line.C -> Color.White
}
