package xcj.app.compose_share.components

import android.graphics.drawable.ColorDrawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.launch

private const val DIALOG_ENTER_ANIMATION_MS = 170
private const val DIALOG_EXIT_ANIMATION_MS = 160

/**
 * Centered dialog with a liquid-glass surface.
 *
 * The dialog applies a light scrim without blurring the activity behind it, while
 * the card itself uses a translucent layered gradient, a subtle rim and a short
 * tween-driven 1.3 -> 1.0 appearance animation.
 *
 * Keep this composable in the tree even when [visible] becomes false so the exit
 * animation can play; it removes its own Dialog after the animation completes.
 */
@Composable
fun LiquidGlassDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(28.dp),
    surfaceAlpha: Float = 0.90f,
    surfaceVariantAlpha: Float = 0.78f,
    highlightAlpha: Float = 0.12f,
    surfaceColor: Color = MaterialTheme.colorScheme.surface,
    surfaceVariantColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    widthFraction: Float = 0.9f,
    maxWidth: Dp = 440.dp,
    maxHeightFraction: Float = 0.88f,
    contentPadding: PaddingValues = PaddingValues(24.dp),
    scrollable: Boolean = true,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    onExitFinished: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val configuration = LocalConfiguration.current
    val maxHeight = (configuration.screenHeightDp * maxHeightFraction).dp
    var present by remember { mutableStateOf(false) }
    val visibilityState = remember { MutableTransitionState(false) }

    LaunchedEffect(visible) {
        if (visible) {
            present = true
            // Let the Dialog window attach before starting the enter transition,
            // otherwise the first frame already shows the fully visible card.
            withFrameNanos { }
            visibilityState.targetState = true
        } else {
            visibilityState.targetState = false
        }
    }

    // Only remove the Dialog window once the exit transition has actually finished.
    // A fixed delay closed the window while the exit animation was still running on
    // a slow frame, which made the card look like it vanished without animating.
    LaunchedEffect(visible, visibilityState.isIdle, visibilityState.currentState) {
        if (!visible &&
            visibilityState.isIdle &&
            !visibilityState.currentState &&
            !visibilityState.targetState
        ) {
            present = false
            onExitFinished?.invoke()
        }
    }

    if (!present) {
        return
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = false
        )
    ) {
        ConfigureDialogWindowDim()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (dismissOnClickOutside) {
                            onDismissRequest()
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visibleState = visibilityState,
                enter = fadeIn(animationSpec = tween(110)) + scaleIn(
                    initialScale = 1.08f,
                    animationSpec = tween(
                        durationMillis = DIALOG_ENTER_ANIMATION_MS,
                        easing = FastOutSlowInEasing
                    )
                ),
                exit = fadeOut(animationSpec = tween(DIALOG_EXIT_ANIMATION_MS)) + scaleOut(
                    targetScale = 1.06f,
                    animationSpec = tween(
                        durationMillis = DIALOG_EXIT_ANIMATION_MS,
                        easing = FastOutLinearInEasing
                    )
                )
            ) {
                LiquidGlassSurface(
                    modifier = modifier
                        .fillMaxWidth(widthFraction)
                        .widthIn(max = maxWidth)
                        .heightIn(max = maxHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            // Consume taps on the card so the background dismiss
                            // handler does not fire.
                        },
                    shape = shape,
                    surfaceAlpha = surfaceAlpha,
                    surfaceVariantAlpha = surfaceVariantAlpha,
                    highlightAlpha = highlightAlpha,
                    surfaceColor = surfaceColor,
                    surfaceVariantColor = surfaceVariantColor,
                    contentColor = contentColor,
                    contentPadding = contentPadding,
                    scrollable = scrollable,
                    content = content
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassSurface(
    modifier: Modifier,
    shape: RoundedCornerShape,
    surfaceAlpha: Float,
    surfaceVariantAlpha: Float,
    highlightAlpha: Float,
    surfaceColor: Color,
    surfaceVariantColor: Color,
    contentColor: Color,
    contentPadding: PaddingValues,
    scrollable: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val surface = surfaceColor
    val surfaceVariant = surfaceVariantColor
    val rim = contentColor.copy(alpha = 0.16f)
    val highlight = contentColor.copy(alpha = highlightAlpha)
    val contentAlpha = remember { Animatable(1f) }
    val coroutineScope = rememberCoroutineScope()
    var previousContentSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = modifier
            .shadow(
                elevation = 24.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.28f)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        surface.copy(alpha = surfaceAlpha),
                        surfaceVariant.copy(alpha = surfaceVariantAlpha)
                    )
                )
            )
            .border(width = 1.dp, color = rim, shape = shape)
            // Keep the size animation inside the clip/background so the glass
            // surface, rim and highlight all grow and shrink with the content.
            // The spring gives content-driven height changes a soft, lively
            // settle instead of an abrupt jump.
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
    ) {
        // A soft top reflection makes the surface read as glass rather than a
        // plain translucent card.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to highlight,
                        0.45f to Color.Transparent
                    )
                )
        )
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Column(
                modifier = Modifier
                    .padding(contentPadding)
                    .then(
                        if (scrollable) {
                            Modifier.verticalScroll(rememberScrollState())
                        } else {
                            Modifier
                        }
                    )
                    .onSizeChanged { size ->
                        if (previousContentSize != IntSize.Zero &&
                            previousContentSize != size
                        ) {
                            coroutineScope.launch {
                                contentAlpha.snapTo(0.72f)
                                contentAlpha.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = 220,
                                        easing = FastOutSlowInEasing
                                    )
                                )
                            }
                        }
                        previousContentSize = size
                    }
                    .alpha(contentAlpha.value),
                content = content
            )
        }
    }
}

@Composable
private fun ConfigureDialogWindowDim() {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return

    DisposableEffect(window) {
        // Keep a light scrim for focus, but never blur the activity behind the dialog.
        runCatching {
            // The dialog window is full-size for the custom centering/scrim. Make
            // its background transparent so no square window corners peek out
            // behind the rounded glass card during size animations.
            window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            window.setDimAmount(0.32f)
        }
        onDispose { }
    }
}
