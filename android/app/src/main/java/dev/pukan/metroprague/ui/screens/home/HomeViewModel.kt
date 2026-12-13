package dev.pukan.metroprague.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pukan.metroprague.domain.model.Direction
import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.domain.model.Station
import dev.pukan.metroprague.domain.model.directionsAt
import dev.pukan.metroprague.domain.model.forDirection
import dev.pukan.metroprague.domain.repository.DepartureRepository
import dev.pukan.metroprague.domain.repository.FavoritesRepository
import dev.pukan.metroprague.domain.repository.MetroDataRepository
import dev.pukan.metroprague.domain.repository.StationRepository
import dev.pukan.metroprague.ui.model.DepartureDisplay
import dev.pukan.metroprague.ui.model.toDisplay
import dev.pukan.metroprague.ui.model.toFollowingDisplay
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val favoritesRepository: FavoritesRepository,
    stationRepository: StationRepository,
    private val departureRepository: DepartureRepository,
    private val metroDataRepository: MetroDataRepository,
    private val clock: Clock,
) : ViewModel() {

    private var lastRemoved: Pair<FavoriteKey, Int>? = null
    private var refreshJob: Job? = null
    private val isRefreshing = MutableStateFlow(false)

    val uiState: StateFlow<HomeUiState> = combine(
        favoritesRepository.favorites,
        stationRepository.getStations(),
    ) { favorites, stations ->
        favorites.mapNotNull { key -> key.resolve(stations) }
    }.flatMapLatest { resolvedFavorites ->
        if (resolvedFavorites.isEmpty()) {
            flowOf(HomeUiState(isLoading = false, favorites = emptyList()))
        } else {
            val stationIds = resolvedFavorites.map { it.station.id }.distinct()
            combine(
                combine(stationIds.map(departureRepository::getDepartureBoard)) { it.toList() },
                isRefreshing,
            ) { boards, refreshing ->
                val boardsByStationId = boards.associateBy { it.stationId }
                val now = Instant.now(clock)
                HomeUiState(
                    isLoading = false,
                    isRefreshing = refreshing,
                    favorites = resolvedFavorites.map { favorite ->
                        val board = boardsByStationId.getValue(favorite.station.id)
                        val matchingDepartures = board.forDirection(favorite.direction)
                        val firstDeparture = matchingDepartures.firstOrNull()
                        val secondDeparture = matchingDepartures.getOrNull(1)
                        FavoriteCardUiState(
                            key = favorite.key,
                            stationName = favorite.station.name,
                            lineLetter = favorite.direction.line.name,
                            lineColorHex = favorite.direction.line.colorHex,
                            terminusName = firstDeparture?.headsign ?: favorite.direction.terminusName,
                            nextDeparture = if (board.isStale) {
                                DepartureDisplay.Stale
                            } else if (board.isUnavailable) {
                                DepartureDisplay.Unavailable
                            } else {
                                firstDeparture.toDisplay(now, clock.zone)
                            },
                            followingDeparture = if (board.isStale || board.isUnavailable) {
                                null
                            } else {
                                secondDeparture?.toFollowingDisplay(now, clock.zone)
                            },
                        )
                    },
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun onScreenEntered() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            val stationIds = favoritesRepository.favorites.first()
                .map { it.stationId }
                .toSet()
            if (stationIds.isEmpty()) return@launch
            isRefreshing.value = true
            try {
                metroDataRepository.refreshStations(stationIds)
            } finally {
                isRefreshing.value = false
            }
        }
    }

    fun onRemoveFavorite(key: FavoriteKey) {
        viewModelScope.launch {
            val removedIndex = favoritesRepository.removeWithIndex(key)
            if (removedIndex != null) {
                lastRemoved = key to removedIndex
            }
        }
    }

    fun onUndoRemoveFavorite(key: FavoriteKey) {
        viewModelScope.launch {
            val targetIndex = lastRemoved?.takeIf { it.first == key }?.second
            if (targetIndex != null) {
                lastRemoved = null
                favoritesRepository.insertAt(key, targetIndex)
            } else {
                favoritesRepository.add(key)
            }
        }
    }
}

private data class ResolvedFavorite(
    val key: FavoriteKey,
    val station: Station,
    val direction: Direction,
)

private fun FavoriteKey.resolve(stations: List<Station>): ResolvedFavorite? {
    val station = stations.firstOrNull { it.id == stationId } ?: return null
    val direction = stations.directionsAt(station).firstOrNull {
        it.line == line && it.terminusStationId == terminusStationId
    } ?: return null
    return ResolvedFavorite(key = this, station = station, direction = direction)
}
