package xcj.app.appsets.ui.compose.media.music

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.media3.common.MediaMetadata
import xcj.app.appsets.ui.compose.custom_component.AnyImage

/**
 * Shows embedded album artwork when available and lets the caller provide a
 * neutral fallback for files without artwork.
 */
@Composable
fun AudioArtwork(
    metadata: MediaMetadata?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fallback: @Composable BoxScope.() -> Unit,
) {
    val artworkBitmap = remember(metadata?.artworkData) {
        metadata?.artworkData?.let { data ->
            runCatching {
                BitmapFactory.decodeByteArray(data, 0, data.size)
            }.getOrNull()
        }
    }
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        when {
            artworkBitmap != null -> Image(
                bitmap = artworkBitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale
            )

            metadata?.artworkUri != null -> AnyImage(
                modifier = Modifier.fillMaxSize(),
                model = metadata.artworkUri,
                contentScale = contentScale
            )

            else -> fallback()
        }
    }
}
