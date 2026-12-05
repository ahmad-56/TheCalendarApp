package com.peakcalendar.app

import android.animation.ValueAnimator
import android.content.Context
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.accessibility.AccessibilityManager
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import java.time.LocalDate

/** Keep one focusable action above the grid while its non-modal preview slides in and out. */
internal class DayEventSummary(context: Context, private val style: CalendarStyle, openDay: (LocalDate) -> Unit) :
    FrameLayout(context) {
    private val dateLabel = context.label("", 15, style.ink, true)
    private val countBadge = context.label("", 14, style.onHighlight, true)
    private val previewTitle = context.label("", 15, style.ink, true)
    private val previewDetail = context.label("", 13, style.ink)
    private val resting = row(style.surface)
    private val popup = row(style.cover)
    private val hide = Runnable { hidePreview() }
    private var day: LocalDate? = null
    private var entries: List<CalendarEvent> = emptyList()

    private fun row(fill: Int) = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.dp(54)
        setPadding(context.dp(12), context.dp(6), context.dp(10), context.dp(6))
        background = context.shape(fill, style.controlRadius, style.edge)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }

    private fun LinearLayout.arrow() {
        addView(ImageView(context).apply {
            setImageResource(R.drawable.month_next)
            setColorFilter(style.ink)
        }, LinearLayout.LayoutParams(context.dp(18), context.dp(18)).apply { marginStart = context.dp(5) })
    }

    init {
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        foreground = context.ripple(style, android.graphics.Color.TRANSPARENT, style.controlRadius)
        resting.apply {
            addView(dateLabel, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = context.dp(8) })
            addView(countBadge.apply {
                background = context.shape(style.highlight, style.controlRadius)
                setPadding(context.dp(9), context.dp(4), context.dp(9), context.dp(4))
            })
            arrow()
        }
        addView(resting, -1, -2)
        popup.apply {
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(previewTitle)
                addView(previewDetail.apply {
                    setSingleLine()
                    ellipsize = TextUtils.TruncateAt.END
                })
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = context.dp(6) })
            arrow()
            visibility = INVISIBLE
        }
        // Both layers participate in measurement, so the dates stay still under the user's finger.
        addView(popup, -1, -1)
        onCalendarClick { day?.let(openDay) }
    }

    override fun getAccessibilityClassName(): CharSequence = Button::class.java.name

    fun bind(selected: LocalDate, events: List<CalendarEvent>) {
        if (selected == day && entries == events) return
        day = selected
        entries = events
        val date = context.calendarDate(selected)
        val count = resources.getQuantityString(R.plurals.event_count, events.size, events.size)
        val action = context.getString(R.string.view_day_agenda)
        dateLabel.text = date
        countBadge.text = count
        previewTitle.text = context.getString(R.string.day_event_preview, count, date)
        val first = events.firstOrNull()
        val line = first?.let { event ->
            val whenText = when {
                event.start == null -> context.getString(R.string.all_day)
                event.date < selected -> context.getString(R.string.ongoing_event)
                else -> context.timeLabel(event.start)
            }
            context.getString(R.string.day_event_preview, whenText, event.title)
        }
        previewDetail.text = line ?: context.getString(R.string.no_events)
        contentDescription = listOfNotNull(date, count, line, action).joinToString(", ")
        preview()
    }

    fun preview() {
        removeCallbacks(hide)
        // Keep a single count visible. Further taps replace its text in place.
        if (popup.visibility != VISIBLE) {
            resting.visibility = INVISIBLE
            popup.visibility = VISIBLE
            if (ValueAnimator.areAnimatorsEnabled()) {
                popup.translationY = -context.dp(6).toFloat()
                popup.animate().translationY(0f).setDuration(160).setInterpolator(DecelerateInterpolator()).start()
            }
        }
        val manager = context.getSystemService(AccessibilityManager::class.java)
        val timeout = if (Build.VERSION.SDK_INT >= 29) manager.getRecommendedTimeoutMillis(5500,
            AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS) else 5500
        postDelayed(hide, timeout.toLong())
    }

    private fun hidePreview() {
        popup.animate().cancel()
        popup.translationY = 0f
        popup.visibility = INVISIBLE
        resting.visibility = VISIBLE
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(hide)
        hidePreview()
        super.onDetachedFromWindow()
    }
}
