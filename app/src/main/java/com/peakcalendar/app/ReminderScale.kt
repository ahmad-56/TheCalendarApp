package com.peakcalendar.app

import java.time.ZonedDateTime

internal const val DAY_MINUTES = 24 * 60
internal const val WEEK_MINUTES = 7 * DAY_MINUTES
internal val dayPresets = listOf(DAY_MINUTES, 2 * DAY_MINUTES, 3 * DAY_MINUTES, WEEK_MINUTES)

// Keep the old minute and hour indices. Longer leads occupy one tick per calendar day.
internal object ReminderScale {
    private val short = (0..60).toList() + (65..180 step 5) + (195..360 step 15) + (420..1380 step 60)
    fun minutes(index: Int): Int = short.getOrNull(index) ?: (index - short.size + 1) * DAY_MINUTES

    fun index(minutes: Int): Int = if (minutes >= DAY_MINUTES) {
        short.size - 1 + minutes / DAY_MINUTES
    } else {
        val position = short.binarySearch(minutes)
        if (position >= 0) position else -position - 1
    }

    fun parse(amount: String, weeks: Boolean): Int? {
        val unit = if (weeks) WEEK_MINUTES else DAY_MINUTES
        val count = amount.toIntOrNull() ?: return null
        return if (count in 1..Int.MAX_VALUE / unit) count * unit else null
    }
}

// Calendar days stay at the event's local clock time when daylight saving changes.
internal fun ZonedDateTime.reminderTime(minutes: Int): ZonedDateTime =
    if (minutes > 0 && minutes % DAY_MINUTES == 0) minusDays((minutes / DAY_MINUTES).toLong())
    else minusMinutes(minutes.toLong())
