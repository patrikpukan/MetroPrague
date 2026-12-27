package dev.pukan.metroprague.wear.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import androidx.compose.remote.creation.compose.action.RemoteAction
import androidx.compose.remote.creation.compose.action.rememberPendingIntentAction
import androidx.compose.remote.creation.compose.layout.RemoteAlignment
import androidx.compose.remote.creation.compose.layout.RemoteAllStatesLayout
import androidx.compose.remote.creation.compose.layout.RemoteArrangement
import androidx.compose.remote.creation.compose.layout.RemoteBox
import androidx.compose.remote.creation.compose.layout.RemoteColumn
import androidx.compose.remote.creation.compose.layout.RemoteComposable
import androidx.compose.remote.creation.compose.layout.RemoteRow
import androidx.compose.remote.creation.compose.modifier.RemoteModifier
import androidx.compose.remote.creation.compose.modifier.background
import androidx.compose.remote.creation.compose.modifier.clickable
import androidx.compose.remote.creation.compose.modifier.clip
import androidx.compose.remote.creation.compose.modifier.fillMaxSize
import androidx.compose.remote.creation.compose.modifier.fillMaxWidth
import androidx.compose.remote.creation.compose.modifier.padding
import androidx.compose.remote.creation.compose.modifier.size
import androidx.compose.remote.creation.compose.shapes.RemoteCircleShape
import androidx.compose.remote.creation.compose.state.RemoteInt
import androidx.compose.remote.creation.compose.state.RemoteString
import androidx.compose.remote.creation.compose.state.rc
import androidx.compose.remote.creation.compose.state.rdp
import androidx.compose.remote.creation.compose.state.rf
import androidx.compose.remote.creation.compose.state.ri
import androidx.compose.remote.creation.compose.state.rs
import androidx.compose.remote.creation.compose.text.RemoteTextAlign
import androidx.compose.remote.creation.compose.text.RemoteTextOverflow
import androidx.compose.runtime.Composable
import androidx.glance.wear.WearWidgetDocument
import androidx.wear.compose.remote.material3.RemoteMaterialTheme
import androidx.wear.compose.remote.material3.RemoteText
import dev.pukan.metroprague.wear.MainActivity
import dev.pukan.metroprague.wear.R
import dev.pukan.metroprague.wear.ui.color
import dev.pukan.metroprague.wear.ui.onColor
import dev.pukan.metroprague.wear.widget.WidgetDeparture.Status
import java.time.ZoneId

/** Draws [state], or a hint to add favorites when it is null. */
internal fun departureWidgetDocument(context: Context, state: WidgetState?, isLarge: Boolean): WearWidgetDocument {
    val resources = context.resources
    return WearWidgetDocument(
        background = {
            RemoteBox(
                RemoteModifier.fillMaxSize().background(RemoteMaterialTheme.colorScheme.surfaceContainer),
            )
        },
    ) {
        if (state == null) {
            Hint(resources.getString(R.string.widget_empty), openAppAction())
        } else {
            val elapsed = hostSecondsSince(state.createdAt.atZone(ZoneId.systemDefault()).toLocalTime())
            // One layout with three states, because the host draws nothing for nested state layouts.
            RemoteAllStatesLayout(
                currentState = elapsed.isLessThan(state.freshForSeconds.ri).select(state.liveLayout(elapsed), EXPIRED.ri),
                stateCount = 3,
                modifier = RemoteModifier.fillMaxSize(),
            ) { layout ->
                if (layout == EXPIRED) {
                    Departure(state, state.expiredTexts(resources), isTime = false, isLarge, refreshAction())
                } else {
                    Departure(state, state.liveTexts(elapsed, resources), layout == TIME, isLarge, openAppAction())
                }
            }
        }
    }
}

private const val EXPIRED = 0
private const val WORDS = 1
private const val TIME = 2

private class DepartureTexts(
    val direction: RemoteString,
    val next: RemoteString,
    val following: RemoteString?,
)

private fun WidgetState.expiredTexts(resources: Resources) = DepartureTexts(
    direction = resources.getString(R.string.direction_toward, terminusName).rs,
    next = resources.getString(R.string.departure_stale).rs,
    following = null,
)

/** Builds texts that the host evaluates every second, moving on as trains leave. */
private fun WidgetState.liveTexts(elapsed: RemoteInt, resources: Resources): DepartureTexts {
    val noService = resources.getString(R.string.departure_no_service)
    var direction = resources.getString(R.string.direction_toward, terminusName).rs
    var next = noService.rs
    var following = "".rs
    // From the last departure to the first: each one is shown until it leaves.
    departures.indices.reversed().forEach { index ->
        val departure = departures[index]
        val isShown = elapsed.isLessThanOrEqualTo(departure.shownUntil.ri)
        direction = isShown.select(resources.getString(R.string.direction_toward, departure.headsign).rs, direction)
        next = isShown.select(countdown(departure, elapsed, resources), next)
        following = isShown.select(
            departures.getOrNull(index + 1)?.let { minutes(it, elapsed, resources) } ?: "".rs,
            following,
        )
    }
    return DepartureTexts(direction, next, following)
}

/** [TIME] when the next departure is a time, which gets large digits, else [WORDS] such as "Cancelled". */
private fun WidgetState.liveLayout(elapsed: RemoteInt): RemoteInt =
    departures.reversed().fold(WORDS.ri) { layout, departure ->
        elapsed.isLessThanOrEqualTo(departure.shownUntil.ri)
            .select((if (departure.status == Status.Running) TIME else WORDS).ri, layout)
    }

private fun WidgetState.countdown(departure: WidgetDeparture, elapsed: RemoteInt, resources: Resources): RemoteString {
    fixedText(departure, resources)?.let { return it.rs }
    val remaining = departure.secondsUntil.ri - elapsed
    val seconds = remaining % 60
    val paddedSeconds = seconds.isLessThan(10.ri).select("0".rs + seconds.toRemoteString(), seconds.toRemoteString())
    return remaining.isLessThanOrEqualTo(0.ri).select(
        resources.getString(R.string.departure_now).rs,
        (remaining / 60).toRemoteString() + ":".rs + paddedSeconds,
    )
}

private fun WidgetState.minutes(departure: WidgetDeparture, elapsed: RemoteInt, resources: Resources): RemoteString {
    val prefix = resources.getString(R.string.departure_following, "").rs
    fixedText(departure, resources)?.let { return prefix + it.rs }
    val remaining = departure.secondsUntil.ri - elapsed
    // The host fills in the number, so split the unformatted text around its placeholder.
    val text = resources.getString(R.string.departure_in_minutes)
    val beforeMinutes = text.substringBefore("%1\$d")
    val afterMinutes = text.substringAfter("%1\$d")
    return prefix + remaining.isLessThan(60.ri).select(
        resources.getString(R.string.departure_now).rs,
        beforeMinutes.rs + (remaining / 60).toRemoteString() + afterMinutes.rs,
    )
}

/** The text of a departure that does not count down. */
private fun WidgetState.fixedText(departure: WidgetDeparture, resources: Resources): String? = when {
    departure.status == Status.Cancelled -> resources.getString(R.string.departure_cancelled)
    departure.status == Status.AtStation -> resources.getString(R.string.departure_at_station)
    departure.secondsUntil >= 60 * 60 -> {
        val time = createdAt.plusSeconds(departure.secondsUntil.toLong()).atZone(ZoneId.systemDefault())
        resources.getString(R.string.departure_at_time, time.hour, time.minute)
    }
    else -> null
}

@RemoteComposable
@Composable
private fun Departure(state: WidgetState, texts: DepartureTexts, isTime: Boolean, isLarge: Boolean, onClick: RemoteAction) {
    val modifier = RemoteModifier.fillMaxSize().clickable(onClick)
    RemoteColumn(
        modifier = modifier,
        verticalArrangement = RemoteArrangement.Center,
        horizontalAlignment = if (isLarge) RemoteAlignment.CenterHorizontally else RemoteAlignment.Start,
    ) {
        RemoteRow(
            horizontalArrangement = RemoteArrangement.spacedBy(6.rdp),
            verticalAlignment = RemoteAlignment.CenterVertically,
        ) {
            LineBadge(state)
            StationName(state)
        }
        if (isLarge || !isTime) {
            SecondaryText(texts.direction)
            NextText(texts, isTime, isLarge)
            if (isLarge) texts.following?.let { SecondaryText(it) }
        } else {
            RemoteRow(
                modifier = RemoteModifier.fillMaxWidth(),
                verticalAlignment = RemoteAlignment.CenterVertically,
            ) {
                // Padding, because the host does not subtract spacedBy from a weighted child.
                SecondaryText(texts.direction, RemoteModifier.weight(1f.rf).padding(end = 8.rdp))
                NextText(texts, isTime = true, isLarge = false)
            }
        }
    }
}

@RemoteComposable
@Composable
private fun LineBadge(state: WidgetState) {
    RemoteBox(
        modifier = RemoteModifier.size(24.rdp).clip(RemoteCircleShape).background(state.line.color.rc),
        contentAlignment = RemoteAlignment.Center,
    ) {
        RemoteText(
            text = state.line.name.rs,
            color = state.line.onColor.rc,
            style = RemoteMaterialTheme.typography.labelMedium,
        )
    }
}

@RemoteComposable
@Composable
private fun StationName(state: WidgetState) {
    RemoteText(
        text = state.stationName.rs,
        color = RemoteMaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = RemoteTextOverflow.Ellipsis,
        style = RemoteMaterialTheme.typography.titleSmall,
    )
}

@RemoteComposable
@Composable
private fun SecondaryText(text: RemoteString, modifier: RemoteModifier = RemoteModifier) {
    RemoteText(
        text = text,
        modifier = modifier,
        color = RemoteMaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = RemoteTextOverflow.Ellipsis,
        style = RemoteMaterialTheme.typography.bodySmall,
    )
}

@RemoteComposable
@Composable
private fun NextText(texts: DepartureTexts, isTime: Boolean, isLarge: Boolean) {
    RemoteText(
        text = texts.next,
        color = RemoteMaterialTheme.colorScheme.primary,
        maxLines = 1,
        textAlign = RemoteTextAlign.Center,
        style = when {
            !isTime -> RemoteMaterialTheme.typography.labelMedium
            isLarge -> RemoteMaterialTheme.typography.numeralMedium
            else -> RemoteMaterialTheme.typography.numeralExtraSmall
        },
    )
}

@RemoteComposable
@Composable
private fun Hint(text: String, onClick: RemoteAction) {
    RemoteBox(
        modifier = RemoteModifier.fillMaxSize().clickable(onClick),
        contentAlignment = RemoteAlignment.Center,
    ) {
        RemoteText(
            text = text.rs,
            modifier = RemoteModifier.fillMaxWidth(),
            color = RemoteMaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            textAlign = RemoteTextAlign.Center,
            style = RemoteMaterialTheme.typography.labelMedium,
        )
    }
}

@RemoteComposable
@Composable
private fun openAppAction(): RemoteAction = rememberPendingIntentAction { context ->
    PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

@RemoteComposable
@Composable
private fun refreshAction(): RemoteAction =
    rememberPendingIntentAction { RefreshWidgetReceiver.refreshIntent(it) }
