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
import android.widget.LinearLayout
import android.widget.Space
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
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
    private val root = host.findViewById<CalendarSwipeLayout>(R.id.outer)
    private val calendarHead = host.findViewById<LinearLayout>(R.id.masthead)
    private val pageHead = host.findViewById<LinearLayout>(R.id.page_header)
    private val head get() = if (tab == 0) calendarHead else pageHead
    private val body = host.findViewById<LinearLayout>(R.id.calendar_content)
    private val pages = host.findViewById<FrameLayout>(R.id.pages)
    private val scroll = host.findViewById<android.widget.ScrollView>(R.id.calendar_scroll)
    private val feedback = host.findViewById<FrameLayout>(R.id.calendar_feedback)
    private var tab = 0
    private var liveBanner: LiveEventBanner? = null
    private val locale get() = host.resources.configuration.locales[0]
    private val unitNumber = NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false }
    private lateinit var colors: CalendarStyle
    private val nowBar = NowBar(host).also { bar ->
        val floating = host.findViewById<LinearLayout>(R.id.calendar_float)
        floating.clipChildren = false
        floating.addView(bar)
        scroll.setOnScrollChangeListener { _, _, _, _, _ -> bar.viewportChanged() }
        // Allow the page to pass around both chips. Reserve travel only at the end of the scroll.
        floating.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
            val clearance = bottom - top
            if (scroll.paddingBottom != clearance) {
                val atEnd = scroll.scrollY > 0 && !scroll.canScrollVertically(1)
                scroll.setPadding(0, 0, 0, clearance)
                if (atEnd) scroll.scrollTo(0, scroll.getChildAt(0).height + clearance - scroll.height)
            }
        }
    }
    private var keys: KeyDates? = null
    private var week: WeeklyAgenda? = null
    private var home: HomeAgenda? = null
    private lateinit var tabs: CalendarTabs
    private lateinit var bannerPane: CalendarPane
    private lateinit var mainPane: CalendarPane
    private var sidePane: CalendarPane? = null
    private var currentMonth: View? = null
    private lateinit var gridCard: LinearLayout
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
        if (isLoading && colors == style && (body.getChildAt(0) as CalendarSkeleton).mode == mode) return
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
        host.window.applyCalendarBars(colors)
        val maxWidth = if (config.screenWidthDp > 780) dp(780) else MATCH_PARENT
        pages.layoutParams.width = maxWidth
        masthead()
    }

    fun selectTab(index: Int) {
        if (index == tab) return
        val turnPage = tab != 2 && index != 2
        head.removeAllViews()
        tab = index
        if (index != 0) nowBar.pause()
        else if (host is MainActivity) updateUpcoming(EventStore.get(host.application).events)
        masthead()
        root.selectPage(index != 0, turnPage)
        if (turnPage && root.isLaidOut) head.fadeIn()
    }

    fun resetPeriod() { shownToday = null }

    fun display(page: CalendarPage, today: LocalDate, style: CalendarStyle, events: List<CalendarEvent>, rules: WeekFields) {
        val weekChanged = weekFields != rules
        weekFields = rules
        val old = if (::shownPage.isInitialized && !isLoading) shownPage else null
        val previous = old?.takeIf { it.mode == page.mode }
        val samePeriod = previous != null && when (page.mode) {
            CalendarMode.WEEK -> rules.startOfWeek(previous.date) == rules.startOfWeek(page.date)
            CalendarMode.MONTH -> previous.month == page.month
            CalendarMode.YEAR -> previous.date.year == page.date.year
        }
        val previousToday = shownToday
        shownPage = page
        if (!weekChanged && samePeriod && colors == style && shownToday == today) {
            updateControls(page, today)
            updateEvents(page, today, events)
            return
        }
        val reveal = isLoading && body.isLaidOut
        val rebuild = old == null || colors != style
        shownToday = today
        applyStyle(style)
        val available = config.screenWidthDp.coerceAtMost(780) - 32
        val split = config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val calendarWidth = if (split) minOf(config.smallestScreenWidthDp - 32, ((available - 14) * .53f).toInt()) else available
        if (rebuild) {
            body.removeAllViews()
            body.setPadding(dp(16), dp(4), dp(16), dp(24))
            val column = if (split) column() else body
            sidePane = if (split) CalendarPane(host).also { right ->
                body.addView(row().apply {
                    gravity = Gravity.TOP
                    addView(column, dp(calendarWidth), WRAP_CONTENT)
                    gap(14)
                    flex(right)
                })
            } else null
            bannerPane = CalendarPane(host)
            mainPane = CalendarPane(host)
            val space = if (config.screenHeightDp < 780) 9 else 12
            column.addView(bannerPane)
            column.below(controls(page, calendarWidth), space)
            column.below(mainPane, space)
        }
        val turn = if (old == null || rebuild) 0 else
            calendarModes.indexOf(page.mode).compareTo(calendarModes.indexOf(old.mode))
        val priorProgress = if (previous?.yearView == true && previousToday != null)
            YearProgress(previous.date.year, previousToday).fraction else null
        val banner = cover(page, today, split, priorProgress)
        bannerPane.replace(banner, turn)
        if (previous != null && !samePeriod) {
            val direction = page.date.compareTo(previous.date)
            banner.findViewById<View>(R.id.period)?.revealText(direction)
            if (page.date.year != previous.date.year) {
                (banner.getChildAt(0) as? MonthCover)?.yearLabel?.revealText(direction)
            }
        }
        updateControls(page, today)
        val calendar = column()
        val details = if (split) column() else calendar
        if (!page.yearView && host.hijriEnabled()) {
            calendar.addView(host.label(host.hijriDate(page.date), 16, colors.ink, true).apply {
                id = R.id.hijri_caption
                gravity = Gravity.CENTER
            })
            calendar.gap(8)
        }
        home = null
        week = null
        keys = null
        currentMonth = null
        agendaEntries = null
        when (page.mode) {
            CalendarMode.YEAR -> {
                calendar.addView(KeyDates(host, colors).also { keys = it })
                details.addView(yearGrid(page.date.year, today, if (split) available - calendarWidth - 14 else available))
            }
            CalendarMode.WEEK -> {
                val planner = WeeklyAgenda(host, colors, { day -> navigate(shownPage.pick(day, today)) }, edit)
                week = planner
                details.addView(planner)
                calendar.below(planner.finder, if (split) 0 else 10)
            }
            CalendarMode.MONTH -> {
                gridCard = column().apply {
                    background = host.panel(colors, colors.surface, colors.radius)
                    setPadding(dp(6), dp(5), dp(9), dp(9))
                }
                calendar.addView(gridCard)
                details.below(HomeAgenda(host, colors, edit).also { home = it }, if (split) 0 else 10)
            }
        }
        mainPane.replace(calendar, turn)
        sidePane?.replace(details, turn)
        updateEvents(page, today, events)
        if (reveal) body.fadeIn()
    }

    fun updateEvents(page: CalendarPage, today: LocalDate, events: List<CalendarEvent>) {
        updateUpcoming(events)
        if (page.yearView) {
            keys?.bind(page.date.year, events)
            return
        }
        home?.bind(page.date, events, today)
        host.findViewById<android.widget.TextView>(R.id.hijri_caption)?.text = host.hijriDate(page.date)
        val planner = week
        if (planner != null) {
            val first = weekFields.startOfWeek(page.date)
            val last = first.plusDays(6)
            val entries = agendaEntries?.takeIf { it.first == first && it.last == last && it.events === events }?.days
                ?: events.byDay(first, last).also { agendaEntries = AgendaEntries(first, last, events, it) }
            planner.bind(page.date, today, entries)
            return
        }
        val grid = gridCard.getChildAt(0) as? MonthGrid
        if (grid == null) {
            gridCard.addView(MonthGrid(host, page, today, colors, events, weekFields) { date ->
                navigate(shownPage.pick(date, today))
                if (date == today) DayAgendaDialog.open(host, date, colors)
            })
        } else grid.update(page, today, events)
    }

    fun focusCurrentMonth() {
        currentMonth?.let { it.revealInCalendar { currentMonth === it } }
    }

    fun refreshPlannerTime() {
        week?.refreshTime()
        keys?.refreshTime()
    }

    fun openAgenda() {
        week?.let { it.focusDay(); return }
        if (home != null) DayAgendaDialog.open(host, shownPage.date, colors, shownPage.date)
    }

    fun dateView(day: LocalDate): View? = (gridCard.getChildAt(0) as? MonthGrid)?.dateView(day)

    fun paper(): BitmapDrawable {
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
        head.inset(16, 8)
        head.removeAllViews()
        root.prepareJournal = { (host as? MainActivity)?.prepareJournalSwipe() }
        root.cancelPreview = { (host as? MainActivity)?.cancelJournalSwipe() }
        root.swipe = when (tab) {
            0 -> toggleJournal
            1 -> ({ (host as? MainActivity)?.switchTab(0) })
            else -> null
        }
        fun action(viewId: Int, title: Int, icon: Int, fill: Int, onClick: () -> Unit) {
            head.addView(ImageButton(host).apply {
                id = viewId
                contentDescription = string(title)
                tooltipText = contentDescription
                setImageResource(icon)
                setColorFilter(colors.ink)
                val face = host.ripple(colors, fill, colors.controlRadius, colors.edge)
                background = android.graphics.drawable.InsetDrawable(face, dp(2))
                useAgendaPress()
                onCalendarClick(onClick)
            }, dp(48), dp(48))
        }
        if (tab == 0) {
            val available = config.screenWidthDp - 32 - 4 * 48 - 6
            head.addView(PeakWordmark(host, colors), dp(available.coerceIn(48, 104)), dp(48))
        } else action(R.id.page_back, R.string.back_peak, R.drawable.month_previous, colors.surface) {
            (host as? MainActivity)?.returnFromPage()
        }
        head.gap(6)
        if (tab == 0 || (tab == 2 && (narrow || config.fontScale > 1.3f))) {
            head.flex(Space(host))
        } else {
            val title = if (tab == 1) R.string.journal else R.string.find_in_peak
            val compact = config.screenWidthDp / config.fontScale.coerceAtLeast(1f) < 390
            head.flex(host.label(string(title), if (compact) 19 else 24, colors.ink, true).apply {
                letterSpacing = -.035f
                if (tab == 1) {
                    id = R.id.journal
                    isSelected = true
                }
                if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            })
        }
        if (tab != 1) action(R.id.journal, R.string.journal, R.drawable.journal_book, colors.cover, toggleJournal)
        if (tab != 2) action(R.id.open_search, R.string.nav_search, R.drawable.search_lens, colors.tileTwo) {
            (host as? MainActivity)?.switchTab(2)
        }
        val selector = row().apply {
            id = R.id.palette
            gravity = Gravity.CENTER
            minimumHeight = dp(48)
            background = android.graphics.drawable.InsetDrawable(
                host.ripple(colors, colors.surface, colors.controlRadius, colors.edge), dp(2))
            contentDescription = string(R.string.palette_control, string(colors.label))
            isFocusable = true
            tooltipText = contentDescription
            useAgendaPress()
            onCalendarClick { paletteDialog() }
        }
        selector.addView(PaletteMark(host, colors), dp(28), dp(28))
        head.addView(selector, dp(48), dp(48))
        action(R.id.settings, R.string.settings, R.drawable.settings, colors.surface, openSettings)
    }

    private fun cover(page: CalendarPage, today: LocalDate, compact: Boolean, priorProgress: Double?): FrameLayout {
        liveBanner = null
        val shell = FrameLayout(host)
        shell.background = host.panel(colors, colors.cover, colors.radius, 4)
        shell.setPadding(dp(2), dp(2), dp(6), dp(6))
        val coverHeight = config.coverHeight(compact)
        val height = dp((coverHeight * config.fontScale.coerceAtLeast(1f)).toInt())
        if (page.mode == CalendarMode.WEEK) {
            val first = weekFields.startOfWeek(page.date)
            val last = first.plusDays(6)
            val year = unitNumber.format(first.year) +
                if (first.year == last.year) "" else " – " + unitNumber.format(last.year)
            shell.addView(PlannerCover(host, colors, false, host.weekRange(first).uppercase(locale), year),
                MATCH_PARENT, height)
            return shell
        }
        if (!page.yearView) {
            val period = page.month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
            val face = MonthCover(host, colors, page.month, unitNumber.format(page.date.year),
                period.uppercase(locale))
            shell.addView(face, MATCH_PARENT, height)
            if (page.month == YearMonth.from(today) && host.getSharedPreferences("appearance", 0)
                    .getBoolean(NowBar.PREFERENCE, true)) {
                liveBanner = LiveEventBanner(host, colors, face, scroll).also {
                    shell.addView(it, MATCH_PARENT, height)
                    it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> nowBar.viewportChanged() }
                }
            }
            return shell
        }
        val year = page.date.year
        val progress = YearProgress(year, today)
        val remaining = progress.total - progress.elapsed
        val caption = when {
            year > today.year -> host.resources.getQuantityString(R.plurals.days_in_year, progress.total, progress.total)
            year < today.year -> string(R.string.year_complete)
            else -> host.resources.getQuantityString(R.plurals.days_left, remaining, remaining)
        }
        shell.addView(PlannerCover(host, colors, true, unitNumber.format(year), caption, progress, priorProgress), MATCH_PARENT, height)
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
        minHeight = dp(48)
        minimumHeight = dp(48)
        inset(11, 5)
        setTextColor(if (active) colors.onHighlight else colors.ink)
        background = host.ripple(colors, if (active) colors.highlight else colors.surface, colors.controlRadius)
        onCalendarClick { action() }
    }

    private fun controls(page: CalendarPage, width: Int): LinearLayout {
        tabs = CalendarTabs(host, colors, page.mode, dp(width)) { navigate(shownPage.copy(mode = it)) }
        val tight = width < 350
        val actions = row()
        actions.addView(button(string(R.string.today), false) {
            if (shownPage.mode == CalendarMode.MONTH && shownPage.date == shownToday) openAgenda()
            else goToday()
        }.apply {
            id = R.id.go_today
            if (tight) inset(7, 5)
        })
        actions.gap(if (tight) 3 else 5)
        for (step in listOf(-1, 1)) {
            val backward = step == -1
            val arrow = ImageButton(host).apply {
                id = if (backward) R.id.previous else R.id.next
                setImageResource(if (backward) R.drawable.month_previous else R.drawable.month_next)
                setColorFilter(colors.ink)
                background = host.ripple(colors, colors.surface, colors.controlRadius, colors.edge)
                onCalendarClick { navigate(shownPage.step(step)) }
            }
            actions.addView(arrow, dp(48), dp(48))
            if (backward) actions.gap(4)
        }
        // Keep the first appointments in view when both groups fit at the current text size.
        tabs.measure(0, 0)
        actions.measure(0, 0)
        return if (tabs.measuredWidth + actions.measuredWidth + dp(6) > dp(width)) column().apply {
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
        tabs.show(page.mode)
        val active = page.date == today
        body.findViewById<Button>(R.id.go_today).apply {
            isSelected = active
            contentDescription = string(if (active && page.mode == CalendarMode.MONTH)
                R.string.today_agenda else R.string.go_to_today)
            setTextColor(if (active) colors.onHighlight else colors.ink)
            background = host.ripple(colors, if (active) colors.highlight else colors.tileTwo, colors.controlRadius, colors.edge)
        }
        for ((id, step) in listOf(R.id.previous to -1, R.id.next to 1)) {
            body.findViewById<View>(id).apply {
                val backward = step < 0
                contentDescription = string(when (page.mode) {
                    CalendarMode.YEAR -> if (backward) R.string.previous_year else R.string.next_year
                    CalendarMode.WEEK -> if (backward) R.string.previous_week else R.string.next_week
                    CalendarMode.MONTH -> if (backward) R.string.previous_month else R.string.next_month
                })
                isEnabled = page.step(step) != page
                alpha = if (isEnabled) 1f else .35f
            }
        }
    }

    fun updateUpcoming(events: List<CalendarEvent>) {
        if (tab == 0 && ::colors.isInitialized) nowBar.bind(events, colors, liveBanner)
    }

    fun pauseUpcoming() = nowBar.pause()

    private var notice: CalendarNotice? = null

    fun showNotice(text: String, success: Boolean = false, container: FrameLayout? = null, undo: (() -> Unit)? = null, deadline: Long? = null, busy: Boolean = false, event: Boolean = false): Long {
        val message = notice ?: CalendarNotice(host).also { notice = it }
        val target = container ?: if (tab == 0) feedback else pages
        return message.show(target, 0, colors, text, success, undo, deadline, busy, event)
    }

    fun clearNotice() {
        notice?.clear()
    }

    private fun yearGrid(year: Int, today: LocalDate, width: Int): LinearLayout {
        val grid = column()
        val monthColors = intArrayOf(colors.cover, colors.tileOne, colors.tileTwo)
        val columns = ((width + 8) / (156 * config.fontScale.coerceAtLeast(1f) + 8)).toInt().coerceIn(1, 4)
        for (months in (1..12).chunked(columns)) {
            val tiles = row().apply { gravity = Gravity.TOP }
            for ((index, monthNumber) in months.withIndex()) {
                if (index > 0) tiles.gap(8)
                val month = YearMonth.of(year, monthNumber)
                val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
                val tile = YearMonthTile(host).apply {
                    background = host.panel(colors, monthColors[(monthNumber - 1) % monthColors.size], colors.radius)
                    setPadding(dp(6), dp(8), dp(9), dp(10))
                    contentDescription = string(R.string.open_month, name)
                    isFocusable = true
                    onCalendarClick { navigate(shownPage.openMonth(month, today)) }
                    foreground = host.ripple(colors, android.graphics.Color.TRANSPARENT, colors.radius)
                }
                val current = month == YearMonth.from(today)
                if (current) currentMonth = tile
                tile.addView(row().apply {
                    inset(5, 0)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    flex(host.label(name, 17, colors.ink, true).apply {
                        setSingleLine()
                        ellipsize = android.text.TextUtils.TruncateAt.END
                    })
                    if (current) {
                        tile.isSelected = true
                        addView(View(host).apply { background = host.shape(colors.highlight, 5) }, dp(8), dp(8))
                    }
                })
                tile.gap(2)
                tile.addView(MonthPrint(host, CalendarMonth(month, weekFields), today, colors).apply {
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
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

@Suppress("DEPRECATION")
internal fun android.view.Window.applyCalendarBars(colors: CalendarStyle) {
    // The opaque theme paper already provides contrast behind the system controls.
    if (Build.VERSION.SDK_INT >= 29) isNavigationBarContrastEnforced = false
    if (Build.VERSION.SDK_INT < 35) {
        statusBarColor = colors.paper
        navigationBarColor = colors.paper
    }
    if (Build.VERSION.SDK_INT >= 30) {
        val flags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        insetsController?.setSystemBarsAppearance(if (colors.dark) 0 else flags, flags)
    } else {
        val flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val decor = decorView
        decor.systemUiVisibility = if (colors.dark) decor.systemUiVisibility and flags.inv() else decor.systemUiVisibility or flags
    }
}
