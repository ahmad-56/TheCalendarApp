package com.peakcalendar.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal data class Memory(val day: LocalDate, val key: String, val caption: String)
internal fun LocalDate.canAddJournalPhoto(today: LocalDate = LocalDate.now()) = !isAfter(today)

internal data class RestorePreview(
    val photos: List<Memory>, val existing: Map<LocalDate, Memory>, val futureCount: Int = 0
) {
    val conflicts = photos.map { it.day }.filter { it in existing }
}

/** Only used on JournalStore's serial worker. Archive paths are never used as file names. */
internal class PhotoLibrary(context: Context) {
    private val root = File(context.filesDir, "memories")
    private fun file(key: String, small: Boolean = false) = File(root, key + if (small) "-small.jpg" else ".jpg")

    fun list(db: SQLiteDatabase, month: java.time.YearMonth? = null): List<Memory> {
        val days = month?.let { arrayOf(it.atDay(1).toString(), it.atEndOfMonth().toString()) }
        val where = if (days == null) "" else " WHERE day BETWEEN ? AND ?"
        return db.rawQuery("SELECT day,photo,caption FROM memories$where ORDER BY day", days).use { rows ->
            buildList {
                while (rows.moveToNext()) add(Memory(LocalDate.parse(rows.getString(0)), rows.getString(1), rows.getString(2)))
            }
        }
    }

    fun discard(photo: Memory) {
        file(photo.key).delete()
        file(photo.key, true).delete()
    }

    fun bitmap(photo: Memory, small: Boolean, size: Int): Bitmap {
        val path = file(photo.key, small).path
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true; inSampleSize = 1 }
        BitmapFactory.decodeFile(path, options)
        val side = maxOf(options.outHeight, options.outWidth)
        require(options.outWidth in 1..32000 && options.outHeight in 1..32000 &&
            options.outHeight.toLong() * options.outWidth <= 160_000_000L)
        options.inJustDecodeBounds = false
        while (side / options.inSampleSize > size) options.inSampleSize *= 2
        return requireNotNull(BitmapFactory.decodeFile(path, options))
    }

    fun stage(day: LocalDate, source: InputStream, caption: String, limit: Int = MAX_PHOTO): Memory {
        require(caption.length <= 500)
        root.mkdirs()
        val photo = Memory(day, UUID.randomUUID().toString(), caption)
        val path = file(photo.key)
        try {
            path.outputStream().use { copyLimited(source, it, limit) }
            val original = bitmap(photo, false, 3072)
            val rotation = runCatching { ExifInterface(path.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }.getOrDefault(1)
            val matrix = Matrix().apply {
                when (rotation) {
                    3, 4 -> postRotate(180f)
                    5, 6 -> postRotate(90f)
                    7, 8 -> postRotate(270f)
                }
                if (rotation in listOf(2, 4, 5, 7)) postScale(-1f, 1f)
            }
            val image = Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, true)
            if (image != original) original.recycle()
            // Treat archive photos like gallery imports. Keep only decoded pixels, never
            // the input file's metadata, GPS information or appended data.
            path.outputStream().use { check(image.compress(Bitmap.CompressFormat.JPEG, 92, it)) }
            val thumb = android.media.ThumbnailUtils.extractThumbnail(image, 192, 192)
            file(photo.key, true).outputStream().use { check(thumb.compress(Bitmap.CompressFormat.JPEG, 85, it)) }
            thumb.recycle()
            image.recycle()
            return photo
        } catch (failure: Exception) {
            discard(photo)
            throw failure
        }
    }

    fun put(db: SQLiteDatabase, photo: Memory) {
        require(photo.caption.length <= 500)
        db.replaceOrThrow("memories", null, ContentValues().apply {
            put("day", photo.day.toString())
            put("photo", photo.key)
            put("caption", photo.caption)
        })
    }

    fun export(db: SQLiteDatabase, output: OutputStream) {
        val all = list(db)
        require(all.isNotEmpty() && all.size <= 10000)
        val captions = JSONObject()
        all.forEach { captions.put(it.day.toString(), it.caption) }
        val manifest = JSONObject().put("version", 1).put("captions", captions).toString().toByteArray()
        require(manifest.size <= MAX_INDEX && all.sumOf { file(it.key).length() } <= MAX_ARCHIVE)
        ZipOutputStream(output.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("peak.json"))
            zip.write(manifest)
            zip.closeEntry()
            for (photo in all) {
                zip.putNextEntry(ZipEntry("photos/" + photo.day + ".jpg"))
                file(photo.key).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    fun preview(db: SQLiteDatabase, source: InputStream): RestorePreview {
        val staged = mutableListOf<Memory>()
        try {
            ZipInputStream(source.buffered()).use { zip ->
                require(zip.nextEntry?.name == "peak.json")
                val bytes = java.io.ByteArrayOutputStream()
                copyLimited(zip, bytes, MAX_INDEX)
                val index = JSONObject(bytes.toString("UTF-8"))
                require(index.getInt("version") == 1)
                val captions = index.getJSONObject("captions")
                require(captions.length() in 1..10000)
                var remaining = MAX_ARCHIVE
                val seen = mutableSetOf<LocalDate>()
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val day = LocalDate.parse(entry.name.removePrefix("photos/").removeSuffix(".jpg"))
                    require(day.year in 1..9999 && entry.name == "photos/$day.jpg" && seen.add(day))
                    val memory = stage(day, zip, captions.getString(day.toString()),
                        minOf(remaining, MAX_PHOTO.toLong()).toInt())
                    staged.add(memory)
                    remaining -= entry.size
                    require(entry.size > 0 && remaining >= 0)
                }
                require(staged.size == captions.length())
            }
            val today = LocalDate.now()
            val (eligible, future) = staged.partition { it.day.canAddJournalPhoto(today) }
            future.forEach(::discard)
            return RestorePreview(eligible, list(db).associateBy { it.day }, future.size)
        } catch (failure: Exception) {
            staged.forEach(::discard)
            throw failure
        }
    }

    fun restore(db: SQLiteDatabase, preview: RestorePreview, overwrite: Boolean): Int {
        val selected = preview.photos.filter { overwrite || it.day !in preview.existing }
        try {
            db.beginTransaction()
            try {
                val current = list(db).associateBy { it.day }
                val today = LocalDate.now()
                for (photo in selected) {
                    check(photo.day.canAddJournalPhoto(today))
                    check(current[photo.day] == preview.existing[photo.day] && file(photo.key).exists())
                    put(db, photo)
                }
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
        } catch (failure: Exception) {
            preview.photos.forEach(::discard)
            throw failure
        }
        for (photo in preview.photos) {
            val old = preview.existing[photo.day] ?: continue
            discard(if (overwrite) old else photo)
        }
        return selected.size
    }

    fun cleanup(db: SQLiteDatabase) {
        val kept = list(db).map { it.key }.toSet()
        root.listFiles()?.filter { it.nameWithoutExtension.removeSuffix("-small") !in kept }?.forEach { it.delete() }
    }

    private fun copyLimited(input: InputStream, output: OutputStream, limit: Int) {
        val buffer = ByteArray(32 * 1024)
        var read = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            read += count
            require(read <= limit)
            output.write(buffer, 0, count)
        }
    }

    companion object {
        private const val MAX_PHOTO = 32 * 1024 * 1024
        const val MAX_INDEX = 16 * 1024 * 1024
        const val MAX_ARCHIVE = 4L * 1024 * 1024 * 1024
    }
}
