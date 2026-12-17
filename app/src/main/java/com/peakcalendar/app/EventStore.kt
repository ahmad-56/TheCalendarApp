package com.peakcalendar.app

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors
import java.util.concurrent.Future

/** UI state belongs to the main thread. A single worker orders disk reads and writes across activity recreation. */
internal class EventStore private constructor(private val context: Application) {
    private val db = EventDatabase(context)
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
    data class DeletedEvent(val event: CalendarEvent, val notified: Set<Int>)
    private var deletedEvent: DeletedEvent? = null
    private var savedEvent = false
    var calendars = emptyList<PeakCalendar>()
        private set
    var templates = emptyList<CalendarEvent>()
        private set

    fun saveCalendar(calendar: PeakCalendar, done: () -> Unit) {
        worker.execute {
            val result = runCatching {
                db.writableDatabase.saveCalendar(calendar)
                db.readableDatabase.calendars()
            }
            main.post {
                result.onSuccess {
                    calendars = it
                    DailyAgendaWidget.refresh(context)
                    done()
                }.onFailure { error = R.string.save_failed }
                publish(force = true)
            }
        }
    }

    fun removeTemplate(id: String) {
        worker.execute {
            val result = runCatching { db.writableDatabase.delete("templates","id=?", arrayOf(id)) }
            main.post {
                result.onSuccess { templates = templates.filterNot { it.id == id } }
                    .onFailure { error = R.string.save_failed }
                publish(force = true)
            }
        }
    }

    var loading = true
        private set
    var events: List<CalendarEvent> = emptyList()
        private set

    init {
        worker.execute {
            val result = runCatching {
                val database = db.readableDatabase
                val all = database.rawQuery("SELECT $EVENT_COLUMNS FROM events", null).use { cursor ->
                    buildList { while (cursor.moveToNext()) add(cursor.event()) }
                }
                Triple(all, database.calendars(), database.templates())
            }
            main.post {
                result.onSuccess { (all, groups, saved) ->
                    calendars = groups
                    templates = saved
                    changes.load(all)
                }.onFailure { error = R.string.load_failed }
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
                if (BuildConfig.DEBUG) android.util.Log.e("PeakCalendar", "Could not update event reminders", failure)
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
                    "SELECT $EVENT_COLUMNS FROM events WHERE day <= ? AND COALESCE(end_day,day) >= ? AND calendar_id IN (SELECT id FROM calendars WHERE visible=1)", arrayOf(key, key)
                ).use { rows -> buildList { while (rows.moveToNext()) add(rows.event()) } }
                consume(entries.onDate(day))
            } catch (failure: RuntimeException) {
                if (BuildConfig.DEBUG) android.util.Log.e("PeakCalendar", "Could not refresh daily agenda", failure)
            } finally {
                done()
            }
        }
    }

    fun find(source: List<CalendarEvent>, query: String, day: LocalDate?, group: String?, starred: Boolean,
        current: () -> Boolean, done: (List<CalendarEvent>) -> Unit) {
        importer.execute {
            val matches = source.filter {
                if (!current()) return@execute
                it.matches(query, day, group, starred)
            }.sortedWith(compareBy({ it.date }, { it.start }, { it.title }))
            main.post { if (current()) done(matches) }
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

    fun write(id: String, event: CalendarEvent?, restoredNotification: Set<Int>? = null, template: Boolean = false) {
        val change = EventChanges.Change(id, event)
        changes.stage(change)
        publish()
        worker.execute {
            var deleted: DeletedEvent? = null
            var keptReminder = false
            val success = runCatching {
                val database = db.writableDatabase
                database.beginTransaction()
                try {
                    val old = database.rawQuery("SELECT $EVENT_COLUMNS FROM events WHERE id=?", arrayOf(id)).use {
                        if (it.moveToFirst()) it.event() else null
                    }
                    val delivered = database.delivered(id)
                    if (event == null) {
                        if (old != null) deleted = DeletedEvent(old, delivered)
                        database.delete("events", "id=?", arrayOf(id))
                    } else {
                        val unchanged = old?.date == event.date && old.start == event.start
                        keptReminder = unchanged && old?.reminders == event.reminders
                        database.storeEvent(event, restoredNotification ?: if (unchanged) delivered else emptySet(), template)
                    }
                    database.setTransactionSuccessful()
                } finally {
                    database.endTransaction()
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
                if (success && template && event != null) {
                    templates = (templates.filterNot { it.id == id } + event).sortedBy { it.title }
                }
                savedEvent = success && event != null
                if (!success) error = R.string.save_failed
                publish()
            }
        }
    }

    fun export(uri: Uri, finished: (Boolean) -> Unit) {
        val snapshot = events
        importer.execute {
            val success = runCatching {
                requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use {
                    exportEvents(snapshot, it)
                }
            }.isSuccess
            main.post { finished(success) }
        }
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
                        if (it.moveToFirst()) it.getString(0)?.take(256)?.filterNot { ch ->
                            ch.isISOControl() || ch in '\u202a'..'\u202e' || ch in '\u2066'..'\u2069'
                        } else null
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
        val hidden = calendars.filterNot { it.visible }.map { it.id }.toSet()
        val next = changes.snapshot().filterNot { it.calendarId in hidden }
        if (next != events) events = next
        else if (!force && error == null && !savedEvent && deletedEvent == null) return
        listeners.toList().forEach { it() }
    }

    companion object {
        private var instance: EventStore? = null
        fun get(context: Application): EventStore = instance ?: EventStore(context).also { instance = it }
    }
}
