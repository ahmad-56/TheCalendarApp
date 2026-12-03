package com.peakcalendar.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

internal fun CalendarStyle.applyLauncherIcon(context: Context) {
    val manager = context.packageManager
    val names = mapOf(CalendarStyle.SORBET to "SorbetLauncher", CalendarStyle.CITRUS to "CitrusLauncher",
        CalendarStyle.MIDNIGHT to "MidnightLauncher")
    val changes = names.mapNotNull { (style, name) ->
        val component = ComponentName(context, "com.peakcalendar.app.$name")
        val enabled = when (manager.getComponentEnabledSetting(component)) {
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> style == CalendarStyle.SORBET
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            else -> false
        }
        if (enabled == (style == this)) null else component to if (style == this)
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    }
    if (changes.isEmpty()) return
    if (Build.VERSION.SDK_INT >= 33) {
        manager.setComponentEnabledSettings(changes.map { (component, state) ->
            PackageManager.ComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
        })
    } else {
        changes.sortedBy { it.second }.forEach { (component, state) ->
            manager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
        }
    }
}
