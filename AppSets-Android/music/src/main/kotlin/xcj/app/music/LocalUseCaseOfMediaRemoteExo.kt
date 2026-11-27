package xcj.app.music

import androidx.compose.runtime.staticCompositionLocalOf
import xcj.app.music.playback.MediaRemoteExoUseCase

val LocalUseCaseOfMediaRemoteExo =
    staticCompositionLocalOf<MediaRemoteExoUseCase> { error("No MediaRemoteExoUseCase provided") }
