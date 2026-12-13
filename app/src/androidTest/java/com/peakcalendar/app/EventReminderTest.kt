package com.peakcalendar.app

import android.app.Application
import android.app.NotificationManager
import android.os.Build
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDateTime
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EventReminderTest {
    @Test fun editingAfterDeliveryKeepsTheReminderAndDoesNotNotifyTwice() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext.applicationContext as Application
        if (Build.VERSION.SDK_INT >= 33) instrumentation.uiAutomation.grantRuntimePermission(
            context.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        val notifications = context.getSystemService(NotificationManager::class.java)
        val start = LocalDateTime.now().plusMinutes(10).withSecond(0).withNano(0)
        val event = CalendarEvent(UUID.randomUUID().toString(), "Review", start.toLocalDate(),
            start.toLocalTime(), null, EventColor.LEAF, "", reminders = setOf(15))
        lateinit var store: EventStore
        fun reconcile() {
            val done = java.util.concurrent.CountDownLatch(1)
            instrumentation.runOnMainSync { store.refreshReminders(done::countDown) }
            assertTrue(done.await(15, java.util.concurrent.TimeUnit.SECONDS))
            instrumentation.waitForIdleSync()
        }
        try {
            instrumentation.runOnMainSync {
                store = EventStore.get(context)
                store.write(event.id, event)
            }
            reconcile()
            val deadline = SystemClock.elapsedRealtime() + 10_000
            while (notifications.activeNotifications.none { it.tag == event.id } && SystemClock.elapsedRealtime() < deadline) {
                SystemClock.sleep(50)
            }
            assertTrue(notifications.activeNotifications.any { it.tag == event.id })
            notifications.cancel(event.id, 1)

            androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { host ->
                    val editor = EventEditorDialog.new(event.date, event, CalendarStyle.SORBET)
                    editor.show(host.fragmentManager, "event-editor")
                    host.fragmentManager.executePendingTransactions()
                    val dialog = editor.dialog
                    dialog.findViewById<android.widget.EditText>(R.id.event_title_field).setText("Updated review")
                    val save = dialog.findViewById<android.widget.Button>(R.id.save_event)
                    editor.pickedReminder(30)
                    save.performClick()
                    assertTrue("A newly selected past reminder must be rejected", dialog.isShowing)
                    editor.pickedReminder(15)
                    save.performClick()
                    host.fragmentManager.executePendingTransactions()
                    assertFalse("An unchanged reminder must allow edits", dialog.isShowing)
                }
                reconcile()
                instrumentation.runOnMainSync {
                    assertEquals(event.copy(title = "Updated review"), store.events.single { it.id == event.id })
                }
                assertFalse(notifications.activeNotifications.any { it.tag == event.id })
                instrumentation.runOnMainSync { store.write(event.id, event.copy(reminders = setOf(0))) }
                reconcile()
                context.openOrCreateDatabase("events.db", 0, null).use { db ->
                    db.rawQuery("SELECT notified FROM event_reminders WHERE event_id=?", arrayOf(event.id)).use {
                        assertTrue(it.moveToFirst())
                        assertEquals("A rescheduled reminder must be pending", 0, it.getInt(0))
                    }
                }
            }
        } finally {
            instrumentation.runOnMainSync { EventStore.get(context).write(event.id, null) }
        }
    }

    @Test fun savedReminderFiresAndDeletedReminderStaysCancelled() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext.applicationContext as Application
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        }
        val notifications = context.getSystemService(NotificationManager::class.java)
        val due = LocalDateTime.now().plusSeconds(12)
        val keep = CalendarEvent(UUID.randomUUID().toString(), "Calendar reminder test", due.toLocalDate(),
            due.toLocalTime(), null, EventColor.LEAF, "", reminders = setOf(0))
        val remove = keep.copy(id = UUID.randomUUID().toString())
        try {
            instrumentation.runOnMainSync {
                val store = EventStore.get(context)
                store.write(keep.id, keep)
                store.write(remove.id, remove)
                store.write(remove.id, null)
            }
            val deadline = SystemClock.elapsedRealtime() + 90_000
            while (notifications.activeNotifications.none { it.tag == keep.id } && SystemClock.elapsedRealtime() < deadline) {
                SystemClock.sleep(250)
            }
            val delivered = notifications.activeNotifications
            assertEquals(1, delivered.count { it.tag == keep.id })
            assertFalse(delivered.any { it.tag == remove.id })
            assertNotNull(delivered.single { it.tag == keep.id }.notification.contentIntent)
        } finally {
            instrumentation.runOnMainSync { EventStore.get(context).write(keep.id, null) }
        }
    }
}
