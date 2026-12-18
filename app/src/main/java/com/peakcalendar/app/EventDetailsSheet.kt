package com.peakcalendar.app

import android.os.Bundle
import java.time.LocalDate

/** A long press keeps the read-only view available alongside single-tap editing. */
internal fun android.view.View.previewOnHold(event: CalendarEvent) {
    val host = context as? MainActivity ?: return
    setOnLongClickListener { host.showEvent(event); true }
}

@Suppress("DEPRECATION")
class EventDetailsSheet : PlannerSheet() {
    override val heading = R.string.event_summary
    private var current: CalendarEvent? = null
    override val icon get() = if (current?.starred == true) R.drawable.key_star else R.drawable.find_clock

    override fun action() = host.peakButton(style, getString(R.string.edit_event), true) {
        val item = current ?: return@peakButton
        (fragmentManager.findFragmentByTag(DayAgendaDialog.TAG) as? DayAgendaDialog)?.dismiss()
        dismiss()
        host.editEventOn(item.date, item)
    }.apply { id = R.id.edit_summary }

    override fun populate() {
        val event = store.events.firstOrNull { it.id == arguments.getString("event") }
        if (event == null) {
            dismissAllowingStateLoss()
            return
        }
        current = event
        val compact = resources.configuration.fontScale > 1.25f || resources.configuration.screenHeightDp < 420
        val inline = event.title.length <= (if (compact) 13 else 22) && !event.title.contains('\n')
        setHeading(if (inline) event.title else getString(heading))
        content.removeAllViews()
        val card = host.planCard(style, if (event.starred) style.starSurface else style.surface)
        content.below(card, 4)
        if (!inline) card.addView(host.label(event.title, 19, style.ink, true).apply {
            setPadding(host.dp(12), host.dp(12), host.dp(12), 0)
        })
        val year = LocalDate.now().year
        fun date(day: LocalDate) = host.calendarDate(day, year = day.year != year)
        val start = event.start?.let { host.timeLabel(it) } ?: getString(R.string.all_day)
        val end = event.end?.let { host.timeLabel(it) }
        card.addView(host.line().apply {
            setPadding(host.dp(12), host.dp(14), host.dp(12), host.dp(14))
            if (!compact) addView(host.dateTile(style, event.date,
                if (event.starred) style.starAccent else style.cover), host.dp(54), -2)
            grow(host.stack().apply {
                addView(host.label(date(event.date), 16, style.ink, true))
                val same = event.endDate == event.date
                val time = if (same && end != null) getString(R.string.plan_range, start, end) else start
                below(host.label(time, 15, style.muted), 3)
                if (!same) {
                    below(host.label(date(event.endDate), 16, style.ink, true))
                    if (end != null) below(host.label(end, 15, style.muted), 3)
                }
            }, if (compact) 0 else 12)
        })
        fun field(label: Int, value: String) {
            if (value.isBlank()) return
            card.separator(style)
            card.addView(host.stack().apply {
                setPadding(host.dp(13), host.dp(10), host.dp(13), host.dp(10))
                addView(host.label(getString(label), 13, style.muted, true))
                below(host.label(value, 16, style.ink), 3)
            })
        }
        field(R.string.journal_location, event.location)
        field(R.string.prep_note, event.prepNote)
        field(R.string.reminder, event.reminders.sorted().joinToString("\n") { ReminderPickerDialog.label(host, it) })
        field(R.string.notes, event.notes)
    }

    companion object {
        internal const val TAG = "event-summary"
        internal fun new(id: String) = EventDetailsSheet().apply {
            arguments = Bundle().apply { putString("event", id) }
        }
    }
}
