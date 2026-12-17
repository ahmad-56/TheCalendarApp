package com.peakcalendar.app

import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Build
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            EventReminders.WAKE, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED -> Unit
            else -> return
        }
        val pending = goAsync()
        EventStore.get(context.applicationContext as Application).refreshReminders(pending::finish)
    }
}

internal object EventReminders {
    private const val CHANNEL = "event_reminders"
    const val OPEN_DAY = "com.peakcalendar.app.OPEN_REMINDER_DAY"
    const val WAKE = "com.peakcalendar.app.REMINDER_DUE"
    private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    fun trigger(day: LocalDate, time: LocalTime?, minutes: Int): Long =
        day.atTime(time ?: LocalTime.of(9, 0)).atZone(ZoneId.systemDefault())
            .minusMinutes(minutes.toLong()).toInstant().toEpochMilli()

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)

    fun enabled(context: Context): Boolean {
        val notifications = manager(context)
        notifications.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.reminder),
            NotificationManager.IMPORTANCE_HIGH))
        return notifications.areNotificationsEnabled() &&
            notifications.getNotificationChannel(CHANNEL).importance != NotificationManager.IMPORTANCE_NONE
    }

    fun dismiss(context: Context, id: String) = manager(context).cancel(id, 1)

    fun preview(context: Context) {
        val now = java.time.LocalDateTime.now()
        post(context, "preview", context.getString(R.string.preview_title), now.toLocalDate(), now.toLocalTime())
    }

    private fun post(context: Context, id: String, title: String, day: LocalDate, time: LocalTime?) {
        val open = Intent(context, MainActivity::class.java).setAction(OPEN_DAY)
            .setData(Uri.Builder().scheme("peakcalendar").authority("event").appendPath(id).build())
            .putExtra("day", day.toEpochDay())
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val detail = context.calendarDate(day) + " · " + (time?.let(context::timeLabel) ?: context.getString(R.string.all_day))
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.reminder_icon).setContentTitle(title).setContentText(detail)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setCategory(Notification.CATEGORY_REMINDER).setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(context, 0, open, FLAGS)).build()
        manager(context).notify(id, 1, notification)
    }

    // Keep one OS alarm even when several events share a reminder time.
    fun reconcile(context: Context, db: SQLiteDatabase) {
        val now = System.currentTimeMillis()
        var next = Long.MAX_VALUE
        val delivered = mutableListOf<Pair<String, Int>>()
        db.rawQuery("""SELECT e.id,e.title,e.day,e.start,r.minutes FROM event_reminders r
            JOIN events e ON r.event_id=e.id WHERE r.notified=0 ORDER BY r.minutes DESC""", null).use { rows ->
            while (rows.moveToNext()) {
                val day = LocalDate.parse(rows.getString(2))
                val time = rows.getString(3)?.let(LocalTime::parse)
                val due = trigger(day, time, rows.getInt(4))
                if (due > now) {
                    next = minOf(next, due)
                    continue
                }
                val id = rows.getString(0)
                if (now - due <= 3_600_000 && enabled(context)) {
                    post(context, id, rows.getString(1), day, time)
                }
                delivered.add(id to rows.getInt(4))
            }
        }
        for ((id, minutes) in delivered) db.execSQL(
            "UPDATE event_reminders SET notified=1 WHERE event_id=? AND minutes=?", arrayOf(id, minutes))
        val alarm = context.getSystemService(AlarmManager::class.java)
        val wake = PendingIntent.getBroadcast(context, 0, Intent(context, ReminderReceiver::class.java).setAction(WAKE), FLAGS)
        if (next == Long.MAX_VALUE) alarm.cancel(wake)
        else alarm.scheduleCalendarNotification(next, wake)
    }
}

// Access can be revoked between the permission check and scheduling.
internal fun AlarmManager.scheduleCalendarNotification(at: Long, intent: PendingIntent) {
    if (Build.VERSION.SDK_INT < 31 || canScheduleExactAlarms()) {
        try {
            setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
            return
        } catch (_: SecurityException) {
            // The notification can still be delivered with inexact timing.
        }
    }
    setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
}

@Suppress("DEPRECATION")
internal fun android.app.DialogFragment.askNotificationPermission(code: Int): Boolean {
    if (Build.VERSION.SDK_INT < 33 || activity.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
        == android.content.pm.PackageManager.PERMISSION_GRANTED) return false
    requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), code)
    return true
}
