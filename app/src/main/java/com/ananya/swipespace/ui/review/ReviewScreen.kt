package com.ananya.swipespace.ui.review

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.ananya.swipespace.appContainer
import com.ananya.swipespace.data.db.CountAndSize
import com.ananya.swipespace.data.media.MediaItem
import com.ananya.swipespace.domain.fileCount
import com.ananya.swipespace.domain.formatBytes
import com.ananya.swipespace.ui.components.MediaThumb
import com.ananya.swipespace.ui.deck.spokenDescription

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(onBack: () -> Unit) {
    val container = LocalContext.current.appContainer
    val vm: ReviewViewModel = viewModel(
        factory = ReviewViewModel.factory(container.decisionRepository, container.mediaRepository),
    )
    val items = vm.items.collectAsLazyPagingItems()
    val totals by vm.totals.collectAsStateWithLifecycle()
    val lastRescued by vm.lastRescued.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    val firstResume = remember { booleanArrayOf(true) }
    LifecycleResumeEffect(Unit) {
        if (!firstResume[0]) vm.onResume()
        firstResume[0] = false
        onPauseOrDispose { }
    }

    // After a rescue, offer Undo for a few seconds.
    LaunchedEffect(lastRescued) {
        val item = lastRescued ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = "Kept ${item.displayName}",
            actionLabel = "Undo",
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) vm.undoRescue() else vm.dismissRescue()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Review")
                        Text(
                            "${fileCount(totals.count)} · ${formatBytes(totals.bytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { if (totals.count > 0) ConfirmBar(totals) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val initialLoad = items.loadState.refresh is LoadState.Loading
            when {
                items.itemCount == 0 && initialLoad -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                items.itemCount == 0 -> Text(
                    "Nothing is marked for deletion.\nSwipe left on files you don't need, then come back here.",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 110.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            "Tap anything you want to keep. The rest moves to the trash when you confirm.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    items(count = items.itemCount, key = items.itemKey { it.id }) { index ->
                        items[index]?.let { item -> ReviewCell(item, onRescue = { vm.rescue(item) }) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewCell(item: MediaItem, onRescue: () -> Unit) {
    Box(
        Modifier
            .aspectRatio(1f)
            .clickable(onClickLabel = "Keep this file", onClick = onRescue)
            .semantics { contentDescription = item.spokenDescription() },
    ) {
        MediaThumb(item, Modifier.fillMaxSize())
        Text(
            formatBytes(item.sizeBytes),
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 2.dp),
        )
    }
}

/** The summary and confirm button. Moving to the trash is wired up in step (e). */
@Composable
private fun ConfirmBar(totals: CountAndSize) {
    Surface(tonalElevation = 3.dp) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                Text("Move ${fileCount(totals.count)} to trash (${formatBytes(totals.bytes)})")
            }
            Text(
                "Moving to the trash comes in the next build step.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }
    }
}
