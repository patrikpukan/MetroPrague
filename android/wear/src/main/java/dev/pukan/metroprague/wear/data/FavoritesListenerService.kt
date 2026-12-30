package dev.pukan.metroprague.wear.data

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.WearableListenerService
import dagger.hilt.android.AndroidEntryPoint
import dev.pukan.metroprague.data.favorites.FavoritesJson
import dev.pukan.metroprague.wear.widget.WidgetRefresher
import javax.inject.Inject
import kotlinx.coroutines.runBlocking

/** Receives favorites changes from the phone, also while the watch app is closed. */
@AndroidEntryPoint
class FavoritesListenerService : WearableListenerService() {
    @Inject
    lateinit var favoritesSync: FavoritesSync

    @Inject
    lateinit var widgetRefresher: WidgetRefresher

    // Called on a background thread; the event buffer is valid only until this returns.
    override fun onDataChanged(events: DataEventBuffer) {
        val changed = events.lastOrNull {
            it.type == DataEvent.TYPE_CHANGED && it.dataItem.uri.path == FavoritesJson.SYNC_PATH
        } ?: return
        // Waits for the widget too, because the system may freeze the app as soon as this returns.
        runBlocking {
            favoritesSync.save(changed.dataItem)
            widgetRefresher.push().join()
        }
    }
}
