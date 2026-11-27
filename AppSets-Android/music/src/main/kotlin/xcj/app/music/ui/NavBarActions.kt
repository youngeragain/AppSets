package xcj.app.music.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import xcj.app.compose_share.components.LocalNavigationBarVisibleState

@Composable
fun ShowNavBar(key: Any? = Unit) {
    val visibleState = LocalNavigationBarVisibleState.current
    LaunchedEffect(key1 = key) {
        visibleState.value = true
    }
}

@Composable
fun HideNavBar(key: Any? = Unit) {
    val visibleState = LocalNavigationBarVisibleState.current
    LaunchedEffect(key1 = key) {
        visibleState.value = false
    }
}
