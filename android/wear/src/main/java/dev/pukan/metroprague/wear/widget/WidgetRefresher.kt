package dev.pukan.metroprague.wear.widget

import android.app.AlarmManager
import android.content.Context
import android.os.SystemClock
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pukan.metroprague.di.ApplicationScope
import dev.pukan.metroprague.domain.repository.DepartureRepository
import dev.pukan.metroprague.wear.data.StationDownloader
import dev.pukan.metroprague.wear.data.WidgetStationRepository
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Sends new documents to the widget. Nothing here runs on a schedule: a refresh follows a tap, a
 * request from the system, or something the app did anyway.
 */
@Singleton
class WidgetRefresher @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val widget: DepartureWidget,
    private val widgetStationRepository: WidgetStationRepository,
    private val departureRepository: DepartureRepository,
    private val stationDownloader: StationDownloader,
    private val clock: Clock,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    // One push at a time, so an older document never replaces a newer one.
    private val pushMutex = Mutex()

    /**
     * The last download or redraw per station. The system asks for the widget again after a redraw, and that
     * request looks like any other. Without this, each expiry would start a download and so the next expiry.
     */
    private val lastDownloads = mutableMapOf<String, Instant>()

    /** Redraws the widget from saved data, and downloads newer data if that is old. */
    fun push(): Job = scope.launch { pushNow() }

    /** Redraws the widget from saved data only: after a download, or when its board expired. */
    fun pushWithoutDownload(): Job = scope.launch {
        widgetStationRepository.choice.first().selected?.let { markDownload(it.station.id) }
        pushNow()
    }

    /**
     * Downloads the widget station's board, then redraws the widget even when that failed. The job ends in
     * time for a broadcast receiver; a slower download goes on and redraws the widget when it is done.
     */
    fun refresh(): Job = scope.launch {
        val station = widgetStationRepository.choice.first().selected?.station
        if (station != null) {
            markDownload(station.id)
            val download = scope.launch { stationDownloader.download(setOf(station.id)) }
            if (withTimeoutOrNull(RECEIVER_WAIT_MILLIS) { download.join() } == null) {
                scope.launch {
                    download.join()
                    pushNow()
                }
                return@launch
            }
        }
        pushNow()
    }

    /**
     * Replaces [state] with an expired document some time after it expires. The host already shows it as
     * expired, but its clock starts again every day, so the same document would look fresh 24 hours later.
     *
     * The alarm does not wake the watch: it waits until the watch is awake anyway.
     */
    fun scheduleExpiry(state: WidgetState) {
        if (state.freshForSeconds == 0) return
        alarmManager.set(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + (state.freshForSeconds + 1) * 1_000L,
            RefreshWidgetReceiver.expiryIntent(context),
        )
    }

    /** Downloads the board after the system asked for the widget, and redraws it if it is newer. */
    fun refreshIfOld(stationId: String) {
        if (!markDownload(stationId, onlyIfOld = true)) return
        scope.launch {
            val before = fetchedAt(stationId)
            if (before.isYoungerThan(AUTOMATIC_REFRESH_INTERVAL, Instant.now(clock))) return@launch
            stationDownloader.download(setOf(stationId))
            if (fetchedAt(stationId) != before) pushNow()
        }
    }

    /** Returns false, and changes nothing, when [onlyIfOld] is set and the last download is recent. */
    private fun markDownload(stationId: String, onlyIfOld: Boolean = false): Boolean = synchronized(lastDownloads) {
        val now = Instant.now(clock)
        if (onlyIfOld && lastDownloads[stationId].isYoungerThan(AUTOMATIC_REFRESH_INTERVAL, now)) return false
        lastDownloads[stationId] = now
        true
    }

    private suspend fun fetchedAt(stationId: String): Instant? =
        departureRepository.getDepartureBoard(stationId).first().fetchedAt

    private suspend fun pushNow() = pushMutex.withLock {
        try {
            widget.triggerUpdateAll(context)
        } catch (exception: Exception) {
            // Glance reports a timeout as a cancellation; only a real one may stop the caller.
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Could not update the widget", exception)
        }
    }

    private fun Instant?.isYoungerThan(age: Duration, now: Instant): Boolean =
        this != null && Duration.between(this, now).let { !it.isNegative && it < age }

    private companion object {
        const val TAG = "WidgetRefresher"
        const val RECEIVER_WAIT_MILLIS = 20_000L
        val AUTOMATIC_REFRESH_INTERVAL: Duration = Duration.ofSeconds(60)
    }
}
