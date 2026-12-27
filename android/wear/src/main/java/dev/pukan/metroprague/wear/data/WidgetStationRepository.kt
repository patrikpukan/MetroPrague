package dev.pukan.metroprague.wear.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.pukan.metroprague.data.favorites.FavoritesJson
import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.domain.model.ResolvedFavorite
import dev.pukan.metroprague.domain.model.resolve
import dev.pukan.metroprague.domain.repository.FavoritesRepository
import dev.pukan.metroprague.domain.repository.StationRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

data class WidgetStationChoice(
    val favorites: List<ResolvedFavorite> = emptyList(),
    val selected: ResolvedFavorite? = null,
)

/** The favorite that every widget shows. */
@Singleton
class WidgetStationRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    favoritesRepository: FavoritesRepository,
    stationRepository: StationRepository,
) {
    private val widgetStationKey = stringPreferencesKey("widget_station_v1")

    val choice: Flow<WidgetStationChoice> = combine(
        dataStore.data.map { FavoritesJson.decodeOrNull(it[widgetStationKey])?.firstOrNull() },
        favoritesRepository.favorites,
        stationRepository.getStations(),
    ) { selectedKey, favorites, stations ->
        val resolved = favorites.mapNotNull(stations::resolve)
        // Until the user chooses, or when the choice is no longer a favorite, use the first one.
        WidgetStationChoice(resolved, resolved.firstOrNull { it.key == selectedKey } ?: resolved.firstOrNull())
    }.distinctUntilChanged()

    suspend fun select(key: FavoriteKey) {
        dataStore.edit { it[widgetStationKey] = FavoritesJson.encode(listOf(key)) }
    }
}
