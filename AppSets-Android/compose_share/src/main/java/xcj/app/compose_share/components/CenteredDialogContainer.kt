package xcj.app.compose_share.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centered replacement for bottom sheets. It shares the same liquid-glass surface
 * and content-change animation as the app's regular dialogs.
 */
@Composable
fun CenteredDialogContainer(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    maxWidth: Dp = 560.dp,
    maxHeightFraction: Float = 0.86f,
    shape: RoundedCornerShape = RoundedCornerShape(28.dp),
    onExitFinished: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    LiquidGlassDialog(
        visible = visible,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = shape,
        widthFraction = 0.92f,
        maxWidth = maxWidth,
        maxHeightFraction = maxHeightFraction,
        contentPadding = PaddingValues(0.dp),
        scrollable = false,
        dismissOnBackPress = dismissOnBackPress,
        dismissOnClickOutside = dismissOnClickOutside,
        onExitFinished = onExitFinished
    ) {
        content()
    }
}
