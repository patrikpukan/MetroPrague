package dev.pukan.metroprague.data.wear

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pukan.metroprague.data.favorites.DataStoreFavoritesRepository
import dev.pukan.metroprague.data.favorites.FavoritesJson
import dev.pukan.metroprague.di.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Publishes the favorites to the watch app over the Wearable Data Layer.
 *
 * The current list goes out on every app start, not only after an edit, so a watch app installed
 * later still receives it. Play services drops writes that change nothing, and delivers the last
 * one when the watch reconnects.
 */
@Singleton
class WearFavoritesPublisher @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val favoritesRepository: DataStoreFavoritesRepository,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    fun start() {
        scope.launch {
            favoritesRepository.savedFavorites.distinctUntilChanged().collect { favorites ->
                val request = PutDataMapRequest.create(FavoritesJson.SYNC_PATH).apply {
                    dataMap.putString(FavoritesJson.SYNC_KEY, FavoritesJson.encode(favorites))
                }.asPutDataRequest().setUrgent()
                Wearable.getDataClient(context).putDataItem(request)
                    // Expected on phones without Wear OS support.
                    .addOnFailureListener { Log.i(TAG, "Favorites were not sent to a watch: ${it.message}") }
            }
        }
    }

    private companion object {
        const val TAG = "WearFavorites"
    }
}
