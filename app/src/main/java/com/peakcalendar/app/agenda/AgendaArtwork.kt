package com.peakcalendar.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/** A small, non-interactive illustration for each day. The adjacent heading carries its meaning. */
internal class DayIllustration(context: Context, private val tomorrow: Boolean) : View(context) {
    private val ink = Color.rgb(43, 35, 48)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 1.7f
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val plane = Path().apply {
        moveTo(2f, 12f); lineTo(30f, 3f); lineTo(21f, 29f)
        lineTo(14f, 21f); lineTo(9f, 26f); lineTo(10f, 16f); close()
    }
    private val fold = Path().apply {
        moveTo(10f, 16f); lineTo(30f, 3f); lineTo(14f, 21f); lineTo(9f, 26f); close()
    }
    var dayNumber = ""
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        if (!tomorrow) {
            fill.typeface = resources.getFont(R.font.dm_sans_display)
            fill.textSize = 16f
            fill.textAlign = Paint.Align.CENTER
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.scale(width / 32f, height / 32f)
        if (tomorrow) {
            fill.color = Color.rgb(255, 253, 246)
            canvas.drawPath(plane, fill)
            canvas.drawPath(plane, stroke)
            fill.color = Color.rgb(194, 164, 239)
            canvas.drawPath(fold, fill)
            canvas.drawPath(fold, stroke)
            canvas.drawLine(15f, 20f, 21f, 29f, stroke)
        } else {
            fill.color = ink
            canvas.drawRoundRect(4f, 6f, 31f, 31f, 5f, 5f, fill)
            fill.color = Color.rgb(255, 204, 77)
            canvas.drawRoundRect(2f, 4f, 29f, 29f, 5f, 5f, fill)
            fill.color = Color.rgb(255, 253, 246)
            canvas.drawRoundRect(2f, 12f, 29f, 29f, 5f, 5f, fill)
            canvas.drawRect(2f, 12f, 29f, 17f, fill)
            canvas.drawRoundRect(2f, 4f, 29f, 29f, 5f, 5f, stroke)
            canvas.drawLine(2f, 12f, 29f, 12f, stroke)
            canvas.drawLine(9f, 1.5f, 9f, 7f, stroke)
            canvas.drawLine(22f, 1.5f, 22f, 7f, stroke)
            fill.color = ink
            canvas.drawText(dayNumber, 15.5f, 26f, fill)
        }
    }
}

/** A quiet landscape for an open day, drawn at the bottom of its card. */
internal class OpenDayScene(
    context: Context, private val palette: CalendarStyle, private val tomorrow: Boolean
) : View(context) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        color = if (palette.dark) palette.shadow else palette.edge
        strokeWidth = 1.7f
    }
    private val shape = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onDraw(canvas: Canvas) {
        val scale = height / 62f
        canvas.scale(scale, scale)
        val w = width / scale
        val x = if (tomorrow) w * .72f else w * .26f
        fill.color = if (tomorrow && !palette.dark) Color.rgb(255, 168, 113) else palette.sun
        canvas.drawCircle(x, 27f, 16f, fill)
        canvas.drawCircle(x, 27f, 16f, outline)
        shape.rewind()
        shape.moveTo(-3f, 48f)
        shape.quadTo(w * .25f, 8f, w * .53f, 40f)
        shape.quadTo(w * .8f, 8f, w + 3f, 28f)
        shape.lineTo(w + 3f, 66f); shape.lineTo(-3f, 66f); shape.close()
        paintShape(canvas, palette.mountain)
        shape.rewind()
        shape.moveTo(-3f, 37f)
        shape.quadTo(w * .23f, 65f, w * .5f, 40f)
        shape.quadTo(w * .76f, 19f, w + 3f, 47f)
        shape.lineTo(w + 3f, 66f); shape.lineTo(-3f, 66f); shape.close()
        paintShape(canvas, if (tomorrow && !palette.dark) Color.rgb(255, 205, 120) else palette.ridge)
        canvas.translate(w * .45f, 0f)
        shape.rewind()
        shape.moveTo(0f, 43f); shape.lineTo(0f, 25f); shape.lineTo(15f, 30f); shape.lineTo(0f, 35f)
        paintShape(canvas, Color.rgb(255, 120, 87))
        shape.rewind()
        shape.moveTo(-11f, 55f); shape.lineTo(0f, 39f); shape.lineTo(8f, 48f)
        shape.lineTo(15f, 40f); shape.lineTo(25f, 55f); shape.close()
        paintShape(canvas, Color.rgb(255, 253, 246))
    }

    private fun paintShape(canvas: Canvas, color: Int) {
        fill.color = color
        canvas.drawPath(shape, fill)
        canvas.drawPath(shape, outline)
    }
}
