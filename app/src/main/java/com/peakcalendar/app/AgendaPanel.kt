package com.peakcalendar.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.time.LocalDate

internal class AgendaPanel(
    context: Context, private val colors: CalendarStyle, private val edit: (CalendarEvent?) -> Unit
) : LinearLayout(context) {
    private val dayLabel = context.label("", 13, colors.muted)

    private val content = FrameLayout(context)
    private val rowHeight = context.dp((64 * resources.configuration.fontScale.coerceAtLeast(1f)).toInt())
    private var dateShown: LocalDate? = null
    private var items = emptyList<CalendarEvent>()
    private val eventRows = object : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
            ((convertView as? EventRow) ?: EventRow()).apply { bind(getItem(position)) }
    }
    private val list = ListView(context)
    private val empty = LinearLayout(context)

    init {
        id = R.id.agenda
        orientation = VERTICAL
        background = context.panel(colors, colors.surface, colors.radius)
        setPadding(context.dp(14), context.dp(12), context.dp(17), context.dp(17))
        val heading = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        val title = context.label(resources.getString(R.string.events), 20, colors.ink, true)
        if (Build.VERSION.SDK_INT >= 28) title.isAccessibilityHeading = true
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
            setOnClickListener { edit(null) }
        }, context.dp(48), context.dp(48))
        addView(heading)
        list.apply {
            divider = ColorDrawable(android.graphics.Color.TRANSPARENT)
            dividerHeight = context.dp(4)
            selector = ColorDrawable(android.graphics.Color.TRANSPARENT)
            isNestedScrollingEnabled = true
            adapter = eventRows
            setOnItemClickListener { _, _, index, _ -> edit(items[index]) }
            setOnTouchListener { view, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN &&
                    (view.canScrollVertically(1) || view.canScrollVertically(-1))) {
                    view.parent.requestDisallowInterceptTouchEvent(true)
                }
                false
            }
        }
        empty.apply {
            gravity = Gravity.CENTER
            orientation = VERTICAL
            background = context.shape(colors.tileOne, 24)
            addView(EventDial(context).apply { bind(null, colors.surface, colors.ink, false) },
                context.dp(48), context.dp(48))
            addView(context.label(resources.getString(R.string.no_events), 15, colors.ink).apply {
                gravity = Gravity.CENTER
                setPadding(context.dp(10), context.dp(5), context.dp(10), 0)
            })
        }
        content.addView(empty, -1, -1)
        content.addView(list, -1, -1)
        addView(content, LayoutParams(-1, rowHeight * 2 + list.dividerHeight).apply { topMargin = context.dp(10) })
    }

    fun show(date: LocalDate, events: List<CalendarEvent>) {
        val next = events.onDate(date)
        if (date == dateShown && next == items) return
        val changedDay = date != dateShown
        val animateChange = dateShown != null && ValueAnimator.areAnimatorsEnabled()
        dateShown = date
        dayLabel.text = context.calendarDate(date)
        items = next
        eventRows.notifyDataSetChanged()
        if (changedDay) list.setSelection(0)
        empty.visibility = if (items.isEmpty()) VISIBLE else GONE
        list.visibility = if (items.isEmpty()) GONE else VISIBLE
        if (animateChange) content.revealAgenda()
    }

    private inner class EventRow : LinearLayout(context) {
        private val dial = EventDial(context)
        private val title = context.label("", 16, colors.ink, true)
        private val clock = context.label("", 13, colors.muted)

        init {
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = AbsListView.LayoutParams(-1, rowHeight)
            setPadding(context.dp(10), 0, context.dp(12), 0)
            useAgendaPress()
            addView(dial, context.dp(42), context.dp(42))
            addView(LinearLayout(context).apply {
                orientation = VERTICAL
                title.setSingleLine()
                title.ellipsize = TextUtils.TruncateAt.END
                clock.setSingleLine()
                clock.ellipsize = TextUtils.TruncateAt.END
                clock.fontFeatureSettings = "tnum"
                addView(title)
                addView(clock)
            }, LayoutParams(0, -2, 1f).apply { marginStart = context.dp(10) })
        }

        fun bind(event: CalendarEvent) {
            val tint = android.graphics.Color.valueOf(event.color.argb)
            val paper = android.graphics.Color.valueOf(colors.surface)
            val strength = if (colors.dark) .24f else .14f
            val fill = android.graphics.Color.rgb(
                paper.red() + (tint.red() - paper.red()) * strength,
                paper.green() + (tint.green() - paper.green()) * strength,
                paper.blue() + (tint.blue() - paper.blue()) * strength
            )
            background = context.ripple(colors, fill, 24)
            dial.bind(event.start, event.color.argb, android.graphics.Color.rgb(30, 27, 36), event.start == null)
            title.text = event.title
            val time = event.start?.let { from ->
                val start = context.timeLabel(from)
                event.end?.let {
                    val until = if (event.endDate == event.date) "" else context.calendarDate(event.endDate, weekday = false) + " "
                    start + " – " + until + context.timeLabel(it)
                } ?: start
            } ?: resources.getString(R.string.all_day)
            clock.text = time
            contentDescription = resources.getString(R.string.event_details, event.title, time, resources.getString(event.color.label))
        }
    }
}
