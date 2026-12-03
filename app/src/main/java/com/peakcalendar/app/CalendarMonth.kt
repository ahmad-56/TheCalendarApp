package com.peakcalendar.app

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

internal data class CalendarWeek(val number: Int, val dates: List<LocalDate>)

internal class CalendarMonth(val month: YearMonth, private val weekFields: WeekFields) {
    constructor(month: YearMonth, locale: Locale) : this(month, WeekFields.of(locale))
    val weekdays = (0L..6L).map(weekFields.firstDayOfWeek::plus)

    // A sixth week ends before the first day’s weekday, so its dates fit the empty first-row cells.
    val compactRows by lazy {
        val rows = List(5) { MutableList<LocalDate?>(7) { null } }
        weeks.forEachIndexed { week, dates ->
            dates.dates.forEachIndexed { column, date ->
                if (YearMonth.from(date) == month) rows[week % rows.size][column] = date
            }
        }
        rows
    }

    val weeks: List<CalendarWeek> by lazy {
        val firstDate = month.atDay(1).with(TemporalAdjusters.previousOrSame(weekFields.firstDayOfWeek))
        val lastDate = month.atEndOfMonth()
        buildList {
            var start = firstDate
            while (start <= lastDate) {
                val dates = (0L..6L).map(start::plusDays)
                add(CalendarWeek(start.get(weekFields.weekOfWeekBasedYear()), dates))
                start = start.plusWeeks(1)
            }
        }
    }
}
