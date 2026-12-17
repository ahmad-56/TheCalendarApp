package com.peakcalendar.app

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@Suppress("DEPRECATION")
class JournalFlowTest {
    private val runner = InstrumentationRegistry.getInstrumentation()
    private val app = runner.targetContext.applicationContext as Application
    private val store = JournalStore.get(app)

    private fun <T> await(start: ((T) -> Unit) -> Unit): T {
        val done = CountDownLatch(1)
        var result: T? = null
        start { result = it; done.countDown() }
        assertTrue(done.await(15, TimeUnit.SECONDS))
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

    private fun ActivityScenario<MainActivity>.until(condition: (MainActivity) -> Boolean) {
        val timeout = SystemClock.elapsedRealtime() + 15000
        do {
            var ready = false
            onActivity { ready = condition(it) }
            if (ready) return
            SystemClock.sleep(100)
        } while (SystemClock.elapsedRealtime() < timeout)
        fail("Journal did not reach the expected state")
    }

    private fun MainActivity.tile(day: LocalDate): View {
        val rows = findViewById<ViewGroup>(R.id.photo_grid)
        return (0 until rows.childCount).map { rows.getChildAt(it) as ViewGroup }
            .flatMap { row -> (0 until row.childCount).map(row::getChildAt) }
            .single { it.isShown && it.contentDescription?.toString()?.startsWith(calendarDate(day, year = true)) == true }
    }

    @Test fun futureDayCanHoldNotesButRejectsThePickerAndPhotoWrites() {
        val future = LocalDate.now().plusMonths(2).withDayOfMonth(15)
        var id: String? = null
        val note = "Pack the camera"
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            try {
                scenario.onActivity { host ->
                    host.openJournal(future.minusDays(1))
                    host.tile(future).performClick()
                    assertTrue(host.tile(future).isSelected)
                    assertNull(host.fragmentManager.findFragmentByTag("photo"))
                }
                scenario.until { host ->
                    host.findViewById<View>(R.id.journal_scroll).findLabel(host.getString(R.string.photo_future))
                }
                scenario.onActivity { host ->
                    assertNull(host.findViewById<View>(R.id.photo_add_action))
                    host.pickPhoto(future)
                    host.findViewById<View>(R.id.journal_new).performClick()
                    host.fragmentManager.executePendingTransactions()
                    val editor = host.fragmentManager.findFragmentByTag("journal-editor") as JournalEditorDialog
                    assertEquals(future.toString(), editor.arguments.getString("day"))
                    id = editor.arguments.getString("id")
                    editor.dialog.findViewById<EditText>(R.id.journal_notes).setText(note)
                    editor.dialog.findViewById<View>(R.id.journal_save).performClick()
                }
                scenario.until { it.findViewById<View>(R.id.journal_scroll).findLabel(note) }
                scenario.recreate()
                scenario.until { it.findViewById<View>(R.id.journal_scroll).findLabel(note) }
                assertTrue(await<List<JournalEntry>?> { store.read(future, it) }!!.any { it.id == id })
                val image = Uri.parse("android.resource://" + app.packageName + "/" + R.drawable.calendar_artwork)
                assertFalse(await<Boolean> { store.changePhoto(future, image, null, it) })
            } finally {
                id?.let { saved -> await<Boolean> { store.delete(saved, it) } }
            }
        }
    }

    private fun View.findLabel(value: String): Boolean =
        (this is TextView && text.toString() == value && isShown) ||
            (this is ViewGroup && (0 until childCount).any { getChildAt(it).findLabel(value) })

    @Test fun bannerFollowsDisplayedMonthAndPhotoChanges() {
        val prefs = app.getSharedPreferences("appearance", 0)
        val initial = prefs.getBoolean(MonthSlideshow.PREF, false)
        val first = LocalDate.of(2003, 12, 28)
        val second = first.plusDays(1)
        val empty = first.plusYears(1)
        val old = await<List<Memory>?> { store.memories(it) }!!
        assumeTrue(old.none { it.day.year in 2003..2004 && it.day.month == first.month })
        val uri = Uri.parse("android.resource://" + app.packageName + "/" + R.drawable.calendar_artwork)
        val written = mutableListOf<LocalDate>()
        fun write(date: LocalDate, image: Uri?) {
            assertTrue(await<Boolean> { store.changePhoto(date, image, null, it) })
            if (image != null) written.add(date) else written.remove(date)
        }
        try {
            write(first, uri)
            write(second, uri)
            prefs.edit().putBoolean(MonthSlideshow.PREF, false).apply()
            // The slideshow needs window focus. A first-run launcher intent opens setup over it.
            ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)).use { scenario ->
                lateinit var screen: CalendarScreen
                fun show(date: LocalDate, mode: CalendarMode = CalendarMode.MONTH) {
                    screen.display(CalendarPage(date, mode), LocalDate.now(), CalendarStyle.CITRUS,
                        emptyList(), java.time.temporal.WeekFields.ISO)
                }
                fun MainActivity.cover() = findViewById<View>(R.id.period).parent as MonthCover
                fun MainActivity.shows(date: LocalDate) = cover().contentDescription.contains(calendarDate(date)) &&
                    findViewById<ImageView>(R.id.banner_image)?.drawable != null
                scenario.onActivity { host ->
                    host.setContentView(R.layout.calendar)
                    screen = CalendarScreen(host, {}, {}, {}, {}, {})
                    show(first)
                    assertNull(host.findViewById<View>(R.id.banner_image))
                    prefs.edit().putBoolean(MonthSlideshow.PREF, true).apply()
                    show(first, CalendarMode.WEEK)
                    assertNull(host.findViewById<View>(R.id.banner_image))
                    show(empty)
                    show(first)
                }
                scenario.until { it.shows(second) }
                scenario.onActivity { host ->
                    val photo = host.findViewById<ImageView>(R.id.banner_image)
                    assertEquals(ImageView.ScaleType.CENTER_CROP, photo.scaleType)
                    assertEquals(host.cover().width, photo.width)
                    assertEquals(host.cover().height, photo.height)
                    host.cover().performClick()
                }
                scenario.until { it.shows(first) }
                write(first, null)
                scenario.until { it.shows(second) && !it.cover().isClickable }
                write(second, null)
                scenario.until { it.findViewById<ImageView>(R.id.banner_image).drawable == null && it.cover().isClickable }
                write(second, uri)
                scenario.until { it.shows(second) }
                scenario.onActivity { show(empty) }
                // Queue after the new cover's month query on the journal worker.
                await<List<Memory>?> { store.memories(it) }
                scenario.onActivity { host ->
                    assertNull(host.findViewById<ImageView>(R.id.banner_image).drawable)
                    assertTrue(host.cover().isClickable)
                }
            }
        } finally {
            prefs.edit().putBoolean(MonthSlideshow.PREF, initial).apply()
            written.toList().forEach { write(it, null) }
        }
    }

    @Test fun existingPhotoSelectsWithoutOpeningAndBothOrientationsFillTheSameFrame() {
        val first = LocalDate.of(2004, 2, 28)
        val days = listOf(first, first.plusDays(1))
        val old = await<List<Memory>?> { store.memories(it) }!!
        assumeTrue(old.none { it.day in days })
        val written = mutableListOf<LocalDate>()
        val file = File.createTempFile("peak-journal-", ".png", app.cacheDir)
        val captions = listOf("River", "A very long caption ".repeat(20))
        try {
            days.forEachIndexed { index, date ->
                val bitmap = if (index == 0) Bitmap.createBitmap(800, 240, Bitmap.Config.ARGB_8888)
                    else Bitmap.createBitmap(240, 800, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.BLUE)
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                assertTrue(await<Boolean> { store.changePhoto(date, Uri.fromFile(file), captions[index], it) })
                written.add(date)
            }
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { it.openJournal(first.minusDays(1)) }
                scenario.until { it.findViewById<View>(R.id.photo_add_action) != null }
                scenario.onActivity { host ->
                    host.tile(first).performClick()
                    host.fragmentManager.executePendingTransactions()
                    assertNull(host.fragmentManager.findFragmentByTag("photo"))
                    host.findViewById<View>(R.id.photo_preview).performClick()
                    host.fragmentManager.executePendingTransactions()
                }
                fun MainActivity.viewer() = (fragmentManager.findFragmentByTag("photo") as MemoryViewer).dialog
                var width = 0
                for (i in days.indices) {
                    scenario.until { host ->
                        val photo = host.viewer().findViewById<ImageView>(R.id.memory_image)
                        photo?.drawable != null && photo.width > 0 &&
                            host.viewer().findViewById<TextView>(R.id.memory_caption).text.toString() == captions[i]
                    }
                    scenario.onActivity { host ->
                        val dialog = host.viewer()
                        val frame = dialog.findViewById<View>(R.id.memory_frame)
                        if (i == 0) width = frame.width
                        assertEquals(width, frame.width)
                        assertEquals(frame.height * 4, frame.width * 5)
                        val image = dialog.findViewById<ImageView>(R.id.memory_image)
                        assertEquals(frame.width, image.width)
                        assertEquals(frame.height, image.height)
                        assertEquals(ImageView.ScaleType.CENTER_CROP, image.scaleType)
                        assertEquals(host.calendarDate(days[i], year = true),
                            dialog.findViewById<TextView>(R.id.memory_date).text.toString())
                        if (i == 0) {
                            val strip = dialog.findViewById<ViewGroup>(R.id.memory_strip)
                            val track = strip.getChildAt(0) as ViewGroup
                            assertTrue("The last photo must scroll to the center", track.width > strip.width)
                            (0 until track.childCount).map(track::getChildAt)
                                .single { it.contentDescription == host.calendarDate(days[1], year = true) }.performClick()
                        }
                    }
                }
            }
        } finally {
            file.delete()
            written.forEach { date -> await<Boolean> { store.changePhoto(date, null, null, it) } }
        }
    }
}
