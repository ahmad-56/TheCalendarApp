package com.peakcalendar.app

import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@Suppress("DEPRECATION")
@RunWith(AndroidJUnit4::class)
class SecurityRegressionTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun onlyPickerContentWithTheRequestedGrantIsAccepted() {
        val file = Uri.parse("content://documents.test/document/1")
        val readOnly = object : ContextWrapper(context) {
            override fun checkUriPermission(uri: Uri, pid: Int, uid: Int, modeFlags: Int): Int =
                if (modeFlags == Intent.FLAG_GRANT_READ_URI_PERMISSION) PackageManager.PERMISSION_GRANTED
                else PackageManager.PERMISSION_DENIED
        }
        assertTrue(readOnly.canUsePickerResult(file, write = false))
        assertFalse(readOnly.canUsePickerResult(file, write = true))
        for (path in listOf("file:///private/photo.jpg", "content:///missing", "https://example.org/photo",
            "android.resource://com.peakcalendar.app/raw/example")) {
            assertFalse(readOnly.canUsePickerResult(Uri.parse(path), write = false))
        }
        assertFalse(context.canUsePickerResult(file, write = false))
    }

    @Test fun onlyExactTileAddressesAndBoundedMapStateAreAccepted() {
        val url = "https://tile.openstreetmap.org/4/8/5.png"
        assertTrue(JournalMapDialog.isMapTile(Uri.parse(url)))
        for (bad in listOf(url.replace("https:", "http:"), url + "?extra=data", url + "#fragment",
            url.replace(".org/", ".org.example/"), url.replace(".org/", ".org:8000/"))) {
            assertFalse(JournalMapDialog.isMapTile(Uri.parse(bad)))
        }
        val json = """{"latitude":12.5,"longitude":-34.2,"zoom":3,"available":true}"""
        assertEquals(MapState(JournalPin(12.5, -34.2), 3, true), parseMapState(json))
        for (invalid in listOf(null, "{}", "[", json.replace("12.5", "93"), json.replace("-34.2", "189"),
            json.replace("true", "1"), json.replace(":3,", ":45,"), "x".repeat(257))) {
            assertNull(parseMapState(invalid))
        }
    }

    @Test fun offlineMapLoadsLocalPageAndReportsUnavailableTilesThroughItsPort() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var sheet: JournalMapDialog
            lateinit var map: WebView
            scenario.onActivity { host ->
                sheet = JournalMapDialog.new(CalendarStyle.SORBET, null)
                host.fragmentManager.beginTransaction().add(sheet, "test-map").commitNow()
                map = sheet.dialog.findViewById(R.id.journal_map_view)
                map.settings.blockNetworkLoads = true
                assertFalse(map.settings.allowFileAccess)
                assertFalse(map.settings.allowContentAccess)
            }
            fun View.hasStatus(message: String): Boolean = when (this) {
                is TextView -> text.toString() == message
                is ViewGroup -> (0 until childCount).any { getChildAt(it).hasStatus(message) }
                else -> false
            }
            val end = SystemClock.elapsedRealtime() + 30000
            var ready = false
            do {
                SystemClock.sleep(150)
                scenario.onActivity {
                    ready = sheet.dialog.findViewById<View>(android.R.id.content)
                        .hasStatus(context.getString(R.string.journal_map_unavailable))
                }
            } while (!ready && SystemClock.elapsedRealtime() < end)
            scenario.onActivity {
                assertEquals("https://appassets.androidplatform.net/journal-map/map.html", map.url)
                assertTrue("The local map delivered its tile status", ready)
                sheet.dismiss()
            }
        }
    }
}
