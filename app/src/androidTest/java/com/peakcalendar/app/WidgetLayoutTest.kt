package com.peakcalendar.app

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class WidgetLayoutTest {
    private val device = InstrumentationRegistry.getInstrumentation()
    private val c = device.targetContext
    private val tomorrow = LocalDate.now().plusDays(1)
    private val review = CalendarEvent("a", "Design review", tomorrow, LocalTime.of(9, 0), null,
        EventColor.GOLD, "", starred = true, prepNote = "Bring sketches")
    private val tennis = CalendarEvent("b", "Tennis", tomorrow, LocalTime.of(16, 30), null, EventColor.LEAF, "")

    private fun RemoteViews.layoutAt(width: Int, height: Int, host: FrameLayout = FrameLayout(c)): View = apply(host.context, host).also {
        host.removeAllViews()
        host.addView(it)
        it.measure(View.MeasureSpec.makeMeasureSpec(c.dp(width), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(c.dp(height), View.MeasureSpec.EXACTLY))
        it.layout(0, 0, it.measuredWidth, it.measuredHeight)
    }

    @Test fun monthRolloverUsesLocalMidnight() {
        for ((start, next) in listOf(
            "2026-12-31T23:59+05:00[Asia/Karachi]" to "2027-01-01T00:00+05:00[Asia/Karachi]",
            "2028-02-29T12:00Z" to "2028-03-01T00:00Z",
            "2026-03-01T00:00-05:00[America/New_York]" to "2026-04-01T00:00-04:00[America/New_York]"
        )) assertEquals(ZonedDateTime.parse(next), SeasonWidget.nextSceneAt(ZonedDateTime.parse(start)))
    }

    @Test fun agendaKeepsColumnsAndReplacesStaleRows() {
        val long = review.copy(starred = false, title = "A long title ".repeat(15), prepNote = "A long note ".repeat(10))
        val events = listOf(long, tennis, review)
        device.runOnMainSync {
            for ((width, height) in listOf(180 to 110, 248 to 146, 332 to 196)) {
                val widget = DailyAgendaWidget.views(c, tomorrow, events).layoutAt(width, height)
                assertTrue(widget.hasOnClickListeners())
                assertEquals("3", widget.findViewById<TextView>(R.id.widget_count).text)
                val rows = widget.findViewById<ViewGroup>(R.id.widget_rows)
                assertEquals(2, rows.childCount)
                val first = rows.getChildAt(0)
                val last = rows.getChildAt(1)
                assertEquals(first.bottom, last.top)
                assertTrue(last.height > 0 && last.bottom <= rows.height)
                assertEquals(first.findViewById<View>(R.id.widget_time).width, last.findViewById<View>(R.id.widget_time).width)
                val starred = last.findViewById<TextView>(R.id.widget_event_title).text as android.text.Spanned
                assertEquals(review.agendaTitle, starred.toString())
                assertEquals(1, starred.getSpans(0, 1, android.text.style.ForegroundColorSpan::class.java).size)
                for (entry in listOf(first, last)) {
                    for (id in listOf(R.id.widget_event_title, R.id.widget_prep)) {
                        val line = entry.findViewById<TextView>(id)
                        assertTrue(line.height > 0 && line.bottom <= entry.height && line.lineCount == 1)
                    }
                }
                DailyAgendaWidget.views(c, tomorrow, emptyList()).reapply(c, widget)
                assertEquals(0, rows.childCount)
                assertEquals(View.VISIBLE, widget.findViewById<View>(R.id.widget_empty).visibility)
                DailyAgendaWidget.views(c, tomorrow, listOf(tennis)).reapply(c, widget)
                assertEquals(1, rows.childCount)
                assertEquals(View.GONE, widget.findViewById<View>(R.id.widget_prep).visibility)
            }
        }
    }

    @Test fun largeSystemFontsFitCompactAgendaAndWideSeason() {
        val large = c.createConfigurationContext(Configuration(c.resources.configuration).apply { fontScale = 1.8f })
        device.runOnMainSync {
            val host = FrameLayout(large)
            val events = listOf(review, tennis.copy(start = null))
            val agenda = DailyAgendaWidget.views(large, tomorrow, events).layoutAt(180, 110, host)
            for (id in listOf(R.id.widget_heading, R.id.widget_count, R.id.widget_event_title, R.id.widget_prep)) {
                val label = agenda.findViewById<TextView>(id)
                assertTrue("Label ${label.text} fits", label.layout.height <= label.height + 1)
            }
            val banner = DateWidget.views(large, R.layout.season_widget).layoutAt(328, 88, host)
            val art = banner.findViewById<ImageView>(R.id.widget_art)
            assertEquals(art.left, (banner.findViewById<View>(R.id.widget_number).parent.parent as View).left)
            assertEquals(384f / 136f, art.width.toFloat() / art.height, .03f)
        }
    }

    @Test fun widgetsRenderAcrossThemesAndMonths() {
        val capture = InstrumentationRegistry.getArguments().getString("saveWidgets") == "yes"
        fun Bitmap.save(name: String) {
            File(c.getExternalFilesDir(null), "$name.png").outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        fun View.drawOn(board: Canvas, x: Int, y: Int, name: String? = null) {
            if (!capture) return
            board.save()
            board.translate(c.dp(x).toFloat(), c.dp(y).toFloat())
            draw(board)
            board.restore()
            if (name != null) Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                draw(Canvas(it))
                it.save(name)
            }
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val host = FrameLayout(activity)
                activity.addContentView(host, FrameLayout.LayoutParams(-1, -1))
                for (style in CalendarStyle.entries) {
                    val board = Bitmap.createBitmap(c.dp(492), c.dp(316), Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(board)
                    canvas.drawColor(style.paper)
                    val previews = capture && style == CalendarStyle.SORBET
                    DateWidget.views(c, R.layout.date_widget_compact, style).layoutAt(68, 76, host)
                        .drawOn(canvas, 14, 49, if (previews) "preview_date_1" else null)
                    DateWidget.views(c, R.layout.date_widget_large, style).layoutAt(138, 144, host)
                        .drawOn(canvas, 94, 15, if (previews) "preview_date_2" else null)
                    DailyAgendaWidget.views(c, tomorrow, listOf(review, tennis), style).layoutAt(232, 132)
                        .drawOn(canvas, 244, 21, if (previews) "preview_agenda" else null)
                    for (month in Month.values()) {
                        val banner = DateWidget.views(c, R.layout.season_widget, style, month).layoutAt(384, 136, host)
                        val art = banner.findViewById<ImageView>(R.id.widget_art)
                        val day = banner.findViewById<TextView>(R.id.widget_number)
                        assertTrue(art.width > 0 && art.height > 0 && banner.findViewById<View>(R.id.widget_card).hasOnClickListeners())
                        assertTrue(day.text.isNotEmpty() && day.lineCount == 1)
                        assertTrue(day.width <= art.width * .43 && day.bottom <= art.height * .64)
                        if (month == LocalDate.now().month) {
                            banner.drawOn(canvas, 54, 164, if (previews) "preview_seasons" else null)
                        }
                    }
                    if (capture) board.save("widgets-" + style.name.lowercase())
                    board.recycle()
                }
            }
        }
    }
}
