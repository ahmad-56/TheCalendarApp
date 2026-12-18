package com.peakcalendar.app

import android.app.Activity
import android.view.MotionEvent
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

internal data class TimedStart(val event: CalendarEvent, val instant: Instant) {
    fun remainingMillis(now: Instant) = Duration.between(now, instant).toMillis()
    fun inWindow(now: Instant) = instant > now && instant <= now.plusSeconds(20 * 60)
}

internal fun List<CalendarEvent>.nextTimedStart(now: Instant, zone: ZoneId): TimedStart? {
    val today = now.atZone(zone).toLocalDate()
    val tomorrow = today.plusDays(1)
    return asSequence().filter { it.start != null && (it.date == today || it.date == tomorrow) }
        .map { TimedStart(it, it.date.atTime(it.start).atZone(zone).toInstant()) }
        .filter { it.instant > now }
        .minWithOrNull(compareBy<TimedStart> { it.instant }.thenByDescending { it.event.starred }.thenBy { it.event.id })
}

internal class NowBar(private val host: Activity) : LinearLayout(host) {
    private val dial = EventDial(host)
    private val timing = host.label("", 13, 0)
    private val title = host.label("", 17, 0, true)
    private val arrow = host.label("⌃", 20, 0, true)
    private var events: List<CalendarEvent> = emptyList()
    private var palette: CalendarStyle? = null
    private var current: CalendarEvent? = null
    private val tick = Runnable { refresh() }

    init {
        id = R.id.now_bar
        visibility = GONE
        gravity = Gravity.CENTER_VERTICAL
        val margin = host.dp(14)
        val width = minOf(resources.displayMetrics.widthPixels - 2 * margin, host.dp(750))
        layoutParams = LayoutParams(width, -2).apply { setMargins(margin, host.dp(4), margin, host.dp(8)) }
        minimumHeight = host.dp(65)
        setPadding(margin, host.dp(8), margin, host.dp(8))
        addView(dial, host.dp(39), host.dp(39))
        addView(LinearLayout(host).apply {
            orientation = VERTICAL
            addView(timing)
            addView(title.apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
        }, LayoutParams(0, -2, 1f).apply { marginStart = host.dp(12); marginEnd = host.dp(8) })
        addView(arrow)
        isFocusable = true
        onCalendarClick { current?.let { DayAgendaDialog.open(host, it.date, requireNotNull(palette)) } }
    }

    private var pressY = 0f
    private var pressX = 0f
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { pressY = event.rawY; pressX = event.rawX }
            MotionEvent.ACTION_UP -> {
                val rise = pressY - event.rawY
                if (rise > host.dp(28) && rise > kotlin.math.abs(pressX - event.rawX)) {
                    isPressed = false
                    return performClick()
                }
            }
        }
        return super.onTouchEvent(event)
    }

    fun bind(entries: List<CalendarEvent>, style: CalendarStyle) {
        events = entries
        if (palette != style) {
            palette = style
            background = null
            title.setTextColor(style.ink)
            timing.setTextColor(style.muted)
            arrow.setTextColor(style.ink)
        }
        refresh()
    }

    private fun refresh() {
        pause()
        val style = palette ?: return
        val now = Instant.now()
        val next = events.nextTimedStart(now, ZoneId.systemDefault())
        if (next == null || !next.inWindow(now)) {
            visibility = GONE
            current = null
            if (next != null) postDelayed(tick, (next.remainingMillis(now) - 1_200_000).coerceAtLeast(1))
            return
        }
        val event = next.event
        val ms = next.remainingMillis(now).coerceAtLeast(1)
        val minutes = (ms + 59_999) / 60_000
        if (background == null || current?.starred != event.starred) {
            background = host.ripple(style, if (event.starred) style.starSurface else style.surface, 24, style.edge)
        }
        current = event
        timing.swapText(resources.getString(R.string.starts_in_minutes, minutes,
            host.timeLabel(requireNotNull(event.start))), number = true)
        title.swapText(host.eventTitle(event))
        dial.bind(event.start, style.sun, android.graphics.Color.rgb(45, 38, 42), false)
        contentDescription = listOf(timing.text, title.text, resources.getString(R.string.your_agenda)).joinToString(", ")
        val entering = visibility != View.VISIBLE
        visibility = VISIBLE
        if (entering && host.motionAllowed()) revealAgenda()
        postDelayed(tick, ms - (minutes - 1) * 60_000)
    }

    fun pause() { removeCallbacks(tick) }
    override fun onDetachedFromWindow() {
        pause()
        super.onDetachedFromWindow()
    }
}
