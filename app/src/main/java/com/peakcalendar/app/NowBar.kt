package com.peakcalendar.app

import android.app.Activity
import android.animation.ValueAnimator
import android.view.animation.PathInterpolator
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

// An event with an explicit end owns its slot until that instant, even across midnight.
internal fun List<CalendarEvent>.liveAt(now: Instant, zone: ZoneId): TimedStart? {
    val today = now.atZone(zone).toLocalDate()
    return asSequence().filter { it.start != null && it.end != null && it.occursOn(today) }
        .map { TimedStart(it, it.date.atTime(it.start).atZone(zone).toInstant()) }
        .filter { it.instant <= now && it.event.endDate.atTime(it.event.end).atZone(zone).toInstant() > now }
        .minWithOrNull(compareBy<TimedStart> { it.instant }.thenByDescending { it.event.starred }.thenBy { it.event.id })
}

internal class NowBar(private val host: Activity) : LinearLayout(host) {
    companion object { const val PREFERENCE = "showLiveEvents" }
    private val dial = EventDial(host)
    private val timing = host.label("", 12, 0)
    private val title = host.label("", 15, 0, true)
    private val arrow = host.label("⌃", 18, 0, true)
    private var events: List<CalendarEvent> = emptyList()
    private var palette: CalendarStyle? = null
    private var current: CalendarEvent? = null
    private var banner: LiveEventBanner? = null
    private var flight: ValueAnimator? = null
    private var glow: BannerGlow? = null
    private var docked = false
    private var waiting = false
    private val transfer = Runnable { flyToBanner() }
    private val tick = Runnable { refresh() }

    init {
        id = R.id.now_bar
        visibility = GONE
        gravity = Gravity.CENTER_VERTICAL
        val margin = host.dp(14)
        layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, -2).apply {
            setMargins(margin, host.dp(2), margin, host.dp(6))
        }
        minimumHeight = host.dp(48)
        setPadding(host.dp(11), 0, host.dp(2), 0)
        addView(dial, host.dp(29), host.dp(29))
        addView(LinearLayout(host).apply {
            orientation = VERTICAL
            setPadding(0, host.dp(4), 0, host.dp(4))
            addView(timing)
            addView(title.apply {
                maxWidth = host.dp(196)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
        }, LayoutParams(-2, -2, 1f).apply { marginStart = host.dp(8) })
        addView(arrow.apply {
            gravity = Gravity.CENTER
            contentDescription = host.getString(R.string.your_agenda)
            isFocusable = true
            onCalendarClick { openAgenda() }
        }, host.dp(48), host.dp(48))
        isFocusable = true
        onCalendarClick { edit() }
    }

    private fun edit() {
        current?.let { (host as? MainActivity)?.editEventOn(it.date, it) }
    }

    private fun openAgenda() {
        current?.let { DayAgendaDialog.open(host, it.date, requireNotNull(palette)) }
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
                    return arrow.performClick()
                }
            }
        }
        return super.onTouchEvent(event)
    }

    fun bind(entries: List<CalendarEvent>, style: CalendarStyle, target: LiveEventBanner? = null) {
        if (banner !== target) {
            cancelTransfer()
            banner?.reveal(0f)
            banner = target
            docked = false
        }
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
        removeCallbacks(tick)
        val style = palette ?: return
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val enabled = host.getSharedPreferences("appearance", 0).getBoolean(PREFERENCE, true)
        val live = if (enabled) events.liveAt(now, zone) else null
        val next = live ?: if (enabled) events.nextTimedStart(now, zone) else null
        if (next == null || (live == null && !next.inWindow(now))) {
            cancelTransfer()
            docked = false
            banner?.reveal(0f)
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
        val changed = event.id != current?.id
        current = event
        val whenText = if (live != null) resources.getString(R.string.agenda_ends_at, host.timeLabel(requireNotNull(event.end)))
            else resources.getString(R.string.starts_in_minutes, minutes, host.timeLabel(requireNotNull(event.start)))
        timing.swapText(whenText, number = true)
        title.swapText(host.eventTitle(event))
        dial.bind(event.start, style.sun, android.graphics.Color.rgb(45, 38, 42), false)
        contentDescription = listOf(timing.text, title.text, resources.getString(R.string.edit_event)).joinToString(", ")
        banner?.bind(event, if (live == null) minutes else null, ::edit, ::openAgenda)
        when {
            live != null -> place(banner?.inView() == true)
            changed && host.motionAllowed() -> {
                place(false)
                alpha = 0f
                translationY = host.dp(64).toFloat()
                animate().alpha(1f).translationY(0f).setDuration(270)
                    .setInterpolator(PathInterpolator(.16f, 1f, .3f, 1f)).start()
                if (banner != null) {
                    waiting = true
                    postDelayed(transfer, 1050)
                }
            }
            !waiting && flight == null -> place(banner?.inView() == true)
        }
        val delay = if (live == null) ms - (minutes - 1) * 60_000 else
            Duration.between(now, event.endDate.atTime(event.end).atZone(zone).toInstant()).toMillis()
        postDelayed(tick, delay.coerceAtLeast(1L))
    }

    private fun cancelTransfer() {
        removeCallbacks(transfer)
        waiting = false
        flight?.cancel()
        flight = null
        glow?.clear()
        glow = null
        animate().cancel()
        scaleX = 1f
        scaleY = 1f
        translationX = 0f
        translationY = 0f
        alpha = 1f
    }

    private fun place(inBanner: Boolean) {
        cancelTransfer()
        docked = inBanner
        banner?.reveal(if (docked) 1f else 0f)
        visibility = if (docked) GONE else VISIBLE
    }

    fun viewportChanged() {
        if (current == null || banner == null || waiting) return
        val visible = banner?.inView() == true
        if (flight != null && visible) return
        if (visible != docked || flight != null) place(visible)
    }

    private fun flyToBanner() {
        waiting = false
        val target = banner ?: return
        if (!target.inView() || !isShown) return
        if (!host.motionAllowed()) return place(true)
        val origin = IntArray(2)
        val destination = IntArray(2)
        getLocationInWindow(origin)
        target.getLocationInWindow(destination)
        val startX = origin[0] + width / 2f
        val startY = origin[1] + height / 2f
        val dx = destination[0] + target.width / 2f - startX
        val dy = destination[1] + target.height / 2f - startY
        val rise = PathInterpolator(.43f, .02f, .26f, 1f)
        val bloom = PathInterpolator(.19f, 1f, .39f, 1f)
        glow = BannerGlow(host.findViewById(R.id.calendar_page), requireNotNull(palette))
        flight = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1150
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener {
                val fraction = it.animatedValue as Float
                val position = rise.getInterpolation((fraction / .78f).coerceAtMost(1f))
                val land = ((fraction - .62f) / .38f).coerceIn(0f, 1f)
                val expand = bloom.getInterpolation(land)
                translationX = dx * position
                translationY = dy * position
                scaleX = 1f - .34f * position
                scaleY = 1f - .22f * position
                alpha = 1f - expand
                glow?.trace(startX + translationX, startY + translationY, position, land)
                target.reveal(expand)
                if (fraction >= 1f) {
                    flight = null
                    place(true)
                }
            }
            start()
        }
    }

    fun pause() {
        removeCallbacks(tick)
        cancelTransfer()
        banner?.reveal(if (docked) 1f else 0f)
    }
    override fun onDetachedFromWindow() {
        pause()
        super.onDetachedFromWindow()
    }
}
