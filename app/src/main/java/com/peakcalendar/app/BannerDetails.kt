package com.peakcalendar.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.TextView
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.PI
import kotlin.math.sin

/** Only the glyph redraws. The text always reports the real countdown or Live state. */
@Suppress("ViewConstructor")
internal class BannerStatus(ctx: Context, private val style: CalendarStyle, compact: Boolean) : TextView(ctx) {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = this@BannerStatus.style.ink
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 1.8f
        this.style = Paint.Style.STROKE
    }
    private val frame = Runnable { invalidate() }
    private var live = false
    private var playing = false
    private var visible = false

    init {
        id = R.id.live_event_status
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        textSize = if (compact) 12f else 13f
        typeface = resources.getFont(R.font.dm_sans_display)
        includeFontPadding = false
        setTextColor(style.ink)
        maxLines = 1
        val vertical = ctx.dp(if (compact) 4 else 5)
        setPaddingRelative(ctx.dp(29), vertical, ctx.dp(10), vertical)
        isFocusable = true
    }

    fun bind(minutes: Long?, open: () -> Unit) {
        val active = minutes == null
        val label = if (active) resources.getString(R.string.live_event)
            else resources.getString(R.string.starts_in_short, minutes)
        if (live != active || background == null) {
            live = active
            background = context.ripple(style, style.surface, 10, style.edge)
        }
        swapText(label, number = true)
        contentDescription = label + ", " + resources.getString(R.string.your_agenda)
        onCalendarClick(open)
        playing = context.motionAllowed()
        invalidate()
    }

    fun pause() {
        playing = false
        removeCallbacks(frame)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        visible = isVisible
        if (isVisible) invalidate() else removeCallbacks(frame)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(frame)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val time = if (playing) SystemClock.uptimeMillis() else 0L
        val saved = canvas.save()
        // TextView may scroll its text horizontally. Anchor the glyph to the badge.
        canvas.translate(scrollX.toFloat(), scrollY.toFloat())
        val center = context.dp(16).toFloat()
        canvas.translate(if (layoutDirection == LAYOUT_DIRECTION_RTL) width - center else center, height / 2f)
        val unit = resources.displayMetrics.density
        canvas.scale(unit, unit)
        if (live) {
            ink.strokeWidth = 2.25f
            val phase = time % 1500 * (2.0 * PI / 1500)
            for (i in 0..3) {
                val h = 2.2f + (1f + sin(phase - i * 1.65).toFloat()) * 2.4f
                val x = (i - 1.5f) * 3.65f
                canvas.drawLine(x, -h, x, h, ink)
            }
        } else {
            ink.strokeWidth = 1.6f
            canvas.drawCircle(0f, 0f, 6.5f, ink)
            canvas.drawLine(0f, 0f, 3f, 1.5f, ink)
            canvas.rotate((time / 1000 % 12) * 30f)
            canvas.drawLine(0f, 0f, 0f, -4.3f, ink)
        }
        canvas.restoreToCount(saved)
        removeCallbacks(frame)
        if (visible && playing) postOnAnimationDelayed(frame, if (live) 32L else 1000L - time % 1000L)
    }
}

/** A tear-off calendar in the event banner. The parent announces the full localized date. */
@Suppress("ViewConstructor")
internal class BannerDate(ctx: Context, private val style: CalendarStyle) : View(ctx) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = this@BannerDate.style.edge
        this.style = Paint.Style.STROKE
        strokeWidth = 1.65f
    }
    private val type = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = this@BannerDate.style.ink
        textAlign = Paint.Align.CENTER
        typeface = resources.getFont(R.font.rubik_bold)
    }
    private var month = ""
    private var number = ""
    private var date: LocalDate? = null

    fun bind(value: LocalDate) {
        if (date == value) return
        date = value
        val locale = resources.configuration.locales[0]
        month = value.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale).trimEnd('.').uppercase(locale)
        number = String.format(locale, "%d", value.dayOfMonth)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.scale(width / 56f, height / 68f)
        fill.color = style.shadow
        canvas.drawRoundRect(3f, 9f, 56f, 68f, 9f, 9f, fill)
        fill.color = style.surface
        canvas.drawRoundRect(1f, 6f, 53f, 65f, 8f, 8f, fill)
        fill.color = style.tileTwo
        canvas.drawRoundRect(1f, 6f, 53f, 27f, 8f, 8f, fill)
        canvas.drawRect(1f, 15f, 53f, 27f, fill)
        canvas.drawRoundRect(1f, 6f, 53f, 65f, 8f, 8f, edge)
        canvas.drawLine(1f, 27f, 53f, 27f, edge)
        fill.color = style.surface
        for (x in 14..40 step 26) {
            canvas.drawRoundRect(x - 2f, 1f, x + 2f, 10f, 2f, 2f, fill)
            canvas.drawRoundRect(x - 2f, 1f, x + 2f, 10f, 2f, 2f, edge)
        }
        type.textSize = 11f
        type.textSize *= (44f / type.measureText(month)).coerceAtMost(1f)
        canvas.drawText(month, 27f, 21f, type)
        type.textSize = 28f
        canvas.drawText(number, 27f, 56f, type)
    }
}
