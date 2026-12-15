package com.peakcalendar.app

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
    private var events = emptyList<CalendarEvent>()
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
        heading.addView(context.addEventAction(colors) { edit(null) })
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

    fun show(date: LocalDate, next: List<CalendarEvent>) {
        if (date == dateShown && next == events) return
        val animateChange = dateShown != null && context.motionAllowed()
        dateShown = date
        events = next
        title.setText(R.string.events)
        dayLabel.swapText(context.calendarDate(date))
        emptyLabel.setText(R.string.no_events)
        list.removeAllViews()
        events.forEachIndexed { index, event ->
            val row = AgendaEventRow(context, colors, event, date).apply {
                onCalendarClick { edit(event) }
            }
            list.addView(row, LayoutParams(-1, -2).apply { if (index > 0) topMargin = context.dp(4) })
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
    init {
        val tint = android.graphics.Color.valueOf(event.displayColor)
        val paper = android.graphics.Color.valueOf(colors.surface)
        val strength = if (colors.dark) .24f else .14f
        val fill = if (event.starred) colors.cover else android.graphics.Color.rgb(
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
        background = context.ripple(colors, fill, colors.controlRadius)
    }
}
