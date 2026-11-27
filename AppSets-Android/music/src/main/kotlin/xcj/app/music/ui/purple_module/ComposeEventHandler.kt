package xcj.app.music.ui.purple_module

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import xcj.app.music.MusicRoutes
import xcj.app.music.ui.AudioPlaybackPage
import xcj.app.music.ui.MusicLibraryPage
import xcj.app.music.ui.OnlineMusicPage
import xcj.app.starter.test.ComposeEvent
import xcj.app.starter.test.NaviHostParams

/**
 * Registers the music pages into the host NavHost through [ComposeEvent], so
 * the app module does not need to know about music destinations.
 */
class ComposeEventHandler {

    fun handleEvent(event: ComposeEvent) {
        if (event.eventType != ComposeEvent.EVENT_NAVI_HOST_FORMED) {
            return
        }
        val params = event.eventParams as? NaviHostParams ?: return
        val navController = params.navController as? NavController ?: return
        val navGraphBuilder = params.navGraphBuilder as? NavGraphBuilder ?: return
        registerMusicPages(navController, navGraphBuilder)
    }

    private fun registerMusicPages(
        navController: NavController,
        navGraphBuilder: NavGraphBuilder,
    ) {
        navGraphBuilder.composable(MusicRoutes.LIBRARY) {
            MusicLibraryPage(
                onOpenAudioPlayer = {
                    navController.navigate(MusicRoutes.PLAYBACK)
                }
            )
        }
        navGraphBuilder.composable(MusicRoutes.ONLINE) {
            OnlineMusicPage(
                onBackClick = navController::navigateUp,
                onOpenAudioPlayer = {
                    navController.navigate(MusicRoutes.PLAYBACK)
                }
            )
        }
        navGraphBuilder.composable(MusicRoutes.PLAYBACK) {
            AudioPlaybackPage(
                onBackClick = navController::navigateUp
            )
        }
    }
}
