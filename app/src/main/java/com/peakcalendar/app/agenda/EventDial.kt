package com.peakcalendar.app

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.StateListAnimator
import android.animation.TimeInterpolator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/** Unit-mass spring using the alarm-card entrance tuning from Expressive Clock. */
private class AgendaSpring(stiffness: Double, private val damping: Double, val millis: Long) : TimeInterpolator {
    private val frequency = sqrt(stiffness)
    private val damped = frequency * sqrt(1 - damping * damping)
    override fun getInterpolation(input: Float): Float {
        if (input >= 1f) return 1f
        val t = input * millis / 1000.0
        val envelope = exp(-damping * frequency * t)
        return (1 - envelope * (cos(damped * t) + damping * frequency / damped * sin(damped * t))).toFloat()
    }
}

private val entrance = AgendaSpring(380.0, .78, 420)
private val press = AgendaSpring(550.0, .82, 180)

internal fun View.revealAgenda() {
    animate().cancel()
    if (!context.motionAllowed()) {
        scaleX = 1f
        scaleY = 1f
        translationY = 0f
        alpha = 1f
        return
    }
    scaleX = .95f
    scaleY = .95f
    translationY = height / 16f
    alpha = .5f
    animate().scaleX(1f).scaleY(1f).translationY(0f).alpha(1f)
        .setDuration(entrance.millis).setInterpolator(entrance).start()
}

internal fun View.useAgendaPress() {
    if (!context.motionAllowed()) {
        stateListAnimator = null
        return
    }
    fun scale(to: Float, spring: AgendaSpring) = ObjectAnimator.ofPropertyValuesHolder(this,
        PropertyValuesHolder.ofFloat(View.SCALE_X, to), PropertyValuesHolder.ofFloat(View.SCALE_Y, to)
    ).apply { duration = spring.millis; interpolator = spring }
    stateListAnimator = StateListAnimator().apply {
        addState(intArrayOf(android.R.attr.state_pressed), scale(.94f, press))
        addState(intArrayOf(), scale(1f, entrance))
    }
}

/** A scalloped clock face in event colour. Timed events show their actual start time. */
internal class EventDial(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val bezel = Path().apply {
        for (i in 0..240) {
            val angle = i * 2 * PI / 240
            val radius = .89 + .055 * cos(10 * angle)
            val x = (radius * cos(angle)).toFloat()
            val y = (radius * sin(angle)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    private var time: LocalTime? = null
    private var fill = 0
    private var ink = 0
    private var allDay = false

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    fun bind(start: LocalTime?, face: Int, hands: Int, allDay: Boolean) {
        time = start
        fill = face
        ink = if (android.graphics.Color.luminance(face) < .18f) android.graphics.Color.WHITE else hands
        this.allDay = allDay
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val radius = minOf(width, height) * .5f
        canvas.save()
        canvas.translate(width * .5f, height * .5f)
        canvas.scale(radius, radius)
        paint.color = fill
        paint.style = Paint.Style.FILL
        canvas.drawPath(bezel, paint)
        paint.color = ink
        if (allDay) {
            canvas.drawCircle(0f, 0f, .24f, paint)
            paint.strokeWidth = .075f
            repeat(8) {
                canvas.drawLine(0f, -.37f, 0f, -.53f, paint)
                canvas.rotate(45f)
            }
        } else {
            repeat(12) { i ->
                val major = i % 3 == 0
                paint.strokeWidth = if (major) .065f else .036f
                canvas.drawLine(0f, if (major) -.58f else -.65f, 0f, -.7f, paint)
                canvas.rotate(30f)
            }
            val hours = time?.hour ?: 10
            val minutes = time?.minute ?: 10
            fun hand(degrees: Float, length: Float, weight: Float) {
                paint.strokeWidth = weight
                canvas.save()
                canvas.rotate(degrees)
                canvas.drawLine(0f, .055f, 0f, -length, paint)
                canvas.restore()
            }
            hand((hours % 12) * 30f + minutes * .5f, .33f, .105f)
            hand(minutes * 6f, .49f, .07f)
            canvas.drawCircle(0f, 0f, .09f, paint)
        }
        canvas.restore()
    }
}
