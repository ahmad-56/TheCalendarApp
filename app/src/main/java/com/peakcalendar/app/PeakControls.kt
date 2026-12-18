package com.peakcalendar.app

import android.app.Dialog
import android.content.Context
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*

internal fun Context.stack(pad: Int = 0) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
}

internal fun LinearLayout.addBetaLabel(style: CalendarStyle) {
    val label = context.planTag(style, context.getString(R.string.beta_version), style.tileTwo)
    addView(label, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = context.dp(8) })
}

internal fun Context.line() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
internal fun LinearLayout.grow(view: View, gap: Int = 0) = addView(view,
    LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = context.dp(gap) })

internal fun LinearLayout.below(view: View, gap: Int = 8) = addView(view,
    LinearLayout.LayoutParams(-1, -2).apply { topMargin = context.dp(gap) })

internal fun Context.arrowButton(style: CalendarStyle, label: Int, next: Boolean = false, click: () -> Unit) =
    ImageButton(this).apply {
        contentDescription = context.getString(label)
        setImageResource(if (next) R.drawable.month_next else R.drawable.month_previous)
        setColorFilter(style.ink)
        background = ripple(style, style.surface, style.controlRadius, style.edge)
        useAgendaPress()
        onCalendarClick(click)
    }

internal fun Context.peakButton(s: CalendarStyle, value: String, selected: Boolean = false, click: () -> Unit) =
    Button(this).apply {
        text = value
        isAllCaps = false
        typeface = resources.getFont(R.font.dm_sans_medium)
        textSize = 15f
        minWidth = 0
        minimumWidth = 0
        minHeight = dp(48)
        setTextColor(if (selected) s.onHighlight else s.ink)
        background = ripple(s, if (selected) s.highlight else s.surface, s.controlRadius, s.edge)
        setPadding(dp(8), dp(6), dp(8), dp(6))
        useAgendaPress()
        onCalendarClick { click() }
    }

internal fun Context.peakInput(s: CalendarStyle, placeholder: Int, initial: String = "") = EditText(this).apply {
    hint = getString(placeholder)
    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
    setSingleLine()
    typeface = resources.getFont(R.font.dm_sans)
    setTextColor(s.ink)
    setHintTextColor(s.muted)
    textSize = 16f
    minimumHeight = dp(48)
    background = shape(s.paper, s.controlRadius, s.edge)
    setPadding(dp(12), dp(8), dp(12), dp(8))
    setText(initial)
}

internal fun Context.choices(s: CalendarStyle, title: Int, items: List<String>, selected: Int = -1,
    choose: (Int) -> Unit) {
    val content = stack()
    val dialog: Dialog = calendarPopup(this, s, getString(title), content)
    items.forEachIndexed { index, name ->
        content.below(peakButton(s, name, index == selected) {
            dialog.dismiss()
            choose(index)
        })
    }
    dialog.show()
}

internal const val DEFAULT_REMINDERS = "defaultReminders"

// An explicitly empty selection means off. Only an unset preference gets the initial lead.
internal var Context.defaultReminders: Set<Int>
    get() = getSharedPreferences("appearance", Context.MODE_PRIVATE)
        .getString(DEFAULT_REMINDERS, null)?.leads() ?: setOf(30)
    set(value) {
        getSharedPreferences("appearance", Context.MODE_PRIVATE).edit()
            .putString(DEFAULT_REMINDERS, value.encoded()).apply()
    }

internal fun Context.defaults(calendar: PeakCalendar): Set<Int> = calendar.defaults ?: defaultReminders
