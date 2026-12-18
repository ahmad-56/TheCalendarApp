package com.peakcalendar.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.widget.SeekBar
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Keep SeekBar's keyboard and accessibility actions. Touch moves the ticks under a fixed pointer. */
@Suppress("ViewConstructor")
internal class ReminderRuler(
    ctx: Context, private val style: CalendarStyle, private val leads: List<Int>
) : SeekBar(ctx) {
    private val density = resources.displayMetrics.density
    private val step = 11f * density * resources.configuration.fontScale.coerceAtLeast(1f)
    private val guide = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 12f * step / 11f
        typeface = resources.getFont(R.font.dm_sans_medium)
        strokeCap = Paint.Cap.ROUND
    }
    private val labels = leads.map {
        when {
            it <= 60 && it % 5 == 0 -> it.toString()
            it in 61..180 && it % 30 == 0 -> ctx.durationText(it)
            it in 181..360 && it % 60 == 0 -> ctx.durationText(it)
            it > 360 && it % 180 == 0 -> ctx.durationText(it)
            else -> null
        }
    }
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val sign get() = if (layoutDirection == LAYOUT_DIRECTION_RTL) -1 else 1
    private var offset = 0f
    private var down = 0f
    private var last = 0f
    private var dragged = false
    private var velocity: VelocityTracker? = null
    private var settle: ValueAnimator? = null
    private var lastTick = 0L
    var onPick: (Int) -> Unit = {}

    init {
        id = R.id.reminder_slider
        isSaveEnabled = false // The dialog restores the lead, including the off state.
        max = leads.lastIndex
        keyProgressIncrement = 1
        thumb = null
        progressDrawable = null
        contentDescription = ctx.getString(R.string.reminder_lead_time)
        background = ctx.shape(style.surface, style.controlRadius, style.edge)
        setOnSeekBarChangeListener(object : OnSeekBarChangeListener {
            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onStopTrackingTouch(bar: SeekBar) = Unit
            override fun onProgressChanged(bar: SeekBar, index: Int, fromUser: Boolean) {
                if (!fromUser) return
                settle?.cancel()
                offset = index.toFloat()
                onPick(leads[index])
                invalidate()
            }
        })
    }

    // A stock SeekBar measures its drawable. This one draws its own scale and labels.
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredHeight = context.dp(53) + (guide.textSize * 1.5f).roundToInt()
        setMeasuredDimension(resolveSize(context.dp(300), widthMeasureSpec),
            resolveSize(desiredHeight, heightMeasureSpec))
    }

    fun display(index: Int, animate: Boolean) {
        if (progress == index && !animate) return
        settle?.cancel()
        progress = index
        settleAt(index, animate && isLaidOut, false)
    }

    fun stopMotion() {
        settle?.cancel()
        move(progress.toFloat(), false)
    }

    private fun move(value: Float, select: Boolean) {
        offset = value.coerceIn(0f, max.toFloat())
        invalidate()
        val next = offset.roundToInt()
        if (select && next != progress) {
            progress = next
            val now = android.os.SystemClock.uptimeMillis()
            if (now - lastTick >= 35) {
                calendarHaptic(HapticFeedbackConstants.CLOCK_TICK)
                lastTick = now
            }
            onPick(leads[next])
        }
    }

    private fun settleAt(index: Int, animate: Boolean, select: Boolean) {
        settle?.cancel()
        val target = index.coerceIn(0, max).toFloat()
        val distance = abs(target - offset)
        if (!animate || distance < .02f || !context.motionAllowed()) {
            move(target, select)
            return
        }
        settle = ValueAnimator.ofFloat(offset, target).apply {
            duration = (120 + 14 * distance).toLong().coerceAtMost(310)
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { move(it.animatedValue as Float, select) }
            start()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        velocity?.addMovement(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                settle?.cancel()
                down = event.x
                last = down
                dragged = false
                velocity?.recycle()
                velocity = VelocityTracker.obtain().also { it.addMovement(event) }
            }
            MotionEvent.ACTION_MOVE -> {
                if (velocity == null) return false
                if (!dragged && abs(event.x - down) > slop) {
                    dragged = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                if (dragged) {
                    move(offset + sign * (last - event.x) / step, true)
                    last = event.x
                }
            }
            MotionEvent.ACTION_UP -> {
                val tracker = velocity ?: return false
                val target = if (dragged) {
                    tracker.computeCurrentVelocity(1000)
                    val extra = if (context.motionAllowed()) (-sign * tracker.xVelocity * .065f / step).coerceIn(-12f, 12f) else 0f
                    offset + extra
                } else {
                    performClick()
                    offset + sign * (event.x - width / 2f) / step
                }
                endTouch()
                settleAt(target.roundToInt(), true, true)
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                endTouch()
                settleAt(progress, false, false)
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun endTouch() {
        parent?.requestDisallowInterceptTouchEvent(false)
        velocity?.recycle()
        velocity = null
    }

    override fun onDetachedFromWindow() {
        endTouch()
        settle?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val center = width / 2f
        val bottom = height - 10f * density
        val range = ceil(center / step).toInt()
        val pivot = offset.roundToInt()
        val unit = 5f * density
        val saved = canvas.save()
        canvas.clipRect(unit, unit, width - unit, height - unit)
        for (i in maxOf(0, pivot - range)..minOf(max, pivot + range)) {
            val x = center + sign * (i - offset) * step
            val fade = ((center - abs(x - center) - unit) / (3 * step)).coerceIn(0f, 1f)
            val label = labels[i]
            guide.color = if (label == null) style.muted else style.ink
            guide.alpha = (255 * fade).roundToInt()
            guide.strokeWidth = density * if (label == null) 1.4f else 2f
            canvas.drawLine(x, bottom, x, bottom - density * (if (label == null) 14 else 26), guide)
            if (label != null) canvas.drawText(label, x, bottom - density * 36f, guide)
        }
        guide.color = style.edge
        canvas.drawRoundRect(center - 4*density, bottom - 32*density, center + 4*density, bottom + 3*density, unit, unit, guide)
        guide.color = if (style.dark) style.highlight else style.cover
        canvas.drawRoundRect(center - 2*density, bottom - 30*density, center + 2*density, bottom + density, unit, unit, guide)
        canvas.restoreToCount(saved)
    }
}

/** Only roll changed digits. The actual text and accessibility value update immediately. */
@Suppress("ViewConstructor")
internal class LeadReadout(ctx: Context, style: CalendarStyle) : TextView(ctx) {
    private var old = ""
    private var direction = 1
    private var fraction = 1f
    private var roll: ValueAnimator? = null
    init {
        gravity = Gravity.CENTER
        setTextColor(style.ink)
        typeface = resources.getFont(R.font.dm_sans_display)
        textSize = 23f
        fontFeatureSettings = "tnum"
        includeFontPadding = false
    }

    fun showLead(label: String, delta: Int) {
        if (text.contentEquals(label)) return
        roll?.cancel()
        old = text.toString()
        text = label
        fraction = 1f
        if (!isLaidOut || delta == 0 || !context.motionAllowed()) return
        direction = delta.compareTo(0)
        if (old.length != label.length || old.indices.any { old[it] != label[it] && !old[it].isDigit() }) {
            revealText()
            return
        }
        roll = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 145
            interpolator = DecelerateInterpolator()
            addUpdateListener { fraction = it.animatedFraction; invalidate() }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (fraction >= 1f || lineCount != 1 || layoutDirection == LAYOUT_DIRECTION_RTL) return super.onDraw(canvas)
        val baseline = getBaseline().toFloat()
        val h = height * direction
        paint.color = currentTextColor
        for (i in old.indices) {
            val x = layout.getPrimaryHorizontal(i)
            if (old[i] != text[i]) {
                canvas.drawText(old, i, i + 1, x, baseline - h * fraction, paint)
                canvas.drawText(text, i, i + 1, x, baseline + h * (1 - fraction), paint)
            } else canvas.drawText(text, i, i + 1, x, baseline, paint)
        }
    }

    override fun onDetachedFromWindow() {
        roll?.cancel()
        super.onDetachedFromWindow()
    }
}
