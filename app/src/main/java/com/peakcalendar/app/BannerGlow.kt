package com.peakcalendar.app

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import android.widget.FrameLayout

/** A transient layer between the calendar and countdown. No screen capture or content blur. */
internal class BannerGlow(private val page: FrameLayout, style: CalendarStyle) : View(page.context) {
    private val light = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 1f,
            intArrayOf(Color.WHITE, 0xcafff4bf.toInt(), style.sun and 0x96ffffff.toInt(),
                style.mountain and 0x5affffff, 0x008cbfff),
            floatArrayOf(0f, .18f, .44f, .68f, 1f), Shader.TileMode.CLAMP)
    }
    private var cx = 0f
    private var cy = 0f
    private var radius = 0f
    private var depth = 0f
    private var strength = 0f
    private val origin = IntArray(2)

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        page.getLocationInWindow(origin)
        page.addView(this, page.indexOfChild(page.findViewById(R.id.calendar_float)), FrameLayout.LayoutParams(-1, -1))
    }

    fun trace(x: Float, y: Float, position: Float, expansion: Float) {
        cx = x - origin[0]
        cy = y - origin[1]
        val crest = 4f * position * (1f - position)
        radius = page.width * (.55f + .32f * crest - .25f * position + .68f * expansion)
        depth = context.dp(86) * (1f + .86f * crest + .5f * expansion)
        strength = (position * 6f).coerceAtMost(1f) * (1f - expansion)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (strength <= 0f) return
        val saved = canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(radius, depth)
        light.alpha = (strength * 196).toInt()
        canvas.drawCircle(0f, 0f, 1f, light)
        canvas.translate(0f, .46f)
        canvas.scale(.73f, .68f)
        light.alpha = (strength * 86).toInt()
        canvas.drawCircle(0f, 0f, 1f, light)
        canvas.restoreToCount(saved)
    }

    fun clear() { page.removeView(this) }
}
