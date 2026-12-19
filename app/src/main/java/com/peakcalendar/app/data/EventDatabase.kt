package com.peakcalendar.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.content.ContentValues
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

internal const val PERSONAL = "personal"
internal data class PeakCalendar(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val color: EventColor,
    val visible: Boolean = true,
    // null inherits the app setting. An empty set explicitly disables reminders.
    val defaults: Set<Int>? = null
)

internal fun Set<Int>.encoded() = sorted().joinToString(",")
internal fun String.leads() = split(',').mapNotNull { it.toIntOrNull() }.toSet()

internal class EventDatabase(context: Context, name: String = "events.db") :
    SQLiteOpenHelper(context, name, null, 5) {
    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE events (id TEXT PRIMARY KEY, title TEXT NOT NULL,
            day TEXT NOT NULL, start TEXT, end TEXT, color TEXT NOT NULL, notes TEXT NOT NULL,
            end_day TEXT, imported_color INTEGER, starred INTEGER NOT NULL DEFAULT 0,
            prep TEXT NOT NULL DEFAULT '')""")
        extend(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        if (old < 2) db.execSQL("ALTER TABLE events ADD COLUMN end_day TEXT")
        if (old < 3) db.execSQL("ALTER TABLE events ADD COLUMN imported_color INTEGER")
        if (old < 4) {
            db.execSQL("ALTER TABLE events ADD COLUMN starred INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE events ADD COLUMN prep TEXT NOT NULL DEFAULT ''")
        }
        if (old < 5) {
            extend(db)
            if (old >= 3) db.execSQL("""INSERT INTO event_reminders(event_id, minutes, notified)
                SELECT id, reminder, notified FROM events WHERE reminder IS NOT NULL""")
        }
    }

    private fun extend(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE calendars (id TEXT PRIMARY KEY, name TEXT NOT NULL,
            color TEXT NOT NULL, visible INTEGER NOT NULL, defaults TEXT)""")
        db.saveCalendar(PeakCalendar(PERSONAL, "Personal", EventColor.VIOLET))
        db.saveCalendar(PeakCalendar("work", "Work", EventColor.OCEAN))
        db.saveCalendar(PeakCalendar("school", "School", EventColor.LEAF))
        db.execSQL("ALTER TABLE events ADD COLUMN calendar_id TEXT NOT NULL DEFAULT 'personal'")
        db.execSQL("ALTER TABLE events ADD COLUMN location TEXT NOT NULL DEFAULT ''")
        db.execSQL("CREATE INDEX event_span ON events(day,end_day)")
        db.execSQL("""CREATE TABLE event_reminders (event_id TEXT NOT NULL REFERENCES events(id)
            ON DELETE CASCADE, minutes INTEGER NOT NULL, notified INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY(event_id,minutes))""")
        db.execSQL("CREATE INDEX pending_alerts ON event_reminders(notified)")
        db.execSQL("""CREATE TABLE templates AS SELECT events.*, '' AS leads FROM events WHERE 0""")
        db.execSQL("CREATE UNIQUE INDEX template_id ON templates(id)")
    }
}

internal fun SQLiteDatabase.saveCalendar(calendar: PeakCalendar) {
    require(calendar.name.isNotBlank())
    replaceOrThrow("calendars", null, ContentValues().apply {
        put("id", calendar.id)
        put("name", calendar.name)
        put("color", calendar.color.name)
        put("visible", calendar.visible)
        put("defaults", calendar.defaults?.encoded())
    })
}

internal fun SQLiteDatabase.calendars() = rawQuery(
    "SELECT id,name,color,visible,defaults FROM calendars ORDER BY id='personal' DESC,name COLLATE NOCASE", null
).use { rows ->
    buildList {
        while (rows.moveToNext()) add(PeakCalendar(rows.getString(0), rows.getString(1),
            EventColor.valueOf(rows.getString(2)), rows.getInt(3) != 0, rows.getString(4)?.leads()))
    }
}

private const val BASE = "id,title,day,start,end,color,notes,COALESCE(end_day,day),imported_color,starred,prep,calendar_id,location"
internal const val EVENT_COLUMNS = "$BASE,(SELECT group_concat(minutes) FROM event_reminders WHERE event_id=events.id)"
internal fun android.database.Cursor.event() = CalendarEvent(
    getString(0), getString(1), LocalDate.parse(getString(2)), getString(3)?.let(LocalTime::parse),
    getString(4)?.let(LocalTime::parse), EventColor.valueOf(getString(5)), getString(6),
    LocalDate.parse(getString(7)), if (isNull(8)) null else getInt(8), getString(13)?.leads().orEmpty(),
    getInt(9) != 0, getString(10), getString(11), getString(12)
)

internal fun SQLiteDatabase.templates() = rawQuery("SELECT $BASE,leads FROM templates ORDER BY title COLLATE NOCASE", null)
    .use { rows -> buildList { while (rows.moveToNext()) add(rows.event()) } }

internal fun SQLiteDatabase.delivered(id: String) = rawQuery(
    "SELECT minutes FROM event_reminders WHERE event_id=? AND notified=1", arrayOf(id)
).use { rows -> buildSet { while (rows.moveToNext()) add(rows.getInt(0)) } }

internal fun SQLiteDatabase.storeEvent(event: CalendarEvent, delivered: Set<Int>, template: Boolean) {
    replaceOrThrow("events", null, event.values())
    for (minutes in event.reminders) {
        execSQL("INSERT INTO event_reminders(event_id,minutes,notified) VALUES(?,?,?)",
            arrayOf(event.id, minutes, if (minutes in delivered) 1 else 0))
    }
    if (template) replaceOrThrow("templates", null, event.values().apply { put("leads", event.reminders.encoded()) })
}

internal fun CalendarEvent.values() = ContentValues().apply {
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
    put("calendar_id", calendarId)
    put("location", location)
}
