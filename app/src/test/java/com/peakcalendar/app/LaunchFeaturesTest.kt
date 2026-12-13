package com.peakcalendar.app

import org.junit.Assert.*
import org.junit.Test
import java.io.StringWriter
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

class LaunchFeaturesTest {
    private val day = LocalDate.of(2028, 2, 28)
    private val event = CalendarEvent(UUID.randomUUID().toString(), "Night train", day,
        LocalTime.of(23, 10), LocalTime.of(6, 0), EventColor.LEAF, "Coach 2", day.plusDays(2),
        reminders = setOf(15, 60), starred = true, prepNote = "Bring ticket", calendarId = "work",
        location = "Station")

    @Test fun filtersRespectInclusiveDatesAndAllTextFields() {
        for (value in listOf("night", "COACH", "ticket", "station", "2028-02-29")) {
            assertTrue(event.matches(value, day.plusDays(1), "work", true))
        }
        assertFalse(event.matches("", day.plusDays(3), null, false))
        assertFalse(event.matches("", day, PERSONAL, false))
        assertFalse(event.copy(starred = false).matches("", day, null, true))
    }

    @Test fun templateKeepsOvernightDurationAndGetsAFreshIdentity() {
        val date = day.plusMonths(5)
        val copy = event.fromTemplate(date)
        assertNotEquals(event.id, copy.id)
        assertEquals(event.copy(id = copy.id, date = date, endDate = date.plusDays(2)), copy)
    }

    @Test fun calendarFileRoundTripsTextDatesAndColorWithoutCreatingReminders() {
        val output = StringWriter()
        val text = "Tübingen, Zürich; 🏔️".repeat(20) + "\nPlatform 2"
        val allDay = event.copy(id = UUID.randomUUID().toString(), start = null, end = null, notes = text)
        exportEvents(listOf(event, allDay), output)
        assertTrue(output.toString().split("\r\n").all { it.toByteArray().size <= 75 })
        val saved = CalendarImporter.read(output.toString().byteInputStream(), day, ZoneId.systemDefault(), "Event")
        assertEquals(2, saved.events.size)
        val first = saved.events.single { it.id == event.id }
        assertEquals(event.start, first.start)
        assertEquals(event.endDate, first.endDate)
        assertEquals(event.location, first.location)
        assertEquals(event.prepNote, first.prepNote)
        assertTrue(first.starred)
        assertEquals(event.displayColor, first.displayColor)
        assertTrue(first.reminders.isEmpty())
        val second = saved.events.single { it.id == allDay.id }
        assertEquals(text, second.notes)
        assertEquals(allDay.endDate, second.endDate)
        assertNull(second.start)
    }
}
