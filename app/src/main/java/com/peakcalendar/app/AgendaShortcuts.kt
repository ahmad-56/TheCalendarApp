package com.peakcalendar.app

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import java.text.NumberFormat
import java.time.LocalDate
import kotlin.math.ceil

/** Each badge counts the same inclusive dates as the corresponding agenda tab. */
@android.annotation.SuppressLint("ViewConstructor")
internal class AgendaShortcuts(private val host: Activity, private val style: CalendarStyle) : LinearLayout(host) {
    private val gap = host.dp(10)
    private val number = NumberFormat.getIntegerInstance(resources.configuration.locales[0])
    private val todayButton = DayButton(0, R.string.today, style.tileOne, R.id.upcoming_events_button)
    private val tomorrowButton = DayButton(1, R.string.tomorrow, style.tileTwo, R.id.tomorrow_events_button)
    private var previousDay: LocalDate? = null
    private var previousEvents: List<CalendarEvent>? = null

    init {
        addView(todayButton, LayoutParams(0, -2, 1f))
        addView(Space(host), gap, gap)
        addView(tomorrowButton, LayoutParams(0, -2, 1f))
    }

    fun bind(today: LocalDate, events: List<CalendarEvent>) {
        if (today == previousDay && events === previousEvents) return
        previousDay = today
        previousEvents = events
        val counts = events.countsByDay(today, today.plusDays(1))
        todayButton.bind(counts[0])
        tomorrowButton.bind(counts[1])
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val stack = width < gap + 2 * maxOf(todayButton.desiredWidth(), tomorrowButton.desiredWidth())
        if (stack != (orientation == VERTICAL)) {
            orientation = if (stack) VERTICAL else HORIZONTAL
            for (button in listOf(todayButton, tomorrowButton)) {
                val params = button.layoutParams as LayoutParams
                params.width = if (stack) LayoutParams.MATCH_PARENT else 0
                params.weight = if (stack) 0f else 1f
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private inner class DayButton(offset: Long, title: Int, fill: Int, viewId: Int) : LinearLayout(host) {
        private val label = host.label(host.getString(title), 15, style.ink, true)
        private val badge = host.label("", 14, style.ink, true).apply {
            minimumWidth = host.dp(25)
            minimumHeight = host.dp(25)
            gravity = Gravity.CENTER
            setPadding(host.dp(5), 0, host.dp(5), 0)
            background = host.shape(style.surface, 16)
        }
        private val chevron = host.dp(18)
        private val inset = host.dp(5)

        init {
            id = viewId
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = host.dp(54)
            setPadding(host.dp(13), host.dp(8), host.dp(9), host.dp(10))
            background = host.panel(style, fill, style.controlRadius, 2)
            foreground = host.ripple(style, android.graphics.Color.TRANSPARENT, style.controlRadius)
            isFocusable = true
            addView(label, LayoutParams(0, -2, 1f).apply { marginEnd = inset })
            addView(badge)
            addView(ImageView(host).apply {
                setImageResource(R.drawable.month_next)
                setColorFilter(style.ink)
            }, chevron, chevron)
            for (i in 0 until childCount) getChildAt(i).importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            useAgendaPress()
            onCalendarClick { DayAgendaDialog.open(host, LocalDate.now().plusDays(offset), style) }
        }

        fun bind(count: Int) {
            badge.swapText(number.format(count), number = true)
            contentDescription = host.getString(R.string.day_agenda_count, label.text,
                resources.getQuantityString(R.plurals.event_count, count, count))
        }

        fun desiredWidth(): Int {
            val text = ceil(label.paint.measureText(label.text.toString())).toInt()
            val digits = ceil(badge.paint.measureText(badge.text.toString())).toInt()
            return paddingStart + text + inset + maxOf(badge.minimumWidth, digits + badge.paddingStart +
                badge.paddingEnd) + chevron + paddingEnd
        }

        override fun getAccessibilityClassName(): CharSequence = android.widget.Button::class.java.name
    }
}
