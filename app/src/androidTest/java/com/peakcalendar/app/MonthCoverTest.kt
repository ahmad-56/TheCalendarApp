package com.peakcalendar.app

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.Month
import java.time.YearMonth
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MonthCoverTest {
    private val device = InstrumentationRegistry.getInstrumentation()

    private fun Context.card(month: Month, style: CalendarStyle, width: Int, height: Int): FrameLayout {
        val date = YearMonth.of(2026, month)
        val cover = MonthCover(this, style, date, "2026", month.name)
        val shell = object : FrameLayout(this) {
            // Software Canvas ignores clipToOutline. Reproduce the device's card mask for the board.
            override fun drawChild(canvas: Canvas, child: View, drawingTime: Long): Boolean {
                val radius = context.dp(style.radius - 2).toFloat()
                canvas.save()
                canvas.clipPath(android.graphics.Path().apply {
                    addRoundRect(child.left.toFloat(), child.top.toFloat(), child.right.toFloat(),
                        child.bottom.toFloat(), radius, radius, android.graphics.Path.Direction.CW)
                })
                val drawn = super.drawChild(canvas, child, drawingTime)
                canvas.restore()
                return drawn
            }
        }.apply {
            background = panel(style, style.cover, style.radius, 4)
            setPadding(dp(2), dp(2), dp(6), dp(6))
            addView(cover, -1, -1)
        }
        shell.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        shell.layout(0, 0, width, height)
        val title = cover.findViewById<TextView>(R.id.period)
        assertEquals(month.name, title.text)
        assertEquals(1, title.lineCount)
        assertEquals(month.name.length, title.layout.getLineEnd(0))
        assertEquals(0, title.layout.getEllipsisCount(0))
        fun ink(label: TextView): Rect = Rect().apply {
            label.paint.getTextBounds(label.text.toString(), 0, label.length(), this)
            offset(label.left, label.top + label.baseline)
        }
        val large = ink(title)
        val year = ink(cover.yearLabel)
        assertTrue("$month year", year.top >= 0 && year.bottom < large.top)
        assertTrue("$month title", large.left >= 0 && large.right <= cover.width * .55f &&
            large.bottom <= cover.height * .54f)
        assertTrue(cover.contentDescription.contains("2026"))
        return shell
    }

    @Test fun everyMonthDrawsAcrossPalettes() {
        val context = device.targetContext
        val capture = InstrumentationRegistry.getArguments().getString("saveBanners") == "yes"
        val w = context.dp(380)
        val h = context.dp(122)
        val gap = context.dp(14)
        for (style in CalendarStyle.entries) {
            val board = Bitmap.createBitmap(2 * w + 3 * gap, 6 * h + 7 * gap, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(board)
            canvas.drawColor(style.paper)
            device.runOnMainSync {
                for (month in Month.values()) {
                    val card = context.card(month, style, w, h)
                    canvas.save()
                    canvas.translate((gap + month.ordinal % 2 * (w + gap)).toFloat(),
                        (gap + month.ordinal / 2 * (h + gap)).toFloat())
                    card.draw(canvas)
                    canvas.restore()
                }
            }
            if (capture) File(context.getExternalFilesDir(null), "banners-" + style.name.lowercase(Locale.ROOT) + ".png")
                .outputStream().use { board.compress(Bitmap.CompressFormat.PNG, 100, it) }
            board.recycle()
        }
    }

    @Test fun compactAndLargeTextFitAndEachMonthHasMotion() {
        val context = device.targetContext
        val large = context.createConfigurationContext(Configuration(context.resources.configuration).apply {
            fontScale = 1.8f
        })
        device.runOnMainSync {
            val frames = List(2) { Bitmap.createBitmap(768, 240, Bitmap.Config.ARGB_8888) }
            for (month in Month.values()) {
                context.card(month, CalendarStyle.CITRUS, context.dp(300), context.dp(88))
                large.card(month, CalendarStyle.MIDNIGHT, large.dp(300), large.dp(158))
                val artwork = SeasonIllustration(context, CalendarStyle.SORBET, month)
                artwork.prepareMotifs(2f)
                frames.forEachIndexed { i, bitmap ->
                    bitmap.eraseColor(0)
                    val frame = Canvas(bitmap)
                    frame.scale(2f, 2f)
                    artwork.motifs(frame, 384f, i * .25f, 0f)
                }
                assertFalse(month.name, frames.first().sameAs(frames.last()))
            }
            frames.forEach { it.recycle() }
        }
    }
}
