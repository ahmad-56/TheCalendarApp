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

/** A multi-day event has one start time, even when it appears in several agendas. */
internal fun Context.agendaTime(event: CalendarEvent, day: LocalDate): String = when {
    event.start == null -> getString(R.string.all_day)
    event.date == day -> timeLabel(event.start)
    event.endDate == day && event.end != null -> getString(R.string.agenda_ends_at, timeLabel(event.end))
    else -> getString(R.string.ongoing_event)
}

internal fun Context.agendaLine(event: CalendarEvent, day: LocalDate) =
    "${agendaTime(event, day)} · ${event.agendaTitle}"
