package com.ananya.swipespace.data.media

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.os.Bundle
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns

/**
 * The only class that talks to MediaStore directly. Everything here does disk work, so callers
 * must run it off the main thread (MediaRepository does that).
 *
 * MediaStore automatically hides files in the trash and files the user didn't share
 * ("selected photos only"), so no extra filtering is needed for those.
 */
class MediaStoreSource(private val context: Context) {

    private val resolver: ContentResolver get() = context.contentResolver

    /** The "Files" collection holds both images and videos, so one query can sort them together. */
    private val filesUri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)

    private val projection = arrayOf(
        FileColumns._ID,
        FileColumns.SIZE,
        FileColumns.MEDIA_TYPE,
        FileColumns.DISPLAY_NAME,
        FileColumns.MIME_TYPE,
        FileColumns.DATE_TAKEN,
        FileColumns.DATE_ADDED,
        FileColumns.BUCKET_DISPLAY_NAME,
        FileColumns.RELATIVE_PATH,
        FileColumns.DURATION,
    )

    /** Up to [limit] items for [filter], largest first, starting after [after]. */
    fun queryPage(filter: MediaFilter, after: PageKey?, limit: Int): List<MediaItem> {
        val selection = MediaQuery.selection(filter, after)
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection.sql)
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selection.args)
            putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, MediaQuery.SORT_ORDER)
            putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
        }
        return resolver.query(filesUri, projection, args, null)?.use { cursor ->
            val columns = Columns(cursor)
            buildList(cursor.count) {
                while (cursor.moveToNext()) add(columns.read(cursor))
            }
        } ?: emptyList()
    }

    /** Count and total size for [filter]. Reads only the size column, so it's fast even for 10,000+ rows. */
    fun summary(filter: MediaFilter): MediaSummary {
        val selection = MediaQuery.selection(filter)
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection.sql)
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selection.args)
        }
        return resolver.query(filesUri, arrayOf(FileColumns.SIZE), args, null)?.use { cursor ->
            var total = 0L
            while (cursor.moveToNext()) total += cursor.getLong(0)
            MediaSummary(cursor.count, total)
        } ?: MediaSummary(0, 0)
    }

    /**
     * Which of [ids] still exist (not deleted or trashed by another app). Asks in chunks,
     * because SQLite limits how many ? placeholders one query may have.
     */
    fun existing(ids: Collection<Long>): Set<Long> {
        val found = HashSet<Long>()
        ids.distinct().chunked(500).forEach { chunk ->
            val args = Bundle().apply {
                putString(
                    ContentResolver.QUERY_ARG_SQL_SELECTION,
                    "${FileColumns._ID} IN (${chunk.joinToString(",") { "?" }})",
                )
                putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, chunk.map { it.toString() }.toTypedArray())
            }
            resolver.query(filesUri, arrayOf(FileColumns._ID), args, null)?.use { c ->
                while (c.moveToNext()) found += c.getLong(0)
            }
        }
        return found
    }

    /**
     * A number that changes whenever anything in MediaStore changes (a new photo, a deletion
     * by another app...). Comparing it before and after lets us skip reloading when nothing changed.
     */
    fun generation(): Long =
        MediaStore.getExternalVolumeNames(context).sumOf { MediaStore.getGeneration(context, it) }

    /** Reads column positions once per query, instead of looking them up for every row. */
    private class Columns(c: Cursor) {
        val id = c.getColumnIndexOrThrow(FileColumns._ID)
        val size = c.getColumnIndexOrThrow(FileColumns.SIZE)
        val mediaType = c.getColumnIndexOrThrow(FileColumns.MEDIA_TYPE)
        val name = c.getColumnIndexOrThrow(FileColumns.DISPLAY_NAME)
        val mime = c.getColumnIndexOrThrow(FileColumns.MIME_TYPE)
        val dateTaken = c.getColumnIndexOrThrow(FileColumns.DATE_TAKEN)
        val dateAdded = c.getColumnIndexOrThrow(FileColumns.DATE_ADDED)
        val bucket = c.getColumnIndexOrThrow(FileColumns.BUCKET_DISPLAY_NAME)
        val relativePath = c.getColumnIndexOrThrow(FileColumns.RELATIVE_PATH)
        val duration = c.getColumnIndexOrThrow(FileColumns.DURATION)

        fun read(c: Cursor): MediaItem {
            val id = c.getLong(id)
            val isVideo = c.getInt(mediaType) == MediaQuery.TYPE_VIDEO
            // DATE_TAKEN is in milliseconds but may be missing; DATE_ADDED is in seconds.
            val taken = if (c.isNull(dateTaken)) 0L else c.getLong(dateTaken)
            val date = if (taken > 0) taken else c.getLong(dateAdded) * 1000
            val folder = c.getString(bucket)
                ?: c.getString(relativePath)?.trimEnd('/')?.substringAfterLast('/')
                ?: ""
            return MediaItem(
                id = id,
                type = if (isVideo) MediaType.Video else MediaType.Photo,
                sizeBytes = c.getLong(size),
                dateMillis = date,
                displayName = c.getString(name) ?: "",
                folder = folder,
                mimeType = c.getString(mime) ?: "",
                durationMs = if (c.isNull(duration)) 0L else c.getLong(duration),
            )
        }
    }
}
