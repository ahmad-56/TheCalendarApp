package com.peakcalendar.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import java.time.temporal.WeekFields
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalendarComponentsTest {
    private fun View.descendants(): List<View> = if (this is ViewGroup)
        (0 until childCount).flatMap { getChildAt(it).descendants() } + this else listOf(this)

    @Test fun adjacentDayButtonsKeepTheirDateColourAndEventCount() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val today = LocalDate.of(2026, 12, 3)
            val previous = today.minusDays(3)
            val event = CalendarEvent("previous", "Visit", previous, null, null, EventColor.LEAF, "")
            val style = CalendarStyle.SORBET
            var picked: LocalDate? = null
            val month = MonthGrid(instrumentation.targetContext, CalendarPage(today), today, style,
                listOf(event), WeekFields.ISO) { picked = it }
            val buttons = month.descendants().filterIsInstance<Button>()
            assertEquals(35, buttons.size)
            val first = buttons.first()
            assertEquals(style.muted, first.currentTextColor)
            assertTrue(first.paintFlags and Paint.UNDERLINE_TEXT_FLAG != 0)
            assertTrue(first.contentDescription.contains(instrumentation.targetContext.resources
                .getQuantityString(R.plurals.event_count, 1, 1)))
            first.performClick()
            assertEquals(previous, picked)
            assertEquals(1, buttons.count { it.isSelected })
            val selected = buttons.single { it.isSelected }
            val size = instrumentation.targetContext.dp(48)
            val exact = View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY)
            selected.measure(exact, exact)
            selected.layout(0, 0, size, size)
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            selected.draw(Canvas(bitmap))
            assertEquals(style.highlight, bitmap.getPixel(size / 4, size / 3))
            val week = MonthGrid(instrumentation.targetContext, CalendarPage(today, CalendarMode.WEEK), today,
                style, emptyList(), WeekFields.ISO) { }
            assertEquals(7, week.descendants().count { it is Button })
        }
    }

    @Test fun replacingTheNoticeKeepsOneMessageAndClearsCleanly() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                val root = host.findViewById<FrameLayout>(android.R.id.content)
                val notice = CalendarNotice(host)
                notice.show(root, 0, CalendarStyle.MIDNIGHT, "Event saved", true)
                notice.show(root, 0, CalendarStyle.MIDNIGHT, "Event saved", true)
                notice.show(root, 0, CalendarStyle.MIDNIGHT, "Couldn’t save", false)
                assertEquals(1, root.descendants().count { it is CalendarNotice })
                assertEquals("Couldn’t save", notice.contentDescription)
                notice.clear()
                assertNull(notice.parent)
            }
        }
    }

    @Test fun emptyCalendarReplacesItsLoadingPlaceholder() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                val day = LocalDate.of(2026, 2, 1)
                host.setContentView(R.layout.calendar)
                val screen = CalendarScreen(host, {}, {}, {}, {}, {})
                val body = host.findViewById<LinearLayout>(R.id.calendar_content)
                screen.showLoading(CalendarStyle.CITRUS, CalendarMode.MONTH)
                assertTrue(screen.isLoading)
                assertEquals(1, body.childCount)
                screen.display(CalendarPage(day), day, CalendarStyle.CITRUS, emptyList(), WeekFields.ISO)
                assertFalse(screen.isLoading)
                assertEquals(35, body.descendants().filterIsInstance<MonthGrid>().single()
                    .descendants().count { it is Button })
            }
        }
    }
}
