package xcj.app.appsets.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Runtime state for the draggable floating log window.
 */
object LogOverlaySettings {

    var visible by mutableStateOf(false)
}
