package xcj.app.appsets.ui.compose.custom_component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import xcj.app.compose_share.modifier.hazeEffectIfAvailable

/**
 * Shared liquid-glass surface for small anchored popups.
 *
 * The low-opacity base lets the Haze glass/blur effect read the content behind
 * the popup, while the thin neutral rim keeps the card outline visible.
 */
@Composable
fun Modifier.glassPopupSurface(
    shape: Shape,
    hazeState: HazeState?,
): Modifier {
    val colorScheme = MaterialTheme.colorScheme
    return this
        .clip(shape)
        .background(colorScheme.surface.copy(alpha = 0.58f), shape)
        .hazeEffectIfAvailable(hazeState, shape)
        .background(colorScheme.surface.copy(alpha = 0.10f), shape)
        .border(
            width = 1.dp,
            color = colorScheme.outline.copy(alpha = 0.22f),
            shape = shape
        )
}
