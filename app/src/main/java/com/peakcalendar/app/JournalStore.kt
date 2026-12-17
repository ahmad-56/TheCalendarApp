package com.peakcalendar.app

import android.app.Application
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Handler
import android.os.Looper
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.concurrent.Executors

internal data class JournalPin(val latitude: Double, val longitude: Double)

internal data class JournalEntry(
    val id: String,
    val day: LocalDate,
    val title: String,
    val notes: String,
    val time: LocalTime?,
    val pin: JournalPin?,
    val place: String
)

internal class JournalStore private constructor(private val application: Application) {
    private val database = object : SQLiteOpenHelper(application, "journal.db", null, 2) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("""CREATE TABLE entries (
                id TEXT PRIMARY KEY NOT NULL, day TEXT NOT NULL, title TEXT NOT NULL, notes TEXT NOT NULL,
                time TEXT, latitude REAL, longitude REAL, place TEXT NOT NULL
            )""")
            db.execSQL("CREATE INDEX journal_day ON entries (day, time)")
            createPhotos(db)
        }

        private fun createPhotos(db: SQLiteDatabase) = db.execSQL("""CREATE TABLE memories (
            day TEXT PRIMARY KEY, photo TEXT UNIQUE NOT NULL, caption TEXT NOT NULL)""")

        override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
            if (old < 2) createPhotos(db)
        }
    }
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    private val photos = PhotoLibrary(application)
    private val photoObservers = mutableSetOf<() -> Unit>()
    fun observePhotos(changed: () -> Unit) { photoObservers.add(changed) }
    fun removePhotoObserver(changed: () -> Unit) { photoObservers.remove(changed) }
    private val cache = android.util.LruCache<String, android.graphics.Bitmap>(36)

    init { run<Unit>({}) { photos.cleanup(it) } }

    fun usage(done: (Pair<Int, Long>?) -> Unit) = run(done) { db ->
        photos.list(db).size to (java.io.File(application.filesDir, "memories").listFiles()?.sumOf { it.length() } ?: 0L)
    }

    fun memories(done: (List<Memory>?) -> Unit) = run(done) { photos.list(it) }

    // Thumbnails can take longer than a month change. Only decode images still on screen.
    fun month(month: YearMonth, done: (Map<LocalDate, Memory>?) -> Unit) =
        run(done) { photos.list(it, month).associateBy(Memory::day) }

    fun image(item: Memory, small: Boolean, current: () -> Boolean = { true }, maxSide: Int = 2048,
        done: (android.graphics.Bitmap?) -> Unit) {
        if (small) cache.get(item.key)?.let { done(it); return }
        worker.execute {
            if (!current()) return@execute
            val bitmap = try {
                if (small) cache.get(item.key) ?: photos.bitmap(item, true, 192).also { cache.put(item.key, it) }
                else photos.bitmap(item, false, maxSide)
            } catch (_: Exception) { null }
            main.post { if (current()) done(bitmap) }
        }
    }

    fun changePhoto(day: LocalDate, uri: android.net.Uri?, caption: String?, done: (Boolean) -> Unit) =
        run<Unit>({
            if (it != null && (uri != null || caption == null)) photoObservers.toList().forEach { notify -> notify() }
            done(it != null)
        }) { db ->
            if (uri != null) require(day.canAddJournalPhoto())
            val old = photos.list(db, YearMonth.from(day)).find { it.day == day }
            when {
                uri != null -> {
                    val photo = requireNotNull(application.contentResolver.openInputStream(uri)).use {
                        photos.stage(day, it, caption ?: old?.caption.orEmpty())
                    }
                    try {
                        // The device date can change while a large image is being decoded.
                        require(day.canAddJournalPhoto())
                        photos.put(db, photo)
                    } catch (e: Exception) {
                        photos.discard(photo)
                        throw e
                    }
                }
                caption != null -> photos.put(db, requireNotNull(old).copy(caption = caption))
                else -> db.delete("memories", "day=?", arrayOf(day.toString()))
            }
            if (old != null && (uri != null || caption == null)) {
                cache.remove(old.key)
                photos.discard(old)
            }
        }

    fun export(uri: android.net.Uri, done: (Boolean) -> Unit) = run<Unit>({ done(it != null) }) { db ->
        requireNotNull(application.contentResolver.openOutputStream(uri, "wt")).use { photos.export(db, it) }
    }

    fun preview(uri: android.net.Uri, done: (RestorePreview?) -> Unit) = run(done) { db ->
        requireNotNull(application.contentResolver.openInputStream(uri)).use { photos.preview(db, it) }
    }

    fun restore(preview: RestorePreview, overwrite: Boolean?, done: (Int?) -> Unit) = run({ count: Int? ->
        if (count != null && count > 0) photoObservers.toList().forEach { it() }
        done(count)
    }) { db ->
        if (overwrite == null) {
            preview.photos.forEach(photos::discard)
            0
        } else photos.restore(db, preview, overwrite)
    }

    fun search(query: String, day: LocalDate?, current: () -> Boolean, done: (List<JournalHit>?) -> Unit) = run(done) { db ->
        if (!current()) return@run emptyList()
        val matches = mutableListOf<JournalHit>()
        val where = if (day == null) "" else " WHERE day=?"
        db.rawQuery("SELECT day,title,notes,place,id FROM entries$where", day?.let { arrayOf(it.toString()) }).use { rows ->
            while (rows.moveToNext()) {
                if (!current()) return@run emptyList()
                val date = LocalDate.parse(rows.getString(0))
                val text = (1..3).map { rows.getString(it) }.filter { it.isNotBlank() }.joinToString(" · ")
                if ((day == null || date == day) && matchesQuery(date, date, text, query))
                    matches.add(JournalHit(date, text, entryId = rows.getString(4)))
            }
        }
        for (photo in photos.list(db, day?.let(YearMonth::from))) {
            if (!current()) return@run emptyList()
            if ((day == null || photo.day == day) && matchesQuery(photo.day, photo.day, photo.caption, query))
                matches.add(JournalHit(photo.day, photo.caption, photo))
        }
        matches.sortedBy { it.day }
    }

    fun read(day: LocalDate, finished: (List<JournalEntry>?) -> Unit) = run(finished) { db ->
        db.rawQuery("""SELECT id, title, notes, time, latitude, longitude, place FROM entries
            WHERE day = ? ORDER BY time IS NULL, time, rowid""", arrayOf(day.toString())).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val pin = if (cursor.isNull(4)) null else JournalPin(cursor.getDouble(4), cursor.getDouble(5))
                    add(JournalEntry(cursor.getString(0), day, cursor.getString(1), cursor.getString(2),
                        cursor.getString(3)?.let(LocalTime::parse), pin, cursor.getString(6)))
                }
            }
        }
    }

    fun save(entry: JournalEntry, finished: (Boolean) -> Unit) = run<Unit>({ finished(it != null) }) { db ->
        val values = ContentValues().apply {
            put("id", entry.id)
            put("day", entry.day.toString())
            put("title", entry.title)
            put("notes", entry.notes)
            put("time", entry.time?.toString())
            put("latitude", entry.pin?.latitude)
            put("longitude", entry.pin?.longitude)
            put("place", entry.place)
        }
        if (db.update("entries", values, "id = ?", arrayOf(entry.id)) == 0) {
            db.insertOrThrow("entries", null, values)
        }
    }

    fun delete(id: String, finished: (Boolean) -> Unit) = run({ finished(it != null) }) { db ->
        db.delete("entries", "id = ?", arrayOf(id))
    }

    private fun <T : Any> run(finished: (T?) -> Unit, operation: (SQLiteDatabase) -> T) {
        worker.execute {
            val result = try {
                operation(database.writableDatabase)
            } catch (failure: Exception) {
                if (BuildConfig.DEBUG) android.util.Log.e("PeakCalendar", "Could not access the journal", failure)
                null
            }
            main.post { finished(result) }
        }
    }

    companion object {
        private var instance: JournalStore? = null
        fun get(application: Application) = instance ?: JournalStore(application).also { instance = it }
    }
}
