package com.peakcalendar.app

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ImageSpan
import java.time.LocalDate

internal val CalendarEvent.agendaTitle get() = if (starred) "★ $title" else title

/** Keep the original calendar color stripe and use a second, consistent cue for importance. */
internal val CalendarStyle.starSurface get() = if (dark) 0xff493914.toInt() else 0xffffedb0.toInt()
internal val CalendarStyle.starAccent get() = if (dark) 0xff755320.toInt() else MonthGrid.STAR_GOLD

internal fun Context.eventTitle(event: CalendarEvent): CharSequence {
    if (!event.starred) return event.title
    val star = requireNotNull(getDrawable(R.drawable.key_star))
    star.setBounds(0, 0, dp(17), dp(17))
    return SpannableString(event.agendaTitle).apply {
        setSpan(ImageSpan(star, ImageSpan.ALIGN_BOTTOM), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
}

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
