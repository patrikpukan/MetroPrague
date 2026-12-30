package dev.pukan.metroprague.wear.data

import dev.pukan.metroprague.domain.repository.MetroDataRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Downloads departure boards one request at a time. The repository ignores a refresh while another one
 * runs, so without this a widget download would make the app skip its own stations.
 */
@Singleton
class StationDownloader @Inject constructor(
    private val metroDataRepository: MetroDataRepository,
) {
    private val mutex = Mutex()

    suspend fun download(stationIds: Set<String>) = mutex.withLock {
        metroDataRepository.refreshStations(stationIds)
    }
}
