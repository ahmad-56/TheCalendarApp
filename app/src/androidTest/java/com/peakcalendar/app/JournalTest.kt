package com.peakcalendar.app

import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@Suppress("DEPRECATION")
class JournalTest {
    @Test fun journalKeepsTheDraftTimeAndPinOnTheChosenDate() {
        val day = LocalDate.of(2024, 2, 29)
        val time = LocalTime.of(14, 35)
        val pin = JournalPin(31.5204, 74.3587)
        val note = "Walked through the park.\nStopped to sketch."
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var entryId: String? = null
            try {
                scenario.onActivity { host ->
                    host.findViewById<View>(R.id.journal).performClick()
                    assertTrue(host.findViewById<View>(R.id.journal).isSelected)
                    // Both pages are drawn during the transition. Only Journal is interactive.
                    assertTrue(host.findViewById<View>(R.id.journal_scroll).isShown)
                    assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,
                        host.findViewById<View>(R.id.calendar_page).importantForAccessibility)
                    host.findViewById<View>(R.id.journal_date).performClick()
                    host.fragmentManager.executePendingTransactions()
                    val picker = host.fragmentManager.findFragmentByTag("journal-date") as EventDatePicker
                    picker.dismiss()
                    host.pickedDate(true, day)
                    host.findViewById<View>(R.id.journal_new).performClick()
                    host.fragmentManager.executePendingTransactions()
                    val editor = host.editor()
                    entryId = editor.arguments.getString("id")!!
                    editor.dialog.findViewById<EditText>(R.id.journal_notes).setText(note)
                    editor.pickedTime(true, time)
                    editor.pickedPin(pin)
                    editor.dialog.findViewById<EditText>(R.id.journal_place).setText("City park")
                }
                scenario.recreate()
                scenario.onActivity { host ->
                    val date = host.findViewById<View>(R.id.journal_date)
                    assertTrue(date.contentDescription.contains(host.calendarDate(day, year = true)))
                    val dialog = host.editor().dialog
                    assertEquals(note, dialog.findViewById<EditText>(R.id.journal_notes).text.toString())
                    assertEquals("City park", dialog.findViewById<EditText>(R.id.journal_place).text.toString())
                    dialog.findViewById<Button>(R.id.journal_save).performClick()
                }
                val savedId = checkNotNull(entryId)
                val entry = read(scenario, day).single { it.id == savedId }
                assertEquals(JournalEntry(savedId, day, "", note, time, pin, "City park"), entry)
                assertFalse(read(scenario, day.plusDays(1)).any { it.id == savedId })

                scenario.onActivity { host ->
                    val row = host.findViewById<View>(R.id.journal_scroll).findRow(note)
                    (checkNotNull(row).parent as View).performClick()
                    host.fragmentManager.executePendingTransactions()
                    assertEquals(note, host.editor().dialog.findViewById<EditText>(R.id.journal_notes).text.toString())
                }
            } finally {
                entryId?.let { id ->
                    val finished = CountDownLatch(1)
                    scenario.onActivity { it.journalStore.delete(id) { finished.countDown() } }
                    assertTrue(finished.await(5, TimeUnit.SECONDS))
                }
            }
        }
    }

    private fun MainActivity.editor() = fragmentManager.findFragmentByTag("journal-editor") as JournalEditorDialog

    private fun View.findRow(note: String): View? {
        if (this is android.widget.TextView && text.toString() == note) return this
        if (this is ViewGroup) {
            for (index in 0 until childCount) getChildAt(index).findRow(note)?.let { return it }
        }
        return null
    }

    private fun read(scenario: ActivityScenario<MainActivity>, day: LocalDate): List<JournalEntry> {
        val finished = CountDownLatch(1)
        var result: List<JournalEntry>? = null
        scenario.onActivity { host ->
            host.journalStore.read(day) {
                result = it
                finished.countDown()
            }
        }
        assertTrue(finished.await(5, TimeUnit.SECONDS))
        return checkNotNull(result)
    }
}
