package com.peakcalendar.app

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

internal enum class EventColor(val label: Int, val argb: Int) {
    VIOLET(R.string.violet, 0xFF8C65CE.toInt()),
    OCEAN(R.string.ocean, 0xFF4F87CB.toInt()),
    LEAF(R.string.leaf, 0xFF43976C.toInt()),
    CORAL(R.string.coral, 0xFFDD7962.toInt()),
    GOLD(R.string.gold, 0xFFE7B447.toInt());
}

internal data class CalendarEvent(
    val id: String, val title: String, val date: LocalDate,
    val start: LocalTime?, val end: LocalTime?, val color: EventColor, val notes: String,
    val endDate: LocalDate = date
) {
    init {
        require(title.isNotBlank())
        require(endDate >= date)
        require(end == null || (start != null && (endDate > date || end > start)))
    }

    fun occursOn(day: LocalDate) = day >= date && day <= endDate
}

internal fun List<CalendarEvent>.nextEvent(now: LocalDateTime): CalendarEvent? =
    asSequence().filter { it.date.atTime(it.start ?: LocalTime.MIDNIGHT) >= now.withSecond(0).withNano(0) }
        .minWithOrNull(compareBy({ it.date }, { it.start }, { it.title }, { it.id }))

internal fun List<CalendarEvent>.onDate(date: LocalDate) =
    filter { it.occursOn(date) }.sortedWith(compareBy({ it.start }, { it.title }, { it.id }))

/** Reapply outstanding edits after each acknowledgement so a failed early edit cannot undo a later one. */
internal class EventChanges {
    data class Change(val id: String, val event: CalendarEvent?)
    private val stored = mutableMapOf<String, CalendarEvent>()
    private val pending = mutableListOf<Change>()

    fun load(events: List<CalendarEvent>) { stored.putAll(events.associateBy { it.id }) }

    fun stage(change: Change) { pending.add(change) }

    fun finish(change: Change, saved: Boolean) {
        pending.removeAt(pending.indexOfFirst { it === change })
        if (saved) apply(stored, change)
    }

    fun snapshot(): List<CalendarEvent> {
        val result = stored.toMutableMap()
        pending.forEach { apply(result, it) }
        return result.values.toList()
    }

    private fun apply(target: MutableMap<String, CalendarEvent>, change: Change) {
        if (change.event == null) target.remove(change.id) else target[change.id] = change.event
    }
}
