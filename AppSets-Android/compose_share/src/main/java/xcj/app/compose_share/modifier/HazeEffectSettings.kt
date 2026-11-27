package xcj.app.compose_share.modifier

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class HazeEffectType {
    GLASS,
    BLUR,
}

/**
 * Shared runtime settings for Haze effects.
 *
 * The values are persisted by the AppSets module settings and exposed as Compose
 * state so that changing them immediately updates every haze surface.
 */
object HazeEffectSettings {

    var effectType by mutableStateOf(HazeEffectType.GLASS)

    /**
     * Normalized strength in `0f..1f`.
     */
    var intensity by mutableFloatStateOf(0.6f)
}
