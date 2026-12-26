package com.ananya.swipespace.ui.deck

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.ananya.swipespace.data.media.MediaItem
import com.ananya.swipespace.data.media.MediaType
import com.ananya.swipespace.data.media.contentUri
import com.ananya.swipespace.domain.formatBytes
import com.ananya.swipespace.domain.formatDuration
import com.ananya.swipespace.ui.components.VideoPlayer
import com.ananya.swipespace.ui.components.formatDate

/** What's drawn on a card: the preview, then size, date and folder underneath. */
@Composable
fun MediaCard(item: MediaItem, modifier: Modifier = Modifier, interactive: Boolean = true) {
    // Remembered per card (item.id), so playback state doesn't leak to the next card.
    var playing by rememberSaveable(item.id) { mutableStateOf(false) }

    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.Black),
            ) {
                if (item.type == MediaType.Video && playing && interactive) {
                    VideoPlayer(item.contentUri, Modifier.fillMaxSize())
                } else {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current).data(item.contentUri).crossfade(true).build(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (item.type == MediaType.Video) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .clickable(enabled = interactive, onClickLabel = "Play video") { playing = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier
                                    .size(72.dp)
                                    .background(Color.Black.copy(alpha = 0.5f), CircleShape),
                            )
                        }
                    }
                }
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Text(formatBytes(item.sizeBytes), style = MaterialTheme.typography.headlineMedium)
                val kind = if (item.type == MediaType.Video) "Video · ${formatDuration(item.durationMs)}" else "Photo"
                Text(
                    "$kind · ${formatDate(item.dateMillis)} · ${item.folder}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    item.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** What a screen reader says for a card. */
fun MediaItem.spokenDescription(): String {
    val kind = if (type == MediaType.Video) "Video, ${formatDuration(durationMs)}" else "Photo"
    return "$kind, ${formatBytes(sizeBytes)}, ${formatDate(dateMillis)}, in $folder"
}
