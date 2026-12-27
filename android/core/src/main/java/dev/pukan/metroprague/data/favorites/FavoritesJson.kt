package dev.pukan.metroprague.data.favorites

import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.domain.model.Line
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** The version-1 favorites record, stored on each device and sent from the phone to the watch. */
object FavoritesJson {
    /** Data Layer path and key of the list the phone publishes for the watch. */
    const val SYNC_PATH = "/favorites"
    const val SYNC_KEY = "favorites_v1"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(favorites: List<FavoriteKey>): String = json.encodeToString(
        StoredFavoritesV1(
            favorites = favorites.map { favorite ->
                StoredFavorite(
                    stationId = favorite.stationId,
                    line = favorite.line.name,
                    terminusStationId = favorite.terminusStationId,
                )
            },
        ),
    )

    /** Returns null for missing or malformed data, and skips entries with an unknown line. */
    fun decodeOrNull(value: String?): List<FavoriteKey>? {
        if (value.isNullOrBlank()) return null
        val stored = try {
            json.decodeFromString<StoredFavoritesV1>(value)
        } catch (_: SerializationException) {
            return null
        }
        return stored.favorites.mapNotNull { favorite ->
            val line = Line.entries.firstOrNull { it.name == favorite.line }
                ?: return@mapNotNull null
            FavoriteKey(
                stationId = favorite.stationId,
                line = line,
                terminusStationId = favorite.terminusStationId,
            )
        }
    }
}

@Serializable
private data class StoredFavoritesV1(
    val version: Int = 1,
    val favorites: List<StoredFavorite> = emptyList(),
)

@Serializable
private data class StoredFavorite(
    val stationId: String,
    val line: String,
    val terminusStationId: String,
)
