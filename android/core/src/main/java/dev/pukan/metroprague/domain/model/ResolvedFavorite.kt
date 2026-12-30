package dev.pukan.metroprague.domain.model

/** A saved favorite matched to the current station catalogue. */
data class ResolvedFavorite(
    val key: FavoriteKey,
    val station: Station,
    val direction: Direction,
)

/** Returns null when the favorite's station or direction no longer exists. */
fun List<Station>.resolve(key: FavoriteKey): ResolvedFavorite? {
    val station = firstOrNull { it.id == key.stationId } ?: return null
    val direction = directionsAt(station).firstOrNull {
        it.line == key.line && it.terminusStationId == key.terminusStationId
    } ?: return null
    return ResolvedFavorite(key = key, station = station, direction = direction)
}
