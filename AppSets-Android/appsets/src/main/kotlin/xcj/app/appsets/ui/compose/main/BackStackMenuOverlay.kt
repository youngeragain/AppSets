package xcj.app.appsets.ui.compose.main

import android.content.Context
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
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
import xcj.app.appsets.ui.compose.PageRouteNames
import xcj.app.appsets.ui.compose.custom_component.glassPopupSurface
import xcj.app.compose_share.components.HAZE_KEY_OF_MAIN
import xcj.app.compose_share.components.VerticalOverscrollBox2
import xcj.app.compose_share.components.rememberHazeStateOf

data class BackStackMenuItem(
    val id: String,
    val title: String,
    val isCurrent: Boolean,
    val onClick: () -> Unit,
)

class BackStackMenuState {
    var visible by mutableStateOf(false)
        private set

    var items by mutableStateOf<List<BackStackMenuItem>>(emptyList())
        private set

    var selectedIndex by mutableStateOf(-1)
        private set

    var anchorCenter by mutableStateOf<Offset?>(null)
        private set

    fun show(items: List<BackStackMenuItem>, anchorCenter: Offset) {
        this.items = items
        this.anchorCenter = anchorCenter
        this.selectedIndex = items.indexOfFirst { it.isCurrent }.coerceAtLeast(0)
        this.visible = true
    }

    fun dismiss() {
        visible = false
        selectedIndex = -1
    }
}

@Composable
fun BackStackMenuOverlay(state: BackStackMenuState) {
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
    val shape = RoundedCornerShape(24.dp)
    val hazeState = rememberHazeStateOf(HAZE_KEY_OF_MAIN)
    val itemShape = RoundedCornerShape(16.dp)
    val scrimInteraction = remember { MutableInteractionSource() }
    val statusBarTop = WindowInsets.statusBarsIgnoringVisibility
        .asPaddingValues()
        .calculateTopPadding()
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
        label = "back_stack_popup_progress"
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
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = statusBarTop + 76.dp)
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
                            translationX = (1f - progress) * (anchor.x - bounds.center.x)
                            translationY = (1f - progress) * (anchor.y - bounds.top)
                            val scale = 0.12f + 0.88f * progress
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0.5f, 0f)
                            alpha = progress
                        } else {
                            alpha = 0f
                        }
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(min = 220.dp, max = 300.dp)
                            .heightIn(max = 420.dp)
                            .glassPopupSurface(shape, hazeState)
                    ) {
                        VerticalOverscrollBox2(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(8.dp)
                            ) {
                                state.items.forEachIndexed { index, item ->
                                    val selected = index == state.selectedIndex
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(itemShape)
                                            .background(
                                                color = if (selected) {
                                                    colorScheme.onSurface.copy(alpha = 0.10f)
                                                } else {
                                                    Color.Transparent
                                                },
                                                shape = itemShape
                                            )
                                            .clickable {
                                                state.dismiss()
                                                if (!item.isCurrent) {
                                                    item.onClick()
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = item.title,
                                            modifier = Modifier.weight(1f),
                                            fontSize = 14.sp,
                                            fontWeight = if (selected) {
                                                FontWeight.SemiBold
                                            } else {
                                                FontWeight.Normal
                                            },
                                            color = colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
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

fun backStackTitle(context: Context, route: String): String {
    if (route.isBlank()) {
        return "Page"
    }
    return when {
        route.startsWith(PageRouteNames.AppsCenterPage) ->
            context.getString(xcj.app.appsets.R.string.application)

        route.startsWith(PageRouteNames.OutSidePage) -> "Moments"
        route.startsWith(PageRouteNames.ScreenDetailsPage) -> "Moment details"
        route.startsWith(PageRouteNames.CreateScreenPage) ->
            context.getString(xcj.app.appsets.R.string.create_screen)

        route.startsWith(PageRouteNames.ScreenEditPage) -> "Edit moment"
        route.startsWith(PageRouteNames.ConversationOverviewPage) ->
            context.getString(xcj.app.appsets.R.string.conversation)

        route.startsWith(PageRouteNames.MusicLibraryPage) ->
            context.getString(xcj.app.appsets.R.string.music_library)

        route.startsWith(PageRouteNames.OnlineMusicPage) ->
            context.getString(xcj.app.music.R.string.online_music)

        route.startsWith(PageRouteNames.ConversationDetailsPage) ->
            context.getString(xcj.app.appsets.R.string.chat)

        route.startsWith(PageRouteNames.ConversationAIGCMarketPage) -> "AI market"
        route.startsWith(PageRouteNames.AIModelDetialsPage) -> "AI model"
        route.startsWith(PageRouteNames.SearchPage) ->
            context.getString(xcj.app.appsets.R.string.search)

        route.startsWith(PageRouteNames.SettingsPage) ->
            context.getString(xcj.app.appsets.R.string.settings)

        route.startsWith(PageRouteNames.LogPage) ->
            context.getString(xcj.app.appsets.R.string.logs)

        route.startsWith(PageRouteNames.AboutPage) ->
            context.getString(xcj.app.appsets.R.string.about)

        route.startsWith(PageRouteNames.PrivacyPage) -> "Privacy"
        route.startsWith(PageRouteNames.UserProfilePage) -> "Profile"
        route.startsWith(PageRouteNames.CreateGroupPage) ->
            context.getString(xcj.app.appsets.R.string.create_group)

        route.startsWith(PageRouteNames.GroupInfoPage) ->
            context.getString(xcj.app.appsets.R.string.group_information)

        route.startsWith(PageRouteNames.LoginPage) ->
            context.getString(xcj.app.appsets.R.string.login)

        route.startsWith(PageRouteNames.SignUpPage) ->
            context.getString(xcj.app.appsets.R.string.sign_up)

        route.startsWith(PageRouteNames.ToolsStartPage) ||
                route.startsWith(PageRouteNames.ToolsDetailsPage) ->
            context.getString(xcj.app.appsets.R.string.tools)

        route.startsWith(PageRouteNames.MediaPage) -> "Media"
        route.startsWith(PageRouteNames.AppDetailsPage) ->
            context.getString(xcj.app.appsets.R.string.application)

        route.startsWith(PageRouteNames.CreateAppPage) ->
            context.getString(xcj.app.appsets.R.string.create_application)

        else -> cleanedRouteTitle(route)
    }
}

private fun cleanedRouteTitle(route: String): String {
    return route.substringBefore("?")
        .substringAfterLast('/')
        .substringBefore('{')
        .removeSuffix("Page")
        .replace(Regex("([a-z0-9])([A-Z])"), "$1 $2")
        .ifBlank { route }
}
