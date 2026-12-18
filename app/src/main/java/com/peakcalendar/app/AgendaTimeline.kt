package com.peakcalendar.app

import android.animation.ArgbEvaluator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import java.time.LocalDate
import kotlin.math.roundToInt

/** Draw the moving selection behind the labels so their touch targets stay still. */
@Suppress("ViewConstructor")
internal class AgendaTabs(context: Context, private val style: CalendarStyle, select: (Int) -> Unit) :
    LinearLayout(context) {
    private val base = context.shape(style.surface, 11, style.edge)
    private val selected = context.panel(style, style.tileOne, 11, 2)
    private val face = selected.getDrawable(1) as GradientDrawable
    private val blend = ArgbEvaluator()
    val buttons = (0..1).map { index -> AgendaTab(context, style, index) { select(index) } }
    var position = 0f
        set(value) {
            field = value
            face.setColor(blend.evaluate(value, style.tileOne, style.tileTwo) as Int)
            invalidate()
        }

    init {
        setPadding(0, context.dp(6), 0, 0)
        buttons.forEachIndexed { i, tab ->
            addView(tab, LayoutParams(0, -1, 1f).apply { marginStart = context.dp(i * 8) })
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        val a = buttons.first()
        val b = buttons.last()
        for (tab in buttons) {
            base.setBounds(tab.left, tab.top, tab.right, tab.bottom)
            base.draw(canvas)
        }
        fun between(first: Int, second: Int) = (first + (second - first) * position).roundToInt()
        selected.setBounds(between(a.left, b.left), a.top, between(a.right, b.right), a.bottom)
        selected.draw(canvas)
        super.dispatchDraw(canvas)
    }
}

@Suppress("ViewConstructor")
internal class AgendaTab(context: Context, private val style: CalendarStyle, private val index: Int,
                         select: () -> Unit) : LinearLayout(context) {
    private val label = context.label("", 15, style.ink, true)
    private val badge = context.label("", 12, style.ink, true).apply {
        minimumWidth = context.dp(22)
        minimumHeight = minimumWidth
        gravity = Gravity.CENTER
        setPadding(context.dp(4), 0, context.dp(4), 0)
    }

    init {
        id = if (index == 0) R.id.agenda_first_tab else R.id.agenda_second_tab
        gravity = Gravity.CENTER
        minimumHeight = context.dp(48)
        setPadding(context.dp(6), context.dp(6), context.dp(8), context.dp(8))
        isFocusable = true
        label.gravity = Gravity.CENTER
        label.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        badge.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(label)
        addView(badge, LayoutParams(-2, -2))
        useAgendaPress()
        onCalendarClick(select)
    }

    fun bind(name: String, count: Int?, selected: Boolean) {
        label.text = name
        isSelected = selected
        badge.background = context.shape(if (selected) style.surface else style.paper, 22)
        badge.visibility = if (count == null) GONE else VISIBLE
        badge.text = count?.let { String.format(resources.configuration.locales[0], "%d", it) }
        contentDescription = if (count == null) name else
            context.getString(R.string.day_agenda_count, name, resources.getQuantityString(R.plurals.event_count, count, count))
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val badgeWidth = maxOf(badge.minimumWidth.toFloat(),
            badge.paint.measureText(badge.text.toString()) + badge.paddingLeft + badge.paddingRight)
        val gap = context.dp(7)
        val stack = label.paint.measureText(label.text.toString()) + badgeWidth + gap >
            MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        orientation = if (stack) VERTICAL else HORIZONTAL
        label.setPaddingRelative(0, 0, if (stack) 0 else gap, if (stack) context.dp(3) else 0)
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
}

internal fun Context.agendaTimeline(style: CalendarStyle, day: LocalDate, events: List<CalendarEvent>,
                                    open: (CalendarEvent) -> Unit): LinearLayout {
    val config = resources.configuration
    // At large font sizes move the time inside the card, keeping every marker on one axis.
    val timeWidth = when {
        config.fontScale > 1.25f || config.screenWidthDp < 340 -> 0
        config.fontScale > 1.05f -> 61
        else -> 50
    }
    val list = Timeline(this, style, timeWidth + 16)
    events.forEachIndexed { i, event ->
        val time = agendaTime(event, day)
        val row = line().apply {
            if (timeWidth > 0) {
                val split = if (event.start == null) listOf(time) else time.split(' ', limit = 2)
                addView(stack().apply {
                    addView(label(split[0], 14, style.ink, true).apply {
                        gravity = Gravity.END
                        fontFeatureSettings = "tnum"
                    })
                    if (split.size == 2) addView(label(split[1], 12, style.muted).apply { gravity = Gravity.END })
                }, dp(timeWidth), -2)
            }
            addView(View(context).apply { background = shape(event.displayColor, 8, style.edge) },
                LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginStart = dp(8) })
            grow(stack().apply {
                minimumHeight = dp(72)
                gravity = Gravity.CENTER_VERTICAL
                background = panel(style, if (event.starred) style.starSurface else style.surface, 12, 2)
                foreground = ripple(style, Color.TRANSPARENT, 12)
                isDuplicateParentStateEnabled = true
                setPadding(dp(14), dp(12), dp(16), dp(14))
                if (timeWidth == 0) addView(label(time, 14, style.muted, true))
                addView(label(eventTitle(event), 16, style.ink, true))
                if (event.location.isNotBlank()) below(label(event.location, 13, style.muted), 2)
                if (event.prepNote.isNotBlank()) below(label(event.prepNote, 13, style.ink), 5)
            }, 8)
            contentDescription = listOf(event.agendaTitle, time, event.location, event.prepNote)
                .filter { it.isNotBlank() }.joinToString(", ")
            isFocusable = true
            onCalendarClick { open(event) }
            previewOnHold(event)
        }
        list.below(row, if (i == 0) 0 else 9)
    }
    return list
}
