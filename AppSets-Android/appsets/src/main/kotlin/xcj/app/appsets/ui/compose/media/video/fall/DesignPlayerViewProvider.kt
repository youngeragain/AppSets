package xcj.app.appsets.ui.compose.media.video.fall

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import xcj.app.appsets.R
import xcj.app.appsets.ui.compose.media.video.ZoomablePlayerView
import xcj.app.appsets.util.ktx.removeControllerViewFor
import xcj.app.starter.android.util.PurpleLogger

@SuppressLint("UnsafeOptInUsageError")
object DesignPlayerViewProvider {

    private const val TAG = "DesignPlayerViewProvider"

    @JvmStatic
    fun providePlayerView(context: Context): ZoomablePlayerView {
        val playerView = LayoutInflater.from(context)
            .inflate(R.layout.view_zoomable_player, null) as ZoomablePlayerView
        playerView.apply {
            useController = true
            //resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            //setCustomErrorMessage(ContextCompat.getString(context, R.string.can_not_play))
            artworkDisplayMode = PlayerView.ARTWORK_DISPLAY_MODE_FILL
            imageDisplayMode = PlayerView.IMAGE_DISPLAY_MODE_FILL
            setKeepContentOnPlayerReset(true)
            setShowPreviousButton(false)
            setShowNextButton(false)
            setShowRewindButton(false)
            setShowFastForwardButton(false)
            //setShutterBackgroundColor(Color.TRANSPARENT)
            setAspectRatioListener(
                AspectRatioFrameLayout.AspectRatioListener { targetAspectRatio, naturalAspectRatio, aspectRatioMismatch ->
                    PurpleLogger.current.d(
                        TAG,
                        "onAspectRatioUpdated,($targetAspectRatio, $naturalAspectRatio, $aspectRatioMismatch)"
                    )
                }
            )
            removeControllerViewFor(
                androidx.media3.ui.R.id.exo_controls_background,
                androidx.media3.ui.R.id.exo_bottom_bar,
                androidx.media3.ui.R.id.exo_minimal_controls,
            )
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
        }
        playerView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        return playerView
    }
}