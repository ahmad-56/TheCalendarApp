package com.peakcalendar.app

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

/** Draw all placeholder shapes in one view while the first local event query runs. */
internal class CalendarSkeleton(context: Context, private val palette: CalendarStyle, private val mode: CalendarMode) : View(context) {
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = resources.displayMetrics.density
    private val fontScale = resources.configuration.fontScale.coerceAtLeast(1f)
    private val coverHeight = 148f * fontScale
    private val rows = if (mode == CalendarMode.WEEK) 1 else 5
    private val gridTop = coverHeight + 72f
    private val gridHeight = if (mode == CalendarMode.YEAR) 226f else 40f + rows * 48f * fontScale
    private val pulse = ObjectAnimator.ofFloat(this, ALPHA, 1f, .58f).apply {
        duration = 900
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
    }

    init {
        contentDescription = context.getString(R.string.calendar_loading)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec),
            resolveSize(((gridTop + gridHeight + 116f) * density).toInt(), heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        val save = canvas.save()
        canvas.scale(density, density)
        val w = width / density
        if (layoutDirection == LAYOUT_DIRECTION_RTL) {
            canvas.translate(w, 0f)
            canvas.scale(-1f, 1f)
        }
        fun block(x: Float, y: Float, right: Float, bottom: Float, color: Int, radius: Float = 8f) {
            brush.color = color
            canvas.drawRoundRect(x, y, right, bottom, radius, radius, brush)
        }
        block(0f, 0f, w, coverHeight, palette.cover, palette.radius.toFloat())
        block(16f, 18f, w * .24f, 35f, palette.surface)
        block(16f, 47f, w * .55f, 75f, palette.surface)
        block(0f, coverHeight + 12f, w * .48f, gridTop - 12f, palette.rule, 18f)
        block(w * .64f, coverHeight + 12f, w, gridTop - 12f, palette.rule, 18f)
        if (mode == CalendarMode.YEAR) {
            for (row in 0..1) for (col in 0..1) {
                val x = col * (w + 8f) / 2
                val y = gridTop + row * 116f
                block(x, y, x + (w - 8f) / 2, y + 108f, palette.rule)
            }
        } else {
            block(0f, gridTop, w, gridTop + gridHeight, palette.surface, palette.radius.toFloat())
            val cellWidth = (w - 12f) / 7
            for (col in 0..6) {
                val x = 6f + col * cellWidth
                block(x + cellWidth * .22f, gridTop + 14f, x + cellWidth * .78f, gridTop + 21f, palette.rule)
                for (row in 0 until rows) {
                    val y = gridTop + 37f + row * 48f * fontScale
                    block(x + 3f, y + 3f, x + cellWidth - 3f, y + 48f * fontScale - 4f, palette.rule)
                }
            }
        }
        val cards = gridTop + gridHeight + 12f
        if (mode == CalendarMode.WEEK) {
            block(0f, cards, w, cards + 96f, palette.surface, palette.radius.toFloat())
            block(14f, cards + 14f, w * .38f, cards + 26f, palette.rule)
            block(14f, cards + 42f, w - 14f, cards + 78f, palette.rule)
        } else {
            block(0f, cards, (w - 8f) / 2, cards + 96f, palette.rule)
            block((w + 8f) / 2, cards, w, cards + 96f, palette.rule)
        }
        canvas.restoreToCount(save)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible && ValueAnimator.areAnimatorsEnabled()) {
            if (!pulse.isStarted) pulse.start()
        } else {
            pulse.cancel()
            alpha = 1f
        }
    }

    override fun onDetachedFromWindow() {
        pulse.cancel()
        super.onDetachedFromWindow()
    }
}
