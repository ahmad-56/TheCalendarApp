package com.peakcalendar.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.Space
import android.widget.LinearLayout
import android.widget.TextView
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import kotlin.math.ceil
import kotlin.math.max


internal class MonthGrid(
    context: Context, page: CalendarPage, today: LocalDate, colors: CalendarStyle,
    events: List<CalendarEvent>, weekFields: WeekFields, select: (LocalDate) -> Unit
) : LinearLayout(context) {
    init {
        orientation = VERTICAL
        val locale = resources.configuration.locales[0]
        val calendar = CalendarMonth(page.month, weekFields)
        val weekly = page.mode == CalendarMode.WEEK
        val rows = if (weekly) listOf(page.week(weekFields).dates) else calendar.compactRows
        val rowHeight = max(context.dp(48), ceil(context.label("88", 18, colors.ink).paint.fontSpacing * 1.5).toInt())
        val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale).withDecimalStyle(DecimalStyle.of(locale))
        val numbers = NumberFormat.getIntegerInstance(locale)
        val header = LinearLayout(context)
        val dayStyle = if (resources.configuration.fontScale > 1.2f || resources.configuration.screenWidthDp < 350)
            TextStyle.NARROW_STANDALONE else TextStyle.SHORT_STANDALONE
        calendar.weekdays.forEach { day ->
            header.column(cell(day.getDisplayName(dayStyle, locale).uppercase(locale), 11, colors.muted).apply {
                contentDescription = day.getDisplayName(TextStyle.FULL, locale)
            })
        }
        addView(header, -1, max(context.dp(32), rowHeight * 2 / 3))
        for (columns in rows) {
            val row = LinearLayout(context)
            for (date in columns) {
                if (date == null || date.year !in 1..9999) {
                    row.column(Space(context))
                    continue
                }
                val selected = date == page.date
                val todaySelected = selected && date == today
                val fill = when {
                    todaySelected -> colors.highlight
                    selected && page.dayPicked -> colors.tileOne
                    else -> colors.surface
                }
                val count = events.count { it.occursOn(date) }
                val label = cell(numbers.format(date.dayOfMonth), 18,
                    if (todaySelected) colors.onHighlight else colors.ink).apply {
                    val fullDate = date.format(format)
                    contentDescription = buildString {
                        append(if (date == today) resources.getString(R.string.today_date, fullDate) else fullDate)
                        if (count > 0) append(", ").append(resources.getQuantityString(R.plurals.event_count, count, count))
                    }
                    isSelected = selected
                    isFocusable = true
                    background = context.ripple(colors, fill, 10,
                        if (date == today && !selected) colors.edge else null)
                    if (selected || date == today) setTypeface(typeface, Typeface.BOLD)
                    if (count > 0) paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
                    setOnClickListener { select(date) }
                }
                row.column(label)
            }
            addView(row, -1, rowHeight)
        }
    }

    private fun cell(text: String, size: Int, ink: Int) = context.label(text, size, ink).apply {
        gravity = Gravity.CENTER
        fontFeatureSettings = "tnum"
    }
    private fun LinearLayout.column(child: View, weight: Float = 1f) {
        addView(child, LayoutParams(0, LayoutParams.MATCH_PARENT, weight))
    }
}

/** A year tile is a single accessible month button. Its print uses the same five date rows as the main grid. */
internal class MonthPrint(context: Context, calendar: CalendarMonth, today: LocalDate, private val colors: CalendarStyle) : View(context) {
    private val locale = resources.configuration.locales[0]
    private val headings = calendar.weekdays.map { it.getDisplayName(TextStyle.NARROW_STANDALONE, locale) }
    private val numbers = NumberFormat.getIntegerInstance(locale)
    private val cells = calendar.compactRows.map { row ->
        row.map { date -> date?.let { numbers.format(it.dayOfMonth) to (it == today) } }
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = context.resources.getFont(R.font.dm_sans)
        fontFeatureSettings = "tnum"
    }
    private val textPixels = context.label("1", 12, colors.ink).textSize
    private val rowHeight = max(context.dp(20), ceil(textPixels * 1.5f).toInt())

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), rowHeight * 6)
    }

    override fun onDraw(canvas: Canvas) {
        val cellWidth = width / 7f
        fun draw(value: String, column: Int, row: Int, current: Boolean) {
            val c = if (layoutDirection == LAYOUT_DIRECTION_RTL) 6 - column else column
            val left = c * cellWidth
            val top = row * rowHeight.toFloat()
            if (current) {
                paint.color = colors.highlight
                canvas.drawRoundRect(left, top, left + cellWidth, top + rowHeight, context.dp(5).toFloat(), context.dp(5).toFloat(), paint)
            }
            paint.color = when { current -> colors.onHighlight; row == 0 -> colors.muted; else -> colors.ink }
            paint.textSize = if (row == 0) textPixels * .85f else textPixels
            val y = top + (rowHeight - paint.ascent() - paint.descent()) / 2
            canvas.drawText(value, left + cellWidth / 2, y, paint)
        }
        headings.forEachIndexed { i, s -> draw(s, i, 0, false) }
        cells.forEachIndexed { row, columns ->
            columns.forEachIndexed { column, entry ->
                entry?.let { (label, today) -> draw(label, column, row + 1, today) }
            }
        }
    }
}
