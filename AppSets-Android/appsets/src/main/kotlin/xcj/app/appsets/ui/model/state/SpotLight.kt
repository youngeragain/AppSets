package xcj.app.appsets.ui.model.state

import androidx.media3.common.MediaMetadata
import xcj.app.appsets.server.model.MicrosoftBingWallpaper
import xcj.app.starter.android.AppDefinition
import xcj.app.starter.android.ItemDefinition

sealed interface SpotLight {

    data class PinnedApp(
        val items: List<AppDefinition>
    ) : SpotLight

    data class RecommendedItem(
        val items: List<ItemDefinition>
    ) : SpotLight

    data class BingWallpaper(
        val items: List<MicrosoftBingWallpaper>
    ) : SpotLight

    data class WordOfTheDay(
        val items: List<Any>
    ) : SpotLight

    data class PopularSearch(
        val icon: Int,
        val title: String,
        val items: List<Any>
    ) : SpotLight

    data class VideoPlayer(
        val playId: String,
        val playbackState: Int? = null,
        val mediaMetadata: MediaMetadata? = null
    ) : SpotLight

}