package dev.pukan.metroprague.wear.ui

import android.content.res.Resources
import dev.pukan.metroprague.ui.model.DepartureDisplay
import dev.pukan.metroprague.ui.model.FollowingDepartureDisplay
import dev.pukan.metroprague.wear.R

fun DepartureDisplay.text(resources: Resources): String = when (this) {
    DepartureDisplay.NoService -> resources.getString(R.string.departure_no_service)
    DepartureDisplay.Unavailable -> resources.getString(R.string.departure_unavailable)
    DepartureDisplay.Stale -> resources.getString(R.string.departure_stale)
    DepartureDisplay.Cancelled -> resources.getString(R.string.departure_cancelled)
    DepartureDisplay.AtStation -> resources.getString(R.string.departure_at_station)
    DepartureDisplay.Now -> resources.getString(R.string.departure_now)
    is DepartureDisplay.Countdown -> resources.getString(R.string.departure_countdown, minutes, seconds)
    is DepartureDisplay.AtTime -> resources.getString(R.string.departure_at_time, hour, minute)
}

/** The always-on display updates about once a minute, so it shows no seconds. */
fun DepartureDisplay.ambientText(resources: Resources): String = when (this) {
    is DepartureDisplay.Countdown -> if (minutes == 0) {
        resources.getString(R.string.departure_now)
    } else {
        resources.getString(R.string.departure_in_minutes, minutes)
    }
    else -> text(resources)
}

fun FollowingDepartureDisplay.text(resources: Resources): String = when (this) {
    FollowingDepartureDisplay.Cancelled -> resources.getString(R.string.departure_cancelled)
    FollowingDepartureDisplay.AtStation -> resources.getString(R.string.departure_at_station)
    FollowingDepartureDisplay.Now -> resources.getString(R.string.departure_now)
    is FollowingDepartureDisplay.InMinutes -> resources.getString(R.string.departure_in_minutes, minutes)
    is FollowingDepartureDisplay.AtTime -> resources.getString(R.string.departure_at_time, hour, minute)
}
