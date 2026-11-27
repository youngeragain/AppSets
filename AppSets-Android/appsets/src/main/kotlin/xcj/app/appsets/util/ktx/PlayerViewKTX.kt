package xcj.app.appsets.util.ktx

import android.view.View
import android.view.ViewGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerControlView
import androidx.media3.ui.PlayerView

/**
 * Removes selected child views from the Media3 controller.
 *
 * Uses the public controller id instead of reflecting into PlayerView's private
 * fields.
 */
@UnstableApi
fun PlayerView.removeControllerViewFor(vararg ids: Int) {
    val controlView = findViewById<PlayerControlView>(
        androidx.media3.ui.R.id.exo_controller
    ) ?: return
    ids.forEach { id ->
        controlView.findViewById<View>(id)?.let { view ->
            (view.parent as? ViewGroup)?.removeView(view)
        }
    }
}
