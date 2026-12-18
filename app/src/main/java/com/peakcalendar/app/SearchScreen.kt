package com.peakcalendar.app

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import org.json.JSONArray
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal data class JournalHit(val day: LocalDate, val text: String, val photo: Memory? = null, val entryId: String? = null)

private val fullDate = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
private val writtenDate = DateTimeFormatter.ofPattern("d MMMM yyyy")

internal fun matchesQuery(first: LocalDate, last: LocalDate, text: String, query: String): Boolean {
    if (query.isBlank() || text.contains(query, ignoreCase = true)) return true
    if (query.length == 10 && query[4] == '-') {
        val date = runCatching { LocalDate.parse(query) }.getOrNull()
        if (date != null && date in first..last) return true
    }
    fun matches(day: LocalDate) = day.toString().contains(query) ||
        day.format(fullDate).contains(query, true) ||
        day.format(writtenDate).contains(query, true)
    return matches(first) || (last != first && matches(last))
}

internal fun CalendarEvent.matches(query: String, day: LocalDate?, group: String?, starredOnly: Boolean) =
    (day == null || occursOn(day)) && (group == null || calendarId == group) && (!starredOnly || starred) &&
        matchesQuery(date, endDate, listOf(title, notes, prepNote, location).joinToString("\n"), query)

internal class SearchScreen(private val host: MainActivity, private val store: EventStore) {
    private val prefs = host.getSharedPreferences("search", 0)
    private var query = ""
    private var calendar: String? = null
    private var day: LocalDate? = null
    private var starred = false
    @Volatile private var generation = 0
    private var limit = 40
    private lateinit var style: CalendarStyle
    private lateinit var results: LinearLayout
    private lateinit var field: EditText
    private lateinit var filters: LinearLayout
    private lateinit var reset: Button
    private var ghost: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    fun pause() {
        generation++
        removeGhost()
        handler.removeCallbacks(pending)
        field.takeIf { it.hasFocus() }?.let {
            host.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                .hideSoftInputFromWindow(it.windowToken, 0)
        }
    }
    private val pending = Runnable { update() }

    fun save(out: Bundle) {
        out.putString("query", query)
        out.putString("filterCalendar", calendar)
        out.putString("filterDate", day?.toString())
        out.putBoolean("starred", starred)
    }

    fun restore(state: Bundle) {
        query = state.getString("query").orEmpty()
        calendar = state.getString("filterCalendar")
        day = state.getString("filterDate")?.let(LocalDate::parse)
        starred = state.getBoolean("starred")
    }

    private fun recents(): List<String> {
        val saved = JSONArray(prefs.getString("recent", "[]"))
        return (0 until saved.length()).map { saved.getString(it) }
    }

    private fun remember() {
        val term = query.trim()
        if (term.isNotEmpty()) prefs.edit().putString("recent",
            JSONArray((listOf(term) + recents()).distinct().take(6)).toString()).apply()
    }

    private fun removeGhost() {
        val old = ghost ?: return
        ghost = null
        old.animate().cancel()
        (field.parent as? LinearLayout)?.overlay?.remove(old)
        field.setHintTextColor(style.muted)
    }

    private fun clearQuery() {
        // Clear the editable immediately. Only an inert copy of the old text fades.
        if (host.motionAllowed() && field.isLaidOut) {
            val row = field.parent as LinearLayout
            val old = host.label(query, 16, style.ink).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setSingleLine()
                gravity = field.gravity
                includeFontPadding = field.includeFontPadding
                setPadding(field.paddingLeft, field.paddingTop, field.paddingRight, field.paddingBottom)
                measure(View.MeasureSpec.makeMeasureSpec(field.width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(field.height, View.MeasureSpec.EXACTLY))
                layout(field.left, field.top, field.right, field.bottom)
                scrollTo(field.scrollX, 0)
            }
            ghost = old
            row.overlay.add(old)
            field.setHintTextColor(android.graphics.Color.TRANSPARENT)
            old.animate().alpha(0f).setDuration(135).withEndAction { if (ghost === old) removeGhost() }.start()
        }
        field.text.clear()
        field.requestFocus()
        update()
    }

    fun show(palette: CalendarStyle) = with(host) {
        removeGhost()
        style = palette
        val scroll = findViewById<ScrollView>(R.id.journal_scroll)
        scroll.removeAllViews()
        val page = stack(16)
        page.setPadding(dp(16), dp(4), dp(16), dp(24))
        page.addBetaLabel(style)
        scroll.addView(page)
        val action = ImageButton(host).apply {
            id = R.id.search_action
            background = ripple(style, style.paper, style.controlRadius, style.edge)
            setColorFilter(style.ink)
            onCalendarClick {
                if (query.isNotEmpty()) clearQuery()
                else {
                    field.requestFocus()
                    getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                        .showSoftInput(field, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
                }
            }
        }
        fun updateAction() {
            val clear = query.isNotEmpty()
            action.contentDescription = getString(if (clear) R.string.search_clear else R.string.nav_search)
            action.setImageResource(if (clear) android.R.drawable.ic_menu_close_clear_cancel else R.drawable.search_lens)
            if (action.isLaidOut) action.popIn()
        }
        updateAction()
        field = peakInput(style, R.string.search_hint, query).apply {
            id = R.id.search_input
            contentDescription = getString(R.string.nav_search)
            setSelection(text.length)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { _, _, _ -> remember(); update(); false }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    val wasEmpty = query.isEmpty()
                    query = s.toString()
                    if (query.isNotEmpty()) removeGhost()
                    if (wasEmpty != query.isEmpty()) updateAction()
                    generation++
                    limit = 40
                    handler.removeCallbacks(pending)
                    handler.postDelayed(pending, 180)
                }
            })
        }
        page.addView(line().apply {
            grow(field)
            addView(Space(host), dp(6), dp(1))
            addView(action, dp(48), dp(48))
        })
        filters = line()
        page.below(filters)
        reset = peakButton(style, getString(R.string.reset_filters)) {
            calendar = null
            starred = false
            filterDay(null)
        }.apply {
            id = R.id.reset_filters
            background = ripple(style, android.graphics.Color.TRANSPARENT, style.controlRadius)
        }
        page.addView(reset)
        results = stack().apply {
            id = R.id.search_results
            accessibilityLiveRegion = android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        page.below(results)
        scroll.scrollTo(0, 0)
        update()
    }

    fun filterDay(value: LocalDate?) {
        day = value
        limit = 40
        update()
    }

    private fun drawFilters(): Unit = with(host) {
        filters.removeAllViews()
        val calendars = store.calendars.filter { it.visible }
        val names = listOf(getString(R.string.search_all)) + calendars.map { it.name }
        val index = calendars.indexOfFirst { it.id == calendar } + 1
        if (index == 0) calendar = null
        filters.grow(peakButton(style, names[index], index != 0) {
            choices(style, R.string.pick_calendar, names, index) {
                calendar = calendars.getOrNull(it - 1)?.id
                update()
            }
        })
        filters.grow(peakButton(style, day?.let { calendarDate(it, false) } ?: getString(R.string.search_dates), day != null) {
            if (day != null) filterDay(null)
            else EventDatePicker.new(LocalDate.now(), true, style, R.string.search_choose).show(fragmentManager, "search-date")
        }, 6)
        filters.grow(peakButton(style, getString(R.string.search_stars), starred) {
            starred = !starred
            update()
        }, 6)
    }

    fun update(): Unit = with(host) {
        handler.removeCallbacks(pending)
        val token = ++generation
        val key = query.trim()
        drawFilters()
        reset.visibility = if (day == null && calendar == null && !starred) View.GONE else View.VISIBLE
        if (key.isEmpty() && day == null && calendar == null && !starred) {
            results.removeAllViews()
            val history = recents()
            if (history.isEmpty()) {
                results.below(label(getString(R.string.search_prompt), 15, style.muted), 16)
                return@with
            }
            heading(R.string.search_recents)
            history.forEach { term -> results.below(peakButton(style, term) { field.setText(term) }) }
            results.below(peakButton(style, getString(R.string.search_recent_clear)) {
                prefs.edit().clear().apply()
                update()
            })
            return@with
        }
        val selected = day
        val group = calendar
        val onlyStars = starred
        val events = store.events
        var loading = false
        val placeholder = Runnable {
            if (generation == token && results.isAttachedToWindow) {
                loading = true
                results.removeAllViews()
                results.below(label(getString(R.string.loading_results), 15, style.muted))
                repeat(3) { results.below(View(host).apply {
                    background = shape(style.rule, style.controlRadius)
                    minimumHeight = dp(48)
                }) }
            }
        }
        handler.postDelayed(placeholder, 250)
        // Keep a single result set until both sources are ready. Superseded requests cannot paint.
        val current = { token == generation }
        val includeJournal = !onlyStars && group == null
        var rows: List<CalendarEvent>? = null
        var memories: List<JournalHit>? = if (includeJournal) null else emptyList()
        fun publish() {
            val items = rows ?: return
            val hits = memories ?: return
            handler.removeCallbacks(placeholder)
            if (!current() || isDestroyed || !results.isAttachedToWindow) return
            if (loading) results.revealText()
            results.removeAllViews()
            heading(R.string.search_events)
            var previous: LocalDate? = null
            val names = store.calendars.associate { it.id to it.name }
            for (item in items.take(limit)) {
                val date = selected ?: item.date
                if (previous != date) dateLabel(date)
                previous = date
                val name = names[item.calendarId].orEmpty()
                val time = item.start?.let { timeLabel(it) } ?: getString(R.string.all_day)
                result(eventTitle(item), listOf(time, name, item.location)
                    .filter { it.isNotBlank() }.joinToString(" · "), item.displayColor, starred = item.starred) {
                    if (current()) {
                        remember()
                        editEventOn(item.date, item)
                    }
                }
            }
            footer(items.size)
            if (!includeJournal) return
            heading(R.string.search_memories)
            previous = null
            for (hit in hits.take(limit)) {
                if (previous != hit.day) dateLabel(hit.day)
                previous = hit.day
                result(hit.text.ifEmpty { getString(if (hit.photo == null) R.string.nav_notes else R.string.photo_open) },
                    "", style.highlight, hit.photo) {
                    if (current()) {
                        remember()
                        openJournal(hit.day)
                        if (hit.photo != null) viewMemory(hit.day)
                        else journalStore.read(hit.day) { entries ->
                            if (!isDestroyed && !isFinishing) entries?.find { it.id == hit.entryId }?.let { editJournalEntry(it) }
                        }
                    }
                }
            }
            footer(hits.size)
        }
        store.find(events, key, selected, group, onlyStars, current) {
            rows = it
            publish()
        }
        if (includeJournal) journalStore.search(key, selected, current) {
            if (!current() || isDestroyed) return@search
            if (it == null) showError(R.string.journal_load_failed)
            memories = it.orEmpty()
            publish()
        }
    }

    private fun heading(id: Int) = results.below(host.label(host.getString(id), 20, style.ink, true), 20)
    private fun dateLabel(date: LocalDate) = results.below(host.label(host.calendarDate(date, year = true), 14, style.ink, true), 14)
    private fun footer(size: Int) {
        if (size == 0) results.below(host.label(host.getString(R.string.search_no), 15, style.muted))
        if (size > limit) results.below(host.peakButton(style, host.getString(R.string.search_more)) {
            limit += 40
            update()
        })
    }

    private fun result(title: CharSequence, detail: String, color: Int, photo: Memory? = null,
                       starred: Boolean = false, action: () -> Unit) = with(host) {
        results.below(line().apply {
            background = panel(style, if (starred) style.starSurface else style.surface, 16)
            setPadding(dp(14), dp(14), dp(16), dp(16))
            isFocusable = true
            minimumHeight = dp(56)
            val token = generation
            if (photo != null) addView(ImageView(host).apply {
                background = shape(style.paper, 10)
                clipToOutline = true
                journalStore.image(photo, true, { token == generation }) { setImageBitmap(it) }
            }, dp(48), dp(48))
            else addView(android.view.View(host).apply { background = shape(color, 7, style.edge) }, dp(14), dp(14))
            grow(stack().apply {
                addView(label(title, 17, style.ink, true).apply { maxLines = 3; ellipsize = android.text.TextUtils.TruncateAt.END })
                if (detail.isNotBlank()) addView(label(detail, 14, style.muted))
            }, 12)
            addView(label("›", 20, style.ink))
            onCalendarClick { action() }
        })
    }
}
