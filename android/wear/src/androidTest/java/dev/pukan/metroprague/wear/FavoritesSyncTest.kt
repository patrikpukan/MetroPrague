package dev.pukan.metroprague.wear

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.PutDataRequest
import com.google.android.gms.wearable.Wearable
import dagger.hilt.android.EntryPointAccessors
import dev.pukan.metroprague.data.favorites.FavoritesJson
import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.domain.model.Line
import dev.pukan.metroprague.wear.data.FavoritesListenerService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Device only: reads a real Data Layer item. Play services does not start [FavoritesListenerService]
 * for items published on the same device, so that path needs a paired phone.
 */
@RunWith(AndroidJUnit4::class)
class FavoritesSyncTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val entryPoint = EntryPointAccessors.fromApplication(context, SyncTestEntryPoint::class.java)

    @After
    fun deletePublishedFavorites() {
        val uri = Uri.Builder().scheme(PutDataRequest.WEAR_URI_SCHEME).path(FavoritesJson.SYNC_PATH).build()
        Tasks.await(Wearable.getDataClient(context).deleteDataItems(uri))
    }

    @Test
    fun publishedFavoritesAreStored() {
        val favorites = listOf(
            FavoriteKey("namesti-republiky", Line.B, "cerny-most"),
            FavoriteKey("muzeum", Line.C, "haje"),
            FavoriteKey("dejvicka", Line.A, "depo-hostivar"),
        )
        publish(favorites.reversed())
        assertPulled(favorites.reversed())

        publish(favorites)
        assertPulled(favorites)
    }

    private fun publish(favorites: List<FavoriteKey>) {
        val request = PutDataMapRequest.create(FavoritesJson.SYNC_PATH).apply {
            dataMap.putString(FavoritesJson.SYNC_KEY, FavoritesJson.encode(favorites))
        }.asPutDataRequest().setUrgent()
        Tasks.await(Wearable.getDataClient(context).putDataItem(request))
    }

    private fun assertPulled(expected: List<FavoriteKey>) = runBlocking {
        entryPoint.favoritesSync().pull()
        assertEquals(expected, entryPoint.favoritesRepository().favorites.first())
    }
}
