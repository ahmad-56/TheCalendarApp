package com.peakcalendar.app

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarMonthTest {
    @Test fun yearTilesHaveSixChronologicalWeeksWithOnlyThisMonthsDates() {
        for (start in DayOfWeek.values()) for (year in listOf(1, 1900, 2000, 2026, 2028, 9999)) for (month in 1..12) {
            val ym = YearMonth.of(year, month)
            val calendar = CalendarMonth(ym, WeekFields.of(start, 4))
            val cells = calendar.yearRows.flatten()
            assertEquals(6, calendar.yearRows.size)
            assertEquals(42, cells.size)
            assertEquals((1..ym.lengthOfMonth()).map(ym::atDay), cells.filterNotNull())
            cells.forEachIndexed { i, date ->
                if (date != null) assertEquals(calendar.weekdays[i % 7], date.dayOfWeek)
            }
        }
    }

    @Test fun compactMonthsKeepEveryDateInItsWeekdayAndFoldOnlyIntoRowOne() {
        for (firstDay in DayOfWeek.values()) for (year in 2024..2051) for (month in 1..12) {
            val ym = YearMonth.of(year, month)
            val calendar = CalendarMonth(ym, WeekFields.of(firstDay, 4))
            val rows = calendar.compactRows
            assertEquals(5, rows.size)
            val dates = rows.flatten()
            assertEquals(35, dates.distinct().size)
            assertEquals((1..ym.lengthOfMonth()).toList(), dates.filter { YearMonth.from(it) == ym }.map { it.dayOfMonth }.sorted())
            val first = ym.atDay(1).with(TemporalAdjusters.previousOrSame(firstDay))
            rows.forEachIndexed { row, days ->
                days.forEachIndexed { column, date ->
                    assertEquals(calendar.weekdays[column], date.dayOfWeek)
                    if (YearMonth.from(date) != ym) {
                        assertEquals(first.plusDays(column.toLong()).plusWeeks(row.toLong()), date)
                    }
                }
            }
            for (day in 1..ym.lengthOfMonth()) {
                val date = ym.atDay(day)
                val offset = (date.toEpochDay() - first.toEpochDay()).toInt()
                assertEquals(date, rows[(offset / 7) % 5][offset % 7])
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

    @Test fun monthsStartOnTheRegionalWeekdayAtNewYear() {
        val month = YearMonth.of(2020, 1)
        val uk = CalendarMonth(month, WeekFields.of(Locale.UK))
        val us = CalendarMonth(month, WeekFields.of(Locale.US))
        assertEquals(LocalDate.of(2019, 12, 30), uk.compactRows.first().first())
        assertEquals(LocalDate.of(2019, 12, 29), us.compactRows.first().first())
    }

    @Test fun leapMonthContainsEachDateOnceInCompactRows() {
        val calendar = CalendarMonth(YearMonth.of(2024, 2), WeekFields.ISO)
        val dates = calendar.compactRows.flatten().filter { YearMonth.from(it) == calendar.month }.sorted()
        assertEquals((1..29).map { calendar.month.atDay(it) }, dates)
        assertEquals(List(5) { 7 }, calendar.compactRows.map { it.size })
    }

    @Test fun everyDateInTheGregorianCycleAppearsOnceInItsMonth() {
        for (year in 1800 until 2200) {
            var expected = LocalDate.of(year, 1, 1)
            for (month in 1..12) {
                val calendar = CalendarMonth(YearMonth.of(year, month), WeekFields.of(Locale.US))
                for (date in calendar.compactRows.flatten().filter { YearMonth.from(it) == calendar.month }.sorted()) {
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
        assertEquals(LocalDate.of(2026, 12, 27), WeekFields.of(Locale.US).startOfWeek(page.date))
        assertEquals(LocalDate.of(2027, 1, 3), WeekFields.ISO.startOfWeek(page.date).plusDays(6))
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
