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
    val endDate: LocalDate = date, val importedColor: Int? = null, val reminders: Set<Int> = emptySet(),
    val starred: Boolean = false, val prepNote: String = "",
    val calendarId: String = PERSONAL, val location: String = ""
) {
    init {
        require(title.isNotBlank())
        require(endDate >= date)
        require(end == null || (start != null && (endDate > date || end > start)))
    }

    val displayColor get() = importedColor ?: color.argb

    fun fromTemplate(day: LocalDate) = copy(id = java.util.UUID.randomUUID().toString(), date = day,
        endDate = day.plusDays(endDate.toEpochDay() - date.toEpochDay()))

    fun occursOn(day: LocalDate) = day >= date && day <= endDate
}

private val upcomingOrder = compareBy<CalendarEvent>({ it.date }, { it.start }, { it.title }, { it.id })
private val agendaOrder = compareBy<CalendarEvent>({ it.start != null }, { it.date }, { it.start }, { it.title }, { it.id })

internal fun List<CalendarEvent>.nextEvent(now: LocalDateTime): CalendarEvent? {
    val today = now.toLocalDate()
    val minute = now.toLocalTime().withSecond(0).withNano(0)
    return asSequence().filter {
        it.date > today || (it.date == today && (it.start ?: LocalTime.MIDNIGHT) >= minute)
    }.minWithOrNull(upcomingOrder)
}

internal fun List<CalendarEvent>.onDate(date: LocalDate) =
    filter { it.occursOn(date) }.sortedWith(agendaOrder)

/** Match the agenda, keeping repeated colors separate and clipping long spans to this grid. */
internal fun List<CalendarEvent>.monthEventColors(first: LocalDate, last: LocalDate): Array<IntArray> {
    val start = first.toEpochDay()
    val end = last.toEpochDay()
    val limit = 4
    val colors = Array((end - start + 1).toInt()) { ArrayList<Int>(limit) }
    val visible = filter { it.date <= last && it.endDate >= first }.sortedWith(agendaOrder)
    for (event in visible) {
        for (day in maxOf(start, event.date.toEpochDay())..minOf(end, event.endDate.toEpochDay())) {
            val marks = colors[(day - start).toInt()]
            if (marks.size < limit) marks.add(event.displayColor)
        }
    }
    return Array(colors.size) { colors[it].toIntArray() }
}

internal fun List<CalendarEvent>.byDay(first: LocalDate, last: LocalDate): Map<LocalDate, List<CalendarEvent>> {
    if (first == last) return mapOf(first to onDate(first))
    val days = (0L..last.toEpochDay() - first.toEpochDay()).map(first::plusDays)
    val groups = days.associateWith { mutableListOf<CalendarEvent>() }
    val matching = filter { it.date <= last && it.endDate >= first }.sortedWith(agendaOrder)
    for (event in matching) {
        for (day in days) {
            if (event.occursOn(day)) groups.getValue(day).add(event)
        }
    }
    return groups
}

internal fun List<CalendarEvent>.countsByDay(first: LocalDate, last: LocalDate, starredOnly: Boolean = false): IntArray {
    val firstDay = first.toEpochDay()
    val lastDay = last.toEpochDay()
    val changes = IntArray((lastDay - firstDay).toInt() + 2)
    for (event in this) {
        if (starredOnly && !event.starred) continue
        val start = maxOf(firstDay, event.date.toEpochDay())
        val end = minOf(lastDay, event.endDate.toEpochDay())
        if (start <= end) {
            // Each inclusive span adds one event until the day after it ends.
            changes[(start - firstDay).toInt()]++
            changes[(end - firstDay).toInt() + 1]--
        }
    }
    return IntArray(changes.size - 1).also { counts ->
        var count = 0
        for (day in counts.indices) {
            count += changes[day]
            counts[day] = count
        }
    }
}

/** Reapply outstanding edits after each acknowledgement so a failed early edit cannot undo a later one. */
internal class EventChanges {
    data class Change(val id: String, val event: CalendarEvent?)
    private val stored = mutableMapOf<String, CalendarEvent>()
    private val pending = mutableListOf<Change>()

    fun load(events: List<CalendarEvent>) { events.forEach { stored[it.id] = it } }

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
