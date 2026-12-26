package com.ananya.swipespace.data.repo

import com.ananya.swipespace.data.media.MediaFilter
import com.ananya.swipespace.data.media.MediaItem
import com.ananya.swipespace.data.media.MediaStoreSource
import com.ananya.swipespace.data.media.MediaSummary
import com.ananya.swipespace.data.media.PageKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What the rest of the app may ask about media. It's an interface so unit tests can pass in a
 * fake gallery instead of a real phone.
 */
interface MediaRepository {
    suspend fun loadPage(filter: MediaFilter, after: PageKey?, limit: Int): List<MediaItem>
    suspend fun summary(filter: MediaFilter): MediaSummary
    suspend fun generation(): Long

    /** Which of [ids] still exist in the gallery. */
    suspend fun existing(ids: Collection<Long>): Set<Long>
}

/** The real implementation: MediaStore queries, moved onto a background thread. */
class MediaStoreRepository(
    private val source: MediaStoreSource,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : MediaRepository {
    override suspend fun loadPage(filter: MediaFilter, after: PageKey?, limit: Int) =
        withContext(io) { source.queryPage(filter, after, limit) }

    override suspend fun summary(filter: MediaFilter) = withContext(io) { source.summary(filter) }

    override suspend fun generation() = withContext(io) { source.generation() }

    override suspend fun existing(ids: Collection<Long>) = withContext(io) { source.existing(ids) }
}

/** Where the page after [this] one starts. */
fun List<MediaItem>.nextKey(): PageKey? = lastOrNull()?.let { PageKey(it.sizeBytes, it.id) }
