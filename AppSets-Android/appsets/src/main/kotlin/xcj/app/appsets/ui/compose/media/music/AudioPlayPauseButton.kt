package xcj.app.appsets.ui.compose.media.music

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A quiet, accent-free play/pause control. The icon is drawn directly instead
 * of stacking a circular icon inside a circular button.
 */
@Composable
fun AudioPlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    containerColor: Color = MaterialTheme.colorScheme.onSurface,
    contentColor: Color = MaterialTheme.colorScheme.surface,
) {
    val description = stringResource(
        if (isPlaying) {
            xcj.app.appsets.R.string.pause
        } else {
            xcj.app.appsets.R.string.play
        }
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.44f)) {
            val width = this.size.width
            val height = this.size.height
            if (isPlaying) {
                val barWidth = width * 0.24f
                val barHeight = height * 0.74f
                val gap = width * 0.20f
                val top = (height - barHeight) / 2f
                drawRoundRect(
                    color = contentColor,
                    topLeft = Offset(width / 2f - gap / 2f - barWidth, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
                drawRoundRect(
                    color = contentColor,
                    topLeft = Offset(width / 2f + gap / 2f, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            } else {
                val triangle = Path().apply {
                    moveTo(width * 0.30f, height * 0.15f)
                    lineTo(width * 0.82f, height * 0.50f)
                    lineTo(width * 0.30f, height * 0.85f)
                    close()
                }
                drawPath(triangle, contentColor)
            }
        }
    }
}
