package xcj.app.appsets.ui.compose.main

import androidx.compose.animation.core.CubicBezierEasing

internal const val GLASS_POPUP_ENTER_MS = 220
internal const val GLASS_POPUP_EXIT_MS = 160
internal const val GLASS_POPUP_EXIT_DELAY_MS = 180L

internal val GlassPopupEnterEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
internal val GlassPopupExitEasing = CubicBezierEasing(0.7f, 0f, 0.84f, 0f)
