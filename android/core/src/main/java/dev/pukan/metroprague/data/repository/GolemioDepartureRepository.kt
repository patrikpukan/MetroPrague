package dev.pukan.metroprague.data.repository

import dev.pukan.metroprague.data.golemio.GolemioDepartureBoardParser
import dev.pukan.metroprague.data.golemio.MetroPlatformFallbacks
import dev.pukan.metroprague.data.golemio.MetroSnapshotStore
import dev.pukan.metroprague.domain.model.DepartureBoard
import dev.pukan.metroprague.domain.repository.DepartureRepository
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** Reads only persisted snapshots. The ticker updates time labels; it never calls the API. */
internal class GolemioDepartureRepository @Inject constructor(
    private val store: MetroSnapshotStore,
    private val parser: GolemioDepartureBoardParser,
    private val clock: Clock,
) : DepartureRepository {
    override fun getDepartureBoard(stationId: String): Flow<DepartureBoard> {
        val parsedBoards: Flow<ParsedStationBoard> = store.data
            .map { snapshot -> snapshot.catalogue to snapshot.boards[stationId] }
            .distinctUntilChanged()
            .map { (catalogue, saved) ->
                when {
                    // Nothing saved yet: prompt for a reload rather than reporting an outage.
                    saved == null && catalogue == null -> ParsedStationBoard.MissingCatalogue
                    saved == null -> ParsedStationBoard.Unavailable
                    else -> try {
                        val effectiveCatalogue = catalogue ?: MetroPlatformFallbacks.fallbackCatalogue
                        val fetchedAt = Instant.ofEpochMilli(saved.fetchedAtMillis)
                        ParsedStationBoard.Ready(
                            board = parser.parse(stationId, saved.response, effectiveCatalogue),
                            fetchedAt = fetchedAt,
                        )
                    } catch (_: Exception) {
                        ParsedStationBoard.Unavailable
                    }
                }
            }

        return combine(
            parsedBoards,
            flow {
                while (true) {
                    val now = Instant.now(clock)
                    emit(now)
                    delay(TICK_INTERVAL_MILLIS - Math.floorMod(now.toEpochMilli(), TICK_INTERVAL_MILLIS))
                }
            },
        ) { parsed, now ->
            when (parsed) {
                ParsedStationBoard.MissingCatalogue -> DepartureBoard(
                    stationId,
                    emptyList(),
                    isUnavailable = true,
                    isStale = true,
                )
                ParsedStationBoard.Unavailable -> unavailable(stationId)
                is ParsedStationBoard.Ready -> {
                    val stale = Duration.between(parsed.fetchedAt, now).seconds !in 0..299
                    parsed.board.copy(
                        departures = parsed.board.departures.filter {
                            !it.effectiveTime.isBefore(now) || it.isAtStop && !stale
                        },
                        fetchedAt = parsed.fetchedAt,
                        isStale = stale,
                    )
                }
            }
        }.catch { emit(unavailable(stationId)) }
    }

    private fun unavailable(stationId: String) = DepartureBoard(stationId, emptyList(), isUnavailable = true)

    private sealed interface ParsedStationBoard {
        data object MissingCatalogue : ParsedStationBoard
        data object Unavailable : ParsedStationBoard
        data class Ready(val board: DepartureBoard, val fetchedAt: Instant) : ParsedStationBoard
    }

    private companion object {
        const val TICK_INTERVAL_MILLIS = 1_000L
    }
}
