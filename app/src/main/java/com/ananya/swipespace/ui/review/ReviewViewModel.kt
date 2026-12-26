package com.ananya.swipespace.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.ananya.swipespace.data.db.CountAndSize
import com.ananya.swipespace.data.media.MediaItem
import com.ananya.swipespace.data.repo.DecisionRepository
import com.ananya.swipespace.data.repo.MediaRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The Review screen: everything marked for deletion, with a running total.
 * Tapping a file "rescues" it (it becomes kept) and offers Undo.
 */
class ReviewViewModel(
    private val decisions: DecisionRepository,
    private val media: MediaRepository,
) : ViewModel() {

    /** Marked files a page at a time; cachedIn keeps loaded pages across rotation. */
    val items: Flow<PagingData<MediaItem>> = decisions.markedPaged().cachedIn(viewModelScope)

    val totals: StateFlow<CountAndSize> = decisions.markedTotals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CountAndSize.ZERO)

    private val _lastRescued = MutableStateFlow<MediaItem?>(null)

    /** The file just rescued, so the screen can offer "Undo". Null when there's nothing to undo. */
    val lastRescued: StateFlow<MediaItem?> = _lastRescued.asStateFlow()

    init {
        pruneMissing()
    }

    fun rescue(item: MediaItem) {
        viewModelScope.launch {
            decisions.rescue(listOf(item.id))
            _lastRescued.value = item
        }
    }

    fun undoRescue() {
        val item = _lastRescued.value ?: return
        _lastRescued.value = null
        viewModelScope.launch { decisions.unrescue(listOf(item.id)) }
    }

    fun dismissRescue() {
        _lastRescued.value = null
    }

    fun onResume() = pruneMissing()

    /**
     * Forget marked files that no longer exist, e.g. deleted in the Gallery app since they were
     * swiped. Otherwise they'd show as broken thumbnails and inflate the total.
     */
    private fun pruneMissing() {
        viewModelScope.launch {
            try {
                val marked = decisions.markedIds()
                if (marked.isEmpty()) return@launch
                val existing = media.existing(marked)
                val gone = marked.filterNot { it in existing }
                if (gone.isNotEmpty()) decisions.forget(gone)
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                // Access was removed; the permission screen takes over, so there's nothing to do here.
            }
        }
    }

    companion object {
        fun factory(decisions: DecisionRepository, media: MediaRepository): ViewModelProvider.Factory =
            viewModelFactory { initializer { ReviewViewModel(decisions, media) } }
    }
}
