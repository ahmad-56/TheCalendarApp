package com.peakcalendar.app

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

internal enum class CalendarMode { WEEK, MONTH, YEAR }

internal class YearProgress(year: Int, today: LocalDate) {
    val total = java.time.Year.of(year).length()
    val elapsed = when {
        year < today.year -> total
        year > today.year -> 0
        else -> today.dayOfYear
    }
    val fraction = elapsed.toDouble() / total
}

internal data class CalendarPage(val date: LocalDate, val mode: CalendarMode = CalendarMode.MONTH, val dayPicked: Boolean = false) {
    val month: YearMonth get() = YearMonth.from(date)
    val yearView get() = mode == CalendarMode.YEAR

    fun step(direction: Int): CalendarPage {
        val amount = direction.toLong()
        val next = when (mode) {
            CalendarMode.WEEK -> date.plusWeeks(amount)
            CalendarMode.MONTH -> date.plusMonths(amount)
            CalendarMode.YEAR -> date.plusYears(amount)
        }
        return if (next.year in 1..9999) copy(date = next, dayPicked = false) else this
    }

    fun openMonth(month: YearMonth, today: LocalDate): CalendarPage {
        val day = when (month) {
            this.month -> date
            YearMonth.from(today) -> today
            else -> month.atDay(1)
        }
        return CalendarPage(day, dayPicked = dayPicked && day == date)
    }

    fun refreshToday(previous: LocalDate, today: LocalDate): CalendarPage =
        if (date == previous || date == today) copy(date = today, dayPicked = false) else this

    fun pick(day: LocalDate, today: LocalDate) = copy(date = day, dayPicked = day != today)

    fun week(locale: Locale): CalendarWeek = week(WeekFields.of(locale))

    fun week(fields: WeekFields): CalendarWeek {
        val start = date.with(TemporalAdjusters.previousOrSame(fields.firstDayOfWeek))
        return CalendarWeek(date.get(fields.weekOfWeekBasedYear()), (0L..6L).map(start::plusDays))
    }

    companion object {
        fun today(date: LocalDate) = CalendarPage(date)
    }
}
