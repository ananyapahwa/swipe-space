package com.ananya.swipespace.testutil

import androidx.paging.PagingData
import com.ananya.swipespace.data.db.CountAndSize
import com.ananya.swipespace.data.db.DecisionStatus
import com.ananya.swipespace.data.media.MediaItem
import com.ananya.swipespace.data.repo.DecisionRepository
import com.ananya.swipespace.domain.Decision
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory stand-in for the Room repository, following the same status rules. */
class FakeDecisionRepository : DecisionRepository {
    private val rows = MutableStateFlow<Map<Long, Pair<MediaItem, DecisionStatus>>>(emptyMap())

    fun statusOf(id: Long): DecisionStatus? = rows.value[id]?.second

    private fun move(ids: List<Long>, from: DecisionStatus, to: DecisionStatus) {
        rows.value = rows.value.mapValues { (id, row) -> if (id in ids && row.second == from) row.first to to else row }
    }

    override suspend fun record(item: MediaItem, decision: Decision) {
        val status = if (decision == Decision.Delete) DecisionStatus.MARKED else DecisionStatus.KEPT
        rows.value = rows.value + (item.id to (item to status))
    }

    override suspend fun remove(mediaId: Long) {
        rows.value = rows.value - mediaId
    }

    override suspend fun decidedIds(): Set<Long> = rows.value.keys

    override fun markedPaged(): Flow<PagingData<MediaItem>> = rows.map { map ->
        PagingData.from(map.values.filter { it.second == DecisionStatus.MARKED }.map { it.first })
    }

    override fun markedTotals(): Flow<CountAndSize> = rows.map { map ->
        val marked = map.values.filter { it.second == DecisionStatus.MARKED }
        CountAndSize(marked.size, marked.sumOf { it.first.sizeBytes })
    }

    override suspend fun markedIds() = rows.value.filterValues { it.second == DecisionStatus.MARKED }.keys.toList()
    override suspend fun rescue(mediaIds: List<Long>) = move(mediaIds, DecisionStatus.MARKED, DecisionStatus.KEPT)
    override suspend fun unrescue(mediaIds: List<Long>) = move(mediaIds, DecisionStatus.KEPT, DecisionStatus.MARKED)

    override suspend fun forget(mediaIds: List<Long>) {
        rows.value = rows.value - mediaIds.toSet()
    }

    override suspend fun resetKept(): Int {
        val kept = rows.value.filterValues { it.second == DecisionStatus.KEPT }.keys
        rows.value = rows.value - kept
        return kept.size
    }
}
