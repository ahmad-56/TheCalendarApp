package com.peakcalendar.app

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.os.SystemClock
import android.text.format.DateFormat
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DateWidgetTest {
    @Test fun launcherReceivesLiveDatesForBothProviders() {
        val test = InstrumentationRegistry.getInstrumentation()
        val context = test.targetContext
        val manager = AppWidgetManager.getInstance(context)
        val host = AppWidgetHost(context, 1433)
        if (Build.VERSION.SDK_INT >= 29) test.uiAutomation.adoptShellPermissionIdentity("android.permission.BIND_APPWIDGET")
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                lateinit var widgets: LinearLayout
                scenario.onActivity { activity ->
                    host.startListening()
                    widgets = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        for ((size, provider) in listOf(1 to CompactDateWidget::class.java, 2 to LargeDateWidget::class.java)) {
                            val id = host.allocateAppWidgetId()
                            assertTrue(manager.bindAppWidgetIdIfAllowed(id, ComponentName(context, provider)))
                            val info = manager.getAppWidgetInfo(id)
                            if (Build.VERSION.SDK_INT >= 31) {
                                assertEquals(size, info.targetCellWidth)
                                assertEquals(size, info.targetCellHeight)
                            }
                            addView(host.createView(context, id, info), context.dp(72 * size), context.dp(72 * size))
                        }
                    }
                    activity.addContentView(widgets, FrameLayout.LayoutParams(-1, -1))
                }
                val deadline = SystemClock.elapsedRealtime() + 15000
                var bound = false
                do {
                    scenario.onActivity {
                        bound = (0 until widgets.childCount).all { i ->
                            val view = widgets.getChildAt(i)
                            val card = view.findViewById<TextClock>(R.id.widget_card)
                            card?.hasOnClickListeners() == true &&
                                card.text == DateFormat.format(card.format12Hour, Calendar.getInstance()) &&
                                view.findViewById<TextClock>(R.id.widget_number).text == DateFormat.format("dd", Calendar.getInstance())
                        }
                    }
                    if (!bound) SystemClock.sleep(50)
                } while (!bound && SystemClock.elapsedRealtime() < deadline)
                assertTrue("Both sizes received a clickable, current date", bound)
            }
        } finally {
            host.stopListening()
            host.deleteHost()
            if (Build.VERSION.SDK_INT >= 29) test.uiAutomation.dropShellPermissionIdentity()
        }
    }

    @Test fun initialAndUpdatedWidgetsFollowLocalDateWithoutAProviderRedraw() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val parent = FrameLayout(activity)
                activity.addContentView(parent, FrameLayout.LayoutParams(-1, -1))
                for ((layout, compact) in listOf(R.layout.date_widget_compact to true, R.layout.date_widget_large to false)) {
                    for (initial in listOf(true, false)) {
                        val widget = if (initial) activity.layoutInflater.inflate(layout, parent, false)
                            else DateWidget.views(context, layout).apply(context, parent)
                        parent.addView(widget)
                        val width = context.dp(if (compact) 64 else 138)
                        widget.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(width + context.dp(24), View.MeasureSpec.EXACTLY))
                        widget.layout(0, 0, widget.measuredWidth, widget.measuredHeight)
                        val art = widget.findViewById<ImageView>(R.id.widget_art)
                        assertEquals(art.width, art.height)
                        val face = widget.findViewById<TextClock>(R.id.widget_number).parent.parent as View
                        assertEquals("Date lettering must span the square paper", art.width, face.width)
                        assertEquals(art.height, face.height)
                        val clockFields = listOf(
                            R.id.widget_weekday to if (compact) "EEE" else "EEEE",
                            R.id.widget_number to "dd",
                            R.id.widget_month to if (compact) "MMM" else "MMMM",
                            R.id.widget_card to widget.findViewById<TextClock>(R.id.widget_card).format12Hour.toString()
                        )
                        val dates = mutableSetOf<String>()
                        for (zone in listOf("Etc/GMT+12", "Pacific/Kiritimati")) {
                            val now = Calendar.getInstance(TimeZone.getTimeZone(zone))
                            for ((id, pattern) in clockFields) {
                                val clock = widget.findViewById<TextClock>(id)
                                assertEquals(pattern, clock.format12Hour.toString())
                                assertEquals(pattern, clock.format24Hour.toString())
                                clock.timeZone = zone
                                assertEquals(DateFormat.format(pattern, now).toString(), clock.text.toString())
                                if (id == R.id.widget_card) assertEquals(clock.text.toString(), clock.contentDescription.toString())
                                assertTrue(clock.height > 0 && clock.width > 0)
                            }
                            dates.add(widget.findViewById<TextClock>(R.id.widget_number).text.toString())
                        }
                        assertEquals(2, dates.size)
                        parent.removeView(widget)
                    }
                }
            }
        }
    }
}
