package com.peakcalendar.app

import android.app.Application
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@Suppress("DEPRECATION")
@RunWith(AndroidJUnit4::class)
class LaunchUiTest {
    private fun View.tree(): Sequence<View> = sequence {
        yield(this@tree)
        if (this@tree is ViewGroup) {
            for (i in 0 until childCount) yieldAll(getChildAt(i).tree())
        }
    }

    @Test fun calendarDefaultsAndOverridesSurviveRotationAndCanBeSavedAsATemplate() {
        val runner = InstrumentationRegistry.getInstrumentation()
        val ctx = runner.targetContext.applicationContext as Application
        if (android.os.Build.VERSION.SDK_INT >= 33) runner.uiAutomation.grantRuntimePermission(
            ctx.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        val name = "Test " + UUID.randomUUID()
        val prefs = ctx.getSharedPreferences("appearance", 0)
        val previous = prefs.getString("defaultReminders", null)
        val date = LocalDate.now().plusDays(7)
        prefs.edit().putString("defaultReminders", "15,60").apply()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val loaded = CountDownLatch(1)
                scenario.onActivity { EventStore.get(it.application).refreshReminders(loaded::countDown) }
                assertTrue(loaded.await(12, TimeUnit.SECONDS))
                scenario.onActivity { host ->
                    host.editEventOn(date, null)
                    host.fragmentManager.executePendingTransactions()
                    val fragment = host.fragmentManager.findFragmentByTag("event-editor") as EventEditorDialog
                    val root = fragment.dialog.findViewById<View>(android.R.id.content)
                    root.findViewById<EditText>(R.id.event_title_field).setText(name)
                    assertTrue(root.findViewById<Button>(R.id.event_reminder).text.contains("15"))
                    val more = root.tree().filterIsInstance<Button>().single { it.text == host.getString(R.string.more_alert) }
                    assertFalse(more.isShown)
                    root.findViewById<View>(R.id.more_options).performClick()
                    assertTrue(more.isShown)
                    more.performClick()
                    host.fragmentManager.executePendingTransactions()
                    fragment.pickedReminder(30)
                    (fragment.childFragmentManager.findFragmentByTag("reminder") as? ReminderPickerDialog)?.dismiss()
                    root.tree().filterIsInstance<CheckBox>().single { it.text == host.getString(R.string.create_template) }.isChecked = true
                }
                scenario.recreate()
                scenario.onActivity { host ->
                    val fragment = host.fragmentManager.findFragmentByTag("event-editor") as EventEditorDialog
                    fragment.dialog.findViewById<Button>(R.id.save_event).performClick()
                }
                val saved = CountDownLatch(1)
                scenario.onActivity { EventStore.get(it.application).refreshReminders(saved::countDown) }
                assertTrue(saved.await(12, TimeUnit.SECONDS))
                scenario.onActivity { host ->
                    val store = EventStore.get(host.application)
                    val savedEvent = store.events.single { it.title == name }
                    assertEquals(setOf(15, 30, 60), savedEvent.reminders)
                    assertEquals(savedEvent, store.templates.single { it.id == savedEvent.id })
                    host.switchTab(2)
                    val page = host.findViewById<View>(R.id.journal_scroll)
                    page.tree().filterIsInstance<EditText>().single().setText(name)
                }
                val deadline = SystemClock.elapsedRealtime() + 8000
                var found = false
                while (!found && SystemClock.elapsedRealtime() < deadline) {
                    scenario.onActivity { host ->
                        found = host.findViewById<View>(R.id.journal_scroll).tree()
                            .any { it is TextView && it !is EditText && it.text.toString() == name }
                    }
                    if (!found) SystemClock.sleep(100)
                }
                assertTrue("Search should return the new event", found)
            }
        } finally {
            prefs.edit().putString("defaultReminders", previous).apply()
            runner.runOnMainSync {
                val store = EventStore.get(ctx)
                store.events.find { it.title == name }?.let {
                    store.removeTemplate(it.id)
                    store.write(it.id, null)
                }
            }
        }
    }

    @Test fun settingsAndSecondaryTabsRemainReachable() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                host.switchTab(2)
                host.switchTab(1)
                assertTrue(host.findViewById<View>(R.id.journal).isSelected)
                host.switchTab(0)
                host.findViewById<View>(R.id.settings).performClick()
                host.fragmentManager.executePendingTransactions()
                val dialog = host.fragmentManager.findFragmentByTag("settings") as CalendarSettingsDialog
                val root = dialog.dialog.findViewById<View>(android.R.id.content)
                val group = root.tree().filterIsInstance<TextView>().single { it.text == host.getString(R.string.manage_calendars) }
                (group.parent.parent as View).performClick()
                assertTrue(root.tree().filterIsInstance<Button>().single { it.text == host.getString(R.string.add_calendar) }.isShown)
                assertNotNull(root.findViewById<View>(R.id.developer_mode))
            }
        }
    }
}
