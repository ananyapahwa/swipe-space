package com.ananya.swipespace.domain

import java.util.Locale

/**
 * Turns a byte count into text like "4.2 MB". Uses 1 KB = 1000 bytes, the same as Android's
 * Settings → Storage, so the numbers match what the user sees there.
 */
fun formatBytes(bytes: Long, locale: Locale = Locale.getDefault()): String {
    if (bytes < 1000) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = -1
    while (value >= 1000 && unit < units.lastIndex) {
        value /= 1000
        unit++
    }
    // One decimal for small numbers ("4.2 MB"), none for big ones ("512 MB").
    val pattern = if (value < 100) "%.1f %s" else "%.0f %s"
    return String.format(locale, pattern, value, units[unit])
}

/** "1:05" or "1:02:03" for a video length. */
fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** "1 file" or "3 files". */
fun fileCount(count: Int): String = if (count == 1) "1 file" else "$count files"
