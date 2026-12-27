package dev.pukan.metroprague.wear.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataRequest
import com.google.android.gms.wearable.Wearable
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pukan.metroprague.data.favorites.DataStoreFavoritesRepository
import dev.pukan.metroprague.data.favorites.FavoritesJson
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/** Mirrors the favorites that the phone app publishes. The watch never edits them. */
@Singleton
class FavoritesSync @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val favorites: DataStoreFavoritesRepository,
) {
    // Reading and saving together, so an older list never replaces one that arrived meanwhile.
    private val mutex = Mutex()

    /** Reads the last published list, in case the change event came before the app was installed. */
    suspend fun pull() {
        try {
            val uri = Uri.Builder().scheme(PutDataRequest.WEAR_URI_SCHEME).path(FavoritesJson.SYNC_PATH).build()
            mutex.withLock {
                val items = Wearable.getDataClient(context).getDataItems(uri).await()
                try {
                    items.firstOrNull()?.let { store(it) }
                } finally {
                    items.release()
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            Log.w(TAG, "Could not read favorites from the phone; keeping the saved ones", exception)
        }
    }

    suspend fun save(item: DataItem) = mutex.withLock { store(item) }

    /** Unreadable data keeps the saved favorites instead of clearing them. */
    private suspend fun store(item: DataItem) {
        val json = DataMapItem.fromDataItem(item).dataMap.getString(FavoritesJson.SYNC_KEY)
        FavoritesJson.decodeOrNull(json)?.let { favorites.replaceAll(it) }
    }

    private companion object {
        const val TAG = "FavoritesSync"
    }
}
