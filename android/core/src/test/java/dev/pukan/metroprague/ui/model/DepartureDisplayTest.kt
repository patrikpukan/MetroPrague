package dev.pukan.metroprague.ui.model

import dev.pukan.metroprague.domain.model.Departure
import dev.pukan.metroprague.domain.model.Line
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DepartureDisplayTest {

    private val now = Instant.parse("2026-08-05T10:00:00Z")
    private val zone = ZoneId.of("Europe/Prague")

    @Test
    fun `null departure is no service`() {
        assertEquals(DepartureDisplay.NoService, null.toDisplay(now, zone))
    }

    @Test
    fun `canceled departure is cancelled`() {
        assertEquals(
            DepartureDisplay.Cancelled,
            departure(secondsFromNow = 300, isCanceled = true).toDisplay(now, zone),
        )
    }

    @Test
    fun `departure at stop is at station`() {
        assertEquals(
            DepartureDisplay.AtStation,
            departure(secondsFromNow = 300, isAtStop = true).toDisplay(now, zone),
        )
    }

    @Test
    fun `departure at 0 seconds or in the past is now`() {
        assertEquals(
            DepartureDisplay.Now,
            departure(secondsFromNow = 0).toDisplay(now, zone),
        )
        assertEquals(
            DepartureDisplay.Now,
            departure(secondsFromNow = -5).toDisplay(now, zone),
        )
    }

    @Test
    fun `departure under 1 minute shows 0 minutes and exact seconds`() {
        assertEquals(
            DepartureDisplay.Countdown(minutes = 0, seconds = 1),
            departure(secondsFromNow = 1).toDisplay(now, zone),
        )
        assertEquals(
            DepartureDisplay.Countdown(minutes = 0, seconds = 30),
            departure(secondsFromNow = 30).toDisplay(now, zone),
        )
        assertEquals(
            DepartureDisplay.Countdown(minutes = 0, seconds = 59),
            departure(secondsFromNow = 59).toDisplay(now, zone),
        )
    }

    @Test
    fun `departure under 60 minutes shows exact minutes and seconds`() {
        assertEquals(
            DepartureDisplay.Countdown(minutes = 25, seconds = 21),
            departure(secondsFromNow = 25 * 60 + 21).toDisplay(now, zone),
        )
        assertEquals(
            DepartureDisplay.Countdown(minutes = 5, seconds = 0),
            departure(secondsFromNow = 5 * 60).toDisplay(now, zone),
        )
        assertEquals(
            DepartureDisplay.Countdown(minutes = 59, seconds = 59),
            departure(secondsFromNow = 59 * 60 + 59).toDisplay(now, zone),
        )
    }

    @Test
    fun `departure 90 minutes away is local time`() {
        assertEquals(
            DepartureDisplay.AtTime(hour = 13, minute = 30),
            departure(secondsFromNow = 90 * 60).toDisplay(now, zone),
        )
    }

    @Test
    fun `departure exactly 60 minutes away is local time`() {
        assertEquals(
            DepartureDisplay.AtTime(hour = 13, minute = 0),
            departure(secondsFromNow = 60 * 60).toDisplay(now, zone),
        )
    }

    @Test
    fun `following departure formats whole minutes without seconds`() {
        assertEquals(
            FollowingDepartureDisplay.InMinutes(2),
            departure(secondsFromNow = 2 * 60 + 45).toFollowingDisplay(now, zone),
        )
        assertEquals(
            FollowingDepartureDisplay.Now,
            departure(secondsFromNow = 45).toFollowingDisplay(now, zone),
        )
        assertEquals(
            FollowingDepartureDisplay.AtTime(hour = 13, minute = 30),
            departure(secondsFromNow = 90 * 60).toFollowingDisplay(now, zone),
        )
        assertEquals(
            FollowingDepartureDisplay.AtStation,
            departure(secondsFromNow = 120, isAtStop = true).toFollowingDisplay(now, zone),
        )
        assertEquals(
            FollowingDepartureDisplay.Cancelled,
            departure(secondsFromNow = 120, isCanceled = true).toFollowingDisplay(now, zone),
        )
    }

    private fun departure(
        secondsFromNow: Long,
        isAtStop: Boolean = false,
        isCanceled: Boolean = false,
    ) = Departure(
        tripId = "trip",
        line = Line.A,
        headsign = "Depo Hostivař",
        scheduled = now.plusSeconds(secondsFromNow),
        predicted = null,
        delaySeconds = null,
        isAtStop = isAtStop,
        isCanceled = isCanceled,
    )
}
