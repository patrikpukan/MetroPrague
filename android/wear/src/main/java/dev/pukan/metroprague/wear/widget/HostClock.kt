package dev.pukan.metroprague.wear.widget

import androidx.compose.remote.creation.compose.state.RemoteInt
import androidx.compose.remote.creation.compose.state.RemoteTimeVariables
import java.time.LocalTime

private const val DAY_SECONDS = 24 * 60 * 60

/**
 * The seconds since [createdAt], read from the clock of the process that draws the widget, so the
 * countdown runs without the app. It ticks once a second and only while the widget is drawn.
 *
 * The Wear OS 7.1 host reports 0 for the day, year and UTC offset, so this uses the local time of
 * day only. It therefore starts again after 24 hours. A clock set back gives a large value, which
 * counts as expired.
 */
internal fun hostSecondsSince(createdAt: LocalTime): RemoteInt {
    val hostSecondOfDay = RemoteTimeVariables.minuteOfDay * 60 + RemoteTimeVariables.secondOfHour % 60
    // The added day keeps the value positive across midnight.
    return (hostSecondOfDay + (DAY_SECONDS - createdAt.toSecondOfDay())) % DAY_SECONDS
}
