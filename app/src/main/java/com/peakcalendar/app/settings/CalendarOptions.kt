package com.peakcalendar.app

import android.content.Context
import android.view.View
import android.widget.*

internal fun MainActivity.calendarOptions(style: CalendarStyle, list: LinearLayout) {
    val store = EventStore.get(application)
    list.removeAllViews()
    list.below(label(getString(R.string.calendar_usage), 14, style.muted))
    fun editor(original: PeakCalendar?) {
        val item = original ?: PeakCalendar(name = "", color = EventColor.CORAL)
        val fields = stack(6)
        val name = peakInput(style, R.string.new_calendar_name, item.name)
        fields.below(name)
        val visible = option(style, R.string.show_calendar, item.visible) {}
        val colors = stack()
        var color = item.color
        fun render() {
            colors.removeAllViews()
            EventColor.entries.chunked(3).forEach { choices ->
                colors.below(line().apply {
                    for (option in choices) {
                        grow(peakButton(style, getString(option.label), color == option) {
                            color = option
                            render()
                        }.apply {
                            isSelected = color == option
                            setCompoundDrawablesRelativeWithIntrinsicBounds(
                                shape(option.argb, 8, style.edge).apply { setSize(dp(14), dp(14)) }, null, null, null)
                        }, 4)
                    }
                })
            }
        }
        render()
        fields.addView(colors)
        fields.below(visible)
        val offsets = stack()
        val defaults = alertOptions(style, offsets, defaults(item))
        val inherit = option(style, R.string.inherit_alerts, item.defaults == null) {
            offsets.visibility = if (it) View.GONE else View.VISIBLE
        }
        fields.below(inherit)
        offsets.visibility = if (inherit.isChecked) View.GONE else View.VISIBLE
        fields.addView(offsets)
        val dialog = calendarPopup(this, style, getString(R.string.manage_calendars), fields, R.string.save) {
            if (name.text.isNotBlank()) store.saveCalendar(item.copy(name = name.text.toString().trim(),
                color = color, visible = visible.isChecked, defaults = if (inherit.isChecked) null else defaults.toSet())) {
                if (!isDestroyed) calendarOptions(style, list)
            }
        }
        val save = dialog.findViewById<Button>(R.id.save_event)
        save.isEnabled = name.text.isNotBlank()
        name.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: android.text.Editable?) { save.isEnabled = !s.isNullOrBlank() }
        })
        dialog.show()
    }
    for (item in store.calendars) {
        list.addView(settingLink(style, item.name + if (item.visible) "" else " · " + getString(R.string.calendar_hidden)) {
            editor(item)
        }.apply {
            compoundDrawableTintList = null
            val arrow = compoundDrawablesRelative[2].mutate().apply { setTint(style.ink) }
            setCompoundDrawablesRelativeWithIntrinsicBounds(
                shape(item.color.argb, 10, style.edge).apply { setSize(dp(18), dp(18)) }, null, arrow, null)
        })
    }
    list.below(peakButton(style, getString(R.string.add_calendar), true) { editor(null) })
}

internal fun Context.option(style: CalendarStyle, title: Int, checked: Boolean, change: (Boolean) -> Unit) =
    Switch(this).apply {
        setText(title)
        typeface = resources.getFont(R.font.dm_sans_medium)
        setTextColor(style.ink)
        textSize = 16f
        minimumHeight = dp(52)
        setPadding(dp(12), dp(6), dp(12), dp(6))
        background = ripple(style, style.paper, style.controlRadius, style.edge)
        switchPadding = dp(10)
        isChecked = checked
        setOnCheckedChangeListener { _, enabled -> calendarHaptic(); change(enabled) }
    }

internal fun Context.defaultReminderControl(style: CalendarStyle, initial: Set<Int>, save: (Set<Int>) -> Unit): Button {
    var current = initial
    fun summary(): String {
        val first = ReminderPickerDialog.label(this, current.minOrNull())
        val value = if (current.size <= 1) first else getString(R.string.reminder_summary, first, current.size - 1)
        return getString(R.string.auto_alerts) + " · " + value
    }
    val control = settingLink(style, summary()) {}.apply { id = R.id.default_reminders }
    control.onCalendarClick {
        val alerts = stack(8)
        val selections = alertOptions(style, alerts, current)
        calendarPopup(this, style, getString(R.string.auto_alerts), alerts, R.string.save) {
            current = selections.toSet()
            save(current)
            control.text = summary()
        }.show()
    }
    return control
}

internal fun Context.alertOptions(style: CalendarStyle, box: LinearLayout, current: Set<Int>): MutableSet<Int> {
    val selected = current.toMutableSet()
    box.below(label(getString(R.string.earlier_alert), 14, style.muted))
    for (lead in (listOf(0, 5, 15, 30, 60) + dayPresets + current).distinct().sorted()) {
        box.addView(CheckBox(this).apply {
            text = ReminderPickerDialog.label(this@alertOptions, lead)
            setTextColor(style.ink)
            typeface = resources.getFont(R.font.dm_sans_medium)
            minimumHeight = dp(48)
            isChecked = lead in current
            setOnCheckedChangeListener { _, enabled ->
                calendarHaptic()
                if (enabled) selected.add(lead) else selected.remove(lead)
            }
        })
    }
    return selected
}
