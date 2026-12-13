package com.peakcalendar.app

import android.content.Context
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import java.time.LocalDate

internal class JournalScreen(
    private val host: MainActivity,
    private val store: JournalStore,
    private val chooseDay: () -> Unit,
    private val edit: (JournalEntry?) -> Unit
) {
    private val scroll = host.findViewById<ScrollView>(R.id.journal_scroll)
    private lateinit var entries: LinearLayout
    private lateinit var style: CalendarStyle
    private lateinit var day: LocalDate
    private var request = 0

    private lateinit var page: LinearLayout
    private lateinit var heading: android.widget.TextView
    private lateinit var weeks: LinearLayout
    private lateinit var weekdays: LinearLayout
    private lateinit var details: LinearLayout
    private lateinit var noteDate: LinearLayout
    private var notesOpen = false
    private val numbers = java.text.NumberFormat.getIntegerInstance(host.resources.configuration.locales[0])
    private var preferredDay = 1
    private var paging = false
    @Volatile private var photoRequest = 0
    private val tiles = mutableListOf<PhotoTile>()
    private val months = android.util.LruCache<java.time.YearMonth, Map<LocalDate, Memory>>(5)
    private var pendingTap: LocalDate? = null

    fun pause() {
        photoRequest++
        pendingTap = null
        request++
    }

    fun invalidatePhotos() {
        months.evictAll()
        pause()
    }

    fun show(date: LocalDate, palette: CalendarStyle) {
        val newPage = !::page.isInitialized || style != palette
        val changed = !::day.isInitialized || date != day
        if (!paging) preferredDay = date.dayOfMonth
        day = date
        style = palette
        if (newPage) buildPage()
        val attaching = page.parent !== scroll
        if (attaching) {
            scroll.removeAllViews()
            scroll.addView(page, MATCH_PARENT, WRAP_CONTENT)
        }
        noteDate.removeAllViews()
        noteDate.addView(dateCard())
        bindMonth()
        if (changed || attaching) scroll.scrollTo(0, 0)
        reload()
    }

    private fun step(delta: Long) {
        val month = java.time.YearMonth.from(day).plusMonths(delta)
        if (month.year !in 1..9999) return
        paging = true
        try { host.openJournal(month.atDay(minOf(preferredDay, month.lengthOfMonth()))) }
        finally { paging = false }
    }

    private fun buildPage() = with(host) {
        page = column()
        page.setPadding(dp(16), dp(4), dp(16), dp(24))
        heading = label("", 24, style.ink, true).apply {
            minimumHeight = dp(48)
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            onCalendarClick { chooseDay() }
        }
        page.addView(line().apply {
            grow(heading)
            for (delta in listOf(-1L, 1L)) {
                if (delta > 0) addView(android.widget.Space(host), dp(6), dp(1))
                val title = if (delta < 0) R.string.month_before else R.string.month_after
                addView(arrowButton(style, title, delta > 0) { step(delta) }.apply {
                    id = if (delta < 0) R.id.photo_grid_previous else R.id.photo_grid_next
                }, dp(48), dp(48))
            }
        })
        weekdays = line()
        page.below(weekdays, 14)
        // Allocate once. A delayed database callback can only supply content, never add rows.
        tiles.clear()
        weeks = column().apply { id = R.id.photo_grid }
        repeat(6) {
            val row = line()
            repeat(7) { column ->
                val tile = PhotoTile()
                tiles.add(tile)
                row.addView(tile, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply {
                    if (column > 0) marginStart = dp(4)
                })
            }
            weeks.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = dp(4) })
        }
        page.addView(weeks, MATCH_PARENT, dp(312))
        details = column().apply { minimumHeight = dp(48) }
        page.below(details, 18)
        val notes = column().apply {
            noteDate = column()
            append(noteDate, 12)
            append(journalAction(style, R.string.journal_new, primary = true) { edit(null) }.apply {
                id = R.id.journal_new
            }, 14)
            entries = column().apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
            append(entries, 12)
            visibility = if (notesOpen) View.VISIBLE else View.GONE
        }
        lateinit var toggle: Button
        fun syncNotes() {
            toggle.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0,
                if (notesOpen) R.drawable.section_down else R.drawable.month_next, 0)
            toggle.compoundDrawableTintList = android.content.res.ColorStateList.valueOf(style.ink)
            toggle.contentDescription = getString(R.string.nav_notes) + ", " +
                getString(if (notesOpen) R.string.section_expanded else R.string.section_collapsed)
            toggle.isSelected = notesOpen
            notes.visibility = if (notesOpen) View.VISIBLE else View.GONE
        }
        toggle = peakButton(style, getString(R.string.nav_notes)) {
            notesOpen = !notesOpen
            syncNotes()
            if (notesOpen) notes.post { scroll.smoothScrollTo(0, toggle.top - dp(8)) }
        }.apply { background = ripple(style, style.tileOne, style.controlRadius, style.edge) }
        syncNotes()
        page.below(toggle, 18)
        page.addView(notes)
    }

    private fun bindMonth(): Unit = with(host) {
        val token = ++photoRequest
        pendingTap = null
        val month = java.time.YearMonth.from(day)
        val locale = resources.configuration.locales[0]
        heading.text = day.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", locale))
        val first = getSharedPreferences("appearance", 0).getString("firstDay", null)
            ?.let(java.time.DayOfWeek::valueOf) ?: java.time.temporal.WeekFields.of(locale).firstDayOfWeek
        val offset = Math.floorMod(month.atDay(1).dayOfWeek.value - first.value, 7)
        weekdays.removeAllViews()
        repeat(7) { column ->
            val weekday = first.plus(column.toLong())
            weekdays.grow(label(weekday.getDisplayName(java.time.format.TextStyle.NARROW, locale),
                13, style.muted, true).apply {
                gravity = Gravity.CENTER
                contentDescription = weekday.getDisplayName(java.time.format.TextStyle.FULL, locale)
            })
        }
        val count = month.lengthOfMonth()
        weeks.getChildAt(5).visibility = if (offset + count > 35) View.VISIBLE else View.GONE
        val cached = months.get(month)
        tiles.forEachIndexed { i, tile ->
            val n = i + 1 - offset
            val date = if (n in 1..count) month.atDay(n) else null
            tile.bind(date, date?.let { cached?.get(it) }, token)
        }
        showDetail(cached?.get(day), token, loading = cached == null)
        if (cached != null) return@with
        store.month(month) { items ->
            if (token != photoRequest || isDestroyed) return@month
            if (items == null) {
                pendingTap = null
                details.removeAllViews()
                details.addView(peakButton(style, getString(R.string.journal_retry)) { bindMonth() })
                showError(R.string.journal_load_failed)
                return@month
            }
            months.put(month, items)
            items.forEach { (date, photo) -> tiles[offset + date.dayOfMonth - 1].bind(date, photo, token) }
            showDetail(items[day], token, loading = false)
            pendingTap?.let { choose(it) }
        }
    }

    private fun choose(date: LocalDate) {
        val photos = months.get(java.time.YearMonth.from(date))
        if (photos == null) {
            pendingTap = date
            return
        }
        if (date != day) host.openJournal(date)
        if (date in photos) host.viewMemory(date) else host.pickPhoto(date)
    }

    private inner class PhotoTile : android.widget.FrameLayout(host) {
        private val thumbnail = ImageView(host).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        private val number = host.label("", 14, style.ink)
        private var date: LocalDate? = null
        private var key: String? = null

        init {
            clipToOutline = true
            isFocusable = true
            background = host.shape(style.surface, 10)
            addView(thumbnail, MATCH_PARENT, MATCH_PARENT)
            addView(number, LayoutParams(-2, -2, Gravity.CENTER))
            number.setPadding(host.dp(4), host.dp(1), host.dp(4), host.dp(1))
            onCalendarClick { date?.let { choose(it) } }
        }

        fun bind(value: LocalDate?, item: Memory?, token: Int) {
            date = value
            visibility = if (value == null) INVISIBLE else VISIBLE
            if (key != item?.key) thumbnail.setImageDrawable(null)
            key = item?.key
            if (value == null) return
            isSelected = value == day
            foreground = if (isSelected) host.shape(0, 10, style.highlight) else null
            number.text = numbers.format(value.dayOfMonth)
            number.setTextColor(if (item == null) style.ink else android.graphics.Color.WHITE)
            number.background = if (item == null) null else host.shape(0xB0000000.toInt(), 6)
            (number.layoutParams as LayoutParams).gravity = if (item == null) Gravity.CENTER else Gravity.TOP or Gravity.START
            number.requestLayout()
            contentDescription = host.calendarDate(value, year = true) + ", " +
                (item?.caption?.ifBlank { host.getString(R.string.photo_open) } ?: host.getString(R.string.photo_add))
            if (item != null && thumbnail.drawable == null) {
                store.image(item, true, { token == photoRequest }) { thumbnail.setImageBitmap(it) }
            }
        }
    }

    private fun showDetail(selected: Memory?, token: Int, loading: Boolean) = with(host) {
        details.removeAllViews()
        if (loading) {
            details.addView(label(getString(R.string.journal_loading), 14, style.muted).apply {
                minimumHeight = dp(48)
                gravity = Gravity.CENTER
            })
        } else if (selected == null) {
            val date = day
            details.addView(peakButton(style, getString(R.string.photo_add) + " · " + calendarDate(date, false), true) {
                pickPhoto(date)
            })
        } else {
            val card = android.widget.FrameLayout(host).apply {
                background = shape(style.surface, 16, style.edge)
                clipToOutline = true
                isFocusable = true
                onCalendarClick { viewMemory(selected.day) }
                addView(ImageView(host).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    store.image(selected, true, { token == photoRequest }) { setImageBitmap(it) }
                    store.image(selected, false, { token == photoRequest }) { if (it != null) setImageBitmap(it) }
                }, -1, dp(175))
                addView(label(calendarDate(day), 16, android.graphics.Color.WHITE, true).apply {
                    setBackgroundColor(0x99000000.toInt())
                    setPadding(dp(14), dp(8), dp(14), dp(8))
                }, android.widget.FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            }
            details.addView(card)
            if (selected.caption.isNotBlank()) details.below(label(selected.caption, 15, style.ink))
        }
    }

    fun reload() {
        val id = ++request
        entries.removeAllViews()
        entries.addView(status(R.string.journal_loading))
        store.read(day) { result ->
            if (id != request || host.isDestroyed) return@read
            entries.removeAllViews()
            when {
                result == null -> {
                    entries.append(status(R.string.journal_load_failed), 0)
                    entries.append(host.journalAction(style, R.string.journal_retry) { reload() }, 8)
                }
                result.isEmpty() -> entries.addView(status(R.string.journal_empty))
                else -> result.forEachIndexed { index, entry -> entries.append(entryCard(entry), if (index == 0) 0 else 8) }
            }
        }
    }

    private fun dateCard() = LinearLayout(host).apply {
        id = R.id.journal_date
        gravity = Gravity.CENTER_VERTICAL
        background = host.panel(style, style.cover, style.radius, 4)
        foreground = host.ripple(style, android.graphics.Color.TRANSPARENT, style.radius)
        setPadding(host.dp(14), host.dp(12), host.dp(17), host.dp(16))
        val date = host.calendarDate(day, year = true)
        contentDescription = host.getString(R.string.journal_date_action, date)
        isFocusable = true
        if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        onCalendarClick { chooseDay() }
        addView(column().apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            addView(host.label(host.getString(R.string.journal), 14, style.ink, true))
            append(host.label(date, 24, style.ink, true).apply {
                typeface = resources.getFont(R.font.dm_sans_display)
                letterSpacing = -.025f
            }, 5)
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        addView(ImageView(host).apply {
            setImageResource(R.drawable.journal_calendar)
            setColorFilter(style.ink)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            background = host.shape(style.surface, style.controlRadius, style.edge)
            setPadding(host.dp(9), host.dp(9), host.dp(9), host.dp(9))
        }, LinearLayout.LayoutParams(host.dp(44), host.dp(44)).apply { marginStart = host.dp(8) })
    }

    private fun entryCard(entry: JournalEntry) = card().apply {
        isFocusable = true
        foreground = host.ripple(style, android.graphics.Color.TRANSPARENT, style.radius)
        onCalendarClick { edit(entry) }
        if (entry.title.isNotEmpty()) addView(host.label(entry.title, 18, style.ink, true))
        if (entry.notes.isNotBlank()) append(host.label(entry.notes, 15, style.ink).apply {
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
        }, if (childCount == 0) 0 else 5)
        val details = listOfNotNull(entry.time?.let(host::timeLabel), entry.pin?.let {
            entry.place.ifBlank { host.pinLabel(it) }
        }).joinToString(" · ")
        if (details.isNotEmpty()) append(host.label(details, 13, style.muted, true), if (childCount == 0) 0 else 8)
    }

    private fun status(label: Int) = card().apply {
        addView(host.label(host.getString(label), 16, style.muted))
    }

    private fun column() = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }

    private fun card() = column().apply {
        background = host.panel(style, style.surface, style.radius)
        setPadding(host.dp(14), host.dp(13), host.dp(17), host.dp(16))
    }

    private fun LinearLayout.append(view: View, gap: Int) {
        addView(view, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = host.dp(gap) })
    }
}

internal fun Context.journalAction(style: CalendarStyle, label: Int, primary: Boolean = false, action: () -> Unit) =
    Button(this).apply {
        setText(label)
        isAllCaps = false
        textSize = 15f
        typeface = resources.getFont(R.font.dm_sans_medium)
        stateListAnimator = null
        minHeight = dp(48)
        setPadding(dp(10), dp(6), dp(10), dp(6))
        setTextColor(if (primary) style.onHighlight else style.ink)
        background = ripple(style, if (primary) style.highlight else style.paper, style.controlRadius, style.edge)
        useAgendaPress()
        onCalendarClick { action() }
    }

internal fun Context.pinLabel(pin: JournalPin): String =
    getString(R.string.journal_coordinates, pin.latitude, pin.longitude)
