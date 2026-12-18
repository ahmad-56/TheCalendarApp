package com.peakcalendar.app

import android.app.Application
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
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
                ruler = ReminderRuler(host, CalendarStyle.CITRUS)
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
                touch(MotionEvent.ACTION_MOVE, -24)
                assertEquals(60, picked)
                touch(MotionEvent.ACTION_MOVE, -ruler.max)
                assertEquals(52 * WEEK_MINUTES, picked)
                touch(MotionEvent.ACTION_UP, -ruler.max)
            }
        }
    }

    @Test fun dayPresetsAndTypedWeeksSurviveRotationAndSave() {
        if (android.os.Build.VERSION.SDK_INT >= 33) runner.uiAutomation.grantRuntimePermission(
            app.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        val event = CalendarEvent(java.util.UUID.randomUUID().toString(), "Portfolio review",
            tomorrow.plusDays(35), LocalTime.of(10, 30), LocalTime.of(11, 30), EventColor.LEAF, "",
            reminders = setOf(30))
        fun MainActivity.sheet() = (editor().childFragmentManager.findFragmentByTag("reminder") as ReminderPickerDialog).dialog
        fun android.app.Dialog.done() {
            val views = arrayListOf<View>()
            window!!.decorView.findViewsWithText(views, app.getString(R.string.done), View.FIND_VIEWS_WITH_TEXT)
            views.filterIsInstance<Button>().single().performClick()
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.ready()
            try {
                scenario.onActivity { host ->
                    host.editEventOn(event.date, event)
                    val editor = host.editor()
                    editor.dialog.findViewById<Button>(R.id.event_reminder).performClick()
                    editor.childFragmentManager.executePendingTransactions()
                }
                runner.waitForIdleSync()
                scenario.onActivity { host ->
                    val dialog = host.sheet()
                    val strip = dialog.findViewById<HorizontalScrollView>(R.id.reminder_presets)
                    val pencil = dialog.findViewById<View>(R.id.reminder_custom)
                    assertTrue(strip.isShown && strip.canScrollHorizontally(1))
                    assertEquals(strip.parent, pencil.parent)
                    assertFalse(dialog.findViewById<View>(R.id.reminder_amount).isShown)
                    val ruler = dialog.findViewById<ReminderRuler>(R.id.reminder_slider)
                    for (lead in dayPresets) {
                        val views = arrayListOf<View>()
                        dialog.window!!.decorView.findViewsWithText(views, ReminderPickerDialog.label(host, lead),
                            View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION)
                        val button = views.filterIsInstance<Button>().single()
                        button.performClick()
                        assertTrue(button.isSelected)
                        assertEquals(lead, ReminderScale.minutes(ruler.progress))
                    }
                }
                capture("week")
                scenario.onActivity { host ->
                    val dialog = host.sheet()
                    dialog.findViewById<View>(R.id.reminder_custom).performClick()
                    val amount = dialog.findViewById<EditText>(R.id.reminder_amount)
                    assertFalse(dialog.findViewById<View>(R.id.reminder_presets).isShown)
                    assertTrue(amount.isShown)
                    assertEquals("1", amount.text.toString())
                    assertTrue(dialog.findViewById<Button>(R.id.reminder_weeks).isSelected)
                    amount.setText("0")
                    dialog.done()
                    assertTrue(dialog.isShowing)
                    assertNotNull(amount.error)
                    amount.setText("2")
                    dialog.findViewById<Button>(R.id.reminder_days).performClick()
                    val ruler = dialog.findViewById<ReminderRuler>(R.id.reminder_slider)
                    assertEquals(2 * DAY_MINUTES, ReminderScale.minutes(ruler.progress))
                    dialog.findViewById<Button>(R.id.reminder_weeks).performClick()
                    assertEquals(2 * WEEK_MINUTES, ReminderScale.minutes(ruler.progress))
                }
                capture("custom")
                scenario.recreate()
                scenario.onActivity { host ->
                    val dialog = host.sheet()
                    val amount = dialog.findViewById<EditText>(R.id.reminder_amount)
                    assertTrue(amount.isShown)
                    assertEquals("2", amount.text.toString())
                    assertTrue(dialog.findViewById<Button>(R.id.reminder_weeks).isSelected)
                    dialog.done()
                    val editor = host.editor()
                    editor.childFragmentManager.executePendingTransactions()
                    val field = editor.dialog.findViewById<Button>(R.id.event_reminder)
                    assertEquals("2 weeks before", field.text.toString())
                    editor.dialog.findViewById<Button>(R.id.save_event).performClick()
                }
                scenario.ready()
                scenario.onActivity { host ->
                    val saved = EventStore.get(app).events.single { it.id == event.id }
                    assertEquals(setOf(2 * WEEK_MINUTES), saved.reminders)
                    val expected = event.date.minusWeeks(2).atTime(event.start).atZone(java.time.ZoneId.systemDefault())
                    assertEquals(expected.toInstant().toEpochMilli(), EventReminders.trigger(saved.date, saved.start, saved.reminders.single()))
                    host.editEventOn(saved.date, saved)
                    val editor = host.editor()
                    editor.dialog.findViewById<Button>(R.id.event_reminder).performClick()
                    editor.childFragmentManager.executePendingTransactions()
                    val ruler = host.sheet().findViewById<ReminderRuler>(R.id.reminder_slider)
                    assertEquals(2 * WEEK_MINUTES, ReminderScale.minutes(ruler.progress))
                }
            } finally {
                scenario.onActivity { EventStore.get(app).write(event.id, null) }
                scenario.ready()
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

    @Test fun liveEventFillsTheCoverUntilItEndsAndRespectsSettings() {
        val prefs = app.getSharedPreferences("appearance", 0)
        val initial = prefs.all[NowBar.PREFERENCE] as? Boolean
        val motion = prefs.all["reduceMotion"] as? Boolean
        val now = LocalDateTime.now()
        fun event(offset: Long, duration: Long): CalendarEvent {
            val start = now.plusMinutes(offset)
            val end = start.plusMinutes(duration)
            return CalendarEvent("live", "Studio check-in", start.toLocalDate(), start.toLocalTime(),
                end.toLocalTime(), EventColor.GOLD, "", endDate = end.toLocalDate(), location = "Room 2")
        }
        val page = CalendarPage(now.toLocalDate())
        lateinit var screen: CalendarScreen
        fun status(host: MainActivity) = host.findViewById<android.widget.TextView>(R.id.live_event_status)
        fun bar(host: MainActivity) = host.findViewById<NowBar>(R.id.now_bar)
        fun cover(host: MainActivity) = host.findViewById<LiveEventBanner>(R.id.live_event_banner)
        try {
            prefs.edit().putBoolean(NowBar.PREFERENCE, true).putBoolean("reduceMotion", false).apply()
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.ready()
                scenario.onActivity { host ->
                    host.setContentView(R.layout.calendar)
                    screen = CalendarScreen(host, {}, {}, {}, {}, {})
                    screen.display(page, page.date, CalendarStyle.CITRUS, emptyList(), WeekFields.ISO)
                }
                val record = InstrumentationRegistry.getArguments().getString("recordBanner") == "yes"
                val clip = if (record) {
                    runner.waitForIdleSync()
                    val file = File(app.getExternalFilesDir(null), "banner-arrival.mp4")
                    runner.uiAutomation.executeShellCommand("screenrecord --time-limit 9 --bit-rate 4000000 ${file.path}")
                        .also { SystemClock.sleep(650) }
                } else null
                scenario.onActivity { host ->
                    screen.updateEvents(page, page.date, listOf(event(12, 30)))
                    if (host.motionAllowed()) assertTrue(bar(host).isShown)
                }
                val until = SystemClock.elapsedRealtime() + 11000
                while (SystemClock.elapsedRealtime() < until) {
                    var landed = false
                    scenario.onActivity { landed = !bar(it).isShown && cover(it).isShown }
                    if (landed) break
                    SystemClock.sleep(75)
                }
                capture("countdown")
                scenario.onActivity { host ->
                    val face = host.findViewById<View>(R.id.period).parent as View
                    assertEquals(face.width, cover(host).width)
                    assertEquals(face.height, cover(host).height)
                    assertFalse(bar(host).isShown)
                    assertTrue(cover(host).isShown)
                    assertTrue(status(host).text.startsWith("In "))
                    assertTrue(cover(host).contentDescription.contains("Room 2"))
                    val stamp = cover(host).getChildAt(0)
                    assertEquals(1f, stamp.scaleX, .001f)
                    assertEquals(0f, stamp.rotation, .001f)
                    assertEquals(0f, stamp.translationY, .001f)
                    screen.updateUpcoming(listOf(event(-5, 30)))
                    assertEquals(host.getString(R.string.live_event), status(host).text.toString())
                    assertTrue(cover(host).isShown)
                }
                capture("live")
                clip?.let { android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use { stream -> stream.readBytes() } }
                scenario.onActivity { host ->
                    status(host).performClick()
                    val agenda = host.fragmentManager.findFragmentByTag(DayAgendaDialog.TAG) as DayAgendaDialog
                    assertTrue(agenda.dialog.isShowing)
                    agenda.dismiss()
                    host.fragmentManager.executePendingTransactions()
                    val scroll = host.findViewById<ScrollView>(R.id.calendar_scroll)
                    scroll.scrollTo(0, scroll.getChildAt(0).height)
                    if (!cover(host).inView()) assertTrue(bar(host).isShown)
                    scroll.scrollTo(0, 0)
                    assertTrue(cover(host).isShown)
                    val next = event(10, 30).copy(id = "next", title = "Next call")
                    screen.updateUpcoming(listOf(event(-5, 30), next))
                    assertTrue(bar(host).isShown)
                    assertTrue(bar(host).contentDescription.contains("Next call"))
                    assertTrue(cover(host).contentDescription.contains("Studio check-in"))
                    assertEquals(host.getString(R.string.live_event), status(host).text.toString())
                    cover(host).performClick()
                    assertEquals("live", host.editor().arguments.getString("eventId"))
                    host.editor().dismiss()
                    host.fragmentManager.executePendingTransactions()
                    screen.updateUpcoming(listOf(event(-40, 30)))
                    assertFalse(cover(host).isShown)
                    assertFalse(bar(host).isShown)
                    assertEquals(1f, host.findViewById<View>(R.id.period).alpha, .001f)
                    prefs.edit().putBoolean("reduceMotion", true).apply()
                    screen.updateUpcoming(listOf(event(5, 20)))
                    assertTrue(cover(host).isShown)
                    assertFalse(bar(host).isShown)
                    screen.updateUpcoming(listOf(event(21, 20)))
                    assertFalse(cover(host).isShown)
                    assertFalse(bar(host).isShown)
                    screen.updateUpcoming(listOf(event(20, 20)))
                    assertTrue(cover(host).isShown)
                    assertFalse(bar(host).isShown)
                    prefs.edit().putBoolean(NowBar.PREFERENCE, false).apply()
                    screen.updateUpcoming(listOf(event(5, 20)))
                    assertFalse(cover(host).isShown)
                    assertFalse(bar(host).isShown)
                }
            }
        } finally {
            prefs.edit().apply {
                if (initial == null) remove(NowBar.PREFERENCE) else putBoolean(NowBar.PREFERENCE, initial)
                if (motion == null) remove("reduceMotion") else putBoolean("reduceMotion", motion)
            }.apply()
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
            }
            runner.waitForIdleSync()
            scenario.onActivity { host ->
                // Test the floating state even if a slow screenshot spans the banner handoff.
                val scroll = host.findViewById<ScrollView>(R.id.calendar_scroll)
                scroll.scrollTo(0, host.dp(240))
                screen.showNotice(host.getString(R.string.event_saved), success = true, event = true,
                    deadline = SystemClock.elapsedRealtime() + 30_000)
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
                screen.showNotice(host.getString(R.string.event_deleted), event = true, undo = {},
                    deadline = SystemClock.elapsedRealtime() + 30_000)
            }
            capture("deleted")
            scenario.onActivity { host ->
                check(host, false)
                screen.clearNotice()
            }
        }
    }
}
