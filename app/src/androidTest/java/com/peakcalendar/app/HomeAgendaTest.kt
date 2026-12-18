package com.peakcalendar.app

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.EditText
import android.widget.CheckBox
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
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
                val caption = home.findViewById<TextView>(R.id.today_caption)
                val today = caption.text.toString()
                assertTrue(today.startsWith(host.getString(R.string.today)))
                assertEquals(numbers.format(31), marker.dayNumber)
                home.bind(last.plusDays(1), emptyList(), last)
                assertEquals(today, caption.text.toString())
                home.bind(last.plusDays(1), emptyList())
                assertNotEquals(today, caption.text.toString())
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
                        val add = home.findViewById<View>(R.id.add_event)
                        assertEquals(host.dp(48), add.width)
                        assertEquals(host.getString(R.string.add_event), add.contentDescription)
                        val caption = home.findViewById<TextView>(R.id.today_caption)
                        assertTrue(caption.width > 0 && caption.height > 0)
                        assertEquals(0, caption.layout.getEllipsisCount(0))
                        assertTrue(home.height > host.dp(140))
                        assertTrue(a.height >= host.dp(48) && b.height >= host.dp(48))
                        assertTrue(kotlin.math.abs(a.width - b.width) <= 1)
                        if (size == 410 && host.resources.configuration.fontScale <= 1f) {
                            val left = a.parent.parent as View
                            val right = b.parent.parent as View
                            assertEquals(left.height, right.height)
                            assertTrue(left.right < right.left || right.right < left.left)
                        }
                        val names = labels().filter { it.text.toString() in events.map { item -> item.agendaTitle } }
                        assertEquals(listOf("School fair", "Train", "Train", "★ Exam", last.title),
                            names.map { it.text.toString() })
                        assertTrue(names.all { it.height > 0 && it.width > 0 && it.layout.getEllipsisCount(0) == 0 })
                        assertTrue(names.last().lineCount > 1)
                        assertTrue(labels().any { it.text == host.agendaTime(train, next) })
                        assertTrue(labels().any { it.text == host.timeLabel(early.start!!) })
                    }
                    home.findViewById<View>(R.id.add_event).performClick()
                    assertEquals("add", action)
                    val star = labels().single { it.text.toString() == early.agendaTitle }
                    assertEquals(1, (star.text as android.text.Spanned).getSpans(0, 1, android.text.style.ImageSpan::class.java).size)
                    (star.parent.parent as View).performClick()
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
                    val selected = host.findViewById<HomeAgenda>(R.id.home_agenda)
                    assertTrue(selected.isShown)
                    val first = selected.findViewById<View>(R.id.upcoming_events_button)
                    val following = selected.findViewById<View>(R.id.tomorrow_events_button)
                    assertTrue(first.contentDescription.startsWith(host.getString(R.string.tomorrow)))
                    assertTrue(following.contentDescription.startsWith(host.planDate(next.plusDays(1), false)))
                    assertTrue(selected.tree().filterIsInstance<TextView>().any { it.text.toString() == early.agendaTitle })
                    screen.display(page, day, palette, events, WeekFields.ISO)
                    assertTrue(host.findViewById<View>(R.id.home_agenda).isShown)
                }
            }
        }
    }

    @Test fun nextMonthUsesTheSameCardsAndOpensItsOwnDates() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                val today = LocalDate.now()
                val first = today.plusMonths(1).withDayOfMonth(1)
                val second = first.plusDays(1)
                host.setContentView(R.layout.calendar)
                val screen = CalendarScreen(host, {}, {}, {}, {}, {})
                val item = CalendarEvent("trial", "Next month", second, null, null, EventColor.LEAF, "")
                screen.display(CalendarPage(today), today, CalendarStyle.SORBET, emptyList(), WeekFields.ISO)
                val old = host.findViewById<View>(R.id.period)
                screen.display(CalendarPage(first), today, CalendarStyle.SORBET, listOf(item), WeekFields.ISO)
                assertNotSame(old, host.findViewById<View>(R.id.period))
                val home = host.findViewById<HomeAgenda>(R.id.home_agenda)
                assertTrue(home.tree().filterIsInstance<TextView>().any { it.text == item.title })
                home.findViewById<View>(R.id.tomorrow_events_button).performClick()
                val sheet = host.fragmentManager.findFragmentByTag(DayAgendaDialog.TAG) as DayAgendaDialog
                val root = sheet.dialog.window!!.decorView
                val close = root.tree().filterIsInstance<TextView>().single { it.text == "×" }
                assertNull(close.background)
                assertEquals(host.dp(48), close.layoutParams.width)
                fun assertDate(day: LocalDate) {
                    val label = root.findViewById<TextView>(R.id.agenda_date)
                    assertEquals(day.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, host.resources.configuration.locales[0]),
                        label.text.toString())
                    assertEquals(host.calendarDate(day, year = day.year != today.year),
                        label.contentDescription)
                }
                assertDate(second)
                val tab = root.findViewById<View>(R.id.agenda_first_tab)
                assertTrue(tab.contentDescription.startsWith(host.planDate(first, false)))
                tab.performClick()
                assertDate(first)
                sheet.dismiss()
            }
        }
    }

    @Test fun dayBadgesKeepSpaceBesideLabelsAndStackWithLargeText() {
        val test = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        test.runOnMainSync {
            val context = test.targetContext
            for (scale in listOf(1f, 1.6f)) {
                val config = android.content.res.Configuration(context.resources.configuration).apply { fontScale = scale }
                val themed = context.createConfigurationContext(config)
                val tab = AgendaTab(themed, CalendarStyle.CITRUS, 1) {}
                tab.bind(themed.getString(R.string.tomorrow), 12, true)
                tab.layoutAt(if (scale == 1f) 158 else 136)
                val label = tab.getChildAt(0) as TextView
                val count = tab.getChildAt(1) as TextView
                assertEquals("12", count.text.toString())
                if (scale == 1f) {
                    assertTrue(label.paddingEnd >= themed.dp(6))
                    assertTrue(label.bottom > count.top)
                } else assertTrue(count.top >= label.bottom)
                assertTrue(count.bottom <= tab.height && count.left >= 0 && count.right <= tab.width)
            }
        }
    }

    @Test fun timelineFollowsBothDatesAndUpdatesTheOtherBadgeBeforeSwitching() {
        val first = LocalDate.of(2034, 12, 31)
        val second = first.plusDays(1)
        val train = CalendarEvent(java.util.UUID.randomUUID().toString(), "Overnight train", first,
            LocalTime.of(21, 0), LocalTime.of(6, 30), EventColor.LEAF, "", second)
        val fair = CalendarEvent(java.util.UUID.randomUUID().toString(), "School fair", second,
            null, null, EventColor.CORAL, "", starred = true, prepNote = "Bring sketches", location = "Hall B")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val ready = CountDownLatch(1)
            scenario.onActivity { EventStore.get(it.application).refreshReminders { ready.countDown() } }
            assertTrue(ready.await(30, TimeUnit.SECONDS))
            scenario.onActivity { host ->
                val store = EventStore.get(host.application)
                val a = store.events.onDate(first).size
                val b = store.events.onDate(second).size
                fun events(n: Int) = host.resources.getQuantityString(R.plurals.event_count, n, n)
                try {
                    store.write(train.id, train)
                    DayAgendaDialog.open(host, first, CalendarStyle.CITRUS)
                    val sheet = host.fragmentManager.findFragmentByTag(DayAgendaDialog.TAG) as DayAgendaDialog
                    val root = sheet.dialog.window!!.decorView
                    val firstTab = root.findViewById<View>(R.id.agenda_first_tab)
                    val secondTab = root.findViewById<View>(R.id.agenda_second_tab)
                    val count = root.findViewById<TextView>(R.id.agenda_count)
                    assertTrue(count.text.endsWith(events(a + 1)))
                    assertTrue(secondTab.contentDescription.contains(events(b + 1)))
                    store.write(fair.id, fair)
                    assertTrue(secondTab.contentDescription.contains(events(b + 2)))
                    assertTrue(firstTab.contentDescription.contains(events(a + 1)))
                    repeat(3) { secondTab.performClick(); firstTab.performClick() }
                    secondTab.performClick()
                    assertTrue(count.text.endsWith(events(b + 2)))
                    val list = root.tree().filterIsInstance<Timeline>().single()
                    val rows = list.tree().filterIsInstance<TextView>().map { it.text.toString() }
                    assertTrue(rows.indexOf(fair.agendaTitle) in 0 until rows.indexOf(train.title))
                    assertTrue(rows.containsAll(listOf(fair.location, fair.prepNote)))
                    assertEquals(b + 2, list.childCount)
                    sheet.dismiss()
                } finally {
                    store.write(fair.id, null)
                    store.write(train.id, null)
                }
            }
        }
    }

    @Test fun weekHasOneScrollingSurfaceAndSevenCards() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                val day = LocalDate.now()
                host.setContentView(R.layout.calendar)
                val screen = CalendarScreen(host, {}, {}, {}, {}, {})
                screen.display(CalendarPage(day, CalendarMode.WEEK), day, CalendarStyle.SORBET,
                    List(55) { CalendarEvent("id$it", "Test $it", day, null, null, EventColor.LEAF, "") }, WeekFields.ISO)
                val page = host.findViewById<android.widget.ScrollView>(R.id.calendar_scroll)
                val body = host.findViewById<View>(R.id.calendar_content)
                body.layoutAt(390)
                assertEquals(1, page.tree().filterIsInstance<android.widget.ScrollView>().size)
                val cards = page.findViewById<ViewGroup>(R.id.week_list)
                assertEquals(7, cards.childCount)
                assertEquals(3, cards.tree().filterIsInstance<android.widget.TextView>()
                    .count { it.text.startsWith("Test ") })
                assertEquals(host.getString(R.string.week_view_all, 55),
                    cards.findViewById<android.widget.Button>(R.id.week_view_all).text.toString())
                assertTrue(cards.height >= cards.getChildAt(6).bottom)
                assertTrue(body.height >= cards.height)
                cards.findViewById<View>(R.id.week_view_all).performClick()
                val sheet = host.fragmentManager.findFragmentByTag(DayAgendaDialog.TAG) as DayAgendaDialog
                assertEquals(day.toEpochDay(), sheet.arguments.getLong("first"))
                assertTrue(sheet.arguments.getBoolean("single"))
                assertFalse(sheet.arguments.getBoolean("live"))
                sheet.dismiss()
            }
        }
    }

    @Test fun holdingPreviewsAnEventAndTappingEditsItWithOptionalFieldsIntact() {
        val event = CalendarEvent(java.util.UUID.randomUUID().toString(), "Design review", LocalDate.now(),
            LocalTime.of(9, 0), LocalTime.of(10, 0), EventColor.LEAF, "Project notes",
            starred = true, prepNote = "Bring sketches", location = "Studio B")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val ready = CountDownLatch(1)
            scenario.onActivity { EventStore.get(it.application).refreshReminders { ready.countDown() } }
            assertTrue(ready.await(30, TimeUnit.SECONDS))
            try {
                scenario.onActivity { host ->
                    val manager = host.fragmentManager
                    EventStore.get(host.application).write(event.id, event)
                    val home = host.findViewById<HomeAgenda>(R.id.home_agenda)
                    val entry = home.tree().single { it.contentDescription?.startsWith(event.title) == true }
                    entry.performLongClick()
                    val first = manager.findFragmentByTag(EventDetailsSheet.TAG) as EventDetailsSheet
                    assertNull(manager.findFragmentByTag("event-editor"))
                    val labels = first.dialog.window!!.decorView.tree().filterIsInstance<TextView>().map { it.text.toString() }
                    assertTrue(labels.containsAll(listOf(event.title, event.location, event.notes, event.prepNote)))
                    first.dismiss()
                    manager.executePendingTransactions()
                    entry.performClick()
                    manager.executePendingTransactions()
                    val fromHome = manager.findFragmentByTag("event-editor") as EventEditorDialog
                    assertEquals(event.id, fromHome.arguments.getString("eventId"))
                    fromHome.dismiss()
                    manager.executePendingTransactions()
                    home.findViewById<View>(R.id.upcoming_events_button).performClick()
                    val agenda = manager.findFragmentByTag(DayAgendaDialog.TAG) as DayAgendaDialog
                    agenda.dialog.window!!.decorView.tree().single { it.contentDescription?.startsWith(event.agendaTitle) == true }
                        .performClick()
                    assertNull(manager.findFragmentByTag(EventDetailsSheet.TAG))
                    manager.executePendingTransactions()
                    assertNull(manager.findFragmentByTag(DayAgendaDialog.TAG))
                    val dialog = (manager.findFragmentByTag("event-editor") as EventEditorDialog).dialog
                    assertFalse(dialog.findViewById<View>(R.id.event_prep_field).isShown)
                    val star = dialog.findViewById<CheckBox>(R.id.star_event)
                    assertTrue(star.isChecked)
                    repeat(9) { star.performClick() }
                    assertFalse(star.isChecked)
                    dialog.findViewById<View>(R.id.more_options).performClick()
                    assertTrue(dialog.findViewById<View>(R.id.event_prep_field).isShown)
                }
                scenario.recreate()
                scenario.onActivity { host ->
                    val dialog = (host.fragmentManager.findFragmentByTag("event-editor") as EventEditorDialog).dialog
                    assertFalse(dialog.findViewById<CheckBox>(R.id.star_event).isChecked)
                    for ((id, text) in listOf(R.id.event_location_field to event.location,
                        R.id.event_prep_field to event.prepNote, R.id.event_notes_field to event.notes)) {
                        val field = dialog.findViewById<EditText>(id)
                        assertTrue(field.isShown)
                        assertEquals(text, field.text.toString())
                    }
                    dialog.findViewById<View>(R.id.more_options).performClick()
                    dialog.findViewById<View>(R.id.save_event).performClick()
                    val saved = EventStore.get(host.application).events.single { it.id == event.id }
                    assertEquals(event.copy(starred = false), saved)
                }
            } finally {
                scenario.onActivity { EventStore.get(it.application).write(event.id, null) }
            }
        }
    }
}
