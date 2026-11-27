package xcj.app.compose_share.components

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Shared navigation-bar visibility state. Feature modules can show/hide the
 * host navigation bar without depending on the app module that owns the bar.
 */
val LocalNavigationBarVisibleState: ProvidableCompositionLocal<MutableState<Boolean>> =
    staticCompositionLocalOf { mutableStateOf(true) }

/**
 * Lets feature modules publish a playable audio item into the host's mini
 * player surface (the start page audio card) without referencing host models.
 */
interface AudioNowSpaceContentSink {
    fun setAudioContent(uriString: String)
}

val LocalAudioNowSpaceContentSink =
    staticCompositionLocalOf<AudioNowSpaceContentSink?> { null }
