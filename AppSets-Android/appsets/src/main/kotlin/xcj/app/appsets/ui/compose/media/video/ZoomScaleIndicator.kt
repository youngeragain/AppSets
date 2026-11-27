package xcj.app.appsets.ui.compose.media.video

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private const val ZOOM_INDICATOR_HIDE_DELAY_MS = 900L
private const val ZOOM_MIN_VISIBLE_SCALE = 1.001f

/**
 * Large zoom readout shown in the middle of the video while the user zooms.
 *
 * The scale is passed as a lambda so only this small composable recomposes while a
 * pinch gesture updates it, not the whole player page.
 *
 * The readout stays visible for [ZOOM_INDICATOR_HIDE_DELAY_MS] after the last scale
 * change, so a continuous pinch keeps it on screen and it fades out by itself
 * afterwards. Returning to 1x briefly shows `1.0x`, which confirms the reset.
 */
@Composable
fun ZoomScaleIndicator(
    zoomScale: () -> Float,
    modifier: Modifier = Modifier,
) {
    var visible by remember { mutableStateOf(false) }
    var displayScale by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(Unit) {
        var hideJob: Job? = null
        var lastScale = 1f
        snapshotFlow { zoomScale() }.collect { scale ->
            displayScale = scale
            val wasZoomed = lastScale > ZOOM_MIN_VISIBLE_SCALE
            lastScale = scale
            // Do not show anything before the first actual zoom gesture.
            if (scale <= ZOOM_MIN_VISIBLE_SCALE && !wasZoomed) {
                return@collect
            }
            visible = true
            hideJob?.cancel()
            hideJob = launch {
                delay(ZOOM_INDICATOR_HIDE_DELAY_MS)
                visible = false
            }
        }
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(120)) + scaleIn(
            animationSpec = tween(180),
            initialScale = 0.85f
        ),
        exit = fadeOut(tween(260)) + scaleOut(
            animationSpec = tween(260),
            targetScale = 1.12f
        )
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.46f), CircleShape)
                .padding(horizontal = 22.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = String.format(Locale.US, "%.1fx", displayScale),
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
