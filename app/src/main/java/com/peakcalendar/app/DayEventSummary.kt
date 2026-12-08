package com.peakcalendar.app

import android.content.Context
import java.time.LocalDate

internal val CalendarEvent.agendaTitle get() = if (starred) "★ $title" else title

/** Reserve a preview slot for the first star, then keep the chosen events in agenda order. */
internal fun List<CalendarEvent>.compactAgenda(): List<CalendarEvent> {
    if (size <= 2) return this
    if (first().starred) return take(2)
    val star = firstOrNull { it.starred } ?: return take(2)
    return listOf(first(), star)
}

internal fun Context.agendaLine(event: CalendarEvent, day: LocalDate): String {
    val time = when {
        event.start == null -> getString(R.string.all_day)
        event.date < day -> getString(R.string.ongoing_event)
        else -> timeLabel(event.start)
    }
    return "$time · ${event.agendaTitle}"
}
