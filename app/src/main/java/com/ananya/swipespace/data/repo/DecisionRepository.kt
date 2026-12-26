package com.ananya.swipespace.data.repo

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import com.ananya.swipespace.data.db.CountAndSize
import com.ananya.swipespace.data.db.DecisionDao
import com.ananya.swipespace.data.db.DecisionEntity
import com.ananya.swipespace.data.db.DecisionStatus
import com.ananya.swipespace.data.media.MediaItem
import com.ananya.swipespace.domain.Decision
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Where swipe decisions are stored. Screens only talk to this interface, so tests can use a
 * simple in-memory fake and the real app uses Room.
 */
interface DecisionRepository {
    /** Save a swipe: Keep → KEPT, Delete → MARKED. */
    suspend fun record(item: MediaItem, decision: Decision)

    /** Forget a decision entirely (Undo on the deck). */
    suspend fun remove(mediaId: Long)

    /** IDs of every file already decided on, in any status; the deck skips these. */
    suspend fun decidedIds(): Set<Long>

    /** Files marked for deletion, largest first, loaded a page at a time. */
    fun markedPaged(): Flow<PagingData<MediaItem>>

    /** Live count and total size of marked files. */
    fun markedTotals(): Flow<CountAndSize>

    suspend fun markedIds(): List<Long>

    /** Change marked files to kept ("rescue" on the Review screen). */
    suspend fun rescue(mediaIds: List<Long>)

    /** Put rescued files back to marked (the Undo on the rescue snackbar). */
    suspend fun unrescue(mediaIds: List<Long>)

    /** Forget decisions for files that no longer exist. */
    suspend fun forget(mediaIds: List<Long>)

    /** Forget every "keep", so those files show up in the deck again. Returns how many. */
    suspend fun resetKept(): Int
}

/** The real implementation, backed by the Room database. */
class RoomDecisionRepository(
    private val dao: DecisionDao,
    private val clock: () -> Long = System::currentTimeMillis,
) : DecisionRepository {

    override suspend fun record(item: MediaItem, decision: Decision) {
        val status = if (decision == Decision.Delete) DecisionStatus.MARKED else DecisionStatus.KEPT
        dao.upsert(DecisionEntity.from(item, status, clock()))
    }

    override suspend fun remove(mediaId: Long) = dao.delete(mediaId)

    override suspend fun decidedIds(): Set<Long> = dao.allIds().toHashSet()

    override fun markedPaged(): Flow<PagingData<MediaItem>> =
        Pager(PagingConfig(pageSize = 60, enablePlaceholders = false)) {
            dao.pagingWithStatus(DecisionStatus.MARKED)
        }.flow.map { page -> page.map { it.toMediaItem() } }

    override fun markedTotals(): Flow<CountAndSize> = dao.countAndSize(DecisionStatus.MARKED)

    override suspend fun markedIds(): List<Long> = dao.idsWithStatus(DecisionStatus.MARKED)

    override suspend fun rescue(mediaIds: List<Long>) = chunked(mediaIds) {
        dao.moveStatus(it, DecisionStatus.MARKED, DecisionStatus.KEPT, clock())
    }

    override suspend fun unrescue(mediaIds: List<Long>) = chunked(mediaIds) {
        dao.moveStatus(it, DecisionStatus.KEPT, DecisionStatus.MARKED, clock())
    }

    override suspend fun forget(mediaIds: List<Long>) = chunked(mediaIds) { dao.deleteAll(it) }

    override suspend fun resetKept(): Int = dao.deleteWithStatus(DecisionStatus.KEPT)

    /** SQLite limits how many values one IN (...) may hold, so big lists go in chunks. */
    private suspend fun chunked(ids: List<Long>, block: suspend (List<Long>) -> Unit) {
        ids.chunked(500).forEach { block(it) }
    }
}
