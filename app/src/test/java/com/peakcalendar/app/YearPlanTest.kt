package com.peakcalendar.app

import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class YearPlanTest {
    private val now = LocalDateTime.of(2028, 2, 28, 10, 30)
    private val today = now.toLocalDate()
    private val base = CalendarEvent("a", "A", today, null, null, EventColor.LEAF, "", starred = true)
    private fun at(id: String, days: Long, hour: Int) = base.copy(id = id, date = today.plusDays(days),
        endDate = today.plusDays(days), start = LocalTime.of(hour, 0))

    @Test fun focusFollowsTheClockAndCountsCalendarDaysAcrossLeapDay() {
        val morning = at("morning", 0, 9)
        val noon = at("noon", 0, 12)
        val march = at("march", 2, 8)
        val plan = YearPlan(2028, listOf(march, noon, morning, at("not starred", 0, 11).copy(starred = false)))
        assertEquals(listOf(morning, noon, march), plan.stars)
        assertEquals(noon, plan.focus(now))
        assertEquals(march, plan.focus(now.plusHours(2)))
        assertEquals(2, march.daysFrom(now))
        assertEquals(1, march.daysFrom(now.plusDays(1)))
        assertEquals(march, plan.focus(now.plusYears(1)))
        assertTrue(morning.hasStartedBefore(now))
        assertEquals(base, YearPlan(2028, listOf(noon, base)).focus(now))
    }

    @Test fun starsBelongToTheirStartYearAndDisappearWhenRemovedFromVisibleEvents() {
        val newYear = base.copy(date = today.withDayOfYear(366), endDate = today.withDayOfYear(366).plusDays(2))
        assertEquals(listOf(newYear), YearPlan(2028, listOf(newYear)).stars)
        assertTrue(YearPlan(2029, listOf(newYear)).stars.isEmpty())
        assertFalse(YearPlan(2028, emptyList()).hasEvents)
        val plain = YearPlan(2028, listOf(base.copy(starred = false)))
        assertTrue(plain.hasEvents)
        assertNull(plain.focus(now))
    }
}
