package com.peakcalendar.app

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarMonthTest {
    @Test fun compactMonthsKeepEveryDateInItsWeekdayAndFoldOnlyIntoRowOne() {
        for (firstDay in DayOfWeek.values()) for (year in 2024..2051) for (month in 1..12) {
            val ym = YearMonth.of(year, month)
            val calendar = CalendarMonth(ym, WeekFields.of(firstDay, 4))
            val rows = calendar.compactRows
            assertEquals(5, rows.size)
            val dates = rows.flatten()
            assertEquals(35, dates.distinct().size)
            assertEquals((1..ym.lengthOfMonth()).toList(), dates.filter { YearMonth.from(it) == ym }.map { it.dayOfMonth }.sorted())
            rows.forEachIndexed { row, days ->
                days.forEachIndexed { column, date ->
                    assertEquals(calendar.weekdays[column], date.dayOfWeek)
                    if (YearMonth.from(date) != ym) {
                        assertEquals(calendar.weeks.first().dates[column].plusWeeks(row.toLong()), date)
                    }
                }
            }
            for ((week, original) in calendar.weeks.withIndex()) for ((column, date) in original.dates.withIndex()) {
                if (YearMonth.from(date) == ym) {
                    assertEquals(date, rows[if (week == 5) 0 else week][column])
                    assertEquals(date.dayOfWeek, calendar.weekdays[column])
                }
            }
        }
    }

    @Test fun englishDatesUseOrdinalsIncludingTheTeenExceptions() {
        for ((day, expected) in mapOf(1 to "1st", 3 to "3rd", 11 to "11th", 12 to "12th", 13 to "13th", 22 to "22nd", 31 to "31st")) {
            assertEquals("$expected December", LocalDate.of(2026, 12, day).englishMonthDay(Locale.US))
        }
    }

    @Test fun progressUsesTheYearBeingViewedIncludingLeapDays() {
        val today = LocalDate.of(2024, 2, 29)
        val current = YearProgress(2024, today)
        assertEquals(60, current.elapsed)
        assertEquals(366, current.total)
        assertEquals(60.0 / 366, current.fraction, 0.0)
        assertEquals(1.0, YearProgress(2023, today).fraction, 0.0)
        assertEquals(0.0, YearProgress(2025, today).fraction, 0.0)
        assertEquals(366, YearProgress(2024, LocalDate.of(2025, 1, 1)).elapsed)
        assertEquals(1, YearProgress(2025, LocalDate.of(2025, 1, 1)).elapsed)
    }

    @Test fun monthOpensAccordingToLocalMidnight() {
        val time = Instant.parse("2026-11-30T20:00:00Z")
        val karachi = time.atZone(ZoneId.of("Asia/Karachi")).toLocalDate()
        val utc = time.atZone(ZoneId.of("UTC")).toLocalDate()
        assertEquals(YearMonth.of(2026, 12), CalendarPage.today(karachi).month)
        assertEquals(YearMonth.of(2026, 11), CalendarPage.today(utc).month)
    }

    @Test fun weekNumbersFollowRegionalRulesAtNewYear() {
        val month = YearMonth.of(2021, 1)
        val uk = CalendarMonth(month, Locale.UK)
        val us = CalendarMonth(month, Locale.US)
        assertEquals(53, uk.weeks.first().number)
        assertEquals(1, us.weeks.first().number)
        assertEquals(LocalDate.of(2020, 12, 28), uk.weeks.first().dates.first())
        assertEquals(LocalDate.of(2020, 12, 27), us.weeks.first().dates.first())
        assertEquals(listOf(53, 1, 2, 3, 4), uk.weeks.map { it.number })
    }

    @Test fun leapMonthContainsEachDateOnceInCompleteWeeks() {
        val calendar = CalendarMonth(YearMonth.of(2024, 2), Locale.UK)
        val dates = calendar.weeks.flatMap { it.dates }.filter { YearMonth.from(it) == calendar.month }
        assertEquals((1..29).map { calendar.month.atDay(it) }, dates)
        assertEquals(List(5) { 7 }, calendar.weeks.map { it.dates.size })
    }

    @Test fun everyDateInTheGregorianCycleAppearsOnceInItsMonth() {
        for (year in 1800 until 2200) {
            var expected = LocalDate.of(year, 1, 1)
            for (month in 1..12) {
                val calendar = CalendarMonth(YearMonth.of(year, month), Locale.US)
                for (date in calendar.weeks.flatMap { it.dates }.filter { YearMonth.from(it) == calendar.month }) {
                    assertEquals(expected, date)
                    expected = expected.plusDays(1)
                }
            }
            assertEquals(LocalDate.of(year + 1, 1, 1), expected)
        }
    }

    @Test fun monthAndYearNavigationCrossDecemberInBothDirections() {
        val december = CalendarPage(LocalDate.of(2025, 12, 1))
        val january = CalendarPage(LocalDate.of(2026, 1, 1))
        assertEquals(january, december.step(1))
        assertEquals(december, january.step(-1))
        val overview = december.copy(mode = CalendarMode.YEAR)
        assertEquals(CalendarPage(LocalDate.of(2024, 12, 1), CalendarMode.YEAR), overview.step(-1))
        assertEquals(overview, overview.step(1).step(-1))
    }

    @Test fun midnightAdvancesTheCurrentMonthAndKeepsOtherMonthsOpen() {
        val old = LocalDate.of(2026, 12, 31)
        val new = old.plusDays(1)
        assertEquals(CalendarPage.today(new), CalendarPage.today(old).refreshToday(old, new))
        val browsing = CalendarPage(LocalDate.of(2024, 2, 1), CalendarMode.YEAR)
        assertEquals(browsing, browsing.refreshToday(old, new))
    }

    @Test fun weeklySelectionCrossesYearsAndRespectsLocalWeekStarts() {
        val page = CalendarPage(LocalDate.of(2026, 12, 31), CalendarMode.WEEK)
        assertEquals(LocalDate.of(2026, 12, 27), page.week(Locale.US).dates.first())
        assertEquals(LocalDate.of(2027, 1, 3), page.week(Locale.UK).dates.last())
        assertEquals(LocalDate.of(2027, 1, 7), page.step(1).date)
        assertEquals(page, page.step(1).step(-1))
        assertEquals(page.date, page.copy(mode = CalendarMode.MONTH).date)
    }

    @Test fun leavingTodaySelectedFollowsMidnightWhileOtherDaysStaySelected() {
        val old = LocalDate.of(2026, 12, 3)
        val other = CalendarPage(old.plusDays(3), CalendarMode.WEEK)
        assertEquals(other, other.refreshToday(old, old.plusDays(1)))
        val jan = CalendarPage(LocalDate.of(2024, 1, 31))
        assertEquals(LocalDate.of(2024, 2, 29), jan.step(1).date)
    }
}
