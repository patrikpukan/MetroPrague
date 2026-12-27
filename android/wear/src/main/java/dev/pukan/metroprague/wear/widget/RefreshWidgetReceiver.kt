package dev.pukan.metroprague.wear.widget

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Handles a tap on an expired widget. Also redraws the widget when its document may no longer match the
 * clock: after the alarm set by [WidgetRefresher.scheduleExpiry], a restart, and a time zone change.
 */
@AndroidEntryPoint
class RefreshWidgetReceiver : BroadcastReceiver() {
    @Inject
    lateinit var widgetRefresher: WidgetRefresher

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val job = if (intent.action == ACTION_REFRESH) widgetRefresher.refresh() else widgetRefresher.pushWithoutDownload()
        job.invokeOnCompletion { pendingResult.finish() }
    }

    companion object {
        private const val ACTION_REFRESH = "dev.pukan.metroprague.wear.action.REFRESH_WIDGET"
        private const val ACTION_EXPIRE = "dev.pukan.metroprague.wear.action.EXPIRE_WIDGET"

        fun refreshIntent(context: Context): PendingIntent = pendingIntent(context, ACTION_REFRESH)

        fun expiryIntent(context: Context): PendingIntent = pendingIntent(context, ACTION_EXPIRE)

        private fun pendingIntent(context: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, RefreshWidgetReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
