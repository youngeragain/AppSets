@file:kotlin.OptIn(ExperimentalSharedTransitionApi::class)

package xcj.app.appsets.ui.compose.main

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import xcj.app.appsets.im.Bio
import xcj.app.appsets.ui.compose.LocalUseCaseOfConversation
import xcj.app.appsets.ui.compose.LocalUseCaseOfNavigation
import xcj.app.appsets.ui.compose.LocalUseCaseOfScreen
import xcj.app.appsets.ui.compose.PageRouteNames
import xcj.app.appsets.ui.compose.custom_component.ImageButtonComponent
import xcj.app.appsets.ui.compose.search.NavigationSearchBar
import xcj.app.appsets.ui.compose.search.NavigationSearchBarUsersSpace
import xcj.app.appsets.ui.model.TabAction
import xcj.app.appsets.ui.model.TabItem
import xcj.app.appsets.usecase.NavigationUseCase
import xcj.app.compose_share.components.DesignHDivider
import xcj.app.compose_share.components.HAZE_KEY_OF_MAIN
import xcj.app.compose_share.components.HorizontalOverscrollBox2
import xcj.app.compose_share.components.rememberHazeStateOf
import xcj.app.compose_share.modifier.hazeEffectIfAvailable
import xcj.app.music.LocalUseCaseOfMediaRemoteExo
import xcj.app.music.playback.MediaRemoteExoUseCase
import xcj.app.music.ui.AudioArtwork
import kotlin.math.roundToInt

private const val TAG = "NavigationBar"

/** Avoid stretching the search input into a very wide bar in landscape. */
private val SEARCH_BAR_MAX_WIDTH = 420.dp

@Composable
fun NavigationBar(
    modifier: Modifier = Modifier,
    visible: Boolean,
    enable: Boolean,
    inSearchMode: Boolean,
    tabItems: List<TabItem>,
    onTabClick: (TabItem, TabAction?) -> Unit,
    onBackClick: () -> Unit,
    onInputContent: (String) -> Unit,
    onSearchBarClick: () -> Unit,
    onBioClick: (Bio?) -> Unit,
    onAudioPillClick: () -> Unit,
) {
    AnimatedVisibility(
        modifier = modifier,
        visible = visible,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it + it / 20 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it + it / 20 }),
    ) {
        StandardNavigationBar(
            enable = enable,
            hostVisible = visible,
            inSearchMode = inSearchMode,
            tabItems = tabItems,
            onBackClick = onBackClick,
            onInputContent = onInputContent,
            onTabClick = onTabClick,
            onSearchBarClick = onSearchBarClick,
            onBioClick = onBioClick,
            onAudioPillClick = onAudioPillClick
        )
    }
}

@Composable
private fun StandardNavigationBar(
    modifier: Modifier = Modifier,
    enable: Boolean,
    hostVisible: Boolean,
    inSearchMode: Boolean,
    tabItems: List<TabItem>,
    onTabClick: (TabItem, TabAction?) -> Unit,
    onBackClick: () -> Unit,
    onInputContent: (String) -> Unit,
    onSearchBarClick: () -> Unit,
    onBioClick: (Bio?) -> Unit,
    onAudioPillClick: () -> Unit,
) {
    val mediaRemoteExoUseCase = LocalUseCaseOfMediaRemoteExo.current
    val navigationUseCase = LocalUseCaseOfNavigation.current
    val currentRoute by navigationUseCase.currentRouteState
    val audioPlayerState by mediaRemoteExoUseCase.audioPlayerState
    // The full player owns its controls. Everywhere else the nav-bar audio pill
    // is the only compact playback surface.
    val hideAudioNavChrome = currentRoute == PageRouteNames.AudioPlaybackPage
    val showAudioPill = !inSearchMode &&
            !hideAudioNavChrome &&
            audioPlayerState.id != MediaRemoteExoUseCase.DEFAULT_EMPTY_UUID
    val hazeState = rememberHazeStateOf(HAZE_KEY_OF_MAIN)
    val modifierOverride = if (inSearchMode) {
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    } else {
        modifier
            .hazeEffectIfAvailable(hazeState, RectangleShape)
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    }
    Column(
        modifier = modifierOverride
    )
    {
        if (!inSearchMode) {
            DesignHDivider()
            Spacer(modifier = Modifier.height(6.dp))
        }
        val scrollState = rememberScrollState()
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Keep one single row in both modes so the morph never overlaps
            // two different navigation layouts.
            val viewportWidth = maxWidth
            val rowContentWidth = viewportWidth - 16.dp
            // The width is animated inside NavigationSearchBar so the rest of
            // the navigation bar is not recomposed on every animation frame.
            // The glass avatar frame matches the 42dp tab buttons.
            val searchBarExpandedWidth = (rowContentWidth - 8.dp - 42.dp - 16.dp)
                .coerceAtMost(SEARCH_BAR_MAX_WIDTH)
                .coerceAtLeast(0.dp)
            val searchBarTargetWidth = when {
                inSearchMode -> searchBarExpandedWidth
                showAudioPill -> 42.dp
                else -> 88.dp
            }
            HorizontalOverscrollBox2(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        // Keep the row height stable between normal and search
                        // modes so the avatar does not jump vertically.
                        .heightIn(min = 56.dp)
                        // Always scrollable: if the tabs, pill, search and avatar
                        // cannot fit, the row can be swiped instead of squeezing
                        // the avatar. When they do fit, the min width keeps the
                        // whole group centered.
                        .horizontalScroll(scrollState)
                        .widthIn(min = viewportWidth)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    // Center the whole navigation bar instead of anchoring it
                    // to the trailing edge.
                    horizontalArrangement = Arrangement.Center
                ) {
                    // Collapse the tabs in step with the search bar. The tab
                    // content keeps its measured width and is revealed from
                    // the left, so the bar appears to push the tabs aside
                    // instead of the tabs flashing in or out.
                    AnimatedTabRow(expanded = !inSearchMode) {
                        Row(
                            modifier = Modifier.padding(end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            tabItems.forEach { tabItem ->
                                TabItemContainer(
                                    modifier = Modifier,
                                    hostVisible = hostVisible,
                                    tabItem = tabItem,
                                    onTabClick = onTabClick
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showAudioPill,
                        enter = fadeIn(tween(200)) +
                                expandHorizontally(
                                    animationSpec = tween(
                                        durationMillis = 280,
                                        easing = FastOutSlowInEasing
                                    ),
                                    expandFrom = Alignment.End
                                ),
                        exit = fadeOut(tween(200)) +
                                shrinkHorizontally(
                                    animationSpec = tween(
                                        durationMillis = 280,
                                        easing = FastOutSlowInEasing
                                    ),
                                    shrinkTowards = Alignment.End
                                )
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AudioNavPill(
                                title = audioPlayerState.title.ifBlank {
                                    stringResource(xcj.app.appsets.R.string.audio)
                                },
                                metadata = audioPlayerState.mediaMetadata,
                                progress = audioPlayerState.progress,
                                isPlaying = audioPlayerState.isPlaying,
                                onClick = onAudioPillClick
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                    }

                    NavigationSearchBar(
                        targetWidth = searchBarTargetWidth,
                        expandedWidth = searchBarExpandedWidth,
                        enable = enable,
                        inSearchMode = inSearchMode,
                        compact = showAudioPill,
                        onBackClick = onBackClick,
                        onInputContent = onInputContent,
                        onSearchBarClick = onSearchBarClick
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    // Keep the avatar outside the width-animated search subtree so
                    // it is not recomposed/reloaded on every animation frame.
                    NavigationSearchBarUsersSpace(onBioClick = onBioClick)
                }
            }
        }
    }
}


/**
 * Reveals or hides [content] by animating the slot width while keeping the
 * content measured at its full size. Matching the search bar's timing makes
 * the two surfaces move as one; the avatar never has to move because the row
 * is anchored to the trailing edge.
 */
@Composable
private fun AnimatedTabRow(
    expanded: Boolean,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(if (expanded) 1f else 0f) }
    LaunchedEffect(expanded) {
        progress.animateTo(
            targetValue = if (expanded) 1f else 0f,
            animationSpec = tween(
                durationMillis = 220,
                easing = FastOutSlowInEasing
            )
        )
    }
    Layout(
        content = {
            // Fade the tabs while they collapse so a partially clipped tab pill
            // never lingers as a sliver next to the expanding search bar.
            Box(modifier = Modifier.graphicsLayer { alpha = progress.value }) {
                content()
            }
        },
        modifier = Modifier.clipToBounds()
    ) { measurables, constraints ->
        val placeable = measurables.first().measure(constraints)
        val width = (placeable.width * progress.value)
            .roundToInt()
            .coerceIn(0, placeable.width)
        layout(width, placeable.height) {
            // Keep the leading edge fixed and let the trailing edge slide
            // under the expanding search bar.
            placeable.place(0, 0)
        }
    }
}

@Composable
private fun AudioNavPill(
    title: String,
    metadata: MediaMetadata?,
    progress: Float,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val fillFraction = progress.coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .width(104.dp)
            .height(42.dp)
            .clip(CircleShape)
            .background(colorScheme.surfaceVariant.copy(alpha = 0.55f), CircleShape)
            .border(1.dp, colorScheme.outline.copy(alpha = 0.35f), CircleShape)
            .clickable(onClick = onClick)
    ) {
        // Playback progress is expressed as a background fill, not a thin line.
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(fillFraction)
                .background(colorScheme.onSurfaceVariant.copy(alpha = 0.10f))
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            AudioArtwork(
                metadata = metadata,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colorScheme.onSurfaceVariant.copy(alpha = 0.12f)),
                fallback = {
                    Icon(
                        modifier = Modifier.size(16.dp),
                        painter = painterResource(
                            xcj.app.compose_share.R.drawable.ic_audiotrack_24
                        ),
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant
                    )
                }
            )
            Text(
                modifier = Modifier.weight(1f),
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface
            )
            if (isPlaying) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .background(colorScheme.onSurfaceVariant, CircleShape)
                )
            }
        }
    }
}


@Composable
private fun TabItemContainer(
    modifier: Modifier = Modifier,
    hostVisible: Boolean,
    tabItem: TabItem,
    hideActions: Boolean = false,
    onTabClick: (TabItem, TabAction?) -> Unit,
) {
    //TODO bug
    val itemIsSelectOverride = tabItem.isSelect
    Row(
        modifier = modifier.animateContentSize(
            animationSpec = tween(
                durationMillis = 280,
                easing = FastOutSlowInEasing
            )
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tabItem.isShow()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Balance the selected indicator / bottom placeholder so the
                // tab icon center matches the search pill and avatar center.
                Spacer(modifier = Modifier.height(4.dp))
                TabItemMain(
                    tabItem = tabItem,
                    onTabClick = onTabClick
                )
                if (!tabItem.isSelect) {
                    Spacer(modifier = Modifier.height(4.dp))
                } else {
                    Spacer(modifier = Modifier.height(2.dp))
                    Spacer(
                        modifier = Modifier
                            .width(8.dp)
                            .height(2.dp)
                            .background(
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                RoundedCornerShape(1.dp)
                            )
                    )
                }
            }
        }

        if (itemIsSelectOverride && !hideActions && !tabItem.actions.isNullOrEmpty()) {
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.animateContentSize(
                        animationSpec = tween(
                            durationMillis = 280,
                            easing = FastOutSlowInEasing
                        )
                    ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tabItem.actions?.forEach { tabAction ->
                        if (tabAction.isShow()) {
                            TabItemAction(
                                tabItem = tabItem,
                                tabAction = tabAction,
                                onTabClick = onTabClick
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TabItemAction(
    modifier: Modifier = Modifier,
    tabItem: TabItem,
    tabAction: TabAction,
    onTabClick: (TabItem, TabAction?) -> Unit,
) {
    val conversationUseCase = LocalUseCaseOfConversation.current
    val screenUseCase = LocalUseCaseOfScreen.current
    when (tabItem.routeName) {
        PageRouteNames.ConversationOverviewPage if tabAction.action == TabAction.ACTION_ADD
            -> {
            val iconRotationState by animateFloatAsState(
                targetValue = if (conversationUseCase.isShowActions.value) {
                    135f
                } else {
                    0f
                },
                label = "conversation_overview_add_button_animate"
            )
            ImageButtonComponent(
                uri = tabAction.icon,
                resRotate = iconRotationState,
                glass = true,
                onClick = {
                    onTabClick(tabItem, tabAction)
                }
            )
        }

        PageRouteNames.OutSidePage if tabAction.action == TabAction.ACTION_REFRESH
            -> {
            val iconRotationState by animateFloatAsState(
                targetValue = if (screenUseCase.systemScreensLoadContainer.isRequesting.value) {
                    135f
                } else {
                    0f
                },
                label = "outside_refresh_button_animate_state"
            )
            ImageButtonComponent(
                uri = tabAction.icon,
                resRotate = iconRotationState,
                useImage = false,
                glass = true,
                onClick = {
                    onTabClick(tabItem, tabAction)
                }
            )
        }

        else -> {
            ImageButtonComponent(
                uri = tabAction.icon,
                useImage = tabAction.action == TabAction.ACTION_ADD,
                glass = true,
                onClick = {
                    onTabClick(tabItem, tabAction)
                }
            )
        }
    }
}

@Composable
private fun TabItemMain(
    tabItem: TabItem,
    onTabClick: (TabItem, TabAction?) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (tabItem is TabItem.SampleTabItem) {
            ImageButtonComponent(
                uri = tabItem.icon,
                useImage = false,
                glass = true,
                selected = tabItem.isSelect,
                onClick = {
                    onTabClick(tabItem, null)
                }
            )
        } else if (tabItem is TabItem.PlaybackTabItem) {
            val infiniteTransition =
                rememberInfiniteTransition(label = "playback_tab_infinite_transition")
            val rotation = infiniteTransition.animateFloat(
                initialValue = 0f, targetValue = 360f, animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 2000
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "playback_tab_animate"
            )
            ImageButtonComponent(
                uri = tabItem.icon,
                useImage = false,
                resRotate = rotation.value,
                glass = true,
                selected = tabItem.isSelect,
                onClick = {
                    onTabClick(tabItem, null)
                }
            )
        }
    }
}

@Preview
@UnstableApi
@Composable
fun NavigationBarPreview() {
    val navigationUseCase = remember {
        NavigationUseCase().apply {
            initTabItems()
        }
    }
    NavigationBar(
        visible = true,
        enable = true,
        inSearchMode = false,
        tabItems = navigationUseCase.barTabItems.value,
        onTabClick = { tab, tabAction -> },
        onBackClick = {},
        onInputContent = {},
        onSearchBarClick = {},
        onBioClick = {},
        onAudioPillClick = {}
    )
}
