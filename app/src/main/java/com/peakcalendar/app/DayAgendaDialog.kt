package com.peakcalendar.app

import android.app.Activity
import android.app.Dialog
import android.app.DialogFragment
import android.os.Bundle
import android.widget.LinearLayout
import java.time.LocalDate

@Suppress("DEPRECATION")
class DayAgendaDialog : DialogFragment() {
    private val day get() = LocalDate.ofEpochDay(arguments.getLong("day"))
    private val style get() = CalendarStyle.valueOf(requireNotNull(arguments.getString("style")))
    private val store get() = EventStore.get(activity.application)
    private lateinit var list: LinearLayout
    private var shown: List<CalendarEvent>? = null
    private val refresh = { renderEvents() }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val host = activity as MainActivity
        list = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, host.dp(10), 0, 0)
        }
        shown = null
        val actions = PopupActions(host, style, R.string.done, R.string.add_event,
            { edit(null) }, { dismiss() })
        return calendarPopup(host, style, host.calendarDate(day), list, actions)
    }

    private fun edit(event: CalendarEvent?) {
        val host = activity as MainActivity
        dismiss()
        host.editEventOn(day, event)
    }

    override fun onStart() {
        super.onStart()
        store.observe(refresh)
        renderEvents()
    }

    override fun onStop() {
        store.remove(refresh)
        super.onStop()
    }

    private fun renderEvents() {
        val host = activity
        val entries = if (store.loading) null else store.events.onDate(day)
        if (entries == shown && list.childCount > 0) return
        shown = entries
        list.removeAllViews()
        if (entries.isNullOrEmpty()) {
            val text = if (entries == null) R.string.calendar_loading else R.string.no_events
            list.addView(host.label(getString(text), 16, style.ink).apply {
                background = host.shape(style.tileOne, style.controlRadius)
                setPadding(host.dp(14), host.dp(16), host.dp(14), host.dp(16))
            })
        } else {
            entries.forEachIndexed { index, event ->
                val row = AgendaEventRow(host, style, event, day, showNotes = true).apply {
                    onCalendarClick { edit(event) }
                }
                list.addView(row, LinearLayout.LayoutParams(-1, -2).apply {
                    if (index > 0) topMargin = host.dp(5)
                })
            }
        }
    }

    companion object {
        internal const val TAG = "day-agenda"

        internal fun open(host: Activity, day: LocalDate, style: CalendarStyle) {
            val manager = host.fragmentManager
            if (manager.isStateSaved || manager.findFragmentByTag(TAG) != null) return
            val dialog = DayAgendaDialog().apply {
                arguments = Bundle().apply {
                    putLong("day", day.toEpochDay())
                    putString("style", style.name)
                }
            }
            manager.beginTransaction().add(dialog, TAG).commitNow()
        }
    }
}
