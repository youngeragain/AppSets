package xcj.app.music.playback

import android.content.Context
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.LifecycleOwner
import xcj.app.compose_share.dynamic.ComposeLifecycleAware

class MediaRemoteExoUseCase : ComposeLifecycleAware {

    companion object {
        private const val TAG = "MediaRemoteExoUseCase"
        const val DEFAULT_EMPTY_UUID = "00000000-0000-0000-0000-000000000000"
    }

    val audioPlayerState: MutableState<AudioPlayerState> =
        mutableStateOf(AudioPlayerState())

    /**
     * Whether the floating audio card is expanded. Minimizing the card hides it
     * into the bottom navigation bar; tapping the navigation entry restores it.
     */
    val isAudioCardVisible: MutableState<Boolean> = mutableStateOf(true)

    val isPlaying: Boolean
        get() = remoteExoPlayer.isPlaying()

    private val remoteExoPlayer: RemoteExoPlayer = RemoteExoPlayer(audioPlayerState)

    fun pauseAudio() {
        remoteExoPlayer.pause()
    }

    fun playAudio(context: Context, source: AudioSource) {
        isAudioCardVisible.value = true
        remoteExoPlayer.playAudio(context, source)
    }

    fun playOrPauseAudio(context: Context, source: AudioSource) {
        isAudioCardVisible.value = true
        remoteExoPlayer.playOrPauseAudio(context, source)
    }

    fun requestPause() {
        remoteExoPlayer.pause()
    }

    fun requestPlay() {
        remoteExoPlayer.play()
    }

    fun requestSeekTo(duration: Long) {
        remoteExoPlayer.seekTo(duration)
    }

    fun isPreparingState(): Boolean {
        return remoteExoPlayer.isPreparingState()
    }

    fun setLifecycleOwner(owner: LifecycleOwner) {
        owner.lifecycle.addObserver(remoteExoPlayer)
    }

    override fun onComposeDispose(by: String?) {

    }
}

