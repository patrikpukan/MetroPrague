package dev.pukan.metroprague.wear.widget

import android.content.Context
import androidx.glance.wear.GlanceWearWidget
import androidx.glance.wear.WearWidgetData
import androidx.glance.wear.core.ContainerInfo
import androidx.glance.wear.core.WearWidgetParams
import dagger.Lazy
import dev.pukan.metroprague.domain.repository.DepartureRepository
import dev.pukan.metroprague.wear.data.WidgetStationRepository
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/** Shows the next departure of one favorite. */
@Singleton
class DepartureWidget @Inject constructor(
    private val widgetStationRepository: WidgetStationRepository,
    private val departureRepository: DepartureRepository,
    private val refresher: Lazy<WidgetRefresher>,
    private val clock: Clock,
) : GlanceWearWidget() {
    override suspend fun provideWidgetData(context: Context, params: WearWidgetParams): WearWidgetData {
        val favorite = widgetStationRepository.choice.first().selected
        val state = favorite?.let {
            it.widgetState(departureRepository.getDepartureBoard(it.station.id).first(), Instant.now(clock))
        }
        if (favorite != null && state != null) {
            // The host waits for this document, so send saved data now and the download afterwards.
            refresher.get().refreshIfOld(favorite.station.id)
            refresher.get().scheduleExpiry(state)
        }
        return departureWidgetDocument(
            context = context,
            state = state,
            isLarge = params.containerType != ContainerInfo.CONTAINER_TYPE_SMALL,
        )
    }
}
