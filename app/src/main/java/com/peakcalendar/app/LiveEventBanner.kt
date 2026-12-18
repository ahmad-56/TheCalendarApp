package com.peakcalendar.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.text.TextUtils
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.TouchDelegate
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/** The illustration stays mounted so it resumes in place when the event ends. */
@Suppress("ViewConstructor")
internal class LiveEventBanner(
    ctx: Context, private val style: CalendarStyle, private val cover: MonthCover, private val scroll: ScrollView
) : FrameLayout(ctx) {
    private val compact = resources.configuration.coverHeight(
        resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) < 96
    private val stamp = BannerDate(ctx, style)
    private val status = BannerStatus(ctx, style, compact)
    private val weekday = line(if (compact) 12 else 13, true)
    private val title = line(if (compact) 18 else 21, true).apply {
        setAutoSizeTextTypeUniformWithConfiguration(16, if (compact) 18 else 21, 1, TypedValue.COMPLEX_UNIT_SP)
    }
    private val detail = line(if (compact) 12 else 13, false)
    private val content = ctx.stack()
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = this@LiveEventBanner.style.edge
        strokeWidth = ctx.dp(2).toFloat()
    }
    private val panel = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var artWidth = 0
    private val dateWidth = ctx.dp(if (compact) 45 else 54)
    private val gutter = ctx.dp(if (compact) 9 else 12)
    private var dayName = ""
    private var shortName = ""
    private val anchor = IntArray(2)
    private val viewport = IntArray(2)
    private val badgeBounds = Rect()
    private val touchBounds = Rect()
    private val spring = OvershootInterpolator(1.8f)
    private val ease = DecelerateInterpolator(1.5f)

    private fun line(size: Int, strong: Boolean) = context.label("", size, style.ink, strong).apply {
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }

    init {
        id = R.id.live_event_banner
        isFocusable = true
        visibility = INVISIBLE
        background = context.shape(Color.TRANSPARENT, style.radius - 2)
        setWillNotDraw(false)
        clipToOutline = true
        addView(stamp, LayoutParams(dateWidth, dateWidth * 68 / 56, Gravity.START or Gravity.CENTER_VERTICAL).apply {
            marginStart = gutter
        })
        addView(content.apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(ctx.line().apply {
                addView(status)
                grow(weekday, 8)
            })
            below(title, if (compact) 2 else 5)
            below(detail, if (compact) 2 else 3)
        }, LayoutParams(-1, -1))
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val start = gutter * 2 + dateWidth
        val scale = resources.configuration.fontScale.coerceAtLeast(1f)
        val room = width - start - gutter
        // Give text priority on narrow screens. Leave the illustration at its natural contrast.
        artWidth = minOf((width * .31f).toInt(), room - (context.dp(174) * scale).toInt()).coerceAtLeast(0)
        if (artWidth < context.dp(32)) artWidth = 0
        content.setPaddingRelative(start, 0, artWidth + gutter, 0)
        val name = if (room - artWidth >= context.dp(166) * scale) dayName else shortName
        if (weekday.text != name) weekday.text = name
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        badgeBounds.set(0, 0, status.width, status.height)
        offsetDescendantRectToMyCoords(status, badgeBounds)
        badgeBounds.inset(0, -((context.dp(48) - badgeBounds.height()).coerceAtLeast(0) / 2))
        if (badgeBounds != touchBounds) updateBadgeTarget()
    }

    private fun updateBadgeTarget() {
        touchBounds.set(badgeBounds)
        // TouchDelegate caches the slop region at construction.
        touchDelegate = TouchDelegate(touchBounds, status)
    }

    override fun onDraw(canvas: Canvas) {
        val saved = canvas.save()
        if (layoutDirection == LAYOUT_DIRECTION_RTL) canvas.scale(-1f, 1f, width / 2f, height / 2f)
        val bottom = (width - artWidth).toFloat()
        val top = bottom + artWidth * .32f
        panel.rewind()
        panel.lineTo(top, 0f)
        panel.lineTo(bottom, height.toFloat())
        panel.lineTo(0f, height.toFloat())
        panel.close()
        canvas.drawPath(panel, paint)
        if (artWidth > 0) canvas.drawLine(top, 0f, bottom, height.toFloat(), edge)
        canvas.restoreToCount(saved)
    }

    fun bind(event: CalendarEvent, minutes: Long?, edit: () -> Unit, open: () -> Unit) {
        val locale = resources.configuration.locales[0]
        val color = if (minutes == null) style.tileOne else style.cover
        val fill = if (style.dark) color else android.animation.ArgbEvaluator()
            .evaluate(if (minutes == null) .72f else .54f, style.surface, color) as Int
        if (paint.color != fill) {
            paint.color = fill
            invalidate()
        }
        stamp.bind(event.date)
        dayName = event.date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
        shortName = event.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
        requestLayout()
        title.text = context.eventTitle(event)
        val time = requireNotNull(event.start)
        val sameHalf = event.end != null && event.endDate == event.date && time.hour / 12 == event.end.hour / 12
        val start = if (sameHalf && !DateFormat.is24HourFormat(context))
            time.format(DateTimeFormatter.ofPattern("h:mm", locale)) else context.timeLabel(time)
        val end = event.end?.let {
            val time = context.timeLabel(it)
            if (event.endDate == event.date) time else context.calendarDate(event.endDate, false) + " " + time
        }
        val range = if (end == null) start else "$start – $end"
        detail.text = if (event.location.isBlank()) range else resources.getString(R.string.now_banner_details, range, event.location)
        status.bind(minutes, open)
        contentDescription = listOf(context.calendarDate(event.date, year = true), title.text, detail.text,
            status.text, resources.getString(R.string.edit_event)).joinToString(", ")
        onCalendarClick(edit)
    }

    fun pause() = status.pause()

    fun inView(): Boolean {
        if (width == 0 || height == 0) return false
        getLocationInWindow(anchor)
        scroll.getLocationInWindow(viewport)
        val y = anchor[1] - viewport[1]
        return y >= 0 && y + height <= scroll.height
    }

    // Use the flight clock so a scroll, interruption or reduced motion settles every layer together.
    fun reveal(fraction: Float, landing: Float = 1f) {
        visibility = if (fraction == 0f) INVISIBLE else VISIBLE
        alpha = fraction
        scaleX = if (fraction == 0f) 1f else .55f + .45f * fraction
        scaleY = if (fraction == 0f) 1f else .42f + .58f * fraction
        cover.setEventCoverage(fraction)
        val settle = spring.getInterpolation((landing / .78f).coerceAtMost(1f))
        stamp.scaleX = .62f + .38f * settle
        stamp.scaleY = stamp.scaleX
        stamp.rotation = -10f * (1f - settle)
        stamp.translationY = gutter * (1f - settle)
        title.arrive((landing - .18f) / .62f)
        detail.arrive((landing - .34f) / .66f)
    }

    private fun TextView.arrive(progress: Float) {
        alpha = ease.getInterpolation(progress.coerceIn(0f, 1f))
        translationY = gutter * (1f - alpha)
    }
}
