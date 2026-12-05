package com.peakcalendar.app

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class EventChangesTest {
    private val day = LocalDate.of(2026, 12, 4)
    private val event = CalendarEvent("one", "Lunch", day, LocalTime.NOON, LocalTime.of(13, 0), EventColor.LEAF, "")

    @Test fun pendingEventsAreVisibleBeforeDiskAndFailedWritesRollBackIndividually() {
        val state = EventChanges()
        val create = EventChanges.Change(event.id, event)
        state.stage(create)
        assertEquals(listOf(event), state.snapshot().onDate(day))
        val edit = EventChanges.Change(event.id, event.copy(title = "Later edit"))
        state.stage(edit)
        state.load(emptyList())
        state.finish(create, false)
        assertEquals(listOf(edit.event), state.snapshot())
        state.finish(edit, true)
        val delete = EventChanges.Change(event.id, null)
        state.stage(delete)
        assertEquals(emptyList<CalendarEvent>(), state.snapshot())
        state.finish(delete, false)
        assertEquals(listOf(edit.event), state.snapshot())
    }

    @Test fun agendaShowsOnlyTheSelectedDayWithAllDayFirst() {
        val allDay = event.copy(id = "two", start = null, end = null)
        val other = event.copy(date = day.minusDays(1), endDate = day.minusDays(1))
        assertEquals(listOf(allDay, event), listOf(other, event, allDay).onDate(day))
    }

    @Test fun upcomingSkipsPastStartsAndAcceptsFutureAllDayEvents() {
        val tomorrow = day.plusDays(1)
        val allDay = event.copy(id = "future", date = tomorrow, endDate = tomorrow, start = null, end = null)
        val events = listOf(allDay, event)
        assertEquals(event, events.nextEvent(day.atTime(11, 59)))
        assertEquals(allDay, events.nextEvent(day.atTime(12, 1)))
        assertEquals(null, events.nextEvent(tomorrow.plusDays(1).atStartOfDay()))
    }

    @Test fun overnightEventsAppearOnBothDates() {
        val next = day.plusDays(1)
        val overnight = event.copy(start = LocalTime.of(23, 30), end = LocalTime.of(1, 0), endDate = next)
        assertEquals(listOf(overnight), listOf(overnight).onDate(day))
        assertEquals(listOf(overnight), listOf(overnight).onDate(next))
        assertEquals(emptyList<CalendarEvent>(), listOf(overnight).onDate(next.plusDays(1)))
    }

    @Test fun dayCountsIncludeOverlappingSpansOnlyInTheVisibleRange() {
        val next = day.plusDays(1)
        val ongoing = event.copy(date = day.minusYears(1), endDate = next)
        val future = event.copy(date = next.plusDays(1), endDate = next.plusYears(1))
        val outside = event.copy(date = day.minusDays(1), endDate = day.minusDays(1))
        val events = listOf(event, ongoing, future, outside)
        assertEquals(listOf(2, 1, 1), events.countsByDay(day, next.plusDays(1)).toList())
    }

    @Test fun agendaGroupsKeepEachDayInOrderAndIncludeOverlappingEvents() {
        val last = day.plusDays(6)
        val spanning = event.copy(id = "spanning", date = day.minusDays(1), endDate = day.plusDays(1))
        val allDay = event.copy(id = "all-day", start = null, end = null, date = day.plusDays(1), endDate = last.plusDays(1))
        val outside = event.copy(date = day.minusDays(3), endDate = day.minusDays(2))
        val events = listOf(event, allDay, outside, spanning)
        val days = List(7) { day.plusDays(it.toLong()) }
        val groups = events.byDay(day, last)
        assertEquals(days, groups.keys.toList())
        assertEquals(days.associateWith(events::onDate), groups)
    }
}
