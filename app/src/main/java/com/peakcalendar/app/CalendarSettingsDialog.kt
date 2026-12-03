package com.peakcalendar.app

import android.app.Dialog
import android.app.DialogFragment
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.Spinner
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.temporal.WeekFields

@Suppress("DEPRECATION")
class CalendarSettingsDialog : DialogFragment() {
    private var start: DayOfWeek? = null

    override fun onCreateDialog(saved: Bundle?): Dialog {
        val host = activity as MainActivity
        val style = CalendarStyle.valueOf(arguments.getString("style")!!)
        start = (saved ?: arguments).getString("firstDay")?.let(DayOfWeek::valueOf)
        val content = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(host.dp(2), host.dp(12), host.dp(2), host.dp(4))
        }
        val importCard = LinearLayout(host).apply {
            id = R.id.import_calendar
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = host.ripple(style, style.tileOne, 17, style.edge)
            setPadding(host.dp(14), host.dp(12), host.dp(12), host.dp(12))
            isFocusable = true
            useAgendaPress()
            setOnClickListener { host.chooseCalendarFile() }
            val labels = LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                addView(host.label(getString(R.string.import_calendar), 18, style.ink, true))
                addView(host.label(getString(R.string.import_hint), 14, style.ink))
            }
            addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
            addView(host.label("›", 28, style.ink).apply { gravity = Gravity.CENTER }, host.dp(30), -2)
        }
        content.addView(importCard)
        content.addView(host.label(getString(R.string.first_weekday), 14, style.ink, true).apply {
            setPadding(host.dp(2), host.dp(16), 0, host.dp(5))
            labelFor = R.id.first_weekday
        })
        val locale = resources.configuration.locales[0]
        val regional = WeekFields.of(locale).firstDayOfWeek
        val days = listOf(null) + (0L..6L).map(regional::plus)
        fun choice(index: Int): String = days[index]?.getDisplayName(TextStyle.FULL, locale)
            ?: getString(R.string.device_weekday, regional.getDisplayName(TextStyle.FULL, locale))
        content.addView(Spinner(host, Spinner.MODE_DROPDOWN).apply {
            id = R.id.first_weekday
            background = host.ripple(style, style.paper, 14, style.edge)
            setPopupBackgroundDrawable(host.shape(style.surface, 14, style.edge))
            adapter = object : BaseAdapter() {
                override fun getCount() = days.size
                override fun getItem(index: Int) = days[index]
                override fun getItemId(index: Int) = index.toLong()
                private fun label(index: Int, closed: Boolean) =
                    host.label(choice(index) + if (closed) "  ▾" else "", 16, style.ink).apply {
                        setPadding(host.dp(12), host.dp(4), host.dp(8), host.dp(4))
                        minimumHeight = host.dp(48)
                        gravity = Gravity.CENTER_VERTICAL
                    }
                override fun getView(i: Int, view: View?, parent: ViewGroup) = label(i, true)
                override fun getDropDownView(i: Int, view: View?, parent: ViewGroup) = label(i, false)
            }
            setSelection(days.indexOf(start))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>) = Unit
                override fun onItemSelected(parent: AdapterView<*>, view: View?, index: Int, id: Long) {
                    if (days[index] != start) {
                        start = days[index]
                        host.applySettings(style, start)
                    }
                }
            }
        })
        return calendarPopup(host, style, getString(R.string.settings), content,
            PopupActions(host, style, R.string.done, null, {}, ::dismiss))
    }

    override fun onSaveInstanceState(state: Bundle) {
        super.onSaveInstanceState(state)
        state.putString("firstDay", start?.name)
    }

    companion object {
        internal fun new(style: CalendarStyle, day: DayOfWeek?) = CalendarSettingsDialog().apply {
            arguments = Bundle().apply { putString("style", style.name); putString("firstDay", day?.name) }
        }
    }
}
