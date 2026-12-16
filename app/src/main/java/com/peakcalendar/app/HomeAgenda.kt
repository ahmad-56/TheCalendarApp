package com.peakcalendar.app

import android.app.Activity
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import java.text.NumberFormat
import java.time.LocalDate

internal fun android.content.Context.agendaDayName(day: LocalDate, today: LocalDate) = when (day) {
    today -> getString(R.string.today)
    today.plusDays(1) -> getString(R.string.tomorrow)
    else -> planDate(day, false)
}

/** Both cards follow the selection, including across month and year boundaries. */
@android.annotation.SuppressLint("ViewConstructor")
internal class HomeAgenda(
    private val host: Activity, private val style: CalendarStyle, private val edit: (CalendarEvent?) -> Unit
) : LinearLayout(host) {
    private val counts = NumberFormat.getIntegerInstance(resources.configuration.locales[0])
    private val today = DayCard(false)
    private val tomorrow = DayCard(true)
    private val days = host.line()
    private val gap = host.dp(10)
    private val importAction = host.peakButton(style, host.getString(R.string.import_calendar)) {
        (host as? MainActivity)?.chooseCalendarFile()
    }.apply {
        id = R.id.home_import
        background = host.ripple(style, android.graphics.Color.TRANSPARENT, style.controlRadius)
        setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.import_calendar, 0, 0, 0)
        compoundDrawableTintList = android.content.res.ColorStateList.valueOf(style.ink)
        compoundDrawablePadding = host.dp(8)
    }
    private var currentDay: LocalDate? = null
    private var referenceDay: LocalDate? = null
    private var previous: List<CalendarEvent>? = null

    init {
        orientation = VERTICAL
        id = R.id.home_agenda
        val title = host.label(host.getString(R.string.your_agenda), 21, style.ink, true).apply {
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            letterSpacing = -.025f
        }
        val add = host.addEventAction(style) { edit(null) }
        if (resources.configuration.fontScale > 1.35f) {
            addView(title)
            below(add, 4)
        } else addView(host.line().apply {
            grow(title)
            addView(add)
        })
        days.addView(today, LayoutParams(0, -1, 1f))
        // A fixed-height spacer would constrain both match-parent columns to its height.
        days.dividerDrawable = android.graphics.drawable.GradientDrawable().apply {
            setSize(gap, gap)
            setColor(android.graphics.Color.TRANSPARENT)
        }
        days.showDividers = SHOW_DIVIDER_MIDDLE
        days.addView(tomorrow, LayoutParams(0, -1, 1f))
        below(days, 8)
        addView(importAction, LayoutParams(-2, -2).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = host.dp(8)
        })
    }

    fun bind(date: LocalDate, events: List<CalendarEvent>, reference: LocalDate = date) {
        if (currentDay == date && referenceDay == reference && previous === events) return
        referenceDay = reference
        val next = date.plusDays(1)
        val entries = events.byDay(date, next)
        currentDay = date
        previous = events
        today.bind(date, entries.getValue(date), reference)
        tomorrow.visibility = if (next.year > 9999) GONE else VISIBLE
        if (next.year <= 9999) tomorrow.bind(next, entries.getValue(next), reference)
        importAction.visibility = if (events.isEmpty()) VISIBLE else GONE
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val half = (MeasureSpec.getSize(widthMeasureSpec) - gap) / 2
        val needed = maxOf(today.headerWidth(), tomorrow.headerWidth())
        val stack = half < needed - host.dp(43)
        val direction = if (stack) VERTICAL else HORIZONTAL
        if (days.orientation != direction) {
            days.orientation = direction
            for (card in listOf(today, tomorrow)) {
                val params = card.layoutParams as LayoutParams
                params.width = if (stack) -1 else 0
                params.height = if (stack) -2 else -1
                params.weight = if (stack) 0f else 1f
            }
        }
        val width = if (stack) half * 2 + gap else half
        today.fitIcons(width, needed)
        tomorrow.fitIcons(width, needed)
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private inner class DayCard(private val next: Boolean) : LinearLayout(host) {
        private val title = host.label(host.getString(if (next) R.string.tomorrow else R.string.today), 16, style.ink, true)
        private val badge = host.label("", 13, style.ink, true).apply {
            gravity = Gravity.CENTER
            background = host.shape(style.surface, 22)
            minimumHeight = host.dp(22)
            minimumWidth = host.dp(22)
            setPadding(host.dp(4), 0, host.dp(4), 0)
        }
        private val marker = DayIllustration(host, next)
        private val arrow = android.widget.ImageView(host).apply {
            setImageResource(R.drawable.month_next)
            setColorFilter(style.ink)
        }
        private var date: LocalDate? = null
        private var items: List<CalendarEvent>? = null
        private val header = host.line().apply {
            id = if (next) R.id.tomorrow_events_button else R.id.upcoming_events_button
            minimumHeight = host.dp(51)
            isFocusable = true
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            setPadding(host.dp(9), host.dp(6), host.dp(7), host.dp(6))
            background = host.ripple(style, if (next) style.tileTwo else style.tileOne, 0)
            addView(marker, LayoutParams(host.dp(27), host.dp(27)).apply { marginEnd = host.dp(5) })
            title.letterSpacing = -.025f
            addView(title)
            addView(badge, LayoutParams(-2, -2).apply { marginStart = host.dp(5) })
            grow(android.widget.Space(host))
            addView(arrow, host.dp(16), host.dp(16))
            for (i in 0 until childCount) getChildAt(i).importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            onCalendarClick { date?.let { DayAgendaDialog.open(host, it, style, currentDay ?: it) } }
        }
        private val rows = host.stack()

        init {
            orientation = VERTICAL
            background = host.panel(style, style.surface, style.radius)
            setPadding(host.dp(2), host.dp(2), host.dp(5), host.dp(5))
            val inside = host.stack().apply {
                background = host.shape(style.surface, style.radius - 2)
                clipToOutline = true
                addView(header)
                addView(View(host).apply { setBackgroundColor(style.edge) }, -1, host.dp(1))
                addView(rows, LayoutParams(-1, -2, 1f))
            }
            addView(inside, -1, -1)
        }

        fun headerWidth(): Int {
            val label = title.paint.measureText(title.text.toString())
            val digits = badge.paint.measureText(badge.text.toString())
            return host.dp(7 + 16 + 32 + 5 + 16 + 2) + kotlin.math.ceil(label + digits.coerceAtLeast(
                (badge.minimumWidth - badge.paddingLeft - badge.paddingRight).toFloat())).toInt() +
                badge.paddingLeft + badge.paddingRight
        }

        fun fitIcons(width: Int, needed: Int) {
            arrow.visibility = if (width >= needed) VISIBLE else GONE
            val compact = width < needed - host.dp(16)
            header.setPaddingRelative(host.dp(if (compact) 6 else 9), host.dp(6),
                host.dp(if (compact) 4 else 7), host.dp(6))
            val size = host.dp(if (compact) 22 else 27)
            marker.layoutParams.apply { this.width = size; height = size }
            marker.visibility = if (width >= needed - host.dp(26)) VISIBLE else GONE
        }

        fun bind(day: LocalDate, entries: List<CalendarEvent>, reference: LocalDate) {
            val name = host.agendaDayName(day, reference)
            if (title.text != name) title.text = name
            header.contentDescription = host.getString(R.string.day_agenda_count, name,
                resources.getQuantityString(R.plurals.event_count, entries.size, entries.size))
            if (date == day && items == entries) return
            date = day
            items = entries
            if (!next) marker.dayNumber = counts.format(day.dayOfMonth)
            badge.swapText(counts.format(entries.size), number = true)
            rows.removeAllViews()
            if (entries.isEmpty()) {
                rows.addView(host.label(host.getString(R.string.open_day), 14, style.ink, true).apply {
                    gravity = Gravity.CENTER
                    setPadding(host.dp(6), host.dp(16), host.dp(6), host.dp(5))
                })
                rows.addView(android.widget.Space(host), LayoutParams(-1, 0, 1f))
                rows.addView(OpenDayScene(host, style, next), -1, host.dp(62))
                return
            }
            entries.forEachIndexed { index, event ->
                if (index > 0) rows.addView(View(host).apply { setBackgroundColor(style.rule) },
                    LayoutParams(-1, host.dp(1)).apply { marginStart = host.dp(11); marginEnd = host.dp(11) })
                rows.addView(eventRow(event, day))
            }
        }
    }

    private fun eventRow(event: CalendarEvent, date: LocalDate) = host.line().apply {
        val time = host.agendaTime(event, date)
        minimumHeight = host.dp(58)
        setPadding(host.dp(11), host.dp(10), host.dp(10), host.dp(10))
        background = host.ripple(style, style.surface, 0)
        addView(View(host).apply { background = host.shape(event.displayColor, 3) }, host.dp(4), -1)
        grow(host.stack().apply {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            addView(host.label(time, 13, style.muted, true).apply { fontFeatureSettings = "tnum" })
            below(host.label(event.agendaTitle, 15, style.ink, true), 2)
        }, 8)
        contentDescription = listOfNotNull(event.title, time, if (event.starred) host.getString(R.string.star_event)
            else null, event.location.ifBlank { null }).joinToString(", ")
        isFocusable = true
        onCalendarClick { edit(event) }
    }
}

internal fun android.content.Context.addEventAction(style: CalendarStyle, action: () -> Unit) =
    peakButton(style, getString(R.string.add_event), true, action).apply {
        id = R.id.add_event
        textSize = 14f
        setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.note_plus, 0, 0, 0)
        compoundDrawableTintList = android.content.res.ColorStateList.valueOf(style.onHighlight)
        compoundDrawablePadding = context.dp(4)
        background = android.graphics.drawable.InsetDrawable(
            context.ripple(style, style.highlight, style.controlRadius), 0, context.dp(3), 0, context.dp(3))
        setPadding(context.dp(11), context.dp(6), context.dp(13), context.dp(6))
    }
