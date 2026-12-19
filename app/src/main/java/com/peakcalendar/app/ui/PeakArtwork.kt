package com.peakcalendar.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import android.widget.FrameLayout
import kotlin.math.min

private fun polygon(vararg points: Float) = Path().apply {
    moveTo(points[0], points[1])
    for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
    close()
}

internal class PeakArtwork(context: Context, private val colors: CalendarStyle) : FrameLayout(context) {
    init { setWillNotDraw(false) }
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val peaks = listOf(
        colors.mountain to polygon(175f,144f, 239f,87f, 253f,99f, 280f,68f, 350f,144f),
        colors.ridge to polygon(173f,144f, 228f,125f, 257f,106f, 269f,111f, 322f,43f, 365f,88f, 365f,144f),
        colors.mountain to polygon(322f,43f, 312f,81f, 320f,93f, 312f,108f, 350f,144f, 365f,144f, 365f,88f),
        colors.sun to polygon(299f,72f, 322f,43f, 344f,66f, 329f,62f, 325f,70f, 318f,61f, 312f,73f, 309f,67f)
    )
    private val meadow = polygon(-3f,137f, 52f,129f, 103f,136f, 161f,122f, 195f,128f,
        227f,117f, 251f,124f, 282f,111f, 314f,116f, 365f,98f, 365f,145f, -3f,145f)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.save()
        canvas.scale(width / 360f, height / 140f)
        val line = if (colors.dark) 0xFF201C2A.toInt() else colors.edge

        fun drawLayer(fill: Int, path: Path) {
            pen.style = Paint.Style.FILL
            pen.color = fill
            canvas.drawPath(path, pen)
            pen.color = line
            pen.style = Paint.Style.STROKE
            pen.strokeWidth = 1.55f
            canvas.drawPath(path, pen)
        }
        fun stroke(x1: Float, y1: Float, x2: Float, y2: Float) {
            pen.color = line
            pen.style = Paint.Style.STROKE
            pen.strokeWidth = 1.3f
            canvas.drawLine(x1, y1, x2, y2, pen)
        }
        fun disc(x: Float, y: Float, r: Float, fill: Int) {
            pen.style = Paint.Style.FILL
            pen.color = fill
            canvas.drawCircle(x, y, r, pen)
        }

        // Halftone ink stays in the sky, away from the year heading.
        for (column in 0..8) for (row in 0..3) {
            disc(251f + column * 12f, 10f + row * 10f, .7f, colors.muted and 0x55FFFFFF)
        }
        disc(293f, 41f, 18.8f, line)
        disc(293f, 41f, 17.2f, colors.sun)
        if (colors.dark) {
            disc(300f, 34f, 13f, colors.cover)
        } else {
            for (i in 0..7) {
                val angle = i * Math.PI / 4.0
                val dx = Math.cos(angle).toFloat()
                val dy = Math.sin(angle).toFloat()
                stroke(293f + 23 * dx, 41f + 23 * dy, 293f + 27 * dx, 41f + 27 * dy)
            }
        }
        for ((fill, path) in peaks) drawLayer(fill, path)
        for (i in 0..4) stroke(333f + i * 4f, 79f + i, 343f + i * 4f, 90f + i)
        drawLayer(colors.tileOne, meadow)
        stroke(269f,126f, 279f,122f)
        stroke(276f,128f, 291f,122f)
        stroke(338f,118f, 349f,114f)
        canvas.restore()
    }
}

internal class PaletteMark(context: Context, private val colors: CalendarStyle) : View(context) {
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        val d = min(width, height).toFloat()
        val cx = width / 2f
        val cy = height / 2f
        val r = d * .39f
        pen.color = colors.ink
        canvas.drawCircle(cx, cy, r + d * .06f, pen)
        listOf(colors.cover, colors.ridge, colors.sun).forEachIndexed { index, color ->
            pen.color = color
            canvas.drawArc(cx-r, cy-r, cx+r, cy+r, 120f * index - 90, 120f, true, pen)
        }
    }
}
