package com.peakcalendar.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.view.Gravity
import android.view.animation.LinearInterpolator
import android.widget.TextView
import android.widget.LinearLayout

/** Draw the gold sweep behind the title, cursor and star with no extra touch layer. */
@Suppress("ViewConstructor")
internal class EventTitleRow(context: Context, style: CalendarStyle, private val title: TextView) :
    LinearLayout(context) {
    private val field = title.background
    private val starredField = context.shape(style.starSurface, style.controlRadius, style.starAccent)
    private var starred = false
    private val radius = context.dp(style.controlRadius).toFloat()
    private val matrix = Matrix()
    private val band = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, 0f, 1f, .18f, intArrayOf(
            0x00ffbd25, 0x72ffbe24, 0xc4ffe38b.toInt(), 0x72ffbe24, 0x00ffbd25
        ), null, Shader.TileMode.CLAMP)
        if (style.dark) alpha = 135
    }
    private val sweep = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 620
        interpolator = LinearInterpolator()
        addUpdateListener { invalidate() }
    }
    val isShimmering get() = sweep.isRunning

    init {
        gravity = Gravity.CENTER_VERTICAL
        title.background = null
        addView(title, LayoutParams(0, -2, 1f))
    }

    fun onStarChanged(starred: Boolean, animate: Boolean = true) {
        this.starred = starred
        sweep.cancel()
        if (starred && animate && context.motionAllowed()) sweep.start()
        invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (starred) {
            starredField.setBounds(0, 0, width, height)
            starredField.draw(canvas)
        } else {
            field.setBounds(title.left, title.top, title.right, title.bottom)
            field.draw(canvas)
        }
        if (isShimmering) {
            val span = width * .56f
            val left = (width + span + height) * sweep.animatedFraction - span
            matrix.setScale(span, span)
            matrix.postTranslate(left, 0f)
            band.shader.setLocalMatrix(matrix)
            val save = canvas.save()
            if (layoutDirection == LAYOUT_DIRECTION_RTL) canvas.scale(-1f, 1f, width / 2f, 0f)
            canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, band)
            canvas.restoreToCount(save)
        }
        super.dispatchDraw(canvas)
    }

    override fun onDetachedFromWindow() {
        sweep.cancel()
        super.onDetachedFromWindow()
    }
}
