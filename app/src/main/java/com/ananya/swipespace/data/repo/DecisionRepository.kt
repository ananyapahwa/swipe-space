package com.ananya.swipespace.data.repo

import com.ananya.swipespace.data.media.MediaItem
import com.ananya.swipespace.domain.Decision
import java.util.concurrent.ConcurrentHashMap

/**
 * Where swipe decisions are stored. The deck only talks to this interface, so changing the
 * storage (memory now, a Room database in step d) doesn't change the deck at all.
 */
interface DecisionRepository {
    suspend fun record(item: MediaItem, decision: Decision)
    suspend fun remove(mediaId: Long)

    /** IDs of every file the user has already decided on; the deck skips these. */
    suspend fun decidedIds(): Set<Long>
}

/**
 * Step (c) stand-in: keeps decisions only while the app is running.
 * Step (d) replaces it with a Room-backed version that survives closing the app.
 */
class InMemoryDecisionRepository : DecisionRepository {
    private val decisions = ConcurrentHashMap<Long, Decision>()

    override suspend fun record(item: MediaItem, decision: Decision) {
        decisions[item.id] = decision
    }

    override suspend fun remove(mediaId: Long) {
        decisions.remove(mediaId)
    }

    override suspend fun decidedIds(): Set<Long> = decisions.keys.toSet()
}
