package com.peakcalendar.app

import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LaunchStorageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun upgradeKeepsDeliveredRemindersAndImportedData() {
        val name = "test-" + UUID.randomUUID() + ".db"
        try {
            context.openOrCreateDatabase(name, 0, null).use { db ->
                db.execSQL("""CREATE TABLE events(id TEXT PRIMARY KEY, title TEXT, day TEXT, start TEXT,
                    end TEXT, color TEXT, notes TEXT, end_day TEXT, imported_color INTEGER, reminder INTEGER,
                    notified INTEGER, starred INTEGER, prep TEXT)""")
                db.execSQL("""INSERT INTO events VALUES('abc','Class','2028-02-29','12:00',NULL,
                    'LEAF','Coach','2028-03-01',1234,45,1,1,'Bring notes')""")
                db.execSQL("""INSERT INTO events VALUES('xyz','Import','2028-02-29',NULL,NULL,
                    'OCEAN','',NULL,123,NULL,0,0,'')""")
                db.version = 4
            }
            EventDatabase(context, name).use { helper ->
                val db = helper.writableDatabase
                val rows = db.rawQuery("SELECT $EVENT_COLUMNS FROM events ORDER BY id", null).use { c ->
                    buildList { while (c.moveToNext()) add(c.event()) }
                }
                val old = rows.first()
                assertEquals(PERSONAL, old.calendarId)
                assertEquals("abc", old.id)
                assertEquals(1234, old.importedColor)
                assertEquals(LocalDate.of(2028, 3, 1), old.endDate)
                assertEquals(setOf(45), old.reminders)
                assertTrue(rows.last().reminders.isEmpty())
                val changed = old.copy(title = "Changed", reminders = setOf(45, 15, 0))
                db.storeEvent(changed, db.delivered(old.id), true)
                assertEquals(setOf(45), db.delivered(old.id))
                assertEquals(changed, db.templates().single())
                val work = db.calendars().single { it.id == "work" }
                db.saveCalendar(work.copy(visible = false, defaults = emptySet()))
                val hidden = db.calendars().single { it.id == "work" }
                assertFalse(hidden.visible)
                assertEquals(emptySet<Int>(), hidden.defaults)
                db.storeEvent(changed.copy(reminders = setOf(15)), db.delivered(old.id), false)
                assertTrue(db.delivered(old.id).isEmpty())
            }
        } finally { context.deleteDatabase(name) }
    }

    @Test fun archivePreservesPhotosCaptionsAndRequiresAnExplicitConflictPolicy() {
        val folder = File(context.cacheDir, UUID.randomUUID().toString())
        val library = PhotoLibrary(object : ContextWrapper(context) {
            override fun getFilesDir() = folder
        })
        val day = LocalDate.of(2024, 2, 29)
        try {
            SQLiteDatabase.create(null).use { db ->
                db.execSQL("CREATE TABLE memories(day TEXT PRIMARY KEY,photo TEXT UNIQUE,caption TEXT)")
                val image = ByteArrayOutputStream()
                val source = Bitmap.createBitmap(30, 20, Bitmap.Config.ARGB_8888)
                source.eraseColor(android.graphics.Color.MAGENTA)
                source.compress(Bitmap.CompressFormat.PNG, 100, image)
                val first = library.stage(day, image.toByteArray().inputStream(), "Snow 🏔")
                val marker = "private-extra-metadata"
                val raw = File(folder, "memories/" + first.key + ".jpg")
                ExifInterface(raw).apply {
                    setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                    setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, marker)
                    saveAttributes()
                }
                raw.appendText(marker)
                library.put(db, first)
                val zip = ByteArrayOutputStream()
                library.export(db, zip)
                library.put(db, first.copy(caption = "Keep me"))
                fun preview() = library.preview(db, zip.toByteArray().inputStream())
                val plan = preview()
                assertEquals(listOf(day), plan.conflicts)
                assertEquals(0, library.restore(db, plan, false))
                assertEquals("Keep me", library.list(db).single().caption)
                assertEquals(1, library.restore(db, preview(), true))
                val saved = library.list(db).single()
                val restored = File(folder, "memories/" + saved.key + ".jpg")
                assertFalse(restored.readText(Charsets.ISO_8859_1).contains(marker))
                val upright = library.bitmap(saved, false, 256)
                assertEquals(20, upright.width)
                assertEquals(30, upright.height)
                upright.recycle()
                assertEquals("Snow 🏔", saved.caption)
                assertEquals(192, library.bitmap(saved, true, 192).width)
                val stale = preview()
                library.put(db, saved.copy(caption = "Newer edit"))
                assertTrue(runCatching { library.restore(db, stale, true) }.isFailure)
                val future = LocalDate.now().plusDays(2)
                val futureZip = ByteArrayOutputStream()
                ZipOutputStream(futureZip).use {
                    it.putNextEntry(ZipEntry("peak.json"))
                    it.write("""{"version":1,"captions":{"$future":"skip"}}""".toByteArray())
                    it.closeEntry()
                    it.putNextEntry(ZipEntry("photos/$future.jpg"))
                    it.write(image.toByteArray())
                }
                val skipped = library.preview(db, futureZip.toByteArray().inputStream())
                assertEquals(1, skipped.futureCount)
                assertTrue(skipped.photos.isEmpty())
                assertEquals(0, library.restore(db, skipped, true))
                val fake = ByteArrayOutputStream()
                ZipOutputStream(fake).use {
                    it.putNextEntry(ZipEntry("peak.json"))
                    it.write("""{"version":1,"captions":{"2028-02-29":"test"}}""".toByteArray())
                    it.closeEntry()
                    it.putNextEntry(ZipEntry("../2028-02-29.jpg"))
                    it.write(image.toByteArray())
                }
                assertTrue(runCatching { library.preview(db, fake.toByteArray().inputStream()) }.isFailure)
                assertEquals("Newer edit", library.list(db).single().caption)
                assertEquals(2, File(folder, "memories").listFiles()?.size)
            }
        } finally { folder.deleteRecursively() }
    }

    @Test fun hijriAdjustmentIsDisplayOnlyAndMatchesTheNextDay() {
        val day = LocalDate.of(2026, 12, 12)
        val prefs = context.getSharedPreferences("appearance", 0)
        val saved = prefs.getInt("hijriOffset", 0)
        try {
            prefs.edit().putInt("hijriOffset", 0).apply()
            val next = context.hijriDate(day.plusDays(1))
            assertNotEquals(context.hijriDate(day), next)
            prefs.edit().putInt("hijriOffset", 1).apply()
            assertEquals(next, context.hijriDate(day))
        } finally { prefs.edit().putInt("hijriOffset", saved).apply() }
    }
}
