package com.peakcalendar.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.DisplayMetrics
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
        paper.setBounds(0, 0, size, size)
        paper.draw(Canvas(this))
        density = size * DisplayMetrics.DENSITY_DEFAULT / 192
    }
}

/** Keep the 384 × 120 Month artwork proportional, with extra sky above the date. */
internal fun Context.seasonWidgetPaper(style: CalendarStyle, scene: SeasonIllustration): Bitmap {
    // Limit the parcel size even when the launcher offers several rows on a dense screen.
    val width = dp(480).coerceAtMost(960)
    val scale = width / 384f
    return Bitmap.createBitmap(width, (136f * scale).toInt(), Bitmap.Config.ARGB_8888).apply {
        val canvas = Canvas(this)
        canvas.scale(scale, scale)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.shadow }
        val card = RectF(2f, 2f, 379f, 131f)
        val radius = 18f
        canvas.drawRoundRect(4f, 4f, 383f, 135f, radius, radius, paint)
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(card, radius, radius, Path.Direction.CW) })
        canvas.translate(0f, 12f)
        scene.landscape(canvas, 384f)
        scene.motifs(canvas, 384f, .16f, 0f)
        canvas.restore()
        paint.color = style.edge
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.4f
        canvas.drawRoundRect(card, radius, radius, paint)
        // Preserve a 480 dp intrinsic width when the bitmap hits its pixel budget.
        density = width * DisplayMetrics.DENSITY_DEFAULT / 480
    }
}
