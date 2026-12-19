package com.peakcalendar.app

import android.animation.ValueAnimator
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.LinearLayout
import kotlin.math.roundToInt

internal const val DEFAULT_VIEW = "defaultView"
internal val calendarModes = listOf(CalendarMode.MONTH, CalendarMode.WEEK, CalendarMode.YEAR)
internal val CalendarMode.tabTitle get() = when (this) {
    CalendarMode.MONTH -> R.string.month_tab
    CalendarMode.WEEK -> R.string.week_tab
    CalendarMode.YEAR -> R.string.year_tab
}

internal fun SharedPreferences.defaultView(): CalendarMode {
    val saved = all[DEFAULT_VIEW]
    return calendarModes.firstOrNull { it.name == saved } ?: CalendarMode.MONTH
}

/** Animate the background only. The buttons and their accessibility focus stay in place. */
@Suppress("ViewConstructor")
internal class CalendarTabs(
    context: Context, private val style: CalendarStyle, initial: CalendarMode,
    availableWidth: Int, select: (CalendarMode) -> Unit
) : LinearLayout(context) {
    private val pill = context.shape(style.highlight, 17)
    private var position = calendarModes.indexOf(initial).toFloat()
    private var target = position.toInt()
    private var slide: ValueAnimator? = null
    private val inset = context.dp(2)

    init {
        background = context.shape(style.surface, 19, style.edge)
        setPadding(inset, inset, inset, inset)
        val ids = listOf(R.id.month_mode, R.id.week_mode, R.id.year_mode)
        val buttons = calendarModes.mapIndexed { index, mode ->
            Button(context).apply {
                id = ids[index]
                text = context.getString(mode.tabTitle)
                typeface = resources.getFont(R.font.dm_sans_medium)
                textSize = 14f
                isAllCaps = false
                setSingleLine()
                setHorizontallyScrolling(false)
                includeFontPadding = false
                stateListAnimator = null
                minWidth = 0
                minimumWidth = context.dp(48)
                minHeight = context.dp(48)
                backgroundTintList = null
                background = context.ripple(style, Color.TRANSPARENT, 17)
                setPadding(context.dp(5), context.dp(4), context.dp(5), context.dp(4))
                isSelected = mode == initial
                onCalendarClick { if (!isSelected) select(mode) }
                measure(0, 0)
            }
        }
        val wanted = maxOf(context.dp(58), buttons.maxOf { it.measuredWidth })
        val cell = minOf(wanted, (availableWidth - 2 * inset) / buttons.size)
        buttons.forEach {
            if (cell < wanted) it.setAutoSizeTextTypeUniformWithConfiguration(
                10, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            addView(it, cell, LayoutParams.WRAP_CONTENT)
        }
        move(position)
    }

    fun show(mode: CalendarMode) {
        val next = calendarModes.indexOf(mode)
        if (next == target) return
        target = next
        slide?.cancel()
        for (i in 0 until childCount) getChildAt(i).isSelected = i == next
        if (!isLaidOut || !context.motionAllowed()) return move(next.toFloat())
        slide = ValueAnimator.ofFloat(position, next.toFloat()).apply {
            duration = 240
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { move(it.animatedValue as Float) }
            start()
        }
    }

    private fun move(value: Float) {
        position = value
        for (i in 0 until childCount) {
            val color = if (i == value.roundToInt()) style.onHighlight else style.ink
            (getChildAt(i) as Button).let { if (it.currentTextColor != color) it.setTextColor(color) }
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cell = getChildAt(0).width
        val offset = if (layoutDirection == View.LAYOUT_DIRECTION_RTL) childCount - 1 - position else position
        val left = inset + (cell * offset).roundToInt()
        pill.setBounds(left, inset, left + cell, height - inset)
        pill.draw(canvas)
    }

    override fun onDetachedFromWindow() {
        slide?.cancel()
        move(target.toFloat())
        super.onDetachedFromWindow()
    }
}
