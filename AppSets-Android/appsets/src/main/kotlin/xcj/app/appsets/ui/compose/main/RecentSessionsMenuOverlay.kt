package xcj.app.appsets.ui.compose.main

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import xcj.app.appsets.ui.compose.custom_component.AnyImage
import xcj.app.appsets.ui.compose.custom_component.VerticalOverscrollBox2
import xcj.app.appsets.ui.compose.custom_component.glassPopupSurface
import xcj.app.compose_share.components.HAZE_KEY_OF_MAIN
import xcj.app.compose_share.components.rememberHazeStateOf

data class RecentSessionMenuItem(
    val id: String,
    val avatar: Any?,
    val name: String,
    val subtitle: String,
    val isCurrent: Boolean,
    val onClick: () -> Unit,
)

class RecentSessionsMenuState {
    var visible by mutableStateOf(false)
        private set

    var items by mutableStateOf<List<RecentSessionMenuItem>>(emptyList())
        private set

    var anchorCenter by mutableStateOf<Offset?>(null)
        private set

    fun show(items: List<RecentSessionMenuItem>, anchorCenter: Offset) {
        this.items = items
        this.anchorCenter = anchorCenter
        this.visible = true
    }

    fun dismiss() {
        visible = false
    }
}

interface RecentSessionsMenuHandler {
    fun open(items: List<RecentSessionMenuItem>, anchorCenter: Offset)
}

val LocalRecentSessionsMenuHandler = staticCompositionLocalOf<RecentSessionsMenuHandler?> { null }

@Composable
fun RecentSessionsMenuOverlay(state: RecentSessionsMenuState) {
    var present by remember { mutableStateOf(state.visible) }
    var contentVisible by remember { mutableStateOf(false) }
    var cardBounds by remember { mutableStateOf<Rect?>(null) }

    LaunchedEffect(state.visible) {
        if (state.visible) {
            present = true
            delay(16)
            contentVisible = true
        } else if (present) {
            contentVisible = false
            delay(GLASS_POPUP_EXIT_DELAY_MS)
            present = false
        }
    }

    if (!present) {
        return
    }

    val colorScheme = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(24.dp)
    val itemShape = RoundedCornerShape(16.dp)
    val hazeState = rememberHazeStateOf(HAZE_KEY_OF_MAIN)
    val scrimInteraction = remember { MutableInteractionSource() }
    val navigationBarBottom = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    val popupProgress by animateFloatAsState(
        targetValue = if (contentVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (contentVisible) {
                GLASS_POPUP_ENTER_MS
            } else {
                GLASS_POPUP_EXIT_MS
            },
            easing = if (contentVisible) GlassPopupEnterEasing else GlassPopupExitEasing
        ),
        label = "recent_sessions_popup_progress"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = popupProgress
                }
                .background(Color.Black.copy(alpha = 0.08f))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = state::dismiss
                )
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 12.dp,
                    bottom = navigationBarBottom + 76.dp
                )
        ) {
            Box(
                modifier = Modifier.onGloballyPositioned {
                    cardBounds = it.boundsInRoot()
                }
            ) {
                Box(
                    modifier = Modifier.graphicsLayer {
                        val progress = popupProgress
                        val bounds = cardBounds
                        if (bounds != null) {
                            val anchor = state.anchorCenter ?: bounds.center
                            translationX =
                                (1f - progress) * (anchor.x - bounds.center.x)
                            translationY =
                                (1f - progress) * (anchor.y - bounds.bottom)
                            val scale = 0.12f + 0.88f * progress
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0.5f, 1f)
                            alpha = progress
                        } else {
                            alpha = 0f
                        }
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .width(240.dp)
                            .heightIn(max = 360.dp)
                            .glassPopupSurface(cardShape, hazeState)
                    ) {
                        VerticalOverscrollBox2(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(8.dp)
                            ) {
                                state.items.forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(itemShape)
                                            .background(
                                                color = if (item.isCurrent) {
                                                    colorScheme.onSurface.copy(alpha = 0.08f)
                                                } else {
                                                    Color.Transparent
                                                },
                                                shape = itemShape
                                            )
                                            .clickable {
                                                state.dismiss()
                                                item.onClick()
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        AnyImage(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape),
                                            model = item.avatar,
                                            error = item.name
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.name,
                                                fontSize = 13.sp,
                                                fontWeight = if (item.isCurrent) {
                                                    FontWeight.SemiBold
                                                } else {
                                                    FontWeight.Normal
                                                },
                                                color = colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = item.subtitle,
                                                fontSize = 10.sp,
                                                color = colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (item.isCurrent) {
                                            Text(
                                                text = "Current",
                                                fontSize = 10.sp,
                                                color = colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
