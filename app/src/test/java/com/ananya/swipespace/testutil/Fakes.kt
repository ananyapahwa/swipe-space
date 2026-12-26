package com.ananya.swipespace.testutil

import com.ananya.swipespace.data.media.MediaFilter
import com.ananya.swipespace.data.media.MediaItem
import com.ananya.swipespace.data.media.MediaSummary
import com.ananya.swipespace.data.media.MediaType
import com.ananya.swipespace.data.media.PageKey
import com.ananya.swipespace.data.repo.MediaRepository

fun item(id: Long, size: Long, type: MediaType = MediaType.Photo) = MediaItem(
    id = id, type = type, sizeBytes = size, dateMillis = 0,
    displayName = "file$id", folder = "Camera", mimeType = "image/jpeg", durationMs = 0,
)

/** A pretend gallery that pages exactly like the real MediaStore query (largest first, keyset). */
class FakeMediaRepository(items: List<MediaItem>) : MediaRepository {
    constructor(vararg sizes: Long) : this(sizes.mapIndexed { i, s -> item(i + 1L, s) })

    private val all = items.toMutableList()
    private val sorted get() = all.sortedWith(compareByDescending<MediaItem> { it.sizeBytes }.thenByDescending { it.id })
    var generation = 1L
    var pageCalls = 0

    /** Simulates another app deleting a file. */
    fun deleteExternally(id: Long) {
        all.removeAll { it.id == id }
        generation++
    }

    override suspend fun loadPage(filter: MediaFilter, after: PageKey?, limit: Int): List<MediaItem> {
        pageCalls++
        return sorted.filter {
            after == null || it.sizeBytes < after.sizeBytes || (it.sizeBytes == after.sizeBytes && it.id < after.id)
        }.take(limit)
    }

    override suspend fun summary(filter: MediaFilter) = MediaSummary(all.size, all.sumOf { it.sizeBytes })
    override suspend fun generation() = generation
    override suspend fun existing(ids: Collection<Long>) = all.map { it.id }.filter { it in ids }.toSet()
}
