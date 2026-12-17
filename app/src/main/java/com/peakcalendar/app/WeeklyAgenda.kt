package com.peakcalendar.app

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.*
import java.time.LocalDate
import java.time.LocalDateTime

internal fun Context.overlapTitle(day: PlannedDay) = getString(R.string.overlap_duration,
    durationText(day.overlaps.sumOf { it.interval.minutes }.coerceAtLeast(1)))

internal fun Context.weekEntry(style: CalendarStyle, date: LocalDate, event: CalendarEvent, compact: Boolean = false, action: () -> Unit) =
    line().apply {
        minimumHeight = dp(if (compact) 52 else 65)
        setPadding(dp(10), dp(10), dp(8), dp(10))
        background = ripple(style, Color.TRANSPARENT, 10)
        val start = when {
            event.start == null -> getString(R.string.all_day)
            event.date < date -> getString(R.string.ongoing_event)
            else -> planTime(event.start)
        }
        val end = if (event.start != null && event.endDate == date) event.end?.let { planTime(it) } else null
        val wideText = resources.configuration.fontScale > 1.3f
        if (!wideText) {
            addView(stack().apply {
                gravity = Gravity.END
                addView(label(start, 14, style.ink, true), -2, -2)
                end?.let { addView(label(it, 12, style.muted), -2, -2) }
            }, dp(76), -2)
        }
        addView(View(context).apply { background = shape(event.displayColor, 3) },
            LinearLayout.LayoutParams(dp(4), -1).apply { marginStart = if (wideText) 0 else dp(10) })
        grow(stack().apply {
            if (wideText) addView(label(listOfNotNull(start, end).joinToString(" – "), 14, style.muted))
            addView(label(event.agendaTitle, 16, style.ink, true).apply {
                if (compact) {
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }
            })
            if (!compact && event.location.isNotBlank()) below(label(event.location, 13, style.muted), 2)
            if (!compact && event.prepNote.isNotBlank()) below(label(event.prepNote, 14, style.ink), 2)
        }, 11)
        addView(planIcon(R.drawable.month_next, 16, style.muted))
        contentDescription = listOfNotNull(event.agendaTitle, start, end, event.location, event.prepNote)
            .filter(String::isNotBlank).joinToString(", ")
        isFocusable = true
        onCalendarClick(action)
    }

@Suppress("ViewConstructor")
internal class WeeklyAgenda(private val host: Activity, private val style: CalendarStyle,
                            private val select: (LocalDate) -> Unit = {},
                            private val edit: (CalendarEvent?) -> Unit) : LinearLayout(host) {
    private val hint = host.label("", 13, style.ink)
    private val cards = host.stack()
    private class DayViews(
        val section: LinearLayout, val heading: LinearLayout, val summary: TextView,
        val arrow: ImageView, val details: LinearLayout
    )
    private val panels = linkedMapOf<LocalDate, DayViews>()
    private var selected: LocalDate? = null
    private var plans = emptyMap<LocalDate, PlannedDay>()
    private var source: Map<LocalDate, List<CalendarEvent>>? = null
    val finder = host.line().apply {
        id = R.id.find_time
        background = host.panel(style, style.tileTwo, style.radius)
        foreground = host.ripple(style, Color.TRANSPARENT, style.radius)
        minimumHeight = host.dp(52)
        setPadding(host.dp(13), host.dp(6), host.dp(14), host.dp(9))
        addView(host.planIcon(R.drawable.find_clock, 23))
        val title = host.label(host.getString(R.string.find_time), 16, style.ink, true)
        if (resources.configuration.fontScale > 1.2f || resources.configuration.screenWidthDp < 360) {
            grow(host.stack().apply { addView(title); below(hint, 2) }, 8)
        } else {
            addView(title, LayoutParams(-2, -2).apply { marginStart = host.dp(7) })
            grow(hint, 9)
        }
        addView(host.planIcon(R.drawable.month_next, 18, style.ink))
        isFocusable = true
        onCalendarClick { selected?.let { open(it, false) } }
    }

    init {
        id = R.id.agenda
        orientation = VERTICAL
        val title = host.label(host.getString(R.string.weekly_agenda), 21, style.ink, true).apply {
            letterSpacing = -.035f
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        }
        val add = host.addEventAction(style) { edit(null) }
        addView(host.line().apply {
            if (resources.configuration.fontScale > 1.35f) {
                orientation = VERTICAL
                addView(title)
                below(add, 4)
            } else {
                grow(title)
                addView(add)
            }
        })
        cards.id = R.id.week_list
        cards.background = host.shape(style.surface, style.radius - 2)
        cards.clipToOutline = true
        below(host.planCard(style).apply { addView(cards) }, 6)
    }

    private fun open(day: LocalDate, overlaps: Boolean) {
        if (host is MainActivity) WeekSheet.show(host, plans.keys.first(), day, overlaps)
    }

    fun refreshTime() {
        val day = selected ?: return
        val now = LocalDateTime.now()
        finder.visibility = if (plans.keys.last() < now.toLocalDate()) GONE else VISIBLE
        val plan = plans.getValue(day)
        val gap = plan.openings(now).firstOrNull() ?: plans.values
            .firstNotNullOfOrNull { if (it.day.year in 1..9999) it.openings(now).firstOrNull() else null }
        val text = when {
            gap != null -> {
                val date = gap.start.toLocalDate()
                val name = when (date) {
                    now.toLocalDate() -> host.getString(R.string.today)
                    now.toLocalDate().plusDays(1) -> host.getString(R.string.tomorrow)
                    else -> host.planDate(date, false)
                }
                host.getString(R.string.plan_gap, name, host.timeRange(gap))
            }
            plan.unknownEnd -> host.getString(R.string.end_unknown)
            else -> host.getString(R.string.plan_none)
        }
        if (text != hint.text) hint.text = text
        finder.contentDescription = host.getString(R.string.visible_scope, host.getString(R.string.find_time)) + ", " + text
    }

    private val dayFormat = resources.configuration.locales[0].let { locale ->
        java.time.format.DateTimeFormatter.ofPattern("EEE d", locale)
            .withDecimalStyle(java.time.format.DecimalStyle.of(locale))
    }

    private fun dayViews(day: LocalDate, plan: PlannedDay): DayViews {
        val section = host.stack()
        if (cards.childCount > 0) section.addView(View(host).apply { setBackgroundColor(style.rule) }, -1, host.dp(1))
        val summary = host.label("", 14, style.muted).apply {
            setSingleLine()
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val arrow = host.planIcon(R.drawable.month_next, 16, style.ink)
        val heading = host.line().apply {
            minimumHeight = host.dp(48)
            setPadding(host.dp(12), host.dp(7), host.dp(9), host.dp(7))
            foreground = host.ripple(style, Color.TRANSPARENT, 8)
            val label = host.label(day.format(dayFormat), 15, style.ink, true).apply {
                contentDescription = host.calendarDate(day, year = true)
                minimumWidth = host.dp(64)
            }
            if (resources.configuration.fontScale > 1.25f || resources.configuration.screenWidthDp < 340) {
                grow(host.stack().apply { addView(label); below(summary, 2) })
            } else {
                addView(label)
                grow(summary, 8)
            }
            if (plan.overlaps.isNotEmpty()) addView(host.planIcon(R.drawable.agenda_warning, 18, style.ink))
            if (plan.events.isNotEmpty()) {
                addView(host.planTag(style, plan.events.size.toString(), style.paper),
                    LayoutParams(-2, -2).apply { marginStart = host.dp(6) })
            }
            addView(arrow)
            isFocusable = true
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            onCalendarClick { if (day == selected) showDay(day) else select(day) }
        }
        section.addView(heading)
        val details = host.stack()
        section.addView(details)
        cards.addView(section)
        return DayViews(section, heading, summary, arrow, details)
    }

    private fun showDay(day: LocalDate) = DayAgendaDialog.open(host, day, style, single = true)

    private fun displayDay(day: LocalDate, today: LocalDate) {
        val views = panels.getValue(day)
        val plan = plans.getValue(day)
        val events = plan.events
        val active = day == selected
        val count = resources.getQuantityString(R.plurals.event_count, events.size, events.size)
        val preview = events.firstOrNull()?.agendaTitle ?: host.getString(R.string.open_day)
        views.summary.text = when {
            active && day == today -> host.getString(R.string.today)
            active && events.isNotEmpty() -> day.month.getDisplayName(
                java.time.format.TextStyle.FULL_STANDALONE, resources.configuration.locales[0])
            else -> preview
        }
        views.arrow.rotation = if (active) -90f else 0f
        views.heading.apply {
            isSelected = active
            setBackgroundColor(if (active) style.tileOne else style.surface)
            contentDescription = listOfNotNull(host.calendarDate(day, year = true),
                if (day == today) host.getString(R.string.today) else null, count,
                if (!active) events.firstOrNull()?.agendaTitle else null,
                if (plan.overlaps.isNotEmpty()) host.overlapTitle(plan) else null,
                host.getString(if (active) R.string.section_expanded else R.string.section_collapsed)
            ).joinToString(", ")
        }
        val details = views.details
        details.removeAllViews()
        if (!active) return
        if (plan.overlaps.isNotEmpty()) {
            details.addView(host.peakButton(style, host.overlapTitle(plan)) { open(day, true) }.apply {
                id = R.id.week_overlap
                background = host.ripple(style, style.tileTwo, 0)
            })
        }
        if (events.isEmpty() && day == today) {
            details.addView(host.label(preview, 14, style.muted).apply {
                setPadding(host.dp(12), host.dp(9), host.dp(12), host.dp(9))
            })
        }
        events.take(3).forEachIndexed { index, event ->
            if (index > 0) details.separator(style)
            details.addView(host.weekEntry(style, day, event, compact = true) { edit(event) })
        }
        if (events.size > 3) {
            details.addView(host.peakButton(style, host.getString(R.string.week_view_all, events.size)) {
                showDay(day)
            }.apply {
                id = R.id.week_view_all
                background = host.ripple(style, style.paper, 0)
            })
        }
    }

    fun bind(date: LocalDate, today: LocalDate, days: Map<LocalDate, List<CalendarEvent>>) {
        val previous = selected
        selected = date
        if (days !== source) {
            source = days
            plans = days.mapValues { (day, events) -> PlannedDay(day, events) }
            cards.removeAllViews()
            panels.clear()
            for ((day, plan) in plans) {
                if (day.year !in 1..9999) continue
                panels[day] = dayViews(day, plan)
                displayDay(day, today)
            }
        } else if (previous != date) {
            previous?.let { displayDay(it, today) }
            displayDay(date, today)
        }
        refreshTime()
        if (previous != null && previous != date) focusDay()
    }

    fun focusDay() {
        val day = selected ?: return
        panels[day]?.section?.revealInCalendar { selected == day }
    }
}
