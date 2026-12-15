package com.peakcalendar.app

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

internal enum class DayWindow(val start: Int, val end: Int) {
    DAY(9, 17), AFTERNOON(12, 18), EVENING(17, 21)
}

internal data class Opening(val start: LocalDateTime, val end: LocalDateTime) {
    val minutes get() = Duration.between(start, end).toMinutes().toInt()
}

internal data class Overlap(val interval: Opening, val events: List<CalendarEvent>)

/** All ranges are half-open. An appointment ending at 11 leaves 11 available. */
internal class PlannedDay(val day: LocalDate, val events: List<CalendarEvent>) {
    private val midnight = day.atStartOfDay()
    private val tomorrow = midnight.plusDays(1)
    val unknownEnd = events.any { it.start != null && it.end == null }
    private val timed = events.mapNotNull { e ->
        val start = e.start ?: return@mapNotNull null
        val a = maxOf(midnight, e.date.atTime(start))
        val b = minOf(tomorrow, e.end?.let(e.endDate::atTime) ?: tomorrow)
        if (a < b) Opening(a, b) to e else null
    }.sortedBy { it.first.start }

    // Sweep known endpoints, counting a three-way collision only once.
    val overlaps: List<Overlap> by lazy {
        val edges = sortedMapOf<LocalDateTime, MutableList<CalendarEvent>>()
        for ((range, event) in timed) {
            if (event.end == null) continue
            edges.getOrPut(range.start) { mutableListOf() }.add(event)
            edges.getOrPut(range.end) { mutableListOf() }.add(event)
        }
        val active = linkedSetOf<CalendarEvent>()
        val result = mutableListOf<Overlap>()
        var last = midnight
        for ((point, changed) in edges) {
            if (active.size > 1) result.add(Overlap(Opening(last, point), active.toList()))
            changed.forEach { if (!active.remove(it)) active.add(it) }
            last = point
        }
        result
    }

    fun openings(now: LocalDateTime, duration: Int = 60, window: DayWindow = DayWindow.DAY,
                 zone: ZoneId = ZoneId.systemDefault()): List<Opening> {
        if (events.any { it.start == null } || day < now.toLocalDate()) return emptyList()
        val end = day.atTime(window.end, 0)
        var cursor = maxOf(day.atTime(window.start, 0), now)
        val result = mutableListOf<Opening>()
        fun offer(until: LocalDateTime) {
            // Round fractional minutes inward, never into a meeting.
            val start = cursor.withSecond(0).withNano(0).let { if (it < cursor) it.plusMinutes(1) else it }
            val finish = minOf(end, until).withSecond(0).withNano(0)
            if (start.plusMinutes(duration.toLong()) > finish) return
            if (zone.rules.getValidOffsets(start).size != 1 || zone.rules.getValidOffsets(finish).size != 1) return
            if (Duration.between(start.atZone(zone), finish.atZone(zone)).toMinutes() < duration) return
            result.add(Opening(start, finish))
        }
        for ((busy, _) in timed) {
            if (busy.start >= end) break
            if (busy.start > cursor) offer(busy.start)
            cursor = maxOf(cursor, busy.end)
            if (cursor >= end) break
        }
        offer(end)
        return result
    }
}

internal fun CalendarEvent.conflictsWith(other: CalendarEvent): Boolean {
    if (id == other.id || date > other.endDate || endDate < other.date) return false
    fun CalendarEvent.from() = date.atTime(start ?: LocalTime.MIDNIGHT)
    fun CalendarEvent.until() = end?.let(endDate::atTime) ?: endDate.plusDays(1).atStartOfDay()
    return from() < other.until() && other.from() < until()
}
