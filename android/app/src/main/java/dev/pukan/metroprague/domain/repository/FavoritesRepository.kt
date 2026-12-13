package dev.pukan.metroprague.domain.repository

import dev.pukan.metroprague.domain.model.FavoriteKey
import kotlinx.coroutines.flow.Flow

interface FavoritesRepository {
    val favorites: Flow<List<FavoriteKey>>
    suspend fun add(key: FavoriteKey)
    suspend fun insertAt(key: FavoriteKey, index: Int) = add(key)
    suspend fun remove(key: FavoriteKey)
    suspend fun removeWithIndex(key: FavoriteKey): Int? {
        remove(key)
        return null
    }
    suspend fun toggle(key: FavoriteKey)
}
