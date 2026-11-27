@file:OptIn(dev.chrisbanes.haze.ExperimentalHazeApi::class)

package xcj.app.compose_share.modifier

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeSourceSelection
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.RefractionProfile
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.glass.material3.material3
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import xcj.app.starter.android.ProjectConstants

private const val TAG = "HazeModifier"

/**
 * Default corner radius used when the caller does not provide a [Shape] which can be
 * expressed as a [RoundedCornerShape]. Glass needs the actual outline to render the
 * refraction/rim at the correct place.
 */
private val DefaultGlassShape = RoundedCornerShape(20.dp)

@Composable
fun rememberHazeStateIfAvailable(): HazeState? {
    if (LocalInspectionMode.current || ProjectConstants.IS_IN_ANDROID_STUDIO_PREVIEW) {
        return null
    }
    val hazeState = rememberHazeState()
    return hazeState
}


fun Modifier.hazeSourceIfAvailable(
    state: HazeState?,
    zIndex: Float = 0f,
    key: Any? = null,
): Modifier {
    if (state == null) {
        return this
    }
    return hazeSource(state, zIndex, key)
}

/**
 * Applies the currently selected Haze effect.
 *
 * Glass keeps refraction/edge highlights, while blur produces a classic gaussian
 * blur. Both honor [HazeEffectSettings.intensity].
 *
 * @param shape the outline of the glass surface. Pass the same shape used by `clip` so
 * the refraction edge follows the visible contour. Circular and Material 3 shapes can
 * be passed directly. Blur does not need the shape.
 */
@Composable
fun Modifier.hazeEffectIfAvailable(
    state: HazeState?,
    shape: Shape = DefaultGlassShape,
): Modifier {
    if (state == null) {
        return this
    }
    val input = HazeInput.Sources(
        state = state,
        selection = HazeSourceSelection.All
    )
    return when (HazeEffectSettings.effectType) {
        HazeEffectType.BLUR -> hazeBlur(
            input = input,
            style = rememberHazeBlurStyle()
        )

        HazeEffectType.GLASS -> hazeGlass(
            input = input,
            style = rememberLiquidGlassStyle(shape)
        )
    }
}

/**
 * Builds a liquid-glass style based on [GlassStyle.clear], Material 3's surface
 * color and an intensity-controlled optical configuration.
 */
@Composable
fun rememberLiquidGlassStyle(
    shape: Shape = DefaultGlassShape,
): GlassStyle {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val glassShape = shape.asGlassShape()
    val strength = HazeEffectSettings.intensity.coerceIn(0f, 1f)
    val baseStyle = GlassStyle.clear
        .material3(
            containerColor = surfaceColor.copy(alpha = 0.01f + 0.03f * strength),
            tint = surfaceColor.copy(alpha = 0.02f + 0.05f * strength)
        )
    return baseStyle.then {
        shape(glassShape)
        // Keep displacement moderate. Large values on compact controls (the nav
        // bar buttons, chips, etc.) produce a visually broken "wobbly" edge.
        optics {
            copy(
                refractionStrength = 0.35f + 0.35f * strength,
                refractionHeightFraction = 0.16f + 0.10f * strength,
                refractionDisplacement = (6 + 20 * strength).dp,
                depth = OpticalSizeValue.Fixed(0.20f + 0.35f * strength),
                blurRadius = OpticalSizeValue.Fixed((8 + 14 * strength).dp),
                refractionFoldStrength = 0.15f + 0.25f * strength,
                refractionDetailIntensity = 0.20f + 0.30f * strength,
                refractionProfile = RefractionProfile.Edge(20.dp)
            )
        }
        // Just a hint of dispersion; too much reads as a rainbow artifact.
        chromaticAberrationStrength(0.02f + 0.06f * strength)
        specularIntensity(0.30f + 0.40f * strength)
        ambientResponse(0.15f + 0.25f * strength)
        edgeSoftness(1.dp)
        alpha(0.65f + 0.25f * strength)
    }
}

@Composable
private fun rememberHazeBlurStyle(): HazeBlurStyle {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val strength = HazeEffectSettings.intensity.coerceIn(0f, 1f)
    return remember(surfaceColor, strength) {
        HazeBlurStyle {
            blurRadius((4 + 24 * strength).dp)
            // Noise is not useful for a clean frosted-glass background.
            noiseFactor(0f)
            alpha(0.90f + 0.10f * strength)
            colorEffects(
                listOf(
                    HazeColorEffect.tint(
                        surfaceColor.copy(alpha = 0.10f + 0.12f * strength)
                    )
                )
            )
        }
    }
}

private fun Shape.asGlassShape(): RoundedCornerShape {
    return when (this) {
        is RoundedCornerShape -> this
        RectangleShape -> RoundedCornerShape(0.dp)
        else -> DefaultGlassShape
    }
}
