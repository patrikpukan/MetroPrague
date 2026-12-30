package dev.pukan.metroprague.wear.widget

import dev.pukan.metroprague.domain.model.Departure
import dev.pukan.metroprague.domain.model.DepartureBoard
import dev.pukan.metroprague.domain.model.Direction
import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.domain.model.Line
import dev.pukan.metroprague.domain.model.ResolvedFavorite
import dev.pukan.metroprague.domain.model.Station
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetStateTest {
    private val now = Instant.parse("2026-08-05T10:00:00Z")
    private val favorite = ResolvedFavorite(
        key = FavoriteKey("muzeum", Line.A, "depo-hostivar"),
        station = Station("muzeum", "Muzeum", emptyList()),
        direction = Direction(Line.A, "depo-hostivar", "Depo Hostivař"),
    )

    @Test
    fun `carries the departures needed until the board expires and the following one`() {
        val state = favorite.widgetState(board(fetchedSecondsAgo = 60, 30, 150, 239, 400, 600, 900), now)

        assertEquals(240, state.freshForSeconds)
        assertEquals(listOf(30, 150, 239, 400, 600), state.departures.map { it.secondsUntil })
    }

    @Test
    fun `an expired or missing board is never fresh`() {
        assertEquals(0, favorite.widgetState(board(fetchedSecondsAgo = 300, 60).copy(isStale = true), now).freshForSeconds)
        assertEquals(0, favorite.widgetState(DepartureBoard("muzeum", emptyList()), now).freshForSeconds)
        assertEquals(1, favorite.widgetState(board(fetchedSecondsAgo = 299, 60), now).freshForSeconds)
    }

    @Test
    fun `other directions and repeated trips are left out`() {
        val board = board(fetchedSecondsAgo = 0, 60, 120)
        val other = board.departures.first().copy(tripId = "other", directionTerminusStationId = "nemocnice-motol")

        val state = favorite.widgetState(
            board.copy(departures = listOf(other, board.departures[0]) + board.departures),
            now,
        )

        assertEquals(listOf(60, 120), state.departures.map { it.secondsUntil })
    }

    @Test
    fun `a train at the platform stays for a normal stop`() {
        val board = board(fetchedSecondsAgo = 0, -5)
        val departure = favorite.widgetState(
            board.copy(departures = board.departures.map { it.copy(isAtStop = true) }),
            now,
        ).departures.single()

        assertEquals(WidgetDeparture.Status.AtStation, departure.status)
        assertEquals(20, departure.shownUntil)
    }

    @Test
    fun `a redraw does not bring back a train that has left`() {
        val board = board(fetchedSecondsAgo = 120, -125, 90)
        val departures = board.departures.mapIndexed { index, it -> it.copy(isAtStop = index == 0) }

        val state = favorite.widgetState(board.copy(departures = departures), now)

        assertEquals(listOf(90), state.departures.map { it.secondsUntil })
    }

    private fun board(fetchedSecondsAgo: Long, vararg departures: Long) = DepartureBoard(
        stationId = "muzeum",
        departures = departures.map { seconds ->
            Departure(
                tripId = "trip-$seconds",
                line = Line.A,
                headsign = "Depo Hostivař",
                scheduled = now.plusSeconds(seconds),
                predicted = null,
                delaySeconds = null,
                isAtStop = false,
                isCanceled = false,
                directionTerminusStationId = "depo-hostivar",
            )
        },
        fetchedAt = now.minusSeconds(fetchedSecondsAgo),
    )
}
