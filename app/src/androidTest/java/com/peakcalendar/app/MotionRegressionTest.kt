package com.peakcalendar.app

import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@Suppress("DEPRECATION")
class MotionRegressionTest {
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
