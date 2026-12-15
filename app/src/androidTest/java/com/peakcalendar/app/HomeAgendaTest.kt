package com.peakcalendar.app

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.WeekFields
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeAgendaTest {
    private fun View.tree(): List<View> = if (this is ViewGroup)
        listOf(this) + (0 until childCount).flatMap { getChildAt(it).tree() } else listOf(this)

    private fun View.layoutAt(widthDp: Int) {
        measure(View.MeasureSpec.makeMeasureSpec(context.dp(widthDp), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        layout(0, 0, measuredWidth, measuredHeight)
    }

    @Test fun todayIllustrationFollowsTheAgendaAcrossMidnight() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                val home = HomeAgenda(host, CalendarStyle.MIDNIGHT) {}
                val marker = home.findViewById<View>(R.id.upcoming_events_button)
                    .tree().filterIsInstance<DayIllustration>().single()
                val numbers = java.text.NumberFormat.getIntegerInstance(host.resources.configuration.locales[0])
                val last = LocalDate.of(2026, 12, 31)
                home.bind(last, emptyList())
                assertEquals(numbers.format(31), marker.dayNumber)
                home.bind(last.plusDays(1), emptyList())
                assertEquals(numbers.format(1), marker.dayNumber)
            }
        }
    }

    @Test fun calendarOpensWithBothTimelinesAndUpdatesWithoutAnotherTap() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                val day = LocalDate.now()
                val next = day.plusDays(1)
                val today = CalendarEvent("1", "School fair", day, null, null, EventColor.CORAL, "")
                val train = CalendarEvent("2", "Train", day, LocalTime.of(23, 0), LocalTime.of(5, 30),
                    EventColor.OCEAN, "", next)
                val early = CalendarEvent("3", "Exam", next, LocalTime.of(9, 30), null, EventColor.LEAF, "",
                    starred = true, prepNote = "Pencils")
                val last = early.copy(id = "4", title = "Meeting about the new student project and competition",
                    start = LocalTime.of(15, 0), starred = false)
                val events = listOf(last, train, early, today)
                var action: String? = null
                host.setContentView(R.layout.calendar)
                val screen = CalendarScreen(host, {}, {}, { action = it?.id ?: "add" }, {}, {})
                val page = CalendarPage(day)
                val body = host.findViewById<View>(R.id.calendar_content)
                for (palette in CalendarStyle.entries) {
                    screen.display(page, day, palette, events, WeekFields.ISO)
                    val home = host.findViewById<HomeAgenda>(R.id.home_agenda)
                    val a = home.findViewById<View>(R.id.upcoming_events_button)
                    val b = home.findViewById<View>(R.id.tomorrow_events_button)
                    fun labels() = home.tree().filterIsInstance<TextView>().filter { it.isShown }
                    for (size in listOf(410, 320, 410)) {
                        body.layoutAt(size)
                        assertTrue(home.height > host.dp(140))
                        assertTrue(a.height >= host.dp(48) && b.height >= host.dp(48))
                        assertTrue(kotlin.math.abs(a.width - b.width) <= 1)
                        if (size == 410 && host.resources.configuration.fontScale <= 1f) {
                            val left = a.parent.parent as View
                            val right = b.parent.parent as View
                            assertEquals(left.height, right.height)
                            assertTrue(left.right < right.left || right.right < left.left)
                        }
                        val names = labels().filter { it.text in events.map { item -> item.agendaTitle } }
                        assertEquals(listOf("School fair", "Train", "Train", "★ Exam", last.title),
                            names.map { it.text.toString() })
                        assertTrue(names.all { it.height > 0 && it.width > 0 && it.layout.getEllipsisCount(0) == 0 })
                        assertTrue(names.last().lineCount > 1)
                        assertTrue(labels().any { it.text == host.agendaTime(train, next) })
                        assertTrue(labels().any { it.text == host.timeLabel(early.start!!) })
                    }
                    home.findViewById<View>(R.id.add_event).performClick()
                    assertEquals("add", action)
                    (labels().single { it.text == early.agendaTitle }.parent.parent as View).performClick()
                    assertEquals(early.id, action)
                    screen.updateEvents(page, day, listOf(early))
                    assertFalse(labels().any { it.text == train.title })
                    assertEquals(1, labels().count { it.text == host.getString(R.string.open_day) })
                    screen.updateEvents(page, day, emptyList())
                    body.layoutAt(410)
                    assertTrue(a.height >= host.dp(48) && b.height >= host.dp(48))
                    assertTrue(home.findViewById<View>(R.id.home_import).isShown)
                    assertEquals(2, labels().count { it.text == host.getString(R.string.open_day) })
                    screen.display(page.pick(next, day), day, palette, events, WeekFields.ISO)
                    assertTrue(host.findViewById<View>(R.id.agenda).isShown)
                    assertNull(host.findViewById<View>(R.id.home_agenda))
                    screen.display(page, day, palette, events, WeekFields.ISO)
                    assertTrue(host.findViewById<View>(R.id.home_agenda).isShown)
                }
            }
        }
    }
}
