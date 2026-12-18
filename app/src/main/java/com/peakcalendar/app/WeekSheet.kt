package com.peakcalendar.app

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Suppress("DEPRECATION")
class WeekSheet : PlannerSheet() {
    private val first get() = LocalDate.ofEpochDay(arguments.getLong("first"))
    private val selected get() = LocalDate.ofEpochDay(arguments.getLong("selected"))
    private var duration = 60
    private var window = DayWindow.DAY
    private var conflicts = false
    private var jump = true
    override val heading get() = R.string.find_time
    override val icon get() = if (conflicts) R.drawable.agenda_warning else R.drawable.find_clock

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        conflicts = (state ?: arguments).getBoolean("conflicts")
        duration = state?.getInt("duration", 60) ?: 60
        window = DayWindow.entries[state?.getInt("window") ?: 0]
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putBoolean("conflicts", conflicts)
        out.putInt("duration", duration)
        out.putInt("window", window.ordinal)
    }

    private fun options(label: Int, values: List<String>, current: Int, action: (Int) -> Unit) {
        content.below(host.label(getString(label), 14, style.ink, true), 8)
        val row = host.line()
        val narrow = resources.configuration.fontScale > 1.4f
        if (narrow) row.orientation = LinearLayout.VERTICAL
        values.forEachIndexed { i, name ->
            val button = host.peakButton(style, name, i == current) {
                if (i != current) {
                    action(i)
                    populate()
                }
            }.apply {
                isSelected = i == current
                textSize = 14f
                setPadding(host.dp(3), host.dp(5), host.dp(3), host.dp(5))
            }
            if (narrow) row.below(button, 4) else row.grow(button, if (i == 0) 0 else 6)
        }
        content.below(row, 5)
    }

    override fun populate() {
        val now = LocalDateTime.now()
        val week = store.events.byDay(first, first.plusDays(6))
        val plan = PlannedDay(selected, week.getValue(selected))
        content.removeAllViews()
        if (conflicts && plan.overlaps.isNotEmpty()) {
            setHeading(host.overlapTitle(plan))
            plan.overlaps.forEach { collision ->
                content.below(host.label(host.planDate(selected) + " · " + host.timeRange(collision.interval),
                    15, style.ink, true), 12)
                val card = host.planCard(style)
                for (event in collision.events) {
                    if (card.childCount > 0) card.separator(style)
                    card.addView(host.weekEntry(style, selected, event) {
                        dismiss()
                        host.editEventOn(event.date, event)
                    })
                }
                content.below(card)
            }
            if (selected >= now.toLocalDate()) content.below(host.peakButton(style, getString(R.string.find_another), true) {
                conflicts = false
                jump = true
                scroll.scrollTo(0, 0)
                populate()
            }, 16)
            return
        }
        conflicts = false
        setHeading(getString(R.string.find_time))
        val choices = listOf(30, 60, 90)
        options(R.string.plan_duration, choices.map { if (it == 60) getString(R.string.plan_hour)
            else getString(R.string.plan_minutes, it) }, choices.indexOf(duration)) { duration = choices[it] }
        options(R.string.plan_part, DayWindow.entries.map {
            getString(R.string.plan_range, host.planTime(LocalTime.of(it.start, 0)), host.planTime(LocalTime.of(it.end, 0)))
        }, window.ordinal) { window = DayWindow.entries[it] }

        var any = false
        var target: View? = null
        for ((date, events) in week) {
            if (date < now.toLocalDate() || date.year !in 1..9999) continue
            val day = PlannedDay(date, events)
            val openings = day.openings(now, duration, window)
            if (openings.isEmpty() && !day.unknownEnd) continue
            val name = when (date) {
                now.toLocalDate() -> getString(R.string.today) + ", " + host.planDate(date, false)
                now.toLocalDate().plusDays(1) -> getString(R.string.tomorrow) + ", " + host.planDate(date, false)
                else -> host.planDate(date)
            }
            val heading = host.label(name, 16, style.ink, true)
            if (date == selected) target = heading
            content.below(heading, 16)
            if (openings.isNotEmpty()) {
                any = true
                val card = host.planCard(style)
                openings.forEach { gap ->
                    if (card.childCount > 0) card.separator(style)
                    card.addView(host.line().apply {
                        id = R.id.week_slot
                        minimumHeight = host.dp(56)
                        setPadding(host.dp(12), host.dp(6), host.dp(10), host.dp(6))
                        background = host.ripple(style, android.graphics.Color.TRANSPARENT, 12)
                        val range = host.timeRange(gap)
                        val size = getString(R.string.plan_open, host.durationText(gap.minutes))
                        val narrow = resources.configuration.fontScale > 1.2f || resources.configuration.screenWidthDp < 360
                        val text = host.label(range, 15, style.ink, true)
                        val tag = host.planTag(style, size, style.tileOne)
                        if (narrow) grow(host.stack().apply {
                            addView(text)
                            addView(tag, -2, -2)
                        }) else {
                            grow(text)
                            addView(tag)
                        }
                        addView(host.planIcon(R.drawable.month_next, 18, style.ink))
                        contentDescription = listOf(name, range, size, getString(R.string.add_event)).joinToString(", ")
                        isFocusable = true
                        onCalendarClick { openSlot(gap) }
                    })
                }
                content.below(card, 6)
            }
            if (day.unknownEnd) content.below(host.label(getString(R.string.end_unknown), 14, style.muted))
        }
        if (!any) content.below(host.label(getString(R.string.plan_none), 15, style.muted), 16)
        if (jump) {
            jump = false
            target?.let { view -> scroll.post {
                if (view.isAttachedToWindow && view.top + host.dp(86) > scroll.height)
                    scroll.scrollTo(0, view.top - host.dp(8))
            } }
        }
    }

    private fun openSlot(gap: Opening) {
        val date = gap.start.toLocalDate()
        val current = PlannedDay(date, store.events.onDate(date)).openings(LocalDateTime.now(), duration, window)
        val end = gap.start.plusMinutes(duration.toLong())
        if (current.none { it.start <= gap.start && it.end >= end }) {
            populate()
            host.showError(R.string.slot_changed)
            return
        }
        dismiss()
        if (host.fragmentManager.findFragmentByTag("event-editor") == null)
            EventEditorDialog.new(date, null, style, opening = Opening(gap.start, end))
                .show(host.fragmentManager, "event-editor")
    }

    companion object {
        fun show(host: MainActivity, first: LocalDate, date: LocalDate, conflicts: Boolean) {
            if (host.fragmentManager.findFragmentByTag(TAG) != null) return
            WeekSheet().apply {
                arguments = Bundle().apply {
                    putLong("first", first.toEpochDay())
                    putLong("selected", date.toEpochDay())
                    putBoolean("conflicts", conflicts)
                }
            }.show(host.fragmentManager, TAG)
        }
    }
}
