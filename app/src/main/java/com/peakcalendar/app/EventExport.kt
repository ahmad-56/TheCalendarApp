package com.peakcalendar.app

import java.io.Writer
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** RFC 5545 uses CRLF, UTF-8 octet folding and an exclusive all-day end. */
internal fun exportEvents(events: List<CalendarEvent>, writer: Writer) {
    val dateTime = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'", Locale.ROOT).withZone(ZoneOffset.UTC)
    val stamp = dateTime.format(java.time.Instant.now())
    val zone = ZoneId.systemDefault()
    fun line(value: String) {
        var bytes = 0
        var i = 0
        while (i < value.length) {
            val code = value.codePointAt(i)
            val text = String(Character.toChars(code))
            val length = text.toByteArray().size
            if (bytes + length > 75) {
                writer.write("\r\n ")
                bytes = 1
            }
            writer.write(text)
            bytes += length
            i += text.length
        }
        writer.write("\r\n")
    }
    fun field(key: String, text: String) {
        if (text.isNotEmpty()) line(key + ":" + text.replace("\\", "\\\\").replace(";", "\\;")
            .replace(",", "\\,").replace("\r\n", "\n").replace("\r", "\n").replace("\n", "\\n"))
    }
    fun date(key: String, day: LocalDate, time: LocalTime?) {
        if (time == null) line("$key;VALUE=DATE:" + day.format(DateTimeFormatter.BASIC_ISO_DATE))
        else line(key + ":" + dateTime.format(day.atTime(time).atZone(zone).toInstant()))
    }
    line("BEGIN:VCALENDAR")
    line("VERSION:2.0")
    line("PRODID:-//Peak Calendar//Android//EN")
    for (event in events) {
        line("BEGIN:VEVENT")
        field("UID", event.id + "@peak.calendar")
        line("DTSTAMP:$stamp")
        field("SUMMARY", event.title)
        date("DTSTART", event.date, event.start)
        if (event.start == null) date("DTEND", event.endDate.plusDays(1), null)
        else if (event.end != null) date("DTEND", event.endDate, event.end)
        field("LOCATION", event.location)
        field("DESCRIPTION", event.notes)
        field("X-PEAK-PREP", event.prepNote)
        if (event.starred) line("X-PEAK-STARRED:TRUE")
        line("COLOR:#%06X".format(Locale.ROOT, event.displayColor and 0xffffff))
        line("END:VEVENT")
    }
    line("END:VCALENDAR")
}
