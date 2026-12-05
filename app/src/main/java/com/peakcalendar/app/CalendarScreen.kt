package com.peakcalendar.app

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowInsetsController
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextView
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields

internal class CalendarScreen(
    private val host: Activity,
    private val navigate: (CalendarPage) -> Unit,
    private val goToday: () -> Unit,
    private val edit: (CalendarEvent?) -> Unit,
    private val choose: (CalendarStyle) -> Unit,
    private val openSettings: () -> Unit,
    private val toggleJournal: () -> Unit = {}
) {
    private val root = host.findViewById<LinearLayout>(R.id.outer)
    private val head = host.findViewById<LinearLayout>(R.id.masthead)
    private val body = host.findViewById<LinearLayout>(R.id.calendar_content)
    private val calendarScroll = host.findViewById<ScrollView>(R.id.calendar_scroll)
    private val journalScroll = host.findViewById<ScrollView>(R.id.journal_scroll)
    private lateinit var journalButton: ImageButton
    private var journalOpen = false
    private val locale get() = host.resources.configuration.locales[0]
    private val unitNumber = NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false }
    private lateinit var colors: CalendarStyle
    private var daySummary: DayEventSummary? = null
    private lateinit var gridCard: LinearLayout
    private lateinit var nextTitle: TextView
    private lateinit var nextDetail: TextView
    private lateinit var nextCard: LinearLayout
    private lateinit var agenda: AgendaPanel
    private lateinit var shownPage: CalendarPage
    private var shownToday: LocalDate? = null
    private var weekFields = WeekFields.of(locale)
    private data class AgendaEntries(
        val first: LocalDate, val last: LocalDate, val events: List<CalendarEvent>,
        val days: Map<LocalDate, List<CalendarEvent>>
    )
    private var agendaEntries: AgendaEntries? = null
    private val config get() = host.resources.configuration
    private val narrow get() = config.screenWidthDp / config.fontScale.coerceAtLeast(1f) < 340
    private fun dp(value: Int) = host.dp(value)
    private fun string(id: Int, vararg args: Any) = host.getString(id, *args)
    private fun column() = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun LinearLayout.flex(child: View) = addView(child, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
    private fun LinearLayout.gap(n: Int) = addView(Space(host), dp(n), dp(n))
    private fun View.inset(x: Int, y: Int) = setPadding(dp(x), dp(y), dp(x), dp(y))

    val isLoading: Boolean get() = body.getChildAt(0) is CalendarSkeleton

    fun showLoading(style: CalendarStyle, mode: CalendarMode) {
        if (isLoading && colors == style) return
        applyStyle(style)
        body.removeAllViews()
        body.setPadding(dp(16), dp(4), dp(16), dp(24))
        body.addView(CalendarSkeleton(host, style, mode), MATCH_PARENT, WRAP_CONTENT)
    }

    private fun applyStyle(style: CalendarStyle) {
        if (::colors.isInitialized && colors == style) return
        colors = style
        root.background = paper()
        if (Build.VERSION.SDK_INT >= 29) root.isForceDarkAllowed = false
        systemBars()
        val maxWidth = if (config.screenWidthDp > 780) dp(780) else MATCH_PARENT
        head.layoutParams.width = maxWidth
        calendarScroll.layoutParams.width = maxWidth
        journalScroll.layoutParams.width = maxWidth
        head.removeAllViews()
        head.inset(16, 8)
        masthead()
    }

    fun selectJournal(open: Boolean) {
        journalOpen = open
        calendarScroll.visibility = if (open) View.GONE else View.VISIBLE
        journalScroll.visibility = if (open) View.VISIBLE else View.GONE
        updateJournalButton()
    }

    private fun updateJournalButton() {
        journalButton.isSelected = journalOpen
        journalButton.setColorFilter(if (journalOpen) colors.onHighlight else colors.ink)
        journalButton.background = host.ripple(colors, if (journalOpen) colors.highlight else colors.surface,
            colors.controlRadius, colors.edge)
    }

    fun display(page: CalendarPage, today: LocalDate, style: CalendarStyle, events: List<CalendarEvent>, rules: WeekFields) {
        val weekChanged = weekFields != rules
        weekFields = rules
        val samePeriod = ::shownPage.isInitialized && shownPage.mode == page.mode && shownPage.month == page.month &&
            (page.mode != CalendarMode.WEEK || rules.startOfWeek(shownPage.date) == rules.startOfWeek(page.date))
        shownPage = page
        if (!weekChanged && samePeriod && !page.yearView && colors == style && shownToday == today) {
            updateControls(page, today)
            updateEvents(page, today, events)
            return
        }
        shownToday = today
        applyStyle(style)
        body.removeAllViews()
        body.setPadding(dp(16), dp(4), dp(16), dp(24))
        val available = config.screenWidthDp.coerceAtMost(780) - 32
        val split = !page.yearView && config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val calendarWidth = if (split) minOf(config.smallestScreenWidthDp - 32, ((available - 14) * .53f).toInt()) else available
        val calendar = if (split) column() else body
        val details = if (split) column() else body
        if (split) {
            body.addView(row().apply {
                gravity = Gravity.TOP
                addView(calendar, dp(calendarWidth), WRAP_CONTENT)
                gap(14)
                flex(details)
            })
        }
        calendar.addView(cover(page, compact = split))
        calendar.gap(12)
        calendar.addView(controls(page, calendarWidth))
        updateControls(page, today)
        calendar.gap(12)
        daySummary = null
        if (page.yearView) {
            agendaEntries = null
            val year = page.month.year
            body.addView(progressCard(year, today))
            body.gap(12)
            body.addView(yearGrid(year, today))
        } else {
            gridCard = column().apply {
                background = host.panel(colors, colors.surface, colors.radius)
                setPadding(dp(6), dp(5), dp(9), dp(9))
            }
            if (page.mode == CalendarMode.MONTH) {
                daySummary = DayEventSummary(host, colors) { day -> DayAgendaDialog.open(host, day, colors) }.also {
                    calendar.addView(it, MATCH_PARENT, WRAP_CONTENT)
                    calendar.gap(6)
                }
            }
            calendar.addView(gridCard)
            if (!split) details.gap(10)
            agenda = AgendaPanel(host, colors, edit)
            if (page.mode == CalendarMode.MONTH) {
                val width = if (split) available - calendarWidth - 14 else available
                details.addView(todayCards(today, width))
                details.gap(8)
            }
            details.addView(agenda)
        }
        updateEvents(page, today, events)
    }

    fun updateEvents(page: CalendarPage, today: LocalDate, events: List<CalendarEvent>) {
        if (page.yearView) return
        val grid = gridCard.getChildAt(0) as? MonthGrid
        if (grid == null) {
            gridCard.addView(MonthGrid(host, page, today, colors, events, weekFields) { date ->
                val repeated = date == shownPage.date
                navigate(shownPage.pick(date, today))
                if (repeated) daySummary?.preview()
            })
        } else grid.update(page, today, events)
        val weekly = page.mode == CalendarMode.WEEK
        val first = if (weekly) weekFields.startOfWeek(page.date) else page.date
        val last = if (weekly) first.plusDays(6) else first
        val entries = agendaEntries?.takeIf { it.first == first && it.last == last && it.events === events }?.days
            ?: events.byDay(first, last).also { agendaEntries = AgendaEntries(first, last, events, it) }
        agenda.show(page.date, entries, weekly)
        daySummary?.bind(page.date, entries.getValue(page.date))
        updateUpcoming(events)
    }

    fun openAgenda() {
        if (!::agenda.isInitialized) return
        val panel = agenda
        val scroll = host.findViewById<ScrollView>(R.id.calendar_scroll)
        scroll.post {
            if (!panel.isAttachedToWindow) return@post
            val bounds = android.graphics.Rect()
            panel.getDrawingRect(bounds)
            scroll.offsetDescendantRectToMyCoords(panel, bounds)
            if (android.animation.ValueAnimator.areAnimatorsEnabled()) scroll.smoothScrollTo(0, bounds.top)
            else scroll.scrollTo(0, bounds.top)
            panel.focusHeading()
        }
    }

    @Suppress("DEPRECATION")
    private fun systemBars() {
        if (Build.VERSION.SDK_INT < 35) {
            host.window.statusBarColor = colors.paper
            host.window.navigationBarColor = colors.paper
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val flags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            host.window.insetsController?.setSystemBarsAppearance(if (colors.dark) 0 else flags, flags)
        } else {
            val flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            val decor = host.window.decorView
            decor.systemUiVisibility = if (colors.dark) decor.systemUiVisibility and flags.inv() else decor.systemUiVisibility or flags
        }
    }

    private fun paper(): BitmapDrawable {
        val size = dp(15)
        val tile = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(tile)
        canvas.drawColor(colors.paper)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (colors.dark) 0x21FFFFFF else 0x1C30203C }
        canvas.drawCircle(size / 2f, size / 2f, dp(1) * .65f, paint)
        return BitmapDrawable(host.resources, tile).apply {
            tileModeX = Shader.TileMode.REPEAT
            tileModeY = Shader.TileMode.REPEAT
        }
    }

    private fun masthead() {
        val mark = ImageView(host).apply {
            background = host.shape(colors.iconBackground, 10)
            clipToOutline = true
            setImageResource(colors.artwork)
        }
        head.addView(mark, dp(36), dp(36))
        head.gap(9)
        head.flex(host.label(string(R.string.app_name), 20, colors.ink, true).apply { letterSpacing = -.02f })
        val selector = row().apply {
            id = R.id.palette
            gravity = Gravity.CENTER
            minimumHeight = dp(48)
            background = host.ripple(colors, android.graphics.Color.TRANSPARENT, 24)
            contentDescription = string(R.string.palette_control, string(colors.label))
            isFocusable = true
            onCalendarClick { paletteDialog() }
        }
        selector.addView(PaletteMark(host, colors), dp(34), dp(34))
        head.addView(selector, dp(48), dp(48))
        journalButton = ImageButton(host).apply {
            id = R.id.journal
            contentDescription = string(R.string.journal)
            tooltipText = contentDescription
            setImageResource(R.drawable.journal_book)
            useAgendaPress()
            onCalendarClick { toggleJournal() }
        }
        head.addView(journalButton, dp(48), dp(48))
        head.gap(5)
        updateJournalButton()
        head.addView(ImageButton(host).apply {
            id = R.id.settings
            contentDescription = string(R.string.settings)
            tooltipText = contentDescription
            setImageResource(R.drawable.settings)
            setColorFilter(colors.ink)
            background = host.ripple(colors, colors.surface, colors.controlRadius, colors.edge)
            useAgendaPress()
            onCalendarClick { openSettings() }
        }, dp(48), dp(48))
    }

    private fun cover(page: CalendarPage, compact: Boolean): FrameLayout {
        val shell = FrameLayout(host)
        shell.background = host.panel(colors, colors.cover, colors.radius, 4)
        shell.setPadding(dp(2), dp(2), dp(6), dp(6))
        val coverHeight = if (compact) (config.screenHeightDp / 4).coerceIn(76, 112) else 148
        val height = dp((coverHeight * config.fontScale.coerceAtLeast(1f)).toInt())
        if (!page.yearView) {
            val weekly = page.mode == CalendarMode.WEEK
            val period = if (weekly) {
                val first = weekFields.startOfWeek(page.date)
                val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "dMMM")
                val format = DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale))
                first.format(format) + " – " + first.plusDays(6).format(format)
            } else page.month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
            val face = MonthCover(host, colors, page.month.month, unitNumber.format(page.date.year),
                period.uppercase(locale), weekly)
            shell.addView(face, MATCH_PARENT, height)
            return shell
        }
        val face = PeakArtwork(host, colors).apply {
            background = host.shape(colors.cover, colors.radius - 2)
            clipToOutline = true
        }
        shell.addView(face, MATCH_PARENT, height)
        val block = column().apply { setPadding(dp(15), dp(18), dp(10), dp(45)) }
        val days = page.month.lengthOfYear()
        val badge = host.resources.getQuantityString(R.plurals.days_in_year, days, days)
        block.addView(host.label(badge, 13, colors.ink, true).apply {
            background = host.shape(colors.surface, 20, colors.edge)
            inset(10, 4)
        }, WRAP_CONTENT, WRAP_CONTENT)
        block.gap(6)
        val title = unitNumber.format(page.month.year)
        val size = if (narrow) 30 else 36
        val heading = host.label(title, size, colors.ink, true).apply {
            id = R.id.period
            typeface = host.resources.getFont(R.font.dm_sans_display)
            letterSpacing = -.025f
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        block.addView(heading)
        face.addView(block, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { marginEnd = dp(60) })
        return shell
    }

    private fun button(label: String, active: Boolean, action: () -> Unit) = Button(host).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        typeface = host.resources.getFont(R.font.dm_sans_medium)
        includeFontPadding = false
        stateListAnimator = null
        minWidth = 0
        minimumWidth = 0
        minHeight = dp(44)
        minimumHeight = dp(44)
        inset(11, 5)
        setTextColor(if (active) colors.onHighlight else colors.ink)
        background = host.ripple(colors, if (active) colors.highlight else colors.surface, colors.controlRadius)
        onCalendarClick { action() }
    }

    private fun controls(page: CalendarPage, width: Int): LinearLayout {
        val tabs = row().apply {
            background = host.shape(colors.surface, 19, colors.edge)
            inset(2, 2)
        }
        for ((mode, label, viewId) in listOf(Triple(CalendarMode.MONTH, R.string.month_tab, R.id.month_mode),
            Triple(CalendarMode.WEEK, R.string.week_tab, R.id.week_mode), Triple(CalendarMode.YEAR, R.string.year_tab, R.id.year_mode))) {
            val tab = button(string(label), page.mode == mode) { navigate(shownPage.copy(mode = mode)) }
            tab.id = viewId
            tab.isSelected = page.mode == mode
            val face = host.shape(if (tab.isSelected) colors.highlight else colors.surface, 17)
            tab.backgroundTintList = null
            tab.background = android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(colors.rule), face, null)
            tab.inset(4, 5)
            tabs.addView(tab, dp((50 * config.fontScale.coerceAtLeast(1f)).toInt()), WRAP_CONTENT)
        }
        val actions = row()
        actions.addView(button(string(R.string.today), false, goToday).apply { id = R.id.go_today })
        actions.gap(5)
        for (step in listOf(-1, 1)) {
            val backward = step == -1
            val arrow = ImageButton(host).apply {
                id = if (backward) R.id.previous else R.id.next
                setImageResource(if (backward) R.drawable.month_previous else R.drawable.month_next)
                setColorFilter(colors.ink)
                background = host.ripple(colors, colors.surface, colors.controlRadius, colors.edge)
                contentDescription = string(if (page.yearView) {
                    if (backward) R.string.previous_year else R.string.next_year
                } else if (page.mode == CalendarMode.WEEK) {
                    if (backward) R.string.previous_week else R.string.next_week
                } else if (backward) R.string.previous_month else R.string.next_month)
                onCalendarClick { navigate(shownPage.step(step)) }
            }
            actions.addView(arrow, dp(44), dp(44))
            if (backward) actions.gap(4)
        }
        return if (width / config.fontScale < 340) column().apply {
            addView(tabs, WRAP_CONTENT, WRAP_CONTENT)
            gap(6)
            addView(actions, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { gravity = Gravity.END })
        } else row().apply {
            addView(tabs)
            flex(Space(host))
            addView(actions)
        }
    }

    private fun updateControls(page: CalendarPage, today: LocalDate) {
        val active = page.date == today && !page.yearView
        body.findViewById<Button>(R.id.go_today).apply {
            isSelected = active
            setTextColor(if (active) colors.onHighlight else colors.ink)
            background = host.ripple(colors, if (active) colors.highlight else colors.tileTwo, colors.controlRadius, colors.edge)
        }
        for ((id, step) in listOf(R.id.previous to -1, R.id.next to 1)) {
            body.findViewById<View>(id).apply {
                isEnabled = page.step(step) != page
                alpha = if (isEnabled) 1f else .35f
            }
        }
    }

    private fun cardTitle(text: String) = host.label(text.uppercase(locale), 11, colors.ink, true).apply {
        letterSpacing = .08f
    }

    private fun todayCards(today: LocalDate, width: Int): LinearLayout {
        val first = column().apply {
            background = host.panel(colors, colors.tileOne, colors.radius)
            setPadding(dp(10), dp(7), dp(13), dp(9))
            addView(cardTitle(string(R.string.today)))
            gap(2)
            addView(host.label(today.dayOfWeek.getDisplayName(TextStyle.FULL, locale), 17, colors.ink, true))
            addView(host.label(host.calendarDate(today, weekday = false), 13, colors.ink))
        }
        nextTitle = host.label("", 15, colors.ink, true)
        nextDetail = host.label("", 13, colors.ink)
        nextCard = column().apply {
            background = host.panel(colors, colors.cover, colors.radius)
            setPadding(dp(10), dp(7), dp(13), dp(9))
            addView(cardTitle(string(R.string.upcoming_event)))
            gap(2)
            addView(nextTitle)
            addView(nextDetail)
        }
        val height = dp((72 * config.fontScale.coerceAtLeast(1f)).toInt())
        first.minimumHeight = height
        nextCard.minimumHeight = height
        return if (narrow || width / config.fontScale < 288) column().apply {
            addView(first, MATCH_PARENT, WRAP_CONTENT); gap(8); addView(nextCard, MATCH_PARENT, WRAP_CONTENT)
        } else object : LinearLayout(host) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                super.onMeasure(widthMeasureSpec, heightMeasureSpec)
                // Measure wrapped text at its final column width before equalizing the pair.
                val exactHeight = MeasureSpec.makeMeasureSpec(measuredHeight, MeasureSpec.EXACTLY)
                for (card in listOf(first, nextCard)) {
                    if (card.measuredHeight < measuredHeight) {
                        card.measure(MeasureSpec.makeMeasureSpec(card.measuredWidth, MeasureSpec.EXACTLY), exactHeight)
                    }
                }
            }
        }.apply {
            addView(first, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            gap(10)
            addView(nextCard, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
    }

    fun updateUpcoming(events: List<CalendarEvent>) {
        if (!::nextCard.isInitialized || shownPage.mode != CalendarMode.MONTH) return
        val event = events.nextEvent(LocalDateTime.now())
        nextTitle.text = event?.title ?: string(R.string.no_upcoming)
        nextDetail.text = event?.let {
            val whenDay = if (it.date == shownToday) string(R.string.today) else host.calendarDate(it.date, weekday = false)
            whenDay + " · " + (it.start?.let(host::timeLabel) ?: string(R.string.all_day))
        }
        nextDetail.visibility = if (event == null) View.GONE else View.VISIBLE
        if (event == null) nextCard.setOnClickListener(null) else nextCard.onCalendarClick { edit(event) }
        nextCard.isClickable = event != null
        nextCard.isFocusable = event != null
    }

    private fun progressCard(year: Int, today: LocalDate): LinearLayout {
        val progress = YearProgress(year, today)
        val amount = NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 1 }.format(progress.fraction)
        return column().apply {
            background = host.panel(colors, colors.tileTwo, colors.radius)
            setPadding(dp(13), dp(8), dp(16), dp(12))
            addView(row().apply {
                flex(host.label(string(R.string.year_progress, unitNumber.format(year)), 14, colors.ink, true))
                addView(host.label(amount, 16, colors.ink, true))
            })
            gap(5)
            val track = LinearLayout(host).apply {
                background = host.shape(colors.surface, 5)
                weightSum = 1f
                addView(View(host).apply { background = host.shape(colors.highlight, 5) },
                    LinearLayout.LayoutParams(0, MATCH_PARENT, progress.fraction.toFloat()))
            }
            addView(track, MATCH_PARENT, dp(6))
            contentDescription = string(R.string.year_progress, unitNumber.format(year)) + ", " + amount + ", " +
                host.resources.getQuantityString(R.plurals.day_fraction, progress.total, progress.elapsed, progress.total)
        }
    }

    private var notice: CalendarNotice? = null

    fun showNotice(text: String, success: Boolean = false, container: FrameLayout? = null, undo: (() -> Unit)? = null, deadline: Long? = null): Long {
        val message = notice ?: CalendarNotice(host).also { notice = it }
        return message.show(container ?: host.findViewById(android.R.id.content), if (container == null) root.paddingBottom else 0, colors, text, success, undo, deadline)
    }

    fun clearNotice() {
        notice?.clear()
    }

    private fun yearGrid(year: Int, today: LocalDate): LinearLayout {
        val grid = column()
        val width = config.screenWidthDp.coerceAtMost(780) - 32
        val columns = (width / (154 * config.fontScale.coerceAtLeast(1f))).toInt().coerceIn(1, 4)
        val fills = listOf(colors.cover, colors.tileOne, colors.tileTwo)
        for (months in (1..12).chunked(columns)) {
            val tiles = row().apply { gravity = Gravity.TOP }
            for ((index, monthNumber) in months.withIndex()) {
                if (index > 0) tiles.gap(8)
                val month = YearMonth.of(year, monthNumber)
                val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
                val tile = column().apply {
                    background = host.panel(colors, fills[(monthNumber - 1) % fills.size], colors.radius)
                    setPadding(dp(7), dp(10), dp(10), dp(12))
                    contentDescription = string(R.string.open_month, name)
                    isFocusable = true
                    onCalendarClick { navigate(shownPage.openMonth(month, today)) }
                    foreground = host.ripple(colors, android.graphics.Color.TRANSPARENT, colors.radius)
                }
                tile.addView(host.label(name, 17, colors.ink, true).apply {
                    setSingleLine()
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                })
                tile.gap(4)
                tile.addView(MonthPrint(host, CalendarMonth(month, weekFields), today, colors).apply {
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                })
                tiles.flex(tile)
            }
            repeat(columns - months.size) { tiles.gap(8); tiles.flex(Space(host)) }
            grid.addView(tiles)
            grid.gap(8)
        }
        return grid
    }

    private fun paletteDialog() {
        val list = column().apply { inset(2, 10) }
        val dialog = calendarPopup(host, colors, string(R.string.choose_palette), list)
        for (option in CalendarStyle.entries) {
            val item = row().apply {
                background = host.ripple(option, option.paper, 12, option.edge)
                minimumHeight = dp(54)
                inset(12, 7)
                isFocusable = true
                isSelected = option == colors
                contentDescription = string(option.label)
                onCalendarClick { dialog.dismiss(); choose(option) }
            }
            item.addView(PaletteMark(host, option), dp(28), dp(28))
            item.gap(10)
            item.flex(host.label(string(option.label), 17, option.ink, true))
            if (option == colors) item.addView(host.label("✓", 18, option.ink, true))
            list.addView(item)
            list.gap(8)
        }
        dialog.show()
    }
}
