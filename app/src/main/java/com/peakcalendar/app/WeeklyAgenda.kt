package com.peakcalendar.app

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.*
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.abs

internal fun Context.overlapTitle(day: PlannedDay) = getString(R.string.overlap_duration,
    durationText(day.overlaps.sumOf { it.interval.minutes }.coerceAtLeast(1)))

internal fun Context.weekEntry(style: CalendarStyle, date: LocalDate, event: CalendarEvent, action: () -> Unit) =
    line().apply {
        minimumHeight = dp(65)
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
            addView(label(event.agendaTitle, 16, style.ink, true))
            if (event.location.isNotBlank()) below(label(event.location, 13, style.muted), 2)
            if (event.prepNote.isNotBlank()) below(label(event.prepNote, 14, style.ink), 2)
        }, 11)
        addView(planIcon(R.drawable.month_next, 16, style.muted))
        contentDescription = listOfNotNull(event.agendaTitle, start, end, event.location, event.prepNote)
            .filter(String::isNotBlank).joinToString(", ")
        isFocusable = true
        onCalendarClick(action)
    }

/** The outer calendar can still scroll on short phones. Horizontal drags belong to Journal. */
@Suppress("ViewConstructor")
private class WeekList(context: Context) : ScrollView(context) {
    private var start = 0f
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> start = e.y
            MotionEvent.ACTION_MOVE -> if (abs(start - e.y) > slop) {
                parent.requestDisallowInterceptTouchEvent(canScrollVertically(if (start > e.y) 1 else -1))
            }
        }
        return super.dispatchTouchEvent(e)
    }

    override fun onMeasure(width: Int, height: Int) {
        if (MeasureSpec.getMode(height) == MeasureSpec.UNSPECIFIED)
            super.onMeasure(width, MeasureSpec.makeMeasureSpec(context.dp(195), MeasureSpec.EXACTLY))
        else super.onMeasure(width, height)
    }
}

@Suppress("ViewConstructor")
internal class WeeklyAgenda(private val host: Activity, private val style: CalendarStyle,
                            private val edit: (CalendarEvent?) -> Unit) : LinearLayout(host) {
    private val hint = host.label("", 13, style.ink)
    private val cards = host.stack()
    private val list = WeekList(host)
    private val panels = linkedMapOf<LocalDate, LinearLayout>()
    private var selected: LocalDate? = null
    private var plans = emptyMap<LocalDate, PlannedDay>()
    private var source: Map<LocalDate, List<CalendarEvent>>? = null
    val finder = host.line().apply {
        id = R.id.find_time
        background = host.panel(style, style.tileTwo, style.radius)
        foreground = host.ripple(style, Color.TRANSPARENT, style.radius)
        val compact = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val pad = if (compact) 4 else 10
        minimumHeight = host.dp(if (compact) 55 else 74)
        setPadding(host.dp(13), host.dp(pad), host.dp(14), host.dp(pad + 3))
        addView(host.planIcon(R.drawable.find_clock, if (compact) 34 else 42))
        grow(host.stack().apply {
            addView(host.label(host.getString(R.string.find_time), if (compact) 16 else 18, style.ink, true))
            below(hint, 2)
        }, 10)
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
        list.id = R.id.week_list
        list.isVerticalScrollBarEnabled = false
        list.addView(cards)
        addView(list, LayoutParams(-1, -2, 1f).apply { topMargin = host.dp(6) })
        list.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val last = panels.values.lastOrNull()?.parent as? View ?: return@addOnLayoutChangeListener
            val space = (list.height - last.height).coerceAtLeast(host.dp(6))
            if (cards.paddingBottom != space) cards.setPadding(0, 0, 0, space)
        }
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

    fun bind(date: LocalDate, today: LocalDate, days: Map<LocalDate, List<CalendarEvent>>) {
        val rebuild = days !== source
        if (rebuild) {
            source = days
            plans = days.mapValues { (day, events) -> PlannedDay(day, events) }
            cards.removeAllViews()
            panels.clear()
            for ((day, plan) in plans) {
                if (day.year !in 1..9999) continue
                val card = host.planCard(style)
                val inside = host.stack().apply {
                    background = host.shape(style.surface, style.radius - 2)
                    clipToOutline = true
                }
                val heading = host.line().apply {
                    setPadding(host.dp(12), host.dp(5), host.dp(12), host.dp(5))
                    minimumHeight = host.dp(50)
                    grow(host.label(host.planDate(day), 16, style.ink, true).apply {
                        contentDescription = host.calendarDate(day, year = true)
                        if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
                    })
                    if (day == today && plan.overlaps.isEmpty())
                        addView(host.planTag(style, host.getString(R.string.today), style.surface))
                    if (plan.overlaps.isNotEmpty()) {
                        val fill = if (style.dark) 0xff563833.toInt() else 0xffffd7c4.toInt()
                        val tint = if (style.dark) 0xffffcfad.toInt() else 0xff773619.toInt()
                        val warning = host.line().apply {
                            id = R.id.week_overlap
                            minimumHeight = host.dp(48)
                            background = android.graphics.drawable.InsetDrawable(
                                host.ripple(style, fill, 9), 0, host.dp(6), 0, host.dp(6))
                            setPadding(host.dp(8), 0, host.dp(8), 0)
                            addView(host.planIcon(R.drawable.agenda_warning, 16, tint))
                            addView(host.label(host.overlapTitle(plan), 12, tint, true).apply {
                                setPadding(host.dp(4), host.dp(9), 0, host.dp(9))
                            })
                            isFocusable = true
                            contentDescription = host.planDate(day) + ", " + host.overlapTitle(plan)
                            onCalendarClick { open(day, true) }
                        }
                        if (resources.configuration.fontScale > 1.25f) {
                            orientation = VERTICAL
                            getChildAt(0).layoutParams = LayoutParams(-1, -2)
                        }
                        addView(warning, -2, -2)
                    }
                }
                panels[day] = heading
                inside.addView(heading)
                inside.addView(View(host).apply { setBackgroundColor(style.edge) }, -1, host.dp(1))
                if (plan.events.isEmpty()) inside.addView(host.label(host.getString(R.string.open_day), 14, style.muted).apply {
                    setPadding(host.dp(13), host.dp(14), host.dp(13), host.dp(14))
                })
                plan.events.forEachIndexed { index, event ->
                    if (index > 0) inside.separator(style)
                    inside.addView(host.weekEntry(style, day, event) { edit(event) })
                }
                card.addView(inside)
                cards.below(card, if (cards.childCount > 0) 12 else 0)
            }
        }
        val changed = selected != date
        selected = date
        panels.forEach { (day, head) ->
            head.isSelected = day == date
            head.setBackgroundColor(if (day == date) style.tileOne else style.paper)
        }
        refreshTime()
        if (changed || rebuild) focusDay(changed && !rebuild)
    }

    fun focusDay(smooth: Boolean) {
        val head = panels[selected] ?: return
        val card = head.parent.parent as View
        list.post {
            if (head.isAttachedToWindow && head.isSelected) {
                if (smooth && host.motionAllowed()) list.smoothScrollTo(0, card.top)
                else list.scrollTo(0, card.top)
            }
        }
    }
}
