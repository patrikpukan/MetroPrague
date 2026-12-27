package dev.pukan.metroprague.wear.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.domain.model.Line
import dev.pukan.metroprague.domain.model.resolve
import dev.pukan.metroprague.domain.repository.DepartureRepository
import dev.pukan.metroprague.domain.repository.FavoritesRepository
import dev.pukan.metroprague.domain.repository.MetroDataRepository
import dev.pukan.metroprague.domain.repository.StationRepository
import dev.pukan.metroprague.ui.model.DepartureDisplay
import dev.pukan.metroprague.ui.model.FollowingDepartureDisplay
import dev.pukan.metroprague.ui.model.nextDepartures
import dev.pukan.metroprague.wear.data.FavoritesSync
import dev.pukan.metroprague.wear.widget.WidgetRefresher
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FavoritesUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val favorites: List<FavoriteUiState> = emptyList(),
)

data class FavoriteUiState(
    val key: FavoriteKey,
    val stationName: String,
    val line: Line,
    val destination: String,
    val next: DepartureDisplay,
    val following: FollowingDepartureDisplay? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val favoritesRepository: FavoritesRepository,
    stationRepository: StationRepository,
    departureRepository: DepartureRepository,
    private val metroDataRepository: MetroDataRepository,
    private val favoritesSync: FavoritesSync,
    private val widgetRefresher: WidgetRefresher,
    private val clock: Clock,
) : ViewModel() {
    private val isRefreshing = MutableStateFlow(false)
    private val ambientTicks = MutableStateFlow(0)

    val uiState: StateFlow<FavoritesUiState> = combine(
        favoritesRepository.favorites,
        stationRepository.getStations(),
        ambientTicks,
    ) { favorites, stations, _ -> favorites.mapNotNull(stations::resolve) }
        .flatMapLatest { favorites ->
            if (favorites.isEmpty()) return@flatMapLatest flowOf(FavoritesUiState(isLoading = false))
            val stationIds = favorites.map { it.station.id }.distinct()
            combine(
                combine(stationIds.map(departureRepository::getDepartureBoard)) { it.toList() },
                isRefreshing,
            ) { boards, refreshing ->
                val now = Instant.now(clock)
                FavoritesUiState(
                    isLoading = false,
                    isRefreshing = refreshing,
                    favorites = favorites.map { favorite ->
                        val departures = boards.first { it.stationId == favorite.station.id }
                            .nextDepartures(favorite.direction, now, clock.zone)
                        FavoriteUiState(
                            key = favorite.key,
                            stationName = favorite.station.name,
                            line = favorite.direction.line,
                            destination = departures.headsign ?: favorite.direction.terminusName,
                            next = departures.next,
                            following = departures.following,
                        )
                    },
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FavoritesUiState())

    init {
        viewModelScope.launch {
            favoritesSync.pull()
            widgetRefresher.pushWithoutDownload()
        }
    }

    /** Runs while the app is visible, and starts over when the favorites change. */
    suspend fun keepFresh() {
        favoritesRepository.favorites
            .map { favorites -> favorites.map { it.stationId }.toSet() }
            .distinctUntilChanged()
            .collectLatest { stationIds ->
                while (stationIds.isNotEmpty()) {
                    refresh(stationIds)
                    delay(REFRESH_INTERVAL_MILLIS)
                }
            }
    }

    /** Updates the times at once: in ambient mode the watch is awake only briefly, once a minute. */
    fun onAmbientTick() = ambientTicks.update { it + 1 }

    fun onRefresh() {
        viewModelScope.launch {
            refresh(favoritesRepository.favorites.first().map { it.stationId }.toSet())
        }
    }

    private suspend fun refresh(stationIds: Set<String>) {
        isRefreshing.value = true
        try {
            metroDataRepository.refreshStations(stationIds)
        } finally {
            isRefreshing.value = false
        }
        widgetRefresher.pushWithoutDownload()
    }

    private companion object {
        /** Shorter than the five-minute board freshness limit, so a visible board never expires. */
        const val REFRESH_INTERVAL_MILLIS = 4 * 60 * 1000L
    }
}
