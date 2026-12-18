package com.peakcalendar.app

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@Suppress("DEPRECATION")
class OnboardingPreviewTest {
    @Test fun scoutWavesBlinksAndReturnsToRest() {
        val scout = ScoutWave()
        fun frame(ms: Float) = Bitmap.createBitmap(364, 206, Bitmap.Config.ARGB_8888).apply {
            scout.draw(Canvas(this), ms)
        }
        val rest = frame(0f)
        val wave = frame(910f)
        val blink = frame(2210f)
        val end = frame(3000f)
        try {
            assertTrue(rest.sameAs(end))
            assertFalse(rest.sameAs(wave))
            assertFalse(blink.sameAs(wave))
            // The body stays planted while the paw moves.
            assertEquals(rest.getPixel(135, 160), wave.getPixel(135, 160))
            assertTrue((179..197).any { x ->
                (120..145).any { y -> rest.getPixel(x, y) != wave.getPixel(x, y) }
            })
        } finally {
            listOf(rest, wave, blink, end).forEach { it.recycle() }
        }
    }

    @Test fun confirmedFileImportsOnceAndPracticeDoesNotLeak() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.applicationContext as android.app.Application
        val prefs = app.getSharedPreferences("appearance", 0)
        val first = prefs.getString("firstDay", null)
        val previousReminders = prefs.getString(DEFAULT_REMINDERS, null)
        val pending = prefs.getBoolean("setupPending", false)
        val store = EventStore.get(app)
        val file = java.io.File.createTempFile("peak", ".ics", app.cacheDir)
        val uid = java.util.UUID.randomUUID().toString()
        file.writeText(listOf("BEGIN:VCALENDAR", "VERSION:2.0", "BEGIN:VEVENT", "UID:$uid",
            "DTSTART:20301218T100000", "SUMMARY:$uid", "END:VEVENT", "END:VCALENDAR").joinToString("\r\n"))
        fun waitFor(condition: () -> Boolean) {
            val deadline = android.os.SystemClock.uptimeMillis() + 15000
            while (android.os.SystemClock.uptimeMillis() < deadline) {
                var ok = false
                instrumentation.runOnMainSync { ok = condition() }
                if (ok) return
                Thread.sleep(80)
            }
            fail("Import timed out")
        }
        try {
            prefs.edit().putBoolean("setupPending", true).remove(DEFAULT_REMINDERS).apply()
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                lateinit var tour: OnboardingPreviewDialog
                scenario.onActivity { host ->
                    tour = host.fragmentManager.findFragmentByTag("onboarding") as OnboardingPreviewDialog
                    tour.dialog.findViewById<View>(R.id.onboarding_next).performClick()
                    assertEquals("30", prefs.getString(DEFAULT_REMINDERS, null))
                    tour.review(android.net.Uri.fromFile(file))
                }
                waitFor { store.importState is ImportState.Preview }
                scenario.onActivity {
                    assertFalse(store.events.any { event -> event.title == uid })
                    tour.dialog.findViewById<View>(R.id.onboarding_next).performClick()
                }
                waitFor { tour.dialog.findViewById<View>(R.id.onboarding_date) != null }
                scenario.onActivity { host ->
                    tour.dialog.findViewById<View>(R.id.onboarding_skip).performClick()
                    tour.dialog.findViewById<View>(R.id.onboarding_next).performClick()
                    host.fragmentManager.executePendingTransactions()
                    assertEquals(1, store.events.count { it.title == uid })
                    assertTrue(store.events.single { it.title == uid }.reminders.isEmpty())
                    assertFalse(prefs.getBoolean("setupPending", true))
                }
            }
        } finally {
            instrumentation.runOnMainSync {
                store.events.firstOrNull { it.title == uid }?.let { store.write(it.id, null) }
            }
            prefs.edit().putBoolean("setupPending", pending).putString("firstDay", first)
                .putString(DEFAULT_REMINDERS, previousReminders).apply()
            file.delete()
        }
    }

    private fun developer(host: MainActivity): DeveloperModeDialog {
        val settings = host.fragmentManager.findFragmentByTag("settings") as CalendarSettingsDialog
        return settings.childFragmentManager.findFragmentByTag("developer") as DeveloperModeDialog
    }

    @Test fun replayBothPathsWithoutSaving() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val store = EventStore.get(instrumentation.targetContext.applicationContext as android.app.Application)
        val ready = java.util.concurrent.CountDownLatch(1)
        store.readDay(java.time.LocalDate.now(), {}, ready::countDown)
        assertTrue(ready.await(10, java.util.concurrent.TimeUnit.SECONDS))
        val before = store.events.toList()
        // Replay starts from Settings, with no first-launch dialog already open underneath.
        val intent = Intent(instrumentation.targetContext, MainActivity::class.java)
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            for (fresh in listOf(true, false)) {
                scenario.onActivity { host ->
                    host.findViewById<View>(R.id.settings).performClick()
                    host.fragmentManager.executePendingTransactions()
                    val settings = host.fragmentManager.findFragmentByTag("settings") as CalendarSettingsDialog
                    settings.dialog.findViewById<View>(R.id.developer_mode).performClick()
                    settings.childFragmentManager.executePendingTransactions()
                    developer(host).dialog.findViewById<View>(R.id.onboarding_preview).performClick()
                    host.fragmentManager.executePendingTransactions()
                    val dialog = (host.fragmentManager.findFragmentByTag("onboarding") as OnboardingPreviewDialog).dialog
                    fun tap(id: Int) = assertTrue(dialog.findViewById<View>(id).performClick())
                    tap(R.id.onboarding_next)
                    if (fresh) tap(R.id.onboarding_alternative)
                    else repeat(2) { tap(R.id.onboarding_next) }
                    tap(R.id.onboarding_date)
                    if (fresh) {
                        assertNull(dialog.findViewById<View>(R.id.onboarding_example))
                        tap(R.id.onboarding_next)
                    }
                    assertNotNull(dialog.findViewById<View>(R.id.onboarding_example))
                }
                scenario.recreate()
                scenario.onActivity { host ->
                    val dialog = (host.fragmentManager.findFragmentByTag("onboarding") as OnboardingPreviewDialog).dialog
                    dialog.findViewById<View>(R.id.onboarding_star).performClick()
                    assertEquals(host.getString(R.string.has_starred_event),
                        dialog.findViewById<View>(R.id.onboarding_star).contentDescription)
                    repeat(2) { dialog.findViewById<View>(R.id.onboarding_next).performClick() }
                    host.fragmentManager.executePendingTransactions()
                    assertNull(host.fragmentManager.findFragmentByTag("onboarding"))
                    assertEquals(before, store.events.toList())
                }
            }
        }
    }
}
