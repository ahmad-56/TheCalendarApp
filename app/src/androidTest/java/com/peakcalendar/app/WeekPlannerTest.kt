package com.peakcalendar.app

import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@Suppress("DEPRECATION")
@RunWith(AndroidJUnit4::class)
class WeekPlannerTest {
    private fun View.labels(): List<Button> = when (this) {
        is Button -> listOf(this)
        is ViewGroup -> (0 until childCount).flatMap { getChildAt(it).labels() }
        else -> emptyList()
    }

    @Test fun choosingAnOpeningCreatesAnUnsavedDraft() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val ready = CountDownLatch(1)
            scenario.onActivity { EventStore.get(it.application).refreshReminders { ready.countDown() } }
            assertTrue(ready.await(15, TimeUnit.SECONDS))
            scenario.onActivity { host ->
                val store = EventStore.get(host.application)
                val initial = store.events
                val date = LocalDate.now().plusWeeks(3)
                val next = date.plusDays(1)
                val events = listOf(
                    CalendarEvent("planA", "Lecture", date, LocalTime.of(9, 0), LocalTime.of(11, 0), EventColor.LEAF, ""),
                    CalendarEvent("planB", "Lab", date, LocalTime.of(10, 30), LocalTime.of(11, 0), EventColor.OCEAN, "")
                )
                val plan = PlannedDay(date, events)
                assertEquals(30, plan.overlaps.single().interval.minutes)
                val agenda = WeeklyAgenda(host, CalendarStyle.SORBET) {}
                agenda.bind(date, LocalDate.now(), events.byDay(date, date.plusDays(6)))
                assertNotNull(agenda.findViewById<View>(R.id.week_overlap))
                WeekSheet.show(host, next, next, false)
                val manager = host.fragmentManager
                manager.executePendingTransactions()
                val sheet = manager.findFragmentByTag(PlannerSheet.TAG) as WeekSheet
                val scroll = sheet.dialog.findViewById<View>(R.id.planner_scroll)
                scroll.labels().single { it.text == host.getString(R.string.plan_minutes, 90) }.performClick()
                scroll.findViewById<View>(R.id.week_slot).performClick()
                manager.executePendingTransactions()
                val draft = manager.findFragmentByTag("event-editor") as EventEditorDialog
                assertTrue(draft.arguments.getBoolean("planned"))
                assertEquals(next.toString(), draft.arguments.getString("date"))
                assertEquals("09:00", draft.arguments.getString("start"))
                assertEquals("10:30", draft.arguments.getString("end"))
                assertEquals(initial, store.events)
                draft.dismiss()
            }
        }
    }
}
