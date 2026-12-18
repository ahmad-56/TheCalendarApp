package com.peakcalendar.app

import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class ReminderScaleTest {
    @Test fun existingStopsAndLongLeadsRoundTrip() {
        assertEquals(90, ReminderScale.minutes(66))
        val day = ReminderScale.index(DAY_MINUTES)
        assertEquals(23 * 60, ReminderScale.minutes(day - 1))
        assertEquals(2 * DAY_MINUTES, ReminderScale.minutes(day + 1))
        for (index in 0..ReminderScale.index(80 * WEEK_MINUTES)) {
            val lead = ReminderScale.minutes(index)
            assertEquals(index, ReminderScale.index(lead))
            assertTrue(lead < ReminderScale.minutes(index + 1))
        }
    }

    @Test fun typedDurationsRejectInvalidOrOverflowingCounts() {
        assertEquals(10 * DAY_MINUTES, ReminderScale.parse("10", false))
        assertEquals(2 * WEEK_MINUTES, ReminderScale.parse("2", true))
        for (weeks in listOf(true, false)) {
            for (invalid in listOf("", "0", "-2", "1.5", "9999999999999", "2147483647")) {
                assertNull(ReminderScale.parse(invalid, weeks))
            }
            val max = Int.MAX_VALUE / if (weeks) WEEK_MINUTES else DAY_MINUTES
            assertNotNull(ReminderScale.parse(max.toString(), weeks))
            assertNull(ReminderScale.parse((max + 1).toString(), weeks))
        }
    }

    @Test fun dayAndWeekAlertsKeepLocalClockTimeThroughBothDstChanges() {
        val zone = ZoneId.of("America/New_York")
        val spring = ZonedDateTime.of(2026, 3, 8, 9, 15, 0, 0, zone)
        val fall = ZonedDateTime.of(2026, 11, 1, 9, 15, 0, 0, zone)
        assertEquals(23L, Duration.between(spring.reminderTime(DAY_MINUTES), spring).toHours())
        assertEquals(169L, Duration.between(fall.reminderTime(WEEK_MINUTES), fall).toHours())
        assertEquals(fall.toLocalTime(), fall.reminderTime(WEEK_MINUTES).toLocalTime())
        assertEquals(12L, Duration.between(spring.reminderTime(720), spring).toHours())
    }
}
