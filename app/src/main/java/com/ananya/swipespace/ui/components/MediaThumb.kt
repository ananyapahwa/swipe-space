package com.ananya.swipespace.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.ananya.swipespace.data.media.MediaItem
import com.ananya.swipespace.data.media.MediaType
import com.ananya.swipespace.data.media.contentUri
import com.ananya.swipespace.domain.formatDuration

/**
 * A thumbnail for a photo or video (Coil shows a frame from videos). Coil sizes the decoded
 * image to fit the layout, so a 50 MB photo doesn't fill memory with full-resolution pixels.
 */
@Composable
fun MediaThumb(item: MediaItem, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(item.contentUri).build(),
            contentDescription = item.displayName,
            contentScale = contentScale,
            modifier = Modifier.matchParentSize(),
        )
        if (item.type == MediaType.Video) {
            Text(
                text = "▶ " + formatDuration(item.durationMs),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}
