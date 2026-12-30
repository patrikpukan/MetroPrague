package dev.pukan.metroprague.ui.model

import dev.pukan.metroprague.domain.model.Departure
import dev.pukan.metroprague.domain.model.DepartureBoard
import dev.pukan.metroprague.domain.model.Direction
import dev.pukan.metroprague.domain.model.forDirection
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

sealed interface DepartureDisplay {
    data object NoService : DepartureDisplay
    data object Unavailable : DepartureDisplay
    data object Stale : DepartureDisplay
    data object Cancelled : DepartureDisplay
    data object AtStation : DepartureDisplay
    data object Now : DepartureDisplay
    data class Countdown(val minutes: Int, val seconds: Int) : DepartureDisplay
    data class AtTime(val hour: Int, val minute: Int) : DepartureDisplay
}

fun Departure?.toDisplay(now: Instant, zone: ZoneId): DepartureDisplay {
    if (this == null) return DepartureDisplay.NoService
    if (isCanceled) return DepartureDisplay.Cancelled
    if (isAtStop) return DepartureDisplay.AtStation

    val secondsUntilDeparture = Duration.between(now, effectiveTime).seconds
    if (secondsUntilDeparture <= 0) return DepartureDisplay.Now
    if (secondsUntilDeparture < 60 * 60) {
        return DepartureDisplay.Countdown(
            minutes = (secondsUntilDeparture / 60).toInt(),
            seconds = (secondsUntilDeparture % 60).toInt(),
        )
    }

    val localDeparture = effectiveTime.atZone(zone)
    return DepartureDisplay.AtTime(
        hour = localDeparture.hour,
        minute = localDeparture.minute,
    )
}

sealed interface FollowingDepartureDisplay {
    data object Cancelled : FollowingDepartureDisplay
    data object AtStation : FollowingDepartureDisplay
    data object Now : FollowingDepartureDisplay
    data class InMinutes(val minutes: Int) : FollowingDepartureDisplay
    data class AtTime(val hour: Int, val minute: Int) : FollowingDepartureDisplay
}

fun Departure.toFollowingDisplay(now: Instant, zone: ZoneId): FollowingDepartureDisplay {
    if (isCanceled) return FollowingDepartureDisplay.Cancelled
    if (isAtStop) return FollowingDepartureDisplay.AtStation

    val secondsUntilDeparture = Duration.between(now, effectiveTime).seconds
    if (secondsUntilDeparture < 60) return FollowingDepartureDisplay.Now
    if (secondsUntilDeparture < 60 * 60) {
        return FollowingDepartureDisplay.InMinutes((secondsUntilDeparture / 60).toInt())
    }

    val localDeparture = effectiveTime.atZone(zone)
    return FollowingDepartureDisplay.AtTime(
        hour = localDeparture.hour,
        minute = localDeparture.minute,
    )
}

/** What a favorite shows for its direction: the next departure and, on a fresh board, the one after. */
data class NextDepartures(
    val next: DepartureDisplay,
    val following: FollowingDepartureDisplay? = null,
    /** The next train's own destination, which differs from the terminus for a short-turn trip. */
    val headsign: String? = null,
)

fun DepartureBoard.nextDepartures(direction: Direction, now: Instant, zone: ZoneId): NextDepartures {
    val matching = forDirection(direction).distinctBy { it.tripId }
    val first = matching.firstOrNull()
    return when {
        isStale -> NextDepartures(DepartureDisplay.Stale, headsign = first?.headsign)
        isUnavailable -> NextDepartures(DepartureDisplay.Unavailable, headsign = first?.headsign)
        else -> NextDepartures(
            next = first.toDisplay(now, zone),
            following = matching.getOrNull(1)?.toFollowingDisplay(now, zone),
            headsign = first?.headsign,
        )
    }
}
