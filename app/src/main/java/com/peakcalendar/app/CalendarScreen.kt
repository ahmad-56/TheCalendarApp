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
    private val head = host.findViewById<LinearLayout>(R.id.masthead)
    private val body = host.findViewById<LinearLayout>(R.id.calendar_content)
    private val pages = host.findViewById<FrameLayout>(R.id.pages)
    private var tab = 0
    private val locale get() = host.resources.configuration.locales[0]
    private val unitNumber = NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false }
    private lateinit var colors: CalendarStyle
    private val nowBar = NowBar(host).also {
        host.findViewById<LinearLayout>(R.id.calendar_page).addView(it)
    }
    private lateinit var shortcuts: AgendaShortcuts
    private lateinit var agendaSlot: FrameLayout
    private var week: WeeklyAgenda? = null
    private var home: HomeAgenda? = null
    private lateinit var gridCard: LinearLayout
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
        host.window.applyCalendarBars(colors)
        val maxWidth = if (config.screenWidthDp > 780) dp(780) else MATCH_PARENT
        head.layoutParams.width = maxWidth
        pages.layoutParams.width = maxWidth
        head.inset(16, 8)
        masthead()
    }

    fun selectTab(index: Int) {
        if (index == tab) return
        val turnPage = tab != 2 && index != 2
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
        val samePeriod = ::shownPage.isInitialized && shownPage.mode == page.mode &&
            if (page.mode == CalendarMode.WEEK) rules.startOfWeek(shownPage.date) == rules.startOfWeek(page.date)
            else shownPage.month == page.month
        val previous = if (::shownPage.isInitialized && page.mode == shownPage.mode) shownPage else null
        val previousToday = shownToday
        shownPage = page
        if (!weekChanged && samePeriod && !page.yearView && colors == style && shownToday == today) {
            updateControls(page, today)
            updateEvents(page, today, events)
            return
        }
        val reveal = isLoading && body.isLaidOut
        shownToday = today
        applyStyle(style)
        body.removeAllViews()
        val weekly = page.mode == CalendarMode.WEEK
        body.setPadding(dp(16), dp(4), dp(16), dp(if (weekly) 6 else 24))
        val available = config.screenWidthDp.coerceAtMost(780) - 32
        val split = !page.yearView && config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val calendarWidth = if (split) minOf(config.smallestScreenWidthDp - 32, ((available - 14) * .53f).toInt()) else available
        val calendar = if (split) column() else body
        val details = if (split) column() else body
        if (split) {
            val columns = row().apply {
                gravity = Gravity.TOP
                addView(calendar, dp(calendarWidth), WRAP_CONTENT)
                gap(14)
                if (weekly) addView(details, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
                else flex(details)
            }
            body.addView(columns, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, if (weekly) 1f else 0f))
        }
        val banner = cover(page, compact = split)
        calendar.addView(banner)
        if (previous != null && !samePeriod) {
            val direction = page.date.compareTo(previous.date)
            banner.findViewById<View>(R.id.period)?.revealText(direction)
            if (page.date.year != previous.date.year) {
                (banner.getChildAt(0) as? MonthCover)?.yearLabel?.revealText(direction)
            }
        }
        if (!page.yearView && host.hijriEnabled()) {
            calendar.below(host.label(host.hijriDate(page.date), 16, colors.ink, true).apply {
                id = R.id.hijri_caption
                gravity = Gravity.CENTER
            })
        }
        calendar.gap(if (config.screenHeightDp < 780) 9 else 12)
        calendar.addView(controls(page, calendarWidth))
        updateControls(page, today)
        calendar.gap(if (config.screenHeightDp < 780) 9 else 12)
        home = null
        week = null
        if (!weekly) shortcuts = AgendaShortcuts(host, colors)
        if (page.yearView) {
            agendaEntries = null
            val year = page.month.year
            val priorProgress = if (previous != null && previousToday != null)
                YearProgress(previous.date.year, previousToday).fraction else null
            body.addView(progressCard(year, today, priorProgress))
            body.gap(12)
            body.addView(shortcuts)
            body.gap(10)
            body.addView(yearGrid(year, today))
        } else {
            gridCard = column().apply {
                background = host.panel(colors, colors.surface, colors.radius)
                setPadding(dp(6), dp(5), dp(9), dp(9))
            }
            calendar.addView(gridCard)
            if (weekly) {
                val planner = WeeklyAgenda(host, colors, edit)
                week = planner
                calendar.below(planner.finder, 12)
                if (!split) details.gap(8)
                details.addView(planner, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, 1f))
            } else {
                if (!split) details.gap(10)
                agenda = AgendaPanel(host, colors, edit)
                agendaSlot = FrameLayout(host)
                details.addView(agendaSlot)
                details.gap(8)
                details.addView(agenda)
            }
        }
        updateEvents(page, today, events)
        if (reveal) body.fadeIn()
    }

    fun updateEvents(page: CalendarPage, today: LocalDate, events: List<CalendarEvent>) {
        updateUpcoming(events)
        if (page.yearView) {
            shortcuts.bind(today, events)
            return
        }
        val showHome = page.mode == CalendarMode.MONTH && page.date == today
        if (page.mode == CalendarMode.MONTH) {
            val summary = if (showHome) {
                val overview = home ?: HomeAgenda(host, colors, edit).also { home = it }
                overview.bind(today, events)
                overview
            } else {
                shortcuts.bind(today, events)
                shortcuts
            }
            if (agendaSlot.getChildAt(0) !== summary) {
                agendaSlot.removeAllViews()
                agendaSlot.addView(summary, MATCH_PARENT, WRAP_CONTENT)
            }
        }
        host.findViewById<android.widget.TextView>(R.id.hijri_caption)?.text = host.hijriDate(page.date)
        val grid = gridCard.getChildAt(0) as? MonthGrid
        if (grid == null) {
            gridCard.addView(MonthGrid(host, page, today, colors, events, weekFields) { date ->
                val reselected = shownPage.date == date
                navigate(shownPage.pick(date, today))
                if (reselected) week?.focusDay(true)
                if (shownPage.mode == CalendarMode.MONTH && date == today)
                    DayAgendaDialog.open(host, date, colors)
            })
        } else grid.update(page, today, events)
        val weekly = page.mode == CalendarMode.WEEK
        if (!weekly) agenda.visibility = if (showHome) View.GONE else View.VISIBLE
        if (showHome) return
        val first = if (weekly) weekFields.startOfWeek(page.date) else page.date
        val last = if (weekly) first.plusDays(6) else first
        val entries = agendaEntries?.takeIf { it.first == first && it.last == last && it.events === events }?.days
            ?: events.byDay(first, last).also { agendaEntries = AgendaEntries(first, last, events, it) }
        if (weekly) week?.bind(page.date, today, entries)
        else agenda.show(page.date, entries.getValue(page.date))
    }

    fun refreshPlannerTime() {
        week?.refreshTime()
    }

    fun openAgenda() {
        week?.let { it.focusDay(true); return }
        if (!::agenda.isInitialized || shownPage.yearView) return
        val panel = agenda
        if (panel.visibility == View.GONE) {
            DayAgendaDialog.open(host, shownPage.date, colors)
            return
        }
        val scroll = host.findViewById<ScrollView>(R.id.calendar_scroll)
        scroll.post {
            if (!panel.isAttachedToWindow) return@post
            val bounds = android.graphics.Rect()
            panel.getDrawingRect(bounds)
            scroll.offsetDescendantRectToMyCoords(panel, bounds)
            if (host.motionAllowed()) scroll.smoothScrollTo(0, bounds.top)
            else scroll.scrollTo(0, bounds.top)
            panel.focusHeading()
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
            head.addView(ImageView(host).apply {
                background = host.shape(colors.iconBackground, 10)
                clipToOutline = true
                setImageResource(colors.artwork)
            }, dp(32), dp(32))
        } else action(R.id.page_back, R.string.back_peak, R.drawable.month_previous, colors.surface) {
            (host as? MainActivity)?.returnFromPage()
        }
        head.gap(6)
        val title = when (tab) {
            1 -> R.string.journal
            2 -> R.string.find_in_peak
            else -> R.string.short_brand
        }
        val compact = config.screenWidthDp / config.fontScale.coerceAtLeast(1f) < 390
        val label = host.label(string(title), if (compact) 19 else 24, colors.ink, true).apply {
            letterSpacing = -.035f
            if (tab == 1) {
                id = R.id.journal
                isSelected = true
            }
            if (tab == 0) contentDescription = string(R.string.app_name)
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        }
        if (tab != 1 && (narrow || config.fontScale > 1.3f)) {
            head.flex(Space(host))
        } else head.flex(label)
        if (tab != 1) {
            val includeIcon = config.screenWidthDp / config.fontScale.coerceAtLeast(1f) >= 375
            head.addView(host.peakButton(colors, string(R.string.journal), click = toggleJournal).apply {
                id = R.id.journal
                typeface = host.resources.getFont(R.font.dm_sans_display)
                textSize = 15f
                background = android.graphics.drawable.InsetDrawable(
                    host.ripple(colors, colors.cover, 12, colors.edge), dp(2))
                if (includeIcon) {
                    setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.journal_book, 0, 0, 0)
                    compoundDrawableTintList = android.content.res.ColorStateList.valueOf(colors.ink)
                    compoundDrawablePadding = dp(5)
                }
                inset(if (includeIcon) 12 else 10, 6)
            }, WRAP_CONTENT, WRAP_CONTENT)
        }
        if (tab != 2) action(R.id.open_search, R.string.nav_search, R.drawable.search_lens, colors.tileTwo) {
            (host as? MainActivity)?.switchTab(2)
        }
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
        action(R.id.settings, R.string.settings, R.drawable.settings, colors.surface, openSettings)
    }

    private fun cover(page: CalendarPage, compact: Boolean): FrameLayout {
        val shell = FrameLayout(host)
        shell.background = host.panel(colors, colors.cover, colors.radius, 4)
        shell.setPadding(dp(2), dp(2), dp(6), dp(6))
        val coverHeight = config.coverHeight(page.mode, compact)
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
                period.uppercase(locale), false)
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
        minHeight = dp(48)
        minimumHeight = dp(48)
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
                contentDescription = string(if (page.yearView) {
                    if (backward) R.string.previous_year else R.string.next_year
                } else if (page.mode == CalendarMode.WEEK) {
                    if (backward) R.string.previous_week else R.string.next_week
                } else if (backward) R.string.previous_month else R.string.next_month)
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
        val active = page.date == today && !page.yearView
        body.findViewById<Button>(R.id.go_today).apply {
            isSelected = active
            contentDescription = string(if (active && page.mode == CalendarMode.MONTH)
                R.string.today_agenda else R.string.go_to_today)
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

    fun updateUpcoming(events: List<CalendarEvent>) {
        if (tab == 0 && ::colors.isInitialized) nowBar.bind(events, colors)
    }

    fun pauseUpcoming() = nowBar.pause()

    private fun progressCard(year: Int, today: LocalDate, previous: Double?): LinearLayout {
        val progress = YearProgress(year, today)
        val amount = NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 1 }.format(progress.fraction)
        return column().apply {
            background = host.panel(colors, colors.tileTwo, colors.radius)
            setPadding(dp(13), dp(8), dp(16), dp(12))
            addView(row().apply {
                flex(host.label(string(R.string.year_progress, unitNumber.format(year)), 14, colors.ink, true))
                addView(host.label(amount, 16, colors.ink, true).apply {
                    if (previous != null && previous != progress.fraction) popIn()
                })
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

    fun showNotice(text: String, success: Boolean = false, container: FrameLayout? = null, undo: (() -> Unit)? = null, deadline: Long? = null, busy: Boolean = false): Long {
        val message = notice ?: CalendarNotice(host).also { notice = it }
        return message.show(container ?: host.findViewById(android.R.id.content), if (container == null) root.paddingBottom else 0, colors, text, success, undo, deadline, busy)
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

@Suppress("DEPRECATION")
internal fun android.view.Window.applyCalendarBars(colors: CalendarStyle) {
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
