@file:OptIn(ExperimentalFoundationApi::class)

package xcj.app.appsets.ui.compose.custom_component

import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

sealed interface DragValue {
    object Start : DragValue

    object Center : DragValue
    object End : DragValue
}

@Composable
fun SwipeContainer(
    squareSize: Dp = 48.dp,
    knobColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    onDragValueChanged: (DragValue) -> Unit,
    dragContent: @Composable () -> Unit,
) {
    val width = squareSize * 2
    val state: AnchoredDraggableState<DragValue> =
        rememberSwipeContainerState(squareSize)
    val flingBehavior = AnchoredDraggableDefaults.flingBehavior(
        state = state,
        positionalThreshold = { it },
        animationSpec = tween(450)
    )
    LaunchedEffect(state) {
        snapshotFlow { state.settledValue }.collect { dragValue ->
            onDragValueChanged(dragValue)
        }
    }
    Box(
        modifier = Modifier
            .width(width)
            .anchoredDraggable(
                state = state,
                orientation = Orientation.Horizontal,
                flingBehavior = flingBehavior
            )
            .clip(CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
    ) {
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = state
                            .requireOffset()
                            .roundToInt(), y = 0
                    )
                }
                .size(squareSize)
                .background(knobColor, CircleShape)
        ) {
            dragContent()
        }
    }
}

@Composable
fun rememberSwipeContainerState(
    squareSize: Dp,
): AnchoredDraggableState<DragValue> {
    val density = LocalDensity.current
    val anchors = with(density) {
        DraggableAnchors {
            DragValue.Start at 0f
            DragValue.End at squareSize.toPx()
        }
    }
    val state = remember {
        AnchoredDraggableState<DragValue>(DragValue.Start)
    }

    SideEffect {
        state.updateAnchors(anchors)
    }

    return state
}