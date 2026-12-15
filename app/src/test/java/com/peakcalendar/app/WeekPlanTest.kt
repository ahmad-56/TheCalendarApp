package com.peakcalendar.app

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class WeekPlanTest {
    private val day = LocalDate.of(2026, 3, 17)
    private val morning = day.atTime(7, 0)
    private fun meeting(id: String, start: Int, end: Int?) =
        CalendarEvent(id, id, day, LocalTime.of(start, 0), end?.let { LocalTime.of(it, 0) }, EventColor.LEAF, "")
    private fun gap(start: Int, end: Int) = Opening(day.atTime(start, 0), day.atTime(end, 0))

    @Test fun meetingsCanTouchAndAnOpeningMustFitTheFullDuration() {
        val a = meeting("a", 9, 10)
        val b = meeting("b", 10, 11)
        val plan = PlannedDay(day, listOf(b, a, meeting("c", 13, 16)))
        assertFalse(a.conflictsWith(b))
        assertTrue(plan.overlaps.isEmpty())
        assertEquals(listOf(gap(11, 13), gap(16, 17)), plan.openings(morning))
        assertEquals(listOf(gap(11, 13)), plan.openings(morning, 90))
        assertEquals(listOf(gap(12, 13), gap(16, 18)), plan.openings(morning, 30, DayWindow.AFTERNOON))
        assertEquals(listOf(gap(17, 21)), plan.openings(morning, 60, DayWindow.EVENING))
    }

    @Test fun simultaneousConflictsCountOnlyOnce() {
        val plan = PlannedDay(day, listOf(meeting("a", 8, 12), meeting("b", 9, 11), meeting("c", 10, 13)))
        assertEquals(180, plan.overlaps.sumOf { it.interval.minutes })
        assertEquals(listOf(2, 3, 2), plan.overlaps.map { it.events.size })
        assertEquals(listOf(gap(13, 17)), plan.openings(morning))
    }

    @Test fun splitOvernightAndNeverSuggestPastTime() {
        val overnight = meeting("night", 21, null).copy(date = day.minusDays(1), end = LocalTime.of(10, 0))
        val plan = PlannedDay(day, listOf(overnight, meeting("early", 9, 11)))
        assertEquals(gap(9, 10), plan.overlaps.single().interval)
        assertTrue(overnight.conflictsWith(meeting("early", 9, 11)))
        assertFalse(overnight.conflictsWith(meeting("later", 10, 11)))
        assertEquals(day.atTime(11, 3), plan.openings(day.atTime(11, 2, 1)).single().start)
        assertTrue(plan.openings(morning.plusDays(1)).isEmpty())
    }

    @Test fun unknownEndBlocksTheRemainderAndAllDayBlocksTheDay() {
        val unknown = meeting("import", 12, null)
        val plan = PlannedDay(day, listOf(unknown, meeting("after", 14, 15)))
        assertTrue(plan.unknownEnd)
        assertTrue(plan.overlaps.isEmpty())
        assertEquals(listOf(gap(9, 12)), plan.openings(morning))
        assertTrue(unknown.conflictsWith(meeting("after", 14, 15)))
        val holiday = unknown.copy(start = null)
        assertTrue(PlannedDay(day, listOf(holiday)).openings(morning).isEmpty())
        assertTrue(holiday.conflictsWith(meeting("after", 14, 15)))
    }

    @Test fun daylightSavingKeepsWorkingHoursLocal() {
        val zone = ZoneId.of("America/New_York")
        for (date in listOf(LocalDate.of(2026, 3, 8), LocalDate.of(2026, 11, 1))) {
            val plan = PlannedDay(date, emptyList())
            val expected = Opening(date.atTime(9, 0), date.atTime(17, 0))
            assertEquals(expected, plan.openings(date.atStartOfDay(), zone = zone).single())
        }
    }
}
