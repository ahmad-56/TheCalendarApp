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
    val numeric = getSharedPreferences("appearance", Context.MODE_PRIVATE).getBoolean("numeric", false)
    if (numeric) {
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale,
            (if (weekday) "EEE" else "") + "MMdd" + (if (year) "y" else ""))
        return date.format(DateTimeFormatter.ofPattern(pattern, locale))
    }
    if (locale.language == "en") {
        val prefix = if (weekday) date.dayOfWeek.getDisplayName(TextStyle.FULL, locale) + ", " else ""
        return prefix + date.englishMonthDay(locale) + if (year) " " + date.year else ""
    }
    val skeleton = (if (weekday) "EEEE" else "") + "MMMMd" + (if (year) "y" else "")
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton)
    return date.format(DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale)))
}

internal fun Context.hijriEnabled() = getSharedPreferences("appearance", Context.MODE_PRIVATE).getBoolean("hijri", false)

internal fun Context.hijriDate(date: LocalDate): String {
    val offset = getSharedPreferences("appearance", Context.MODE_PRIVATE).getInt("hijriOffset", 0)
    val locale = resources.configuration.locales[0]
    val calendar = android.icu.util.IslamicCalendar(android.icu.util.TimeZone.getTimeZone("UTC"), locale)
    calendar.calculationType = android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
    calendar.timeInMillis = date.plusDays(offset.toLong()).atTime(12, 0).toInstant(java.time.ZoneOffset.UTC).toEpochMilli()
    val formatter = android.icu.text.SimpleDateFormat("d MMMM y G", android.icu.util.ULocale.forLocale(locale)
        .setKeywordValue("calendar", "islamic-umalqura"))
    formatter.calendar = calendar
    return formatter.format(calendar.time)
}
