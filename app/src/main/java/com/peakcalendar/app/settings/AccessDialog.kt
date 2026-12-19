package com.peakcalendar.app

import android.app.Dialog
import android.app.DialogFragment
import android.app.FragmentManager
import android.os.Bundle
import java.time.LocalDate

/** Single-use consent. Restoring this prompt never launches the picker or makes a network request. */
@Suppress("DEPRECATION")
class AccessDialog : DialogFragment() {
    override fun onCreateDialog(saved: Bundle?): Dialog {
        val host = activity as MainActivity
        val style = CalendarStyle.valueOf(arguments.getString("style")!!)
        val day = arguments.getString("photoDay")?.let(LocalDate::parse)
        val title = if (day == null) R.string.permission_map else R.string.permission_photos
        val help = if (day == null) R.string.permission_map_help else R.string.permission_photo_help
        val confirm = if (day == null) R.string.permission_open else R.string.permission_choose
        val info = host.label(getString(help), 16, style.ink).apply {
            setPadding(host.dp(6), host.dp(14), host.dp(6), host.dp(12))
        }
        return calendarPopup(host, style, getString(title), info, confirm) {
            if (day == null) (parentFragment as? JournalEditorDialog)?.openApprovedMap()
            else host.openPhotoPicker(day)
        }
    }

    companion object {
        internal fun ask(manager: FragmentManager, style: CalendarStyle, day: LocalDate? = null) {
            if (manager.isStateSaved || manager.findFragmentByTag("access") != null) return
            AccessDialog().apply {
                arguments = Bundle().apply {
                    putString("style", style.name)
                    putString("photoDay", day?.toString())
                }
            }.show(manager, "access")
        }
    }
}
