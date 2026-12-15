package com.peakcalendar.app

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

internal fun android.content.res.Configuration.coverHeight(split: Boolean, mode: CalendarMode) = when {
    split && mode == CalendarMode.WEEK -> (screenHeightDp / 6).coerceIn(66, 108)
    split -> (screenHeightDp / 4).coerceIn(76, 112)
    else -> (screenHeightDp / 8).coerceIn(86, 116)
}

/** Draw all placeholder shapes in one view while the first local event query runs. */
internal class CalendarSkeleton(context: Context, private val palette: CalendarStyle, private val mode: CalendarMode) : View(context) {
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = resources.displayMetrics.density
    private val fontScale = resources.configuration.fontScale.coerceAtLeast(1f)
    private val split = mode != CalendarMode.YEAR &&
        resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    private val coverHeight = resources.configuration.coverHeight(split, mode) * fontScale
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
            resolveSize(((gridTop + gridHeight + (if (split) 0f else 182f)) * density).toInt(), heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        val save = canvas.save()
        canvas.scale(density, density)
        val available = width / density
        val w = if (split) minOf(resources.configuration.smallestScreenWidthDp - 32f, (available - 14f) * .53f)
            else available
        if (layoutDirection == LAYOUT_DIRECTION_RTL) {
            canvas.translate(available, 0f)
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
        fun shortcuts(left: Float, top: Float, right: Float, height: Float = 54f) {
            val center = (left + right) / 2
            block(left, top, center - 4f, top + height, palette.rule)
            block(center + 4f, top, right, top + height, palette.rule)
        }
        if (mode == CalendarMode.YEAR) {
            block(0f, gridTop, w, gridTop + 48f, palette.surface)
            block(0f, gridTop + 60f, w, gridTop + 114f, palette.rule)
            for (row in 0..1) for (col in 0..1) {
                val x = col * (w + 8f) / 2
                val y = gridTop + 124f + row * 116f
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
        if (mode != CalendarMode.YEAR) {
            val x = if (split) w + 14f else 0f
            val y = if (split) 0f else gridTop + gridHeight + 10f
            if (mode == CalendarMode.MONTH) {
                block(x, y + 14f, x + (available - x) * .38f, y + 30f, palette.rule)
                block(available - 104f, y, available, y + 42f, palette.rule)
                shortcuts(x, y + 56f, available, 110f)
            } else {
                block(x, y, available, y + 54f, palette.rule)
                block(x, y + 62f, available, y + 158f, palette.surface, palette.radius.toFloat())
                block(x + 14f, y + 76f, x + (available - x) * .38f, y + 88f, palette.rule)
                block(x + 14f, y + 104f, available - 14f, y + 140f, palette.rule)
            }
        }
        canvas.restoreToCount(save)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible && context.motionAllowed()) {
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
