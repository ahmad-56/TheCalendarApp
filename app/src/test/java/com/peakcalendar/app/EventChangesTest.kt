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

    @Test fun twoDayScheduleKeepsEveryEventAndRollsOverAtMidnight() {
        val last = LocalDate.of(2026, 12, 31)
        val next = last.plusDays(1)
        val trip = event.copy(id = "trip", date = last, endDate = next, start = LocalTime.of(22, 0))
        val allDay = event.copy(id = "holiday", date = next, endDate = next, start = null, end = null)
        val meetings = (8..18).map { hour ->
            event.copy(id = "m$hour", date = next, endDate = next, start = LocalTime.of(hour, 0), end = null)
        }
        val events = meetings.reversed() + listOf(event, trip, allDay)
        val agenda = events.byDay(last, next)
        assertEquals(listOf(trip), agenda[last])
        assertEquals(listOf(allDay, trip) + meetings, agenda[next])
        assertEquals(events.onDate(next), agenda[next])
        val afterMidnight = events.byDay(next, next.plusDays(1))
        assertEquals(agenda[next], afterMidnight[next])
        assertEquals(emptyList<CalendarEvent>(), afterMidnight[next.plusDays(1)])
    }

    @Test fun compactAgendaReservesRoomForALaterStarInTimeOrder() {
        val first = event.copy(start = LocalTime.of(8, 0))
        val second = event.copy(id = "two", start = LocalTime.of(9, 0))
        val star = event.copy(id = "three", starred = true, prepNote = "Bring calculator")
        assertEquals(listOf(first, star), listOf(star, second, first).onDate(day).compactAgenda())
        assertEquals(listOf(first, second), listOf(first, second).compactAgenda())
        assertEquals(listOf(star), listOf(star).compactAgenda())
        assertEquals(emptyList<CalendarEvent>(), emptyList<CalendarEvent>().compactAgenda())
    }

    @Test fun nowBarIncludesTwentyMinuteBoundaryAcrossMidnightAndSkipsAllDay() {
        val now = java.time.Instant.parse("2026-12-04T23:50:00Z")
        val utc = java.time.ZoneOffset.UTC
        val nextDay = day.plusDays(1)
        val timed = event.copy(date = nextDay, endDate = nextDay, start = LocalTime.of(0, 10), end = null)
        val allDay = timed.copy(id = "all", start = null)
        val entries = listOf(allDay, timed)
        val next = requireNotNull(entries.nextTimedStart(now, utc))
        assertEquals(timed, next.event)
        assertEquals(false, next.inWindow(now.minusMillis(1)))
        assertEquals(true, next.inWindow(now))
        assertEquals(true, next.inWindow(next.instant.minusMillis(1)))
        assertEquals(null, entries.nextTimedStart(next.instant, utc))
        assertEquals(null, listOf(allDay).nextTimedStart(now, utc))
    }

    @Test fun liveBannerKeepsTheFirstEventThroughMidnightAndHandsOffAtItsEnd() {
        val zone = java.time.ZoneOffset.UTC
        val first = event.copy(start = LocalTime.of(23, 30), endDate = day.plusDays(1), end = LocalTime.of(0, 20))
        val second = first.copy(id = "second", start = LocalTime.of(23, 50), end = LocalTime.of(1, 0))
        val all = listOf(second, first, first.copy(id = "without-end", end = null))
        val start = day.atTime(first.start).toInstant(zone)
        assertEquals(null, all.liveAt(start.minusMillis(1), zone))
        assertEquals(first, all.liveAt(start, zone)?.event)
        assertEquals(first, all.liveAt(start.plusSeconds(2999), zone)?.event)
        assertEquals(second, all.liveAt(start.plusSeconds(3000), zone)?.event)
        assertEquals(null, all.liveAt(start.plusSeconds(5400), zone))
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

    @Test fun monthMarksUseFourAgendaColorsWithoutDroppingDuplicatesOrImportedColors() {
        val next = day.plusDays(1)
        val imported = 0xff2387be.toInt()
        val trip = event.copy(id = "trip", date = day.minusYears(1), endDate = next,
            start = null, end = null, importedColor = imported)
        val meetings = listOf(EventColor.CORAL, EventColor.CORAL, EventColor.VIOLET, EventColor.OCEAN)
            .mapIndexed { i, color -> event.copy(id = "e$i", start = LocalTime.of(8 + i, 0), color = color) }
        val lateStar = event.copy(id = "star", starred = true)
        val events = listOf(lateStar) + meetings.reversed() + trip
        val marks = events.monthEventColors(day, next.plusDays(1))
        assertEquals(listOf(imported, EventColor.CORAL.argb, EventColor.CORAL.argb, EventColor.VIOLET.argb),
            marks[0].toList())
        assertEquals(listOf(imported), marks[1].toList())
        assertEquals(emptyList<Int>(), marks[2].toList())
        assertEquals(6, events.countsByDay(day, day).single())
        assertEquals(1, events.countsByDay(day, day, starredOnly = true).single())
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
