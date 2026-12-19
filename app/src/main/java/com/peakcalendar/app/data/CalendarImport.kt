package com.peakcalendar.app

import biweekly.Biweekly
import biweekly.ICalendar
import biweekly.component.VEvent
import biweekly.util.ICalDate
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.TimeZone
import java.util.UUID
import java.util.zip.ZipInputStream

internal data class CalendarImport(val events: List<CalendarEvent>, val skipped: Int, val limitedSeries: Boolean)
internal class ImportTooLarge : Exception()

internal object CalendarImporter {
    private const val MAX_BYTES = 8 * 1024 * 1024
    private const val MAX_EVENTS = 10000
    // Limit both a single database row and the cost of expanding repeated text.
    private const val MAX_EVENT_CHARS = 128 * 1024
    private const val MAX_EXPANDED_CHARS = 16 * 1024 * 1024

    fun read(input: InputStream, today: LocalDate, zone: ZoneId, untitled: String): CalendarImport {
        val events = linkedMapOf<String, CalendarEvent>()
        var skipped = 0
        var limited = false
        var expandedChars = 0

        fun parse(bytes: ByteArray) {
            val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF").trim()
            require(text.startsWith("BEGIN:VCALENDAR", ignoreCase = true) &&
                text.endsWith("END:VCALENDAR", ignoreCase = true))
            val calendars = Biweekly.parse(text).defaultTimezone(TimeZone.getTimeZone(zone)).all()
            require(calendars.isNotEmpty())
            for (calendar in calendars) {
                if (calendar.method?.value.equals("CANCEL", ignoreCase = true)) continue
                val calendarColor = parseColor(calendar.color?.value)
                    ?: parseColor(calendar.getExperimentalProperty("X-APPLE-CALENDAR-COLOR")?.value)
                val series = calendar.events.groupBy { event ->
                    event.uid?.value?.takeIf(String::isNotBlank)
                        ?: listOf(event.summary?.value, event.dateStart?.value?.rawComponents, event.location?.value)
                            .joinToString("\u0000")
                }
                for ((uid, items) in series) {
                    val master = items.filter { it.recurrenceId == null }.maxByOrNull { it.sequence?.value ?: 0 }
                    if (master?.status?.isCancelled == true) continue
                    val overrides = items.filter { it.recurrenceId?.value != null }
                        .groupBy { identity(it.recurrenceId.value) }
                        .mapValues { (_, versions) -> versions.maxBy { it.sequence?.value ?: 0 } }

                    val inheritedColor = parseColor(master?.color?.value) ?: calendarColor
                    fun add(event: VEvent, occurrence: Date, token: String) {
                        val own = uid.removeSuffix("@peak.calendar")
                        val id = if (token.isEmpty() && uid.endsWith("@peak.calendar") &&
                            own.matches(Regex("(ical-)?[0-9a-fA-F-]{36}"))) own
                        else "ical-" + UUID.nameUUIDFromBytes(("${uid.length}:$uid$token").toByteArray())
                        val item = toEvent(event, occurrence, id, zone, untitled).copy(
                            importedColor = parseColor(event.color?.value) ?: inheritedColor,
                            prepNote = event.getExperimentalProperty("X-PEAK-PREP")?.value.orEmpty(),
                            starred = event.getExperimentalProperty("X-PEAK-STARRED")?.value == "TRUE")
                        require(item.date.year in 1..9999 && item.endDate.year in 1..9999)
                        val chars = item.title.length + item.location.length + item.notes.length + item.prepNote.length
                        if (chars > MAX_EVENT_CHARS) throw ImportTooLarge()
                        expandedChars += chars
                        if (expandedChars > MAX_EXPANDED_CHARS) throw ImportTooLarge()
                        events[id] = item
                        if (events.size > MAX_EVENTS) throw ImportTooLarge()
                    }

                    if (master != null) {
                        val start = master.dateStart?.value
                        if (start == null) skipped++
                        else try {
                            val rule = master.recurrenceRule?.value
                            if (rule == null && master.recurrenceDates.isEmpty() && overrides.isEmpty()) {
                                add(master, start, "")
                            } else {
                                val openEnded = rule != null && rule.count == null && rule.until == null
                                limited = limited || openEnded
                                val iterator = master.getDateIterator(sourceZone(calendar, master, zone))
                                val first = today.minusYears(1).atStartOfDay(zone).toInstant()
                                val last = today.plusYears(2).plusDays(1).atStartOfDay(zone).toInstant()
                                if (openEnded) iterator.advanceTo(Date.from(first))
                                val excluded = master.exceptionDates.flatMap { it.values }.map(::identity).toSet()
                                fun occurrence(value: Date) {
                                    val key = identity(value, start.hasTime())
                                    if (key !in overrides && key !in excluded) add(master, value, key)
                                }
                                // An explicit RDATE list can omit DTSTART.
                                if (!openEnded || (start.toInstant() >= first && start.toInstant() < last)) occurrence(start)
                                var occurrences = 0
                                while (iterator.hasNext()) {
                                    val next = iterator.next()
                                    if (openEnded && next.toInstant() >= last) break
                                    if (++occurrences > MAX_EVENTS) throw ImportTooLarge()
                                    occurrence(next)
                                }
                            }
                        } catch (_: IllegalArgumentException) {
                            skipped++
                        }
                    }
                    for ((key, event) in overrides) {
                        if (event.status?.isCancelled == true) continue
                        val start = event.dateStart?.value
                        if (start == null) skipped++
                        else try { add(event, start, key) } catch (_: IllegalArgumentException) { skipped++ }
                    }
                }
            }
        }

        val bytes = readBytes(input, MAX_BYTES)
        if (bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4b.toByte()) {
            var remaining = MAX_BYTES
            var files = 0
            var entries = 0
            ZipInputStream(bytes.inputStream()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (++entries > 256) throw ImportTooLarge()
                    val contents = readBytes(zip, remaining)
                    remaining -= contents.size
                    if (!entry.isDirectory && entry.name.endsWith(".ics", true) &&
                        !entry.name.startsWith("__MACOSX/") && !entry.name.substringAfterLast('/').startsWith("._")) {
                        parse(contents)
                        files++
                    }
                }
            }
            require(files > 0)
        } else parse(bytes)
        return CalendarImport(events.values.sortedWith(compareBy({ it.date }, { it.start }, { it.title })), skipped, limited)
    }

    private val namedColors by lazy {
        requireNotNull(CalendarImporter::class.java.getResourceAsStream("/css-colors.txt")).bufferedReader().useLines { lines ->
            lines.associate { it.substringBefore(' ') to it.substringAfter(' ') }
        }
    }

    private fun parseColor(raw: String?): Int? {
        val value = raw?.trim()?.lowercase() ?: return null
        val hex = if (value.startsWith("#")) value.drop(1) else namedColors[value.replace("grey", "gray")] ?: return null
        val rgb = when (hex.length) {
            3 -> hex.map { "$it$it" }.joinToString("")
            6 -> hex
            8 -> hex.take(6) // Apple's calendar color can include a trailing alpha channel.
            else -> return null
        }
        return rgb.toIntOrNull(16)?.or(0xff000000.toInt())
    }

    private fun readBytes(input: InputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val size = input.read(buffer)
            if (size < 0) break
            if (out.size() + size > limit) throw ImportTooLarge()
            out.write(buffer, 0, size)
        }
        return out.toByteArray()
    }

    private fun sourceZone(calendar: ICalendar, event: VEvent, zone: ZoneId): TimeZone =
        calendar.timezoneInfo.getTimezone(event.dateStart)?.timeZone ?:
            if (event.dateStart.value.rawComponents?.isUtc == true) TimeZone.getTimeZone("UTC")
            else TimeZone.getTimeZone(zone)

    private fun identity(value: ICalDate) = identity(value, value.hasTime())
    private fun identity(value: Date, timed: Boolean) =
        if (timed) value.time.toString() else value.toInstant().atZone(ZoneId.systemDefault()).toLocalDate().toString()

    private fun toEvent(event: VEvent, occurrence: Date, id: String, zone: ZoneId, untitled: String): CalendarEvent {
        val start = event.dateStart.value
        val end = event.dateEnd?.value
        val notes = event.description?.value.orEmpty().replace("\r\n", "\n")
        val title = event.summary?.value?.takeIf(String::isNotBlank) ?: untitled
        val duration = event.duration?.value?.toMillis()?.let(Duration::ofMillis)
        if (!start.hasTime()) {
            val local = ZoneId.systemDefault()
            val day = occurrence.toInstant().atZone(local).toLocalDate()
            val days = end?.let { ChronoUnit.DAYS.between(start.toInstant().atZone(local).toLocalDate(),
                it.toInstant().atZone(local).toLocalDate()) } ?: duration?.toDays() ?: 1
            require(days >= 0)
            return CalendarEvent(id, title, day, null, null, EventColor.OCEAN, notes, day.plusDays((days - 1).coerceAtLeast(0)),
                location = event.location?.value.orEmpty())
        }
        val from = occurrence.toInstant().atZone(zone)
        val length = end?.let { Duration.between(start.toInstant(), it.toInstant()) } ?: duration
        require(length == null || !length.isNegative)
        val until = length?.takeUnless(Duration::isZero)?.let { from.plus(it) }
        return CalendarEvent(id, title, from.toLocalDate(), from.toLocalTime(), until?.toLocalTime(),
            EventColor.OCEAN, notes, until?.toLocalDate() ?: from.toLocalDate(), location = event.location?.value.orEmpty())
    }
}
