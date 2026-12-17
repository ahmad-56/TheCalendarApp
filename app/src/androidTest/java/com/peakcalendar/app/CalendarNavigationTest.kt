package com.peakcalendar.app

import android.content.Intent
import android.view.View
import android.widget.Button
import android.widget.ScrollView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.WeekFields
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalendarNavigationTest {
    private val device = InstrumentationRegistry.getInstrumentation()
    private val context = device.targetContext

    private fun ActivityScenario<MainActivity>.ready() {
        val loaded = CountDownLatch(1)
        onActivity { EventStore.get(it.application).refreshReminders { loaded.countDown() } }
        assertTrue(loaded.await(30, TimeUnit.SECONDS))
        device.waitForIdleSync()
    }

    @Test fun defaultOnlyAffectsNormalLaunch() {
        val prefs = context.getSharedPreferences("appearance", 0)
        val old = prefs.getString(DEFAULT_VIEW, null)
        try {
            prefs.edit().putString(DEFAULT_VIEW, "old-value").apply()
            assertEquals(CalendarMode.MONTH, prefs.defaultView())
            prefs.edit().putString(DEFAULT_VIEW, "WEEK").apply()
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.ready()
                scenario.onActivity {
                    assertTrue(it.findViewById<Button>(R.id.week_mode).isSelected)
                    it.findViewById<Button>(R.id.year_mode).performClick()
                }
                scenario.recreate()
                scenario.ready()
                scenario.onActivity { assertTrue(it.findViewById<Button>(R.id.year_mode).isSelected) }
            }
            prefs.edit().putString(DEFAULT_VIEW, "YEAR").apply()
            for (action in listOf(null, DateWidget.OPEN_TODAY, EventReminders.OPEN_DAY)) {
                val launch = Intent(context, MainActivity::class.java).setAction(action)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("day", LocalDate.now().plusDays(4).toEpochDay())
                ActivityScenario.launch<MainActivity>(launch).use { scenario ->
                    scenario.ready()
                    scenario.onActivity {
                        val id = if (action == null) R.id.year_mode else R.id.month_mode
                        assertTrue(it.findViewById<Button>(id).isSelected)
                    }
                }
            }
        } finally {
            prefs.edit().putString(DEFAULT_VIEW, old).apply()
        }
    }

    @Test fun switchesKeepOneRowAndUseTheLatestSelection() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.ready()
            scenario.onActivity { host ->
                val month = host.findViewById<Button>(R.id.month_mode)
                val year = host.findViewById<Button>(R.id.year_mode)
                val week = host.findViewById<Button>(R.id.week_mode)
                val scroll = host.findViewById<ScrollView>(R.id.calendar_scroll)
                val y = IntArray(2).also { month.getLocationOnScreen(it) }[1]
                for (button in listOf(week, year, month, year, week)) {
                    button.performClick()
                    assertTrue(button.isSelected)
                    assertSame(button, scroll.findViewById<Button>(button.id))
                    assertEquals(1, listOf(month, year, week).count { it.isSelected })
                    assertEquals(y, IntArray(2).also { month.getLocationOnScreen(it) }[1])
                }
                assertNotNull(scroll.findViewById<View>(R.id.week_list))
                assertNull(scroll.findViewById<View>(R.id.year_progress))
                year.performClick()
                val progress = host.findViewById<android.widget.TextView>(R.id.year_progress).text.toString()
                scroll.findViewById<View>(R.id.next).performClick()
                assertNotEquals(progress, host.findViewById<android.widget.TextView>(R.id.year_progress).text.toString())
                scroll.findViewById<View>(R.id.go_today).performClick()
                assertTrue(year.isSelected)
                assertEquals(progress, host.findViewById<android.widget.TextView>(R.id.year_progress).text.toString())
            }
        }
    }

    @Test fun allThreeViewsKeepNavigationAlignedAcrossThemes() {
        val day = LocalDate.now()
        val first = WeekFields.SUNDAY_START.startOfWeek(day)
        val names = listOf("Project review", "Coffee with Ali", "Lunch", "Team sync",
            "Dinner with Ali", "Design review", "Tennis", "Field trip", "Portfolio deadline")
        val dates = listOf(first.plusDays(1), first.plusDays(2), first.plusDays(3), day, day,
            day.plusDays(1), day.plusDays(1), day.plusDays(5), day.plusDays(9))
        val events = names.mapIndexed { i, name ->
            val time = LocalTime.of(listOf(11, 10, 13, 9, 18, 11, 16, 8, 15)[i], if (i in 3..4 || i == 6) 30 else 0)
            CalendarEvent("sample$i", name, dates[i], time, null, EventColor.entries[(i + 3) % 5], "",
                starred = i == 5 || i >= 7)
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.ready()
            lateinit var screen: CalendarScreen
            scenario.onActivity {
                it.setContentView(R.layout.calendar)
                screen = CalendarScreen(it, {}, {}, {}, {}, {})
            }
            for (style in CalendarStyle.entries) {
                var firstTop: Int? = null
                for (mode in calendarModes) {
                    scenario.onActivity {
                        screen.display(CalendarPage(day, mode), day, style, events, WeekFields.SUNDAY_START)
                    }
                    device.waitForIdleSync()
                    scenario.onActivity { host ->
                        val tab = host.findViewById<Button>(R.id.month_mode)
                        val top = IntArray(2).also { tab.getLocationOnScreen(it) }[1]
                        firstTop = firstTop ?: top
                        assertEquals(firstTop, top)
                        assertEquals(1, tab.lineCount)
                        assertEquals(0, tab.layout.getEllipsisCount(0))
                        assertTrue(tab.width >= host.dp(48))
                        assertTrue(tab.height >= host.dp(48))
                    }
                    if (InstrumentationRegistry.getArguments().getString("screenshots") == "yes") {
                        android.os.SystemClock.sleep(850)
                        val screenshot = device.uiAutomation.takeScreenshot()
                        val file = java.io.File(context.getExternalFilesDir(null), style.name + "-" + mode.name + ".png")
                        file.outputStream().use { screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                        screenshot.recycle()
                    }
                }
            }
        }
    }
}
