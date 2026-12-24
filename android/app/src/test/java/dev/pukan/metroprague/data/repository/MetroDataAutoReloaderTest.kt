package dev.pukan.metroprague.data.repository

import dev.pukan.metroprague.data.repository.MetroDataAutoReloader.Companion.RELOAD_INTERVAL_MILLIS
import dev.pukan.metroprague.domain.repository.MetroDataRepository
import dev.pukan.metroprague.domain.repository.MetroDataStatus
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MetroDataAutoReloaderTest {

    private class VirtualClock(private val scope: TestScope) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = this
        override fun instant(): Instant = Instant.ofEpochMilli(START_MILLIS + scope.testScheduler.currentTime)
    }

    private class FakeRepository(
        private val clock: Clock,
        initial: MetroDataStatus,
        private val succeeds: Boolean = true,
        private val hangs: Boolean = false,
    ) : MetroDataRepository {
        val reloadTimes = mutableListOf<Long>()
        var refresh: CompletableDeferred<Unit>? = null
        override suspend fun awaitRefresh() {
            refresh?.await()
        }
        override val status = MutableStateFlow(initial)
        override suspend fun reload() {
            reloadTimes += clock.millis()
            if (hangs) awaitCancellation()
            if (succeeds) status.value = status.value.copy(reloadedAtMillis = clock.millis())
        }
    }

    @Test
    fun `reloads immediately without saved data and then every five minutes`() = runTest {
        val clock = VirtualClock(this)
        val repository = FakeRepository(clock, MetroDataStatus(canReload = true))
        val job = launch { MetroDataAutoReloader(repository, clock).run() }

        runCurrent()
        assertEquals(listOf(START_MILLIS), repository.reloadTimes)

        advanceTimeBy(RELOAD_INTERVAL_MILLIS - 1)
        assertEquals(1, repository.reloadTimes.size)

        advanceTimeBy(1)
        runCurrent()
        advanceTimeBy(RELOAD_INTERVAL_MILLIS)
        runCurrent()
        assertEquals(
            listOf(START_MILLIS, START_MILLIS + RELOAD_INTERVAL_MILLIS, START_MILLIS + 2 * RELOAD_INTERVAL_MILLIS),
            repository.reloadTimes,
        )
        job.cancel()
    }

    @Test
    fun `fresh saved data waits until it is five minutes old`() = runTest {
        val clock = VirtualClock(this)
        val savedTwoMinutesAgo = START_MILLIS - 2 * 60_000L
        val repository = FakeRepository(
            clock,
            MetroDataStatus(canReload = true, reloadedAtMillis = savedTwoMinutesAgo),
        )
        val job = launch { MetroDataAutoReloader(repository, clock).run() }

        runCurrent()
        assertEquals(emptyList<Long>(), repository.reloadTimes)

        advanceTimeBy(3 * 60_000L)
        runCurrent()
        assertEquals(listOf(savedTwoMinutesAgo + RELOAD_INTERVAL_MILLIS), repository.reloadTimes)
        job.cancel()
    }

    @Test
    fun `failed reload waits a full interval before retrying`() = runTest {
        val clock = VirtualClock(this)
        val repository = FakeRepository(clock, MetroDataStatus(canReload = true), succeeds = false)
        val job = launch { MetroDataAutoReloader(repository, clock).run() }

        runCurrent()
        advanceTimeBy(RELOAD_INTERVAL_MILLIS - 1)
        assertEquals(1, repository.reloadTimes.size)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(START_MILLIS, START_MILLIS + RELOAD_INTERVAL_MILLIS), repository.reloadTimes)
        job.cancel()
    }

    @Test
    fun `attempt cancelled by leaving the app still waits a full interval on return`() = runTest {
        val clock = VirtualClock(this)
        val repository = FakeRepository(clock, MetroDataStatus(canReload = true), hangs = true)
        val reloader = MetroDataAutoReloader(repository, clock)

        // The app goes to the background while the download is still running; it later fails.
        val firstVisit = launch { reloader.run() }
        runCurrent()
        firstVisit.cancel()
        advanceTimeBy(60_000L)

        // Returning within the interval must not start another full download.
        val secondVisit = launch { reloader.run() }
        runCurrent()
        assertEquals(listOf(START_MILLIS), repository.reloadTimes)

        advanceTimeBy(RELOAD_INTERVAL_MILLIS - 60_000L)
        runCurrent()
        assertEquals(listOf(START_MILLIS, START_MILLIS + RELOAD_INTERVAL_MILLIS), repository.reloadTimes)
        secondVisit.cancel()
    }

    @Test
    fun `leaving the app while a refresh runs starts no reload until the next visit`() = runTest {
        val clock = VirtualClock(this)
        val repository = FakeRepository(clock, MetroDataStatus(canReload = true))
        val refresh = CompletableDeferred<Unit>()
        repository.refresh = refresh
        val reloader = MetroDataAutoReloader(repository, clock)

        val firstVisit = launch { reloader.run() }
        runCurrent()
        firstVisit.cancel()
        refresh.complete(Unit)
        advanceTimeBy(10_000L)
        assertEquals(emptyList<Long>(), repository.reloadTimes)

        // Nothing was attempted, so returning reloads at once.
        val secondVisit = launch { reloader.run() }
        runCurrent()
        assertEquals(listOf(START_MILLIS + 10_000L), repository.reloadTimes)
        secondVisit.cancel()
    }

    @Test
    fun `does nothing when live data is unavailable`() = runTest {
        val clock = VirtualClock(this)
        val repository = FakeRepository(clock, MetroDataStatus(canReload = false))

        MetroDataAutoReloader(repository, clock).run()

        assertEquals(emptyList<Long>(), repository.reloadTimes)
    }

    private companion object {
        const val START_MILLIS = 1_800_000_000_000L
    }
}
