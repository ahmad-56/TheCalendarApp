package com.peakcalendar.app

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ScrollView

/** The illustration stays mounted so it resumes in place when the event ends. */
internal class LiveEventBanner(
    ctx: Context, private val style: CalendarStyle, private val cover: MonthCover, private val scroll: ScrollView
) : FrameLayout(ctx) {
    private val compact = resources.configuration.coverHeight(
        resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) < 96
    private val day = line(if (compact) 12 else 13, true)
    private val title = line(if (compact) 18 else 22, true)
    private val detail = line(if (compact) 12 else 14, false)
    private val status = ctx.label("", 13, style.ink, true).apply {
        id = R.id.live_event_status
        setPadding(ctx.dp(9), ctx.dp(5), ctx.dp(9), ctx.dp(5))
        gravity = Gravity.CENTER
    }
    private val agenda = FrameLayout(ctx).apply {
        minimumWidth = ctx.dp(64)
        isFocusable = true
        addView(status, LayoutParams(-2, -2, Gravity.CENTER))
    }
    private val anchor = IntArray(2)
    private val viewport = IntArray(2)

    private fun line(size: Int, strong: Boolean) = context.label("", size, style.ink, strong).apply {
        setSingleLine()
        ellipsize = TextUtils.TruncateAt.END
    }

    init {
        id = R.id.live_event_banner
        isFocusable = true
        visibility = INVISIBLE
        val wash = style.surface
        val direction = if (resources.configuration.layoutDirection == LAYOUT_DIRECTION_RTL)
            GradientDrawable.Orientation.RIGHT_LEFT else GradientDrawable.Orientation.LEFT_RIGHT
        background = GradientDrawable(direction, intArrayOf(wash, wash, wash, wash and 0x33ffffff)).apply {
            cornerRadius = ctx.dp(style.radius - 2).toFloat()
        }
        clipToOutline = true
        addView(ctx.stack().apply {
            gravity = Gravity.CENTER_VERTICAL
            setPaddingRelative(ctx.dp(14), 0, ctx.dp(12), 0)
            addView(day)
            below(title, if (compact) 2 else 4)
            below(detail, if (compact) 2 else 4)
        }, LayoutParams(-1, -1))
        addView(agenda, LayoutParams(-2, ctx.dp(48), Gravity.TOP or Gravity.END).apply {
            marginEnd = ctx.dp(7)
            topMargin = if (compact) 0 else ctx.dp(4)
        })
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val reserve = maxOf(context.dp(104), (width * .31f).toInt())
        day.setPaddingRelative(0, 0, reserve, 0)
        title.setPaddingRelative(0, 0, reserve, 0)
        detail.setPaddingRelative(0, 0, (width * .17f).toInt(), 0)
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    fun bind(event: CalendarEvent, minutes: Long?, edit: () -> Unit, open: () -> Unit) {
        day.text = context.calendarDate(event.date, weekday = false, year = true)
        title.text = context.eventTitle(event)
        val start = context.timeLabel(requireNotNull(event.start))
        val end = event.end?.let {
            val time = context.timeLabel(it)
            if (event.endDate == event.date) time else context.calendarDate(event.endDate, false) + " " + time
        }
        val range = if (end == null) start else "$start – $end"
        detail.text = if (event.location.isBlank()) range else resources.getString(R.string.now_banner_details, range, event.location)
        val state = if (minutes == null) resources.getString(R.string.live_event)
            else resources.getString(R.string.starts_in_short, minutes)
        status.swapText(state, number = true)
        status.background = context.shape(if (minutes == null) style.tileOne else style.cover, 12, style.edge)
        contentDescription = listOf(day.text, title.text, detail.text, state, resources.getString(R.string.edit_event)).joinToString(", ")
        agenda.contentDescription = resources.getString(R.string.your_agenda)
        agenda.onCalendarClick(open)
        onCalendarClick(edit)
    }

    fun inView(): Boolean {
        if (width == 0 || height == 0) return false
        getLocationInWindow(anchor)
        scroll.getLocationInWindow(viewport)
        val y = anchor[1] - viewport[1]
        return y >= 0 && y + height <= scroll.height
    }

    fun reveal(fraction: Float) {
        visibility = if (fraction == 0f) INVISIBLE else VISIBLE
        alpha = fraction
        scaleX = if (fraction == 0f) 1f else .55f + .45f * fraction
        scaleY = if (fraction == 0f) 1f else .42f + .58f * fraction
        cover.setEventCoverage(fraction)
    }
}
