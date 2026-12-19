package com.peakcalendar.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.peakcalendar.app.SeasonShapes.Motion
import com.peakcalendar.app.SeasonShapes.Piece
import java.time.Month
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** A still landscape and a small independent set of moving objects for MonthCover. */
internal class SeasonIllustration(context: Context, style: CalendarStyle, private val month: Month) {
    private val scene = SeasonShapes.scene(month)
    val duration = scene.duration
    val sky = when (style) {
        CalendarStyle.SORBET -> scene.sky
        CalendarStyle.CITRUS -> blend(scene.sky, 0xFFFFCC65.toInt(), .22f)
        CalendarStyle.MIDNIGHT -> blend(0xFF23203F.toInt(), scene.sky, .14f)
    }
    val titleInk = if (style.dark) 0xFFFFF4E3.toInt() else 0xFF2B2336.toInt()
    val yearInk = if (style.dark) 0xFFF5DBBC.toInt() else 0xFF382D45.toInt()
    private val outline = if (style.dark) 0xFFD6CBEA.toInt() else 0xFF2B2436.toInt()
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val thread = Path()
    private val nightTint = if (style.dark) ColorMatrixColorFilter(floatArrayOf(
        .66f, 0f, .08f, 0f, 0f,
        0f, .65f, .06f, 0f, 4f,
        .03f, .06f, .82f, 0f, 10f,
        0f, 0f, 0f, 1f, 0f
    )) else null

    private inner class Layer(context: Context, val piece: Piece, val phaseOffset: Float) {
        val image = requireNotNull(context.getDrawable(
            if (piece.drawable == R.drawable.banner_sun && nightTint != null) R.drawable.banner_moon
            else piece.drawable
        )).mutate().apply {
            when (piece.drawable) {
                R.drawable.banner_sun, R.drawable.banner_glint, R.drawable.banner_flake,
                R.drawable.banner_fire -> Unit
                R.drawable.banner_bird -> setTint(outline)
                else -> colorFilter = nightTint
            }
        }
        private val density = context.resources.displayMetrics.density
        val width = if (piece.backdrop) 384f else image.intrinsicWidth * piece.scale / density
        val height = if (piece.backdrop) 120f else image.intrinsicHeight * piece.scale / density
        private val bounds = RectF(0f, 0f, width, height)
        private var sprite: Bitmap? = null

        // Cache moving pieces once, avoiding repeated vector rendering during rotations.
        fun prepare(scale: Float) {
            val w = ceil(width * scale).toInt().coerceAtLeast(1)
            val h = ceil(height * scale).toInt().coerceAtLeast(1)
            if (sprite?.width == w && sprite?.height == h) return
            sprite = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                image.setBounds(0, 0, w, h)
                image.draw(Canvas(it))
            }
        }

        fun paint(canvas: Canvas, aspect: Float, phase: Float, burst: Float) {
            canvas.save()
            canvas.translate(piece.x.toFloat(), piece.y.toFloat())
            val cx = width / 2
            val cy = height / 2
            // The hills and viaduct span the whole valley. Keep all other shapes proportional.
            if (!piece.backdrop && piece.drawable != R.drawable.banner_bridge)
                canvas.scale(1f / aspect, 1f, cx, cy)
            if (piece.tilt != 0) canvas.rotate(piece.tilt.toFloat(), cx, cy)
            if (piece.motion != Motion.STILL) animate(canvas, aspect, phase, burst, cx, cy)
            val bitmap = sprite
            if (bitmap == null) {
                image.setBounds(0, 0, image.intrinsicWidth, image.intrinsicHeight)
                canvas.scale(width / image.intrinsicWidth, height / image.intrinsicHeight)
                image.draw(canvas)
            } else canvas.drawBitmap(bitmap, null, bounds, spritePaint)
            canvas.restore()
        }

        private fun animate(canvas: Canvas, aspect: Float, phase: Float, burst: Float, cx: Float, cy: Float) {
            val angle = phase * (2 * PI).toFloat() + phaseOffset
            val sway = sin(angle)
            val bob = cos(angle)
            when (piece.motion) {
                Motion.RIDE -> {
                    // The pulley follows the slope of the cable, even on wide covers.
                    val dx = 8f * sin(phase * (2 * PI).toFloat()) + 6f * burst
                    canvas.translate(dx * aspect + (aspect - 1f) * (30f - cx), -dx * 58f / 150f)
                    canvas.rotate(1.4f * bob + 3f * burst, 30f, 6f)
                }
                Motion.FALL -> {
                    val progress = (phase + phaseOffset) % 1f
                    canvas.translate(1.6f * sway, (progress - .5f) * 14f + burst * 3f)
                    if (piece.drawable == R.drawable.banner_flake) canvas.rotate(60 * phase, cx, cy)
                    spritePaint.alpha = (255f * min(1f, min(progress, 1f - progress) * 7f)).toInt()
                }
                Motion.GLIDE -> canvas.translate(sway * 3f + 6f * burst, bob)
                Motion.FLOAT -> canvas.translate(sway * 1.5f, bob * 2.4f - 3f * burst)
                Motion.KITE -> canvas.rotate(4 * sway + 7f * burst, 25f, 17f)
                Motion.TURN -> canvas.rotate(360f * phase + 18f * burst, cx, cy)
                Motion.SAIL -> {
                    canvas.translate(4f * sway + 8f * burst, bob)
                    canvas.rotate(sway * 2f, cx, height)
                }
                Motion.DRIFT -> {
                    canvas.translate(3f * sway + 5f * burst, 2f * bob)
                    canvas.rotate(14f * sway + 25f * burst, cx, cy)
                }
                Motion.FLAME -> canvas.scale(1f, 1f + sin(4 * angle) * .07f + .22f * burst, cx, height)
                Motion.PULSE -> {
                    val scale = .9f + .24f * sway + .38f * burst
                    canvas.scale(scale, scale, cx, cy)
                }
                Motion.STILL -> Unit
            }
        }
    }

    private val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val layers = scene.pieces.mapIndexed { i, piece -> Layer(context, piece, i * .71f) }
    private val moving = layers.filter { it.piece.motion != Motion.STILL }

    fun prepareMotifs(density: Float) {
        for (layer in moving) layer.prepare(density.coerceIn(1f, 4f))
    }

    fun landscape(canvas: Canvas, w: Float) = with(canvas) {
        val aspect = w / 384f
        save()
        scale(aspect, 1f)
        drawColor(sky)
        if (month == Month.DECEMBER || month == Month.JANUARY) {
            pen.color = Color.WHITE
            for (i in snow.indices step 2) drawCircle(snow[i], snow[i+1], 1.35f, pen)
        }
        pen.color = outline
        pen.style = Paint.Style.STROKE
        if (month == Month.DECEMBER) {
            pen.strokeWidth = 1.9f
            drawLine(225f, 48f, 375f, -10f, pen)
        }
        for (layer in layers) {
            if (layer.piece.motion != Motion.STILL) continue
            if (month == Month.MARCH && layer.piece.drawable == R.drawable.banner_fox_run) {
                pen.strokeWidth = 1.2f
                thread.rewind()
                thread.moveTo(98f + 24f / aspect, 84f)
                thread.quadTo(213f, 75f, 307f - 6f / aspect, 24f)
                drawPath(thread, pen)
            }
            layer.paint(this, aspect, 0f, 0f)
        }
        restore()
    }

    fun motifs(canvas: Canvas, w: Float, phase: Float, burst: Float) {
        val aspect = w / 384f
        canvas.save()
        canvas.scale(aspect, 1f)
        for (layer in moving) {
            spritePaint.alpha = 255
            layer.paint(canvas, aspect, phase, burst)
        }
        canvas.restore()
    }

    private companion object {
        val snow = floatArrayOf(31f,72f, 84f,69f, 149f,74f, 195f,18f, 212f,43f,
            279f,11f, 330f,32f, 358f,12f, 241f,42f)
        fun blend(a: Int, b: Int, amount: Float): Int {
            fun part(x: Int, y: Int) = (x + (y - x) * amount).toInt()
            return Color.rgb(part(Color.red(a), Color.red(b)), part(Color.green(a), Color.green(b)),
                part(Color.blue(a), Color.blue(b)))
        }
    }
}
