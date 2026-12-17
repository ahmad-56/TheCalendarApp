package com.peakcalendar.app

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CalendarImportTest {
    private val today = LocalDate.parse("2026-12-03")
    private val zone = ZoneId.of("Asia/Karachi")
    private fun file(vararg events: String) = (listOf("BEGIN:VCALENDAR", "VERSION:2.0") +
        events.map { "BEGIN:VEVENT\n" + it.trimIndent() + "\nEND:VEVENT" } + "END:VCALENDAR").joinToString("\r\n")
    private fun read(text: String) = CalendarImporter.read(text.byteInputStream(), today, zone, "Untitled event")

    @Test fun rejectsOversizedEventBeforeItCanReachTheDatabase() {
        val body = "UID:one\nDTSTART:20261203T090000Z\nSUMMARY:Appointment\nDESCRIPTION:" + "x".repeat(131072)
        assertThrows(ImportTooLarge::class.java) { read(file(body)) }
    }

    @Test fun recurringTextHasAnAggregateSizeLimit() {
        val series = "UID:many\nDTSTART:20261203T090000Z\nRRULE:FREQ=DAILY;COUNT=300\n" +
            "SUMMARY:Appointment\nDESCRIPTION:" + "x".repeat(65536)
        assertThrows(ImportTooLarge::class.java) { read(file(series)) }
    }

    @Test fun eventColorsOverrideCalendarColorsAndUnknownValuesFallBack() {
        val input = file("""
            UID:red
            DTSTART;VALUE=DATE:20261203
            COLOR:firebrick
        """, """
            UID:inherited
            DTSTART;VALUE=DATE:20261204
            COLOR:unknown
        """).replace("VERSION:2.0", "VERSION:2.0\r\nX-APPLE-CALENDAR-COLOR:#55CC99FF")
        val events = read(input).events
        assertEquals(0xffb22222.toInt(), events.first().displayColor)
        assertEquals(0xff55cc99.toInt(), events.last().displayColor)
        assertEquals(0xff55cc99.toInt(), read(input.replace("X-APPLE-CALENDAR-COLOR:#55CC99FF",
            "COLOR:#55CC99")).events.last().displayColor)
    }

    @Test fun convertsTimesKeepsFoldedTextAndExclusiveAllDayEnd() {
        val events = read(file("""
            UID:trip
            DTSTART;VALUE=DATE:20261204
            DTEND;VALUE=DATE:20261207
            SUMMARY:Trip
        """, """
            UID:call
            DTSTART:20261203T210000Z
            DURATION:PT30M
            SUMMARY:Team
             work
            LOCATION:Office
            DESCRIPTION:One\nTwo
        """)).events.associateBy { it.title }
        val trip = events.getValue("Trip")
        assertEquals(today.plusDays(1), trip.date)
        assertEquals(today.plusDays(3), trip.endDate)
        assertNull(trip.start)
        val call = events.getValue("Teamwork")
        assertEquals(today.plusDays(1), call.date)
        assertEquals(LocalTime.of(2, 0), call.start)
        assertEquals(LocalTime.of(2, 30), call.end)
        assertEquals("One\nTwo", call.notes)
        assertEquals("Office", call.location)
    }

    @Test fun handlesMovedExcludedAndCancelledOccurrences() {
        val events = read(file("""
            UID:repeats
            DTSTART:20261201T100000Z
            DURATION:PT1H
            RRULE:FREQ=DAILY;COUNT=5
            EXDATE:20261202T100000Z
            SUMMARY:Original
        """, """
            UID:repeats
            RECURRENCE-ID:20261203T100000Z
            DTSTART:20261203T120000Z
            SUMMARY:Moved
        """, """
            UID:repeats
            RECURRENCE-ID:20261204T100000Z
            STATUS:CANCELLED
        """)).events
        assertEquals(listOf(1, 3, 5), events.map { it.date.dayOfMonth })
        assertEquals(listOf("Original", "Moved", "Original"), events.map { it.title })
        assertEquals(LocalTime.of(17, 0), events[1].start)
    }

    @Test fun limitsOnlyOpenEndedSeriesAndImportsFiniteHistoricalEvents() {
        val result = read(file("""
            UID:daily
            DTSTART;VALUE=DATE:20200101
            RRULE:FREQ=DAILY
            SUMMARY:Daily
        """, """
            UID:historic
            DTSTART;VALUE=DATE:20100101
            RRULE:FREQ=YEARLY;COUNT=2
            SUMMARY:Historic
        """))
        assertTrue(result.limitedSeries)
        val ongoing = result.events.filter { it.title == "Daily" }
        assertEquals(today.minusYears(1), ongoing.first().date)
        assertEquals(today.plusYears(2), ongoing.last().date)
        assertEquals(listOf(2010, 2011), result.events.filter { it.title == "Historic" }.map { it.date.year })
    }

    @Test fun namedZoneKeepsWallClockTimeAcrossDaylightSaving() {
        val result = read(file("""
            UID:dst
            DTSTART;TZID=America/New_York:20260306T090000
            RRULE:FREQ=DAILY;COUNT=4
            SUMMARY:Breakfast
        """))
        assertEquals(listOf(19, 19, 18, 18), result.events.map { it.start!!.hour })
    }

    @Test fun zippedCopiesHaveStableIdsAndBadEntriesAreCounted() {
        val text = file("UID:one\nDTSTART;VALUE=DATE:20261203\nSUMMARY:Birthday", "UID:broken\nSUMMARY:No date")
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            for (name in listOf("work.ics", "nested/home.ics")) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
        val zip = CalendarImporter.read(bytes.toByteArray().inputStream(), today, zone, "Untitled event")
        assertEquals(read(text).events, zip.events)
        assertEquals(1, zip.events.size)
        assertEquals(2, zip.skipped)
    }

    @Test(expected = IllegalArgumentException::class) fun rejectsUnrelatedFiles() { read("Not a calendar") }
}
