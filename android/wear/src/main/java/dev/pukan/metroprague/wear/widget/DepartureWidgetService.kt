package dev.pukan.metroprague.wear.widget

import androidx.glance.wear.AssociateWithGlanceWearWidget
import androidx.glance.wear.GlanceWearWidget
import androidx.glance.wear.GlanceWearWidgetService
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
@AssociateWithGlanceWearWidget(DepartureWidget::class)
class DepartureWidgetService : GlanceWearWidgetService() {
    @Inject
    lateinit var departureWidget: DepartureWidget

    override val widget: GlanceWearWidget get() = departureWidget
}
