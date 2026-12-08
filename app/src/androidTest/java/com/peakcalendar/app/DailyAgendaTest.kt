package com.peakcalendar.app

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.SystemClock
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test

class DailyAgendaTest {
    @Test fun tomorrowWidgetAndEveningNotificationShowSavedPreparation() {
        val test = InstrumentationRegistry.getInstrumentation()
        val app = test.targetContext.applicationContext as Application
        val manager = AppWidgetManager.getInstance(app)
        val notifications = app.getSystemService(NotificationManager::class.java)
        val host = AppWidgetHost(app, 4876)
        org.junit.Assume.assumeFalse(LocalTime.now().hour == 23 && LocalTime.now().minute >= 58)
        val day = LocalDate.now().plusDays(1)
        val entry = CalendarEvent(UUID.randomUUID().toString(), "Biology exam", day, LocalTime.of(8, 0),
            null, EventColor.GOLD, "", starred = true, prepNote = "Bring calculator")
        val prefs = DailyAgenda.prefs(app)
        val previousTime = DailyAgenda.time(app)
        val previous = DailyAgenda.enabled(app)
        val delivered = prefs.getLong("delivered", 0)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val store = EventStore.get(app)
            try {
                scenario.onActivity { store.write(entry.id, entry) }
                val read = CountDownLatch(1)
                var saved: CalendarEvent? = null
                store.readDay(day, { saved = it.find { e -> e.id == entry.id } }, read::countDown)
                assertTrue(read.await(10, TimeUnit.SECONDS))
                assertEquals(entry, saved)

                lateinit var widget: android.appwidget.AppWidgetHostView
                scenario.onActivity {
                    host.startListening()
                    val id = host.allocateAppWidgetId()
                    assertTrue(manager.bindAppWidgetIdIfAllowed(id, ComponentName(app, DailyAgendaWidget::class.java)))
                    widget = host.createView(it, id, manager.getAppWidgetInfo(id))
                }
                val deadline = SystemClock.elapsedRealtime() + 15000
                var visible = false
                do {
                    scenario.onActivity {
                        visible = widget.findViewById<TextView>(R.id.widget_events)?.text?.contains(entry.prepNote) == true
                    }
                    if (!visible) SystemClock.sleep(100)
                } while (!visible && SystemClock.elapsedRealtime() < deadline)
                assertTrue("Widget shows the saved prep note", visible)

                prefs.edit().putBoolean("enabled", true).remove("delivered").apply()
                DailyAgenda.notify(app, day, emptyList())
                assertFalse(prefs.contains("delivered"))
                val nextMinute = LocalTime.now().plusMinutes(1)
                prefs.edit().putInt("minute", nextMinute.hour * 60 + nextMinute.minute).apply()
                DailyAgenda.schedule(app)
                val deliveryDeadline = SystemClock.elapsedRealtime() + 90000
                while (prefs.getLong("delivered", 0) != day.toEpochDay() && SystemClock.elapsedRealtime() < deliveryDeadline)
                    SystemClock.sleep(150)
                assertEquals("The evening alarm delivered the agenda", day.toEpochDay(), prefs.getLong("delivered", 0))
                val summary = notifications.activeNotifications.single { it.tag == "evening_agenda" }
                val detail = summary.notification.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString()
                assertTrue(detail.contains(entry.prepNote))
                assertTrue(detail.contains("★"))
                lateinit var activity: MainActivity
                scenario.onActivity { activity = it }
                val launcherIntent = activity.intent
                try {
                    summary.notification.contentIntent.send()
                    val openDeadline = SystemClock.elapsedRealtime() + 5000
                    var opened = false
                    do {
                        test.runOnMainSync { opened = activity.fragmentManager.findFragmentByTag(DayAgendaDialog.TAG) != null }
                        if (!opened) SystemClock.sleep(50)
                    } while (!opened && SystemClock.elapsedRealtime() < openDeadline)
                    assertTrue("Notification opens the day agenda", opened)
                } finally {
                    // ActivityScenario tracks the launcher intent when observing teardown.
                    test.runOnMainSync { activity.intent = launcherIntent }
                }
            } finally {
                host.stopListening()
                host.deleteHost()
                notifications.cancel("evening_agenda", 1)
                prefs.edit().putBoolean("enabled", previous).putInt("minute", previousTime.hour * 60 + previousTime.minute).putLong("delivered", delivered).apply()
                scenario.onActivity { store.write(entry.id, null) }
                DailyAgenda.schedule(app)
            }
        }
    }
}
