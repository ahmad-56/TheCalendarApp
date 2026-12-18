package com.peakcalendar.app

import android.app.Activity
import android.app.Dialog
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.LinearLayout
import android.widget.TextView
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.abs

@Suppress("DEPRECATION")
class DayAgendaDialog : PlannerSheet() {
    override val heading = R.string.your_agenda
    override val icon = R.drawable.find_clock
    private val first get() = if (arguments.getBoolean("live")) LocalDate.now()
        else LocalDate.ofEpochDay(arguments.getLong("first"))
    private var offset = 0
    private val day get() = first.plusDays(offset.toLong())
    private var tabs = emptyList<AgendaTab>()
    private lateinit var dateBadge: LinearLayout
    private lateinit var weekday: TextView
    private lateinit var count: TextView
    private var source: List<CalendarEvent>? = null
    private var days = emptyMap<LocalDate, List<CalendarEvent>>()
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

    override fun headingView() = host.line().apply {
        dateBadge = host.stack().apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS }
        addView(dateBadge, host.dp(if (resources.configuration.fontScale > 1.25f) 68 else 54), -2)
        val compact = resources.configuration.screenWidthDp < 350 || resources.configuration.fontScale > 1.25f
        weekday = host.label("", if (compact) 21 else 26, style.ink, true).apply {
            id = R.id.agenda_date
            letterSpacing = -.025f
            if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        }
        count = host.label("", 14, style.muted).apply { id = R.id.agenda_count }
        grow(host.stack().apply { addView(weekday); below(count, 1) }, 11)
    }

    override fun beforeList(): View? {
        if (arguments.getBoolean("single") || first.plusDays(1).year > 9999) return null
        return host.line().apply {
            setPadding(0, host.dp(6), 0, 0)
            tabs = (0..1).map { index ->
                AgendaTab(host, style, index) { choose(index) }.also { grow(it, index * 8) }
            }
        }
    }

    override fun action() = host.line().apply {
        id = R.id.add_event
        contentDescription = getString(R.string.add_event)
        minimumHeight = host.dp(51)
        gravity = Gravity.CENTER
        background = host.panel(style, style.highlight, 12)
        setPadding(host.dp(8), host.dp(9), host.dp(11), host.dp(12))
        addView(host.planIcon(R.drawable.note_plus, 21, style.onHighlight))
        addView(host.label(getString(R.string.add_event), 16, style.onHighlight, true),
            LinearLayout.LayoutParams(-2, -2).apply { marginStart = host.dp(5) })
        isFocusable = true
        useAgendaPress()
        onCalendarClick {
            dismiss()
            host.editEventOn(day, null)
        }
    }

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
        val anchor = first
        val date = anchor.plusDays(offset.toLong())
        val events = if (store.loading) null else store.events
        if (date == shownDay && events === source) return
        // Both badges and the list use the same snapshot, including overnight events.
        if (events !== source || days.keys.firstOrNull() != anchor || shownDay == null) {
            source = events
            days = events?.byDay(anchor, if (tabs.isEmpty()) anchor else anchor.plusDays(1)).orEmpty()
        }
        val entries = days[date]
        val direction = shownDay?.let { date.compareTo(it) } ?: 0
        shownDay = date
        val today = LocalDate.now()
        val locale = resources.configuration.locales[0]
        dateBadge.removeAllViews()
        dateBadge.addView(host.dateTile(style, date, if (offset == 0) style.tileOne else style.tileTwo))
        weekday.text = date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
        weekday.contentDescription = host.calendarDate(date, year = date.year != today.year)
        val total = entries?.let { resources.getQuantityString(R.plurals.event_count, it.size, it.size) }
        count.text = if (date.year == today.year || total == null) total else "${date.year} · $total"
        count.visibility = if (total == null) View.GONE else View.VISIBLE
        tabs.forEachIndexed { i, tab ->
            val target = anchor.plusDays(i.toLong())
            tab.bind(host.agendaDayName(target, today), days[target]?.size, i == offset)
        }
        content.removeAllViews()
        if (direction != 0) content.revealText(direction)
        if (entries.isNullOrEmpty()) {
            content.below(host.label(getString(if (entries == null) R.string.calendar_loading else R.string.no_events),
                15, style.muted).apply { gravity = Gravity.CENTER; minimumHeight = host.dp(96) })
            return
        }
        content.below(host.agendaTimeline(style, date, entries) { host.showEvent(it) }, 12)
        content.addView(android.widget.Space(host), -1, host.dp(9))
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
