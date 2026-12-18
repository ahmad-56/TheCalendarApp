package com.peakcalendar.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ScrollView
import kotlin.math.min

/** Compose the same vector layers as the December welcome illustration. */
internal class OnboardingArt(ctx: Context, style: CalendarStyle, private val fox: Int,
    private val playGreeting: Boolean) : View(ctx) {
    private val scout = if (fox == R.drawable.banner_fox_sit) ScoutWave() else null
    private var elapsed = 0f
    private var wave: ValueAnimator? = null

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus && scout != null && playGreeting && wave == null && context.motionAllowed()) {
            wave = ValueAnimator.ofFloat(0f, 3000f).apply {
                duration = 3000
                interpolator = LinearInterpolator()
                addUpdateListener {
                    elapsed = it.animatedFraction * 3000f
                    invalidate()
                }
                start()
            }
        }
    }

    override fun onDetachedFromWindow() {
        wave?.cancel()
        super.onDetachedFromWindow()
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val images = listOf(R.drawable.banner_glint, R.drawable.banner_peaks, R.drawable.banner_gondola,
        R.drawable.banner_snowfir, R.drawable.banner_snow, fox).associateWith { requireNotNull(ctx.getDrawable(it)) }
    private val sky = when (style) {
        CalendarStyle.MIDNIGHT -> 0xff514a81.toInt()
        CalendarStyle.SORBET -> 0xff93b4fa.toInt()
        CalendarStyle.CITRUS -> 0xffb6b6ce.toInt()
    }

    init {
        background = ctx.shape(sky, 19)
        clipToOutline = true
    }

    override fun onDraw(canvas: Canvas) {
        fun layer(id: Int, x: Int, y: Int, w: Int) {
            val image = images.getValue(id)
            image.setBounds(x, y, x + w, y + w * image.intrinsicHeight / image.intrinsicWidth)
            image.draw(canvas)
        }
        canvas.scale(width / 364f, height / 206f)
        paint.color = 0xffffdd78.toInt()
        canvas.drawCircle(80f, 53f, 29f, paint)
        paint.color = android.graphics.Color.WHITE
        repeat(34) { canvas.drawCircle((it * 97 % 365).toFloat(), (it * it * 13 % 160).toFloat(), 1.5f, paint) }
        layer(R.drawable.banner_glint, 135, 28, 17)
        layer(R.drawable.banner_glint, 323, 65, 13)
        layer(R.drawable.banner_peaks, -192, 9, 590)
        paint.color = 0xff28242c.toInt()
        paint.strokeWidth = 2.5f
        canvas.drawLine(180f, 84f, 397f, -7f, paint)
        layer(R.drawable.banner_gondola, 229, 23, 81)
        layer(R.drawable.banner_snowfir, -13, 74, 57)
        layer(R.drawable.banner_snowfir, 28, 100, 40)
        layer(R.drawable.banner_snowfir, 311, 63, 67)
        layer(R.drawable.banner_snowfir, 287, 107, 38)
        layer(R.drawable.banner_snow, -5, 50, 500)
        when (fox) {
            R.drawable.banner_fox_sit -> scout?.draw(canvas, elapsed)
            R.drawable.banner_fox_run -> layer(fox, 94, 113, 132)
            else -> layer(fox, 95, 127, 115)
        }
    }
}

/** Cut a window over the live Month button. Keep it visible above the lesson on short screens. */
internal class TourShade(ctx: Context, private val target: View?, private val sheet: View,
    private val hit: View, private val scroll: ScrollView) : FrameLayout(ctx) {
    private val bounds = RectF()
    private val path = Path()
    private val origin = IntArray(2)
    private val point = IntArray(2)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = ctx.dp(3).toFloat()
        color = android.graphics.Color.WHITE
    }
    private val radius = ctx.dp(13).toFloat()

    init {
        setWillNotDraw(false)
        addView(hit, LayoutParams(ctx.dp(48), ctx.dp(48)))
        addView(sheet)
    }

    override fun onMeasure(w: Int, h: Int) {
        val height = MeasureSpec.getSize(h)
        val width = MeasureSpec.getSize(w)
        setMeasuredDimension(width, height)
        val landscape = width > height
        val available = if (landscape) width * 46 / 100 else width - context.dp(32)
        val limit = if (landscape || target == null) height - context.dp(28) else height - context.dp(150)
        sheet.measure(MeasureSpec.makeMeasureSpec(min(context.dp(440), available), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(limit.coerceAtLeast(height / 2), MeasureSpec.AT_MOST))
        measureChild(hit, w, h)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val x = if (width > height) width - sheet.measuredWidth - context.dp(12) else (width - sheet.measuredWidth) / 2
        val y = height - sheet.measuredHeight - context.dp(14)
        sheet.layout(x, y, x + sheet.measuredWidth, y + sheet.measuredHeight)
        hit.layout(0, 0, hit.measuredWidth, hit.measuredHeight)
        if (target == null) return
        getLocationOnScreen(origin)
        target.getLocationOnScreen(point)
        val bottom = if (width > height) height else y
        val delta = point[1] - origin[1] + target.height + context.dp(12) - bottom
        if (delta > 0) scroll.scrollBy(0, delta)
        target.getLocationOnScreen(point)
        val left = (point[0] - origin[0]).toFloat()
        val top = (point[1] - origin[1]).toFloat()
        bounds.set(left, top, left + target.width, top + target.height)
        hit.x = bounds.centerX() - hit.width / 2f
        hit.y = bounds.centerY() - hit.height / 2f
        path.reset()
        path.addRoundRect(bounds, radius, radius, Path.Direction.CW)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.save()
        canvas.clipOutPath(path)
        canvas.drawColor(0x60201929)
        canvas.restore()
        canvas.drawPath(path, ring)
    }
}
