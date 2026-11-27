package xcj.app.appsets.ui.compose.search

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import xcj.app.appsets.account.LocalAccountManager
import xcj.app.appsets.im.Bio
import xcj.app.appsets.im.BrokerTest
import xcj.app.appsets.im.ImState
import xcj.app.appsets.ui.compose.LocalUseCaseOfConversation
import xcj.app.appsets.ui.compose.custom_component.ImageButtonComponent
import xcj.app.appsets.ui.compose.main.LocalRecentSessionsMenuHandler
import xcj.app.appsets.ui.compose.main.RecentSessionMenuItem
import xcj.app.appsets.ui.model.state.AccountStatus
import xcj.app.appsets.usecase.SessionState
import xcj.app.appsets.util.ktx.toast

private const val TAG = "NavigationSearchBar"

@Composable
fun NavigationSearchBar(
    modifier: Modifier = Modifier,
    targetWidth: Dp,
    // Width used to lay out the search content. It stays constant while the
    // pill's visible width animates, so the text field is never re-measured
    // frame by frame; the changing capsule simply reveals more of it.
    expandedWidth: Dp,
    enable: Boolean,
    inSearchMode: Boolean,
    onBackClick: () -> Unit,
    onInputContent: (String) -> Unit,
    onSearchBarClick: () -> Unit,
    compact: Boolean = false,
) {
    // The pill width is animated in the layout phase. The search content keeps
    // a fixed [expandedWidth] and is clipped by the capsule, so each frame only
    // re-measures the capsule and its neighbours, not the text field.
    val density = LocalDensity.current
    val targetWidthPx = with(density) { targetWidth.toPx() }
    val widthAnim = remember { Animatable(targetWidthPx) }
    LaunchedEffect(targetWidthPx) {
        widthAnim.animateTo(
            targetValue = targetWidthPx,
            animationSpec = tween(
                durationMillis = 220,
                easing = FastOutSlowInEasing
            )
        )
    }
    println("NSB expanded=$expandedWidth target=$targetWidth inSearch=$inSearchMode compact=$compact")
    var jellyDragPx by remember { mutableFloatStateOf(0f) }
    var jellyPressed by remember { mutableStateOf(false) }
    var searchBarWidthPx by remember { mutableFloatStateOf(1f) }
    val jelly by animateFloatAsState(
        targetValue = if (jellyPressed) {
            (jellyDragPx / searchBarWidthPx).coerceIn(-0.14f, 0.14f)
        } else {
            0f
        },
        animationSpec = spring(
            dampingRatio = 0.38f,
            stiffness = Spring.StiffnessLow
        ),
        label = "navigation_search_bar_jelly"
    )
    val pressSquash by animateFloatAsState(
        targetValue = if (jellyPressed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.5f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "navigation_search_bar_press_squash"
    )
    val searchBarJellyModifier = Modifier
        .onSizeChanged {
            searchBarWidthPx = it.width.toFloat().coerceAtLeast(1f)
        }
        .graphicsLayer {
            val stretch = jelly
            scaleX = 1f + stretch
            scaleY = 1f - abs(stretch) * 0.60f - pressSquash * 0.015f
            translationX = stretch * size.width * 0.08f
        }
    val dragModifier = if (inSearchMode) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial
                )
                jellyPressed = true
                jellyDragPx = 0f
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    jellyDragPx = change.position.x - down.position.x
                    if (!change.pressed) break
                }
                jellyPressed = false
                jellyDragPx = 0f
            }
        }
    } else {
        Modifier
    }
    val tips = stringResource(xcj.app.appsets.R.string.need_to_update_app)
    val colorScheme = MaterialTheme.colorScheme
    // Match the audio pill: a translucent surface with a thin neutral border.
    val containerColor by animateColorAsState(
        targetValue = if (inSearchMode) {
            Color.Transparent
        } else {
            colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        animationSpec = tween(260),
        label = "navigation_search_container_color"
    )
    val containerBorderColor by animateColorAsState(
        targetValue = if (inSearchMode) {
            Color.Transparent
        } else {
            colorScheme.outline.copy(alpha = 0.35f)
        },
        animationSpec = tween(260),
        label = "navigation_search_container_border_color"
    )
    Column(
        modifier = modifier
            // Keep the Material text field's natural 56dp height so its hint
            // text and cursor are never vertically clipped.
            .height(if (inSearchMode) 56.dp else 42.dp)
            .layout { measurable, constraints ->
                val width = widthAnim.value.roundToInt()
                    .coerceIn(constraints.minWidth, constraints.maxWidth)
                val placeable = measurable.measure(
                    constraints.copy(minWidth = width, maxWidth = width)
                )
                layout(width, placeable.height) {
                    placeable.place(0, 0)
                }
            }
            .clip(CircleShape)
            .background(containerColor, CircleShape)
            .border(1.dp, containerBorderColor, CircleShape)
            .onGloballyPositioned { println("NSB column pos=${it.positionInRoot()} posInParent=${it.positionInParent()} size=${it.size}") }
            .then(
                if (inSearchMode) {
                    Modifier
                } else {
                    Modifier.clickable {
                        if (!enable) {
                            tips.toast()
                        } else {
                            onSearchBarClick()
                        }
                    }
                }
            )
            .then(dragModifier)
    ) {
        // The content is laid out at the expanded width and revealed by the
        // animated capsule, so entering/leaving search stays a cheap relayout.
        Box(
            modifier = Modifier
                .requiredWidth(expandedWidth)
                .fillMaxHeight()
                .background(androidx.compose.ui.graphics.Color.Magenta)
                .onSizeChanged { println("NSB contentBox=$it inSearch=$inSearchMode") }
                .onGloballyPositioned { println("NSB contentPos=${it.positionInRoot()} size=${it.size} inSearch=$inSearchMode") }
        ) {
            val searchContentMode = when {
                inSearchMode -> 2
                compact -> 1
                else -> 0
            }
            run {
                val contentMode = searchContentMode
                when (contentMode) {
                    2 -> SearchInputBar(
                        modifier = Modifier.fillMaxSize(),
                        onBackClick = onBackClick,
                        onInputContent = onInputContent
                    )

                    1 -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            modifier = Modifier.size(20.dp),
                            painter = painterResource(
                                xcj.app.compose_share.R.drawable.ic_round_search_24
                            ),
                            contentDescription = stringResource(
                                xcj.app.appsets.R.string.search
                            ),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    else -> SearchClickableBar()
                }
            }
        }
    }
}

@Composable
fun NavigationSearchBarUsersSpace(onBioClick: (Bio?) -> Unit) {
    val context = LocalContext.current
    val conversationUseCase = LocalUseCaseOfConversation.current
    val recentSessionsMenuHandler = LocalRecentSessionsMenuHandler.current
    val currentSessionState by remember {
        derivedStateOf {
            conversationUseCase.currentSessionState.value as? SessionState.Normal
        }
    }
    var avatarCenter by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier.onGloballyPositioned {
            avatarCenter = it.boundsInRoot().center
        }
    ) {
        LocalAccountUserAvatar(
            glass = true,
            onClick = {
                onBioClick(LocalAccountManager.accountStatus.value.userInfo)
            },
            onLongClick = {
                val sessions = conversationUseCase.getRecentSessions(8)
                if (sessions.isNotEmpty()) {
                    val currentSessionId = currentSessionState?.session?.id
                    val items = sessions.map { session ->
                        RecentSessionMenuItem(
                            id = session.id,
                            avatar = session.imObj.avatarUrl,
                            name = session.imObj.name,
                            subtitle = session.latestIMMessage?.readableContent(context)
                                ?: context.getString(xcj.app.appsets.R.string.no_news),
                            isCurrent = session.id == currentSessionId,
                            onClick = {
                                onBioClick(session.imObj.bio)
                            }
                        )
                    }
                    recentSessionsMenuHandler?.open(items, avatarCenter)
                }
            }
        )
    }
}

@Composable
fun SearchClickableBar(
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_round_search_24),
            contentDescription = stringResource(id = xcj.app.appsets.R.string.search)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = stringResource(id = xcj.app.appsets.R.string.search), fontSize = 12.sp)
        Spacer(modifier = Modifier.width(10.dp))
    }
}

@Composable
fun LocalAccountUserAvatar(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    glass: Boolean = false,
) {
    val loginState by LocalAccountManager.accountStatus
    val imOnlineState by BrokerTest.imStateFlow.collectAsState()
    val targetBorderColor = if (loginState is AccountStatus.Logged &&
        imOnlineState is ImState.Online
    ) {
        Color.Green
    } else {
        Color.Red
    }
    val imageUri by remember {
        derivedStateOf {
            // The restored account avatar may be signed after the first composition.
            LocalAccountManager.userAvatarRevision.value
            if (loginState is AccountStatus.Logged) {
                loginState.userInfo.bioUrl
            } else {
                xcj.app.compose_share.R.drawable.ic_outline_face_24
            }
        }
    }

    val borderColor by animateColorAsState(
        targetValue = targetBorderColor,
        label = "border_color_animate"
    )
    val modifierOverride = if (loginState is AccountStatus.Logged) {
        modifier.border(2.dp, borderColor, CircleShape)
    } else {
        modifier
    }
    if (glass) {
        Box(
            modifier = modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    CircleShape
                )
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    shape = CircleShape
                )
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            if (loginState is AccountStatus.Logged) {
                ImageButtonComponent(
                    modifier = modifierOverride,
                    useImage = false,
                    uri = imageUri,
                    onClick = onClick,
                    onLongClick = onLongClick
                )
            } else {
                val iconModifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .then(
                        if (onLongClick != null) {
                            Modifier.combinedClickable(
                                onClick = onClick,
                                onLongClick = onLongClick
                            )
                        } else {
                            Modifier.clickable(onClick = onClick)
                        }
                    )
                Box(
                    modifier = iconModifier,
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        modifier = Modifier.size(22.dp),
                        painter = painterResource(
                            xcj.app.compose_share.R.drawable.ic_outline_face_24
                        ),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        ImageButtonComponent(
            modifier = modifierOverride,
            useImage = false,
            uri = imageUri,
            onClick = onClick,
            onLongClick = onLongClick
        )
    }
}