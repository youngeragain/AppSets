package xcj.app.compose_share.components

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset

/**
 * Host-side controller for the back-stack page picker.
 *
 * [open] is called after the back button has been long-pressed and released.
 * [anchorCenter] is the back button's center in root coordinates; the popup uses
 * it as the origin for its open/close transition.
 */
interface BackStackMenuHandler {
    fun open(anchorCenter: Offset)
}

val LocalBackStackMenuHandler = staticCompositionLocalOf<BackStackMenuHandler?> { null }
