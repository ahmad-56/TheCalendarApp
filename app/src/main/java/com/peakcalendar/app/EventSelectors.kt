package com.peakcalendar.app

import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** Keep the options in the editor's own scroll area, even when the keyboard is open. */
@Suppress("ViewConstructor")
internal class EventSelectors(
    ctx: Context, private val style: CalendarStyle, calendars: List<PeakCalendar>,
    private val imported: Int?, selectedCalendar: (PeakCalendar) -> Unit, selectedColor: (EventColor?) -> Unit
) : LinearLayout(ctx) {
    private val stacked = resources.configuration.run { screenWidthDp / fontScale.coerceAtLeast(1f) < 360 }
    private val calendar = Selector(R.id.calendar_control, R.string.pick_calendar)
    private val color = Selector(R.id.colour_control, R.string.event_color)
    private val calendarList = ctx.stack().apply { id = R.id.calendar_choices }
    private val swatches = ctx.stack().apply { id = R.id.colour_choices }
    private val values = buildList<EventColor?> {
        addAll(EventColor.entries)
        if (imported != null) add(null)
    }
    private val ticks = calendars.map { ctx.label("✓", 17, style.ink, true) }
    private val buttons = mutableListOf<TextView>()
    var open = View.NO_ID
        private set

    private inner class Selector(control: Int, private val caption: Int) : LinearLayout(this@EventSelectors.context) {
        private val dot = View(context)
        private val title = context.label("", 15, style.ink, true)
        private val arrow = context.planIcon(R.drawable.section_down, 20, style.ink)
        init {
            id = control
            minimumHeight = context.dp(48)
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            background = context.ripple(style, Color.TRANSPARENT, style.controlRadius)
            setPadding(context.dp(8), 0, context.dp(6), 0)
            addView(dot, context.dp(16), context.dp(16))
            grow(title, 7)
            addView(arrow)
            onCalendarClick { expand(if (open == id) NO_ID else id) }
        }

        fun bind(text: String, fill: Int) {
            title.text = text
            dot.background = context.shape(fill, 9, style.edge)
            describe()
        }

        fun describe() {
            val active = open == id
            arrow.turnTo(if (active) 180f else 0f)
            val state = if (active) R.string.section_expanded else R.string.section_collapsed
            contentDescription = listOf(context.getString(caption), title.text, context.getString(state)).joinToString(", ")
        }
    }

    init {
        orientation = VERTICAL
        background = ctx.shape(style.surface, style.radius, style.edge)
        setPadding(ctx.dp(5), ctx.dp(3), ctx.dp(5), ctx.dp(3))
        if (stacked) {
            addView(calendar)
            addView(calendarList)
            separator(style)
            addView(color)
        } else {
            addView(ctx.line().apply {
                grow(calendar)
                addView(View(ctx).apply { setBackgroundColor(style.rule) }, ctx.dp(1), ctx.dp(30))
                grow(color)
            })
            addView(calendarList)
        }
        addView(swatches)
        calendarList.visibility = GONE
        swatches.visibility = GONE
        calendarList.separator(style)
        calendars.forEachIndexed { index, item ->
            calendarList.addView(ctx.line().apply {
                isFocusable = true
                contentDescription = item.name
                minimumHeight = ctx.dp(48)
                setPadding(ctx.dp(10), ctx.dp(4), ctx.dp(10), ctx.dp(4))
                addView(View(ctx).apply { background = ctx.shape(item.color.argb, 10, style.edge) }, ctx.dp(17), ctx.dp(17))
                grow(ctx.label(item.name, 15, style.ink, true), 10)
                addView(ticks[index])
                tag = item.id
                onCalendarClick { selectedCalendar(item); expand(NO_ID) }
            })
        }
        swatches.separator(style)
        val width = minOf(resources.configuration.screenWidthDp, 560) - 48
        values.chunked((width / 48).coerceIn(1, values.size)).forEach { group ->
            swatches.addView(ctx.line().apply {
                group.forEach { item ->
                    val fill = item?.argb ?: requireNotNull(imported)
                    val label = ctx.getString(item?.label ?: R.string.imported_color)
                    val swatch = ctx.label("", 18, if (Color.luminance(fill) < .19f) Color.WHITE else Color.BLACK, true).apply {
                        gravity = Gravity.CENTER
                        background = ctx.shape(fill, 18, style.edge)
                    }
                    buttons += swatch
                    grow(android.widget.FrameLayout(ctx).apply {
                        isFocusable = true
                        minimumHeight = ctx.dp(48)
                        contentDescription = label
                        tooltipText = label
                        addView(swatch, android.widget.FrameLayout.LayoutParams(ctx.dp(34), ctx.dp(34), Gravity.CENTER))
                        onCalendarClick { selectedColor(item); expand(NO_ID) }
                    })
                }
            })
        }
        separator(style)
    }

    fun bind(item: PeakCalendar, selected: EventColor?) {
        calendar.bind(item.name, item.color.argb)
        color.bind(context.getString(selected?.label ?: R.string.imported_color), selected?.argb ?: requireNotNull(imported))
        for (tick in ticks) {
            val row = tick.parent as View
            val active = row.tag == item.id
            row.isSelected = active
            row.background = context.ripple(style, if (active) style.tileOne else Color.TRANSPARENT, style.controlRadius)
            tick.visibility = if (active) VISIBLE else INVISIBLE
        }
        buttons.forEachIndexed { i, swatch ->
            val active = values[i] == selected
            (swatch.parent as View).isSelected = active
            swatch.text = if (active) "✓" else ""
        }
    }

    fun expand(control: Int) {
        if (control == open) return
        moveSections()
        open = control
        calendar.describe()
        color.describe()
        calendarList.showPanel(control == calendar.id)
        swatches.showPanel(control == color.id)
        val panel = if (control == calendar.id) calendarList else swatches
        if (control != NO_ID) post {
            if (panel.isShown) panel.requestRectangleOnScreen(Rect(0, 0, panel.width,
                minOf(panel.height, context.dp(150))), !context.motionAllowed())
        }
    }
}
