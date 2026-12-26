package com.ananya.swipespace.ui.deck

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ananya.swipespace.domain.Decision
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Left = delete, right = keep. */
private fun Decision.direction() = if (this == Decision.Delete) -1f else 1f

/**
 * Where one card is on screen. Created per card, so every new card starts centred
 * (or, after Undo, just off-screen on the side it left from, then slides back in).
 *
 * Dragging writes the position directly (no background work), and animations run through a
 * [MutatorMutex] so a new drag cleanly stops a spring-back that is still running.
 */
@Stable
class SwipeCardState(val widthPx: Float, enterFrom: Decision?) {
    var offsetX by mutableFloatStateOf(enterFrom?.let { it.direction() * widthPx * 1.2f } ?: 0f)
        private set

    /** True once this card has been decided; it can only be decided once. */
    var flying by mutableStateOf(false)
        private set

    private val mutex = MutatorMutex()

    /** Distance past which letting go counts as a swipe (30% of the card width). */
    val threshold get() = widthPx * 0.3f

    val isIdle: Boolean get() = !flying && abs(offsetX) < 1f

    fun dragBy(dx: Float) {
        if (!flying) offsetX += dx
    }

    /** Stop a running spring-back so the finger takes over. */
    suspend fun stopAnimation() {
        if (!flying) mutex.mutate { }
    }

    /** Animate the card off screen. Returns false if it was already decided. */
    suspend fun flyOut(decision: Decision): Boolean {
        if (flying) return false
        flying = true
        mutex.mutate(MutatePriority.PreventUserInput) {
            animate(offsetX, decision.direction() * widthPx * 1.5f, animationSpec = tween(durationMillis = 180)) { v, _ ->
                offsetX = v
            }
        }
        return true
    }

    suspend fun settle() {
        mutex.mutate {
            animate(offsetX, 0f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)) { v, _ ->
                offsetX = v
            }
        }
    }
}

@Composable
fun rememberSwipeCardState(key: Any, widthPx: Float, enterFrom: Decision?): SwipeCardState {
    val state = remember(key) { SwipeCardState(widthPx, enterFrom) }
    LaunchedEffect(state) { if (state.offsetX != 0f) state.settle() }
    return state
}

/**
 * A card you can drag left or right. Let go past the threshold, or flick fast in the direction
 * you dragged, and it flies off and calls [onSwiped] (exactly once). Otherwise it springs back.
 * "DELETE" / "KEEP" labels fade in as you drag.
 */
@Composable
fun SwipeCard(
    state: SwipeCardState,
    onSwiped: (Decision) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val flingVelocity = with(LocalDensity.current) { 1000.dp.toPx() } // px per second

    Box(
        modifier
            // Gestures are read before the card is moved (graphicsLayer below), so finger
            // positions are measured against the screen, not against the moving card.
            .pointerInput(state) {
                val tracker = VelocityTracker()
                detectHorizontalDragGestures(
                    onDragStart = {
                        tracker.resetTracking()
                        scope.launch { state.stopAnimation() }
                    },
                    onHorizontalDrag = { change, dx ->
                        if (state.flying) return@detectHorizontalDragGestures
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        state.dragBy(dx)
                    },
                    onDragEnd = {
                        if (state.flying) return@detectHorizontalDragGestures
                        val velocity = tracker.calculateVelocity().x
                        val offset = state.offsetX
                        // A flick only counts if it goes the same way the card was dragged.
                        val decision = when {
                            offset < -state.threshold || (velocity < -flingVelocity && offset < 0) -> Decision.Delete
                            offset > state.threshold || (velocity > flingVelocity && offset > 0) -> Decision.Keep
                            else -> null
                        }
                        scope.launch {
                            if (decision == null) {
                                state.settle()
                            } else if (state.flyOut(decision)) {
                                haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                onSwiped(decision)
                            }
                        }
                    },
                    onDragCancel = { scope.launch { state.settle() } },
                )
            }
            .graphicsLayer {
                translationX = state.offsetX
                rotationZ = state.offsetX / state.widthPx * 12f
            },
    ) {
        content()
        val progress = (state.offsetX / state.threshold).coerceIn(-1f, 1f)
        SwipeLabel("KEEP", MaterialTheme.colorScheme.primary, Alignment.TopStart, alpha = progress.coerceAtLeast(0f))
        SwipeLabel("DELETE", MaterialTheme.colorScheme.error, Alignment.TopEnd, alpha = (-progress).coerceAtLeast(0f))
    }
}

@Composable
private fun BoxScope.SwipeLabel(text: String, color: Color, alignment: Alignment, alpha: Float) {
    if (alpha <= 0f) return
    Text(
        text,
        color = color,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Black,
        modifier = Modifier
            .align(alignment)
            .padding(24.dp)
            .alpha(alpha)
            .graphicsLayer { rotationZ = if (alignment == Alignment.TopStart) -15f else 15f }
            .border(3.dp, color, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
}
