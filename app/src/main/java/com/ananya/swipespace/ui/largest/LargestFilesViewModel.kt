package com.ananya.swipespace.ui.largest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ananya.swipespace.data.media.MediaFilter
import com.ananya.swipespace.data.media.MediaItem
import com.ananya.swipespace.data.media.MediaSummary
import com.ananya.swipespace.data.media.PageKey
import com.ananya.swipespace.data.repo.MediaRepository
import com.ananya.swipespace.data.repo.nextKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LargestFilesUiState(
    val items: List<MediaItem> = emptyList(),
    val summary: MediaSummary? = null,
    val loading: Boolean = false,
    val endReached: Boolean = false,
    val error: String? = null,
)

/**
 * Step (b) test screen: loads the largest files one page at a time as the user scrolls.
 * Step (c)'s swipe deck uses the same paging approach.
 */
class LargestFilesViewModel(
    private val repo: MediaRepository,
    private val filter: MediaFilter,
) : ViewModel() {

    private val _state = MutableStateFlow(LargestFilesUiState())
    val state: StateFlow<LargestFilesUiState> = _state.asStateFlow()

    private var nextKey: PageKey? = null
    private var lastGeneration: Long? = null
    private var summaryJob: Job? = null
    private var pageJob: Job? = null
    private var resumedOnce = false

    init {
        refresh()
    }

    /** Start again from the largest file. */
    fun refresh() {
        summaryJob?.cancel()
        pageJob?.cancel()
        nextKey = null
        _state.value = LargestFilesUiState()
        summaryJob = viewModelScope.launch {
            runCatchingUi {
                lastGeneration = repo.generation()
                _state.update { it.copy(summary = repo.summary(filter)) }
            }
        }
        loadMore()
    }

    /** Fetch the next page, unless one is already loading or there's nothing left. */
    fun loadMore() {
        if (pageJob?.isActive == true || _state.value.endReached) return
        _state.update { it.copy(loading = true, error = null) }
        pageJob = viewModelScope.launch {
            runCatchingUi {
                val page = repo.loadPage(filter, nextKey, PAGE_SIZE)
                nextKey = page.nextKey() ?: nextKey
                _state.update {
                    it.copy(items = it.items + page, loading = false, endReached = page.size < PAGE_SIZE)
                }
            }
        }
    }

    /**
     * Called when the app returns to the foreground. Reloads only if something changed,
     * e.g. another app deleted a photo, or the user shared more photos.
     */
    fun onResume(forceReload: Boolean) {
        // The first resume happens right after the screen opens, when init has already loaded.
        if (!resumedOnce) {
            resumedOnce = true
            return
        }
        viewModelScope.launch {
            runCatchingUi {
                if (forceReload || repo.generation() != lastGeneration) refresh()
            }
        }
    }

    private suspend fun runCatchingUi(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            // Permission was revoked while the app was open; the permission gate will take over.
            _state.update { it.copy(loading = false, error = "Photo access was removed.") }
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, error = e.message ?: "Couldn't read your gallery.") }
        }
    }

    companion object {
        const val PAGE_SIZE = 50

        fun factory(repo: MediaRepository, filter: MediaFilter): ViewModelProvider.Factory = viewModelFactory {
            initializer { LargestFilesViewModel(repo, filter) }
        }
    }
}
