package com.ananya.swipespace.domain

import com.ananya.swipespace.data.media.MediaItem

/** What the user chose for a file. Left swipe = [Delete] (only marks it), right swipe = [Keep]. */
enum class Decision { Keep, Delete }

/** One swipe, remembered so it can be undone. */
data class Swipe(val item: MediaItem, val decision: Decision)

/** Running totals for the current swiping session. */
data class Totals(val markedCount: Int = 0, val markedBytes: Long = 0, val keptCount: Int = 0) {
    operator fun plus(s: Swipe) = when (s.decision) {
        Decision.Delete -> copy(markedCount = markedCount + 1, markedBytes = markedBytes + s.item.sizeBytes)
        Decision.Keep -> copy(keptCount = keptCount + 1)
    }

    operator fun minus(s: Swipe) = when (s.decision) {
        Decision.Delete -> copy(markedCount = markedCount - 1, markedBytes = markedBytes - s.item.sizeBytes)
        Decision.Keep -> copy(keptCount = keptCount - 1)
    }
}

/**
 * Everything the deck needs to know at one moment. Immutable: each action returns a new copy,
 * which makes undo simple and keeps the UI in sync.
 *
 * @property queue upcoming cards; the first one is on screen.
 * @property history past swipes, newest last, for Undo (at most [DeckLogic.MAX_UNDO]).
 */
data class DeckState(
    val queue: List<MediaItem> = emptyList(),
    val history: List<Swipe> = emptyList(),
    val totals: Totals = Totals(),
) {
    val current: MediaItem? get() = queue.firstOrNull()
    val next: MediaItem? get() = queue.getOrNull(1)
    val canUndo: Boolean get() = history.isNotEmpty()
}

/** The deck's rules. Pure functions with no Android code, covered by DeckLogicTest. */
object DeckLogic {
    /** How many swipes Undo can go back. */
    const val MAX_UNDO = 100

    /** Apply [decision] to the card on screen. Does nothing if the deck is empty. */
    fun decide(state: DeckState, decision: Decision): DeckState {
        val item = state.current ?: return state
        val swipe = Swipe(item, decision)
        return state.copy(
            queue = state.queue.drop(1),
            history = (state.history + swipe).takeLast(MAX_UNDO),
            totals = state.totals + swipe,
        )
    }

    /** Put the last swiped card back on top. Returns the undone swipe, or null if there was none. */
    fun undo(state: DeckState): Pair<DeckState, Swipe?> {
        val last = state.history.lastOrNull() ?: return state to null
        return state.copy(
            queue = listOf(last.item) + state.queue,
            history = state.history.dropLast(1),
            totals = state.totals - last,
        ) to last
    }

    /**
     * Add a freshly loaded page to the end of the queue, skipping files that were already
     * decided (in this session or an earlier one) and files already in the queue.
     */
    fun append(state: DeckState, page: List<MediaItem>, alreadyDecided: Set<Long>): DeckState {
        val seen = HashSet<Long>(state.queue.size + state.history.size)
        state.queue.mapTo(seen) { it.id }
        state.history.mapTo(seen) { it.item.id }
        val fresh = page.filter { it.id !in alreadyDecided && seen.add(it.id) }
        return if (fresh.isEmpty()) state else state.copy(queue = state.queue + fresh)
    }

    /** Drop cards whose files no longer exist (e.g. deleted by another app). */
    fun removeMissing(state: DeckState, existingIds: Set<Long>): DeckState {
        val (keptHistory, goneHistory) = state.history.partition { it.item.id in existingIds }
        return state.copy(
            queue = state.queue.filter { it.id in existingIds },
            history = keptHistory,
            totals = goneHistory.fold(state.totals) { t, s -> t - s },
        )
    }
}
