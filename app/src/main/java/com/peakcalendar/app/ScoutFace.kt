package com.peakcalendar.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/** A small version of Scout with a different expression for each event outcome. */
internal class ScoutFace(ctx: Context) : View(ctx) {
    private val ink = 0xff2b2436.toInt()
    private val orange = 0xffff7c32.toInt()
    private val white = 0xfffffcf4.toInt()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2.3f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    var happy = true
        set(value) {
            field = value
            invalidate()
        }

    init {
        id = R.id.notice_scout
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private inline fun Canvas.drawLayer(fill: Int?, outline: Boolean = true, draw: Path.() -> Unit) {
        path.rewind()
        path.draw()
        if (fill != null) {
            paint.style = Paint.Style.FILL
            paint.color = fill
            drawPath(path, paint)
        }
        if (outline) {
            paint.style = Paint.Style.STROKE
            paint.color = ink
            drawPath(path, paint)
        }
    }

    override fun onDraw(canvas: Canvas) = with(canvas) {
        val saved = save()
        scale(width / 48f, height / 48f)
        if (happy) rotate(-7f, 24f, 24f)
        drawLayer(0xffcbbbff.toInt()) {
            moveTo(11f, 32f); lineTo(36f, 32f); lineTo(28f, 45f); close()
        }
        val tip = if (happy) 4f else 9f
        fun Path.head() {
            moveTo(2f, 24f)
            lineTo(7f, 17f)
            quadTo(4f, 10f, 6f, tip)
            quadTo(12f, 5f + tip / 2, 17f, 10f)
            quadTo(24f, 8f, 31f, 10f)
            quadTo(36f, 5f + tip / 2, 42f, tip)
            quadTo(44f, 10f, 41f, 17f)
            lineTo(46f, 24f)
            quadTo(24f, 49f, 2f, 24f)
            close()
        }
        drawLayer(orange, false) { head() }
        drawLayer(white, false) {
            moveTo(2f, 24f)
            quadTo(11f, 21f, 24f, 25f)
            quadTo(37f, 21f, 46f, 24f)
            quadTo(24f, 49f, 2f, 24f)
        }
        drawLayer(null) { head() }
        drawLayer(ink, false) {
            moveTo(9f, tip + 4f); lineTo(15f, 13f); lineTo(10f, 16f); close()
            moveTo(39f, tip + 4f); lineTo(33f, 13f); lineTo(38f, 16f); close()
            addOval(21.5f, 22.5f, 26.5f, 26f, Path.Direction.CW)
        }
        if (happy) {
            drawLayer(null) {
                moveTo(12f, 20f); quadTo(15f, 15f, 18f, 20f)
                moveTo(30f, 20f); quadTo(33f, 15f, 36f, 20f)
            }
            drawLayer(ink, false) {
                moveTo(19f, 26f); quadTo(24f, 29f, 29f, 26f)
                cubicTo(29f, 35f, 19f, 35f, 19f, 26f)
            }
            drawLayer(orange, false) {
                moveTo(20.8f, 31f); quadTo(24f, 28f, 27.2f, 31f); quadTo(24f, 35f, 20.8f, 31f)
            }
        } else {
            drawLayer(ink, false) {
                addOval(14f, 18f, 18f, 23f, Path.Direction.CW)
                addOval(30f, 18f, 34f, 23f, Path.Direction.CW)
            }
            drawLayer(null) {
                moveTo(14f, 16f); quadTo(17f, 16f, 19f, 13.5f)
                moveTo(34f, 16f); quadTo(31f, 16f, 29f, 13.5f)
                moveTo(21f, 30f); quadTo(24f, 26f, 27f, 30f)
            }
        }
        restoreToCount(saved)
    }
}
