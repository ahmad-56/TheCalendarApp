package com.peakcalendar.app

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.view.View
import android.widget.FrameLayout
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.TextStyle

internal fun Context.planDate(day: LocalDate, weekday: Boolean = true): String {
    val locale = resources.configuration.locales[0]
    val skeleton = if (weekday) "EEEEMMMd" else "MMMd"
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton)
    return day.format(DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale)))
}

internal fun Context.planTime(time: java.time.LocalTime) =
    if (android.text.format.DateFormat.is24HourFormat(this) || time.minute != 0) timeLabel(time)
    else time.format(DateTimeFormatter.ofPattern("h a", resources.configuration.locales[0]))

internal fun Context.weekRange(first: LocalDate): String {
    val locale = resources.configuration.locales[0]
    val last = first.plusDays(6)
    val n = NumberFormat.getIntegerInstance(locale)
    return if (first.month == last.month && locale.language == "en")
        first.month.getDisplayName(TextStyle.SHORT, locale) + " " + n.format(first.dayOfMonth) + "–" + n.format(last.dayOfMonth)
    else planDate(first, false) + " – " + planDate(last, false)
}

@Suppress("ViewConstructor")
internal class PlannerCover(
    context: Context, private val theme: CalendarStyle, annual: Boolean, title: String, caption: String
) : FrameLayout(context) {
    private val dark = theme.dark
    private val citrus = theme == CalendarStyle.CITRUS
    init {
        val sky = when {
            dark -> if (annual) 0x443955 else 0x383957
            citrus -> if (annual) 0xffcb89 else 0xffe499
            annual -> 0xffdcc0
            else -> 0xbfdced
        }
        background = context.shape(sky or Color.BLACK, theme.radius - 2)
        clipToOutline = true
        val palette = when (theme) {
            CalendarStyle.CITRUS -> R.style.PlannerCitrus
            CalendarStyle.MIDNIGHT -> R.style.PlannerNight
            CalendarStyle.SORBET -> R.style.PlannerDay
        }
        val themed = android.view.ContextThemeWrapper(context, palette)
        addView(android.widget.ImageView(themed).apply {
            scaleType = android.widget.ImageView.ScaleType.FIT_XY
            setImageResource(if (annual) R.drawable.year_landscape else R.drawable.week_landscape)
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }, -1, -1)
        val ink = if (dark) theme.ink else 0xff2c2532.toInt()
        val block = context.stack()
        val period = context.label(title, if (annual) 42 else 34, ink, true).apply {
            id = R.id.period
            typeface = resources.getFont(R.font.rubik_bold)
            letterSpacing = -.035f
            setSingleLine()
            setAutoSizeTextTypeUniformWithConfiguration(12, if (annual) 42 else 34, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val detail = context.label(caption, if (annual) 14 else 13, ink, true).apply {
            if (!annual) letterSpacing = .12f
        }
        if (annual) {
            block.addView(period)
            block.addView(detail)
        } else {
            block.addView(detail)
            block.addView(period)
        }
        addView(block, LayoutParams(-1, -2).apply {
            leftMargin = context.dp(15)
            rightMargin = context.dp(if (annual) 155 else 105)
            topMargin = context.dp(if (annual) 10 else 15)
        })
    }
}
