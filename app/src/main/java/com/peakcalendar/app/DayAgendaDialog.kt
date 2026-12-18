package com.peakcalendar.app

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.LinearLayout
import android.widget.TextView
import java.time.LocalDate
import kotlin.math.abs

@Suppress("DEPRECATION")
class DayAgendaDialog : PlannerSheet() {
    override val heading = R.string.your_agenda
    override val icon = R.drawable.find_clock
    private val first get() = if (arguments.getBoolean("live")) LocalDate.now()
        else LocalDate.ofEpochDay(arguments.getLong("first"))
    private var offset = 0
    private val day get() = first.plusDays(offset.toLong())
    private var tabs = emptyList<TextView>()
    private var shown: List<CalendarEvent>? = null
    private var shownDay: LocalDate? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        offset = (savedInstanceState ?: arguments).getInt("offset")
        shownDay = null
        return super.onCreateDialog(savedInstanceState).also { if (store.loading) populate() }
    }

    override fun sheetLayout() = object : LinearLayout(host) {
        private var startX = 0f
        private var startY = 0f
        private val threshold = maxOf(context.dp(32), ViewConfiguration.get(context).scaledTouchSlop * 2)
        private var consumed = false
        init { orientation = VERTICAL }

        override fun dispatchTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { startX = e.x; startY = e.y; consumed = false }
                MotionEvent.ACTION_MOVE -> if (!consumed && tabs.size == 2) {
                    val dx = e.x - startX
                    val dy = e.y - startY
                    if (abs(dx) >= threshold && abs(dx) > abs(dy) * 1.5f) {
                        val cancel = MotionEvent.obtain(e)
                        cancel.action = MotionEvent.ACTION_CANCEL
                        super.dispatchTouchEvent(cancel)
                        cancel.recycle()
                        consumed = true
                        choose(if ((dx < 0) != (layoutDirection == LAYOUT_DIRECTION_RTL)) 1 else 0)
                    }
                }
            }
            return consumed || super.dispatchTouchEvent(e) || e.actionMasked == MotionEvent.ACTION_DOWN
        }
    }

    override fun beforeList(): View? {
        if (arguments.getBoolean("single") || first.plusDays(1).year > 9999) return null
        return host.line().apply {
            tabs = (0..1).map { index ->
                host.peakButton(style, "") { choose(index) }.also { grow(it, index * 8) }
            }
        }
    }

    override fun action() = host.peakButton(style, getString(R.string.add_event), true) {
        dismiss()
        host.editEventOn(day, null)
    }.apply { id = R.id.add_event }

    private fun choose(value: Int) {
        if (offset == value) return
        offset = value
        scroll.scrollTo(0, 0)
        populate()
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt("offset", offset)
    }

    internal fun refreshDate() {
        shownDay = null
        refreshTime()
    }

    override fun populate() {
        val date = day
        val entries = if (store.loading) null else store.events.onDate(date)
        if (date == shownDay && entries == shown) return
        val direction = shownDay?.let { date.compareTo(it) } ?: 0
        shownDay = date
        shown = entries
        val today = LocalDate.now()
        tabs.forEachIndexed { i, tab ->
            tab.text = host.agendaDayName(first.plusDays(i.toLong()), today)
            tab.isSelected = i == offset
            tab.setTextColor(if (tab.isSelected) style.onHighlight else style.ink)
            tab.background = host.ripple(style, if (tab.isSelected) style.highlight else style.surface,
                style.controlRadius, style.edge)
        }
        content.removeAllViews()
        if (direction != 0) content.revealText(direction)
        content.below(host.label(host.calendarDate(date, year = date.year != today.year), 15, style.ink, true)
            .apply { id = R.id.agenda_date })
        val card = host.planCard(style)
        content.below(card)
        if (entries.isNullOrEmpty()) {
            card.addView(host.label(getString(if (entries == null) R.string.calendar_loading else R.string.no_events),
                15, style.muted).apply { gravity = Gravity.CENTER; minimumHeight = host.dp(72) })
            return
        }
        val fills = listOf(style.cover, style.tileOne, style.tileTwo)
        entries.forEachIndexed { i, event ->
            if (i > 0) card.separator(style)
            card.addView(host.line().apply {
                minimumHeight = host.dp(76)
                setPadding(host.dp(10), host.dp(12), host.dp(9), host.dp(12))
                background = host.ripple(style, if (event.starred) style.starSurface else Color.TRANSPARENT, 12)
                val time = host.agendaTime(event, date)
                val stacked = resources.configuration.fontScale > 1.25f ||
                    resources.configuration.screenWidthDp < 340 || time.length > 10
                if (!stacked) {
                    addView(host.label(time, 14, style.ink, true).apply {
                        gravity = Gravity.CENTER
                        minimumHeight = host.dp(48)
                        background = host.shape(if (event.starred) style.starAccent else fills[i % fills.size], 10, style.edge)
                        setPadding(host.dp(5), host.dp(6), host.dp(5), host.dp(6))
                    }, host.dp(74), -2)
                }
                grow(host.stack().apply {
                    if (stacked) addView(host.label(time, 14, style.muted, true))
                    addView(host.label(event.title, 16, style.ink, true))
                    for (note in listOf(event.location, event.prepNote).filter { it.isNotBlank() })
                        below(host.label(note, 14, style.muted), 2)
                }, if (stacked) 0 else 11)
                if (event.starred) addView(host.planIcon(R.drawable.key_star, 21))
                addView(host.planIcon(R.drawable.month_next, 17, style.ink))
                contentDescription = listOf(event.agendaTitle, time, event.location, event.prepNote)
                    .filter { it.isNotBlank() }.joinToString(", ")
                isFocusable = true
                onCalendarClick { host.showEvent(event) }
            })
        }
    }

    companion object {
        internal const val TAG = "day-agenda"

        internal fun open(host: Activity, day: LocalDate, style: CalendarStyle, anchor: LocalDate? = null, single: Boolean = false) {
            val manager = host.fragmentManager
            if (manager.isStateSaved || manager.findFragmentByTag(TAG) != null) return
            val today = LocalDate.now()
            val first = if (single) day else anchor ?: if (day == today.plusDays(1)) today else day
            val dialog = DayAgendaDialog().apply {
                arguments = Bundle().apply {
                    putLong("first", first.toEpochDay())
                    putBoolean("single", single)
                    putBoolean("live", !single && first == today)
                    putInt("offset", if (day == first) 0 else 1)
                    putString("style", style.name)
                }
            }
            manager.beginTransaction().add(dialog, TAG).commitNow()
        }
    }
}
