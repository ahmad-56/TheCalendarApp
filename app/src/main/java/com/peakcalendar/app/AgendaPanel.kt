package com.peakcalendar.app

import android.animation.ValueAnimator
import android.content.Context
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.*
import java.time.LocalDate

internal class AgendaPanel(
    context: Context, private val colors: CalendarStyle, private val edit: (CalendarEvent?) -> Unit
) : LinearLayout(context) {
    private val dayLabel = context.label("", 13, colors.muted)

    private val content = FrameLayout(context)
    private val rowHeight = context.dp((64 * resources.configuration.fontScale.coerceAtLeast(1f)).toInt())
    private var dateShown: LocalDate? = null
    private var groups = emptyMap<LocalDate, List<CalendarEvent>>()
    private val title = context.label("", 20, colors.ink, true)
    private val emptyLabel = context.label("", 15, colors.ink)
    private val list = LinearLayout(context).apply { orientation = VERTICAL }
    private val empty = LinearLayout(context)

    init {
        id = R.id.agenda
        orientation = VERTICAL
        background = context.panel(colors, colors.surface, colors.radius)
        setPadding(context.dp(14), context.dp(12), context.dp(17), context.dp(17))
        val heading = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        if (Build.VERSION.SDK_INT >= 28) title.isAccessibilityHeading = true
        title.isFocusable = true
        dayLabel.id = R.id.agenda_date
        heading.addView(LinearLayout(context).apply {
            orientation = VERTICAL
            addView(title)
            addView(dayLabel)
        }, LayoutParams(0, -2, 1f))
        heading.addView(Button(context).apply {
            id = R.id.add_event
            text = "+"
            contentDescription = resources.getString(R.string.add_event)
            textSize = 25f
            typeface = resources.getFont(R.font.dm_sans)
            includeFontPadding = false
            setPadding(0, 0, 0, 0)
            setTextColor(colors.onHighlight)
            background = context.ripple(colors, colors.highlight, 24)
            useAgendaPress()
            onCalendarClick { edit(null) }
        }, context.dp(48), context.dp(48))
        addView(heading)
        empty.apply {
            gravity = Gravity.CENTER
            orientation = VERTICAL
            background = context.shape(colors.tileOne, colors.controlRadius)
            addView(EventDial(context).apply { bind(null, colors.surface, colors.ink, false) },
                context.dp(48), context.dp(48))
            addView(emptyLabel.apply {
                gravity = Gravity.CENTER
                setPadding(context.dp(10), context.dp(5), context.dp(10), 0)
            })
        }
        content.addView(empty, -1, rowHeight * 2)
        content.addView(list, -1, -2)
        addView(content, LayoutParams(-1, -2).apply { topMargin = context.dp(10) })
    }

    fun focusHeading() {
        title.isFocusableInTouchMode = true
        title.requestFocus()
    }

    fun show(date: LocalDate, next: Map<LocalDate, List<CalendarEvent>>, weekly: Boolean) {
        val days = next.keys
        if (date == dateShown && next == groups) return
        if (weekly && next == groups) {
            dateShown = date
            for (index in 0 until list.childCount) {
                val row = list.getChildAt(index) as? AgendaEventRow ?: continue
                row.highlight(row.day == date)
            }
            return
        }
        val animateChange = !weekly && dateShown != null && ValueAnimator.areAnimatorsEnabled()
        dateShown = date
        groups = next
        title.setText(if (!weekly) R.string.events else R.string.weekly_agenda)
        dayLabel.text = if (!weekly) context.calendarDate(date) else
            context.calendarDate(days.first(), weekday = false) + " – " + context.calendarDate(days.last(), weekday = false)
        emptyLabel.setText(if (!weekly) R.string.no_events else R.string.no_week_events)
        list.removeAllViews()
        for ((day, entries) in groups) {
            if (entries.isEmpty()) continue
            if (weekly) {
                val heading = context.label(context.calendarDate(day), 15, colors.ink, true).apply {
                    if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
                    setPadding(0, context.dp(if (list.childCount == 0) 2 else 12), 0, context.dp(5))
                }
                list.addView(heading)
            }
            entries.forEachIndexed { index, event ->
                val row = AgendaEventRow(context, colors, event, day).apply {
                    highlight(weekly && day == date)
                    onCalendarClick { edit(event) }
                }
                list.addView(row, LayoutParams(-1, -2).apply { if (index > 0) topMargin = context.dp(4) })
            }
        }
        empty.visibility = if (list.childCount == 0) VISIBLE else GONE
        list.visibility = if (list.childCount == 0) GONE else VISIBLE
        if (animateChange) content.revealAgenda()
    }
}

internal class AgendaEventRow(
    context: Context, private val colors: CalendarStyle, event: CalendarEvent, val day: LocalDate,
    showNotes: Boolean = false
) : LinearLayout(context) {
    private val fill: Int

    init {
        val tint = android.graphics.Color.valueOf(event.displayColor)
        val paper = android.graphics.Color.valueOf(colors.surface)
        val strength = if (colors.dark) .24f else .14f
        fill = if (event.starred) colors.cover else android.graphics.Color.rgb(
            paper.red() + (tint.red() - paper.red()) * strength,
            paper.green() + (tint.green() - paper.green()) * strength,
            paper.blue() + (tint.blue() - paper.blue()) * strength
        )
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.dp((64 * resources.configuration.fontScale.coerceAtLeast(1f)).toInt())
        setPadding(context.dp(10), context.dp(7), context.dp(12), context.dp(7))
        useAgendaPress()
        addView(EventDial(context).apply {
            bind(event.start, event.displayColor, android.graphics.Color.rgb(30, 27, 36), event.start == null)
        }, context.dp(42), context.dp(42))

        val time = event.start?.let { from ->
            val start = if (event.date == day) context.timeLabel(from) else
                context.calendarDate(event.date, weekday = false) + " " + context.timeLabel(from)
            event.end?.let {
                val until = if (event.endDate == event.date) "" else context.calendarDate(event.endDate, weekday = false) + " "
                start + " – " + until + context.timeLabel(it)
            } ?: start
        } ?: resources.getString(R.string.all_day)
        addView(LinearLayout(context).apply {
            orientation = VERTICAL
            addView(context.label(event.agendaTitle, 16, colors.ink, true))
            addView(context.label(time, 13, colors.ink).apply { fontFeatureSettings = "tnum" })
            if (event.location.isNotBlank()) addView(context.label(event.location, 14, colors.muted))
            if (event.prepNote.isNotBlank()) addView(context.label(event.prepNote, 14, colors.ink))
            if (showNotes && event.notes.isNotBlank()) {
                addView(context.label(event.notes, 14, colors.ink), LayoutParams(-1, -2).apply { topMargin = context.dp(4) })
            }
        }, LayoutParams(0, -2, 1f).apply { marginStart = context.dp(10) })
        val colorLabel = if (event.importedColor == null) event.color.label else R.string.imported_color
        val details = resources.getString(R.string.event_details, event.title, time, resources.getString(colorLabel))
        contentDescription = listOf(details, if (event.starred) resources.getString(R.string.star_event) else "",
            event.location, event.prepNote, if (showNotes) event.notes else "").filter { it.isNotBlank() }.joinToString(", ")
        highlight(false)
    }

    fun highlight(selected: Boolean) {
        if (background != null && isSelected == selected) return
        isSelected = selected
        background = context.ripple(colors, if (selected) colors.cover else fill,
            colors.controlRadius, if (selected) colors.edge else null)
    }
}
