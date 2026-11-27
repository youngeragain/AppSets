package xcj.app.compose_share.components

import androidx.compose.material3.SliderState
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/**
 * Keeps a [SliderState] in sync with a value owned by the caller.
 *
 * The SliderState API expects the caller to update [SliderState.value] itself.
 * This helper covers sliders whose displayed value can also change from outside
 * (settings, playback progress, etc.).
 */
@Composable
fun rememberSyncedSliderState(
    value: Float,
    steps: Int = 0,
    trackRange: ClosedFloatingPointRange<Float> = 0f..1f,
): SliderState {
    val state = rememberSliderState(
        value = value,
        steps = steps,
        trackRange = trackRange
    )
    LaunchedEffect(value) {
        state.value = value
    }
    return state
}
