package com.peakcalendar.app

import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.LinearLayout

/** The preset strip and custom input share one row. The pencil stays within reach while scrolling. */
internal class ReminderShortcuts(
    private val ctx: Context, private val style: CalendarStyle, private val choose: (Int) -> Unit
) {
    private val presets = mutableMapOf<Int, Button>()
    private val keyboard = ctx.getSystemService(InputMethodManager::class.java)
    private var selected: Int? = null
    private var weeks = false
    private val pencil = ImageButton(ctx).apply {
        id = R.id.reminder_custom
        contentDescription = ctx.getString(R.string.reminder_custom)
        setImageResource(R.drawable.photo_pencil)
        setColorFilter(style.ink)
        background = ctx.ripple(style, style.cover, style.controlRadius, style.edge)
        minimumHeight = ctx.dp(48)
        useAgendaPress()
        onCalendarClick { if (isSelected) closeInput() else openInput() }
    }
    private val amount = ctx.peakInput(style, R.string.reminder_amount).apply {
        id = R.id.reminder_amount
        inputType = InputType.TYPE_CLASS_NUMBER
        imeOptions = EditorInfo.IME_ACTION_DONE
        isSaveEnabled = false
        gravity = Gravity.CENTER
        setPadding(ctx.dp(4), 0, ctx.dp(4), 0)
        background = ctx.shape(style.surface, style.controlRadius, style.edge)
        setOnEditorActionListener { _, action, _ ->
            if (action != EditorInfo.IME_ACTION_DONE) return@setOnEditorActionListener false
            if (valid()) closeInput()
            true
        }
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (pencil.isSelected) preview()
            }
        })
    }
    private val daysButton = unitButton(R.id.reminder_days, R.string.reminder_days, false)
    private val weeksButton = unitButton(R.id.reminder_weeks, R.string.reminder_weeks, true)
    private val custom = ctx.line().apply {
        visibility = View.GONE
        grow(amount)
        grow(daysButton, 6)
        grow(weeksButton, 6)
    }
    private val strip = object : HorizontalScrollView(ctx) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val width = (MeasureSpec.getSize(widthMeasureSpec) - 2 * ctx.dp(6)) / 3
            val minimum = maxOf(ctx.dp(56), width)
            for (button in presets.values) if (button.minimumWidth != minimum) button.minimumWidth = minimum
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }.apply {
        id = R.id.reminder_presets
        isSaveEnabled = false
        isHorizontalScrollBarEnabled = false
        val gap = ctx.dp(6)
        addView(ctx.line().apply {
            for (lead in listOf(15, 30, 60) + dayPresets) {
                addView(shortcut(lead), LinearLayout.LayoutParams(-2, -2).apply {
                    if (childCount > 0) marginStart = gap
                })
            }
        })
        addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) showSelection(false)
        }
    }

    fun attach(content: LinearLayout, saved: Bundle?) {
        content.below(ctx.line().apply {
            grow(strip)
            grow(custom)
            addView(pencil, LinearLayout.LayoutParams(ctx.dp(48), ctx.dp(48)).apply { marginStart = ctx.dp(6) })
        })
        if (saved?.containsKey("customAmount") == true) openInput(saved)
    }

    fun save(out: Bundle) {
        if (pencil.isSelected) {
            out.putString("customAmount", amount.text.toString())
            out.putBoolean("customWeeks", weeks)
        }
    }

    private fun showSelection(animate: Boolean) {
        if (!strip.isShown || strip.width == 0) return
        val button = presets[selected] ?: return
        if (button.left >= strip.scrollX && button.right <= strip.scrollX + strip.width) return
        val left = (button.left + button.right - strip.width) / 2
        if (animate && ctx.motionAllowed()) strip.smoothScrollTo(left, 0) else strip.scrollTo(left, 0)
    }

    private fun shortcut(lead: Int): Button {
        val text = if (lead >= DAY_MINUTES) ReminderPickerDialog.dayLabel(ctx, lead) else ctx.durationText(lead)
        return ctx.peakButton(style, text) {
            closeInput()
            choose(lead)
        }.apply {
            textSize = 14f
            setSingleLine()
            setPadding(ctx.dp(3), ctx.dp(4), ctx.dp(3), ctx.dp(4))
            contentDescription = ReminderPickerDialog.label(ctx, lead)
            presets[lead] = this
        }
    }

    private fun unitButton(viewId: Int, title: Int, useWeeks: Boolean) =
        ctx.peakButton(style, ctx.getString(title)) {
            weeks = useWeeks
            preview()
        }.apply {
            id = viewId
            textSize = 14f
            setPadding(ctx.dp(2), ctx.dp(4), ctx.dp(2), ctx.dp(4))
        }

    private fun Button.highlight(active: Boolean) {
        if (isSelected == active) return
        isSelected = active
        setTextColor(if (active) style.onHighlight else style.ink)
        background = ctx.ripple(style, if (active) style.highlight else style.surface, style.controlRadius, style.edge)
    }

    fun bind(lead: Int?) {
        if (selected == lead) return
        selected = lead
        presets.forEach { (value, button) -> button.highlight(value == lead) }
        showSelection(true)
    }

    private fun openInput(saved: Bundle? = null) {
        val lead = selected ?: 0
        weeks = saved?.getBoolean("customWeeks") ?: (lead > 0 && lead % WEEK_MINUTES == 0)
        val unit = if (weeks) WEEK_MINUTES else DAY_MINUTES
        amount.setText(saved?.getString("customAmount") ?: if (lead >= unit) (lead / unit).toString() else "")
        amount.error = null
        daysButton.highlight(!weeks)
        weeksButton.highlight(weeks)
        pencil.isSelected = true
        pencil.setImageResource(R.drawable.month_previous)
        pencil.contentDescription = ctx.getString(R.string.reminder_presets)
        strip.visibility = View.GONE
        custom.visibility = View.VISIBLE
        if (saved != null) return
        custom.revealAgenda()
        amount.requestFocus()
        amount.selectAll()
        amount.post { if (amount.isShown && amount.hasFocus()) keyboard.showSoftInput(amount, InputMethodManager.SHOW_IMPLICIT) }
    }

    private fun preview() {
        amount.error = null
        daysButton.highlight(!weeks)
        weeksButton.highlight(weeks)
        ReminderScale.parse(amount.text.toString(), weeks)?.let(choose)
    }

    fun valid(): Boolean {
        if (!pencil.isSelected || ReminderScale.parse(amount.text.toString(), weeks) != null) return true
        amount.requestFocus()
        val max = Int.MAX_VALUE / if (weeks) WEEK_MINUTES else DAY_MINUTES
        amount.error = ctx.getString(R.string.reminder_range, max)
        return false
    }

    fun closeInput() {
        if (!pencil.isSelected) return
        pencil.isSelected = false
        pencil.setImageResource(R.drawable.photo_pencil)
        pencil.contentDescription = ctx.getString(R.string.reminder_custom)
        keyboard.hideSoftInputFromWindow(amount.windowToken, 0)
        amount.clearFocus()
        custom.visibility = View.GONE
        strip.visibility = View.VISIBLE
        strip.revealAgenda()
        strip.post { showSelection(false) }
    }
}
