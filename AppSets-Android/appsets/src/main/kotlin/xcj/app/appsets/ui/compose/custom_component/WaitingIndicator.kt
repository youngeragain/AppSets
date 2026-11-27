package xcj.app.appsets.ui.compose.custom_component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Shared waiting animation used by processing dialogs.
 *
 * Uses Material3's animated [LoadingIndicator] instead of the app logo so that
 * the animation itself communicates that work is in progress.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WaitingIndicator(
    text: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LoadingIndicator(
            modifier = Modifier.size(44.dp),
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * In-page waiting overlay without a card background or shadow.
 *
 * The caller blurs its page content with [waitingBlur] while this overlay is
 * visible, leaving only the animated indicator and status text sharp.
 */
@Composable
fun WaitingOverlay(
    visible: Boolean,
    text: String,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(140)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            WaitingIndicator(
                modifier = Modifier.padding(28.dp),
                text = text
            )
        }
    }
}

/**
 * Applies an animated background blur while [visible] is true.
 *
 * Used by page content that sits behind [WaitingOverlay].
 */
@Composable
fun Modifier.waitingBlur(visible: Boolean): Modifier {
    val radius by animateFloatAsState(
        targetValue = if (visible) 24f else 0f,
        animationSpec = tween(220),
        label = "waitingBlur"
    )
    return this.graphicsLayer {
        if (radius > 0.01f) {
            renderEffect = BlurEffect(radius, radius)
        }
    }
}
