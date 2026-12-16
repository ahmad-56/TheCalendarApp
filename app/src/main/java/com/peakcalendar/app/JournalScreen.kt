package com.peakcalendar.app

import android.content.Context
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
    private lateinit var notesToggle: LinearLayout
    private lateinit var notesArrow: ImageView
    var notesOpen = false
        private set

    fun restoreNotes(expanded: Boolean) {
        notesOpen = expanded
        if (::entries.isInitialized) syncNotes()
    }

    private val numbers = java.text.NumberFormat.getIntegerInstance(host.resources.configuration.locales[0])
    private var preferredDay = 1
    private var paging = false
    @Volatile private var photoRequest = 0
    private val tiles = mutableListOf<PhotoTile>()
    private val months = android.util.LruCache<java.time.YearMonth, Map<LocalDate, Memory>>(5)

    fun pause() {
        photoRequest++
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
        page.addBetaLabel(style)
        heading = label("", 24, style.ink, true).apply {
            id = R.id.journal_date
            setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.section_down, 0)
            compoundDrawableTintList = android.content.res.ColorStateList.valueOf(style.ink)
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
        notesArrow = ImageView(host).apply {
            setImageResource(R.drawable.section_down)
            setColorFilter(style.ink)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        notesToggle = line().apply {
            id = R.id.journal_toggle
            minimumHeight = dp(48)
            isFocusable = true
            background = ripple(style, android.graphics.Color.TRANSPARENT, 10)
            addView(notesArrow, dp(22), dp(22))
            grow(label(getString(R.string.nav_notes), 19, style.ink, true), 4)
            onCalendarClick {
                page.moveSections()
                notesOpen = !notesOpen
                syncNotes()
                if (notesOpen) revealNotes()
            }
        }
        page.below(line().apply {
            grow(notesToggle)
            addView(peakButton(style, getString(R.string.journal_new)) { edit(null) }.apply {
                id = R.id.journal_new
                setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.note_plus, 0, 0, 0)
                compoundDrawableTintList = android.content.res.ColorStateList.valueOf(style.ink)
                background = ripple(style, style.tileOne, style.controlRadius, style.edge)
            })
        }, 16)
        entries = column().apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        page.below(entries, 4)
        syncNotes()
    }

    private fun syncNotes() {
        notesToggle.contentDescription = host.getString(R.string.nav_notes) + ", " +
            host.getString(if (notesOpen) R.string.section_expanded else R.string.section_collapsed)
        notesArrow.turnTo(if (notesOpen) 0f else if (host.resources.configuration.layoutDirection ==
            View.LAYOUT_DIRECTION_RTL) 90f else -90f)
        entries.showPanel(notesOpen)
    }

    private fun revealNotes() {
        entries.post {
            if (!entries.isShown) return@post
            val y = entries.top - host.dp(64)
            if (host.motionAllowed()) scroll.smoothScrollTo(0, y) else scroll.scrollTo(0, y)
        }
    }

    fun noteChanged() {
        notesOpen = true
        syncNotes()
        reload(reveal = true)
    }

    private fun bindMonth(): Unit = with(host) {
        val token = ++photoRequest
        val month = java.time.YearMonth.from(day)
        val locale = resources.configuration.locales[0]
        heading.contentDescription = getString(R.string.journal_date_action, calendarDate(day, year = true))
        heading.swapText(day.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", locale)))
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
        val today = LocalDate.now()
        val cached = months.get(month)
        tiles.forEachIndexed { i, tile ->
            val n = i + 1 - offset
            val date = if (n in 1..count) month.atDay(n) else null
            tile.bind(date, date?.let { cached?.get(it) }, token, today)
        }
        showDetail(cached?.get(day), token, loading = cached == null)
        if (cached != null) return@with
        store.month(month) { items ->
            if (token != photoRequest || isDestroyed) return@month
            if (items == null) {
                details.removeAllViews()
                details.addView(peakButton(style, getString(R.string.journal_retry)) { bindMonth() })
                showError(R.string.journal_load_failed)
                return@month
            }
            months.put(month, items)
            items.forEach { (date, photo) -> tiles[offset + date.dayOfMonth - 1].bind(date, photo, token, today) }
            showDetail(items[day], token, loading = false)
        }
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
            onCalendarClick { date?.takeIf { it != day }?.let(host::openJournal) }
        }

        fun bind(value: LocalDate?, item: Memory?, token: Int, today: LocalDate) {
            date = value
            visibility = if (value == null) INVISIBLE else VISIBLE
            if (key != item?.key) {
                thumbnail.animate().cancel()
                thumbnail.alpha = 1f
                thumbnail.setImageDrawable(null)
            }
            key = item?.key
            if (value == null) return
            isSelected = value == day
            foreground = if (isSelected) host.shape(0, 10, style.highlight) else null
            number.text = numbers.format(value.dayOfMonth)
            val future = !value.canAddJournalPhoto(today)
            number.setTextColor(when {
                item != null -> android.graphics.Color.WHITE
                future -> style.muted
                else -> style.ink
            })
            background.alpha = if (future && item == null && !isSelected) 155 else 255
            number.background = if (item == null) null else host.shape(0xB0000000.toInt(), 6)
            (number.layoutParams as LayoutParams).gravity = if (item == null) Gravity.CENTER else Gravity.TOP or Gravity.START
            number.requestLayout()
            contentDescription = listOfNotNull(host.calendarDate(value, year = true),
                item?.caption?.ifBlank { host.getString(R.string.photo_frame) }).joinToString(", ")
            if (item != null && thumbnail.drawable == null) {
                store.image(item, true, { token == photoRequest }) { bitmap ->
                    if (bitmap != null && key == item.key) {
                        thumbnail.setImageBitmap(bitmap)
                        thumbnail.fadeIn()
                    }
                }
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
            if (date.canAddJournalPhoto()) {
                details.addView(peakButton(style, getString(R.string.photo_add) + " · " + calendarDate(date, false), true) {
                    pickPhoto(date)
                }.apply { id = R.id.photo_add_action })
            } else {
                details.addView(label(calendarDate(date, year = true), 17, style.ink, true))
                details.below(label(getString(R.string.photo_future), 14, style.muted), 3)
            }
        } else {
            val frame = android.widget.FrameLayout(host).apply {
                id = R.id.photo_preview
                background = shape(style.surface, 16)
                clipToOutline = true
                isFocusable = true
                contentDescription = listOf(getString(R.string.photo_label, calendarDate(selected.day)),
                    selected.caption).filter { it.isNotBlank() }.joinToString(", ")
                onCalendarClick { viewMemory(selected.day) }
                addView(ImageView(host).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    store.image(selected, true, { token == photoRequest }) { setImageBitmap(it) }
                    store.image(selected, false, { token == photoRequest }) { if (it != null) setImageBitmap(it) }
                }, MATCH_PARENT, MATCH_PARENT)
                addView(memoryOverlay(selected, compact = true),
                    android.widget.FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))
            }
            details.addView(frame, MATCH_PARENT, dp((160 * resources.configuration.fontScale.coerceAtLeast(1f)).toInt()))
        }
    }

    private fun reload(reveal: Boolean = false) {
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
                else -> result.forEach { entry ->
                    entries.addView(View(host).apply { setBackgroundColor(style.rule) }, MATCH_PARENT, host.dp(1))
                    entries.addView(entryCard(entry))
                }
            }
            if (reveal) revealNotes()
        }
    }

    private fun entryCard(entry: JournalEntry) = column().apply {
        minimumHeight = host.dp(48)
        setPadding(0, host.dp(10), 0, host.dp(10))
        isFocusable = true
        foreground = host.ripple(style, android.graphics.Color.TRANSPARENT, style.radius)
        onCalendarClick { edit(entry) }
        if (entry.title.isNotEmpty()) addView(host.label(entry.title, 16, style.ink, true))
        if (entry.notes.isNotBlank()) append(host.label(entry.notes, 15, style.ink).apply {
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
        }, if (childCount == 0) 0 else 5)
        val details = listOfNotNull(entry.time?.let(host::timeLabel), entry.pin?.let {
            entry.place.ifBlank { host.pinLabel(it) }
        }).joinToString(" · ")
        if (details.isNotEmpty()) append(host.label(details, 13, style.muted, true), if (childCount == 0) 0 else 8)
    }

    private fun status(label: Int) = column().apply {
        setPadding(0, host.dp(10), 0, host.dp(10))
        addView(host.label(host.getString(label), 16, style.muted))
    }

    private fun column() = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }

    private fun LinearLayout.append(view: View, gap: Int) {
        addView(view, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = host.dp(gap) })
    }
}

internal fun Context.journalAction(style: CalendarStyle, label: Int, action: () -> Unit) =
    Button(this).apply {
        setText(label)
        isAllCaps = false
        textSize = 15f
        typeface = resources.getFont(R.font.dm_sans_medium)
        stateListAnimator = null
        minHeight = dp(48)
        setPadding(dp(10), dp(6), dp(10), dp(6))
        setTextColor(style.ink)
        background = ripple(style, style.paper, style.controlRadius, style.edge)
        useAgendaPress()
        onCalendarClick { action() }
    }

internal fun Context.pinLabel(pin: JournalPin): String =
    getString(R.string.journal_coordinates, pin.latitude, pin.longitude)
