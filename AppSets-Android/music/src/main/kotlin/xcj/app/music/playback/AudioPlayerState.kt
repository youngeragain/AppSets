package xcj.app.music.playback

import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player

/**
 * Playback snapshot shared with the host UI (navigation audio pill, mini card).
 * Kept in the music module so the player does not depend on app-only models.
 */
data class AudioPlayerState(
    val playbackState: Int = Player.STATE_IDLE,
    val mediaMetadata: MediaMetadata? = null,
    val id: String? = MediaRemoteExoUseCase.DEFAULT_EMPTY_UUID,
    val duration: String = STR_EMPTY,
    val durationRawValue: Long = 0,
    val currentDuration: String = STR_EMPTY,
    val currentDurationRawValue: Long = 0,
    val isPlaying: Boolean = false,
    val defaultOrder: Int = 1,
) {
    companion object {
        private const val STR_EMPTY = ""
        private const val STR_NULL_LOWERCASE = "null"
    }

    val progress: Float
        get() = if (durationRawValue == 0L) {
            0f
        } else {
            currentDurationRawValue.toFloat() / durationRawValue.toFloat()
        }

    val title: String
        get() {
            val metadata = mediaMetadata
            if (metadata?.title.isNullOrEmpty() || metadata.title == STR_NULL_LOWERCASE) {
                return STR_EMPTY
            }
            return metadata.title?.toString() ?: STR_EMPTY
        }

    val art: String
        get() {
            val metadata = mediaMetadata
            if (metadata?.artist.isNullOrEmpty() || metadata.artist == STR_NULL_LOWERCASE) {
                return STR_EMPTY
            }
            return metadata.artist?.toString() ?: STR_EMPTY
        }
}

/** Minimal source descriptor so playback does not depend on host IM models. */
data class AudioSource(
    val id: String,
    val name: String,
    val uri: String,
    val artist: String? = null,
    val album: String? = null,
    /** HTTP(S) or content URI for the cover shown by the player and system UI. */
    val artworkUri: String? = null,
    /** Raw LRC/plain lyric text passed through MediaMetadata extras. */
    val lyrics: String? = null,
)
