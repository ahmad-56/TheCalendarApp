package com.peakcalendar.app

import android.app.Dialog
import android.app.DialogFragment
import android.os.Bundle
import android.view.ContextThemeWrapper
import android.widget.LinearLayout
import java.text.NumberFormat
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle

@Suppress("DEPRECATION")
class EventDatePicker : DialogFragment() {
    interface Listener { fun pickedDate(first: Boolean, day: LocalDate) }

    private lateinit var days: PickerWheel
    private lateinit var months: PickerWheel
    private lateinit var years: PickerWheel

    private fun choice(): LocalDate {
        val month = YearMonth.of(years.value() + 1, months.value() + 1)
        return month.atDay((days.value() + 1).coerceAtMost(month.lengthOfMonth()))
    }

    override fun onCreateDialog(saved: Bundle?): Dialog {
        val palette = CalendarStyle.valueOf(arguments.getString("style")!!)
        val ctx = ContextThemeWrapper(activity, if (palette.dark) R.style.CalendarDialogDark else R.style.CalendarDialogLight)
        val day = LocalDate.parse((saved ?: arguments).getString("date"))
        val locale = resources.configuration.locales[0]
        val numbers = NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false }
        fun dayLabels(length: Int) = (1..length).map { numbers.format(it) }
        days = PickerWheel(ctx, dayLabels(day.lengthOfMonth()), day.dayOfMonth - 1, getString(R.string.day), palette, haptics = true)
        months = PickerWheel(ctx, Month.values().map { it.getDisplayName(TextStyle.SHORT_STANDALONE, locale) },
            day.monthValue - 1, getString(R.string.month_tab), palette, haptics = true)
        val yearLabels = object : AbstractList<String>() {
            override val size = 9999
            override fun get(index: Int) = numbers.format(index + 1)
        }
        years = PickerWheel(ctx, yearLabels, day.year - 1, getString(R.string.year_tab), palette, loop = false, haptics = true)
        val preview = ctx.label(ctx.calendarDate(day, year = true), 16, palette.ink, true)
        fun update() {
            val chosen = choice()
            days.replaceValues(dayLabels(chosen.lengthOfMonth()), chosen.dayOfMonth - 1)
            preview.text = ctx.calendarDate(chosen, year = true)
        }
        listOf(days, months, years).forEach { it.onSettled = ::update }
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ctx.dp(2), ctx.dp(10), ctx.dp(2), ctx.dp(4))
            addView(preview)
            addView(LinearLayout(ctx).apply {
                setPadding(0, ctx.dp(10), 0, 0)
                wheelColumn(ctx, palette, R.string.day, days)
                wheelColumn(ctx, palette, R.string.month_tab, months)
                wheelColumn(ctx, palette, R.string.year_tab, years)
            })
        }
        val first = arguments.getBoolean("start")
        val title = arguments.getInt("title", if (first) R.string.start_date_label else R.string.end_date_label)
        return calendarPopup(ctx, palette, getString(title), content, R.string.done) {
            ((parentFragment ?: activity) as Listener).pickedDate(first, choice())
        }
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("date", choice().toString())
    }

    companion object {
        internal fun new(day: LocalDate, start: Boolean, palette: CalendarStyle, title: Int? = null) = EventDatePicker().apply {
            arguments = Bundle().apply {
                putString("date", day.toString())
                putBoolean("start", start)
                putString("style", palette.name)
                title?.let { putInt("title", it) }
            }
        }
    }
}
