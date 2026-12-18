package com.peakcalendar.app

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DialogFragment
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import android.widget.ScrollView
import java.time.LocalDate
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.temporal.WeekFields

class MainActivity : Activity(), EventDatePicker.Listener {
    private lateinit var today: LocalDate
    private lateinit var page: CalendarPage
    private var agendaToOpen: LocalDate? = null
    private lateinit var style: CalendarStyle
    private var firstDay: DayOfWeek? = null
    private lateinit var screen: CalendarScreen
    private val journalScreen by lazy { JournalScreen(this, journalStore, ::chooseJournalDay, ::editJournalEntry) }
    private var searching = false
    private var yearOrigin: CalendarPage? = null
    private var yearOffset = 0
    private var searchOrigin: LocalDate? = null
    private lateinit var searchScreen: SearchScreen
    private var pickingPhoto: LocalDate? = null
    private var journalDay: LocalDate? = null
    private var unregisterPageBack: (() -> Unit)? = null
    internal val journalStore by lazy { JournalStore.get(application) }
    private val preferences by lazy { getSharedPreferences("appearance", MODE_PRIVATE) }
    private val store by lazy { EventStore.get(application) }
    private data class UndoOffer(val deleted: EventStore.DeletedEvent, val expires: Long)
    private var undoOffer: UndoOffer? = null

    private fun offerUndo(deleted: EventStore.DeletedEvent, deadline: Long? = null) {
        val expires = screen.showNotice(getString(R.string.event_deleted), event = true, deadline = deadline, undo = {
            undoOffer = null
            store.restore(deleted)
        })
        undoOffer = UndoOffer(deleted, expires)
    }

    private val eventsChanged: () -> Unit = {
        if (practice != null) {
            render()
        } else if (screen.isLoading) {
            if (!store.loading) render()
        } else screen.updateEvents(page, today, store.events)
        if (searching) searchScreen.update()
        val deleted = store.takeDeletedEvent()
        val saved = store.takeSavedEvent()
        val error = store.takeError()
        if (error != null) showError(error)
        else if (deleted != null) offerUndo(deleted)
        else if (saved) {
            undoOffer = null
            screen.showNotice(getString(R.string.event_saved), success = true, event = true)
        }
    }

    @Suppress("DEPRECATION")
    internal fun showError(message: Int) {
        undoOffer = null
        fun foreground(manager: android.app.FragmentManager): DialogFragment? {
            for (dialog in manager.fragments.filterIsInstance<DialogFragment>().asReversed()) {
                if (dialog.isAdded && dialog.dialog?.isShowing == true) {
                    return foreground(dialog.childFragmentManager) ?: dialog
                }
            }
            return null
        }
        val container = foreground(fragmentManager)?.dialog?.findViewById<android.widget.FrameLayout>(android.R.id.content)
        screen.showNotice(getString(message), container = container)
    }

    private val dateChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshToday()
            screen.updateUpcoming(practice?.events ?: store.events)
            screen.refreshPlannerTime()
            (fragmentManager.findFragmentByTag(PlannerSheet.TAG) as? PlannerSheet)?.refreshTime()
            (fragmentManager.findFragmentByTag(DayAgendaDialog.TAG) as? DayAgendaDialog)?.refreshDate()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        undoOffer = lastNonConfigurationInstance as? UndoOffer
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
        } else reminderPage(intent) ?: CalendarPage(today, preferences.defaultView())
        style = currentCalendarStyle()
        val savedFirstDay = preferences.getString("firstDay", null)
        firstDay = DayOfWeek.entries.find { it.name == savedFirstDay }
        screen = CalendarScreen(this, ::navigate, ::goToday, ::editEvent, ::applyPalette, ::openSettings, ::toggleJournal)
        searchScreen = SearchScreen(this, store)
        savedInstanceState?.getString("yearOrigin")?.let {
            yearOrigin = CalendarPage(LocalDate.parse(it), CalendarMode.YEAR, savedInstanceState.getBoolean("yearPicked"))
            yearOffset = savedInstanceState.getInt("yearOffset")
            registerBack()
        }
        render()
        if (savedInstanceState == null && intent.action == DailyAgenda.OPEN) agendaToOpen = page.date
        pickingPhoto = savedInstanceState?.getString("pickingPhoto")?.let(LocalDate::parse)
        savedInstanceState?.getString("journalDay")?.let {
            journalScreen.restoreNotes(savedInstanceState.getBoolean("notesOpen"))
            openJournal(LocalDate.parse(it))
        }
        if (savedInstanceState?.getBoolean("searching") == true) {
            searchScreen.restore(savedInstanceState)
            switchTab(2)
            searchOrigin = savedInstanceState.getString("searchOrigin")?.let(LocalDate::parse)
        }
        if (savedInstanceState == null && intent.action == Intent.ACTION_MAIN && needsSetup()) {
            startOnboarding(replay = false)
        }
    }

    @Suppress("DEPRECATION")
    private fun needsSetup(): Boolean {
        if (!preferences.contains("setupPending")) {
            val info = packageManager.getPackageInfo(packageName, 0)
            preferences.edit().putBoolean("setupPending", info.firstInstallTime == info.lastUpdateTime).apply()
        }
        return preferences.getBoolean("setupPending", false)
    }

    @Suppress("DEPRECATION")
    internal fun startOnboarding(replay: Boolean) {
        closeJournal()
        OnboardingPreviewDialog.new(replay, weekRules().firstDayOfWeek).show(fragmentManager, "onboarding")
    }

    private data class Practice(val day: LocalDate, val first: DayOfWeek, val events: List<CalendarEvent>)
    private var practice: Practice? = null

    internal fun practiceCalendar(day: LocalDate, first: DayOfWeek, events: List<CalendarEvent>): android.view.View? {
        if (practice == null) findViewById<ScrollView>(R.id.calendar_scroll).scrollTo(0, 0)
        practice = Practice(day, first, events)
        render()
        return screen.dateView(day.plusDays(1))
    }

    internal fun onboardingPaper() = screen.paper()

    internal fun endPractice() {
        if (practice == null) return
        practice = null
        screen.resetPeriod()
        render()
        findViewById<ScrollView>(R.id.calendar_scroll).scrollTo(0, 0)
    }

    internal fun completeSetup(imported: LocalDate?) {
        preferences.edit().putBoolean("setupPending", false).apply()
        if (imported != null && store.calendars.any { it.id == PERSONAL && it.visible }) {
            viewImportedDate(imported)
        } else navigate(CalendarPage.today(today))
    }

    private fun reminderPage(intent: Intent): CalendarPage? {
        if (intent.action == DateWidget.OPEN_TODAY) return CalendarPage.today(today)
        if (intent.action == DailyAgenda.OPEN && intent.getBooleanExtra("tomorrow", false))
            return CalendarPage(today.plusDays(1), dayPicked = true)
        if (intent.action !in listOf(EventReminders.OPEN_DAY, DailyAgenda.OPEN) || !intent.hasExtra("day")) return null
        val day = runCatching { LocalDate.ofEpochDay(intent.getLongExtra("day", 0)) }.getOrNull() ?: return null
        return if (day.year in 1..9999) CalendarPage.today(today).pick(day, today) else null
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        refreshToday()
        reminderPage(intent)?.let {
            (fragmentManager.findFragmentByTag("onboarding") as? DialogFragment)?.dismiss()
            endPractice()
            closeJournal()
            navigate(it)
            if (intent.action == DailyAgenda.OPEN) agendaToOpen = it.date
        }
    }

    override fun onPostResume() {
        super.onPostResume()
        val day = agendaToOpen ?: return
        agendaToOpen = null
        (fragmentManager.findFragmentByTag(DayAgendaDialog.TAG) as? DialogFragment)?.dismiss()
        fragmentManager.executePendingTransactions()
        DayAgendaDialog.open(this, day, style)
    }

    private fun toggleJournal() = switchTab(1)

    internal fun switchTab(index: Int) {
        if (index == 0) return closeJournal()
        if (index == 1) return openJournal(searchOrigin ?: page.date)
        if (searching) return
        registerBack()
        searchOrigin = journalDay
        if (journalDay != null) journalScreen.pause()
        journalDay = null
        searching = true
        screen.selectTab(2)
        searchScreen.show(style)
    }

    internal fun openKeyDate(event: CalendarEvent) {
        if (page.yearView) {
            yearOrigin = page
            yearOffset = findViewById<ScrollView>(R.id.calendar_scroll).scrollY
            registerBack()
        }
        navigate(CalendarPage.today(today).pick(event.date, today))
        editEventOn(event.date, event)
    }

    internal fun returnFromPage() {
        val year = yearOrigin
        if (!searching && journalDay == null && year != null) {
            navigate(year)
            val scroll = findViewById<ScrollView>(R.id.calendar_scroll)
            val offset = yearOffset
            scroll.post { if (page == year) scroll.scrollTo(0, offset) }
            return
        }
        val origin = searchOrigin
        if (searching && origin != null) openJournal(origin) else closeJournal()
    }

    private fun registerBack() {
        if (unregisterPageBack == null && Build.VERSION.SDK_INT >= 33) {
            val dispatcher = onBackInvokedDispatcher
            val callback = OnBackInvokedCallback { returnFromPage() }
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
            unregisterPageBack = { dispatcher.unregisterOnBackInvokedCallback(callback) }
        }
    }

    private var previewDay: LocalDate? = null

    internal fun prepareJournalSwipe() {
        previewDay = page.date
        journalScreen.show(page.date, style)
    }

    internal fun cancelJournalSwipe() {
        if (previewDay != null) journalScreen.pause()
        previewDay = null
    }

    internal fun openJournal(day: LocalDate) {
        registerBack()
        if (searching) searchScreen.pause()
        searching = false
        searchOrigin = null
        journalDay = day
        if (previewDay != day) journalScreen.show(day, style)
        previewDay = null
        screen.selectTab(1)
    }

    private fun closeJournal() {
        if (journalDay == null && !searching) return
        if (searching) searchScreen.pause()
        searching = false
        searchOrigin = null
        if (journalDay != null) journalScreen.pause()
        journalDay = null
        updateBackHandler()
        screen.selectTab(0)
    }

    private fun updateBackHandler() {
        if (yearOrigin == null && !searching && journalDay == null) {
            unregisterPageBack?.invoke()
            unregisterPageBack = null
        }
    }

    // The window callback handles Android 13 and later.
    @SuppressLint("GestureBackNavigation")
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        if (Build.VERSION.SDK_INT < 33 && (journalDay != null || searching || yearOrigin != null)) returnFromPage() else super.onBackPressed()
    }

    @Suppress("DEPRECATION")
    private fun chooseJournalDay() {
        val day = journalDay ?: return
        if (fragmentManager.findFragmentByTag("journal-date") == null) {
            EventDatePicker.new(day, true, style, R.string.journal_choose_date).show(fragmentManager, "journal-date")
        }
    }

    override fun pickedDate(first: Boolean, day: LocalDate) {
        if (searching) searchScreen.filterDay(day) else if (journalDay != null && journalDay != day) openJournal(day)
    }

    @Suppress("DEPRECATION")
    internal fun editJournalEntry(entry: JournalEntry?) {
        val day = journalDay ?: return
        if (fragmentManager.findFragmentByTag("journal-editor") == null) {
            JournalEditorDialog.new(day, entry, style).show(fragmentManager, "journal-editor")
        }
    }

    internal fun journalChanged(day: LocalDate, message: Int) {
        if (journalDay != day) return
        journalScreen.noteChanged()
        screen.showNotice(getString(message), success = true)
    }

    private fun render() {
        practice?.let {
            val tomorrow = it.day.plusDays(1)
            val focus = if (tomorrow.month != it.day.month) tomorrow else it.day
            screen.display(CalendarPage(focus), it.day, style, it.events, WeekFields.of(it.first, 1))
            return
        }
        if (store.loading) {
            screen.showLoading(style, page.mode)
            return
        }
        screen.display(page, today, style, store.events, weekRules())
    }

    private fun weekRules(): WeekFields {
        val regional = WeekFields.of(resources.configuration.locales[0])
        return firstDay?.let { WeekFields.of(it, regional.minimalDaysInFirstWeek) } ?: regional
    }

    @Suppress("DEPRECATION")
    private fun openSettings() {
        if (fragmentManager.findFragmentByTag("settings") == null)
            CalendarSettingsDialog.new(style, firstDay).show(fragmentManager, "settings")
    }

    private fun applyPalette(palette: CalendarStyle) {
        style = palette
        preferences.edit().putString("palette", palette.name).apply()
        DateWidget.refresh(this)
        DailyAgendaWidget.refresh(this)
        render()
        journalDay?.let { journalScreen.show(it, style) }
        if (searching) searchScreen.show(style)
    }

    internal fun applyFirstDay(start: DayOfWeek?) {
        firstDay = start
        preferences.edit().putString("firstDay", start?.name).apply()
        refreshPreferences()
    }

    internal fun refreshPreferences() {
        screen.resetPeriod()
        render()
        journalDay?.let { journalScreen.show(it, style) }
    }

    private fun navigate(destination: CalendarPage) {
        if (destination == page) return
        if (destination.mode != CalendarMode.MONTH && yearOrigin != null) {
            yearOrigin = null
            updateBackHandler()
        }
        val periodChanged = when (page.mode) {
            CalendarMode.WEEK -> weekRules().let { it.startOfWeek(destination.date) != it.startOfWeek(page.date) }
            CalendarMode.MONTH -> destination.month != page.month
            CalendarMode.YEAR -> destination.date.year != page.date.year
        }
        if (periodChanged || destination.mode != page.mode) {
            findViewById<ScrollView>(R.id.calendar_scroll).scrollTo(0, 0)
        }
        page = destination
        render()
    }

    private fun goToday() {
        refreshToday()
        findViewById<ScrollView>(R.id.calendar_scroll).scrollTo(0, 0)
        navigate(CalendarPage(today, page.mode))
        when (page.mode) {
            CalendarMode.WEEK -> screen.openAgenda()
            CalendarMode.YEAR -> screen.focusCurrentMonth()
            CalendarMode.MONTH -> Unit
        }
    }

    @Suppress("DEPRECATION")
    private fun editEvent(event: CalendarEvent?) {
        editEventOn(event?.date ?: page.date, event)
    }

    @Suppress("DEPRECATION")
    internal fun showEvent(event: CalendarEvent) {
        if (!fragmentManager.isStateSaved && fragmentManager.findFragmentByTag(EventDetailsSheet.TAG) == null) {
            fragmentManager.beginTransaction().add(EventDetailsSheet.new(event.id), EventDetailsSheet.TAG).commitNow()
        }
    }

    @Suppress("DEPRECATION")
    internal fun editEventOn(day: LocalDate, event: CalendarEvent?) {
        if (!fragmentManager.isStateSaved && fragmentManager.findFragmentByTag("event-editor") == null) {
            fragmentManager.beginTransaction()
                .add(EventEditorDialog.new(day, event, style), "event-editor").commitNow()
        }
    }

    internal fun saveEvent(event: CalendarEvent, template: Boolean = false) {
        if (page.date != event.date) navigate(page.copy(date = event.date, dayPicked = false))
        store.write(event.id, event, template = template)
    }

    internal fun saveTestEvent(event: CalendarEvent) {
        if (!BuildConfig.DEBUG) return
        closeJournal()
        navigate(CalendarPage(event.date))
        findViewById<ScrollView>(R.id.calendar_scroll).scrollTo(0, 0)
        saveEvent(event)
    }

    internal fun deleteEvent(id: String) = store.write(id, null)

    internal fun viewImportedDate(date: LocalDate) {
        navigate(CalendarPage.today(today).pick(date, today))
        screen.openAgenda()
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
            showError(R.string.no_file_picker)
        }
    }

    internal fun pickPhoto(day: LocalDate) {
        if (!day.canAddJournalPhoto()) return showError(R.string.photo_future)
        AccessDialog.ask(fragmentManager, style, day)
    }

    internal fun openPhotoPicker(day: LocalDate) {
        if (!day.canAddJournalPhoto()) return showError(R.string.photo_future)
        pickingPhoto = day
        val documents = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*")
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                try {
                    startActivityForResult(Intent(android.provider.MediaStore.ACTION_PICK_IMAGES).setType("image/*"), PICK_PHOTO)
                    return
                } catch (_: ActivityNotFoundException) { /* Use the document picker below. */ }
            }
            startActivityForResult(documents, PICK_PHOTO)
        } catch (_: ActivityNotFoundException) { pickingPhoto = null; showError(R.string.no_file_picker) }
    }

    internal fun updatePhoto(day: LocalDate, uri: android.net.Uri?, caption: String?) {
        if (uri != null && !day.canAddJournalPhoto()) return showError(R.string.photo_future)
        journalStore.changePhoto(day, uri, caption) { success ->
            if (!isDestroyed && !isFinishing) {
                if (!success) showError(R.string.photo_fail)
                else {
                    journalScreen.invalidatePhotos()
                    if (journalDay == day || fragmentManager.findFragmentByTag("photo") != null) openJournal(day)
                    (fragmentManager.findFragmentByTag("photo") as? MemoryViewer)?.reload()
                    val message = when {
                        uri != null -> R.string.photo_saved
                        caption != null -> R.string.caption_saved
                        else -> R.string.photo_removed
                    }
                    val viewer = (fragmentManager.findFragmentByTag("photo") as? MemoryViewer)?.dialog
                    val container = if (message != R.string.photo_removed) viewer?.findViewById<android.widget.FrameLayout>(android.R.id.content) else null
                    screen.showNotice(getString(message), true, container = container)
                }
            }
        }
    }

    internal fun refreshSearch() { if (searching) searchScreen.update() }

    internal fun backupEvents() {
        try {
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/calendar").putExtra(Intent.EXTRA_TITLE, "Peak-${LocalDate.now()}.ics"), EXPORT_EVENTS)
        } catch (_: ActivityNotFoundException) { showError(R.string.no_file_picker) }
    }

    internal fun backupPhotos(restore: Boolean) {
        journalStore.memories { items ->
            if (isDestroyed || isFinishing) return@memories
            if (!restore && items.isNullOrEmpty()) return@memories showError(R.string.archive_none)
            val picker = Intent(if (restore) Intent.ACTION_OPEN_DOCUMENT else Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip")
            if (!restore) picker.putExtra(Intent.EXTRA_TITLE, "Peak-photos-${LocalDate.now()}.zip")
            try { startActivityForResult(picker, if (restore) RESTORE_PHOTOS else EXPORT_PHOTOS) }
            catch (_: ActivityNotFoundException) { showError(R.string.no_file_picker) }
        }
    }

    private fun previewRestore(uri: android.net.Uri) {
        journalStore.preview(uri) { preview ->
            if (preview == null) {
                if (!isDestroyed) showError(R.string.archive_error)
            } else if (isDestroyed || isFinishing) journalStore.restore(preview, null) {}
            else {
                val content = stack(8)
                val popup = calendarPopup(this, style, getString(R.string.archive_import), content)
                var handled = false
                fun accept(replace: Boolean) {
                    handled = true
                    popup.dismiss()
                    journalStore.restore(preview, replace) { count ->
                        if (isDestroyed) return@restore
                        if (count == null) showError(R.string.archive_error)
                        else {
                            journalScreen.invalidatePhotos()
                            journalDay?.let { openJournal(it) }
                            screen.showNotice(getString(R.string.archive_done, count), true)
                        }
                    }
                }
                content.addView(label(getString(R.string.archive_question, preview.photos.size, preview.conflicts.size), 16, style.ink, true))
                if (preview.futureCount > 0) content.below(label(
                    getString(R.string.archive_future, preview.futureCount), 15, style.muted))
                if (preview.conflicts.isNotEmpty()) {
                    content.below(label(preview.conflicts.take(25).joinToString(", ") +
                        if (preview.conflicts.size > 25) " …" else "", 14, style.ink))
                    content.below(peakButton(style, getString(R.string.archive_replace)) { accept(true) })
                }
                if (preview.photos.isNotEmpty()) content.below(peakButton(style, getString(if (preview.conflicts.isEmpty()) R.string.archive_import else R.string.archive_keep), true) { accept(false) })
                popup.setOnDismissListener { if (!handled) journalStore.restore(preview, null) {} }
                popup.show()
            }
        }
    }

    @Deprecated("Platform activity result callback")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        super.onActivityResult(request, result, data)
        if (result != RESULT_OK || data?.data == null) {
            if (request == PICK_PHOTO) pickingPhoto = null
            return
        }
        val uri = data.data ?: return
        val write = when (request) {
            EXPORT_EVENTS, EXPORT_PHOTOS -> true
            PICK_CALENDAR, PICK_PHOTO, RESTORE_PHOTOS -> false
            else -> return
        }
        if (!canUsePickerResult(uri, write)) {
            if (request == PICK_PHOTO) pickingPhoto = null
            return showError(R.string.picker_access_error)
        }
        if (request == EXPORT_EVENTS) {
            (fragmentManager.findFragmentByTag("settings") as? DialogFragment)?.dismiss()
            store.export(uri) { ok ->
                if (!isDestroyed) {
                    if (ok) screen.showNotice(getString(R.string.ics_success), true) else showError(R.string.ics_failure)
                }
            }
            return
        }
        if (request == PICK_PHOTO) {
            pickingPhoto?.let { updatePhoto(it, uri, null) }
            pickingPhoto = null
            return
        }
        if (request == EXPORT_PHOTOS || request == RESTORE_PHOTOS) {
            (fragmentManager.findFragmentByTag("settings") as? DialogFragment)?.dismiss()
            screen.showNotice(getString(R.string.archive_busy), busy = true)
            if (request == EXPORT_PHOTOS) journalStore.export(uri) { ok ->
                if (!isDestroyed) {
                    if (ok) screen.showNotice(getString(R.string.archive_ok), true)
                    else showError(R.string.archive_error)
                }
            } else previewRestore(uri)
            return
        }
        if (request != PICK_CALENDAR) return
        val onboarding = fragmentManager.findFragmentByTag("onboarding") as? OnboardingPreviewDialog
        if (onboarding != null) {
            onboarding.review(uri)
            return
        }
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
        journalDay?.let { journalScreen.show(it, style) }
    }

    override fun onStart() {
        super.onStart()
        val pending = undoOffer
        undoOffer = null
        if (pending != null && pending.expires > android.os.SystemClock.elapsedRealtime()) {
            offerUndo(pending.deleted, pending.expires)
        }
        store.observe(eventsChanged)
        refreshToday()
        eventsChanged()
        screen.refreshPlannerTime()
        registerReceiver(dateChanges, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
    }

    override fun onStop() {
        store.remove(eventsChanged)
        screen.pauseUpcoming()
        screen.clearNotice()
        unregisterReceiver(dateChanges)
        super.onStop()
    }

    override fun onRetainNonConfigurationInstance(): Any? = undoOffer

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        yearOrigin?.let {
            outState.putString("yearOrigin", it.date.toString())
            outState.putBoolean("yearPicked", it.dayPicked)
            outState.putInt("yearOffset", yearOffset)
        }
        outState.putString("month", page.month.toString())
        outState.putString("date", page.date.toString())
        outState.putBoolean("dayPicked", page.dayPicked)
        outState.putString("mode", page.mode.name)
        outState.putBoolean("yearView", page.yearView)
        outState.putLong("today", today.toEpochDay())
        outState.putBoolean("searching", searching)
        outState.putString("searchOrigin", searchOrigin?.toString())
        outState.putString("pickingPhoto", pickingPhoto?.toString())
        if (searching) searchScreen.save(outState)
        outState.putString("journalDay", journalDay?.toString())
        if (journalDay != null) outState.putBoolean("notesOpen", journalScreen.notesOpen)
    }

    private companion object {
        const val PICK_CALENDAR = 501
        const val PICK_PHOTO = 502
        const val EXPORT_PHOTOS = 503
        const val RESTORE_PHOTOS = 504
        const val EXPORT_EVENTS = 505
    }
}

// Picker results cross an app boundary. Only use a provider URI granted for this operation.
internal fun Context.canUsePickerResult(uri: android.net.Uri, write: Boolean): Boolean {
    if (uri.scheme != android.content.ContentResolver.SCHEME_CONTENT || uri.authority.isNullOrBlank()) return false
    val mode = if (write) Intent.FLAG_GRANT_WRITE_URI_PERMISSION else Intent.FLAG_GRANT_READ_URI_PERMISSION
    return try {
        checkUriPermission(uri, android.os.Process.myPid(), android.os.Process.myUid(), mode) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    } catch (_: SecurityException) {
        false
    }
}
