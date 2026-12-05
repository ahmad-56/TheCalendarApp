package com.peakcalendar.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ContextThemeWrapper

internal fun Context.dateWidgetPaper(style: CalendarStyle): Bitmap {
    val theme = when (style) {
        CalendarStyle.SORBET -> R.style.DateWidgetPaper
        CalendarStyle.CITRUS -> R.style.DateWidgetPaper_Citrus
        CalendarStyle.MIDNIGHT -> R.style.DateWidgetPaper_Midnight
    }
    val paper = requireNotNull(ContextThemeWrapper(this, theme).getDrawable(R.drawable.widget_paper))
    val size = dp(192).coerceAtMost(512)
    return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
        density = resources.displayMetrics.densityDpi
        paper.setBounds(0, 0, size, size)
        paper.draw(Canvas(this))
    }
}
