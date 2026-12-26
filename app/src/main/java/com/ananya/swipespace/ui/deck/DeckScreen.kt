package com.ananya.swipespace.ui.deck

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ananya.swipespace.appContainer
import com.ananya.swipespace.data.db.CountAndSize
import com.ananya.swipespace.data.media.MediaFilter
import com.ananya.swipespace.domain.Decision
import com.ananya.swipespace.domain.Totals
import com.ananya.swipespace.domain.fileCount
import com.ananya.swipespace.domain.formatBytes
import com.ananya.swipespace.permissions.MediaAccess
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeckScreen(filter: MediaFilter, access: MediaAccess, onBack: () -> Unit, onReview: () -> Unit) {
    val container = LocalContext.current.appContainer
    val vm: DeckViewModel = viewModel(
        key = "deck-${filter.name}",
        factory = DeckViewModel.factory(container.mediaRepository, container.decisionRepository, filter),
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val marked by vm.marked.collectAsStateWithLifecycle()

    LifecycleResumeEffect(access) {
        vm.onResume(forceReload = access == MediaAccess.Partial)
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (filter == MediaFilter.All) "Swipe" else "Swipe · ${filter.label}")
                        TotalsLine(state.deck.totals)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    TextButton(onClick = onReview) { Text("Review (${marked.count})") }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val current = state.deck.current
            when {
                state.error != null -> Message(state.error!!, "Try again", vm::retry)
                current != null -> Deck(state, onDecide = vm::decide, onUndo = vm::undo)
                state.finished -> Finished(state, filter, marked, onUndo = vm::undo, onBack = onBack, onReview = onReview, onResetKept = vm::resetKept)
                else -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
private fun TotalsLine(totals: Totals) {
    Text(
        "${totals.markedCount} marked · ${formatBytes(totals.markedBytes)} · ${totals.keptCount} kept",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Deck(state: DeckUiState, onDecide: (Decision) -> Unit, onUndo: () -> Unit) {
    val current = state.deck.current ?: return
    val scope = rememberCoroutineScope()

    BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)) {
        // The card is as wide as this area; its state needs that width to know how far "away" is.
        val widthPx = constraints.maxWidth.toFloat()
        val cardState = rememberSwipeCardState(current.id, widthPx, state.enterFrom)

        // Buttons and screen-reader actions animate the card off exactly like a swipe would.
        fun decideWithAnimation(decision: Decision) {
            if (!cardState.isIdle) return
            scope.launch { if (cardState.flyOut(decision)) onDecide(decision) }
        }

        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Swipe left to mark for deletion, right to keep. Nothing is deleted until you review.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Box(Modifier.weight(1f).fillMaxWidth()) {
                // The next card waits underneath, slightly smaller, so the deck feels like a stack.
                state.deck.next?.let { next ->
                    MediaCard(
                        next,
                        interactive = false,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { scaleX = 0.94f; scaleY = 0.94f; alpha = 0.7f },
                    )
                }
                SwipeCard(
                    state = cardState,
                    onSwiped = onDecide,
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics {
                            contentDescription = current.spokenDescription()
                            customActions = listOf(
                                CustomAccessibilityAction("Mark for deletion") { decideWithAnimation(Decision.Delete); true },
                                CustomAccessibilityAction("Keep") { decideWithAnimation(Decision.Keep); true },
                            )
                        },
                ) {
                    MediaCard(current, Modifier.fillMaxSize())
                }
            }

            DeckButtons(
                canUndo = state.deck.canUndo,
                onDelete = { decideWithAnimation(Decision.Delete) },
                onUndo = { if (!cardState.flying) onUndo() },
                onKeep = { decideWithAnimation(Decision.Keep) },
            )
        }
    }
}

/** Delete, Undo and Keep: the same actions as swiping, for anyone who prefers buttons. */
@Composable
private fun DeckButtons(canUndo: Boolean, onDelete: () -> Unit, onUndo: () -> Unit, onKeep: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(
            onClick = onDelete,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
            modifier = Modifier.weight(1f).height(56.dp),
        ) {
            Icon(Icons.Filled.Delete, contentDescription = null)
            Text("  Delete")
        }
        OutlinedButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.height(56.dp)) {
            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
        }
        Button(onClick = onKeep, modifier = Modifier.weight(1f).height(56.dp)) {
            Icon(Icons.Filled.Check, contentDescription = null)
            Text("  Keep")
        }
    }
}

/** No cards left: either the user went through everything, or there was nothing to show. */
@Composable
private fun Finished(
    state: DeckUiState,
    filter: MediaFilter,
    marked: CountAndSize,
    onUndo: () -> Unit,
    onBack: () -> Unit,
    onReview: () -> Unit,
    onResetKept: () -> Unit,
) {
    val totals = state.deck.totals
    val swipedThisSession = totals.markedCount + totals.keptCount > 0
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (swipedThisSession) {
            Text("All done!", style = MaterialTheme.typography.headlineMedium)
            Text(
                "You marked ${fileCount(totals.markedCount)} (${formatBytes(totals.markedBytes)}) for deletion " +
                    "and kept ${totals.keptCount}.",
                textAlign = TextAlign.Center,
            )
        } else {
            Text("Nothing to review", style = MaterialTheme.typography.headlineMedium)
            Text(
                "No ${if (filter == MediaFilter.All) "photos or videos" else filter.label.lowercase()} were found, " +
                    "or you've already decided on all of them.",
                textAlign = TextAlign.Center,
            )
        }
        if (marked.count > 0) {
            Button(onClick = onReview) { Text("Review ${marked.count} marked (${formatBytes(marked.bytes)})") }
            OutlinedButton(onClick = onBack) { Text("Back to home") }
        } else {
            Button(onClick = onBack) { Text("Back to home") }
        }
        if (state.deck.canUndo) TextButton(onClick = onUndo) { Text("Undo last swipe") }
        TextButton(onClick = onResetKept) { Text("Show kept files again") }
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
