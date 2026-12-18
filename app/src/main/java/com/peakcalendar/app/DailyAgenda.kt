package com.peakcalendar.app

import android.app.*
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.*
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import java.time.*

internal object DailyAgenda {
    const val OPEN = "com.peakcalendar.app.OPEN_AGENDA"
    const val EVENING = "com.peakcalendar.app.EVENING"
    const val MIDNIGHT = "com.peakcalendar.app.AGENDA_MIDNIGHT"
    private const val CHANNEL = "evening_agenda"
    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    fun prefs(c: Context) = c.getSharedPreferences("daily_agenda", Context.MODE_PRIVATE)
    fun time(c: Context): LocalTime = LocalTime.ofSecondOfDay(prefs(c).getInt("minute", 20 * 60) * 60L)
    fun enabled(c: Context) = prefs(c).getBoolean("enabled", false)
    fun allowed(c: Context): Boolean {
        val manager = c.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, c.getString(R.string.evening_agenda),
            NotificationManager.IMPORTANCE_LOW))
        return manager.areNotificationsEnabled() && manager.getNotificationChannel(CHANNEL).importance != NotificationManager.IMPORTANCE_NONE
    }

    fun schedule(c: Context) {
        val now = ZonedDateTime.now()
        val manager = c.getSystemService(AlarmManager::class.java)
        fun set(action: String, at: ZonedDateTime, active: Boolean) {
            val intent = Intent(c, DailyAgendaReceiver::class.java).setAction(action)
                .putExtra("scheduledDay", at.toLocalDate().toEpochDay())
            val pending = PendingIntent.getBroadcast(c, 0, intent, FLAGS)
            if (!active) manager.cancel(pending)
            else if (action == EVENING) manager.scheduleCalendarNotification(at.toInstant().toEpochMilli(), pending)
            // The widget refresh can wait until the phone wakes.
            else manager.set(AlarmManager.RTC, at.toInstant().toEpochMilli(), pending)
        }
        val today = now.toLocalDate()
        val evening = today.atTime(time(c)).atZone(now.zone)
        set(EVENING, if (evening > now) evening else today.plusDays(1).atTime(time(c)).atZone(now.zone), enabled(c))
        set(MIDNIGHT, today.plusDays(1).atStartOfDay(now.zone), DailyAgendaWidget.ids(c).isNotEmpty())
    }

    fun open(c: Context, day: LocalDate, widget: Boolean): PendingIntent {
        val uri = if (widget) "peakcalendar://agenda/tomorrow" else "peakcalendar://agenda/$day"
        val intent = Intent(c, MainActivity::class.java).setAction(OPEN).setData(Uri.parse(uri))
            .putExtra("day", day.toEpochDay()).putExtra("tomorrow", widget)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(c, 0, intent, FLAGS)
    }

    fun notify(c: Context, day: LocalDate, events: List<CalendarEvent>) {
        if (events.isEmpty() || !enabled(c) || !allowed(c) || day != LocalDate.now().plusDays(1)) return
        if (prefs(c).getLong("delivered", 0) == day.toEpochDay()) return
        val lines = events.compactAgenda().map { event ->
            listOf(c.agendaLine(event, day).take(180), event.prepNote.take(150)).filter { it.isNotBlank() }.joinToString(" · ")
        }
        val count = c.resources.getQuantityString(R.plurals.event_count, events.size, events.size)
        val notification = Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.reminder_icon)
            .setContentTitle(c.getString(R.string.tomorrow) + " · " + count).setContentText(lines.first())
            .setStyle(Notification.BigTextStyle().bigText(lines.joinToString("\n")))
            .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(open(c, day, false))
            .setTimeoutAfter(Duration.between(Instant.now(), day.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant()).toMillis()).build()
        c.getSystemService(NotificationManager::class.java).notify("evening_agenda", 1, notification)
        prefs(c).edit().putLong("delivered", day.toEpochDay()).apply()
    }
}

class DailyAgendaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val today = LocalDate.now()
        val due = intent.action == DailyAgenda.EVENING && DailyAgenda.enabled(context) &&
            intent.getLongExtra("scheduledDay", -1) == today.toEpochDay()
        DailyAgenda.schedule(context)
        val day = today.plusDays(1)
        val pending = goAsync()
        EventStore.get(context.applicationContext as Application).readDay(day, { events ->
            DailyAgendaWidget.render(context, day, events)
            if (due) DailyAgenda.notify(context, day, events)
        }, pending::finish)
    }
}

class DailyAgendaWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        DailyAgenda.schedule(context)
        val pending = goAsync()
        refresh(context, pending::finish)
    }
    override fun onDisabled(context: Context) = DailyAgenda.schedule(context)

    companion object {
        fun ids(c: Context): IntArray = AppWidgetManager.getInstance(c)
            .getAppWidgetIds(ComponentName(c, DailyAgendaWidget::class.java))
        fun refresh(c: Context, done: () -> Unit = {}) {
            if (ids(c).isEmpty()) { done(); return }
            val day = LocalDate.now().plusDays(1)
            EventStore.get(c.applicationContext as Application).readDay(day, { render(c, day, it) }, done)
        }
        internal fun render(c: Context, day: LocalDate, events: List<CalendarEvent>) {
            val widgets = ids(c)
            if (widgets.isEmpty()) return
            AppWidgetManager.getInstance(c).updateAppWidget(widgets, views(c, day, events))
        }

        internal fun views(
            c: Context, day: LocalDate, events: List<CalendarEvent>, style: CalendarStyle = c.currentCalendarStyle()
        ) = RemoteViews(c.packageName, R.layout.agenda_widget).apply {
            setInt(R.id.widget_shadow, "setColorFilter", style.shadow)
            setInt(R.id.widget_outline, "setColorFilter", style.edge)
            setInt(R.id.widget_surface, "setColorFilter", style.surface)
            setInt(R.id.widget_badge, "setColorFilter", style.cover)
            setTextColor(R.id.widget_heading, style.ink)
            setTextColor(R.id.widget_empty, style.muted)
            setTextColor(R.id.widget_count, style.ink)
            setTextViewText(R.id.widget_count, events.size.toString())
            val count = c.resources.getQuantityString(R.plurals.event_count, events.size, events.size)
            setContentDescription(R.id.widget_count, count)
            setViewVisibility(R.id.widget_empty, if (events.isEmpty()) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.widget_rows, if (events.isEmpty()) View.GONE else View.VISIBLE)
            removeAllViews(R.id.widget_rows)
            for (event in events.compactAgenda()) {
                addView(R.id.widget_rows, RemoteViews(c.packageName, R.layout.agenda_widget_row).apply {
                    setTextViewText(R.id.widget_time, c.agendaTime(event, day))
                    setTextColor(R.id.widget_time, style.ink)
                    setInt(R.id.widget_event_color, "setColorFilter", event.displayColor)
                    // RemoteViews accepts color spans but cannot transport a drawable-backed ImageSpan.
                    val title = event.agendaTitle.take(180)
                    setTextViewText(R.id.widget_event_title, if (!event.starred) title else android.text.SpannableString(title).apply {
                        val gold = if (style.dark) MonthGrid.STAR_GOLD else 0xffa76a00.toInt()
                        setSpan(android.text.style.ForegroundColorSpan(gold), 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    })
                    setTextColor(R.id.widget_event_title, style.ink)
                    val hasNote = event.prepNote.isNotBlank()
                    val gravity = if (hasNote) Gravity.BOTTOM else Gravity.CENTER_VERTICAL
                    setInt(R.id.widget_event_title, "setGravity", Gravity.START or gravity)
                    setTextViewText(R.id.widget_prep, event.prepNote.take(150))
                    setTextColor(R.id.widget_prep, style.muted)
                    setViewVisibility(R.id.widget_prep, if (hasNote) View.VISIBLE else View.GONE)
                })
            }
            setOnClickPendingIntent(R.id.widget_agenda, DailyAgenda.open(c, day, true))
        }
    }
}
