package xcj.app.music.playback

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.MutableState
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.FutureCallback
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import xcj.app.starter.android.functions.timestampToMSS
import xcj.app.starter.android.util.PurpleLogger

class RemoteExoPlayer(
    private val audioPlayerState: MutableState<AudioPlayerState>,
) : DefaultLifecycleObserver {

    companion object {
        private const val TAG = "RemoteExoPlayer"
        private const val PROGRESS_INTERVAL_MS = 250L
    }

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private var mLifecycleOwner: LifecycleOwner? = null

    private var progressRetrieveJob: Job? = null

    fun isPlaying(): Boolean {
        return isBound() && mediaController?.isPlaying == true
    }

    fun isBound(): Boolean {
        return controllerFuture != null
                && controllerFuture?.isDone == true
                && mediaController != null
                && mediaController?.isConnected == true
    }

    @SuppressLint("RestrictedApi")
    private fun initializeController(context: Context, onDone: (() -> Unit)? = null) {
        if (isBound()) {
            onDone?.invoke()
            return
        }
        val existingFuture = controllerFuture
        if (existingFuture != null && !existingFuture.isDone) {
            existingFuture.addListener(
                { if (isBound()) onDone?.invoke() },
                MoreExecutors.directExecutor()
            )
            return
        }
        if (existingFuture != null) {
            // A previous controller was released or failed. Release the stale
            // future and allow a fresh connection.
            runCatching { MediaController.releaseFuture(existingFuture) }
            controllerFuture = null
            mediaController = null
        }
        PurpleLogger.current.d(TAG, "initializeController")
        val applicationContext = context.applicationContext
        val serviceComponent =
            ComponentName(applicationContext, MediaPlayback101Service::class.java)
        val sessionToken = SessionToken(applicationContext, serviceComponent)
        val mediaControllerBuilder = MediaController.Builder(applicationContext, sessionToken)
        val future = mediaControllerBuilder.buildAsync()
        this.controllerFuture = future
        val futureCallback = object : FutureCallback<MediaController> {
            override fun onSuccess(result: MediaController) {
                PurpleLogger.current.d(TAG, "initializeController, Futures onSuccess")
                mediaController = result
                setupController(result)
            }

            override fun onFailure(t: Throwable) {
                PurpleLogger.current.d(TAG, "initializeController, Futures onFailure")
                if (this@RemoteExoPlayer.controllerFuture === future) {
                    this@RemoteExoPlayer.controllerFuture = null
                    mediaController = null
                }
            }
        }
        Futures.addCallback(future, futureCallback, MoreExecutors.directExecutor())
        future.addListener(
            {
                if (isBound()) {
                    onDone?.invoke()
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    private fun setupController(controller: MediaController) {
        val playerListener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                PurpleLogger.current.d(TAG, "onEvents:$events")
                updateAudioPlaybackState(player.playbackState)
                // Keep duration/position fresh for paused playback, seeks and
                // timeline changes; the periodic job only runs while playing.
                syncProgress(player)
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                PurpleLogger.current.d(TAG, "onMediaMetadataChanged")
                updateMediaMetadata(mediaMetadata)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                PurpleLogger.current.d(TAG, "onMediaItemTransition")
                val mediaMetadata = mediaItem?.mediaMetadata
                if (mediaMetadata != null) {
                    updateMediaMetadata(mediaMetadata)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                PurpleLogger.current.d(TAG, "onTracksChanged")
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                PurpleLogger.current.d(TAG, "onPositionDiscontinuity:$reason")
                val controller = mediaController ?: return
                syncProgress(controller)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                PurpleLogger.current.d(
                    TAG,
                    "onPlaybackStateChanged:$playbackState"
                )
                updateAudioPlaybackState(playbackState)
                val controller = mediaController ?: return
                syncProgress(controller)
                when (playbackState) {
                    Player.STATE_READY -> {
                        if (controller.playWhenReady) {
                            startProgressUpdates(controller)
                        }
                    }

                    Player.STATE_BUFFERING,
                    Player.STATE_ENDED,
                    Player.STATE_IDLE,
                        -> endRetrieveProgress()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                super.onIsPlayingChanged(isPlaying)
                val controller = mediaController ?: return
                syncProgress(controller)
                if (isPlaying) {
                    startProgressUpdates(controller)
                } else {
                    endRetrieveProgress()
                }
            }
        }
        controller.addListener(playerListener)
        updateAudioPlaybackState(controller.playbackState)
        controller.currentMediaItem?.mediaMetadata?.let { updateMediaMetadata(it) }
        if (controller.isPlaying) {
            startProgressUpdates(controller)
        }
    }

    private fun endRetrieveProgress() {
        progressRetrieveJob?.cancel()
        progressRetrieveJob = null
        PurpleLogger.current.d(TAG, "endRetrieveProgress")
    }

    private fun startProgressUpdates(mediaController: MediaController) {
        if (progressRetrieveJob?.isActive == true) {
            return
        }
        val owner = mLifecycleOwner ?: return
        PurpleLogger.current.d(
            TAG,
            "startProgressUpdates, duration in ms:${mediaController.duration}"
        )
        syncProgress(mediaController)
        progressRetrieveJob = owner.lifecycleScope.launch {
            while (true) {
                syncProgress(mediaController)
                delay(PROGRESS_INTERVAL_MS)
            }
        }
    }

    /**
     * Copies the live player timeline into [audioPlayerState].
     *
     * Called from every player event (not only while playing) so opening the
     * player while paused, seeking while paused and track transitions all show
     * the real position instead of falling back to 00:00.
     */
    private fun syncProgress(controller: Player) {
        val rawDuration = controller.duration
        val hasDuration = rawDuration != C.TIME_UNSET && rawDuration > 0L
        val rawPosition = controller.currentPosition.coerceAtLeast(0L)
        val position = if (hasDuration) rawPosition.coerceIn(0L, rawDuration) else rawPosition
        val oldState = audioPlayerState.value
        audioPlayerState.value = oldState.copy(
            playbackState = controller.playbackState,
            isPlaying = controller.isPlaying,
            duration = if (hasDuration) timestampToMSS(rawDuration) else "",
            durationRawValue = if (hasDuration) rawDuration else 0L,
            currentDurationRawValue = position,
            currentDuration = timestampToMSS(position),
        )
    }

    private fun updateMediaMetadata(metadata: MediaMetadata) {
        PurpleLogger.current.d(TAG, "updateMediaMetadata")
        if (!isBound()) {
            return
        }
        val mediaController = this.mediaController ?: return
        val oldState = audioPlayerState.value
        audioPlayerState.value = oldState.copy(mediaMetadata = metadata)
        // Metadata may arrive before the timeline reports a duration; this
        // still resets the position for the new item and later events fill in
        // the real duration.
        syncProgress(mediaController)
    }

    private fun releaseController() {
        endRetrieveProgress()
        val future = controllerFuture
        controllerFuture = null
        mediaController = null
        future?.let {
            runCatching { MediaController.releaseFuture(it) }
        }
    }

    private fun updateAudioPlaybackState(state: Int) {
        val oldState = audioPlayerState.value
        audioPlayerState.value = oldState.copy(
            playbackState = state,
            isPlaying = mediaController?.isPlaying == true
        )
    }

    fun playAudio(context: Context, source: AudioSource) {
        if (!isBound()) {
            initializeController(context) {
                playAudio(context, source)
            }
            return
        }
        PurpleLogger.current.d(TAG, "playAudio, mediaController:$mediaController")
        val oldState = audioPlayerState.value

        if (oldState.id == source.id && mediaController?.currentMediaItem != null) {
            //same audio
            if (mediaController?.playbackState == Player.STATE_IDLE) {
                mediaController?.prepare()
            }
            mediaController?.play()
            return
        }
        //new audio to play
        val metadataExtras = Bundle().apply {
            putString(
                android.media.MediaMetadata.METADATA_KEY_MEDIA_ID,
                source.uri
            )
            source.lyrics?.takeIf { it.isNotBlank() }
                ?.let { putString("lyrics", it) }
        }
        val artworkUri = source.artworkUri
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val mediaMetadata = MediaMetadata.Builder()
            .setTitle(source.name)
            .setExtras(metadataExtras)
            .apply {
                source.artist?.takeIf { it.isNotBlank() }?.let { setArtist(it) }
                source.album?.takeIf { it.isNotBlank() }?.let { setAlbumTitle(it) }
                artworkUri?.let { setArtworkUri(it) }
            }
            .build()
        audioPlayerState.value = oldState.copy(
            id = source.id,
            mediaMetadata = mediaMetadata
        )
        val commandBundle = Bundle().apply {
            putString("url", source.uri)
            putString("title", source.name)
            source.artist?.takeIf { it.isNotBlank() }?.let { putString("artist", it) }
            source.album?.takeIf { it.isNotBlank() }?.let { putString("album", it) }
            source.artworkUri?.takeIf { it.isNotBlank() }?.let { putString("artworkUri", it) }
            source.lyrics?.takeIf { it.isNotBlank() }?.let { putString("lyrics", it) }
        }
        mediaController?.sendCustomCommand(
            SessionCommand("set_playback_item", commandBundle),
            Bundle.EMPTY
        )
    }

    fun playOrPauseAudio(context: Context, source: AudioSource) {
        val oldState = audioPlayerState.value
        if (oldState.id == source.id) {
            if (isPlaying()) {
                pause()
            } else {
                play()
            }
            return
        }
        playAudio(context, source)
    }

    fun play() {
        if (!isBound()) {
            return
        }
        val controller = mediaController ?: return
        when (controller.playbackState) {
            Player.STATE_IDLE -> controller.prepare()
            Player.STATE_ENDED -> controller.seekTo(0)
        }
        controller.play()
        syncProgress(controller)
    }


    fun pause() {
        if (!isBound()) {
            return
        }
        val controller = mediaController ?: return
        controller.pause()
        syncProgress(controller)
    }

    fun stop() {
        if (!isBound()) {
            return
        }
        mediaController?.stop()
    }

    fun seekTo(duration: Long) {
        if (!isBound()) {
            return
        }
        val controller = mediaController ?: return
        controller.seekTo(duration)
        syncProgress(controller)
    }

    override fun onCreate(owner: LifecycleOwner) {
        super.onCreate(owner)
        mLifecycleOwner = owner
        if (isBound()) {
            mediaController?.let { syncProgress(it) }
            if (mediaController?.isPlaying == true) {
                mediaController?.let { startProgressUpdates(it) }
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        /*owner.asContextOrNull()?.let { context ->
            initializeController(context)
        }*/
    }

    override fun onResume(owner: LifecycleOwner) {
        super.onResume(owner)
    }

    override fun onPause(owner: LifecycleOwner) {
        super.onPause(owner)
    }

    override fun onStop(owner: LifecycleOwner) {
        super.onStop(owner)
    }

    override fun onDestroy(owner: LifecycleOwner) {
        owner.lifecycle.removeObserver(this)
        releaseController()
        mLifecycleOwner = null
    }

    fun isPreparingState(): Boolean {
        if (!isBound()) {
            return true
        }
        val audioPlayer = audioPlayerState.value
        if (audioPlayer.id == MediaRemoteExoUseCase.DEFAULT_EMPTY_UUID) {
            return true
        }
        if (audioPlayer.title == "") {
            return true
        }
        return audioPlayer.playbackState == Player.STATE_IDLE ||
                audioPlayer.playbackState == Player.STATE_BUFFERING
    }
}
