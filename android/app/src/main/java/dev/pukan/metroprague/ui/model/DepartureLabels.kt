package dev.pukan.metroprague.ui.model

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.pukan.metroprague.R

@Composable
internal fun DepartureDisplay.label(): String = when (this) {
    DepartureDisplay.NoService -> stringResource(R.string.departure_no_service)
    DepartureDisplay.Unavailable -> stringResource(R.string.departure_unavailable)
    DepartureDisplay.Stale -> stringResource(R.string.departure_stale)
    DepartureDisplay.Cancelled -> stringResource(R.string.departure_cancelled)
    DepartureDisplay.AtStation -> stringResource(R.string.departure_at_station)
    DepartureDisplay.Now -> stringResource(R.string.departure_now)
    is DepartureDisplay.Countdown -> stringResource(R.string.departure_countdown, minutes, seconds)
    is DepartureDisplay.AtTime -> stringResource(R.string.departure_at_time, hour, minute)
}

@Composable
internal fun FollowingDepartureDisplay.label(): String = when (this) {
    FollowingDepartureDisplay.Cancelled -> stringResource(R.string.departure_cancelled)
    FollowingDepartureDisplay.AtStation -> stringResource(R.string.departure_at_station)
    FollowingDepartureDisplay.Now -> stringResource(R.string.departure_now)
    is FollowingDepartureDisplay.InMinutes -> stringResource(R.string.departure_in_minutes, minutes)
    is FollowingDepartureDisplay.AtTime -> stringResource(R.string.departure_at_time, hour, minute)
}
