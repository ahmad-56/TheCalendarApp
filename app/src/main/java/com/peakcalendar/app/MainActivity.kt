package com.peakcalendar.app

import android.app.Activity
import android.app.DialogFragment
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Bundle
import android.view.View
import android.widget.ScrollView
import java.time.LocalDate
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.temporal.WeekFields

class MainActivity : Activity() {
    private lateinit var today: LocalDate
    private lateinit var page: CalendarPage
    private lateinit var style: CalendarStyle
    private var firstDay: DayOfWeek? = null
    private lateinit var screen: CalendarScreen
    private val preferences by lazy { getSharedPreferences("appearance", MODE_PRIVATE) }
    private val store by lazy { EventStore.get(application) }
    private val eventsChanged: () -> Unit = {
        if (screen.isLoading) {
            if (!store.loading) render()
        } else screen.updateEvents(page, today, store.events)
        val saved = store.takeSavedEvent()
        val error = store.takeError()
        if (error != null) screen.showNotice(getString(error))
        else if (saved) screen.showNotice(getString(R.string.event_saved), success = true)
    }

    private val dateChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshToday()
            screen.updateUpcoming(store.events)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.calendar)
        today = LocalDate.now()
        val savedMonth = savedInstanceState?.getString("month")
        page = if (savedMonth != null) {
            val mode = savedInstanceState.getString("mode")?.let(CalendarMode::valueOf)
                ?: if (savedInstanceState.getBoolean("yearView")) CalendarMode.YEAR else CalendarMode.MONTH
            val month = YearMonth.parse(savedMonth)
            val date = savedInstanceState.getString("date")?.let(LocalDate::parse)
                ?: if (month == YearMonth.from(today)) today else month.atDay(1)
            CalendarPage(date, mode, savedInstanceState.getBoolean("dayPicked"))
                .refreshToday(LocalDate.ofEpochDay(savedInstanceState.getLong("today")), today)
        } else CalendarPage.today(today)
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        style = CalendarStyle.entries.firstOrNull { it.name == preferences.getString("palette", null) }
            ?: if (night) CalendarStyle.MIDNIGHT else CalendarStyle.SORBET
        val savedFirstDay = preferences.getString("firstDay", null)
        firstDay = DayOfWeek.entries.find { it.name == savedFirstDay }
        screen = CalendarScreen(this, ::navigate, ::goToday, ::editEvent, ::applyPalette, ::openSettings)
        render()
    }

    private fun render() {
        if (store.loading) {
            screen.showLoading(style, page.mode)
            return
        }
        val regional = WeekFields.of(resources.configuration.locales[0])
        val rules = firstDay?.let { WeekFields.of(it, regional.minimalDaysInFirstWeek) } ?: regional
        screen.display(page, today, style, store.events, rules)
    }

    @Suppress("DEPRECATION")
    private fun openSettings() {
        if (fragmentManager.findFragmentByTag("settings") == null)
            CalendarSettingsDialog.new(style, firstDay).show(fragmentManager, "settings")
    }

    private fun applyPalette(palette: CalendarStyle) {
        style = palette
        preferences.edit().putString("palette", palette.name).apply()
        render()
    }

    internal fun applyFirstDay(start: DayOfWeek?) {
        firstDay = start
        preferences.edit().putString("firstDay", start?.name).apply()
        render()
    }

    private fun navigate(destination: CalendarPage) {
        if (destination == page) return
        if (destination.month != page.month || destination.mode != page.mode) {
            findViewById<ScrollView>(R.id.calendar_scroll).scrollTo(0, 0)
        }
        page = destination
        render()
    }

    private fun goToday() {
        refreshToday()
        findViewById<ScrollView>(R.id.calendar_scroll).scrollTo(0, 0)
        navigate(CalendarPage(today, if (page.mode == CalendarMode.WEEK) CalendarMode.WEEK else CalendarMode.MONTH))
    }

    @Suppress("DEPRECATION")
    private fun editEvent(event: CalendarEvent?) {
        if (fragmentManager.findFragmentByTag("event-editor") == null) {
            EventEditorDialog.new(page.date, event, style).show(fragmentManager, "event-editor")
        }
    }

    internal fun saveEvent(event: CalendarEvent) {
        if (page.date != event.date) navigate(page.copy(date = event.date, dayPicked = false))
        store.write(event.id, event)
    }

    internal fun deleteEvent(id: String) = store.write(id, null)

    internal fun viewImportedDate(date: LocalDate) {
        navigate(CalendarPage.today(today).pick(date, today))
        val scroll = findViewById<ScrollView>(R.id.calendar_scroll)
        val agenda = findViewById<View>(R.id.agenda) ?: return
        scroll.post {
            if (agenda.isAttachedToWindow) {
                val bounds = Rect()
                agenda.getDrawingRect(bounds)
                scroll.offsetDescendantRectToMyCoords(agenda, bounds)
                scroll.smoothScrollTo(0, bounds.top)
            }
        }
    }

    internal fun chooseCalendarFile() {
        val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            // Some document providers label .ics files as generic text or binary data.
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/calendar", "text/x-vcalendar",
                "application/ics", "application/icalendar", "application/zip", "application/x-zip-compressed",
                "application/octet-stream", "text/plain"))
        }
        try {
            startActivityForResult(picker, PICK_CALENDAR)
        } catch (_: ActivityNotFoundException) {
            screen.showNotice(getString(R.string.no_file_picker))
        }
    }

    @Deprecated("Platform activity result callback")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        super.onActivityResult(request, result, data)
        if (request != PICK_CALENDAR || result != RESULT_OK) return
        val uri = data?.data ?: return
        for (tag in listOf("settings", "import")) {
            (fragmentManager.findFragmentByTag(tag) as? DialogFragment)?.dismiss()
        }
        CalendarImportDialog.new(uri, style).show(fragmentManager, "import")
    }

    private fun refreshToday() {
        val date = LocalDate.now()
        if (date == today) return
        page = page.refreshToday(today, date)
        today = date
        render()
    }

    override fun onStart() {
        super.onStart()
        store.observe(eventsChanged)
        refreshToday()
        eventsChanged()
        registerReceiver(dateChanges, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
    }

    override fun onStop() {
        store.remove(eventsChanged)
        screen.clearNotice()
        unregisterReceiver(dateChanges)
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("month", page.month.toString())
        outState.putString("date", page.date.toString())
        outState.putBoolean("dayPicked", page.dayPicked)
        outState.putString("mode", page.mode.name)
        outState.putBoolean("yearView", page.yearView)
        outState.putLong("today", today.toEpochDay())
    }

    private companion object { const val PICK_CALENDAR = 501 }
}
