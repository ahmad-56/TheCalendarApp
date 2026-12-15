package com.peakcalendar.app

import java.time.LocalDateTime

/** One entry per event, indexed by start date even if it spans New Year. */
internal class YearPlan(val year: Int, events: List<CalendarEvent>) {
    private val inYear = events.filter { it.date.year == year }
    val hasEvents = inYear.isNotEmpty()
    val stars = inYear.filter { it.starred }.sortedWith(
        compareBy<CalendarEvent>({ it.date }, { it.start }, { it.title }, { it.id })
    )

    fun focus(now: LocalDateTime): CalendarEvent? =
        stars.firstOrNull { !it.hasStartedBefore(now) } ?: stars.lastOrNull()
}

internal fun CalendarEvent.hasStartedBefore(now: LocalDateTime): Boolean =
    date < now.toLocalDate() || (date == now.toLocalDate() && start != null &&
        start < now.toLocalTime().withSecond(0).withNano(0))

internal fun CalendarEvent.daysFrom(now: LocalDateTime) =
    (date.toEpochDay() - now.toLocalDate().toEpochDay()).toInt()
