package com.peakcalendar.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime

class SeasonWidget : DateWidget(R.layout.season_widget) {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        super.onUpdate(context, manager, ids)
        // The date is live. Only the art needs a non-waking refresh at the next local month.
        context.getSystemService(AlarmManager::class.java).set(
            AlarmManager.RTC, nextSceneAt(ZonedDateTime.now()).toInstant().toEpochMilli(), refreshIntent(context)
        )
    }

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(refreshIntent(context))
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            NEXT_SCENE, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, SeasonWidget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }

    private fun refreshIntent(context: Context) = PendingIntent.getBroadcast(
        context, 0, Intent(context, SeasonWidget::class.java).setAction(NEXT_SCENE), PendingIntent.FLAG_IMMUTABLE
    )

    companion object {
        private const val NEXT_SCENE = "com.peakcalendar.app.NEXT_SCENE"

        internal fun nextSceneAt(now: ZonedDateTime): ZonedDateTime =
            now.toLocalDate().withDayOfMonth(1).plusMonths(1).atStartOfDay(now.zone)
    }
}
