package xcj.app.compose_share.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import dev.chrisbanes.haze.HazeState
import xcj.app.compose_share.usecase.ComposeDynamicUseCase

val LocalVisibilityComposeStateProvider =
    staticCompositionLocalOf<VisibilityComposeStateProvider> { error("No AnyStateProvider provided") }

val LocalUseCaseOfComposeDynamic =
    staticCompositionLocalOf<ComposeDynamicUseCase> { error("No ComposeDynamicUseCase provided") }

val LocalHazedStateMap =
    staticCompositionLocalOf<MutableMap<String, HazeState?>> { hashMapOf() }

const val HAZE_KEY_OF_MAIN = "MainHazeState"
const val HAZE_KEY_OF_PAGE = "PageHazeState"

/**
 * Reads one haze state from the shared map without subscribing the caller to
 * every other key. Reading the map directly re-composes the caller whenever any
 * page adds or removes its haze state, which used to force the main nav host,
 * navigation bar and floating windows to recompose on every page transition.
 */
@Composable
fun rememberHazeStateOf(key: String): HazeState? {
    val hazeStateMap = LocalHazedStateMap.current
    return remember(hazeStateMap, key) {
        derivedStateOf { hazeStateMap[key] }
    }.value
}

val mainHazeState: HazeState?
    @Composable
    get() = LocalHazedStateMap.current[HAZE_KEY_OF_MAIN]

val pageHazeState: HazeState?
    @Composable
    get() = LocalHazedStateMap.current[HAZE_KEY_OF_PAGE]