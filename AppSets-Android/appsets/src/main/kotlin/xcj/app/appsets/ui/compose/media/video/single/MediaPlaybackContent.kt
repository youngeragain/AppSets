package xcj.app.appsets.ui.compose.media.video.single

import android.content.res.Configuration
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import kotlinx.coroutines.delay
import xcj.app.appsets.R
import xcj.app.appsets.ui.compose.media.video.DesignComposedTimeBar
import xcj.app.appsets.ui.compose.media.video.ZoomScaleIndicator
import xcj.app.appsets.ui.compose.media.video.ZoomablePlayerView
import xcj.app.appsets.ui.compose.media.video.fall.DesignPlayerViewProvider
import xcj.app.starter.android.ActivityThemeInterface

private const val TAG = "MediaPlaybackContent"

@OptIn(UnstableApi::class)
@Composable
fun MediaPlaybackContent() {
    val context = LocalContext.current

    val viewModel = viewModel<MediaPlaybackViewModel>()

    val customNightTheme = remember {
        mutableStateOf(true)
    }
    val aspectRadioState = remember {
        mutableStateOf(false)
    }
    val zoomScale = remember {
        mutableFloatStateOf(1f)
    }
    val showZoomHint = remember {
        mutableStateOf(true)
    }

    val playerViewState = remember {
        mutableStateOf<ZoomablePlayerView?>(null)
    }

    val configuration = LocalConfiguration.current
    val isNightModeFromSystem =
        (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val backgroundColor = if (customNightTheme.value) {
        Color.Black
    } else {
        if (isNightModeFromSystem) {
            Color.Black
        } else {
            MaterialTheme.colorScheme.surface
        }
    }

    val bgColorState by animateColorAsState(
        targetValue = backgroundColor,
        animationSpec = tween(350),
        label = "bg_color_animate"
    )
    val surfaceContainerLow = MaterialTheme.colorScheme.surfaceContainerLow
    val backgroundBrush = remember(bgColorState, surfaceContainerLow) {
        Brush.verticalGradient(
            colors = listOf(
                bgColorState,
                if (bgColorState == Color.Black) {
                    Color(0xFF0B0B0D)
                } else {
                    surfaceContainerLow
                }
            )
        )
    }

    val videoUri by viewModel.videoUriState

    LaunchedEffect(videoUri) {
        playerViewState.value?.resetZoom(animated = false)
        if (videoUri != null) {
            viewModel.play()
        }
    }

    LaunchedEffect(configuration.orientation) {
        playerViewState.value?.resetZoom(animated = false)
    }

    LaunchedEffect(Unit) {
        delay(3200)
        showZoomHint.value = false
    }

    LaunchedEffect(zoomScale.floatValue) {
        if (zoomScale.floatValue > ZoomablePlayerView.MIN_SCALE + 0.01f) {
            showZoomHint.value = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.detachPlayerView(playerViewState.value)
        }
    }

    LaunchedEffect(aspectRadioState.value) {
        playerViewState.value?.resetZoom(animated = false)
        playerViewState.value?.resizeMode = if (aspectRadioState.value) {
            AspectRatioFrameLayout.RESIZE_MODE_FILL
        } else {
            AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
    }

    LaunchedEffect(backgroundColor) {
        if (context is ActivityThemeInterface) {
            val isLight = backgroundColor != Color.Black
            context.setupSystemBars(isLight)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(backgroundBrush)
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize(),
            factory = {
                val playerView = DesignPlayerViewProvider.providePlayerView(it)
                playerView.onZoomChanged = { scale ->
                    zoomScale.floatValue = scale
                }
                playerView.findViewById<DesignComposedTimeBar>(
                    androidx.media3.ui.R.id.exo_progress
                )?.configure(
                    customNightThemeState = customNightTheme,
                    aspectRadioState = aspectRadioState,
                    zoomScaleState = zoomScale,
                    onResetZoom = { playerView.resetZoom() }
                )
                viewModel.attachPlayerView(playerView)
                playerView
            }
        ) { playerView ->
            playerViewState.value = playerView
        }

        ZoomScaleIndicator(
            zoomScale = { zoomScale.floatValue },
            modifier = Modifier.align(Alignment.Center)
        )

        AnimatedVisibility(
            visible = showZoomHint.value,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .displayCutoutPadding()
                .padding(top = 24.dp),
            enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { -it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 }
        ) {
            Text(
                text = stringResource(R.string.zoom_gesture_hint),
                color = Color.White,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.38f))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}
