package com.peakcalendar.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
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
                assertEquals(host.getString(R.string.reminder_choice, ReminderPickerDialog.label(host, 90)), field.text.toString())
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
                val agenda = body.findViewById<View>(R.id.agenda)
                val rows = agenda.descendants().filter { it.contentDescription?.startsWith(title) == true }
                assertEquals(8, rows.size)
                assertTrue(agenda.height >= rows.sumOf { it.height })
                val upcoming = body.descendants().filterIsInstance<android.widget.TextView>()
                    .single { it.text == events.first().title && it !in agenda.descendants() }
                val card = upcoming.parent as LinearLayout
                val detail = card.getChildAt(card.childCount - 1)
                assertTrue(upcoming.lineCount > 2)
                assertTrue("Detail ends at ${detail.bottom}, card content ends at ${card.height - card.paddingBottom}",
                    detail.height > 0 && detail.bottom <= card.height - card.paddingBottom)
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
            assertEquals(listOf(first), buttons.filter { it.paint.isUnderlineText })
            assertEquals(style.muted, first.currentTextColor)
            assertTrue(first.contentDescription.contains(instrumentation.targetContext.resources
                .getQuantityString(R.plurals.event_count, 1, 1)))
            first.performClick()
            assertEquals(previous, picked)
            assertEquals(1, buttons.count { it.isSelected })
            val selected = buttons.single { it.isSelected }
            val size = instrumentation.targetContext.dp(48)
            val exact = View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY)
            selected.measure(exact, exact)
            selected.layout(0, 0, size, size)
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            selected.draw(Canvas(bitmap))
            assertEquals(style.highlight, bitmap.getPixel(size / 4, size / 3))
            first.measure(exact, exact)
            first.layout(0, 0, size, size)
            first.draw(Canvas(bitmap))
            val pixels = IntArray(size * size)
            bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
            assertFalse("The date face must be free of event dots", event.displayColor in pixels)
            val trip = event.copy(endDate = today)
            val meeting = event.copy(id = "meeting", date = today, endDate = today)
            month.update(CalendarPage(today), today, listOf(trip, meeting))
            assertEquals(buttons.take(4), buttons.filter { it.paint.isUnderlineText })
            assertTrue(selected.contentDescription.contains(instrumentation.targetContext.resources
                .getQuantityString(R.plurals.event_count, 2, 2)))
            month.update(CalendarPage(today), today, listOf(meeting))
            assertEquals(listOf(selected), buttons.filter { it.paint.isUnderlineText })
            month.update(CalendarPage(today), today, emptyList())
            assertFalse(buttons.any { it.paint.isUnderlineText })
            val week = MonthGrid(instrumentation.targetContext, CalendarPage(today, CalendarMode.WEEK), today,
                style, listOf(trip), WeekFields.ISO) { }
            val weekButtons = week.descendants().filterIsInstance<Button>()
            assertEquals(7, weekButtons.size)
            assertFalse(weekButtons.any { it.paint.isUnderlineText })
        }
    }

    @Test fun monthSelectionPreviewsTheSameEventsAsTheAgenda() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                host.setContentView(R.layout.calendar)
                val today = LocalDate.of(2026, 12, 10)
                val selected = today.plusDays(8)
                val trip = CalendarEvent("import-trip", "Field trip", selected.minusDays(1), java.time.LocalTime.of(15, 0),
                    java.time.LocalTime.of(10, 0), EventColor.LEAF, "", selected, 0xFF4177C4.toInt())
                val session = CalendarEvent("import-session", "Reading group", selected, java.time.LocalTime.NOON,
                    null, EventColor.CORAL, "")
                var events = listOf(session, trip)
                var page = CalendarPage(today)
                var addedOn: LocalDate? = null
                lateinit var screen: CalendarScreen
                fun draw(next: CalendarPage) {
                    page = next
                    screen.display(page, today, CalendarStyle.MIDNIGHT, events, WeekFields.ISO)
                }
                screen = CalendarScreen(host, ::draw, {}, { addedOn = page.date }, {}, {})
                draw(page)
                val body = host.findViewById<LinearLayout>(R.id.calendar_content)
                fun summary() = body.descendants().filterIsInstance<DayEventSummary>().single()
                fun dateButton(n: Int) = body.descendants().filterIsInstance<MonthGrid>().single().descendants()
                    .filterIsInstance<Button>().single { it.text == n.toString() }
                fun assertCount(count: Int) {
                    val label = host.resources.getQuantityString(R.plurals.event_count, count, count)
                    assertTrue(summary().contentDescription.contains(label))
                    val visible = summary().descendants().filterIsInstance<android.widget.TextView>()
                        .filter { it.isShown && it.text.contains(label) }
                    assertEquals("Only one layer may show the current count", 1, visible.size)
                }
                fun closeSummary(expected: LocalDate) {
                    summary().performClick()
                    val dialog = host.fragmentManager.findFragmentByTag(DayAgendaDialog.TAG) as DayAgendaDialog
                    val labels = dialog.dialog.window!!.decorView.descendants().filterIsInstance<android.widget.TextView>()
                    assertTrue(labels.any { it.text == host.calendarDate(expected) })
                    assertNull(addedOn)
                    dialog.dismiss()
                    host.fragmentManager.executePendingTransactions()
                }
                assertCount(0)
                closeSummary(today)
                val button = dateButton(18)
                button.performClick()
                assertSame(button, dateButton(18))
                assertCount(2)
                assertTrue(summary().contentDescription.contains(trip.title))
                val agenda = body.findViewById<View>(R.id.agenda)
                assertEquals(listOf(trip.title, session.title), agenda.descendants().filterIsInstance<android.widget.TextView>()
                    .map { it.text.toString() }.filter { it == trip.title || it == session.title })
                repeat(20) {
                    dateButton(17).performClick()
                    assertCount(1)
                    button.performClick()
                    assertCount(2)
                }
                closeSummary(selected)
                events = listOf(session)
                screen.updateEvents(page, today, events)
                assertCount(1)
                assertTrue(summary().contentDescription.contains(session.title))
                events = emptyList()
                screen.updateEvents(page, today, events)
                assertCount(0)
                assertFalse(summary().contentDescription.contains(session.title))
                draw(page.copy(mode = CalendarMode.WEEK))
                assertFalse(body.descendants().any { it is DayEventSummary })
            }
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
                val relevant = setOf(host.calendarDate(day), "A", "Breakfast", "Overnight", host.calendarDate(day.plusDays(1)), "Next week")
                assertEquals(listOf(host.calendarDate(day), "A", "Breakfast", "Overnight",
                    host.calendarDate(day.plusDays(1)), "Overnight"), labels(agenda).filter { it in relevant })
                val rows = agenda.descendants().filterIsInstance<AgendaEventRow>()
                assertEquals(3, rows.count { it.isSelected })
                val tomorrow = day.plusDays(1)
                body.descendants().filterIsInstance<MonthGrid>().single().descendants()
                    .filterIsInstance<Button>().single { it.text == "1" }.performClick()
                screen.updateEvents(requireNotNull(destination), day, events)
                assertEquals(tomorrow, destination?.date)
                assertEquals(rows, agenda.descendants().filterIsInstance<AgendaEventRow>())
                assertEquals(tomorrow, rows.single { it.isSelected }.day)
                val background = rows.single { it.isSelected }.background as android.graphics.drawable.RippleDrawable
                val fill = background.getDrawable(0) as android.graphics.drawable.GradientDrawable
                assertEquals(CalendarStyle.CITRUS.cover, fill.color!!.defaultColor)
                val progress = host.getString(R.string.year_progress, "2026")
                assertFalse(progress in labels(body))
                assertFalse(host.getString(R.string.upcoming_event).uppercase() in labels(body))
                val year = week.copy(mode = CalendarMode.YEAR)
                screen.display(year, day, CalendarStyle.CITRUS, events, WeekFields.ISO)
                assertTrue(progress in labels(body))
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
                assertFalse(progress in labels(body))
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
                    screen.display(CalendarPage(day, mode), day, CalendarStyle.SORBET, emptyList(), WeekFields.ISO)
                    body.measure(View.MeasureSpec.makeMeasureSpec(host.dp(minOf(780, config.screenWidthDp)), View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                    body.layout(0, 0, body.measuredWidth, body.measuredHeight)
                    val grid = bounds(body.descendants().filterIsInstance<MonthGrid>().single())
                    val agenda = bounds(body.findViewById(R.id.agenda))
                    val upcoming = body.descendants().filterIsInstance<android.widget.TextView>().firstOrNull {
                        it.text == host.getString(R.string.upcoming_event).uppercase()
                    }
                    assertEquals(mode == CalendarMode.MONTH, upcoming != null)
                    if (upcoming != null) {
                        val card = bounds(upcoming.parent as View)
                        assertTrue(card.bottom <= agenda.top)
                        if (config.fontScale <= 1f) assertTrue(card.height() <= host.dp(90))
                    }
                    if (config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
                        assertTrue(agenda.left >= grid.right)
                        assertTrue(grid.width() <= host.dp(config.smallestScreenWidthDp))
                        if (upcoming != null) assertTrue(agenda.top > bounds(upcoming).bottom)
                    } else {
                        assertTrue(agenda.top >= grid.bottom)
                        if (upcoming != null) assertTrue(bounds(upcoming).top >= grid.bottom)
                    }
                }
            }
        }
    }

    @Test fun undoRestoresThePersistedEventAndItsReminderState() {
        val date = LocalDate.now().plusWeeks(2)
        val event = CalendarEvent("undo-test", "Night train", date, java.time.LocalTime.of(23, 15),
            java.time.LocalTime.of(8, 40), EventColor.CORAL, "Coach 4", date.plusDays(1), 0xFF6298AD.toInt(), 45)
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
                    it.execSQL("UPDATE events SET notified=1 WHERE id=?", arrayOf(event.id))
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
                    db.rawQuery("SELECT notified FROM events WHERE id=?", arrayOf(event.id)).use {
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
