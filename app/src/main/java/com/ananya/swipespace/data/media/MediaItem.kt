package com.ananya.swipespace.data.media

enum class MediaType { Photo, Video }

/** The filter chips on the Home screen. */
enum class MediaFilter(val label: String) {
    All("All"),
    Photos("Photos"),
    Videos("Videos"),
    Screenshots("Screenshots"),
}

/**
 * One photo or video, as read from MediaStore. This holds only details about the file, not the
 * image itself; thumbnails are loaded on demand from its content URI (see MediaUris.kt).
 * No Android types here, so the decision logic that uses it can be unit-tested on a computer.
 */
data class MediaItem(
    val id: Long,
    val type: MediaType,
    val sizeBytes: Long,
    /** When the photo was taken, or when it was added if the camera didn't record that. Milliseconds. */
    val dateMillis: Long,
    val displayName: String,
    /** The folder name the Gallery shows, e.g. "Camera" or "Screenshots". */
    val folder: String,
    val mimeType: String,
    /** Video length in milliseconds; 0 for photos. */
    val durationMs: Long,
)

/** Count and total bytes of everything that matches a filter. */
data class MediaSummary(val count: Int, val totalBytes: Long)
