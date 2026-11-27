@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package xcj.app.appsets.ui.compose.conversation

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import xcj.app.appsets.account.LocalAccountManager
import xcj.app.appsets.im.Bio
import xcj.app.appsets.im.IMObj
import xcj.app.appsets.im.Session
import xcj.app.appsets.im.message.IMMessage
import xcj.app.appsets.im.message.SystemMessage
import xcj.app.appsets.im.model.FriendRequestFeedbackJson
import xcj.app.appsets.im.model.FriendRequestJson
import xcj.app.appsets.im.model.GroupJoinRequestFeedbackJson
import xcj.app.appsets.im.model.GroupRequestJson
import xcj.app.appsets.server.model.GroupInfo
import xcj.app.appsets.server.model.UserInfo
import xcj.app.appsets.ui.compose.LocalUseCaseOfConversation
import xcj.app.appsets.ui.compose.custom_component.AnyImage
import xcj.app.appsets.ui.compose.custom_component.ShowNavBar
import xcj.app.appsets.ui.compose.custom_component.VerticalOverscrollBox
import xcj.app.appsets.usecase.ConversationUseCase
import xcj.app.appsets.usecase.SessionState
import xcj.app.appsets.util.compose_state.ComposeStateUpdater
import xcj.app.compose_share.components.DesignVDivider
import xcj.app.compose_share.components.HAZE_KEY_OF_PAGE
import xcj.app.compose_share.components.LocalHazedStateMap
import xcj.app.compose_share.modifier.hazeEffectIfAvailable
import xcj.app.compose_share.modifier.hazeSourceIfAvailable
import xcj.app.compose_share.modifier.rememberHazeStateIfAvailable
import xcj.app.starter.android.util.PurpleLogger
import dev.chrisbanes.haze.HazeState

private const val TAG = "ConversationOverviewPage"

@Composable
fun ConversationOverviewPage(
    sessionState: SessionState,
    isShowActions: Boolean,
    onBioClick: (Bio) -> Unit,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
    onAddAIModelClick: () -> Unit,
    onAddFriendClick: () -> Unit,
    onAddGroupClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
    onConversionSessionClick: (Session) -> Unit,
    onSystemImMessageClick: (Session, IMMessage<*>) -> Unit,
    onUserRequestClick: (Boolean, Session, SystemMessage) -> Unit,
    onInputMoreAction: (String, ComposeStateUpdater<*>) -> Unit,
    onMoreClick: ((IMObj) -> Unit),
    onLandscapeBackClick: () -> Unit,
) {
    ShowNavBar()
    val configuration = LocalConfiguration.current
    if (configuration.orientation == Configuration.ORIENTATION_PORTRAIT) {
        ConversationOverviewPortrait(
            isShowActions = isShowActions,
            onAddAIModelClick = onAddAIModelClick,
            onAddFriendClick = onAddFriendClick,
            onAddGroupClick = onAddGroupClick,
            onCreateGroupClick = onCreateGroupClick,
            onConversionSessionClick = onConversionSessionClick,
            onSystemImMessageClick = onSystemImMessageClick,
            onBioClick = onBioClick,
            onUserRequestClick = onUserRequestClick
        )
    } else {
        ConversationOverviewLandscape(
            isShowActions = isShowActions,
            sessionState = sessionState,
            onAddAIModelClick = onAddAIModelClick,
            onAddFriendClick = onAddFriendClick,
            onAddGroupClick = onAddGroupClick,
            onCreateGroupClick = onCreateGroupClick,
            onConversionSessionClick = onConversionSessionClick,
            onSystemImMessageClick = onSystemImMessageClick,
            onBioClick = onBioClick,
            onImMessageContentClick = onImMessageContentClick,
            onUserRequestClick = onUserRequestClick,
            onInputMoreAction = onInputMoreAction,
            onMoreClick = onMoreClick,
            onBackClick = onLandscapeBackClick
        )
    }
}

@Composable
fun ConversationOverviewLandscape(
    modifier: Modifier = Modifier,
    sessionState: SessionState,
    isShowActions: Boolean,
    onAddAIModelClick: () -> Unit,
    onAddFriendClick: () -> Unit,
    onAddGroupClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
    onConversionSessionClick: (Session) -> Unit,
    onSystemImMessageClick: (Session, IMMessage<*>) -> Unit,
    onBioClick: (Bio) -> Unit,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
    onUserRequestClick: (Boolean, Session, SystemMessage) -> Unit,
    onInputMoreAction: (String, ComposeStateUpdater<*>) -> Unit,
    onMoreClick: ((IMObj) -> Unit),
    onBackClick: () -> Unit,
) {
    Row(modifier = modifier) {
        ConversationOverviewPortrait(
            modifier = Modifier.width(410.dp),
            isShowActions = isShowActions,
            onAddAIModelClick = onAddAIModelClick,
            onAddFriendClick = onAddFriendClick,
            onAddGroupClick = onAddGroupClick,
            onCreateGroupClick = onCreateGroupClick,
            onConversionSessionClick = onConversionSessionClick,
            onSystemImMessageClick = onSystemImMessageClick,
            onBioClick = onBioClick,
            onUserRequestClick = onUserRequestClick
        )
        DesignVDivider()
        ConversationDetailsPage(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            sessionState = sessionState,
            onBackClick = onBackClick,
            onBioClick = onBioClick,
            onImMessageContentClick = onImMessageContentClick,
            onMoreClick = onMoreClick,
            onInputMoreAction = onInputMoreAction,
        )
    }
}

@Composable
fun ConversationOverviewPortrait(
    modifier: Modifier = Modifier,
    isShowActions: Boolean,
    onAddAIModelClick: () -> Unit,
    onAddFriendClick: () -> Unit,
    onAddGroupClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
    onConversionSessionClick: (Session) -> Unit,
    onSystemImMessageClick: (Session, IMMessage<*>) -> Unit,
    onBioClick: (Bio) -> Unit,
    onUserRequestClick: (Boolean, Session, SystemMessage) -> Unit,
) {
    val tabTypes = remember {
        listOf(
            ConversationUseCase.AI,
            ConversationUseCase.USER,
            ConversationUseCase.GROUP,
            ConversationUseCase.SYSTEM,
        )
    }
    val conversationUseCase = LocalUseCaseOfConversation.current
    val pagerState =
        rememberPagerState(tabTypes.indexOf(conversationUseCase.currentTab.value)) { tabTypes.size }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage) {
        conversationUseCase.updateCurrentTab(tabTypes[pagerState.currentPage])
    }

    var overviewTabsBarSize by remember {
        mutableStateOf(IntSize.Zero)
    }
    val pageHazeState = rememberHazeStateIfAvailable()
    val hazeStateMap = LocalHazedStateMap.current
    DisposableEffect(pageHazeState) {
        hazeStateMap[HAZE_KEY_OF_PAGE] = pageHazeState
        onDispose {
            if (hazeStateMap[HAZE_KEY_OF_PAGE] === pageHazeState) {
                hazeStateMap.remove(HAZE_KEY_OF_PAGE)
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSourceIfAvailable(pageHazeState)
        ) {
            HorizontalPager(
                state = pagerState
            ) { index ->
                val tabType = tabTypes[index]
                val sessions = conversationUseCase.getSessionsByTab(tabType)
                when (tabType) {
                    ConversationUseCase.AI -> {
                        ConversationOverviewSessionsOfAI(
                            overviewTabsBarSize = overviewTabsBarSize,
                            tabType = tabType,
                            sessions = sessions,
                            onEmptyTipsClick = onAddAIModelClick,
                            onConversionSessionClick = onConversionSessionClick
                        )
                    }

                    ConversationUseCase.USER -> {
                        ConversationOverviewSessionsOfUser(
                            overviewTabsBarSize = overviewTabsBarSize,
                            tabType = tabType,
                            sessions = sessions,
                            onEmptyTipsClick = onAddFriendClick,
                            onConversionSessionClick = onConversionSessionClick
                        )
                    }

                    ConversationUseCase.GROUP -> {
                        ConversationOverviewSessionsOfGroup(
                            overviewTabsBarSize = overviewTabsBarSize,
                            tabType = tabType,
                            sessions = sessions,
                            onEmptyTipsClick = onAddGroupClick,
                            onConversionSessionClick = onConversionSessionClick
                        )
                    }

                    ConversationUseCase.SYSTEM -> {
                        ConversationOverviewSessionsOfSystem(
                            overviewTabsBarSize = overviewTabsBarSize,
                            tabType = tabType,
                            sessions = sessions,
                            onSystemImMessageClick = onSystemImMessageClick,
                            onBioClick = onBioClick,
                            onUserRequestClick = onUserRequestClick
                        )
                    }
                }
            }
        }

        ConversationOverviewTabs(
            hazeState = pageHazeState,
            modifier = Modifier.onSizeChanged {
                overviewTabsBarSize = it
            },
            tabTypes = tabTypes,
            pagerState = pagerState,
            isShowAddActions = isShowActions,
            onTabClick = { tab ->
                coroutineScope.launch {
                    pagerState.animateScrollToPage(tabTypes.indexOf(tab))
                }
            },
            onAddAIModelClick = onAddAIModelClick,
            onAddFriendClick = onAddFriendClick,
            onAddGroupClick = onAddGroupClick,
            onCreateGroupClick = onCreateGroupClick
        )
    }
}

@Composable
fun ConversationOverviewSessionsOfSystem(
    overviewTabsBarSize: IntSize,
    tabType: String,
    sessions: List<Session>,
    onSystemImMessageClick: (Session, IMMessage<*>) -> Unit,
    onBioClick: (Bio) -> Unit,
    onUserRequestClick: (Boolean, Session, SystemMessage) -> Unit,
) {
    val density = LocalDensity.current
    val hasMessages =
        sessions.firstOrNull { it.conversationState.messages.isNotEmpty() } != null
    VerticalOverscrollBox {
        if (!hasMessages) {
            Text(
                text = stringResource(getTabEmptyPromptText(tabType)),
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = with(density) {
                    overviewTabsBarSize.height.toDp()
                } + 12.dp, bottom = 98.dp)
            ) {
                itemsIndexed(
                    items = sessions,
                    key = { _, session -> session.id }
                ) { index, session ->
                    ConversationOverviewSystemImMessageItemComponent(
                        modifier = Modifier.animateItem(),
                        session = session,
                        onSystemImMessageClick = onSystemImMessageClick,
                        onBioClick = onBioClick,
                        onUserRequestClick = onUserRequestClick
                    )
                }
            }
        }
    }
}

@Composable
fun ConversationOverviewSessionsOfGroup(
    overviewTabsBarSize: IntSize,
    tabType: String,
    sessions: List<Session>,
    onEmptyTipsClick: () -> Unit,
    onConversionSessionClick: (Session) -> Unit,
) {
    val density = LocalDensity.current
    VerticalOverscrollBox {
        if (sessions.isEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(getTabEmptyPromptText(tabType)),
                    fontSize = 12.sp,
                )

                OutlinedButton(
                    onClick = onEmptyTipsClick,
                    shape = CircleShape,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.26f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(
                        text = stringResource(xcj.app.appsets.R.string.add),
                        fontSize = 12.sp,
                    )
                }
            }

        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = with(density) {
                    overviewTabsBarSize.height.toDp()
                } + 12.dp, bottom = 98.dp)
            ) {
                itemsIndexed(
                    items = sessions,
                    key = { _, session -> session.id }
                ) { index, session ->
                    ConversationOverviewSimpleItemComponent(
                        modifier = Modifier.animateItem(),
                        currentTabType = tabType,
                        session = session,
                        onConversionSessionClick = onConversionSessionClick
                    )
                }
            }
        }
    }
}

@Composable
fun ConversationOverviewSessionsOfUser(
    overviewTabsBarSize: IntSize,
    tabType: String,
    sessions: List<Session>,
    onEmptyTipsClick: () -> Unit,
    onConversionSessionClick: (Session) -> Unit,
) {
    val density = LocalDensity.current
    VerticalOverscrollBox {
        if (sessions.isEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(getTabEmptyPromptText(tabType)),
                    fontSize = 12.sp,
                )

                OutlinedButton(
                    onClick = onEmptyTipsClick,
                    shape = CircleShape,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.26f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(
                        text = stringResource(xcj.app.appsets.R.string.add),
                        fontSize = 12.sp,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = with(density) {
                    overviewTabsBarSize.height.toDp()
                } + 12.dp, bottom = 98.dp)
            ) {
                itemsIndexed(
                    items = sessions,
                    key = { _, session -> session.id }
                ) { index, session ->
                    ConversationOverviewSimpleItemComponent(
                        modifier = Modifier.animateItem(),
                        currentTabType = tabType,
                        session = session,
                        onConversionSessionClick = onConversionSessionClick
                    )
                }
            }
        }
    }
}

@Composable
fun ConversationOverviewSessionsOfAI(
    overviewTabsBarSize: IntSize,
    tabType: String,
    sessions: List<Session>,
    onEmptyTipsClick: () -> Unit,
    onConversionSessionClick: (Session) -> Unit,
) {
    val density = LocalDensity.current
    // Agent name/avatar are plain fields on the bio; re-read the list when the agent
    // settings sheet saves so edits show up without restarting.
    val agentSettingsRevision = LocalUseCaseOfConversation.current.agentSettingsRevision.value
    val sessionsForDisplay = remember(sessions, agentSettingsRevision) { sessions }
    VerticalOverscrollBox {
        if (sessionsForDisplay.isEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(getTabEmptyPromptText(tabType)),
                    fontSize = 12.sp,
                )

                OutlinedButton(
                    onClick = onEmptyTipsClick,
                    shape = CircleShape,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.26f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(
                        text = stringResource(xcj.app.appsets.R.string.add),
                        fontSize = 12.sp,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = with(density) {
                    overviewTabsBarSize.height.toDp()
                } + 12.dp, bottom = 98.dp)
            ) {
                itemsIndexed(
                    items = sessionsForDisplay,
                    key = { _, session -> session.id }
                ) { index, session ->
                    ConversationOverviewSimpleItemComponent(
                        modifier = Modifier.animateItem(),
                        currentTabType = tabType,
                        session = session,
                        onConversionSessionClick = onConversionSessionClick
                    )
                }
            }
        }
    }
}


@Composable
fun ConversationOverviewTabs(
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    tabTypes: List<String>,
    pagerState: PagerState,
    isShowAddActions: Boolean,
    onTabClick: (String) -> Unit,
    onAddAIModelClick: () -> Unit,
    onAddFriendClick: () -> Unit,
    onAddGroupClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
) {
    val currentPage = pagerState.currentPage
    val pageOffsetFraction = pagerState.currentPageOffsetFraction
    /*
     * The actions card is driven by a single animated progress instead of
     * [androidx.compose.animation.AnimatedVisibility].
     *
     * AnimatedVisibility removes the card content once the exit transition
     * finishes. That disposal happened in the same frame in which the gap
     * between the card and the tabs collapsed, so the header height jumped and
     * every pager page had to re-layout at once: the visible "hitch" right
     * after the card disappeared. It also tore down the LazyVerticalGrid and
     * the Haze effect node in that frame.
     *
     * Keeping the content composed and animating the container height keeps the
     * collapse continuous with the animation, so the header height reaches zero
     * exactly when the animation ends and nothing has to be disposed.
     */
    val actionsVisibilityProgress by animateFloatAsState(
        targetValue = if (isShowAddActions) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "ConversationOverviewActionsVisibility"
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        ConversationOverviewActionsComponent(
            modifier = Modifier.actionsCardVisibility(
                progress = { actionsVisibilityProgress },
                bottomGap = 6.dp
            ),
            hazeState = hazeState,
            onAddAIModelClick = onAddAIModelClick,
            onAddFriendClick = onAddFriendClick,
            onAddGroupClick = onAddGroupClick,
            onCreateGroupClick = onCreateGroupClick
        )
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabTypes.forEachIndexed { index, tabType ->
                ConversationOverviewTabChip(
                    text = stringResource(getTabTitleText(tabType)),
                    selectionFraction = tabSelectionFraction(
                        index = index,
                        currentPage = currentPage,
                        pageOffsetFraction = pageOffsetFraction
                    ),
                    hazeState = hazeState,
                    onClick = {
                        onTabClick(tabType)
                    }
                )
            }
        }
        //DesignHDivider()
    }
}

/**
 * Continuous selection progress for a tab while the pager is being dragged.
 *
 * [PagerState.currentPageOffsetFraction] is in `-0.5f..0.5f`, so the current page
 * fades out while the adjacent page fades in and the transition stays continuous
 * when [PagerState.currentPage] flips at the snap midpoint.
 */
private fun tabSelectionFraction(
    index: Int,
    currentPage: Int,
    pageOffsetFraction: Float,
): Float {
    val fraction = when {
        index == currentPage -> 1f - abs(pageOffsetFraction)
        index == currentPage + 1 && pageOffsetFraction > 0f -> pageOffsetFraction
        index == currentPage - 1 && pageOffsetFraction < 0f -> -pageOffsetFraction
        else -> 0f
    }
    return fraction.coerceIn(0f, 1f)
}

/**
 * Fades and vertically collapses the overview actions card.
 *
 * Keeps the same visual as `expandVertically()/shrinkVertically()` in a Column:
 * the content is anchored to the bottom of the shrinking area, so the card slides
 * down into view and slides up out of view.
 *
 * The progress is read inside the measure/draw blocks so the animation only
 * invalidates layout and draw, not the composition: the header keeps using a
 * single measured height per frame, which is what the session lists use as their
 * top content padding.
 *
 * [bottomGap] is part of the animated height so the gap below the card collapses
 * together with the card instead of disappearing in one jump when the animation
 * finishes.
 */
private fun Modifier.actionsCardVisibility(
    progress: () -> Float,
    bottomGap: Dp,
): Modifier = this
    .drawWithContent {
        if (progress() > 0f) {
            drawContent()
        }
    }
    .graphicsLayer {
        alpha = progress().coerceIn(0f, 1f)
    }
    .clipToBounds()
    .layout { measurable, constraints ->
        val fraction = progress().coerceIn(0f, 1f)
        val placeable = measurable.measure(constraints)
        val gapPx = bottomGap.roundToPx()
        val cardHeight = placeable.height
        val totalHeight = ((cardHeight + gapPx) * fraction).roundToInt()
        val cardAreaHeight = (cardHeight * fraction).roundToInt()
        layout(placeable.width, totalHeight) {
            // Bottom-aligned inside the card area: the card keeps its bottom edge and
            // the top edge slides, exactly like expand/shrinkVertically().
            placeable.place(0, cardAreaHeight - cardHeight)
        }
    }

/**
 * Glass tab chip for the conversation overview header.
 *
 * No accent color is used: the selected state is expressed with a subtly stronger
 * translucent fill, a brighter border and a higher-emphasis label. The values are
 * interpolated by [selectionFraction] so the highlight follows the pager gesture
 * instead of snapping at the page boundary.
 */
@Composable
private fun ConversationOverviewTabChip(
    text: String,
    selectionFraction: Float,
    hazeState: HazeState?,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val fraction = selectionFraction.coerceIn(0f, 1f)
    val fillColor = colorScheme.onSurface.copy(alpha = 0.12f * fraction)
    val borderColor = lerp(
        colorScheme.outline.copy(alpha = 0.12f),
        colorScheme.onSurface.copy(alpha = 0.40f),
        fraction
    )
    val textColor = lerp(
        colorScheme.onSurfaceVariant,
        colorScheme.onSurface,
        fraction
    )
    Box(
        modifier = Modifier
            .graphicsLayer {
                val scale = 1f + 0.04f * fraction
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(colorScheme.surface.copy(alpha = 0.10f), CircleShape)
            .hazeEffectIfAvailable(hazeState, CircleShape)
            .background(fillColor, CircleShape)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            color = textColor
        )
    }
}

@Composable
fun ConversationOverviewSystemImMessageItemComponent(
    modifier: Modifier,
    session: Session,
    onSystemImMessageClick: (Session, IMMessage<*>) -> Unit,
    onBioClick: (Bio) -> Unit,
    onUserRequestClick: (Boolean, Session, SystemMessage) -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        session.conversationState.messages.forEach { message ->
            if (message is SystemMessage) {
                SystemImMessageContent(
                    session,
                    message,
                    onSystemImMessageClick,
                    onBioClick,
                    onUserRequestClick
                )
            }
        }
    }

}

@Composable
fun ConversationOverviewSimpleItemComponent(
    modifier: Modifier,
    currentTabType: String,
    session: Session,
    onConversionSessionClick: (Session) -> Unit,
) {
    val context = LocalContext.current
    Row(
        modifier = modifier
            .clickable {
                onConversionSessionClick(session)
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnyImage(
            modifier = Modifier
                .size(48.dp)
                .background(
                    color = MaterialTheme.colorScheme.outline,
                    shape = MaterialTheme.shapes.large
                )
                .clip(MaterialTheme.shapes.large),
            model = session.imObj.avatarUrl
        )
        Column(
            modifier = Modifier
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            //名称
            Text(
                text = session.imObj.name,
                fontSize = 14.sp
            )
            if (session.isO2O) {
                Text(
                    text = session.latestIMMessage?.readableContent(context)
                        ?: stringResource(xcj.app.appsets.R.string.no_news),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Row(
                    modifier = Modifier,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val imMessage = session.latestIMMessage
                    if (imMessage == null) {
                        Text(
                            text = stringResource(xcj.app.appsets.R.string.no_news),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        AnyImage(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(MaterialTheme.shapes.small),
                            model = imMessage.fromInfo.bioUrl,
                            error = imMessage.fromInfo.bioName
                        )
                        Text(
                            text = imMessage.readableContent(context),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                }
            }
            Spacer(Modifier.height(6.dp))
        }
        val latestImMessage = session.latestIMMessage
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (latestImMessage != null) {
                Text(latestImMessage.readableDate, fontSize = 10.sp)
            }
            if (session.unreadCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error, CircleShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (session.unreadCount > 99) {
                            "99+"
                        } else {
                            session.unreadCount.toString()
                        },
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onError
                    )
                }
            }
        }
        if (currentTabType != ConversationUseCase.AI
            && currentTabType != ConversationUseCase.SYSTEM
            && !session.imObj.isRelated
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                DesignVDivider()
                val textOverviewSessionEndShowTextId =
                    if (session.imObj.id == LocalAccountManager.userInfo.bioId) {
                        xcj.app.appsets.R.string.i
                    } else {
                        xcj.app.appsets.R.string.temporary
                    }
                Text(
                    text = stringResource(id = textOverviewSessionEndShowTextId),
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
fun ConversationOverviewActionsComponent(
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    onAddAIModelClick: () -> Unit,
    onAddFriendClick: () -> Unit,
    onAddGroupClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.extraLarge
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(12.dp)
    ) {
        val actionsTabs = remember {
            listOf(
                xcj.app.appsets.R.string.add_ai_agent,
                xcj.app.appsets.R.string.add_friend,
                xcj.app.appsets.R.string.add_group,
                xcj.app.appsets.R.string.create_group
            )
        }
        val onActionClick: (Int) -> Unit = { actionsTabResInt ->
            when (actionsTabResInt) {
                xcj.app.appsets.R.string.add_ai_agent -> {
                    onAddAIModelClick()
                }

                xcj.app.appsets.R.string.add_friend -> {
                    onAddFriendClick()
                }

                xcj.app.appsets.R.string.add_group -> {
                    onAddGroupClick()
                }

                xcj.app.appsets.R.string.create_group -> {
                    onCreateGroupClick()
                }
            }
        }
        // A fixed two-column grid built from Column/Row: the actions never change,
        // so a LazyVerticalGrid only added measure/disposal cost (noticeable when
        // the card finished collapsing and the lazy layout was torn down).
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colorScheme.surface.copy(alpha = 0.12f), shape)
                .hazeEffectIfAvailable(hazeState, shape)
                .background(colorScheme.onSurface.copy(alpha = 0.03f), shape)
                .border(
                    width = 1.dp,
                    color = colorScheme.outline.copy(alpha = 0.18f),
                    shape = shape
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            actionsTabs.chunked(2).forEach { rowActions ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowActions.forEach { actionsTabResInt ->
                        ConversationOverviewActionButton(
                            modifier = Modifier.weight(1f),
                            text = stringResource(actionsTabResInt),
                            onClick = {
                                onActionClick(actionsTabResInt)
                            }
                        )
                    }
                    if (rowActions.size < 2) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationOverviewActionButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(CircleShape)
            .height(40.dp)
            .clip(CircleShape)
            .background(colorScheme.onSurface.copy(alpha = 0.05f), CircleShape)
            .border(
                width = 1.dp,
                color = colorScheme.outline.copy(alpha = 0.26f),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            color = colorScheme.onSurface
        )
    }
}

@Composable
fun SystemImMessageContent(
    session: Session,
    imMessage: SystemMessage,
    onSystemImMessageClick: (Session, IMMessage<*>) -> Unit,
    onBioClick: (Bio) -> Unit,
    onUserRequestClick: (Boolean, Session, SystemMessage) -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(MaterialTheme.shapes.extraLarge)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline,
                MaterialTheme.shapes.extraLarge
            )
    ) {
        Column(Modifier.padding(16.dp)) {
            val systemContentInterface = imMessage.systemContentInterface
            when (systemContentInterface) {
                is FriendRequestJson -> {
                    FriendRequestCard(
                        session,
                        imMessage,
                        systemContentInterface,
                        onSystemImMessageClick,
                        onBioClick,
                        onUserRequestClick
                    )
                }

                is GroupRequestJson -> {
                    GroupRequestCard(
                        session,
                        imMessage,
                        systemContentInterface,
                        onSystemImMessageClick,
                        onBioClick,
                        onUserRequestClick
                    )
                }

                is FriendRequestFeedbackJson -> {
                    FriendRequestFeedbackCard(
                        session,
                        imMessage,
                        systemContentInterface,
                        onSystemImMessageClick,
                        onBioClick
                    )
                }

                is GroupJoinRequestFeedbackJson -> {
                    GroupJoinRequestFeedbackCard(
                        session,
                        imMessage,
                        systemContentInterface,
                        onSystemImMessageClick,
                        onBioClick
                    )
                }

                else -> Unit
            }
        }
    }
}

@Composable
fun GroupJoinRequestFeedbackCard(
    session: Session,
    imMessage: SystemMessage,
    groupJoinRequestFeedbackJson: GroupJoinRequestFeedbackJson,
    onSystemImMessageClick: (Session, IMMessage<*>) -> Unit,
    onBioClick: (Bio) -> Unit,
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnyImage(
                modifier = Modifier
                    .size(18.dp)
                    .clip(RoundedCornerShape(4.dp)),
                model = imMessage.fromInfo.bioUrl,
            )
            Text(
                text = imMessage.readableContent(context),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 13.sp
            )
            Text(text = imMessage.readableDate, fontSize = 10.sp)
        }
    }
}

@Composable
fun FriendRequestFeedbackCard(
    session: Session,
    imMessage: SystemMessage,
    friendRequestFeedbackJson: FriendRequestFeedbackJson,
    onSystemImMessageClick: (Session, IMMessage<*>) -> Unit,
    onBioClick: (Bio) -> Unit,
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnyImage(
                modifier = Modifier
                    .size(18.dp)
                    .clip(RoundedCornerShape(4.dp)),
                model = imMessage.fromInfo.bioUrl
            )
            Text(
                text = imMessage.readableContent(context),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 13.sp
            )
            Text(text = imMessage.readableDate, fontSize = 10.sp)
        }
    }
}

@Composable
fun GroupRequestCard(
    session: Session,
    imMessage: SystemMessage,
    groupRequestJson: GroupRequestJson,
    onSystemImMessageClick: (Session, IMMessage<*>) -> Unit,
    onBioClick: (Bio) -> Unit,
    onUserRequestClick: (Boolean, Session, SystemMessage) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnyImage(
                modifier = Modifier
                    .size(24.dp)
                    .clip(MaterialTheme.shapes.extraLarge)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline,
                        MaterialTheme.shapes.extraLarge
                    ),
                model = imMessage.fromInfo.bioUrl
            )
            Text(
                text = stringResource(xcj.app.appsets.R.string.apply_to_join_the_group),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 13.sp
            )
            Text(text = imMessage.readableDate, fontSize = 10.sp)
        }
        Row(
            modifier = Modifier

                .clip(MaterialTheme.shapes.extraLarge)
                .border(
                    1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.extraLarge
                )
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.extraLarge)
                    .clickable(
                        onClick = {
                            val userInfo = UserInfo.basic(
                                groupRequestJson.uid,
                                groupRequestJson.name,
                                groupRequestJson.avatarUrl
                            )
                            onBioClick(userInfo)
                        }
                    ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnyImage(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(MaterialTheme.shapes.extraLarge)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline,
                            MaterialTheme.shapes.extraLarge
                        ),
                    model = groupRequestJson.avatarUrl
                )
                Text(
                    text = groupRequestJson.name ?: "",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp
                )
            }
            Icon(
                modifier = Modifier.weight(1f),
                painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_round_forward_24),
                contentDescription = stringResource(xcj.app.appsets.R.string.join_group)
            )
            Row(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.extraLarge)
                    .clickable {
                        val groupInfo = GroupInfo.basic(
                            groupRequestJson.groupId,
                            groupRequestJson.groupName,
                            groupRequestJson.groupIconUrl
                        )
                        onBioClick(groupInfo)
                    },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnyImage(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(MaterialTheme.shapes.extraLarge)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline,
                            MaterialTheme.shapes.extraLarge
                        ),
                    model = groupRequestJson.groupIconUrl
                )
                Text(
                    text = groupRequestJson.groupName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp
                )
            }
        }
        Text(
            text = groupRequestJson.hello,
            maxLines = 5,
            overflow = TextOverflow.Ellipsis,
            fontSize = 12.sp
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            AnimatedContent(
                targetState = imMessage.handling.value,
                label = "accept_join_group_handle_animate"
            ) { handling ->

                if (handling) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LoadingIndicator()
                        Text(text = stringResource(xcj.app.appsets.R.string.processing))
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                onUserRequestClick(true, session, imMessage)
                            }
                        ) {
                            Text(text = stringResource(xcj.app.appsets.R.string.agree))
                        }
                        FilledTonalButton(
                            onClick = {
                                onUserRequestClick(false, session, imMessage)
                            }
                        ) {
                            Text(text = stringResource(xcj.app.starter.R.string.reject))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FriendRequestCard(
    session: Session,
    imMessage: SystemMessage,
    friendRequestJson: FriendRequestJson,
    onSystemImMessageClick: (Session, IMMessage<*>) -> Unit,
    onBioClick: (Bio) -> Unit,
    onUserRequestClick: (Boolean, Session, SystemMessage) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnyImage(
                modifier = Modifier
                    .size(24.dp)
                    .clip(MaterialTheme.shapes.extraLarge)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline,
                        MaterialTheme.shapes.extraLarge
                    ),
                model = imMessage.fromInfo.bioUrl
            )
            Text(
                text = stringResource(xcj.app.appsets.R.string.new_friend_application),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 13.sp
            )
            Text(text = imMessage.readableDate, fontSize = 10.sp)
        }
        Row(
            modifier = Modifier
                .clip(MaterialTheme.shapes.extraLarge)
                .clickable {
                    val userInfo = UserInfo.basic(
                        friendRequestJson.uid,
                        friendRequestJson.name,
                        friendRequestJson.avatarUrl
                    )
                    onBioClick(userInfo)
                },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnyImage(
                modifier = Modifier
                    .size(36.dp)
                    .clip(MaterialTheme.shapes.extraLarge)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline,
                        MaterialTheme.shapes.extraLarge
                    ),
                model = friendRequestJson.avatarUrl,
            )
            Text(
                text = friendRequestJson.name ?: "",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 13.sp
            )
        }
        Text(
            text = friendRequestJson.hello,
            maxLines = 5,
            overflow = TextOverflow.Ellipsis,
            fontSize = 12.sp
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            AnimatedContent(
                targetState = imMessage.handling.value,
                label = "accept_request_friend_handle_animate"
            ) { handling ->
                if (handling) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LoadingIndicator()
                        Text(text = stringResource(id = xcj.app.appsets.R.string.processing))
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                onUserRequestClick(true, session, imMessage)
                            }
                        ) {
                            Text(text = stringResource(id = xcj.app.appsets.R.string.agree))
                        }
                        FilledTonalButton(
                            onClick = {
                                onUserRequestClick(false, session, imMessage)
                            }
                        ) {
                            Text(text = stringResource(id = xcj.app.starter.R.string.reject))
                        }
                    }
                }
            }
        }
    }
}

private fun getTabEmptyPromptText(tabType: String): Int {
    return when (tabType) {
        ConversationUseCase.USER -> {
            xcj.app.appsets.R.string.empty_personal_list
        }

        ConversationUseCase.GROUP -> {
            xcj.app.appsets.R.string.empty_group_list
        }

        ConversationUseCase.SYSTEM -> {
            xcj.app.appsets.R.string.empty_system_message_list
        }

        else -> {
            xcj.app.appsets.R.string.empty_ai_message_list
        }
    }
}

private fun getTabTitleText(tabType: String): Int {
    return when (tabType) {
        ConversationUseCase.AI -> xcj.app.appsets.R.string.generative_ai
        ConversationUseCase.USER -> xcj.app.appsets.R.string.personal
        ConversationUseCase.GROUP -> xcj.app.appsets.R.string.group
        ConversationUseCase.SYSTEM -> xcj.app.appsets.R.string.system
        else -> xcj.app.appsets.R.string.no_content
    }
}
