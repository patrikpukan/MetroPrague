package dev.pukan.metroprague.wear.widget

import dev.pukan.metroprague.domain.model.DepartureBoard
import dev.pukan.metroprague.domain.model.Line
import dev.pukan.metroprague.domain.model.ResolvedFavorite
import dev.pukan.metroprague.domain.model.forDirection
import java.time.Duration
import java.time.Instant

/** What one widget document shows. All times are whole seconds after [createdAt]. */
data class WidgetState(
    val createdAt: Instant,
    val stationName: String,
    val line: Line,
    val terminusName: String,
    /** When the board expires; 0 when there is nothing fresh to show. */
    val freshForSeconds: Int,
    val departures: List<WidgetDeparture>,
)

data class WidgetDeparture(
    val secondsUntil: Int,
    val headsign: String,
    val status: Status = Status.Running,
    /** The widget moves on to the next departure after this second. */
    val shownUntil: Int = secondsUntil,
) {
    enum class Status { Running, AtStation, Cancelled }
}

/**
 * The widget is drawn by the system from a document that the app may not replace for hours. So the
 * document carries every departure it can need until the board expires, and its own expiry time.
 */
fun ResolvedFavorite.widgetState(board: DepartureBoard, now: Instant): WidgetState {
    val fetchedAt = board.fetchedAt
    val freshForSeconds = if (board.isStale || board.isUnavailable || fetchedAt == null) {
        0
    } else {
        (BOARD_FRESH_SECONDS - Duration.between(fetchedAt, now).seconds).toInt().coerceIn(0, BOARD_FRESH_SECONDS)
    }
    // Counted from the download that saw the train, so a later document does not bring it back.
    val stopEnds = Duration.between(now, fetchedAt ?: now).seconds.toInt() + AT_STATION_SECONDS
    val departures = board.forDirection(direction).distinctBy { it.tripId }.map { departure ->
        val secondsUntil = Duration.between(now, departure.effectiveTime).seconds.toInt()
        WidgetDeparture(
            secondsUntil = secondsUntil,
            headsign = departure.headsign,
            status = when {
                departure.isCanceled -> WidgetDeparture.Status.Cancelled
                departure.isAtStop -> WidgetDeparture.Status.AtStation
                else -> WidgetDeparture.Status.Running
            },
            shownUntil = if (departure.isAtStop) maxOf(secondsUntil, stopEnds) else secondsUntil,
        )
    }.filter { it.shownUntil >= 0 }
    // Everything that leaves while the board is fresh, plus the two shown when it expires.
    val needed = departures.count { it.shownUntil < freshForSeconds } + 2
    return WidgetState(
        createdAt = now,
        stationName = station.name,
        line = direction.line,
        terminusName = direction.terminusName,
        freshForSeconds = freshForSeconds,
        departures = departures.take(needed),
    )
}

/** A document is not updated when the train leaves, so assume a normal stop. */
private const val AT_STATION_SECONDS = 20

/** Matches the five-minute rule in docs/product/features/metro-data-sync.md. */
private const val BOARD_FRESH_SECONDS = 300
