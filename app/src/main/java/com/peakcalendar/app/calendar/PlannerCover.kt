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
    context: Context, private val theme: CalendarStyle, annual: Boolean, title: String, caption: String,
    progress: YearProgress? = null, previous: Double? = null
) : FrameLayout(context) {
    private val compact = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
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
        addView(object : View(themed) {
            private val art = requireNotNull(themed.getDrawable(
                if (annual) R.drawable.year_landscape else R.drawable.week_landscape))

            override fun onDraw(canvas: android.graphics.Canvas) {
                // Extend only the quiet foreground at the left edge on wide screens.
                val w = minOf(width, height * 372 / 111).coerceAtLeast(1)
                val extra = width - w
                art.setBounds(0, 0, w, height)
                val edge = maxOf(1, w / 10)
                if (extra > 0) {
                    canvas.save()
                    canvas.clipRect(0, 0, extra + edge, height)
                    canvas.scale((extra + edge).toFloat() / edge, 1f)
                    art.draw(canvas)
                    canvas.restore()
                }
                canvas.save()
                if (extra > 0) canvas.clipRect(extra + edge, 0, width, height)
                canvas.translate(extra.toFloat(), 0f)
                art.draw(canvas)
                canvas.restore()
            }
        }, -1, -1)
        val ink = if (dark) theme.ink else 0xff2c2532.toInt()
        val block = context.stack()
        val size = if (annual) (if (compact) 30 else 39) else (if (compact) 26 else 34)
        val period = context.label(title, size, ink, true).apply {
            id = R.id.period
            typeface = resources.getFont(R.font.rubik_bold)
            letterSpacing = -.035f
            maxLines = 1
            setAutoSizeTextTypeUniformWithConfiguration(12, size, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        if (progress != null) {
            block.addView(period)
            val amount = NumberFormat.getPercentInstance(resources.configuration.locales[0]).format(progress.fraction)
            val detail = context.label("$amount · $caption", 13, ink, true).apply {
                id = R.id.year_progress
                setSingleLine()
                setHorizontallyScrolling(false)
                setAutoSizeTextTypeUniformWithConfiguration(9, 13, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
                contentDescription = context.getString(R.string.year_progress, title) + ", " + amount + ", " +
                    resources.getQuantityString(R.plurals.day_fraction, progress.total, progress.elapsed, progress.total)
                if (previous != null && previous != progress.fraction) popIn()
            }
            block.addView(detail)
            val track = context.line().apply {
                background = context.shape(theme.surface, 6, theme.edge)
                val pad = context.dp(2)
                setPadding(pad, pad, pad, pad)
                weightSum = 1f
                addView(View(context).apply { background = context.shape(theme.highlight, 4) },
                    android.widget.LinearLayout.LayoutParams(0, -1, progress.fraction.toFloat()))
            }
            block.addView(track, android.widget.LinearLayout.LayoutParams(context.dp(106), context.dp(10)).apply {
                topMargin = context.dp(4)
            })
        } else {
            block.addView(context.label(caption, 13, ink, true).apply { letterSpacing = .12f })
            block.addView(period)
        }
        val textArea = context.line().apply {
            layoutDirection = LAYOUT_DIRECTION_LTR
            weightSum = 1f
            addView(block, android.widget.LinearLayout.LayoutParams(0, -2, if (annual) .47f else if (compact) .64f else .55f))
        }
        addView(textArea, LayoutParams(-1, -2).apply {
            leftMargin = context.dp(15)
            topMargin = context.dp(when {
                compact && !annual -> 2
                compact -> 3
                annual -> 5
                else -> 15
            })
        })
    }
}
