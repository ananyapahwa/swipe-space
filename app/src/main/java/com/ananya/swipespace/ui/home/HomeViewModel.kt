package com.ananya.swipespace.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ananya.swipespace.data.db.CountAndSize
import com.ananya.swipespace.data.repo.DecisionRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** Home screen data. Step (f) adds storage used, trash size and total freed. */
class HomeViewModel(decisions: DecisionRepository) : ViewModel() {
    val marked: StateFlow<CountAndSize> = decisions.markedTotals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CountAndSize.ZERO)

    companion object {
        fun factory(decisions: DecisionRepository): ViewModelProvider.Factory =
            viewModelFactory { initializer { HomeViewModel(decisions) } }
    }
}
