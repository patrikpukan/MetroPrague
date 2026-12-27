package dev.pukan.metroprague

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import dev.pukan.metroprague.data.wear.WearFavoritesPublisher
import javax.inject.Inject

@HiltAndroidApp
class MetroPragueApplication : Application() {
    @Inject
    lateinit var wearFavoritesPublisher: WearFavoritesPublisher

    override fun onCreate() {
        super.onCreate()
        wearFavoritesPublisher.start()
    }
}
