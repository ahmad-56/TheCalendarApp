package com.peakcalendar.app

import android.app.Application
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Handler
import android.os.Looper
import java.time.LocalDate
import java.time.LocalTime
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

internal class JournalStore private constructor(application: Application) {
    private val database = object : SQLiteOpenHelper(application, "journal.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("""CREATE TABLE entries (
                id TEXT PRIMARY KEY NOT NULL, day TEXT NOT NULL, title TEXT NOT NULL, notes TEXT NOT NULL,
                time TEXT, latitude REAL, longitude REAL, place TEXT NOT NULL
            )""")
            db.execSQL("CREATE INDEX journal_day ON entries (day, time)")
        }

        override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) = Unit
    }
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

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
            } catch (failure: RuntimeException) {
                android.util.Log.e("PeakCalendar", "Could not access the journal", failure)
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
