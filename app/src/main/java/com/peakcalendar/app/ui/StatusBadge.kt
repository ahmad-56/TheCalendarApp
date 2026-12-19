package com.peakcalendar.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.view.View

/** Keep the shape independent of font glyphs, especially at large text sizes. */
internal class StatusBadge(context: Context) : View(context) {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        style = Paint.Style.STROKE
        strokeWidth = 2.8f
    }
    private val check = PathMeasure(Path().apply {
        moveTo(7f, 15f)
        lineTo(13f, 21f)
        lineTo(23f, 9f)
    }, false)
    private val segment = Path()
    private var success = false
    private var deletion = false
    private var pending = false
    private var progress = 1f
    private var trace: ValueAnimator? = null

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    fun bind(style: CalendarStyle, saved: Boolean, deleted: Boolean = false, animate: Boolean = true, busy: Boolean = false) {
        finish()
        ink.color = style.ink
        success = saved
        deletion = deleted
        pending = busy
        if (saved && animate && context.motionAllowed()) {
            progress = 0f
            trace = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 270
                addUpdateListener {
                    progress = it.animatedFraction
                    invalidate()
                }
                start()
            }
        }
        invalidate()
    }

    fun finish() {
        trace?.cancel()
        trace = null
        progress = 1f
        invalidate()
    }

    override fun onDetachedFromWindow() {
        finish()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val saved = canvas.save()
        canvas.scale(width / 30f, height / 30f)
        when {
            success -> {
                segment.rewind()
                check.getSegment(0f, progress * check.length, segment, true)
                canvas.drawPath(segment, ink)
            }
            pending -> for (x in 9..21 step 6) canvas.drawPoint(x.toFloat(), 15f, ink)
            deletion -> canvas.drawLine(9f, 15f, 21f, 15f, ink)
            else -> {
                canvas.drawLine(15f, 8f, 15f, 17f, ink)
                canvas.drawPoint(15f, 22f, ink)
            }
        }
        canvas.restoreToCount(saved)
    }
}
