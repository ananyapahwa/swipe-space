package com.ananya.swipespace.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.ananya.swipespace.data.media.MediaItem
import com.ananya.swipespace.data.media.MediaType

/**
 * Where a file is in its life inside SwipeSpace:
 *
 *   swipe right → KEPT
 *   swipe left  → MARKED ──confirm (system says OK)──▶ TRASHED ──delete forever──▶ DELETED
 *                   ▲            rescue on Review → KEPT         restore → removed
 *
 * Only DELETED counts as freed space: trashed files still take up storage.
 */
enum class DecisionStatus { KEPT, MARKED, TRASHED, DELETED }

/**
 * One saved decision. It also copies the file's details (size, name, date...) so the Review and
 * Trash screens can show it even when MediaStore no longer lists it (trashed files are hidden
 * from normal queries).
 */
@Entity(tableName = "decisions", indices = [Index("status")])
data class DecisionEntity(
    @PrimaryKey val mediaId: Long,
    val status: DecisionStatus,
    val mediaType: MediaType,
    val sizeBytes: Long,
    val dateMillis: Long,
    val displayName: String,
    val folder: String,
    val mimeType: String,
    val durationMs: Long,
    /** When the status last changed, in milliseconds. */
    val updatedAt: Long,
) {
    fun toMediaItem() = MediaItem(
        id = mediaId,
        type = mediaType,
        sizeBytes = sizeBytes,
        dateMillis = dateMillis,
        displayName = displayName,
        folder = folder,
        mimeType = mimeType,
        durationMs = durationMs,
    )

    companion object {
        fun from(item: MediaItem, status: DecisionStatus, now: Long) = DecisionEntity(
            mediaId = item.id,
            status = status,
            mediaType = item.type,
            sizeBytes = item.sizeBytes,
            dateMillis = item.dateMillis,
            displayName = item.displayName,
            folder = item.folder,
            mimeType = item.mimeType,
            durationMs = item.durationMs,
            updatedAt = now,
        )
    }
}

/** Count and total size of a group of decisions, e.g. everything MARKED. */
data class CountAndSize(val count: Int, val bytes: Long) {
    companion object {
        val ZERO = CountAndSize(0, 0)
    }
}
