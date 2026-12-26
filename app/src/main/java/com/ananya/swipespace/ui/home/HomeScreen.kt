package com.ananya.swipespace.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.unit.dp
import com.ananya.swipespace.R
import com.ananya.swipespace.appContainer
import com.ananya.swipespace.domain.formatBytes
import com.ananya.swipespace.data.media.MediaFilter
import com.ananya.swipespace.permissions.MediaAccess
import com.ananya.swipespace.ui.components.PartialAccessBanner

/**
 * Filters and the Start button. Step (f) adds the storage stats.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    access: MediaAccess,
    onRequestMoreAccess: () -> Unit,
    onStart: (MediaFilter) -> Unit,
    onReview: () -> Unit,
) {
    val decisions = LocalContext.current.appContainer.decisionRepository
    val vm: HomeViewModel = viewModel(factory = HomeViewModel.factory(decisions))
    val marked by vm.marked.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(MediaFilter.All) }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (access == MediaAccess.Partial) {
                PartialAccessBanner(onChooseMore = onRequestMoreAccess)
            }
            Text("Show", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MediaFilter.entries.forEach { f ->
                    FilterChip(selected = f == filter, onClick = { filter = f }, label = { Text(f.label) })
                }
            }
            Button(onClick = { onStart(filter) }, modifier = Modifier.fillMaxWidth()) {
                Text("Start swiping")
            }
            if (marked.count > 0) {
                OutlinedButton(onClick = onReview, modifier = Modifier.fillMaxWidth()) {
                    Text("Review ${marked.count} marked (${formatBytes(marked.bytes)})")
                }
            }
        }
    }
}
