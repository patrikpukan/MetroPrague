package dev.pukan.metroprague.data.favorites

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.domain.repository.FavoritesRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.retryWhen

@Singleton
class DataStoreFavoritesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : FavoritesRepository {

    private val favoritesKey = stringPreferencesKey("favorites_v1")

    override val favorites: Flow<List<FavoriteKey>> =
        dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->
                decode(preferences[favoritesKey])
            }

    /**
     * The favorites as really saved. Unlike [favorites], a failed read is retried and unreadable data is
     * skipped, so an empty list always means that there are no favorites.
     */
    val savedFavorites: Flow<List<FavoriteKey>> =
        dataStore.data
            .retryWhen { exception, _ ->
                (exception is IOException).also { if (it) delay(READ_RETRY_MILLIS) }
            }
            .mapNotNull { preferences ->
                val saved = preferences[favoritesKey]
                if (saved == null) emptyList() else FavoritesJson.decodeCompleteOrNull(saved)
            }

    override suspend fun add(key: FavoriteKey) {
        dataStore.edit { preferences ->
            val current = decode(preferences[favoritesKey])
            if (key !in current) {
                preferences[favoritesKey] = encode(current + key)
            }
        }
    }

    override suspend fun insertAt(key: FavoriteKey, index: Int) {
        dataStore.edit { preferences ->
            val current = decode(preferences[favoritesKey])
            if (key !in current) {
                val updated = current.toMutableList().apply {
                    add(index.coerceIn(0, size), key)
                }
                preferences[favoritesKey] = encode(updated)
            }
        }
    }

    override suspend fun remove(key: FavoriteKey) {
        removeWithIndex(key)
    }

    override suspend fun removeWithIndex(key: FavoriteKey): Int? {
        var removedIndex: Int? = null
        dataStore.edit { preferences ->
            val current = decode(preferences[favoritesKey])
            val index = current.indexOf(key)
            if (index >= 0) {
                removedIndex = index
                preferences[favoritesKey] = encode(current.filterNot { it == key })
            }
        }
        return removedIndex
    }

    override suspend fun toggle(key: FavoriteKey) {
        dataStore.edit { preferences ->
            val current = decode(preferences[favoritesKey])
            preferences[favoritesKey] = encode(
                if (key in current) current.filterNot { it == key } else current + key,
            )
        }
    }

    /** Replaces the whole list in one write. The watch uses it to mirror the phone. */
    suspend fun replaceAll(keys: List<FavoriteKey>) {
        dataStore.edit { preferences -> preferences[favoritesKey] = encode(keys) }
    }

    private fun decode(value: String?): List<FavoriteKey> = FavoritesJson.decodeOrNull(value).orEmpty()

    private fun encode(favorites: List<FavoriteKey>): String = FavoritesJson.encode(favorites)

    private companion object {
        const val READ_RETRY_MILLIS = 60_000L
    }
}
