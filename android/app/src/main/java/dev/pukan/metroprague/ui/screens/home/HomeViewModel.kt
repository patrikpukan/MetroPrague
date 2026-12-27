package dev.pukan.metroprague.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.domain.model.resolve
import dev.pukan.metroprague.domain.repository.DepartureRepository
import dev.pukan.metroprague.domain.repository.FavoritesRepository
import dev.pukan.metroprague.domain.repository.MetroDataRepository
import dev.pukan.metroprague.domain.repository.StationRepository
import dev.pukan.metroprague.ui.model.nextDepartures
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
        favorites.mapNotNull { key -> stations.resolve(key) }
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
                        val departures = board.nextDepartures(favorite.direction, now, clock.zone)
                        FavoriteCardUiState(
                            key = favorite.key,
                            stationName = favorite.station.name,
                            lineLetter = favorite.direction.line.name,
                            lineColorHex = favorite.direction.line.colorHex,
                            terminusName = departures.headsign ?: favorite.direction.terminusName,
                            nextDeparture = departures.next,
                            followingDeparture = departures.following,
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
