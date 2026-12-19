package com.peakcalendar.app

import android.content.Context
import android.os.Build
import android.view.Gravity
import android.widget.ImageButton
import android.widget.LinearLayout
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle

/** Today's date stays anchored to the clock even when the agenda follows a different day. */
internal class AgendaHeading(context: Context, style: CalendarStyle, title: Int, add: () -> Unit) :
    LinearLayout(context) {
    private val heading = context.label(context.getString(title), 19, style.ink, true).apply {
        letterSpacing = -.025f
        if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
    }
    private val caption = context.label("", 13, style.ink, true).apply {
        id = R.id.today_caption
        background = context.shape(style.cover, 8)
        setPadding(context.dp(9), context.dp(6), context.dp(9), context.dp(6))
    }
    private val labels = context.line().apply {
        addView(heading, LayoutParams(-2, -2))
        addView(caption, LayoutParams(-2, -2).apply { marginStart = context.dp(10) })
    }
    private var shown: LocalDate? = null

    init {
        gravity = Gravity.CENTER_VERTICAL
        grow(labels)
        addView(ImageButton(context).apply {
            id = R.id.add_event
            contentDescription = context.getString(R.string.add_event)
            tooltipText = contentDescription
            setImageResource(R.drawable.note_plus)
            setColorFilter(style.onHighlight)
            background = android.graphics.drawable.InsetDrawable(
                context.ripple(style, style.highlight, style.controlRadius), context.dp(2))
            useAgendaPress()
            onCalendarClick(add)
        }, context.dp(48), context.dp(48))
    }

    fun showToday(today: LocalDate) {
        if (shown == today) return
        shown = today
        val locale = resources.configuration.locales[0]
        val numeric = context.getSharedPreferences("appearance", Context.MODE_PRIVATE).getBoolean("numeric", false)
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, if (numeric) "EEEMMdd" else "EEEMMMd")
        val date = today.format(DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale)))
        caption.text = context.getString(R.string.today_date, date)
        caption.contentDescription = context.getString(R.string.today_date, context.calendarDate(today, year = true))
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val required = heading.paint.measureText(heading.text.toString()) +
            caption.paint.measureText(caption.text.toString()) + caption.paddingLeft + caption.paddingRight +
            context.dp(48 + 10 + 8)
        val stacked = required > MeasureSpec.getSize(widthMeasureSpec)
        val direction = if (stacked) VERTICAL else HORIZONTAL
        if (labels.orientation != direction) {
            labels.orientation = direction
            (caption.layoutParams as LayoutParams).apply {
                marginStart = if (stacked) 0 else context.dp(10)
                topMargin = if (stacked) context.dp(4) else 0
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
}
