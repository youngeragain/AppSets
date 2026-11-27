package xcj.app.appsets.ui.compose.media.video.fall

import android.annotation.SuppressLint
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.util.Rational
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import xcj.app.appsets.ui.compose.main.MainActivity
import xcj.app.appsets.ui.compose.media.video.DesignComposedTimeBar
import xcj.app.appsets.ui.compose.media.video.VideoStats
import xcj.app.appsets.ui.compose.media.video.ZoomScaleIndicator
import xcj.app.appsets.ui.compose.media.video.ZoomablePlayerView
import xcj.app.appsets.ui.viewmodel.MainViewModel
import xcj.app.starter.android.ActivityThemeInterface
import xcj.app.starter.android.ktx.asComponentActivityOrNull
import xcj.app.starter.android.util.PurpleLogger

private const val TAG = "MediaFallFragmentContent"

@SuppressLint("UnsafeOptInUsageError")
@Composable
fun MediaFallFragmentContent(
    activityViewModel: MediaFallViewModel,
    viewModel: MediaFallFragmentViewModel,
) {

    val context = LocalContext.current
    val customNightTheme = remember {
        mutableStateOf(true)
    }
    val aspectRadioState = remember {
        mutableStateOf(false)
    }

    val playerViewState = remember {
        mutableStateOf<ZoomablePlayerView?>(null)
    }
    val zoomScale = remember {
        mutableFloatStateOf(1f)
    }
    val avatarUrlState = remember {
        mutableStateOf<Any?>(null)
    }
    val avatarFallbackState = remember {
        mutableStateOf<String?>(null)
    }
    val statsState = remember {
        mutableStateOf<VideoStats?>(null)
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

    LaunchedEffect(viewModel.videoMediaContent.value) {
        val currentMediaContent = viewModel.videoMediaContent.value
        val mediaContent = currentMediaContent?.mediaContent
        val relateUser = mediaContent?.relateUser
        avatarUrlState.value = relateUser?.avatarUrl
        avatarFallbackState.value = relateUser?.name
        statsState.value = mediaContent?.let {
            VideoStats(
                views = it.views,
                authorName = relateUser?.name,
                title = it.name
            )
        }
        playerViewState.value?.resetZoom(animated = false)
    }

    LaunchedEffect(configuration.orientation) {
        playerViewState.value?.resetZoom(animated = false)
    }

    LaunchedEffect(aspectRadioState.value) {
        playerViewState.value?.resetZoom(animated = false)
        playerViewState.value?.resizeMode = if (aspectRadioState.value) {
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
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

    LaunchedEffect(viewModel.lifecycleState.value, playerViewState.value) {
        val playerView = playerViewState.value
        PurpleLogger.current.d(
            TAG,
            "LaunchedEffect, lifecycleState:${viewModel.lifecycleState.value}, ${viewModel.positionInfo}"
        )
        if (viewModel.lifecycleState.value == Lifecycle.State.RESUMED && playerView != null) {
            activityViewModel.attachPlayerView(playerView)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activityViewModel.detachPlayerView(playerViewState.value)
            playerViewState.value?.player = null
        }
    }

    Box(
        modifier = Modifier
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
                    onResetZoom = { playerView.resetZoom() },
                    avatarUrlState = avatarUrlState,
                    avatarFallbackState = avatarFallbackState,
                    statsState = statsState,
                    onAvatarLongClick = {
                        val uid = viewModel.videoMediaContent.value
                            ?.mediaContent
                            ?.relateUser
                            ?.uid
                        if (!uid.isNullOrEmpty()) {
                            val intent = Intent(context, MainActivity::class.java).apply {
                                putExtra(
                                    MainViewModel.EXTRA_OPEN_USER_PROFILE_ID,
                                    uid
                                )
                            }
                            val activity = context.asComponentActivityOrNull()
                            var enteredPip = false
                            if (activity != null &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                activity.packageManager.hasSystemFeature(
                                    PackageManager.FEATURE_PICTURE_IN_PICTURE
                                )
                            ) {
                                activityViewModel.setPictureInPictureMode(true)
                                enteredPip = runCatching {
                                    activity.enterPictureInPictureMode(
                                        PictureInPictureParams.Builder()
                                            .setAspectRatio(Rational(16, 9))
                                            .build()
                                    )
                                }.getOrDefault(false)
                                if (!enteredPip) {
                                    activityViewModel.setPictureInPictureMode(false)
                                }
                            }
                            if (enteredPip && activity != null) {
                                // Keep the PiP task alive and open the profile in its own task.
                                intent.addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                            Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                                )
                                activity.window.decorView.postDelayed({
                                    // The activity may be gone by the time the PiP
                                    // transition settles; never launch from a
                                    // destroyed host.
                                    if (!activity.isFinishing && !activity.isDestroyed) {
                                        context.startActivity(intent)
                                    }
                                }, 350L)
                            } else {
                                intent.addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                                )
                                context.startActivity(intent)
                            }
                        }
                    }
                )
                playerView
            }
        ) { playerView ->
            playerViewState.value = playerView
        }

        ZoomScaleIndicator(
            zoomScale = { zoomScale.floatValue },
            modifier = Modifier.align(Alignment.Center)
        )
    }
}
