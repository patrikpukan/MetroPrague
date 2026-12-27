package dev.pukan.metroprague.data.repository

import dev.pukan.metroprague.data.golemio.GolemioBoardService
import dev.pukan.metroprague.data.golemio.GolemioCatalogueLoader
import dev.pukan.metroprague.data.golemio.GolemioDepartureBoardParser
import dev.pukan.metroprague.data.golemio.GolemioHttpException
import dev.pukan.metroprague.data.golemio.MetroDataSnapshot
import dev.pukan.metroprague.data.golemio.MetroPlatformFallbacks
import dev.pukan.metroprague.data.golemio.MetroSnapshotStore
import dev.pukan.metroprague.data.golemio.SavedDepartureBoard
import dev.pukan.metroprague.di.ApplicationScope
import dev.pukan.metroprague.di.LiveDeparturesConfig
import dev.pukan.metroprague.domain.repository.MetroDataRepository
import dev.pukan.metroprague.domain.repository.MetroDataStatus
import dev.pukan.metroprague.domain.repository.MetroReloadError
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class GolemioMetroDataRepository @Inject constructor(
    private val store: MetroSnapshotStore,
    private val loader: GolemioCatalogueLoader,
    private val boards: GolemioBoardService,
    private val parser: GolemioDepartureBoardParser,
    private val clock: Clock,
    private val config: LiveDeparturesConfig,
    @param:ApplicationScope private val scope: CoroutineScope,
) : MetroDataRepository {
    // Held from the reload request until it ends, so duplicate reloads are ignored.
    private val reloadMutex = Mutex()

    // Held while either a reload or a favorites refresh downloads.
    private val syncMutex = Mutex()
    private val progress = MutableStateFlow(MetroDataStatus(canReload = config.useLiveDepartures))

    override val status = combine(store.data, progress) { saved, current ->
        current.copy(
            stationCount = saved.catalogue?.stations?.size ?: 0,
            departureCount = saved.departureCount,
            reloadedAtMillis = saved.reloadedAtMillis,
        )
    }

    override suspend fun reload() {
        if (!config.useLiveDepartures || !reloadMutex.tryLock()) return
        progress.value = MetroDataStatus(canReload = true, isReloading = true)
        // Owned by the app scope so leaving Settings does not discard a reload in progress.
        // Cancelling the caller only stops waiting; the lock is released when the work itself ends.
        // Wait for a running favorites refresh instead of dropping the request. Automatic reloads
        // call awaitRefresh first, so leaving the app during that wait does not queue one here.
        val job = scope.launch(Dispatchers.IO) { syncMutex.withLock { download() } }
        job.invokeOnCompletion {
            progress.update { it.copy(isReloading = false) }
            reloadMutex.unlock()
        }
        job.join()
    }

    override suspend fun awaitRefresh() {
        // A reload also holds the lock, but it is not a refresh.
        if (!reloadMutex.isLocked) syncMutex.withLock { }
    }

    override suspend fun refreshStations(stationIds: Set<String>) {
        if (!config.useLiveDepartures || stationIds.isEmpty()) return
        if (reloadMutex.isLocked || !syncMutex.tryLock()) return
        try {
            withContext(Dispatchers.IO) {
                val snapshot = store.data.first()
                val nowMillis = clock.millis()
                val stationsToRefresh = stationIds.filter { stationId ->
                    val existing = snapshot.boards[stationId]
                    existing == null ||
                        (nowMillis - existing.fetchedAtMillis) !in 0 until STATION_REFRESH_COOLDOWN_MILLIS
                }
                if (stationsToRefresh.isEmpty()) return@withContext

                val effectiveCatalogue = snapshot.catalogue ?: MetroPlatformFallbacks.fallbackCatalogue
                val updatedBoards = linkedMapOf<String, SavedDepartureBoard>()
                for (stationId in stationsToRefresh) {
                    val ids = snapshot.catalogue?.platforms
                        ?.filter { it.stationId == stationId }
                        ?.map { it.id }
                        ?.takeIf { it.isNotEmpty() }
                        ?: MetroPlatformFallbacks.stopIdsFor(stationId)
                    if (ids.isEmpty()) continue

                    try {
                        val response = boards.getDepartures(ids)
                        parser.parse(stationId, response, effectiveCatalogue)
                        updatedBoards[stationId] = SavedDepartureBoard(response, clock.millis())
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (exception: GolemioHttpException) {
                        if (exception.statusCode in setOf(401, 403, 429)) break
                    } catch (_: Exception) {
                        // Keep any previously saved board for this station untouched.
                    }
                }

                if (updatedBoards.isNotEmpty()) {
                    store.update { current ->
                        val mergedBoards = current.boards.toMutableMap()
                        updatedBoards.forEach { (stationId, board) ->
                            val existing = mergedBoards[stationId]
                            if (existing == null || existing.fetchedAtMillis < board.fetchedAtMillis) {
                                mergedBoards[stationId] = board
                            }
                        }
                        val effective = current.catalogue ?: MetroPlatformFallbacks.fallbackCatalogue
                        val totalDepartures = mergedBoards.entries.sumOf { (id, saved) ->
                            runCatching {
                                parser.parse(id, saved.response, effective).departures.size
                            }.getOrDefault(0)
                        }
                        current.copy(
                            boards = mergedBoards,
                            departureCount = totalDepartures,
                        )
                    }
                }
            }
        } finally {
            syncMutex.unlock()
        }
    }

    private suspend fun download() {
        try {
            val catalogue = loader.load()
            val savedBoards = linkedMapOf<String, SavedDepartureBoard>()
            var departureCount = 0
            progress.update { it.copy(totalStations = catalogue.stations.size) }
            catalogue.stations.forEachIndexed { index, station ->
                val ids = catalogue.platforms.filter { it.stationId == station.id }.map { it.id }
                require(ids.isNotEmpty())
                val response = boards.getDepartures(ids)
                // Departures without a mapped direction still match favorites by headsign.
                departureCount += parser.parse(station.id, response, catalogue).departures.size
                savedBoards[station.id] = SavedDepartureBoard(response, clock.millis())
                progress.update { it.copy(completedStations = index + 1) }
            }
            // One atomic write: a failed/cancelled reload never replaces part of the previous data.
            store.replace(MetroDataSnapshot(catalogue, savedBoards, clock.millis(), departureCount))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            val error = when ((exception as? GolemioHttpException)?.statusCode) {
                401, 403 -> MetroReloadError.Authentication
                429 -> MetroReloadError.RateLimited
                else -> MetroReloadError.NetworkOrData
            }
            progress.update { it.copy(error = error) }
        }
    }

    private companion object {
        const val STATION_REFRESH_COOLDOWN_MILLIS = 15_000L
    }
}
