package com.peakcalendar.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Space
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
    context: Context, page: CalendarPage, today: LocalDate, private val colors: CalendarStyle,
    events: List<CalendarEvent>, weekFields: WeekFields, select: (LocalDate) -> Unit
) : LinearLayout(context) {
    private val locale = resources.configuration.locales[0]
    private val calendar = CalendarMonth(page.month, weekFields)
    private val rows = calendar.compactRows
    private val firstDay = rows.minOf { it.min() }
    private val lastDay = rows.maxOf { it.max() }
    private val firstEpochDay = firstDay.toEpochDay()
    private val buttons = mutableMapOf<LocalDate, DateButton>()
    private var counts = IntArray(0)
    private var stars = IntArray(0)
    private var underlines = emptyArray<IntArray>()
    private var indexedEvents: List<CalendarEvent>? = null
    private var describedToday: LocalDate? = null
    private val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)
        .withDecimalStyle(DecimalStyle.of(locale))

    init {
        orientation = VERTICAL
        val rowHeight = max(context.dp(48), ceil(cell("", 18, colors.ink).paint.fontSpacing * 1.5).toInt())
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
                if (date.year !in 1..9999) {
                    row.column(Space(context))
                    continue
                }
                val button = DateButton(context, colors, date.month != page.month.month).apply {
                    text = numbers.format(date.dayOfMonth)
                    onCalendarClick { select(date) }
                }
                buttons[date] = button
                row.column(button)
            }
            addView(row, -1, rowHeight)
        }
        update(page, today, events)
    }

    fun dateView(day: LocalDate): View? = buttons[day]

    fun update(page: CalendarPage, today: LocalDate, events: List<CalendarEvent>) {
        val eventsChanged = events !== indexedEvents
        val refreshDescriptions = eventsChanged || today != describedToday
        if (eventsChanged) {
            indexedEvents = events
            counts = events.countsByDay(firstDay, lastDay)
            stars = events.countsByDay(firstDay, lastDay, starredOnly = true)
            underlines = events.monthEventColors(firstDay, lastDay)
        }
        describedToday = today
        for ((date, button) in buttons) {
            val selected = date == page.date
            val index = (date.toEpochDay() - firstEpochDay).toInt()
            val starred = stars[index] > 0
            val fill = when {
                starred && date.month != page.month.month -> if (colors.dark) 0xff685436.toInt() else 0xffffebba.toInt()
                starred -> STAR_GOLD
                selected && date == today -> colors.highlight
                selected && page.dayPicked -> colors.tileOne
                date == today -> colors.cover
                else -> colors.paper
            }
            val ink = when {
                starred && date.month == page.month.month -> STAR_INK
                starred -> if (colors.dark) 0xffffe6aa.toInt() else 0xff6c5631.toInt()
                selected && date == today -> colors.onHighlight
                date.month != page.month.month -> colors.muted
                else -> colors.ink
            }
            val count = counts[index]
            if (refreshDescriptions) {
                val full = date.format(format)
                val name = if (date == today) resources.getString(R.string.today_date, full) else full
                val summary = if (count == 0) name else
                    name + ", " + resources.getQuantityString(R.plurals.event_count, count, count)
                val description = if (starred) summary + ", " + resources.getString(R.string.has_starred_event) else summary
                if (button.contentDescription != description) button.contentDescription = description
            }
            button.isSelected = selected
            button.bind(fill, ink, selected || date == today, underlines[index],
                selectedStar = starred && selected)
        }
    }

    companion object {
        val STAR_GOLD = 0xffffcc53.toInt()
        private val STAR_INK = 0xff282117.toInt()
    }

    private fun cell(text: String, size: Int, ink: Int) = context.label(text, size, ink).apply {
        gravity = Gravity.CENTER
        fontFeatureSettings = "tnum"
    }
    private fun LinearLayout.column(child: View) {
        addView(child, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
    }
}

/** Draw the face inside the hit target, leaving a gutter without shrinking the button. */
private class DateButton(context: Context, private val palette: CalendarStyle, private val adjacent: Boolean) : Button(context) {
    private val depth = context.dp(2)
    private var fill = palette.paper
    private var emphasized = false
    private var selectedStar = false
    private var marks = IntArray(0)
    private val marker = Paint(Paint.ANTI_ALIAS_FLAG)
    private val unit = resources.displayMetrics.density

    private fun face(pressed: Boolean = false, focused: Boolean = false): LayerDrawable {
        val offset = if (pressed) depth else 0
        val x = context.dp(2)
        val y = context.dp(3)
        val radius = palette.controlRadius
        val outline = when {
            selectedStar -> 0xff442d0f.toInt()
            focused || emphasized -> palette.edge
            adjacent -> palette.rule
            else -> palette.muted
        }
        val thickness = when { focused || selectedStar -> 3; emphasized -> 2; else -> 1 }
        val front = context.shape(fill, radius).apply { setStroke(context.dp(thickness), outline) }
        val shadow = context.shape(if (adjacent) palette.rule else palette.shadow, radius)
        return LayerDrawable(arrayOf(shadow, front)).apply {
            setPaddingMode(LayerDrawable.PADDING_MODE_STACK)
            setLayerInset(0, x + depth, y + depth, x, y)
            setLayerInset(1, x + offset, y + offset, x + depth - offset, y + depth - offset)
        }
    }

    fun bind(color: Int, ink: Int, strong: Boolean, eventColors: IntArray, selectedStar: Boolean) {
        if (background !is StateListDrawable || fill != color || emphasized != strong || this.selectedStar != selectedStar) {
            this.selectedStar = selectedStar
            fill = color
            emphasized = strong
            typeface = Typeface.create(resources.getFont(R.font.dm_sans_medium), if (strong) Typeface.BOLD else Typeface.NORMAL)
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_pressed), face(pressed = true))
                addState(intArrayOf(android.R.attr.state_focused), face(focused = true))
                addState(intArrayOf(), face())
            }
        }
        if (currentTextColor != ink) setTextColor(ink)
        if (!marks.contentEquals(eventColors)) {
            marks = eventColors
            invalidate()
        }
    }

    init {
        backgroundTintList = null
        background = null
        stateListAnimator = null
        isAllCaps = false
        gravity = Gravity.CENTER
        includeFontPadding = false
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        setPadding(context.dp(5), 0, context.dp(5), 0)
        maxLines = 1
        setHorizontallyScrolling(false)
        typeface = resources.getFont(R.font.dm_sans_medium)
        textSize = 17f
        val maximum = textSize.toInt()
        setAutoSizeTextTypeUniformWithConfiguration(minOf(context.dp(12), maximum - 1), maximum, 1,
            TypedValue.COMPLEX_UNIT_PX)
        fontFeatureSettings = "tnum"
    }

    override fun onDraw(canvas: Canvas) {
        val save = canvas.save()
        val offset = if (isPressed) depth / 2f else -depth / 2f
        canvas.translate(offset, offset)
        super.onDraw(canvas)
        if (marks.isNotEmpty()) drawUnderlines(canvas)
        canvas.restoreToCount(save)
    }

    private fun drawUnderlines(canvas: Canvas) {
        val gap = 2f * unit
        val span = minOf(width - 14f * unit, (12 + 4 * marks.size) * unit)
        val dash = (span - gap * (marks.size - 1)) / marks.size
        if (dash <= 0f) return
        val radius = minOf(1.5f * unit, dash / 2f)
        val y = minOf(baseline + 4.5f * unit, height - 10f * unit)
        val surface = Color.luminance(fill)
        for (i in marks.indices) {
            val column = if (layoutDirection == LAYOUT_DIRECTION_RTL) marks.lastIndex - i else i
            val x = (width - span) / 2f + column * (dash + gap)
            // Outline pale imports on paper and dark colors on Midnight without changing their hue.
            val light = Color.luminance(marks[i])
            if (maxOf(light, surface) + .05f < 2f * (minOf(light, surface) + .05f)) {
                val rim = .65f * unit
                marker.color = if (surface > .18f) 0x99000000.toInt() else 0x99ffffff.toInt()
                canvas.drawRoundRect(x - rim, y - radius - rim, x + dash + rim, y + radius + rim,
                    radius + rim, radius + rim, marker)
            }
            marker.color = marks[i]
            canvas.drawRoundRect(x, y - radius, x + dash, y + radius, radius, radius, marker)
        }
    }
}

/** The month name gets its natural height and the dates share the remaining space. */
internal class YearMonthTile(context: Context) : LinearLayout(context) {
    init { orientation = VERTICAL }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val side = MeasureSpec.getSize(widthMeasureSpec)
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(side, MeasureSpec.EXACTLY))
    }
}

/** Keep dates in chronological order and share unused space among the occupied weeks. */
internal class MonthPrint(context: Context, calendar: CalendarMonth, private val today: LocalDate, private val colors: CalendarStyle) : View(context) {
    private val locale = resources.configuration.locales[0]
    private val headings = calendar.weekdays.map { it.getDisplayName(TextStyle.NARROW_STANDALONE, locale) }
    private val numbers = NumberFormat.getIntegerInstance(locale)
    private val cells = calendar.yearRows.dropLastWhile { week -> week.all { it == null } }
    private val dayLabels = (0..31).map { numbers.format(it) }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = context.resources.getFont(R.font.dm_sans)
        fontFeatureSettings = "tnum"
    }
    private val textPixels = context.label("1", 12, colors.ink).textSize

    override fun onDraw(canvas: Canvas) {
        val cellWidth = width / 7f
        val rowHeight = height.toFloat() / (1 + cells.size)
        val size = minOf(textPixels, rowHeight * .76f, cellWidth * .68f)
        fun draw(value: String, column: Int, row: Int, current: Boolean = false, muted: Boolean = false) {
            val c = if (layoutDirection == LAYOUT_DIRECTION_RTL) 6 - column else column
            val left = c * cellWidth
            val top = row * rowHeight
            if (current) {
                paint.color = colors.highlight
                canvas.drawCircle(left + cellWidth / 2, top + rowHeight / 2, minOf(cellWidth, rowHeight) / 2, paint)
            }
            paint.color = when { current -> colors.onHighlight; muted -> colors.muted; else -> colors.ink }
            paint.textSize = if (row == 0) size * .85f else size
            val y = top + (rowHeight - paint.ascent() - paint.descent()) / 2
            canvas.drawText(value, left + cellWidth / 2, y, paint)
        }
        headings.forEachIndexed { i, s -> draw(s, i, 0, muted = true) }
        cells.forEachIndexed { row, columns ->
            columns.forEachIndexed { column, date ->
                if (date != null) draw(dayLabels[date.dayOfMonth], column, row + 1, date == today)
            }
        }
    }
}
