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

    // The first 35 dates provide context around the month. Any in-month sixth-week
    // dates occupy their weekday's slot at the start of row one.
    val compactRows: List<List<LocalDate>> by lazy {
        val first = weeks.first().dates.first()
        List(5) { row ->
            List(7) { column ->
                val date = first.plusDays((row * 7 + column).toLong())
                val overflow = date.plusWeeks(5)
                if (row == 0 && YearMonth.from(overflow) == month) overflow else date
            }
        }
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
