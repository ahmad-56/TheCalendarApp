package com.peakcalendar.app

import android.app.Dialog
import android.app.DialogFragment
import android.os.Bundle
import android.text.format.DateFormat
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.widget.*
import java.text.DateFormatSymbols
import java.text.NumberFormat
import java.time.LocalTime

@Suppress("DEPRECATION")
class EventTimePicker : DialogFragment() {
    interface Listener { fun pickedTime(first: Boolean, value: LocalTime) }

    private lateinit var hours: PickerWheel
    private lateinit var minutes: PickerWheel
    private var period: PickerWheel? = null
    private var use24 = false

    private fun choice(): LocalTime {
        val hour = if (use24) hours.value() else (hours.value() + 1) % 12 + (period?.value() ?: 0) * 12
        return LocalTime.of(hour, minutes.value())
    }

    override fun onCreateDialog(saved: Bundle?): Dialog {
        val palette = CalendarStyle.valueOf(arguments.getString("style")!!)
        val theme = if (palette.dark) R.style.CalendarDialogDark else R.style.CalendarDialogLight
        val ctx = ContextThemeWrapper(activity, theme)
        val initial = LocalTime.parse((saved ?: arguments).getString("time"))
        use24 = DateFormat.is24HourFormat(ctx)
        val locale = resources.configuration.locales[0]
        val number = NumberFormat.getIntegerInstance(locale)
        val initialHour = if (use24) initial.hour else (initial.hour + 11) % 12
        hours = PickerWheel(ctx, (if (use24) 0..23 else 1..12).map { number.format(it) }, initialHour, getString(R.string.hour), palette, haptics = true)
        number.minimumIntegerDigits = 2
        minutes = PickerWheel(ctx, (0..59).map { number.format(it) }, initial.minute, getString(R.string.minute), palette, haptics = true)
        val wheels = LinearLayout(ctx).apply { gravity = Gravity.CENTER }
        fun wheel(view: PickerWheel, label: Int) {
            wheels.wheelColumn(ctx, palette, label, view)
        }
        wheel(hours, R.string.hour)
        wheel(minutes, R.string.minute)
        if (!use24) {
            period = PickerWheel(ctx, DateFormatSymbols(locale).amPmStrings.toList(), initial.hour / 12,
                getString(R.string.meridiem), palette, loop = false, haptics = true).also { wheel(it, R.string.meridiem) }
        }
        val start = arguments.getBoolean("start")
        wheels.setPadding(ctx.dp(2), ctx.dp(14), ctx.dp(2), ctx.dp(4))
        val title = arguments.getInt("title", if (start) R.string.starts else R.string.ends)
        return calendarPopup(ctx, palette, getString(title), wheels, R.string.done) {
            (parentFragment as Listener).pickedTime(start, choice())
        }
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("time", choice().toString())
    }

    companion object {
        internal fun new(time: LocalTime, start: Boolean, palette: CalendarStyle, title: Int? = null) = EventTimePicker().apply {
            arguments = Bundle().apply {
                putString("time", time.toString())
                putBoolean("start", start)
                putString("style", palette.name)
                title?.let { putInt("title", it) }
            }
        }
    }
}
