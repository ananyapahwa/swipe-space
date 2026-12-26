package com.ananya.swipespace.ui.deck

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ananya.swipespace.data.db.CountAndSize
import com.ananya.swipespace.data.media.MediaFilter
import com.ananya.swipespace.data.media.PageKey
import com.ananya.swipespace.data.repo.DecisionRepository
import com.ananya.swipespace.data.repo.MediaRepository
import com.ananya.swipespace.data.repo.nextKey
import com.ananya.swipespace.domain.DeckLogic
import com.ananya.swipespace.domain.DeckState
import com.ananya.swipespace.domain.Decision
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class DeckUiState(
    val deck: DeckState = DeckState(),
    val loading: Boolean = true,
    /** True once MediaStore has no more files for this filter. */
    val exhausted: Boolean = false,
    val error: String? = null,
    /** Set right after Undo, so the returning card slides in from the side it left. */
    val enterFrom: Decision? = null,
) {
    val finished: Boolean get() = deck.current == null && exhausted && !loading && error == null
}

/**
 * Runs the swipe deck. It keeps only a small buffer of upcoming cards in memory and loads
 * the next page from MediaStore when the buffer runs low, so 10,000+ files are no problem.
 *
 * Swiping never deletes anything: it only records a decision through [DecisionRepository],
 * which saves it straight away, so closing the app loses nothing.
 */
class DeckViewModel(
    private val media: MediaRepository,
    private val decisions: DecisionRepository,
    private val filter: MediaFilter,
) : ViewModel() {

    private val _state = MutableStateFlow(DeckUiState())
    val state: StateFlow<DeckUiState> = _state.asStateFlow()

    /** Everything marked for deletion so far, across all sessions (for the Review button). */
    val marked: StateFlow<CountAndSize> = decisions.markedTotals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CountAndSize.ZERO)

    private var nextKey: PageKey? = null
    private var loadJob: Job? = null
    private var lastGeneration: Long? = null
    private var resumedOnce = false

    /** Makes saves and un-saves happen in the order the user swiped, even if storage is slow. */
    private val writeLock = Mutex()

    init {
        reload()
    }

    /** Mark the card on screen. Left swipe / Delete button = [Decision.Delete]. */
    fun decide(decision: Decision) {
        val item = _state.value.deck.current ?: return
        _state.update { it.copy(deck = DeckLogic.decide(it.deck, decision), enterFrom = null) }
        persist { decisions.record(item, decision) }
        ensureBuffer()
    }

    /** Bring back the last swiped card and forget its decision. */
    fun undo() {
        val (newDeck, swipe) = DeckLogic.undo(_state.value.deck)
        if (swipe == null) return
        _state.update { it.copy(deck = newDeck, enterFrom = swipe.decision) }
        persist { decisions.remove(swipe.item.id) }
    }

    fun retry() = reload()

    /** Forget every "keep" so those files come back into the deck. */
    fun resetKept() {
        viewModelScope.launch {
            guard {
                writeLock.withLock { decisions.resetKept() }
                // Kept swipes can't be undone any more (they're forgotten), and the deck skips
                // anything in its undo history, so drop them or they'd never reappear.
                _state.update { s ->
                    s.copy(deck = s.deck.copy(history = s.deck.history.filter { it.decision == Decision.Delete }))
                }
                reload()
            }
        }
    }

    /**
     * Called when the app returns to the foreground. If the gallery changed (another app
     * deleted or added files) or access is partial, rebuild the queue from MediaStore.
     * Decisions are already saved, so rebuilding brings the user back to the same place.
     */
    fun onResume(forceReload: Boolean) {
        if (!resumedOnce) {
            resumedOnce = true
            return
        }
        viewModelScope.launch {
            guard { if (forceReload || media.generation() != lastGeneration) reload() }
        }
    }

    /** Start the queue again from the largest undecided file. Undo history is kept. */
    private fun reload() {
        loadJob?.cancel()
        nextKey = null
        _state.update {
            it.copy(deck = it.deck.copy(queue = emptyList()), loading = true, exhausted = false, error = null)
        }
        loadJob = viewModelScope.launch {
            guard {
                lastGeneration = media.generation()
                val history = _state.value.deck.history
                if (history.isNotEmpty()) {
                    val existing = media.existing(history.map { it.item.id })
                    _state.update { it.copy(deck = DeckLogic.removeMissing(it.deck, existing)) }
                }
                fillBuffer()
            }
        }
    }

    private fun ensureBuffer() {
        val s = _state.value
        if (loadJob?.isActive == true || s.exhausted || s.deck.queue.size >= LOW_WATER) return
        loadJob = viewModelScope.launch { guard { fillBuffer() } }
    }

    /** Load pages until there are enough undecided cards or the gallery runs out. */
    private suspend fun fillBuffer() {
        _state.update { it.copy(loading = true) }
        while (_state.value.deck.queue.size < LOW_WATER && !_state.value.exhausted) {
            val page = media.loadPage(filter, nextKey, PAGE_SIZE)
            nextKey = page.nextKey() ?: nextKey
            val decided = decisions.decidedIds()
            _state.update {
                it.copy(deck = DeckLogic.append(it.deck, page, decided), exhausted = page.size < PAGE_SIZE)
            }
        }
        _state.update { it.copy(loading = false) }
    }

    private fun persist(block: suspend () -> Unit) {
        viewModelScope.launch { guard { writeLock.withLock { block() } } }
    }

    private suspend fun guard(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            _state.update { it.copy(loading = false, error = "Photo access was removed.") }
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, error = e.message ?: "Something went wrong.") }
        }
    }

    companion object {
        const val PAGE_SIZE = 50

        /** Load more when fewer than this many cards are waiting. */
        const val LOW_WATER = 10

        fun factory(media: MediaRepository, decisions: DecisionRepository, filter: MediaFilter): ViewModelProvider.Factory =
            viewModelFactory { initializer { DeckViewModel(media, decisions, filter) } }
    }
}
