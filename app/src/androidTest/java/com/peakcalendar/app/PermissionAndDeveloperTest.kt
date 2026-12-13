package com.peakcalendar.app

import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@Suppress("DEPRECATION")
class PermissionAndDeveloperTest {
    @Test fun photoConsentSurvivesRotationAndMustBeGivenEachTime() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { it.pickPhoto(LocalDate.now()) }
            scenario.recreate()
            scenario.onActivity { host ->
                repeat(2) {
                    val prompt = host.fragmentManager.findFragmentByTag("access") as AccessDialog
                    assertTrue(prompt.dialog.isShowing)
                    prompt.dialog.cancel()
                    prompt.dismiss()
                    host.fragmentManager.executePendingTransactions()
                    assertNull(host.fragmentManager.findFragmentByTag("access"))
                    if (it == 0) {
                        host.pickPhoto(LocalDate.now())
                        host.fragmentManager.executePendingTransactions()
                    }
                }
                host.findViewById<View>(R.id.settings).performClick()
                host.fragmentManager.executePendingTransactions()
                val dialog = host.fragmentManager.findFragmentByTag("settings") as CalendarSettingsDialog
                assertNotNull(dialog.dialog.findViewById<View>(R.id.permission_notifications))
            }
        }
    }

    @Test fun developerEventCrossesMidnightAndStartsAtTheNowBarBoundary() {
        val now = ZonedDateTime.parse("2026-12-31T23:55:37+05:00[Asia/Karachi]")
        val calendar = PeakCalendar(name = "Local", color = EventColor.GOLD, defaults = setOf(10))
        val event = DeveloperModeDialog.testEvent("Test", calendar, now)
        val start = listOf(event).nextTimedStart(now.toInstant(), now.zone)!!
        assertEquals(now.toInstant().plusSeconds(1200), start.instant)
        assertTrue(start.inWindow(now.toInstant()))
        assertFalse(start.inWindow(now.toInstant().minusMillis(1)))
        assertEquals(LocalDate.of(2027, 1, 1), event.date)
        assertEquals(calendar.id, event.calendarId)
        assertTrue(event.reminders.isEmpty())
    }
}
