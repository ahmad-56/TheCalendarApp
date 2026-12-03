package com.peakcalendar.app

import android.app.Application
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Handler
import android.os.Looper
import android.net.Uri
import android.provider.OpenableColumns
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.Executors

/** UI state belongs to the main thread. A single worker orders disk reads and writes across activity recreation. */
internal class EventStore private constructor(private val context: Application) {
    private val db = object : SQLiteOpenHelper(context, "events.db", null, 2) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("""CREATE TABLE events (id TEXT PRIMARY KEY, title TEXT NOT NULL,
                day TEXT NOT NULL, start TEXT, end TEXT, color TEXT NOT NULL, notes TEXT NOT NULL, end_day TEXT)""")
        }
        override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
            if (old < 2) db.execSQL("ALTER TABLE events ADD COLUMN end_day TEXT")
        }
    }
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val changes = EventChanges()
    private val listeners = mutableSetOf<() -> Unit>()
    private var importSession: String? = null
    var importState: ImportState = ImportState.Reading
        private set
    var importChanged: (() -> Unit)? = null
    private var error: Int? = null
    private var savedEvent = false
    var loading = true
        private set
    var events: List<CalendarEvent> = emptyList()
        private set

    init {
        worker.execute {
            val result = runCatching {
                db.readableDatabase.rawQuery("SELECT id,title,day,start,end,color,notes,COALESCE(end_day,day) FROM events", null).use { cursor ->
                    buildList {
                        while (cursor.moveToNext()) add(CalendarEvent(cursor.getString(0), cursor.getString(1),
                            LocalDate.parse(cursor.getString(2)), cursor.getString(3)?.let(LocalTime::parse),
                            cursor.getString(4)?.let(LocalTime::parse), EventColor.valueOf(cursor.getString(5)), cursor.getString(6), LocalDate.parse(cursor.getString(7))))
                    }
                }
            }
            main.post {
                result.onSuccess(changes::load).onFailure { error = R.string.load_failed }
                loading = false
                publish(force = true)
            }
        }
    }

    fun observe(listener: () -> Unit) { listeners.add(listener) }
    fun remove(listener: () -> Unit) { listeners.remove(listener) }
    fun takeError(): Int? = error.also { error = null }

    fun takeSavedEvent(): Boolean = savedEvent.also { savedEvent = false }

    fun write(id: String, event: CalendarEvent?) {
        val change = EventChanges.Change(id, event)
        changes.stage(change)
        publish()
        worker.execute {
            val success = runCatching {
                if (event == null) {
                    db.writableDatabase.delete("events", "id=?", arrayOf(id))
                } else {
                    db.writableDatabase.replaceOrThrow("events", null, event.values())
                }
            }.isSuccess
            main.post {
                changes.finish(change, success)
                savedEvent = success && event != null
                if (!success) error = R.string.save_failed
                publish()
            }
        }
    }

    private fun CalendarEvent.values() = ContentValues().apply {
        put("id", id)
        put("title", title)
        put("day", date.toString())
        put("end_day", endDate.toString())
        put("start", start?.toString())
        put("end", end?.toString())
        put("color", color.name)
        put("notes", notes)
    }

    fun readImport(session: String, uri: Uri) {
        if (session == importSession) return
        importSession = session
        importState = ImportState.Reading
        worker.execute {
            val result = try {
                val resolver = context.contentResolver
                val filename = runCatching {
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    }
                }.getOrNull()
                val calendar = requireNotNull(resolver.openInputStream(uri)).use {
                    CalendarImporter.read(it, LocalDate.now(), ZoneId.systemDefault(), context.getString(R.string.untitled_event))
                }
                val storedDays = db.readableDatabase.rawQuery("SELECT id,day FROM events", null).use { cursor ->
                    buildMap { while (cursor.moveToNext()) put(cursor.getString(0), LocalDate.parse(cursor.getString(1))) }
                }
                val new = calendar.events.filter { it.id !in storedDays }
                val existing = calendar.events.mapNotNull { storedDays[it.id] }
                val today = LocalDate.now()
                val existingDate = existing.filter { it >= today }.minOrNull() ?: existing.maxOrNull()
                ImportState.Preview(filename, new, existing.size, calendar.skipped, calendar.limitedSeries, existingDate)
            } catch (_: ImportTooLarge) {
                ImportState.Error(R.string.import_too_large)
            } catch (_: Exception) {
                ImportState.Error(R.string.import_read_error)
            }
            main.post { updateImport(session, result) }
        }
    }

    fun commitImport(session: String) {
        val preview = importState as? ImportState.Preview ?: return
        if (session != importSession || preview.events.isEmpty()) return
        updateImport(session, ImportState.Saving)
        worker.execute {
            val inserted = mutableListOf<CalendarEvent>()
            val success = runCatching {
                val database = db.writableDatabase
                database.beginTransaction()
                try {
                    for (event in preview.events) {
                        if (database.insertWithOnConflict("events", null, event.values(), SQLiteDatabase.CONFLICT_IGNORE) != -1L)
                            inserted.add(event)
                    }
                    database.setTransactionSuccessful()
                } finally {
                    database.endTransaction()
                }
            }.isSuccess
            main.post {
                if (success) {
                    changes.load(inserted)
                    publish()
                    val closest = inserted.firstOrNull { it.endDate >= LocalDate.now() } ?: inserted.lastOrNull()
                    updateImport(session, ImportState.Complete(inserted.size, closest?.date))
                } else updateImport(session, ImportState.Error(R.string.import_write_error))
            }
        }
    }

    private fun updateImport(session: String, value: ImportState) {
        if (session != importSession) return
        importState = value
        importChanged?.invoke()
    }

    fun releaseImport(session: String) {
        if (importSession == session) {
            importSession = null
            importState = ImportState.Reading
        }
    }

    private fun publish(force: Boolean = false) {
        val next = changes.snapshot()
        if (!force && next == events && error == null && !savedEvent) return
        events = next
        listeners.toList().forEach { it() }
    }

    companion object {
        private var instance: EventStore? = null
        fun get(context: Application): EventStore = instance ?: EventStore(context).also { instance = it }
    }
}
