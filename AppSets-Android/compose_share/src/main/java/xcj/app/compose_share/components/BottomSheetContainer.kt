package xcj.app.compose_share.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import xcj.app.compose_share.ui.viewmodel.VisibilityComposeStateViewModel.Companion.bottomSheetState

/**
 * Kept under its historical name because every screen still publishes content
 * through [BottomSheetVisibilityComposeState]. The presentation is now a centered
 * dialog rather than a bottom sheet.
 */
@Composable
fun BottomSheetContainer(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val visibilityComposeStateProvider = LocalVisibilityComposeStateProvider.current
    val bottomSheetState = visibilityComposeStateProvider.bottomSheetState()
    val bottomSheetVisibilityComposeState =
        bottomSheetState as BottomSheetVisibilityComposeState
    val sheetProperties = bottomSheetVisibilityComposeState.bottomSheetProperties
    val isShow = bottomSheetState.isShow

    // Keep the same ComposeView while the dialog is visible, and keep the last
    // one during the exit animation so the content can actually fade out.
    val liveContentView = if (isShow) {
        remember(isShow) { bottomSheetState.getContent(context) }
    } else {
        null
    }
    var lastContentView by remember { mutableStateOf<ComposeView?>(null) }
    LaunchedEffect(isShow, liveContentView) {
        if (isShow && liveContentView != null) {
            lastContentView = liveContentView
        }
    }
    val contentView = liveContentView ?: lastContentView

    CenteredDialogContainer(
        visible = isShow,
        onDismissRequest = {
            // Keep the content until the exit animation finishes.
            bottomSheetState.hide()
            bottomSheetVisibilityComposeState.resetIfNeeded()
        },
        dismissOnBackPress = sheetProperties.shouldDismissOnBackPress,
        dismissOnClickOutside = sheetProperties.shouldDismissOnClickOutside,
        onExitFinished = {
            bottomSheetState.removeContent()
            lastContentView = null
        },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.fillMaxWidth()
        ) {
            contentView?.Content()
        }
    }
}
