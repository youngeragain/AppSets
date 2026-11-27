package xcj.app.music.ui

import androidx.compose.runtime.Composable

/**
 * Music tab home.
 *
 * The library is search-first: no local music list, no online recommendation
 * section and no large hero title. The search field is the first content on the
 * page and results are rendered inline below it.
 */
@Composable
fun MusicLibraryPage(
    onOpenAudioPlayer: () -> Unit,
) {
    OnlineMusicPage(
        onBackClick = {},
        onOpenAudioPlayer = onOpenAudioPlayer,
        embeddedInLibrary = true,
    )
}
