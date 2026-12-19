package com.peakcalendar.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.text.format.DateFormat
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.Month

class CompactDateWidget : DateWidget(R.layout.date_widget_compact)
class LargeDateWidget : DateWidget(R.layout.date_widget_large)

abstract class DateWidget(private val layout: Int) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, views(context, layout))
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_LOCALE_CHANGED -> refresh(context)
            // SeasonWidget also reschedules its alarm when the package is replaced.
            Intent.ACTION_MY_PACKAGE_REPLACED -> refresh(context, includeSeason = false)
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        internal const val OPEN_TODAY = "com.peakcalendar.app.WIDGET_TODAY"
        private val providers = mapOf(CompactDateWidget::class.java to R.layout.date_widget_compact,
            LargeDateWidget::class.java to R.layout.date_widget_large,
            SeasonWidget::class.java to R.layout.season_widget)

        internal fun views(
            context: Context, layout: Int, style: CalendarStyle = context.currentCalendarStyle(),
            month: Month = LocalDate.now().month
        ): RemoteViews {
            val ink = if (style.dark) style.ink else Color.rgb(43, 32, 22)
            val locale = context.resources.configuration.locales[0]
            val spokenDate = DateFormat.getBestDateTimePattern(locale, "yyyyMMMMEEEEd")
            val open = Intent(context, MainActivity::class.java).setAction(OPEN_TODAY)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            return RemoteViews(context.packageName, layout).apply {
                // The launcher runs the clocks. Only their backgrounds are bitmaps.
                if (layout == R.layout.season_widget) {
                    val scene = SeasonIllustration(context, style, month)
                    setImageViewBitmap(R.id.widget_art, context.seasonWidgetPaper(style, scene))
                    setTextColor(R.id.widget_weekday, scene.yearInk)
                    setTextColor(R.id.widget_number, scene.titleInk)
                    val pattern = if (locale.language == "en") "d MMM" else DateFormat.getBestDateTimePattern(locale, "MMMd")
                    setCharSequence(R.id.widget_number, "setFormat12Hour", pattern)
                    setCharSequence(R.id.widget_number, "setFormat24Hour", pattern)
                } else {
                    setImageViewBitmap(R.id.widget_art, context.dateWidgetPaper(style))
                    setTextColor(R.id.widget_number, ink)
                    setTextColor(R.id.widget_month, ink)
                }
                setCharSequence(R.id.widget_card, "setFormat12Hour", spokenDate)
                setCharSequence(R.id.widget_card, "setFormat24Hour", spokenDate)
                setOnClickPendingIntent(R.id.widget_card, PendingIntent.getActivity(context, 0, open,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            }
        }

        internal fun refresh(context: Context, includeSeason: Boolean = true) {
            val manager = AppWidgetManager.getInstance(context)
            for ((provider, layout) in providers) {
                if (!includeSeason && provider == SeasonWidget::class.java) continue
                val ids = manager.getAppWidgetIds(ComponentName(context, provider))
                if (ids.isNotEmpty()) manager.updateAppWidget(ids, views(context, layout))
            }
        }
    }
}
