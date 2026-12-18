package com.peakcalendar.app

import android.app.Dialog
import android.app.DialogFragment
import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.ZoneId

@Suppress("DEPRECATION")
class ReminderPickerDialog : DialogFragment() {
    private var minutes: Int? = null
    private var lastLead = 30

    override fun onCreateDialog(saved: Bundle?): Dialog {
        val ctx = activity
        val style = CalendarStyle.valueOf(arguments.getString("style")!!)
        minutes = (saved ?: arguments).getInt("minutes", -1).takeIf { it >= 0 }
        lastLead = minutes ?: saved?.getInt("lastLead", 30) ?: 30
        val day = LocalDate.parse(arguments.getString("day"))
        val time = arguments.getString("time")?.let(LocalTime::parse)
        val start = ZonedDateTime.of(day, time ?: LocalTime.of(9, 0), ZoneId.systemDefault())
        val shell = ctx.stack().apply {
            setPadding(ctx.dp(16), ctx.dp(5), ctx.dp(16), ctx.dp(12))
            background = ctx.shape(style.paper, 22, style.edge)
            addView(sheetGrip(ctx, style, ::dismiss))
            addView(ctx.line().apply {
                addView(ctx.planIcon(R.drawable.event_bell, 24, style.ink))
                grow(ctx.label(getString(R.string.reminder), 23, style.ink, true), 9)
                addView(ctx.closeSheetButton(style, ::dismiss), ctx.dp(48), ctx.dp(48))
            })
        }
        val content = ctx.stack().apply { setPadding(0, ctx.dp(8), 0, ctx.dp(6)) }
        val enabled = Switch(ctx).apply {
            id = R.id.reminder_enabled
            minimumHeight = ctx.dp(48)
            minimumWidth = ctx.dp(48)
            contentDescription = getString(R.string.reminder)
            isChecked = minutes != null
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
            addView(enabled)
            accessibilityLiveRegion = android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        content.addView(preview)
        if (time == null) content.addView(ctx.label(getString(R.string.all_day_reminder_base), 13, style.muted).apply {
            setPadding(ctx.dp(2), ctx.dp(6), 0, 0)
        })
        val readout = LeadReadout(ctx, style)
        val slider = ReminderRuler(ctx, style, sliderMinutes)
        content.below(readout, 14)
        content.below(slider, 8)
        val quick = listOf(15, 30, 60)
        val buttons = mutableListOf<Button>()
        fun update(animateSlider: Boolean = false) {
            val instant = minutes?.let { start.minusMinutes(it.toLong()) }
            val previous = lastLead
            lastLead = minutes ?: previous
            enabled.isChecked = minutes != null
            val lead = label(ctx, lastLead)
            readout.showLead(if (minutes == null) getString(R.string.reminder_lead_time) else lead, lastLead - previous)
            if (android.os.Build.VERSION.SDK_INT >= 30) slider.stateDescription = lead
            else slider.contentDescription = getString(R.string.reminder_choice, lead)
            slider.display(sliderMinutes.indexOf(lastLead).coerceAtLeast(0), animateSlider)
            clock.text = instant?.let { ctx.timeLabel(it.toLocalTime()) } ?: getString(R.string.reminder_off)
            date.text = instant?.let { ctx.calendarDate(it.toLocalDate(), year = it.year != LocalDate.now().year) }
            date.visibility = if (instant == null) android.view.View.GONE else android.view.View.VISIBLE
            mutedBell.visibility = if (instant == null) android.view.View.VISIBLE else android.view.View.GONE
            dial.visibility = if (instant == null) android.view.View.GONE else android.view.View.VISIBLE
            if (instant != null) dial.bind(instant.toLocalTime(), style.cover, style.ink, false)
            buttons.forEachIndexed { index, button ->
                val active = quick[index] == minutes
                if (button.isSelected == active && button.text.isNotEmpty()) return@forEachIndexed
                button.isSelected = active
                button.setTextColor(if (button.isSelected) style.onHighlight else style.ink)
                button.background = ctx.ripple(style, if (button.isSelected) style.highlight else style.surface,
                    style.controlRadius, style.edge)
            }
        }
        val stacked = resources.configuration.run { screenWidthDp / fontScale.coerceAtLeast(1f) < 295 }
        content.below(ctx.line().apply {
            if (stacked) orientation = LinearLayout.VERTICAL
            for (lead in quick) {
                val choice = ctx.peakButton(style, ctx.durationText(lead)) {
                    minutes = lead
                    update(animateSlider = true)
                }.apply {
                    textSize = 14f
                    contentDescription = label(ctx, lead)
                }
                buttons += choice
                if (stacked) below(choice, 5) else grow(choice, if (lead == quick.first()) 0 else 7)
            }
        })
        enabled.setOnClickListener {
            slider.stopMotion()
            enabled.calendarHaptic()
            minutes = if (enabled.isChecked) lastLead else null
            update()
        }
        slider.onPick = {
            minutes = it
            update()
        }
        update()
        shell.addView(ScrollView(ctx).apply { addView(content) }, LinearLayout.LayoutParams(-1, -2, 1f))
        shell.addView(PopupActions(ctx, style, R.string.done, android.R.string.cancel, ::dismiss) {
            dismiss()
            (parentFragment as EventEditorDialog).pickedReminder(minutes)
        })
        return ctx.eventSheet(style, shell)
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt("lastLead", lastLead)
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
