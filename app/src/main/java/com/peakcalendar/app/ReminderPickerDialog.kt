package com.peakcalendar.app

import android.app.Dialog
import android.app.DialogFragment
import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.ZoneId

@Suppress("DEPRECATION")
class ReminderPickerDialog : DialogFragment() {
    private var minutes: Int? = null

    override fun onCreateDialog(saved: Bundle?): Dialog {
        val ctx = activity
        val style = CalendarStyle.valueOf(arguments.getString("style")!!)
        minutes = (saved ?: arguments).getInt("minutes", -1).takeIf { it >= 0 }
        val day = LocalDate.parse(arguments.getString("day"))
        val time = arguments.getString("time")?.let(LocalTime::parse)
        val start = ZonedDateTime.of(day, time ?: LocalTime.of(9, 0), ZoneId.systemDefault())
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, ctx.dp(12), 0, 0)
        }
        val dial = EventDial(ctx)
        val mutedBell = android.widget.ImageView(ctx).apply {
            setImageResource(R.drawable.reminder_off)
            setColorFilter(style.muted)
            scaleType = android.widget.ImageView.ScaleType.CENTER
            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val clock = ctx.label("", 22, style.ink, true)
        val date = ctx.label("", 14, style.ink)
        val preview = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = ctx.shape(style.tileOne, style.controlRadius)
            setPadding(ctx.dp(12), ctx.dp(12), ctx.dp(12), ctx.dp(12))
            addView(android.widget.FrameLayout(ctx).apply {
                addView(dial)
                addView(mutedBell)
            }, ctx.dp(48), ctx.dp(48))
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                addView(clock)
                addView(date)
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ctx.dp(12) })
            accessibilityLiveRegion = android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        content.addView(preview)
        if (time == null) content.addView(ctx.label(getString(R.string.all_day_reminder_base), 13, style.muted).apply {
            setPadding(ctx.dp(2), ctx.dp(6), 0, 0)
        })
        val readout = ctx.label("", 15, style.ink, true)
        val slider = SeekBar(ctx).apply {
            id = R.id.reminder_slider
            contentDescription = getString(R.string.reminder_lead_time)
            max = sliderMinutes.lastIndex
            keyProgressIncrement = 1
            thumbTintList = ColorStateList.valueOf(style.highlight)
            progressTintList = ColorStateList.valueOf(style.highlight)
            progressBackgroundTintList = ColorStateList.valueOf(style.rule)
        }
        val custom = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = ctx.shape(style.paper, style.controlRadius, style.edge)
            setPadding(ctx.dp(12), ctx.dp(8), ctx.dp(12), ctx.dp(8))
            addView(readout)
            addView(slider, -1, ctx.dp(44))
            addView(LinearLayout(ctx).apply {
                addView(ctx.label(getString(R.string.slider_start), 12, style.muted), LinearLayout.LayoutParams(0, -2, 1f))
                addView(ctx.label(getString(R.string.slider_end), 12, style.muted))
            })
        }
        content.addView(custom, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(8) })
        content.addView(ctx.label(getString(R.string.reminder_quick_choices), 15, style.ink, true).apply {
            setPadding(ctx.dp(2), ctx.dp(12), 0, 0)
        })
        val labels = resources.getStringArray(R.array.reminder_offsets)
        val buttons = mutableListOf<Button>()
        fun update(animateSlider: Boolean = false) {
            val instant = minutes?.let { start.minusMinutes(it.toLong()) }
            val lead = label(ctx, minutes)
            readout.text = getString(R.string.reminder_choice, lead)
            if (android.os.Build.VERSION.SDK_INT >= 30) slider.stateDescription = lead
            else slider.contentDescription = getString(R.string.reminder_choice, lead)
            val position = sliderMinutes.indexOf(minutes ?: 0).coerceAtLeast(0)
            if (slider.progress != position) slider.setProgress(position, animateSlider && ctx.motionAllowed())
            clock.text = instant?.let { ctx.timeLabel(it.toLocalTime()) } ?: getString(R.string.reminder_off)
            date.text = instant?.let { ctx.calendarDate(it.toLocalDate(), year = it.year != LocalDate.now().year) }
            date.visibility = if (instant == null) android.view.View.GONE else android.view.View.VISIBLE
            mutedBell.visibility = if (instant == null) android.view.View.VISIBLE else android.view.View.GONE
            dial.visibility = if (instant == null) android.view.View.GONE else android.view.View.VISIBLE
            if (instant != null) dial.bind(instant.toLocalTime(), style.cover, style.ink, false)
            buttons.forEachIndexed { index, button ->
                val active = leads[index] == minutes
                if (button.isSelected == active && button.text.isNotEmpty()) return@forEachIndexed
                button.isSelected = active
                button.text = if (button.isSelected) "✓  " + labels[index] else labels[index]
                button.contentDescription = labels[index]
                button.setTextColor(if (button.isSelected) style.onHighlight else style.ink)
                button.background = ctx.ripple(style, if (button.isSelected) style.highlight else style.paper,
                    style.controlRadius, style.edge)
            }
        }
        val width = resources.configuration.screenWidthDp / resources.configuration.fontScale.coerceAtLeast(1f)
        val groups = listOf(listOf(0)) + (1 until labels.size).chunked(if (width >= 340) 2 else 1)
        for (group in groups) {
            val row = LinearLayout(ctx)
            for (index in group) {
                val button = Button(ctx).apply {
                    isAllCaps = false
                    textSize = 14f
                    typeface = resources.getFont(R.font.dm_sans_medium)
                    minimumHeight = ctx.dp(48)
                    minWidth = 0
                    setPadding(ctx.dp(6), ctx.dp(6), ctx.dp(6), ctx.dp(6))
                    onCalendarClick { minutes = leads[index]; update(animateSlider = true) }
                }
                buttons += button
                row.addView(button, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    if (index != group.first()) marginStart = ctx.dp(6)
                })
            }
            content.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(6) })
        }
        slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    minutes = sliderMinutes[progress]
                    update()
                }
            }
            override fun onStopTrackingTouch(bar: SeekBar) {
                minutes = sliderMinutes[bar.progress]
                update()
            }
        })
        update()
        return calendarPopup(ctx, style, getString(R.string.reminder), content,
            PopupActions(ctx, style, R.string.done, android.R.string.cancel, ::dismiss) {
                dismiss()
                (parentFragment as EventEditorDialog).pickedReminder(minutes)
            })
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt("minutes", minutes ?: -1)
    }

    companion object {
        private val leads = listOf(null, 0, 5, 15, 30, 60, 1440)
        private val sliderMinutes = (0..60).toList() + (65..180 step 5) + (195..360 step 15) + (420..1440 step 60)

        internal fun label(ctx: Context, minutes: Int?): String {
            val preset = leads.indexOf(minutes)
            if (preset >= 0) return ctx.resources.getStringArray(R.array.reminder_offsets)[preset]
            val total = requireNotNull(minutes)
            val hours = total / 60
            val remainder = total % 60
            val parts = listOfNotNull(
                if (hours > 0) ctx.resources.getQuantityString(R.plurals.lead_hours, hours, hours) else null,
                if (remainder > 0) ctx.resources.getQuantityString(R.plurals.lead_minutes, remainder, remainder) else null
            )
            return ctx.getString(R.string.before_event, parts.joinToString(" "))
        }
        internal fun new(style: CalendarStyle, minutes: Int?, day: LocalDate, time: LocalTime?) =
            ReminderPickerDialog().apply {
                arguments = Bundle().apply {
                    putString("style", style.name)
                    putInt("minutes", minutes ?: -1)
                    putString("day", day.toString())
                    putString("time", time?.toString())
                }
            }
    }
}
