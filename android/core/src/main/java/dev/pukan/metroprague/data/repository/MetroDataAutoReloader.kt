package dev.pukan.metroprague.data.repository

import dev.pukan.metroprague.domain.repository.MetroDataRepository
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * Keeps the saved metro snapshot fresh while the app is visible.
 *
 * [run] reloads straight away when the saved data is missing or at least [RELOAD_INTERVAL_MILLIS]
 * old, then again each time it reaches that age. The caller decides when it runs (the activity
 * runs it only while started), so a backgrounded app never polls. A failed or skipped attempt also
 * waits a full interval, so errors and rate limits never cause a tight retry loop.
 */
@Singleton
class MetroDataAutoReloader @Inject constructor(
    private val repository: MetroDataRepository,
    private val clock: Clock,
) {
    // Survives activity recreation, so rotating the device does not trigger another attempt.
    private var lastAttemptMillis: Long? = null

    suspend fun run() {
        while (true) {
            val status = repository.status.first()
            if (!status.canReload) return

            val anchor = listOfNotNull(status.reloadedAtMillis, lastAttemptMillis).maxOrNull()
            val waitMillis = if (anchor == null) 0L else anchor + RELOAD_INTERVAL_MILLIS - clock.millis()
            if (waitMillis > 0) {
                delay(waitMillis)
            } else {
                // When the app opens on Home, a favorites refresh is usually running. Waiting for it
                // here keeps the wait tied to the visible app: leaving cancels it before anything is
                // recorded or downloaded, and the next start tries again at once.
                repository.awaitRefresh()
                // Recorded before the attempt: the download runs in the application scope and can
                // fail after this caller was cancelled (app backgrounded, rotation), and the next
                // start must still wait a full interval instead of retrying straight away.
                lastAttemptMillis = clock.millis()
                repository.reload()
            }
        }
    }

    companion object {
        /** Matches the five-minute board freshness limit. */
        const val RELOAD_INTERVAL_MILLIS = 5 * 60 * 1000L
    }
}
