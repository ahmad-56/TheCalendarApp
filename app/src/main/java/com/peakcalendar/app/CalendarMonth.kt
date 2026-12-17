package com.peakcalendar.app

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields

internal fun WeekFields.startOfWeek(date: LocalDate): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))

internal class CalendarMonth(val month: YearMonth, weekFields: WeekFields) {
    val weekdays = (0L..6L).map(weekFields.firstDayOfWeek::plus)

    // Year tiles keep the sixth week in chronological order and leave adjacent days blank.
    val yearRows: List<List<LocalDate?>> by lazy {
        val first = weekFields.startOfWeek(month.atDay(1))
        List(6) { row ->
            List(7) { column ->
                first.plusDays((row * 7 + column).toLong()).takeIf { YearMonth.from(it) == month }
            }
        }
    }

    // The first 35 dates provide context around the month. Any in-month sixth-week
    // dates occupy their weekday's slot at the start of row one.
    val compactRows: List<List<LocalDate>> by lazy {
        val start = month.atDay(1)
        val first = weekFields.startOfWeek(start)
        List(5) { row ->
            List(7) { column ->
                val date = first.plusDays((row * 7 + column).toLong())
                if (row == 0 && date < start) {
                    date.plusWeeks(5).takeIf { YearMonth.from(it) == month } ?: date
                } else date
            }
        }
    }
}
