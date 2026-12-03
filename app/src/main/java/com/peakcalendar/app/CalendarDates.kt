package com.peakcalendar.app

import android.content.Context
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.TextStyle
import java.util.Locale

internal fun LocalDate.englishMonthDay(locale: Locale): String {
    val suffix = when {
        dayOfMonth in 11..13 -> "th"
        dayOfMonth % 10 == 1 -> "st"
        dayOfMonth % 10 == 2 -> "nd"
        dayOfMonth % 10 == 3 -> "rd"
        else -> "th"
    }
    return "$dayOfMonth$suffix " + month.getDisplayName(TextStyle.FULL, locale)
}

internal fun Context.calendarDate(date: LocalDate, weekday: Boolean = true, year: Boolean = false): String {
    val locale = resources.configuration.locales[0]
    if (locale.language == "en") {
        val prefix = if (weekday) date.dayOfWeek.getDisplayName(TextStyle.FULL, locale) + ", " else ""
        return prefix + date.englishMonthDay(locale) + if (year) " " + date.year else ""
    }
    val skeleton = (if (weekday) "EEEE" else "") + "MMMMd" + (if (year) "y" else "")
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton)
    return date.format(DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale)))
}
