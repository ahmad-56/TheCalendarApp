package com.peakcalendar.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.InsetDrawable
import android.os.Build
import android.view.View

/** Lay out the two pieces of the logo together, independent of the device's font padding. */
internal class PeakWordmark(context: Context, style: CalendarStyle) : View(context) {
    private val icon = requireNotNull(context.getDrawable(style.artwork))
    private val name = context.getString(R.string.short_brand)
    private val lettering = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = resources.getFont(R.font.dm_sans_display)
        color = style.ink
        textSize = 100f
    }
    private val bounds = Rect()
    private var textX = 0f
    private var baseline = 0f
    private var showName = true

    init {
        background = InsetDrawable(context.shape(style.iconBackground, style.controlRadius, style.edge), context.dp(2))
        contentDescription = context.getString(R.string.app_name)
        if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        showName = w >= context.dp(78)
        // The artwork's ink occupies y=65..260 in a 320px square. Align to the ink,
        // not the transparent margin or the font's ascender and descender space.
        val inkRatio = 195f / 320f
        val gap = context.dp(3)
        var side = context.dp(32)
        if (showName) {
            lettering.textSize = 100f
            lettering.getTextBounds(name, 0, name.length, bounds)
            val combinedWidth = bounds.width() + bounds.height() / inkRatio
            val scale = minOf(side * inkRatio / bounds.height(), (w - context.dp(20) - gap) / combinedWidth)
            lettering.textSize *= scale
            lettering.getTextBounds(name, 0, name.length, bounds)
            // Font hinting changes the final pixel bounds. Size the mark to the rendered word.
            side = kotlin.math.round(bounds.height() / inkRatio).toInt()
        }
        val left = (w - side - if (showName) bounds.width() + gap else 0) / 2
        val top = (h - side) / 2
        icon.setBounds(left, top, left + side, top + side)
        textX = (left + side + gap - bounds.left).toFloat()
        baseline = top + side * (162.5f / 320f) - bounds.exactCenterY()
    }

    override fun onDraw(canvas: Canvas) {
        icon.draw(canvas)
        if (showName) canvas.drawText(name, textX, baseline, lettering)
    }
}
