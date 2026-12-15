package com.peakcalendar.app

import android.view.View
import android.widget.ScrollView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@Suppress("DEPRECATION")
@RunWith(AndroidJUnit4::class)
class YearPlannerTest {
    @Test fun keyDateOpensExactEventAndBackRestoresYear() {
        val date = LocalDate.now().withDayOfYear(1)
        val event = CalendarEvent(UUID.randomUUID().toString(), "Winter trip", date, LocalTime.of(9, 0),
            LocalTime.of(12, 0), EventColor.GOLD, "", starred = true, location = "Hunza")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val ready = CountDownLatch(1)
            scenario.onActivity { EventStore.get(it.application).refreshReminders { ready.countDown() } }
            assertTrue(ready.await(20, TimeUnit.SECONDS))
            try {
                scenario.onActivity { host ->
                    val store = EventStore.get(host.application)
                    store.write(event.id, event)
                    host.findViewById<View>(R.id.year_mode).performClick()
                    assertNull(host.findViewById<View>(R.id.upcoming_events_button))
                    assertTrue(host.findViewById<View>(R.id.key_event).contentDescription.contains(event.title))
                }
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                scenario.onActivity { host ->
                    val scroll = host.findViewById<ScrollView>(R.id.calendar_scroll)
                    scroll.scrollTo(0, 50)
                    host.findViewById<View>(R.id.key_dates).performClick()
                    val manager = host.fragmentManager
                    manager.executePendingTransactions()
                    val sheet = manager.findFragmentByTag(PlannerSheet.TAG) as KeyDateSheet
                    sheet.dialog.findViewById<View>(R.id.key_event).performClick()
                    manager.executePendingTransactions()
                    val editor = manager.findFragmentByTag("event-editor") as EventEditorDialog
                    assertEquals(event.id, editor.arguments.getString("eventId"))
                    assertTrue(host.findViewById<View>(R.id.month_mode).isSelected)
                    editor.dismiss()
                    manager.executePendingTransactions()
                    host.returnFromPage()
                }
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                scenario.onActivity { host ->
                    assertTrue(host.findViewById<View>(R.id.year_mode).isSelected)
                    assertEquals(50, host.findViewById<ScrollView>(R.id.calendar_scroll).scrollY)
                    val store = EventStore.get(host.application)
                    store.write(event.id, event.copy(starred = false))
                    assertNull(host.findViewById<View>(R.id.key_event))
                    host.findViewById<View>(R.id.next).performClick()
                    assertNull(host.findViewById<View>(R.id.key_dates))
                }
            } finally {
                scenario.onActivity { EventStore.get(it.application).write(event.id, null) }
            }
        }
    }
}
