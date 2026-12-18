package com.peakcalendar.app

import android.app.Application
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ScrollView
import android.widget.Switch
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.WeekFields
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@Suppress("DEPRECATION")
@RunWith(AndroidJUnit4::class)
class EventEditorFlowTest {
    private val runner = InstrumentationRegistry.getInstrumentation()
    private val app = runner.targetContext.applicationContext as Application
    private val tomorrow get() = LocalDate.now().plusDays(1)

    private fun capture(name: String) {
        runner.waitForIdleSync()
        if (InstrumentationRegistry.getArguments().getString("screenshots") != "yes") return
        SystemClock.sleep(600)
        val image = runner.uiAutomation.takeScreenshot()
        val file = File(app.getExternalFilesDir(null), "editor-$name.png")
        file.outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
    }

    private fun MainActivity.editor() = fragmentManager.findFragmentByTag("event-editor") as EventEditorDialog

    private fun ActivityScenario<MainActivity>.ready() {
        val done = CountDownLatch(1)
        onActivity { EventStore.get(it.application).refreshReminders(done::countDown) }
        assertTrue(done.await(15, TimeUnit.SECONDS))
    }

    @Test fun reminderRulerTracksTapsDragsAndKeyboardSteps() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.ready()
            lateinit var ruler: ReminderRuler
            var picked = 30
            scenario.onActivity { host ->
                ruler = ReminderRuler(host, CalendarStyle.CITRUS, (0..60).toList())
                ruler.display(30, false)
                ruler.onPick = { picked = it }
                host.setContentView(ruler)
            }
            runner.waitForIdleSync()
            fun touch(action: Int, steps: Int) {
                val now = SystemClock.uptimeMillis()
                val step = 11 * ruler.resources.displayMetrics.density *
                    ruler.resources.configuration.fontScale.coerceAtLeast(1f)
                val event = MotionEvent.obtain(now, now, action, ruler.width / 2f + steps * step, ruler.height / 2f, 0)
                try { ruler.dispatchTouchEvent(event) } finally { event.recycle() }
            }
            scenario.onActivity {
                touch(MotionEvent.ACTION_DOWN, 5)
                touch(MotionEvent.ACTION_UP, 5)
            }
            val end = SystemClock.elapsedRealtime() + 3000
            while (SystemClock.elapsedRealtime() < end) {
                var done = false
                scenario.onActivity { done = picked == 35 }
                if (done) break
                SystemClock.sleep(35)
            }
            scenario.onActivity {
                assertEquals(35, picked)
                ruler.display(35, false)
                assertTrue(ruler.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT,
                    KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)))
                assertEquals(36, picked)
                touch(MotionEvent.ACTION_DOWN, 0)
                touch(MotionEvent.ACTION_MOVE, -6)
                assertEquals(42, picked)
                touch(MotionEvent.ACTION_MOVE, -40)
                assertEquals(60, picked)
                touch(MotionEvent.ACTION_UP, -40)
            }
        }
    }

    @Test fun newEventDefaultsRespectOffOverridesAndElapsedTimes() {
        val prefs = app.getSharedPreferences("appearance", 0)
        val previous = prefs.getString(DEFAULT_REMINDERS, null)
        try {
            prefs.edit().remove(DEFAULT_REMINDERS).apply()
            val calendar = PeakCalendar(PERSONAL, "Personal", EventColor.VIOLET)
            assertEquals(setOf(30), app.defaults(calendar))
            assertTrue(app.defaults(calendar.copy(defaults = emptySet())).isEmpty())
            assertEquals(setOf(15, 60), app.defaults(calendar.copy(defaults = setOf(15, 60))))
            app.defaultReminders = emptySet()
            assertTrue(app.defaults(calendar).isEmpty())
            prefs.edit().remove(DEFAULT_REMINDERS).apply()
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.ready()
                scenario.onActivity { host ->
                    host.editEventOn(tomorrow, null)
                    host.fragmentManager.executePendingTransactions()
                    val editor = host.editor()
                    val field = editor.dialog.findViewById<Button>(R.id.event_reminder)
                    assertEquals(ReminderPickerDialog.label(host, 30), field.text.toString())
                    editor.pickedDate(true, tomorrow.minusDays(2))
                    assertEquals(host.getString(R.string.reminder_off), field.text.toString())
                    editor.pickedDate(true, tomorrow)
                    assertEquals(ReminderPickerDialog.label(host, 30), field.text.toString())
                    editor.pickedReminder(null)
                    editor.pickedTime(true, LocalTime.NOON)
                    assertEquals(host.getString(R.string.reminder_off), field.text.toString())
                    editor.dismiss()
                }
                scenario.onActivity { host ->
                    host.startOnboarding(true)
                    host.fragmentManager.executePendingTransactions()
                    val setup = host.fragmentManager.findFragmentByTag("onboarding") as OnboardingPreviewDialog
                    assertTrue(setup.dialog.findViewById<Button>(R.id.default_reminders).text.contains("30"))
                }
                capture("setup")
                assertFalse(prefs.contains(DEFAULT_REMINDERS))
            }
        } finally {
            prefs.edit().putString(DEFAULT_REMINDERS, previous).apply()
        }
    }

    @Test fun inlineMenusPreserveImportedColoursAndReminderSwitch() {
        val item = CalendarEvent("sample", "Portfolio review", tomorrow, LocalTime.of(10, 30),
            LocalTime.of(11, 30), EventColor.OCEAN, "", starred = true, importedColor = 0xff55b9a7.toInt(),
            reminders = setOf(30))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.ready()
            scenario.onActivity { host ->
                EventEditorDialog.new(tomorrow, item, CalendarStyle.CITRUS).show(host.fragmentManager, "event-editor")
                host.fragmentManager.executePendingTransactions()
                host.editor().dialog.findViewById<View>(R.id.colour_control).performClick()
            }
            capture("colours")
            scenario.onActivity { host ->
                val dialog = host.editor().dialog
                val swatches = dialog.findViewById<ViewGroup>(R.id.colour_choices)
                assertTrue(swatches.isShown)
                assertTrue(dialog.findViewById<View>(R.id.colour_control).contentDescription.contains(host.getString(R.string.imported_color)))
                val options = arrayListOf<View>()
                swatches.findViewsWithText(options, host.getString(R.string.coral), View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION)
                options.single().performClick()
                assertFalse(swatches.isShown)
                dialog.findViewById<View>(R.id.calendar_control).performClick()
                assertTrue(dialog.findViewById<View>(R.id.calendar_choices).isShown)
            }
            capture("calendars")
            scenario.recreate()
            scenario.onActivity { host ->
                val editor = host.editor()
                val dialog = editor.dialog
                val calendars = dialog.findViewById<ViewGroup>(R.id.calendar_choices)
                assertTrue(calendars.isShown)
                calendars.findViewWithTag<View>("work").performClick()
                assertFalse(calendars.isShown)
                assertTrue(dialog.findViewById<View>(R.id.colour_control).contentDescription.contains(host.getString(R.string.coral)))
                dialog.findViewById<Button>(R.id.event_reminder).performClick()
                editor.childFragmentManager.executePendingTransactions()
            }
            capture("reminder")
            scenario.onActivity { host ->
                val picker = host.editor().childFragmentManager.findFragmentByTag("reminder") as ReminderPickerDialog
                val ruler = picker.dialog.findViewById<ReminderRuler>(R.id.reminder_slider)
                assertTrue(ruler.isShown && ruler.height >= host.dp(48))
                val active = picker.dialog.findViewById<Switch>(R.id.reminder_enabled)
                assertTrue(active.isChecked)
                active.performClick()
                assertFalse(active.isChecked)
                active.performClick()
                assertTrue(active.isChecked)
                picker.dismiss()
            }
        }
    }

    @Test fun noticesClearTheNowBarAndUseDifferentScoutExpressions() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.ready()
            lateinit var screen: CalendarScreen
            val now = LocalDateTime.now()
            val soon = now.plusMinutes(12)
            val items = listOf(CalendarEvent("soon", "Studio check-in", soon.toLocalDate(),
                soon.toLocalTime(), null, EventColor.LEAF, "")) + (1..9).map {
                CalendarEvent("e$it", "Review $it", now.toLocalDate(), LocalTime.of(it, 0),
                    null, EventColor.OCEAN, "")
            }
            scenario.onActivity { host ->
                host.setContentView(R.layout.calendar)
                screen = CalendarScreen(host, {}, {}, {}, {}, {})
                screen.display(CalendarPage(now.toLocalDate()), now.toLocalDate(), CalendarStyle.CITRUS, items, WeekFields.ISO)
                screen.showNotice(host.getString(R.string.event_saved), success = true, event = true)
            }
            capture("saved")
            fun check(host: MainActivity, saved: Boolean) {
                val face = host.findViewById<ScoutFace>(R.id.notice_scout)
                assertTrue(face.isShown)
                assertEquals(saved, face.happy)
                val message = face.parent as CalendarNotice
                val bar = host.findViewById<View>(R.id.now_bar)
                val scroll = host.findViewById<ScrollView>(R.id.calendar_scroll)
                assertTrue(bar.isShown)
                val floating = host.findViewById<View>(R.id.calendar_float)
                assertTrue(floating.width < scroll.width)
                assertNull(floating.background)
                assertFalse(scroll.clipToPadding)
                assertEquals(floating.height, scroll.paddingBottom)
                val feedback = host.findViewById<View>(R.id.calendar_feedback)
                assertTrue(message.bottom + feedback.top <= bar.top)
                if (!saved) {
                    assertFalse(scroll.canScrollVertically(1))
                    assertTrue(scroll.getChildAt(0).bottom - scroll.scrollY <= floating.top)
                }
                val outer = host.findViewById<View>(R.id.outer)
                assertTrue(bar.bottom + floating.top <= outer.height - outer.paddingBottom - outer.paddingTop)
                val views = (0 until message.childCount).map { message.getChildAt(it) }
                assertEquals(saved, views.filterIsInstance<StatusBadge>().single().isShown)
                assertEquals(!saved, views.filterIsInstance<Button>().single().isShown)
            }
            scenario.onActivity { host ->
                check(host, true)
                host.findViewById<ScrollView>(R.id.calendar_scroll).scrollTo(0, Int.MAX_VALUE / 2)
                screen.showNotice(host.getString(R.string.event_deleted), event = true, undo = {})
            }
            capture("deleted")
            scenario.onActivity { host ->
                check(host, false)
                screen.clearNotice()
            }
        }
    }
}
