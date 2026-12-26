package com.ananya.swipespace.ui.largest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ananya.swipespace.appContainer
import com.ananya.swipespace.data.media.MediaFilter
import com.ananya.swipespace.data.media.MediaItem
import com.ananya.swipespace.domain.formatBytes
import com.ananya.swipespace.permissions.MediaAccess
import com.ananya.swipespace.ui.components.MediaThumb
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Temporary step (b) screen: the largest files as a list, to check loading and sorting. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LargestFilesScreen(filter: MediaFilter, access: MediaAccess, onBack: () -> Unit) {
    val repo = LocalContext.current.appContainer.mediaRepository
    val vm: LargestFilesViewModel = viewModel(key = filter.name, factory = LargestFilesViewModel.factory(repo, filter))
    val state by vm.state.collectAsStateWithLifecycle()

    // Partial access: the user may have shared more photos in the system picker, which doesn't
    // change the MediaStore generation number, so always reload in that case.
    LifecycleResumeEffect(access) {
        vm.onResume(forceReload = access == MediaAccess.Partial)
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Largest: ${filter.label}") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.error != null && state.items.isEmpty() -> Message(state.error!!, action = "Retry", onAction = vm::refresh)
                state.items.isEmpty() && state.endReached -> Message(
                    "No ${filter.label.lowercase()} found on this phone.",
                    action = "Check again",
                    onAction = vm::refresh,
                )
                state.items.isEmpty() -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                else -> MediaList(state, onNeedMore = vm::loadMore)
            }
        }
    }
}

@Composable
private fun MediaList(state: LargestFilesUiState, onNeedMore: () -> Unit) {
    val listState = rememberLazyListState()

    // Ask for the next page when the user is within 10 rows of the end.
    val nearEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 10
        }
    }
    LaunchedEffect(nearEnd, state.items.size) { if (nearEnd) onNeedMore() }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        state.summary?.let { s ->
            item(key = "summary") {
                Text(
                    "${s.count} items · ${formatBytes(s.totalBytes)} · loaded ${state.items.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        itemsIndexed(state.items, key = { _, item -> item.id }) { index, item -> MediaRow(index + 1, item) }
        if (state.loading) {
            item(key = "loading") {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
        }
    }
}

private val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

@Composable
private fun MediaRow(rank: Int, item: MediaItem) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("$rank", style = MaterialTheme.typography.labelMedium, modifier = Modifier.size(width = 32.dp, height = 20.dp))
        MediaThumb(item, Modifier.size(72.dp))
        Column(Modifier.weight(1f)) {
            Text(formatBytes(item.sizeBytes), style = MaterialTheme.typography.titleMedium)
            Text(
                "${dateFormat.format(Instant.ofEpochMilli(item.dateMillis).atZone(ZoneId.systemDefault()))} · ${item.folder}",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(item.displayName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Message(text: String, action: String, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = onAction) { Text(action) }
    }
}
