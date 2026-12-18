package com.peakcalendar.app

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationRegressionTest {
    private fun View.descendants(): Sequence<View> = sequence {
        yield(this@descendants)
        if (this@descendants is ViewGroup) {
            for (i in 0 until childCount) yieldAll(getChildAt(i).descendants())
        }
    }

    @Test fun rapidJournalPagingKeepsGridAndPreferredDayBeforeCallbacks() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                host.openJournal(LocalDate.of(2026, 1, 31))
                val grid = host.findViewById<ViewGroup>(R.id.photo_grid)
                fun checkMonth(expected: LocalDate) {
                    assertSame(grid, host.findViewById<View>(R.id.photo_grid))
                    val tiles = (0 until grid.childCount).map { grid.getChildAt(it) as ViewGroup }
                        .flatMap { row -> (0 until row.childCount).map(row::getChildAt) }
                        .filter { it.isShown }
                    assertEquals(expected.lengthOfMonth(), tiles.size)
                    assertTrue(tiles.single { it.isSelected }.contentDescription.contains(host.calendarDate(expected, year = true)))
                }
                checkMonth(LocalDate.of(2026, 1, 31))
                repeat(3) {
                    host.findViewById<View>(R.id.photo_grid_next).performClick()
                    checkMonth(LocalDate.of(2026, 2, 28))
                    host.findViewById<View>(R.id.photo_grid_next).performClick()
                    checkMonth(LocalDate.of(2026, 3, 31))
                    repeat(2) { host.findViewById<View>(R.id.photo_grid_previous).performClick() }
                }
                checkMonth(LocalDate.of(2026, 1, 31))
                host.findViewById<ImageButton>(R.id.open_search).performClick()
                assertTrue(host.findViewById<View>(R.id.search_input).isShown)
                host.findViewById<View>(R.id.page_back).performClick()
                checkMonth(LocalDate.of(2026, 1, 31))
            }
        }
    }

    private fun drag(root: View, left: Boolean) {
        val down = SystemClock.uptimeMillis()
        val positions = listOf(.83f, .74f, .61f, .47f, .30f, .17f)
        positions.forEachIndexed { index, x ->
            val action = when (index) {
                0 -> MotionEvent.ACTION_DOWN
                positions.lastIndex -> MotionEvent.ACTION_UP
                else -> MotionEvent.ACTION_MOVE
            }
            val event = MotionEvent.obtain(down, down + index * 16L, action,
                root.width * if (left) x else 1 - x, root.height * .46f, 0)
            try { root.dispatchTouchEvent(event) } finally { event.recycle() }
        }
    }

    @Test fun interruptedSwipeReturnsToCalendarAndReducedMotionDisablesSliding() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val runner = InstrumentationRegistry.getInstrumentation()
            runner.waitForIdleSync()
            scenario.onActivity { host ->
                val root = host.findViewById<View>(R.id.outer)
                val page = host.findViewById<View>(R.id.calendar_page)
                val journal = host.findViewById<View>(R.id.journal_page)
                val prefs = host.getSharedPreferences("appearance", 0)
                val original = prefs.getBoolean("reduceMotion", false)
                val down = SystemClock.uptimeMillis()
                fun send(action: Int, fraction: Float) {
                    val direction = if (root.layoutDirection == View.LAYOUT_DIRECTION_LTR) fraction else 1f - fraction
                    val touch = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action,
                        root.width * direction, root.height * .47f, 0)
                    try { root.dispatchTouchEvent(touch) } finally { touch.recycle() }
                }
                try {
                    prefs.edit().putBoolean("reduceMotion", false).apply()
                    send(MotionEvent.ACTION_DOWN, .85f)
                    send(MotionEvent.ACTION_MOVE, .65f)
                    send(MotionEvent.ACTION_MOVE, .48f)
                    if (host.motionAllowed()) {
                        assertTrue(journal.isShown)
                        assertTrue(kotlin.math.abs(page.translationX) > root.width * .3f)
                        assertTrue(page.translationX * journal.translationX < 0)
                    }
                    send(MotionEvent.ACTION_CANCEL, .48f)
                    send(MotionEvent.ACTION_DOWN, .85f)
                    send(MotionEvent.ACTION_CANCEL, .85f)
                    assertTrue(page.isShown)
                    assertFalse(journal.isShown)
                    assertEquals(0f, page.translationX, 0f)
                    prefs.edit().putBoolean("reduceMotion", true).apply()
                    host.findViewById<View>(R.id.journal).performClick()
                    assertTrue(journal.isShown)
                    assertFalse(page.isShown)
                    assertEquals(0f, journal.translationX, 0f)
                    host.findViewById<View>(R.id.page_back).performClick()
                    assertTrue(page.isShown)
                    assertFalse(journal.isShown)
                } finally {
                    prefs.edit().putBoolean("reduceMotion", original).apply()
                }
            }
        }
    }

    @Test fun swipingBothWaysKeepsTheMainCalendarAndIconShortcuts() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val runner = InstrumentationRegistry.getInstrumentation()
            val ready = java.util.concurrent.CountDownLatch(1)
            scenario.onActivity { EventStore.get(it.application).refreshReminders(ready::countDown) }
            assertTrue(ready.await(15, java.util.concurrent.TimeUnit.SECONDS))
            val target = LocalDate.now().let { it.withDayOfMonth(if (it.dayOfMonth == 15) 16 else 15) }
            lateinit var selected: View
            runner.waitForIdleSync()
            scenario.onActivity { host ->
                val root = host.findViewById<View>(R.id.outer)
                val journal = root.findViewById<ImageButton>(R.id.journal)
                assertTrue(journal.isClickable && journal.isShown)
                assertEquals(host.getString(R.string.journal), journal.contentDescription)
                assertTrue(root.findViewById<View>(R.id.open_search) is ImageButton)
                assertFalse(root.descendants().filterIsInstance<TextView>().any { it.text == host.getString(R.string.nav_search) })
                val month = root.descendants().filterIsInstance<MonthGrid>().single()
                selected = month.descendants().filterIsInstance<android.widget.Button>()
                    .single { it.text.toString() == java.text.NumberFormat.getIntegerInstance().format(target.dayOfMonth) }
                selected.performClick()
                assertTrue(selected.isSelected)
                drag(root, root.layoutDirection == View.LAYOUT_DIRECTION_LTR)
                assertTrue(root.findViewById<View>(R.id.photo_grid).isShown)
                assertTrue(root.findViewById<View>(R.id.journal_date).contentDescription.contains(host.calendarDate(target, year = true)))
                root.findViewById<View>(R.id.photo_grid_next).performClick()
            }
            runner.waitForIdleSync()
            scenario.onActivity { host ->
                val root = host.findViewById<View>(R.id.outer)
                drag(root, root.layoutDirection != View.LAYOUT_DIRECTION_LTR)
                assertTrue(root.findViewById<View>(R.id.calendar_scroll).isShown)
                assertTrue(selected.isShown && selected.isSelected)
            }
            var settled = false
            val deadline = SystemClock.elapsedRealtime() + 5000
            while (!settled && SystemClock.elapsedRealtime() < deadline) {
                scenario.onActivity { host ->
                    settled = !host.findViewById<View>(R.id.journal_scroll).isShown
                }
                if (!settled) SystemClock.sleep(40)
            }
            assertTrue(settled)
        }
    }

    @Test fun emptySearchDoesNotLoadUnfilteredEventsAndRapidTypingPublishesOnce() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                host.findViewById<View>(R.id.open_search).performClick()
                val results = host.findViewById<ViewGroup>(R.id.search_results)
                assertTrue(results.descendants().filterIsInstance<TextView>().any {
                    it.text == host.getString(R.string.search_prompt) || it.text == host.getString(R.string.search_recents)
                })
                val input = host.findViewById<android.widget.EditText>(R.id.search_input)
                input.setText("N")
                input.setText("Night")
                input.setText(java.util.UUID.randomUUID().toString())
                assertTrue(results.childCount > 0)
            }
            val deadline = SystemClock.elapsedRealtime() + 10000
            var complete = false
            while (!complete && SystemClock.elapsedRealtime() < deadline) {
                scenario.onActivity { host ->
                    val results = host.findViewById<ViewGroup>(R.id.search_results)
                    assertTrue(results.childCount > 0)
                    complete = results.descendants().filterIsInstance<TextView>()
                        .count { it.text == host.getString(R.string.search_no) } == 2
                }
                if (!complete) SystemClock.sleep(80)
            }
            assertTrue(complete)
        }
    }

    @Suppress("DEPRECATION")
    @Test fun settingsHasOneExpandedPanelAndKeepsPhotoBackupsReachable() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                host.findViewById<View>(R.id.settings).performClick()
                host.fragmentManager.executePendingTransactions()
                val dialog = host.fragmentManager.findFragmentByTag("settings") as CalendarSettingsDialog
                val root = dialog.dialog.findViewById<View>(android.R.id.content)
                fun section(title: Int) = root.findViewWithTag<View>(title)
                fun toggle(title: Int) {
                    root.descendants().single { it.isClickable && it.contentDescription?.startsWith(host.getString(title) + ",") == true }
                        .performClick()
                }
                toggle(R.string.nav_calendar)
                assertTrue(section(R.string.nav_calendar).isShown)
                val default = section(R.string.nav_calendar).findViewById<View>(R.id.default_view)
                assertTrue(default.isShown)
                val mode = host.getSharedPreferences("appearance", 0).defaultView()
                assertTrue(default.contentDescription.contains(host.getString(mode.tabTitle)))
                toggle(R.string.journal)
                assertFalse(section(R.string.nav_calendar).isShown)
                val visible = section(R.string.journal).descendants().filterIsInstance<TextView>().filter { it.isShown }
                for (title in listOf(R.string.archive_export, R.string.archive_import)) {
                    assertTrue(visible.any { it.text == host.getString(title) })
                }
                toggle(R.string.journal)
                assertFalse(section(R.string.journal).isShown)
            }
        }
    }
}
