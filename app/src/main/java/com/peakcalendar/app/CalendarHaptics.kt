package com.peakcalendar.app

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.View

internal var Context.touchVibrations: Boolean
    get() = getSharedPreferences("appearance", Context.MODE_PRIVATE).getBoolean("touchVibrations", true)
    set(value) {
        getSharedPreferences("appearance", Context.MODE_PRIVATE).edit().putBoolean("touchVibrations", value).apply()
    }

internal fun View.calendarHaptic(effect: Int = HapticFeedbackConstants.VIRTUAL_KEY) {
    if (context.touchVibrations) performHapticFeedback(effect)
}

internal fun View.onCalendarClick(action: () -> Unit) {
    setOnClickListener {
        calendarHaptic()
        action()
    }
}
