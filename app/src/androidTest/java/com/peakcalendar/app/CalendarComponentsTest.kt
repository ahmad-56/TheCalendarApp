package com.peakcalendar.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalendarComponentsTest {
    private fun View.descendants(): List<View> = if (this is ViewGroup)
        (0 until childCount).flatMap { getChildAt(it).descendants() } + this else listOf(this)

    @Suppress("DEPRECATION")
    @Test fun sheetHandleAcceptsTapsAndDownwardSwipesOnly() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                val manager = host.fragmentManager
                fun gesture(view: View, dx: Int, dy: Int, end: Int = MotionEvent.ACTION_UP) {
                    val now = android.os.SystemClock.uptimeMillis()
                    fun send(action: Int, x: Int, y: Int) {
                        val e = MotionEvent.obtain(now, now, action, host.dp(10 + x).toFloat(), host.dp(10 + y).toFloat(), 0)
                        try { view.dispatchTouchEvent(e) } finally { e.recycle() }
                    }
                    send(MotionEvent.ACTION_DOWN, 0, 0)
                    send(MotionEvent.ACTION_MOVE, dx, dy)
                    send(end, dx, dy)
                    manager.executePendingTransactions()
                }
                val tag = "grip-test"
                val editor = EventEditorDialog.new(LocalDate.now(), null, CalendarStyle.CITRUS)
                editor.show(manager, tag)
                manager.executePendingTransactions()
                val grip = editor.dialog.findViewById<View>(R.id.sheet_grip)
                assertEquals(if (host.motionAllowed()) R.style.AgendaSheetMotion else 0,
                    editor.dialog.window!!.attributes.windowAnimations)
                gesture(grip, 65, 1)
                gesture(grip, 0, -54)
                gesture(grip, 0, 52, MotionEvent.ACTION_CANCEL)
                assertSame(editor, manager.findFragmentByTag(tag))
                gesture(grip, 1, 1)
                assertNull(manager.findFragmentByTag(tag))
                for (dy in listOf(0, 55)) {
                    DayAgendaDialog.open(host, LocalDate.now(), CalendarStyle.CITRUS)
                    manager.executePendingTransactions()
                    val sheet = manager.findFragmentByTag(DayAgendaDialog.TAG) as DayAgendaDialog
                    gesture(sheet.dialog.findViewById(R.id.sheet_grip), 0, dy)
                    assertNull(manager.findFragmentByTag(DayAgendaDialog.TAG))
                }
            }
        }
    }

    @Test fun invalidSaveUsesOneEditorNoticeAndCancellingReminderKeepsDraft() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                val editor = EventEditorDialog.new(LocalDate.now().plusDays(1), null, CalendarStyle.MIDNIGHT)
                editor.show(host.fragmentManager, "event-editor")
                host.fragmentManager.executePendingTransactions()
                val root = editor.dialog.findViewById<View>(android.R.id.content)
                val save = root.findViewById<Button>(R.id.save_event)
                repeat(2) { save.performClick() }
                val notice = root.descendants().filterIsInstance<CalendarNotice>().single()
                assertEquals(host.getString(R.string.title_required), notice.contentDescription)
                val reminder = root.findViewById<Button>(R.id.event_reminder)
                val original = reminder.text.toString()
                reminder.performClick()
                editor.childFragmentManager.executePendingTransactions()
                val picker = editor.childFragmentManager.findFragmentByTag("reminder") as ReminderPickerDialog
                val choices = picker.dialog.findViewById<View>(android.R.id.content).descendants().filterIsInstance<Button>()
                val quarterHour = choices.single { it.contentDescription == "15 minutes before" }
                quarterHour.performClick()
                assertTrue(quarterHour.isSelected)
                choices.single { it.text == host.getString(android.R.string.cancel) }.performClick()
                editor.childFragmentManager.executePendingTransactions()
                assertEquals(original, reminder.text.toString())
                assertTrue(editor.dialog.isShowing)
            }
        }
    }

    @Test fun customSliderLeadUpdatesPreviewAndReopensAtTheSameTime() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        if (android.os.Build.VERSION.SDK_INT >= 33) instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                val editor = EventEditorDialog.new(LocalDate.now().plusDays(1), null, CalendarStyle.SORBET)
                editor.show(host.fragmentManager, "event-editor")
                host.fragmentManager.executePendingTransactions()
                val field = editor.dialog.findViewById<Button>(R.id.event_reminder)
                fun picker(): ReminderPickerDialog {
                    field.performClick()
                    editor.childFragmentManager.executePendingTransactions()
                    return editor.childFragmentManager.findFragmentByTag("reminder") as ReminderPickerDialog
                }
                val dialog = picker().dialog
                val slider = dialog.findViewById<android.widget.SeekBar>(R.id.reminder_slider)
                val args = android.os.Bundle().apply {
                    putFloat(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, 66f)
                }
                assertTrue(slider.performAccessibilityAction(
                    android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id, args))
                val views = dialog.findViewById<View>(android.R.id.content).descendants()
                assertTrue(views.filterIsInstance<android.widget.TextView>().any { it.text == host.timeLabel(java.time.LocalTime.of(7, 30)) })
                views.filterIsInstance<Button>().single { it.text == host.getString(R.string.done) }.performClick()
                editor.childFragmentManager.executePendingTransactions()
                val lead = ReminderPickerDialog.label(host, 90)
                assertEquals(lead, field.text.toString())
                assertEquals(host.getString(R.string.reminder_choice, lead), field.contentDescription)
                assertEquals(66, picker().dialog.findViewById<android.widget.SeekBar>(R.id.reminder_slider).progress)
            }
        }
    }

    @Test fun longUpcomingEventAndAllAgendaRowsFit() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                host.setContentView(R.layout.calendar)
                val screen = CalendarScreen(host, {}, {}, {}, {}, {})
                val day = LocalDate.now().plusDays(1)
                val title = "Workshop on accessible calendar layouts and readable event notifications"
                val events = (1..8).map { CalendarEvent("item-$it", "$title $it", day,
                    java.time.LocalTime.of(8 + it, 0), null, EventColor.OCEAN, "") }
                screen.display(CalendarPage(day), LocalDate.now(), CalendarStyle.CITRUS, events, WeekFields.ISO)
                val body = host.findViewById<LinearLayout>(R.id.calendar_content)
                body.measure(View.MeasureSpec.makeMeasureSpec(host.dp(400), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                body.layout(0, 0, body.measuredWidth, body.measuredHeight)
                val agenda = body.findViewById<View>(R.id.home_agenda)
                val rows = agenda.descendants().filter { it.contentDescription?.startsWith(title) == true }
                assertEquals(8, rows.size)
                assertTrue(agenda.height >= rows.sumOf { it.height })
                val firstTitle = agenda.descendants().filterIsInstance<android.widget.TextView>()
                    .single { it.text == events.first().title }
                assertTrue(firstTitle.lineCount > 1)
                assertEquals(0, firstTitle.layout.getEllipsisCount(firstTitle.lineCount - 1))
                assertEquals(View.GONE, host.findViewById<View>(R.id.now_bar).visibility)
            }
        }
    }

    @Test fun monthDatesUnderlineEventsAndKeepAccessibleCounts() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val today = LocalDate.of(2026, 12, 3)
            val previous = today.minusDays(3)
            val event = CalendarEvent("previous", "Visit", previous, null, null, EventColor.LEAF, "", importedColor = 0xFF346BB4.toInt())
            val style = CalendarStyle.SORBET
            var picked: LocalDate? = null
            val month = MonthGrid(instrumentation.targetContext, CalendarPage(today), today, style,
                listOf(event), WeekFields.ISO) { picked = it }
            val buttons = month.descendants().filterIsInstance<Button>()
            assertEquals(35, buttons.size)
            val first = buttons.first()
            assertFalse(buttons.any { it.paint.isUnderlineText })
            assertEquals(style.muted, first.currentTextColor)
            assertTrue(first.contentDescription.contains(instrumentation.targetContext.resources
                .getQuantityString(R.plurals.event_count, 1, 1)))
            first.performClick()
            assertEquals(previous, picked)
            assertEquals(1, buttons.count { it.isSelected })
            val selected = buttons.single { it.isSelected }
            val size = instrumentation.targetContext.dp(48)
            val exact = View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY)
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(size * size)
            val shades = EventColor.entries.map { it.argb }.toSet() + event.displayColor
            fun marks(button: Button): List<Int> {
                button.measure(exact, exact)
                button.layout(0, 0, size, size)
                bitmap.eraseColor(android.graphics.Color.TRANSPARENT)
                button.draw(Canvas(bitmap))
                bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
                // Count runs below the number so same-color neighboring dashes stay distinct.
                val y = (button.baseline until size).maxBy { row ->
                    (0 until size).count { pixels[row * size + it] in shades }
                }
                return (0 until size).mapNotNull { x ->
                    val pos = y * size + x
                    pixels[pos].takeIf { it in shades && (x == 0 || pixels[pos - 1] != it) }
                }
            }
            assertTrue(marks(selected).isEmpty())
            assertEquals(style.highlight, bitmap.getPixel(size / 4, size / 3))
            assertEquals(listOf(event.displayColor), marks(first))
            val trip = event.copy(endDate = today)
            val meeting = event.copy(id = "meeting", date = today, endDate = today)
            month.update(CalendarPage(today), today, listOf(trip, meeting))
            assertEquals(buttons.take(4), buttons.filter { marks(it).isNotEmpty() })
            assertEquals(listOf(event.displayColor, event.displayColor), marks(selected))
            assertTrue(selected.contentDescription.contains(instrumentation.targetContext.resources
                .getQuantityString(R.plurals.event_count, 2, 2)))
            month.update(CalendarPage(today), today, listOf(meeting))
            assertTrue(marks(first).isEmpty())
            assertEquals(listOf(event.displayColor), marks(selected))
            val busy = EventColor.entries.mapIndexed { index, color ->
                meeting.copy(id = "entry-$index", color = color, importedColor = null,
                    start = java.time.LocalTime.of(index + 9, 0), starred = index == 4)
            }
            month.update(CalendarPage(today), today, busy.reversed())
            assertEquals(busy.take(4).map { it.displayColor }, marks(selected))
            assertEquals(MonthGrid.STAR_GOLD, bitmap.getPixel(size / 4, size / 3))
            assertTrue(selected.contentDescription.contains(month.resources.getQuantityString(R.plurals.event_count, 5, 5)))
            val star = meeting.copy(starred = true, endDate = today.plusDays(1))
            month.update(CalendarPage(today), today, listOf(star))
            assertEquals(listOf(event.displayColor), marks(selected))
            assertEquals(MonthGrid.STAR_GOLD, bitmap.getPixel(size / 4, size / 3))
            val label = instrumentation.targetContext.getString(R.string.has_starred_event)
            assertEquals(2, buttons.count { it.contentDescription.contains(label) })
            month.update(CalendarPage(today), today, listOf(meeting))
            assertEquals(listOf(event.displayColor), marks(selected))
            assertEquals(style.highlight, bitmap.getPixel(size / 4, size / 3))
            month.update(CalendarPage(today), today, listOf(meeting.copy(importedColor = null)))
            assertEquals(listOf(EventColor.LEAF.argb), marks(selected))
            month.update(CalendarPage(today), today, emptyList())
            assertTrue(buttons.all { marks(it).isEmpty() })
        }
    }

    @Test fun agendaCardsUseEqualWidthsWhenStackedAndSideBySide() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                val shortcuts = HomeAgenda(host, CalendarStyle.CITRUS) {}
                shortcuts.bind(LocalDate.now(), emptyList())
                val today = shortcuts.findViewById<View>(R.id.upcoming_events_button).parent.parent as View
                val tomorrow = shortcuts.findViewById<View>(R.id.tomorrow_events_button).parent.parent as View
                for (size in listOf(192, 600, 192)) {
                    val width = host.dp(size)
                    shortcuts.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                    shortcuts.layout(0, 0, width, shortcuts.measuredHeight)
                    if (size == 192) {
                        assertEquals(width, today.width)
                        assertEquals(width, tomorrow.width)
                        assertTrue(tomorrow.top > today.bottom)
                    } else {
                        assertEquals(today.top, tomorrow.top)
                        assertTrue(kotlin.math.abs(today.width - tomorrow.width) <= 1)
                    }
                }
            }
        }
    }

    @Test fun upcomingOpensSwitchableAgendaAndNowBarFollowsLiveEvents() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                host.setContentView(R.layout.calendar)
                val screen = CalendarScreen(host, {}, {}, {}, {}, {})
                val now = java.time.LocalDateTime.now()
                val day = now.toLocalDate()
                val start = now.plusMinutes(12)
                val event = CalendarEvent("soon", "Library pickup", start.toLocalDate(),
                    start.toLocalTime(), null, EventColor.LEAF, "")
                val page = CalendarPage(day)
                screen.display(page, day, CalendarStyle.MIDNIGHT, emptyList(), WeekFields.ISO)
                assertTrue(host.findViewById<View>(R.id.home_agenda).isShown)
                val bar = host.findViewById<View>(R.id.now_bar)
                assertEquals(View.GONE, bar.visibility)
                host.findViewById<View>(R.id.upcoming_events_button).performClick()
                fun sheet() = host.fragmentManager.findFragmentByTag(DayAgendaDialog.TAG) as DayAgendaDialog
                val dialog = sheet()
                val first = dialog.dialog.findViewById<View>(R.id.agenda_first_tab)
                val second = dialog.dialog.findViewById<View>(R.id.agenda_second_tab)
                val date = dialog.dialog.findViewById<android.widget.TextView>(R.id.agenda_date)
                assertTrue(second.contentDescription.startsWith(host.getString(R.string.tomorrow)))
                second.performClick()
                val tomorrow = day.plusDays(1)
                assertTrue(second.isSelected && !first.isSelected)
                assertEquals(host.calendarDate(tomorrow, year = tomorrow.year != day.year), date.contentDescription)
                first.performClick()
                assertTrue(first.isSelected && !second.isSelected)
                assertEquals(host.calendarDate(day), date.contentDescription)
                dialog.dismiss()
                host.fragmentManager.executePendingTransactions()
                val spanning = CalendarEvent("overnight", "Trip", day, null, null, EventColor.GOLD,
                    "", endDate = tomorrow)
                val breakfast = spanning.copy(id = "tomorrow", title = "Breakfast", date = tomorrow)
                fun checkBadge(id: Int, count: Int) {
                    val button = host.findViewById<View>(id)
                    assertTrue(button.contentDescription.contains(
                        host.resources.getQuantityString(R.plurals.event_count, count, count)))
                }
                checkBadge(R.id.upcoming_events_button, 0)
                checkBadge(R.id.tomorrow_events_button, 0)
                screen.updateEvents(page, day, listOf(spanning, breakfast))
                checkBadge(R.id.upcoming_events_button, 1)
                checkBadge(R.id.tomorrow_events_button, 2)
                host.findViewById<View>(R.id.tomorrow_events_button).performClick()
                assertEquals(host.calendarDate(tomorrow, year = tomorrow.year != day.year),
                    sheet().dialog.findViewById<View>(R.id.agenda_date).contentDescription)
                sheet().dismiss()
                host.fragmentManager.executePendingTransactions()
                screen.updateEvents(page, day, emptyList())
                checkBadge(R.id.tomorrow_events_button, 0)
                for (mode in CalendarMode.entries) {
                    screen.display(page.copy(mode = mode), day, CalendarStyle.MIDNIGHT, listOf(event), WeekFields.ISO)
                    assertEquals(View.VISIBLE, bar.visibility)
                    assertTrue(bar.contentDescription.contains(event.title))
                }
                bar.performClick()
                host.fragmentManager.executePendingTransactions()
                val editor = host.fragmentManager.findFragmentByTag("event-editor") as EventEditorDialog
                assertEquals(event.id, editor.arguments.getString("eventId"))
                editor.dismiss()
                host.fragmentManager.executePendingTransactions()
                bar.descendants().single { it.contentDescription == host.getString(R.string.your_agenda) }.performClick()
                assertTrue(sheet().dialog.isShowing)
                sheet().dismiss()
                screen.updateEvents(page.copy(mode = CalendarMode.YEAR), day, emptyList())
                assertEquals(View.GONE, bar.visibility)
            }
        }
    }

    @Test fun pinnedBarEntersAndExpiresWithoutAnotherTapOrClockBroadcast() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var bar: NowBar
            scenario.onActivity { host ->
                bar = NowBar(host)
                host.findViewById<LinearLayout>(R.id.outer).addView(bar)
            }
            val event = CalendarEvent("soon", "Biology exam", LocalDate.now(), null, null, EventColor.GOLD, "")
            fun place(secondsAhead: Long) {
                scenario.onActivity {
                    val start = java.time.LocalDateTime.now().plusSeconds(secondsAhead)
                    bar.bind(listOf(event.copy(date = start.toLocalDate(), endDate = start.toLocalDate(),
                        start = start.toLocalTime())), CalendarStyle.MIDNIGHT)
                }
            }
            fun awaitVisibility(expected: Int) {
                val end = android.os.SystemClock.elapsedRealtime() + 6500
                var found = false
                do {
                    scenario.onActivity { found = bar.visibility == expected }
                    if (!found) android.os.SystemClock.sleep(30)
                } while (!found && android.os.SystemClock.elapsedRealtime() < end)
                assertTrue(found)
            }
            place(1202)
            awaitVisibility(View.GONE)
            awaitVisibility(View.VISIBLE)
            place(2)
            awaitVisibility(View.VISIBLE)
            awaitVisibility(View.GONE)
        }
    }

    @Test fun replacingTheNoticeKeepsOneMessageAndClearsCleanly() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                val root = host.findViewById<FrameLayout>(android.R.id.content)
                val notice = CalendarNotice(host)
                notice.show(root, 0, CalendarStyle.MIDNIGHT, "Event saved", true)
                notice.show(root, 0, CalendarStyle.MIDNIGHT, "Event saved", true)
                notice.show(root, 0, CalendarStyle.MIDNIGHT, "Couldn’t save", false)
                assertEquals(1, root.descendants().count { it is CalendarNotice })
                assertEquals("Couldn’t save", notice.contentDescription)
                notice.clear()
                assertNull(notice.parent)
            }
        }
    }

    @Test fun weeklySelectionHighlightsItsEventsAndYearTilesStaySimple() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                host.setContentView(R.layout.calendar)
                var destination: CalendarPage? = null
                val screen = CalendarScreen(host, { destination = it }, {}, {}, {}, {})
                val day = LocalDate.of(2026, 12, 31)
                val week = CalendarPage(day, CalendarMode.WEEK)
                val base = CalendarEvent("a", "A", day, null, null, EventColor.LEAF, "")
                val overnight = base.copy(id = "trip", title = "Overnight", start = java.time.LocalTime.of(22, 0),
                    end = java.time.LocalTime.of(2, 0), endDate = day.plusDays(1))
                val morning = base.copy(id = "b", title = "Breakfast", start = java.time.LocalTime.of(8, 0))
                val outside = base.copy(id = "other", title = "Next week", date = day.plusDays(4), endDate = day.plusDays(4))
                val events = listOf(outside, overnight, morning, base)
                val body = host.findViewById<LinearLayout>(R.id.calendar_content)
                fun labels(root: View) = root.descendants().filterIsInstance<android.widget.TextView>().map { it.text.toString() }
                screen.display(week, day, CalendarStyle.CITRUS, events, WeekFields.ISO)
                val agenda = body.findViewById<View>(R.id.agenda)
                val caption = agenda.findViewById<android.widget.TextView>(R.id.today_caption)
                val todayText = caption.text.toString()
                assertTrue(todayText.startsWith(host.getString(R.string.today)))
                val tomorrow = day.plusDays(1)
                val relevant = setOf("A", "Breakfast", "Overnight", "Next week")
                assertEquals(listOf("A", "Breakfast", "Overnight", "Overnight"), labels(agenda).filter { it in relevant })
                val cards = body.findViewById<android.view.ViewGroup>(R.id.week_list)
                fun heading(date: LocalDate) = cards.descendants().single {
                    it.isClickable && it.contentDescription?.startsWith(host.calendarDate(date, year = true)) == true
                }
                assertEquals(7, cards.childCount)
                val todayHeader = heading(day)
                val tomorrowHeader = heading(tomorrow)
                assertTrue(todayHeader.isSelected)
                assertNull(body.findViewById<View>(R.id.upcoming_events_button))
                assertTrue(body.descendants().none { it is MonthGrid })
                tomorrowHeader.performClick()
                screen.display(requireNotNull(destination), day, CalendarStyle.CITRUS, events, WeekFields.ISO)
                assertEquals(tomorrow, destination?.date)
                assertSame(agenda, body.findViewById(R.id.agenda))
                assertSame(tomorrowHeader, heading(tomorrow))
                assertFalse(todayHeader.isSelected)
                assertTrue(tomorrowHeader.isSelected)
                assertEquals(todayText, caption.text.toString())
                assertEquals(listOf("A", "Overnight"), labels(agenda).filter { it in relevant })
                val background = tomorrowHeader.background as android.graphics.drawable.ColorDrawable
                assertEquals(CalendarStyle.CITRUS.tileOne, background.color)
                assertNull(body.findViewById<View>(R.id.year_progress))
                assertFalse(host.getString(R.string.upcoming_event).uppercase() in labels(body))
                val year = week.copy(mode = CalendarMode.YEAR)
                screen.display(year, day, CalendarStyle.CITRUS, events, WeekFields.ISO)
                assertNotNull(body.findViewById<View>(R.id.year_progress))
                assertEquals(12, body.descendants().filterIsInstance<MonthPrint>().size)
                val months = body.descendants().filterIsInstance<YearMonthTile>()
                assertEquals(12, months.size)
                assertEquals(1, months.count { it.isSelected })
                for (width in listOf(156, 198, 268)) {
                    for (month in months) {
                        month.measure(View.MeasureSpec.makeMeasureSpec(host.dp(width), View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                        assertEquals(month.measuredWidth, month.measuredHeight)
                        assertTrue(month.getChildAt(2).measuredHeight > 0)
                    }
                }
                val monthName = day.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE,
                    host.resources.configuration.locales[0])
                val openMonth = host.getString(R.string.open_month, monthName)
                val tile = body.descendants().single { it.contentDescription == openMonth }
                tile.performClick()
                assertEquals(CalendarMode.MONTH, destination?.mode)
                assertEquals(year.month, destination?.month)
                screen.updateEvents(year, day, emptyList())
                assertSame(tile, body.descendants().single { it.contentDescription == openMonth })
                screen.display(requireNotNull(destination), day, CalendarStyle.CITRUS, events, WeekFields.ISO)
                assertNull(body.findViewById<View>(R.id.year_progress))
            }
        }
    }

    @Test fun agendaUsesTheAvailableSpaceInBothOrientations() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                host.setContentView(R.layout.calendar)
                val body = host.findViewById<LinearLayout>(R.id.calendar_content)
                val screen = CalendarScreen(host, {}, {}, {}, {}, {})
                val config = host.resources.configuration
                val day = LocalDate.now()
                fun bounds(view: View): android.graphics.Rect = android.graphics.Rect().also {
                    view.getDrawingRect(it)
                    body.offsetDescendantRectToMyCoords(view, it)
                }
                for (mode in listOf(CalendarMode.MONTH, CalendarMode.WEEK)) {
                    screen.display(CalendarPage(day.plusDays(1), mode), day, CalendarStyle.SORBET, emptyList(), WeekFields.ISO)
                    body.measure(View.MeasureSpec.makeMeasureSpec(host.dp(minOf(780, config.screenWidthDp)), View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                    body.layout(0, 0, body.measuredWidth, body.measuredHeight)
                    val weekly = mode == CalendarMode.WEEK
                    val grid = bounds(if (weekly) body.descendants().filterIsInstance<CalendarTabs>().single()
                        else body.descendants().filterIsInstance<MonthGrid>().single())
                    val agenda = bounds(body.findViewById(if (weekly) R.id.agenda else R.id.home_agenda))
                    val upcoming = body.findViewById<View>(if (weekly) R.id.find_time else R.id.upcoming_events_button)
                    if (config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
                        assertTrue(agenda.left >= grid.right)
                        assertTrue(grid.width() <= host.dp(config.smallestScreenWidthDp))
                        if (weekly) assertTrue(bounds(upcoming).right <= agenda.left)
                        else assertTrue(agenda.contains(bounds(upcoming)))
                    } else {
                        if (weekly) assertTrue(bounds(upcoming).top >= agenda.bottom)
                        else assertTrue(agenda.contains(bounds(upcoming)))
                        assertTrue(agenda.top >= grid.bottom)
                        assertTrue(bounds(upcoming).top >= grid.bottom)
                    }
                }
            }
        }
    }

    @Test fun undoRestoresThePersistedEventAndItsReminderState() {
        val date = LocalDate.now().plusWeeks(2)
        val event = CalendarEvent("undo-test", "Night train", date, java.time.LocalTime.of(23, 15),
            java.time.LocalTime.of(8, 40), EventColor.CORAL, "Coach 4", date.plusDays(1), 0xFF6298AD.toInt(), setOf(45))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            fun waitForNotice(message: Int) {
                val end = android.os.SystemClock.elapsedRealtime() + 10000
                while (android.os.SystemClock.elapsedRealtime() < end) {
                    var found = false
                    scenario.onActivity { host ->
                        found = host.findViewById<View>(android.R.id.content).descendants().filterIsInstance<CalendarNotice>()
                            .any { it.contentDescription == host.getString(message) }
                    }
                    if (found) return
                    android.os.SystemClock.sleep(40)
                }
                fail("Expected notice " + message)
            }
            scenario.onActivity { it.saveEvent(event) }
            waitForNotice(R.string.event_saved)
            scenario.onActivity { host ->
                host.openOrCreateDatabase("events.db", 0, null).use {
                    it.execSQL("UPDATE event_reminders SET notified=1 WHERE event_id=?", arrayOf(event.id))
                }
                host.deleteEvent(event.id)
            }
            waitForNotice(R.string.event_deleted)
            scenario.recreate()
            waitForNotice(R.string.event_deleted)
            scenario.onActivity { host ->
                val notice = host.findViewById<View>(android.R.id.content).descendants().filterIsInstance<CalendarNotice>().single()
                notice.descendants().filterIsInstance<Button>().single { it.text == host.getString(R.string.undo_delete) }.performClick()
            }
            waitForNotice(R.string.event_saved)
            scenario.onActivity { host ->
                assertEquals(event, EventStore.get(host.application).events.single { it.id == event.id })
                host.openOrCreateDatabase("events.db", 0, null).use { db ->
                    db.rawQuery("SELECT notified FROM event_reminders WHERE event_id=?", arrayOf(event.id)).use {
                        assertTrue(it.moveToFirst())
                        assertEquals(1, it.getInt(0))
                    }
                }
                host.deleteEvent(event.id)
            }
            waitForNotice(R.string.event_deleted)
        }
    }

    @Test fun emptyCalendarReplacesItsLoadingPlaceholder() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                val day = LocalDate.of(2026, 2, 1)
                host.setContentView(R.layout.calendar)
                val screen = CalendarScreen(host, {}, {}, {}, {}, {})
                val body = host.findViewById<LinearLayout>(R.id.calendar_content)
                screen.showLoading(CalendarStyle.CITRUS, CalendarMode.MONTH)
                assertTrue(screen.isLoading)
                assertEquals(1, body.childCount)
                screen.display(CalendarPage(day), day, CalendarStyle.CITRUS, emptyList(), WeekFields.ISO)
                assertFalse(screen.isLoading)
                assertEquals(35, body.descendants().filterIsInstance<MonthGrid>().single()
                    .descendants().count { it is Button })
            }
        }
    }

    @Test fun importPreviewFindsPersistedDuplicatesInLaterBatches() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.applicationContext as Application
        val token = UUID.randomUUID().toString()
        val day = LocalDate.now().plusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE)
        val file = File.createTempFile("calendar-import-", ".ics", app.cacheDir)
        val duplicate = "BEGIN:VEVENT\nUID:$token\nDTSTART;VALUE=DATE:$day\nSUMMARY:Z test entry\nEND:VEVENT"
        lateinit var store: EventStore
        instrumentation.runOnMainSync { store = EventStore.get(app) }

        fun writeCalendar(entries: String) = file.writeText("BEGIN:VCALENDAR\nVERSION:2.0\n$entries\nEND:VCALENDAR\n")
        fun awaitResult(step: String, action: () -> Unit): ImportState {
            val ready = CountDownLatch(1)
            lateinit var result: ImportState
            instrumentation.runOnMainSync {
                store.importChanged = {
                    val state = store.importState
                    if (state != ImportState.Reading && state != ImportState.Saving) {
                        result = state
                        ready.countDown()
                    }
                }
                action()
            }
            assertTrue("$step did not finish", ready.await(45, TimeUnit.SECONDS))
            return result
        }

        var importedId: String? = null
        try {
            writeCalendar(duplicate)
            val preview = awaitResult("Initial preview") { store.readImport(token, Uri.fromFile(file)) } as ImportState.Preview
            importedId = preview.events.single().id
            val saved = awaitResult("Import save") { store.commitImport(token) } as ImportState.Complete
            assertEquals(1, saved.added)

            val additional = (1..500).joinToString("\n") { number ->
                "BEGIN:VEVENT\nUID:$token-$number\nDTSTART;VALUE=DATE:$day\nSUMMARY:New $number\nEND:VEVENT"
            }
            writeCalendar("$additional\n$duplicate")
            val repeated = awaitResult("Multi-batch preview") {
                store.readImport("$token-repeat", Uri.fromFile(file))
            } as ImportState.Preview
            assertEquals(1, repeated.existing)
            assertEquals(500, repeated.events.size)
            assertFalse(repeated.events.any { it.id == importedId })
        } finally {
            instrumentation.runOnMainSync {
                store.importChanged = null
                store.releaseImport(token)
                store.releaseImport("$token-repeat")
                importedId?.let { store.write(it, null) }
            }
            file.delete()
        }
    }
}
