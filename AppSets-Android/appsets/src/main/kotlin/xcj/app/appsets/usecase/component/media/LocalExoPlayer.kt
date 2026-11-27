package xcj.app.appsets.usecase.component.media

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import androidx.compose.runtime.MutableState
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import xcj.app.appsets.im.model.CommonURIJson
import xcj.app.appsets.ui.model.state.SpotLight
import xcj.app.appsets.util.ktx.asContextOrNull
import xcj.app.starter.android.util.PurpleLogger

class LocalExoPlayer(
    private val videoPlayerState: MutableState<SpotLight.VideoPlayer>
) : DefaultLifecycleObserver {
    companion object {
        private const val TAG = "LocalExoplayer"
    }

    private var playWhenReady = true
    private var playerCurrentMediaItemIndex = 0
    private var playbackPosition = 0L
    private var playbackItem: MediaItem? = null
    private var currentMediaId: String? = null
    private var currentMediaUri: String? = null
    private var exoPlayer: ExoPlayer? = null

    private var lastPlayerView: PlayerView? = null

    /** Set while the fall video activity is in picture-in-picture. */
    var isInPictureInPictureMode: Boolean = false

    /**
     * Whether playback should continue when the owner returns to the foreground.
     * Captured in [onPause] before the player is paused.
     */
    private var resumeOnForeground = false
    private var foregroundRestorePending = false

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            super.onEvents(player, events)
            PurpleLogger.current.d(TAG, "onEvents")
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            super.onMediaItemTransition(mediaItem, reason)
            PurpleLogger.current.d(TAG, "onMediaItemTransition:${mediaItem}")
        }

        override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) {
            super.onMediaMetadataChanged(mediaMetadata)
            PurpleLogger.current.d(TAG, "onMediaMetadataChanged:${mediaMetadata}")
        }

        @SuppressLint("UnsafeOptInUsageError")
        override fun onMetadata(metadata: androidx.media3.common.Metadata) {
            super.onMetadata(metadata)
            PurpleLogger.current.d(TAG, "onMetadata:${metadata}")
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            super.onPlaybackStateChanged(playbackState)
            PurpleLogger.current.d(TAG, "onPlaybackStateChanged:${playbackState}")
            videoPlayerState.value = videoPlayerState.value.copy(playbackState = playbackState)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            super.onPlayWhenReadyChanged(playWhenReady, reason)
            this@LocalExoPlayer.playWhenReady = playWhenReady
        }
    }

    private fun initExoPlayer(context: Context) {
        if (exoPlayer != null) {
            return
        }
        PurpleLogger.current.d(TAG, "initExoPlayer")
        val player = ExoPlayer.Builder(context).build().also {
            it.playWhenReady = playWhenReady
            it.addListener(playerListener)
        }
        exoPlayer = player

        // The PlayerView may have been attached before the lifecycle reached
        // onStart (Compose AndroidView factory runs during first composition).
        lastPlayerView?.player = player

        val pendingItem = playbackItem
        if (pendingItem != null) {
            player.setMediaItem(pendingItem)
            if (playbackPosition > 0L) {
                player.seekTo(playerCurrentMediaItemIndex, playbackPosition)
            }
            player.playWhenReady = playWhenReady
            player.prepare()
        }
    }

    private fun savePlaybackState() {
        val player = exoPlayer ?: return
        if (player.mediaItemCount > 0) {
            playbackItem = player.currentMediaItem
            playbackPosition = player.currentPosition
            playerCurrentMediaItemIndex = player.currentMediaItemIndex
        }
    }

    private fun releasePlayer() {
        savePlaybackState()
        lastPlayerView?.player = null
        lastPlayerView = null
        exoPlayer?.release()
        exoPlayer = null
    }

    private fun restorePlaybackOnForeground() {
        if (!foregroundRestorePending) {
            return
        }
        foregroundRestorePending = false
        val player = exoPlayer ?: return
        val item = playbackItem ?: return

        if (player.playbackState == Player.STATE_IDLE) {
            if (player.mediaItemCount == 0) {
                player.setMediaItem(item)
            }
            player.seekTo(playerCurrentMediaItemIndex, playbackPosition)
            playWhenReady = resumeOnForeground
            player.playWhenReady = playWhenReady
            player.prepare()
            if (playWhenReady) {
                player.play()
            }
        } else {
            playWhenReady = resumeOnForeground
            player.playWhenReady = playWhenReady
            if (playWhenReady) {
                player.play()
            } else {
                player.pause()
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        owner.asContextOrNull()?.let { context ->
            initExoPlayer(context)
            restorePlaybackOnForeground()
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        owner.asContextOrNull()?.let { context ->
            initExoPlayer(context)
            restorePlaybackOnForeground()
        }
    }

    override fun onPause(owner: LifecycleOwner) {
        if (owner.isChangingConfigurations() ||
            owner.isInPictureInPictureMode() ||
            isInPictureInPictureMode
        ) {
            return
        }
        val player = exoPlayer ?: return
        resumeOnForeground = player.playWhenReady
        foregroundRestorePending = true
        player.pause()
    }

    override fun onStop(owner: LifecycleOwner) {
        if (owner.isChangingConfigurations() ||
            owner.isInPictureInPictureMode() ||
            isInPictureInPictureMode
        ) {
            return
        }
        val player = exoPlayer ?: return
        if (!foregroundRestorePending) {
            resumeOnForeground = player.playWhenReady
        }
        savePlaybackState()
        foregroundRestorePending = true
        player.stop()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        if (!owner.isChangingConfigurations()) {
            releasePlayer()
        }
        owner.lifecycle.removeObserver(this)
    }

    fun playVideo(
        videoUriJson: CommonURIJson,
        addToList: Boolean = false,
        playWhenReady: Boolean = true
    ) {
        PurpleLogger.current.d(
            TAG,
            """
                playVideo,
                playerCurrentMediaItemIndex:${playerCurrentMediaItemIndex}
                playbackPosition:${playbackPosition},
                videoJson:$videoUriJson,
                exoPlayer:$exoPlayer
            """.trimIndent()
        )

        val sameMedia = currentMediaId == videoUriJson.bioId &&
                currentMediaUri == videoUriJson.uri
        currentMediaId = videoUriJson.bioId
        currentMediaUri = videoUriJson.uri
        videoPlayerState.value = videoPlayerState.value.copy(playId = videoUriJson.bioId)

        val player = exoPlayer
        if (player == null) {
            // The player is created on onStart. Keep the request so it can be
            // started as soon as the player exists.
            playbackItem = MediaItem.fromUri(videoUriJson.uri)
            playbackPosition = 0L
            playerCurrentMediaItemIndex = 0
            this.playWhenReady = playWhenReady
            return
        }

        if (sameMedia && player.currentMediaItem != null) {
            this.playWhenReady = playWhenReady
            player.playWhenReady = playWhenReady
            if (player.playbackState == Player.STATE_IDLE ||
                player.playbackState == Player.STATE_ENDED
            ) {
                player.seekToDefaultPosition()
                player.prepare()
            }
            if (playWhenReady) {
                player.play()
            } else {
                player.pause()
            }
            return
        }

        val mediaItem = MediaItem.fromUri(videoUriJson.uri)
        if (addToList) {
            player.addMediaItem(mediaItem)
        } else {
            playbackItem = mediaItem
            playbackPosition = 0L
            playerCurrentMediaItemIndex = 0
            player.setMediaItem(mediaItem)
        }
        this.playWhenReady = playWhenReady
        player.playWhenReady = playWhenReady
        player.prepare()
        if (playWhenReady) {
            player.play()
        }
    }

    fun play() {
        playWhenReady = true
        val player = exoPlayer ?: return
        player.playWhenReady = true
        player.play()
    }

    fun pause() {
        playWhenReady = false
        exoPlayer?.pause()
    }

    fun stop() {
        savePlaybackState()
        playWhenReady = false
        exoPlayer?.stop()
    }

    fun reset() {
        playbackPosition = 0L
        playerCurrentMediaItemIndex = 0
        exoPlayer?.seekToDefaultPosition()
    }

    @SuppressLint("UnsafeOptInUsageError")
    fun attachPlayerView(playerView: PlayerView) {
        PurpleLogger.current.d(TAG, "attachPlayerView, exoPlayer:$exoPlayer")
        if (lastPlayerView !== playerView) {
            lastPlayerView?.player = null
        }
        lastPlayerView = playerView
        exoPlayer?.let { playerView.player = it }
    }

    @SuppressLint("UnsafeOptInUsageError")
    fun detachPlayerView(playerView: PlayerView?) {
        PurpleLogger.current.d(TAG, "detachPlayerView, exoPlayer:$exoPlayer")
        if (playerView == null || playerView === lastPlayerView) {
            lastPlayerView?.player = null
            lastPlayerView = null
        }
        playerView?.player = null
    }

    fun seekTo(w: Long) {
        playbackPosition = w
        exoPlayer?.seekTo(w)
    }
}

private fun LifecycleOwner.isChangingConfigurations(): Boolean =
    (this as? Activity)?.isChangingConfigurations == true

private fun LifecycleOwner.isInPictureInPictureMode(): Boolean =
    (this as? Activity)?.isInPictureInPictureMode == true
