package xcj.app.compose_share.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import xcj.app.compose_share.modifier.hazeEffectIfAvailable

private const val TAG = "BackActionTopBar"

data class BackActionTopBarInfo(
    val barIsShowing: MutableState<Boolean> = mutableStateOf(false),
    val barSize: MutableState<IntSize> = mutableStateOf(IntSize.Zero)
)


val LocalBackActionTopBarInfo = staticCompositionLocalOf { BackActionTopBarInfo() }

sealed interface BackActionModel {
    class Text() : BackActionModel
    class CustomContent() : BackActionModel
}


@Preview(showBackground = true)
@Composable
fun BackActionTopBarPreview() {
    BackActionTopBar(
        onBackClick = {

        },
        backButtonText = "Back",
        endButtonText = "OK"
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackActionTopBar(
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit,
    backIcon: Int? = null,
    backButtonText: String? = null,
    endButtonText: String? = null,
    onEndButtonClick: (() -> Unit)? = null,
    customEndContent: (@Composable () -> Unit)? = null,
    showScrim: Boolean = false,
) {
    val context = LocalContext.current
    val hazeState = LocalHazedStateMap.current[HAZE_KEY_OF_PAGE]
    val backActionTopBarInfo = LocalBackActionTopBarInfo.current
    val hapticFeedback = LocalHapticFeedback.current
    val backStackMenuHandler = LocalBackStackMenuHandler.current
    val backActionLabel = stringResource(xcj.app.compose_share.R.string.back)
    var backButtonCenter by remember { mutableStateOf(Offset.Zero) }
    var backButtonWidthPx by remember { mutableFloatStateOf(1f) }
    var backButtonPressed by remember { mutableStateOf(false) }
    var backButtonDragX by remember { mutableFloatStateOf(0f) }
    var backButtonDragY by remember { mutableFloatStateOf(0f) }
    val backButtonJelly by animateFloatAsState(
        targetValue = if (backButtonPressed) {
            (backButtonDragX / backButtonWidthPx).coerceIn(-0.22f, 0.22f)
        } else {
            0f
        },
        animationSpec = spring(
            dampingRatio = 0.38f,
            stiffness = Spring.StiffnessLow
        ),
        label = "back_button_jelly"
    )
    val backButtonFollowX by animateFloatAsState(
        targetValue = if (backButtonPressed) backButtonDragX * 0.45f else 0f,
        animationSpec = spring(
            dampingRatio = 0.55f,
            stiffness = Spring.StiffnessLow
        ),
        label = "back_button_follow_x"
    )
    val backButtonFollowY by animateFloatAsState(
        targetValue = if (backButtonPressed) backButtonDragY * 0.45f else 0f,
        animationSpec = spring(
            dampingRatio = 0.55f,
            stiffness = Spring.StiffnessLow
        ),
        label = "back_button_follow_y"
    )
    val backButtonPressSquash by animateFloatAsState(
        targetValue = if (backButtonPressed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.5f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "back_button_press_squash"
    )
    DisposableEffect(true) {
        onDispose {
            backActionTopBarInfo.barIsShowing.value = false
            backActionTopBarInfo.barSize.value = IntSize.Zero
        }
    }
    val boxModifier = if (!endButtonText.isNullOrEmpty() || customEndContent != null) {
        modifier
            .fillMaxWidth()
            .padding(
                start = 12.dp,
                top = 12.dp + WindowInsets.statusBarsIgnoringVisibility.asPaddingValues()
                    .calculateTopPadding(),
                end = 12.dp,
                bottom = 12.dp
            )
    } else {
        modifier.padding(
            start = 12.dp,
            top = 12.dp + WindowInsets.statusBarsIgnoringVisibility.asPaddingValues()
                .calculateTopPadding(),
            end = 12.dp,
            bottom = 12.dp
        )
    }
    val scrimModifier = if (showScrim) {
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    } else {
        Modifier
    }
    Box(
        modifier = scrimModifier
            .then(boxModifier)
            .onPlaced {
                backActionTopBarInfo.barIsShowing.value = true
                backActionTopBarInfo.barSize.value = it.size
            }
    ) {
        Row(
            modifier = Modifier.align(Alignment.CenterStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .onSizeChanged {
                        backButtonWidthPx = it.width.toFloat().coerceAtLeast(1f)
                    }
                    .onGloballyPositioned {
                        backButtonCenter = it.boundsInRoot().center
                    }
                    .graphicsLayer {
                        val stretch = backButtonJelly
                        scaleX = 1f + stretch + backButtonPressSquash * 0.04f
                        scaleY = 1f - abs(stretch) * 0.5f - backButtonPressSquash * 0.06f
                        translationX = backButtonFollowX + stretch * size.width * 0.12f
                        translationY = backButtonFollowY
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.42f)
                            )
                        ),
                        CircleShape
                    )
                    .hazeEffectIfAvailable(hazeState, CircleShape)
                    .pointerInput(backStackMenuHandler) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            backButtonPressed = true
                            backButtonDragX = 0f
                            backButtonDragY = 0f
                            val longPress = awaitLongPressOrCancellation(down.id)
                            if (longPress == null) {
                                backButtonPressed = false
                                onBackClick()
                            } else {
                                hapticFeedback.performHapticFeedback(
                                    HapticFeedbackType.LongPress
                                )
                                val completed = drag(longPress.id) { change ->
                                    change.consume()
                                    backButtonDragX =
                                        change.position.x - longPress.position.x
                                    backButtonDragY =
                                        change.position.y - longPress.position.y
                                }
                                backButtonPressed = false
                                backButtonDragX = 0f
                                backButtonDragY = 0f
                                if (completed) {
                                    if (backStackMenuHandler != null) {
                                        backStackMenuHandler.open(backButtonCenter)
                                    } else {
                                        onBackClick()
                                    }
                                }
                            }
                        }
                    }
                    .semantics {
                        role = Role.Button
                        onClick(label = backActionLabel) {
                            onBackClick()
                            true
                        }
                    }
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    .padding(12.dp)
            ) {
                Icon(
                    painter = painterResource(
                        id = backIcon ?: xcj.app.compose_share.R.drawable.ic_arrow_back_24
                    ), contentDescription = backActionLabel
                )
            }

            if (!backButtonText.isNullOrEmpty()) {
                Text(
                    text = backButtonText, fontSize = 16.sp, fontWeight = FontWeight.Bold
                )
            }
        }

        if (!endButtonText.isNullOrEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.42f)
                            )
                        ),
                        CircleShape
                    )
                    .hazeEffectIfAvailable(hazeState, CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            ) {
                Box(
                    modifier = Modifier
                        .clickable(
                            onClick = {
                                onEndButtonClick?.invoke()
                            })
                        .padding(12.dp),
                ) {
                    Text(text = endButtonText)
                }
            }
        } else if (customEndContent != null) {
            Box(
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                customEndContent()
            }
        }
    }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusBarWithTopActionBarSpacer() {
    val statusBarHeight =
        WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val finalTopPadding = 12.dp + statusBarHeight + 68.dp
    Spacer(
        modifier = Modifier
            .height(finalTopPadding)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun statusBarWithTopActionBarPaddingValues(
    start: Dp = 12.dp,
    top: Dp = 12.dp,
    end: Dp = 12.dp,
    bottom: Dp = 12.dp,
    containsTopBarHeight: Boolean = true,
): PaddingValues {
    val statusBarHeight =
        WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    var finalTopPadding = top + statusBarHeight
    if (containsTopBarHeight) {
        finalTopPadding += 68.dp
    }
    return PaddingValues(
        start = start, top = finalTopPadding, end = end, bottom = bottom
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun backActionsBarHeightDp(): Dp {
    return 68.dp
}