package com.peakcalendar.app

import android.app.Application
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.Executors
import java.util.concurrent.Future

/** UI state belongs to the main thread. A single worker orders disk reads and writes across activity recreation. */
internal class EventStore private constructor(private val context: Application) {
    private val db = object : SQLiteOpenHelper(context, "events.db", null, 4) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("""CREATE TABLE events (id TEXT PRIMARY KEY, title TEXT NOT NULL,
                day TEXT NOT NULL, start TEXT, end TEXT, color TEXT NOT NULL, notes TEXT NOT NULL, end_day TEXT, imported_color INTEGER, reminder INTEGER, notified INTEGER NOT NULL DEFAULT 0, starred INTEGER NOT NULL DEFAULT 0, prep TEXT NOT NULL DEFAULT '')""")
        }
        override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
            if (old < 4) {
                db.execSQL("ALTER TABLE events ADD COLUMN starred INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE events ADD COLUMN prep TEXT NOT NULL DEFAULT ''")
            }
            if (old < 3) {
                db.execSQL("ALTER TABLE events ADD COLUMN imported_color INTEGER")
                db.execSQL("ALTER TABLE events ADD COLUMN reminder INTEGER")
                db.execSQL("ALTER TABLE events ADD COLUMN notified INTEGER NOT NULL DEFAULT 0")
            }
            if (old < 2) db.execSQL("ALTER TABLE events ADD COLUMN end_day TEXT")
        }
    }
    private val worker = Executors.newSingleThreadExecutor()
    private val importer = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val changes = EventChanges()
    private val listeners = mutableSetOf<() -> Unit>()
    private var importSession: String? = null
    private var importRead: Future<*>? = null
    var importState: ImportState = ImportState.Reading
        private set
    var importChanged: (() -> Unit)? = null
    private var error: Int? = null
    data class DeletedEvent(val event: CalendarEvent, val notified: Int)
    private var deletedEvent: DeletedEvent? = null
    private var savedEvent = false
    private val eventColumns = "id,title,day,start,end,color,notes,COALESCE(end_day,day),imported_color,reminder,starred,prep"

    private fun android.database.Cursor.event() = CalendarEvent(
        getString(0), getString(1), LocalDate.parse(getString(2)), getString(3)?.let(LocalTime::parse),
        getString(4)?.let(LocalTime::parse), EventColor.valueOf(getString(5)), getString(6),
        LocalDate.parse(getString(7)), if (isNull(8)) null else getInt(8), if (isNull(9)) null else getInt(9),
        getInt(10) != 0, getString(11)
    )
    var loading = true
        private set
    var events: List<CalendarEvent> = emptyList()
        private set

    init {
        worker.execute {
            val result = runCatching {
                db.readableDatabase.rawQuery("SELECT $eventColumns FROM events", null).use { cursor ->
                    buildList { while (cursor.moveToNext()) add(cursor.event()) }
                }
            }
            main.post {
                result.onSuccess(changes::load).onFailure { error = R.string.load_failed }
                loading = false
                publish(force = true)
            }
        }
        refreshReminders()
    }

    fun refreshReminders(done: () -> Unit = {}) {
        worker.execute {
            try {
                EventReminders.reconcile(context, db.writableDatabase)
            } catch (failure: RuntimeException) {
                android.util.Log.e("PeakCalendar", "Could not update event reminders", failure)
                main.post {
                    error = R.string.reminder_schedule_failed
                    publish()
                }
            } finally {
                done()
            }
        }
    }

    fun readDay(day: LocalDate, consume: (List<CalendarEvent>) -> Unit, done: () -> Unit = {}) {
        worker.execute {
            try {
                val key = day.toString()
                val entries = db.readableDatabase.rawQuery(
                    "SELECT $eventColumns FROM events WHERE day <= ? AND COALESCE(end_day,day) >= ?", arrayOf(key, key)
                ).use { rows -> buildList { while (rows.moveToNext()) add(rows.event()) } }
                consume(entries.onDate(day))
            } catch (failure: RuntimeException) {
                android.util.Log.e("PeakCalendar", "Could not refresh daily agenda", failure)
            } finally {
                done()
            }
        }
    }

    fun observe(listener: () -> Unit) { listeners.add(listener) }
    fun remove(listener: () -> Unit) { listeners.remove(listener) }
    fun takeError(): Int? = error.also { error = null }

    fun takeSavedEvent(): Boolean = savedEvent.also { savedEvent = false }

    fun takeDeletedEvent(): DeletedEvent? = deletedEvent.also { deletedEvent = null }

    fun restore(deleted: DeletedEvent) {
        if (events.none { it.id == deleted.event.id }) write(deleted.event.id, deleted.event, deleted.notified)
    }

    fun write(id: String, event: CalendarEvent?, restoredNotification: Int? = null) {
        val change = EventChanges.Change(id, event)
        changes.stage(change)
        publish()
        worker.execute {
            var deleted: DeletedEvent? = null
            var keptReminder = false
            val success = runCatching {
                val database = db.writableDatabase
                if (event == null) {
                    database.beginTransaction()
                    try {
                        deleted = database.rawQuery("SELECT $eventColumns,notified FROM events WHERE id=?", arrayOf(id)).use {
                            if (it.moveToFirst()) DeletedEvent(it.event(), it.getInt(12)) else null
                        }
                        database.delete("events", "id=?", arrayOf(id))
                        database.setTransactionSuccessful()
                    } finally {
                        database.endTransaction()
                    }
                } else if (restoredNotification != null) {
                    database.insertOrThrow("events", null, event.values().apply { put("notified", restoredNotification) })
                } else {
                    val values = event.values()
                    val lead = event.reminderMinutes
                    // Updating in place preserves the delivery flag for an unchanged reminder.
                    keptReminder = lead != null && database.update("events", values,
                        "id=? AND day=? AND COALESCE(start,'')=? AND reminder=?",
                        arrayOf(id, event.date.toString(), event.start?.toString().orEmpty(), lead.toString())) > 0
                    if (!keptReminder) database.replaceOrThrow("events", null, values)
                }
            }.isSuccess
            if (success) {
                if (!keptReminder) EventReminders.dismiss(context, id)
                DailyAgendaWidget.refresh(context)
                refreshReminders()
            }
            main.post {
                changes.finish(change, success)
                if (success && deleted != null) deletedEvent = deleted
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
        put("starred", starred)
        put("prep", prepNote)
        put("imported_color", importedColor)
        put("reminder", reminderMinutes)
    }

    fun readImport(session: String, uri: Uri) {
        if (session == importSession) return
        importRead?.cancel(false)
        importSession = session
        importState = ImportState.Reading
        importRead = importer.submit {
            try {
                val resolver = context.contentResolver
                val filename = runCatching {
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    }
                }.getOrNull()
                val calendar = requireNotNull(resolver.openInputStream(uri)).use {
                    CalendarImporter.read(it, LocalDate.now(), ZoneId.systemDefault(), context.getString(R.string.untitled_event))
                }
                main.post {
                    if (session == importSession) {
                        worker.execute {
                            val preview = try {
                                previewImport(filename, calendar)
                            } catch (_: Exception) {
                                ImportState.Error(R.string.import_read_error)
                            }
                            main.post { updateImport(session, preview) }
                        }
                    }
                }
            } catch (_: ImportTooLarge) {
                main.post { updateImport(session, ImportState.Error(R.string.import_too_large)) }
            } catch (_: Exception) {
                main.post { updateImport(session, ImportState.Error(R.string.import_read_error)) }
            }
        }
    }

    private fun previewImport(filename: String?, calendar: CalendarImport): ImportState.Preview {
        val storedDays = buildMap {
            for (batch in calendar.events.asSequence().chunked(500)) {
                val arguments = batch.map { it.id }.toTypedArray()
                val placeholders = arguments.joinToString(",") { "?" }
                db.readableDatabase.rawQuery("SELECT id,day FROM events WHERE id IN ($placeholders)", arguments).use { cursor ->
                    while (cursor.moveToNext()) put(cursor.getString(0), LocalDate.parse(cursor.getString(1)))
                }
            }
        }
        val today = LocalDate.now()
        val existingDate = storedDays.values.filter { it >= today }.minOrNull() ?: storedDays.values.maxOrNull()
        val new = calendar.events.filter { it.id !in storedDays }
        return ImportState.Preview(filename, new, storedDays.size, calendar.skipped, calendar.limitedSeries, existingDate)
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
                    DailyAgendaWidget.refresh(context)
                    changes.load(inserted)
                    publish()
                    val closest = inserted.firstOrNull { it.endDate >= LocalDate.now() } ?: inserted.lastOrNull()
                    updateImport(session, ImportState.Complete(inserted.size, closest?.date))
                } else updateImport(session, ImportState.Error(R.string.import_write_error))
            }
        }
    }

    private fun updateImport(session: String, value: ImportState) {
        if (session == importSession) {
            importState = value
            importChanged?.invoke()
        }
    }

    fun releaseImport(session: String) {
        if (importSession == session) {
            importRead?.cancel(false)
            importRead = null
            importSession = null
            importState = ImportState.Reading
        }
    }

    private fun publish(force: Boolean = false) {
        val next = changes.snapshot()
        if (next != events) events = next
        else if (!force && error == null && !savedEvent && deletedEvent == null) return
        listeners.toList().forEach { it() }
    }

    companion object {
        private var instance: EventStore? = null
        fun get(context: Application): EventStore = instance ?: EventStore(context).also { instance = it }
    }
}
