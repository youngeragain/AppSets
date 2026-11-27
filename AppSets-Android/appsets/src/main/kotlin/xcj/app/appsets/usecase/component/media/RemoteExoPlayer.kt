package xcj.app.appsets.usecase.component.media

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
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
import xcj.app.appsets.constants.Constants
import xcj.app.appsets.im.model.CommonURIJson
import xcj.app.appsets.service.MediaPlayback101Service
import xcj.app.appsets.ui.model.state.SpotLight
import xcj.app.appsets.usecase.MediaRemoteExoUseCase
import xcj.app.starter.android.functions.timestampToMSS
import xcj.app.starter.android.util.PurpleLogger

class RemoteExoPlayer(
    private val audioPlayerState: MutableState<SpotLight.AudioPlayer>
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
                if (events.containsAny(
                        Player.EVENT_IS_PLAYING_CHANGED,
                        Player.EVENT_PLAY_WHEN_READY_CHANGED
                    )
                ) {
                    updateAudioPlaybackState(player.playbackState)
                }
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

            override fun onPlaybackStateChanged(playbackState: Int) {
                PurpleLogger.current.d(
                    TAG,
                    "onPlaybackStateChanged:$playbackState"
                )
                updateAudioPlaybackState(playbackState)
                val controller = mediaController ?: return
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
                val oldState = audioPlayerState.value
                audioPlayerState.value = oldState.copy(isPlaying = isPlaying)
                val controller = mediaController ?: return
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
        progressRetrieveJob = owner.lifecycleScope.launch {
            while (true) {
                val currentDuration = mediaController.duration
                if (currentDuration == C.TIME_UNSET || currentDuration <= 0L) {
                    delay(PROGRESS_INTERVAL_MS)
                    continue
                }
                val currentPosition =
                    mediaController.currentPosition.coerceIn(0L, currentDuration)
                val oldState = audioPlayerState.value
                audioPlayerState.value = oldState.copy(
                    duration = timestampToMSS(currentDuration),
                    durationRawValue = currentDuration,
                    currentDurationRawValue = currentPosition,
                    currentDuration = timestampToMSS(currentPosition),
                    playbackState = mediaController.playbackState,
                    isPlaying = mediaController.isPlaying
                )
                delay(PROGRESS_INTERVAL_MS)
            }
        }
    }

    private fun updateMediaMetadata(metadata: MediaMetadata) {
        PurpleLogger.current.d(TAG, "updateMediaMetadata")
        if (!isBound()) {
            return
        }
        val mediaController = this.mediaController ?: return
        val oldState = audioPlayerState.value
        val duration = if (mediaController.duration == C.TIME_UNSET) {
            0
        } else {
            mediaController.duration
        }
        audioPlayerState.value = oldState.copy(
            mediaMetadata = metadata,
            duration = timestampToMSS(duration),
            durationRawValue = duration,
            currentDuration = "00:00"
        )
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

    fun playAudio(context: Context, mediaJson: CommonURIJson) {
        if (!isBound()) {
            initializeController(context) {
                playAudio(context, mediaJson)
            }
            return
        }
        PurpleLogger.current.d(TAG, "playAudio, mediaController:$mediaController")
        val oldState = audioPlayerState.value

        if (oldState.id == mediaJson.bioId && mediaController?.currentMediaItem != null) {
            //same audio
            if (mediaController?.playbackState == Player.STATE_IDLE) {
                mediaController?.prepare()
            }
            mediaController?.play()
            return
        }
        //new audio to play
        val mediaMetadata = MediaMetadata.Builder()
            .setTitle(mediaJson.bioName)
            .setExtras(Bundle().apply {
                putString(
                    android.media.MediaMetadata.METADATA_KEY_MEDIA_ID,
                    mediaJson.uri
                )
            })
            .build()
        audioPlayerState.value = oldState.copy(
            id = mediaJson.bioId,
            mediaMetadata = mediaMetadata
        )
        val commandBundle = Bundle().apply {
            putString("url", mediaJson.uri)
        }
        mediaController?.sendCustomCommand(
            SessionCommand("set_playback_item", commandBundle),
            Bundle.EMPTY
        )
    }

    fun playOrPauseAudio(context: Context, musicURLJson: CommonURIJson) {
        val oldState = audioPlayerState.value
        if (oldState.id == musicURLJson.bioId) {
            if (isPlaying()) {
                pause()
            } else {
                play()
            }
            return
        }
        playAudio(context, musicURLJson)
    }

    fun play() {
        if (!isBound()) {
            return
        }
        when (mediaController?.playbackState) {
            Player.STATE_IDLE -> mediaController?.prepare()
            Player.STATE_ENDED -> mediaController?.seekTo(0)
        }
        mediaController?.play()
    }


    fun pause() {
        if (!isBound()) {
            return
        }
        mediaController?.pause()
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
        mediaController?.seekTo(duration)
    }

    override fun onCreate(owner: LifecycleOwner) {
        super.onCreate(owner)
        mLifecycleOwner = owner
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
        if (audioPlayer.title == Constants.STR_EMPTY) {
            return true
        }
        return audioPlayer.playbackState == Player.STATE_IDLE ||
                audioPlayer.playbackState == Player.STATE_BUFFERING
    }
}
