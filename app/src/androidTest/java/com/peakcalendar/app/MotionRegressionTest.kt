package com.peakcalendar.app

import android.view.MotionEvent
import android.view.View
import android.widget.ScrollView
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@Suppress("DEPRECATION")
class MotionRegressionTest {
    @Test fun dialogsStartAtTheirFinalWidthAndSheetEdgesStayFixed() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val drawn = java.util.concurrent.CountDownLatch(1)
            val positions = mutableSetOf<Pair<Int, Int>>()
            scenario.onActivity { host ->
                val style = CalendarStyle.CITRUS
                val panel = host.stack()
                val sheet = host.calendarSheet(style, panel)
                panel.addView(sheetGrip(host, style, sheet::dismiss))
                val width = host.resources.displayMetrics.widthPixels
                assertEquals(minOf(width, host.dp(560)), sheet.window!!.attributes.width)
                val popup = calendarPopup(host, style, "Settings", host.stack())
                assertEquals(minOf(width - host.dp(24), host.dp(460)), popup.window!!.attributes.width)
                val start = android.os.SystemClock.uptimeMillis()
                panel.viewTreeObserver.addOnPreDrawListener {
                    val location = IntArray(2)
                    panel.getLocationOnScreen(location)
                    positions.add(location[0] to panel.width)
                    if (android.os.SystemClock.uptimeMillis() - start < 400) panel.postInvalidateOnAnimation()
                    else {
                        panel.post { sheet.dismiss() }
                        drawn.countDown()
                    }
                    true
                }
                sheet.show()
            }
            assertTrue(drawn.await(8, java.util.concurrent.TimeUnit.SECONDS))
            assertEquals(1, positions.size)
        }
    }

    @Test fun sheetDragReturnsOnCancelAndDaySwitchesRespectMotion() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                DayAgendaDialog.open(host, LocalDate.now(), CalendarStyle.CITRUS)
            }
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            instrumentation.waitForIdleSync()
            scenario.onActivity { host ->
                val sheet = (host.fragmentManager.findFragmentByTag(DayAgendaDialog.TAG) as DayAgendaDialog).dialog
                val grip = sheet.findViewById<View>(R.id.sheet_grip)
                val surface = grip.parent as View
                val first = sheet.findViewById<View>(R.id.agenda_first_tab)
                val second = sheet.findViewById<View>(R.id.agenda_second_tab)
                val selector = first.parent as AgendaTabs
                val page = sheet.findViewById<ScrollView>(R.id.planner_scroll).getChildAt(0)
                val prefs = host.getSharedPreferences("appearance", 0)
                val previous = prefs.getBoolean("reduceMotion", false)
                fun drag(action: Int, y: Int) {
                    val time = android.os.SystemClock.uptimeMillis()
                    val e = MotionEvent.obtain(time, time, action, 20f, host.dp(y).toFloat(), 0)
                    try { grip.dispatchTouchEvent(e) } finally { e.recycle() }
                }
                try {
                    assertTrue(first.height >= host.dp(48) && second.height == first.height)
                    drag(MotionEvent.ACTION_DOWN, 4)
                    drag(MotionEvent.ACTION_MOVE, 52)
                    if (host.motionAllowed()) assertTrue(surface.translationY > 0f)
                    drag(MotionEvent.ACTION_CANCEL, 52)
                    assertTrue(sheet.isShowing)
                    second.performClick()
                    assertTrue(second.isSelected)
                    if (host.motionAllowed()) assertTrue(page.translationX != 0f)
                    first.performClick()
                    assertTrue(first.isSelected)
                    assertEquals(0f, page.translationX, 0f)
                    prefs.edit().putBoolean("reduceMotion", true).apply()
                    second.performClick()
                    assertEquals(1f, selector.position, 0f)
                    assertEquals(0f, page.translationX, 0f)
                } finally {
                    prefs.edit().putBoolean("reduceMotion", previous).apply()
                }
            }
            instrumentation.waitForIdleSync()
            scenario.onActivity { host ->
                val sheet = (host.fragmentManager.findFragmentByTag(DayAgendaDialog.TAG) as DayAgendaDialog).dialog
                sheet.findViewById<View>(R.id.agenda_first_tab).performClick()
            }
            val settled = java.util.concurrent.CountDownLatch(1)
            scenario.onActivity { host ->
                val sheet = (host.fragmentManager.findFragmentByTag(DayAgendaDialog.TAG) as DayAgendaDialog).dialog
                sheet.window!!.decorView.postDelayed({ settled.countDown() }, 500)
            }
            assertTrue(settled.await(5, java.util.concurrent.TimeUnit.SECONDS))
            scenario.onActivity { host ->
                val sheet = (host.fragmentManager.findFragmentByTag(DayAgendaDialog.TAG) as DayAgendaDialog).dialog
                val first = sheet.findViewById<View>(R.id.agenda_first_tab)
                assertEquals(0f, (first.parent as AgendaTabs).position, .001f)
                assertEquals(0f, (sheet.findViewById<View>(R.id.sheet_grip).parent as View).translationY, .001f)
                assertEquals(0f, sheet.findViewById<ScrollView>(R.id.planner_scroll).getChildAt(0).translationX, .001f)
                assertTrue(first.isSelected)
            }
        }
    }

    @Test fun rapidChangesKeepLatestTextAndReducedMotionUsesFinalValues() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                val prefs = host.getSharedPreferences("appearance", 0)
                val previous = prefs.getBoolean("reduceMotion", false)
                val label = TextView(host)
                val root = host.findViewById<FrameLayout>(android.R.id.content)
                root.addView(label)
                try {
                    listOf("0", "1", "2", "1", "3").forEach { label.swapText(it, number = true) }
                    assertEquals("3", label.text.toString())
                    prefs.edit().putBoolean("reduceMotion", true).apply()
                    label.swapText("4", number = true)
                    label.swapText("Tomorrow", 1)
                    label.turnTo(90f)
                    label.indicateError()
                    assertEquals(1f, label.scaleX, 0f)
                    assertEquals(1f, label.alpha, 0f)
                    assertEquals(0f, label.translationX, 0f)
                    assertEquals(90f, label.rotation, 0f)
                    assertEquals("Tomorrow", label.text.toString())
                    assertFalse(host.motionAllowed())
                } finally {
                    root.removeView(label)
                    prefs.edit().putBoolean("reduceMotion", previous).apply()
                }
            }
        }
    }

    @Test fun clearTextAndResetFiltersAreIndependent() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                host.openJournal(LocalDate.now())
                fun checkBadge() {
                    val scroll = host.findViewById<android.widget.ScrollView>(R.id.journal_scroll)
                    val page = scroll.getChildAt(0) as android.view.ViewGroup
                    assertEquals("Beta Version", (page.getChildAt(0) as TextView).text.toString())
                }
                checkBadge()
                host.findViewById<View>(R.id.open_search).performClick()
                checkBadge()
                host.findViewById<EditText>(R.id.search_input).setText("Birthday")
                host.pickedDate(true, LocalDate.now())
                val reset = host.findViewById<View>(R.id.reset_filters)
                assertEquals(View.VISIBLE, reset.visibility)
                val action = host.findViewById<View>(R.id.search_action)
                assertEquals(host.getString(R.string.search_clear), action.contentDescription)
                action.performClick()
                assertEquals(host.getString(R.string.nav_search), action.contentDescription)
                val input = host.findViewById<EditText>(R.id.search_input)
                assertEquals("", input.text.toString())
                assertEquals(View.VISIBLE, reset.visibility)
                input.setText("Meet")
                reset.performClick()
                assertEquals("Meet", input.text.toString())
                assertEquals(View.GONE, reset.visibility)
            }
        }
    }

    @Test fun starStateSurvivesEditorRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                host.editEventOn(LocalDate.now(), null)
                host.fragmentManager.executePendingTransactions()
                val editor = host.fragmentManager.findFragmentByTag("event-editor") as EventEditorDialog
                val star = editor.dialog.findViewById<CheckBox>(R.id.star_event)
                assertFalse(star.isChecked)
                assertNull(star.background)
                val outline = star.foreground
                assertNotNull(outline)
                star.performClick()
                assertTrue(star.isChecked)
                assertNull(star.background)
                assertNotSame(outline, star.foreground)
                val row = star.parent as EventTitleRow
                assertEquals(host.motionAllowed(), row.isShimmering)
                star.performClick()
                assertFalse(row.isShimmering)
                star.performClick()
                assertTrue(star.isChecked)
            }
            scenario.recreate()
            scenario.onActivity { host ->
                val editor = host.fragmentManager.findFragmentByTag("event-editor") as EventEditorDialog
                assertTrue(editor.dialog.findViewById<CheckBox>(R.id.star_event).isChecked)
            }
        }
    }
}
