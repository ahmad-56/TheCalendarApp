package com.peakcalendar.app

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import java.time.LocalDateTime
import java.time.format.TextStyle

private fun Context.countdown(event: CalendarEvent, now: LocalDateTime): String {
    val days = event.daysFrom(now)
    return when (days) {
        0 -> getString(if (event.hasStartedBefore(now)) R.string.earlier_today else R.string.today)
        1 -> getString(R.string.tomorrow)
        -1 -> getString(R.string.yesterday_key)
        else -> if (days > 0) resources.getQuantityString(R.plurals.days_until, days, days)
            else resources.getQuantityString(R.plurals.days_since, -days, -days)
    }
}

internal fun Context.dateTile(style: CalendarStyle, day: java.time.LocalDate, badge: Int?) = stack().apply {
    val locale = resources.configuration.locales[0]
    gravity = Gravity.CENTER
    minimumHeight = dp(52)
    if (badge != null) {
        background = panel(style, badge, 10, 2)
        setPadding(dp(3), dp(5), dp(5), dp(7))
    }
    addView(label(day.month.getDisplayName(TextStyle.SHORT, locale).uppercase(locale), 11, style.ink, true)
        .apply { gravity = Gravity.CENTER; letterSpacing = .06f })
    addView(label(String.format(locale, "%d", day.dayOfMonth), 22, style.ink, true)
        .apply { gravity = Gravity.CENTER })
}

private fun Context.keyRow(style: CalendarStyle, event: CalendarEvent, now: LocalDateTime,
                           badge: Int? = null, open: () -> Unit): LinearLayout {
    val day = event.date
    val time = event.start?.let { planTime(it) } ?: getString(R.string.all_day)
    val details = listOf(time, event.location).filter { it.isNotBlank() }.joinToString(" · ")
    val count = countdown(event, now)
    val layout = resources.configuration
    val compact = layout.fontScale > 1.2f || layout.screenWidthDp < 360 || count.length > 13
    val tint = when (style) {
        CalendarStyle.SORBET -> 0xffede5ff.toInt()
        CalendarStyle.CITRUS -> style.tileOne
        CalendarStyle.MIDNIGHT -> style.cover
    }
    val tag = planTag(style, count, tint)
    return line().apply {
        id = R.id.key_event
        setPadding(dp(11), dp(10), dp(11), dp(10))
        minimumHeight = dp(if (badge == null) 73 else 80)
        background = ripple(style, Color.TRANSPARENT, 12)
        addView(dateTile(style, day, badge), dp(if (badge != null) 50 else 43), -2)
        if (badge == null) addView(View(context).apply { setBackgroundColor(style.rule) },
            LinearLayout.LayoutParams(dp(1), dp(36)).apply { marginStart = dp(8) })
        grow(stack().apply {
            addView(label(event.title, 16, style.ink, true))
            below(label(details, 13, style.muted), 2)
            if (compact) addView(tag, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(5) })
        }, 11)
        if (!compact) addView(tag, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6) })
        contentDescription = listOf(calendarDate(day, year = true), event.title, details, count).joinToString(", ")
        isFocusable = true
        onCalendarClick(open)
    }
}

@Suppress("ViewConstructor", "DEPRECATION")
internal class KeyDates(private val host: Activity, private val style: CalendarStyle) : LinearLayout(host) {
    private var plan: YearPlan? = null
    private var source: List<CalendarEvent>? = null
    private var shown: Pair<CalendarEvent, String>? = null

    init {
        orientation = VERTICAL
        setPadding(0, 0, 0, host.dp(13))
    }

    fun bind(year: Int, events: List<CalendarEvent>) {
        if (source === events && plan?.year == year) return refreshTime()
        source = events
        val next = YearPlan(year, events)
        plan = next
        shown = null
        removeAllViews()
        visibility = if (next.hasEvents) VISIBLE else GONE
        if (!next.hasEvents) return
        val card = host.planCard(style)
        val inside = host.stack().apply {
            background = host.shape(style.surface, style.radius - 2)
            clipToOutline = true
        }
        val hasStars = next.stars.isNotEmpty()
        val title = host.getString(if (hasStars) R.string.key_dates else R.string.no_stars)
        val header = host.line().apply {
            id = R.id.key_dates
            setBackgroundColor(if (hasStars) style.tileTwo else style.surface)
            foreground = host.ripple(style, Color.TRANSPARENT, 10)
            minimumHeight = host.dp(49)
            setPadding(host.dp(11), host.dp(5), host.dp(11), host.dp(5))
            addView(host.planIcon(R.drawable.key_star, 25))
            val label = host.label(title, 17, style.ink, true)
            if (hasStars) {
                val count = next.stars.size.toString()
                val preview = host.label("", 14, style.ink).apply {
                    id = R.id.key_event
                    setSingleLine()
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }
                val info = host.line().apply {
                    addView(label)
                    addView(host.planTag(style, count, style.surface), LayoutParams(-2, -2).apply {
                        marginStart = host.dp(7)
                    })
                }
                if (resources.configuration.fontScale > 1.25f || resources.configuration.screenWidthDp < 350) {
                    grow(host.stack().apply { addView(info); below(preview, 3) }, 7)
                } else {
                    addView(info, LayoutParams(-2, -2).apply { marginStart = host.dp(7) })
                    grow(preview, 10)
                }
                addView(host.planIcon(R.drawable.month_next, 17, style.ink))
                onCalendarClick {
                    if (host is MainActivity && host.fragmentManager.findFragmentByTag(PlannerSheet.TAG) == null)
                        KeyDateSheet.new(year).show(host.fragmentManager, PlannerSheet.TAG)
                }
            } else {
                grow(label, 8)
                addView(host.planIcon(R.drawable.search_lens, 24, style.ink))
                contentDescription = title + ", " + host.getString(R.string.nav_search)
                onCalendarClick { (host as? MainActivity)?.switchTab(2) }
            }
            isFocusable = true
        }
        inside.addView(header)
        card.addView(inside)
        addView(card)
        refreshTime()
    }

    fun refreshTime() {
        val now = LocalDateTime.now()
        val next = plan?.focus(now) ?: return
        val key = next to host.countdown(next, now)
        if (key == shown) return
        shown = key
        val label = findViewById<android.widget.TextView>(R.id.key_event)
        label.text = next.title
        label.contentDescription = listOf(next.title, host.planDate(next.date), key.second).joinToString(", ")
        findViewById<View>(R.id.key_dates).contentDescription = host.getString(R.string.visible_scope,
            listOf(host.getString(R.string.key_dates), plan?.stars?.size, label.contentDescription).joinToString(", "))
    }
}

private class Timeline @JvmOverloads constructor(context: Context, style: CalendarStyle = context.currentCalendarStyle()) : LinearLayout(context) {
    private val connector = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = style.muted
        strokeWidth = context.dp(1).toFloat()
        pathEffect = DashPathEffect(floatArrayOf(context.dp(3).toFloat(), context.dp(3).toFloat()), 0f)
    }

    init {
        orientation = VERTICAL
        setWillNotDraw(false)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (childCount < 2) return
        val x = if (layoutDirection == LAYOUT_DIRECTION_RTL) width - context.dp(36) else context.dp(36)
        canvas.drawLine(x.toFloat(), getChildAt(0).height / 2f, x.toFloat(),
            height - getChildAt(childCount - 1).height / 2f, connector)
    }
}

@Suppress("DEPRECATION")
class KeyDateSheet : PlannerSheet() {
    override val heading = R.string.key_dates
    override val icon = R.drawable.key_star
    private var firstOpen = true
    private var rendered: List<Pair<CalendarEvent, String>>? = null

    override fun populate() {
        val now = LocalDateTime.now()
        val plan = YearPlan(arguments.getInt("year"), store.events)
        val list = plan.stars.map { it to host.countdown(it, now) }
        if (rendered == list) return
        rendered = list
        content.removeAllViews()
        if (list.isEmpty()) {
            content.below(host.label(getString(R.string.no_stars), 15, style.muted))
            return
        }
        val timeline = Timeline(host, style)
        val fills = listOf(style.tileOne, style.cover, style.tileTwo)
        val next = plan.focus(now)
        var target: View? = null
        plan.stars.forEachIndexed { index, event ->
            if (index > 0) timeline.separator(style)
            val row = host.keyRow(style, event, now, fills[index % fills.size]) {
                dismiss()
                host.openKeyDate(event)
            }
            if (event == next) target = row
            timeline.addView(row)
        }
        content.below(host.planCard(style).apply { addView(timeline) })
        if (firstOpen) {
            firstOpen = false
            target?.let { row -> scroll.post {
                if (row.isAttachedToWindow) scroll.scrollTo(0, row.top)
            } }
        }
    }

    companion object {
        fun new(year: Int) = KeyDateSheet().apply {
            arguments = android.os.Bundle().apply { putInt("year", year) }
        }
    }
}
