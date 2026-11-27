@file:OptIn(ExperimentalFoundationApi::class)

package xcj.app.appsets.ui.compose.conversation

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.content.ReceiveContentListener
import androidx.compose.foundation.content.consume
import androidx.compose.foundation.content.contentReceiver
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil3.compose.rememberAsyncImagePainter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xcj.app.appsets.account.LocalAccountManager
import xcj.app.appsets.im.Bio
import xcj.app.appsets.im.GenerativeAISessions
import xcj.app.appsets.im.IMObj
import xcj.app.appsets.im.InputSelector
import xcj.app.appsets.im.Session
import xcj.app.appsets.im.message.AdMessage
import xcj.app.appsets.im.message.FileMessage
import xcj.app.appsets.im.message.HTMLMessage
import xcj.app.appsets.im.message.IMMessage
import xcj.app.appsets.im.message.ImageMessage
import xcj.app.appsets.im.message.LocationMessage
import xcj.app.appsets.im.message.MusicMessage
import xcj.app.appsets.im.message.TextMessage
import xcj.app.appsets.im.message.VideoMessage
import xcj.app.appsets.im.message.VoiceMessage
import xcj.app.appsets.settings.AppSetsModuleSettings
import xcj.app.appsets.ui.compose.LocalUseCaseOfConversation
import xcj.app.appsets.ui.compose.LocalUseCaseOfMediaAudioRecorder
import xcj.app.appsets.ui.compose.LocalUseCaseOfMediaRemoteExo
import xcj.app.appsets.ui.compose.LocalUseCaseOfNowSpaceContent
import xcj.app.appsets.ui.compose.LocalUseCaseOfSystem
import xcj.app.appsets.ui.compose.content_selection.ContentSelectionResult
import xcj.app.appsets.ui.compose.content_selection.ContentSelectionTypes
import xcj.app.appsets.ui.compose.custom_component.AnyImage
import xcj.app.appsets.ui.compose.custom_component.BackPressHandler
import xcj.app.appsets.ui.compose.custom_component.HideNavBar
import xcj.app.appsets.ui.compose.custom_component.HorizontalOverscrollBox2
import xcj.app.appsets.ui.compose.custom_component.VerticalOverscrollBox2
import xcj.app.appsets.ui.compose.custom_component.VerticalOverscrollBox
import xcj.app.appsets.ui.compose.custom_component.third_part.waveslider.WaveSlider
import xcj.app.appsets.ui.compose.custom_component.third_part.waveslider.WaveSliderDefaults
import xcj.app.appsets.usecase.SessionState
import xcj.app.appsets.util.VideoFileUtil
import xcj.app.appsets.util.compose_state.ComposeStateUpdater
import xcj.app.appsets.util.compose_state.RuntimeSingleStateUpdater
import xcj.app.compose_share.components.BackActionTopBar
import xcj.app.compose_share.components.HAZE_KEY_OF_PAGE
import xcj.app.compose_share.components.LocalHazedStateMap
import xcj.app.compose_share.components.backActionsBarHeightDp
import xcj.app.compose_share.modifier.hazeEffectIfAvailable
import xcj.app.compose_share.modifier.hazeSourceIfAvailable
import xcj.app.compose_share.modifier.rememberHazeStateIfAvailable
import xcj.app.starter.android.ktx.asComponentActivityOrNull
import xcj.app.starter.android.ktx.startWithHttpSchema
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.appsets.ui.compose.main.navigateAudioPlayback
import xcj.app.appsets.ui.compose.main.navigateToVideoPlaybackActivity
import xcj.app.appsets.ui.compose.main.showPictureViewDialog
import xcj.app.compose_share.components.LocalVisibilityComposeStateProvider
import xcj.app.starter.android.util.UriProvider
import xcj.app.starter.android.util.model.MediaStoreDataUri

private const val TAG = "ConversationDetailsPage"

val KeyboardShownKey = SemanticsPropertyKey<Boolean>("KeyboardShownKey")
var SemanticsPropertyReceiver.keyboardShownProperty by KeyboardShownKey

@Composable
fun ConversationDetailsPage(
    modifier: Modifier = Modifier,
    sessionState: SessionState,
    onBackClick: () -> Unit,
    onBioClick: (Bio) -> Unit,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
    onInputMoreAction: (String, ComposeStateUpdater<*>) -> Unit,
    onMoreClick: ((IMObj) -> Unit),
) {
    val configuration = LocalConfiguration.current
    Box(modifier = modifier) {
        AnimatedContent(
            targetState = sessionState, transitionSpec = {
                if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                    slideInHorizontally(
                        animationSpec = tween(), initialOffsetX = {
                            it / 20
                        }) + fadeIn() togetherWith slideOutHorizontally(
                        animationSpec = tween(), targetOffsetX = {
                            -it / 20
                        }) + fadeOut()
                } else {
                    fadeIn(
                        animationSpec = tween()
                    ) togetherWith fadeOut(
                        animationSpec = tween()
                    )
                }
            }) { targetSessionState ->
            when (targetSessionState) {
                is SessionState.None -> {
                    SessionObjectNotFound()
                }

                is SessionState.Normal -> {
                    SessionObjectNormal(
                        sessionState = targetSessionState,
                        onBackClick = onBackClick,
                        onBioClick = onBioClick,
                        onImMessageContentClick = onImMessageContentClick,
                        onInputMoreAction = onInputMoreAction,
                        onMoreClick = onMoreClick
                    )
                }
            }
        }
    }
}

@Composable
fun SessionObjectNotFound() {
    Box(
        modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center
    ) {
        Text(text = stringResource(xcj.app.appsets.R.string.select_a_session_object))
    }
}

@Composable
fun SessionObjectNormal(
    sessionState: SessionState.Normal,
    onBackClick: () -> Unit,
    onBioClick: (Bio) -> Unit,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
    onInputMoreAction: (String, ComposeStateUpdater<*>) -> Unit,
    onMoreClick: (IMObj) -> Unit,
) {
    val configuration = LocalConfiguration.current
    if (configuration.orientation == Configuration.ORIENTATION_PORTRAIT) {
        HideNavBar()
    }
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val conversationUseCase = LocalUseCaseOfConversation.current
    // Opening (or returning to) this conversation clears its unread state and its
    // notification.
    LaunchedEffect(sessionState.session.id) {
        conversationUseCase.onSessionOpened(context, sessionState.session)
    }
    DisposableEffect(sessionState.session.id) {
        onDispose {
            conversationUseCase.onSessionClosed(sessionState.session)
        }
    }

    var searchKeywords by remember {
        mutableStateOf("")
    }
    val quickAccessSessions by remember(searchKeywords) {
        derivedStateOf {
            conversationUseCase.getAllSimpleSessionsByKeywords(searchKeywords)
        }
    }
    val scrollState = rememberLazyListState()
    val currentSession = sessionState.session
    val conversationState = currentSession.conversationState
    val coroutineScope = rememberCoroutineScope()
    val complexContentSending by conversationUseCase.complexContentSendingState

    val isShowJumpToLatestButton by remember {
        derivedStateOf {
            scrollState.firstVisibleItemIndex != 0 || scrollState.firstVisibleItemScrollOffset > 50
        }
    }

    var inputTextFiledValue by remember { mutableStateOf(TextFieldValue()) }

    val receivedContents = remember { mutableStateListOf<Uri>() }
    val pendingAttachments = remember { mutableStateListOf<PendingAttachment>() }

    val textFieldAdviser = remember {
        TextFieldAdviser()
    }

    val receiveContentListener = remember {
        ReceiveContentListener { transferableContent ->
            PurpleLogger.current.d(TAG, "onReceive")
            receivedContents.clear()
            transferableContent.consume { clipDataItem ->
                val uri = clipDataItem.uri
                if (uri != null) {
                    receivedContents.add(uri)
                    return@consume true
                } else if (!clipDataItem.text.isNullOrEmpty()) {
                    inputTextFiledValue = TextFieldValue(clipDataItem.text.toString())
                    return@consume true
                } else {
                    return@consume false
                }
            }
        }
    }

    val appSetsModuleSettings = remember {
        AppSetsModuleSettings.get()
    }

    val hazeState = rememberHazeStateIfAvailable()
    val hazeStateMap = LocalHazedStateMap.current
    hazeStateMap[HAZE_KEY_OF_PAGE] = hazeState

    DisposableEffect(true) {
        onDispose {
            hazeStateMap.remove(HAZE_KEY_OF_PAGE)
            conversationUseCase.onComposeDispose("page dispose")
        }
    }

    LaunchedEffect(complexContentSending) {
        if (complexContentSending) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LaunchedEffect(inputTextFiledValue, receivedContents.size) {
        coroutineScope.launch {
            textFieldAdviser.makeAdviser(inputTextFiledValue, receivedContents)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ImMessageListComponent(
            modifier = Modifier.imePadding(),
            appSetsModuleSettings = appSetsModuleSettings,
            session = currentSession,
            messages = conversationState.messages,
            scrollState = scrollState,
            onBioClick = { bio ->
                val agentInfo = currentSession.imObj.bio as? GenerativeAISessions.AIModelInfo
                if (agentInfo != null && bio.bioId == agentInfo.bioId) {
                    // Tapping the agent avatar opens its settings.
                    onMoreClick(currentSession.imObj)
                } else {
                    onBioClick(bio)
                }
            },
            onImMessageContentClick = onImMessageContentClick,
            onLoadMore = {
                conversationUseCase.loadMoreMessagesIfNeeded(currentSession)
            }
        )
        TopBarComponent(
            modifier = Modifier.align(Alignment.TopCenter),
            currentSession = currentSession,
            quickAccessSessions = quickAccessSessions,
            onBackClick = onBackClick,
            onMoreClick = {
                onMoreClick(currentSession.imObj)
            },
            onBioClick = onBioClick,
            onQuickAccessSessionClick = { session ->
                conversationUseCase.updateCurrentSessionBySession(session)
            })
        UserInputComponent(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .imePadding(),
            inputTextState = inputTextFiledValue,
            textFieldAdviser = textFieldAdviser,
            receiveContentListener = receiveContentListener,
            pendingAttachments = pendingAttachments,
            onRemoveAttachment = { pendingAttachments.remove(it) },
            isShowJumpToLatestButton = isShowJumpToLatestButton,
            onJumpToLatestClick = {
                coroutineScope.launch {
                    if (scrollState.firstVisibleItemIndex > 25) {
                        scrollState.scrollToItem(0)
                    } else {
                        scrollState.animateScrollToItem(0)
                    }
                }
            },
            onTextChanged = {
                inputTextFiledValue = it
                if (it.text.isEmpty()) {
                    searchKeywords = ""
                }
            },
            onSendClick = { inputSelector ->
                val text = inputTextFiledValue.text
                if (text.isNotEmpty() && text.isNotBlank()) {
                    conversationUseCase.sendMessage(
                        context, inputSelector, text
                    )
                }
                pendingAttachments.forEach { attachment ->
                    conversationUseCase.sendMessage(
                        context,
                        attachment.inputSelector,
                        attachment.content
                    )
                }
                pendingAttachments.clear()
                // Reset text field and close keyboard
                inputTextFiledValue = TextFieldValue()
                // Move scroll to bottom
            },
            onSearchIconClick = { keywords ->
                searchKeywords = keywords
            },
            resetScroll = {
                PurpleLogger.current.d(TAG, "reset scroll")
                coroutineScope.launch {
                    delay(200)
                    if (scrollState.firstVisibleItemIndex > 20) {
                        scrollState.scrollToItem(0)
                    } else {
                        scrollState.animateScrollToItem(0)
                    }
                }
            },
            onInputMoreAction = { requestKey ->
                val composeStateUpdater =
                    RuntimeSingleStateUpdater.fromState<Void>(null) { markKey, input ->
                        PurpleLogger.current.d(
                            TAG,
                            "onInputMoreAction, inputHandleDSL:\nmarkKey:${markKey}\ninput:$input"
                        )
                        if (input is ContentSelectionResult.RichMediaContentSelectionResult) {
                            val attachmentSelector = when (input.selectType) {
                                ContentSelectionTypes.IMAGE -> InputSelector.IMAGE
                                ContentSelectionTypes.VIDEO -> InputSelector.VIDEO
                                ContentSelectionTypes.AUDIO -> InputSelector.MUSIC
                                ContentSelectionTypes.FILE -> InputSelector.FILE
                                else -> null
                            }
                            if (attachmentSelector != null) {
                                input.selectedProvider.provide().forEach { uriProvider ->
                                    val uri = uriProvider.provideUri()
                                    val attachment = PendingAttachment(
                                        inputSelector = attachmentSelector,
                                        content = uriProvider,
                                        contentUri = uri,
                                        previewModel = if (attachmentSelector == InputSelector.IMAGE) {
                                            uri
                                        } else {
                                            null
                                        }
                                    )
                                    pendingAttachments.add(attachment)
                                    if (attachmentSelector == InputSelector.VIDEO) {
                                        coroutineScope.launch {
                                            val firstFrameUri = VideoFileUtil
                                                .getVideoFirstFrameAsUriProvider(context, uri)
                                                ?.provideUri()
                                            if (firstFrameUri != null) {
                                                val index = pendingAttachments.indexOf(attachment)
                                                if (index >= 0) {
                                                    pendingAttachments[index] =
                                                        attachment.copy(previewModel = firstFrameUri)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (input is ContentSelectionResult.LocationContentSelectionResult) {
                            val locationInfo = input.selectedProvider.provide()
                            conversationUseCase.sendMessage(
                                context,
                                InputSelector.LOCATION,
                                locationInfo
                            )
                        }
                    }
                onInputMoreAction(requestKey, composeStateUpdater)
            },
            onRemoveAdviseClick = textFieldAdviser::removeAdvise

        )

        ComplexContentSendingIndicator(isShow = complexContentSending)
    }
}

@Composable
fun ComplexContentSendingIndicator(isShow: Boolean) {
    AnimatedVisibility(
        visible = isShow,
        enter = fadeIn(tween()) + scaleIn(
            tween(), 2f
        ),
        exit = fadeOut(tween()) + scaleOut(
            tween(), 0.2f
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surface
                    )
                    .border(
                        1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.extraLarge
                    )
                    .padding(vertical = 32.dp, horizontal = 42.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(xcj.app.compose_share.R.drawable.ic_ios_share_24),
                        contentDescription = null
                    )
                    Text(
                        text = stringResource(xcj.app.appsets.R.string.processing), fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun TopBarComponent(
    modifier: Modifier,
    currentSession: Session,
    quickAccessSessions: List<Session>,
    onBackClick: () -> Unit,
    onMoreClick: () -> Unit,
    onBioClick: (Bio) -> Unit,
    onQuickAccessSessionClick: (Session) -> Unit,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val hazeStateMap = LocalHazedStateMap.current
    val hazeState = hazeStateMap[HAZE_KEY_OF_PAGE]

    // Edited agent profiles are plain fields; keying on the revision refreshes the
    // current session chip (name/avatar) after the settings sheet is saved.
    val agentSettingsRevision = LocalUseCaseOfConversation.current.agentSettingsRevision.value
    val overrideQuickAccessSessions by remember(quickAccessSessions, agentSettingsRevision) {
        val sessions = buildList {
            add(currentSession)
            addAll(quickAccessSessions)
        }
        mutableStateOf(sessions)
    }

    HorizontalOverscrollBox2(
        modifier = modifier.fillMaxWidth(),
    ) {
        LazyRow(
            modifier = Modifier,
            contentPadding = PaddingValues(
                start = 12.dp + backActionsBarHeightDp(),
                top = 12.dp + WindowInsets.statusBarsIgnoringVisibility.asPaddingValues()
                    .calculateTopPadding(),
                end = 12.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = overrideQuickAccessSessions
            ) { session ->
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .hazeEffectIfAvailable(hazeState, CircleShape)
                        .clickable {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (session == currentSession) {
                                onMoreClick()
                            } else {
                                onQuickAccessSessionClick(session)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .animateItem(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    UserAvatar2Component(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape),
                        imObj = session.imObj
                    )
                    Text(
                        modifier = Modifier,
                        text = session.imObj.name,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                }
            }

        }

        BackActionTopBar(
            onBackClick = onBackClick
        )
    }
}

@Composable
private fun UserAvatarComponent(modifier: Modifier, imMessage: IMMessage<*>) {
    AnyImage(
        modifier = modifier, model = imMessage.fromInfo.bioUrl, error = imMessage.fromInfo.bioName
    )
}

@Composable
private fun UserAvatar2Component(modifier: Modifier, imObj: IMObj?) {
    AnyImage(
        modifier = modifier, model = imObj?.avatarUrl, error = imObj?.name
    )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ImMessageListComponent(
    modifier: Modifier = Modifier,
    appSetsModuleSettings: AppSetsModuleSettings,
    session: Session,
    messages: List<IMMessage<*>>,
    scrollState: LazyListState,
    onBioClick: (Bio) -> Unit,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
    onLoadMore: suspend () -> Unit,
) {
    val hazeState = LocalHazedStateMap.current[HAZE_KEY_OF_PAGE]
    val conversationState = session.conversationState
    val newestMessage = messages.firstOrNull()
    val enteringMessageIds = remember { mutableStateMapOf<String, Boolean>() }
    val seenMessageIds = remember { mutableSetOf<String>() }
    var messageIdsInitialized by remember { mutableStateOf(false) }
    var lastSessionId by remember { mutableStateOf<String?>(null) }
    var entranceActive by remember(session.id) { mutableStateOf(false) }
    LaunchedEffect(messages.size, newestMessage?.id, session.id) {
        if (lastSessionId != session.id) {
            lastSessionId = session.id
            messageIdsInitialized = false
            seenMessageIds.clear()
            enteringMessageIds.clear()
        }
        if (messages.isEmpty()) {
            return@LaunchedEffect
        }
        if (!messageIdsInitialized) {
            messageIdsInitialized = true
            seenMessageIds.addAll(messages.map { it.id })
            return@LaunchedEffect
        }
        val currentIds = messages.mapTo(HashSet()) { it.id }
        val newest = messages.firstOrNull()
        if (newest != null && !seenMessageIds.contains(newest.id)) {
            seenMessageIds.add(newest.id)
            if (LocalAccountManager.isLoggedUser(newest.fromInfo.uid)) {
                if (!entranceActive) {
                    enteringMessageIds[newest.id] = true
                }
                if (scrollState.firstVisibleItemIndex > 0) {
                    scrollState.animateScrollToItem(0)
                }
            }
        }
        seenMessageIds.retainAll(currentIds)
    }
    LaunchedEffect(session.id, scrollState) {
        if (conversationState.loadedPage == 0) {
            onLoadMore()
        }
        snapshotFlow {
            val layoutInfo = scrollState.layoutInfo
            val lastVisibleIndex = layoutInfo.visibleItemsInfo.maxOfOrNull { it.index } ?: -1
            lastVisibleIndex to messages.size
        }.distinctUntilChanged()
            .collect { (lastVisibleIndex, messageCount) ->
                if (messageCount > 0 && lastVisibleIndex >= messageCount - 5) {
                    onLoadMore()
                }
            }
    }
    LaunchedEffect(session.id, messages.isNotEmpty()) {
        if (messages.isEmpty()) {
            return@LaunchedEffect
        }
        entranceActive = true
        delay(1000L)
        entranceActive = false
    }
    VerticalOverscrollBox(modifier = modifier) {
        LazyColumn(
            modifier = Modifier
                .testTag("ConversationTestTag")
                .fillMaxSize()
                .hazeSourceIfAvailable(hazeState),
            reverseLayout = true,
            state = scrollState,
            contentPadding = PaddingValues(
                top = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues()
                    .calculateTopPadding() + 150.dp,
                bottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues()
                    .calculateBottomPadding() + 150.dp
            )
        ) {
            itemsIndexed(
                items = messages, key = { index, imMessage -> imMessage.id }) { index, imMessage ->
                val itemModifier = Modifier.animateItem()
                val entranceFromEnd = when (appSetsModuleSettings.imBubbleAlignment) {
                    AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_ALL_START -> false
                    AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_ALL_END -> true
                    else -> LocalAccountManager.isLoggedUser(imMessage.fromInfo.uid)
                }
                AnimatedMessageItem(
                    modifier = itemModifier,
                    isEntering = enteringMessageIds[imMessage.id] == true,
                    animateEntrance = entranceActive,
                    entranceFromEnd = entranceFromEnd,
                    entranceDelayMs = index.coerceAtMost(10) * 32L,
                    onAnimationFinished = {
                        enteringMessageIds.remove(imMessage.id)
                    }
                ) {
                    ImMessageItemWrapperComponent(
                        modifier = Modifier,
                        appSetsModuleSettings = appSetsModuleSettings,
                        session = session,
                        imMessage = imMessage,
                        onBioClick = onBioClick,
                        onImMessageContentClick = onImMessageContentClick
                    )
                }
            }
            if (conversationState.isLoadingMoreMessages) {
                item(key = "loading_older_messages") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedMessageItem(
    modifier: Modifier = Modifier,
    isEntering: Boolean,
    animateEntrance: Boolean = false,
    entranceFromEnd: Boolean = false,
    entranceDelayMs: Long = 0L,
    onAnimationFinished: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (!isEntering && !animateEntrance) {
        Box(modifier = modifier.fillMaxWidth()) {
            content()
        }
        return
    }

    if (!isEntering) {
        val density = LocalDensity.current
        val entranceOffsetPx = with(density) { 20.dp.toPx() }
        val offsetX = remember {
            Animatable(if (entranceFromEnd) entranceOffsetPx else -entranceOffsetPx)
        }
        val alpha = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            delay(entranceDelayMs)
            launch {
                offsetX.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = 420,
                        easing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
                    )
                )
            }
            launch {
                alpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = 320,
                        easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
                    )
                )
            }
        }
        Box(
            modifier = modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = offsetX.value
                    this.alpha = alpha.value
                }
        ) {
            content()
        }
        return
    }

    var started by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(220),
        label = "sent_message_alpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (started) 1f else 0.96f,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "sent_message_scale"
    )
    val density = LocalDensity.current
    val translationY by animateFloatAsState(
        targetValue = if (started) 0f else with(density) { 10.dp.toPx() },
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "sent_message_translation"
    )

    LaunchedEffect(Unit) {
        started = true
        delay(320)
        onAnimationFinished()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
                this.translationY = translationY
            }
    ) {
        content()
    }
}

@Composable
private fun ImMessageItemWrapperComponent(
    modifier: Modifier,
    appSetsModuleSettings: AppSetsModuleSettings,
    session: Session,
    imMessage: IMMessage<*>,
    onBioClick: (Bio) -> Unit,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.messageBubbleBoxModifier(
                this@Box, appSetsModuleSettings, imMessage
            )
        ) {
            ImMessageItemStartComponent(appSetsModuleSettings, session, imMessage, onBioClick)
            ImMessageItemCenterComponent(appSetsModuleSettings, imMessage, onImMessageContentClick)
            ImMessageItemEndComponent(appSetsModuleSettings, session, imMessage, onBioClick)
        }
    }
}

@Composable
private fun Modifier.messageBubbleBoxModifier(
    boxScope: BoxScope, appSetsModuleSettings: AppSetsModuleSettings, imMessage: IMMessage<*>
): Modifier {
    with(boxScope) {
        return when (appSetsModuleSettings.imBubbleAlignment) {
            AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_ALL_START -> {
                align(Alignment.CenterStart)
            }

            AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_ALL_END -> {
                align(Alignment.CenterEnd)
            }

            else -> {
                if (LocalAccountManager.isLoggedUser(imMessage.fromInfo.uid)) {
                    align(Alignment.CenterEnd)
                } else {
                    align(Alignment.CenterStart)
                }
            }
        }
    }
}

@Composable
private fun ImMessageItemCenterComponent(
    appSetsModuleSettings: AppSetsModuleSettings,
    imMessage: IMMessage<*>,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
) {
    val messageSendInfo = imMessage.messageSending?.sendInfoState?.value
    val horizontalAlignment = when (appSetsModuleSettings.imBubbleAlignment) {
        AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_ALL_START -> {
            Alignment.Start
        }

        AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_ALL_END -> {
            Alignment.End
        }

        else -> {
            if (LocalAccountManager.isLoggedUser(imMessage.fromInfo.uid)) {
                Alignment.End
            } else {
                Alignment.Start
            }
        }
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = horizontalAlignment
    ) {
        if (appSetsModuleSettings.isImMessageShowDate) {
            Text(
                text = imMessage.readableDate, fontSize = 10.sp
            )
        } else {
            Spacer(modifier = Modifier.height(12.dp))
        }
        val contentColor = imMessageBubbleContentColor(appSetsModuleSettings, imMessage)
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            when (imMessage) {
                is TextMessage -> {
                    SelectionContainer {
                        ImMessageItemTextComponent(
                            appSetsModuleSettings,
                            imMessage,
                            onImMessageContentClick,
                            horizontalAlignment
                        )
                    }
                }

                is ImageMessage -> {
                    ImMessageItemImageComponent(imMessage, onImMessageContentClick)
                }

                is VoiceMessage -> {
                    ImMessageItemVoiceComponent(imMessage, onImMessageContentClick)
                }

                is MusicMessage -> {
                    SelectionContainer {
                        ImMessageItemMusicComponent(imMessage, onImMessageContentClick)
                    }
                }

                is VideoMessage -> {
                    ImMessageItemVideoComponent(imMessage, onImMessageContentClick)
                }

                is FileMessage -> {
                    SelectionContainer {
                        ImMessageItemFileComponent(imMessage, onImMessageContentClick)
                    }
                }

                is HTMLMessage -> {
                    SelectionContainer {
                        ImMessageItemHTMLComponent(imMessage, onImMessageContentClick)
                    }
                }

                is AdMessage -> {
                    ImMessageItemADComponent(imMessage, onImMessageContentClick)
                }

                is LocationMessage -> {
                    SelectionContainer {
                        ImMessageItemLocationComponent(imMessage, onImMessageContentClick)
                    }
                }
            }
        }

        Row {
            if (messageSendInfo?.failureReason != null) {
                val conversationUseCase = LocalUseCaseOfConversation.current
                Text(
                    text = stringResource(xcj.app.appsets.R.string.failure),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { conversationUseCase.retryMessage(imMessage) }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun ImMessageItemEndComponent(
    appSetsModuleSettings: AppSetsModuleSettings,
    session: Session,
    imMessage: IMMessage<*>,
    onBioClick: (Bio) -> Unit,
) {
    Row(modifier = Modifier.padding(12.dp)) {
        when (appSetsModuleSettings.imBubbleAlignment) {
            AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_ALL_END -> {
                UserAvatarComponent(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(MaterialTheme.shapes.large)
                        .clickable {
                            onBioClick(imMessage.fromInfo)
                        }, imMessage
                )
            }

            AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_START_END -> {
                if (imMessage.fromInfo.uid == LocalAccountManager.userInfo.uid) {
                    UserAvatarComponent(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(MaterialTheme.shapes.large)
                            .clickable {
                                onBioClick(imMessage.fromInfo)
                            }, imMessage
                    )
                }
            }
        }
    }
}

@Composable
private fun ImMessageItemLocationComponent(
    imMessage: LocationMessage,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
) {
    Column(
        modifier = Modifier
            .imMessageBackgroundLocationModifier(
                imMessage = imMessage
            )
            .clip(MaterialTheme.shapes.extraLarge)
            .clickable {
                onImMessageContentClick(imMessage)
            }) {
        Box {
            Column(
                modifier = Modifier
                    .width(150.dp)
                    .align(Alignment.Center)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        painter = painterResource(xcj.app.compose_share.R.drawable.ic_location_on_24),
                        contentDescription = "location"
                    )
                    Text(
                        text = stringResource(xcj.app.appsets.R.string.geographical_information),
                        fontSize = 12.sp
                    )
                }
                val imMessageMetadata = imMessage.metadata
                if (true) {
                    Text(text = imMessageMetadata.data.info ?: "", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun ImMessageItemFileComponent(
    imMessage: FileMessage,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
) {
    Column(
        modifier = Modifier
            .imMessageBackgroundFileModifier(
                imMessage = imMessage
            )
            .clip(MaterialTheme.shapes.extraLarge)
            .clickable {
                onImMessageContentClick(imMessage)
            }) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                painterResource(xcj.app.compose_share.R.drawable.ic_insert_drive_file_24),
                contentDescription = "file"
            )
            Text(stringResource(xcj.app.appsets.R.string.download_file), fontSize = 12.sp)
        }
    }
}

@Composable
private fun ImMessageItemADComponent(
    imMessage: AdMessage,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
) {
    Column(
        modifier = Modifier
            .imMessageBackgroundADModifier(
                imMessage = imMessage
            )
            .clip(MaterialTheme.shapes.extraLarge)
            .clickable {
                onImMessageContentClick(imMessage)
                PurpleLogger.current.d(
                    TAG, "ImMessage.Ad show url:[${imMessage.metadata.data}]"
                )
            }) {
        Box(
            Modifier.size(150.dp)
        ) {
            Text(
                stringResource(xcj.app.appsets.R.string.advertisement),
                modifier = Modifier.align(Alignment.Center)
            )
        }

    }
}

@Composable
private fun ImMessageItemMusicComponent(
    imMessage: MusicMessage,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
) {
    val mediaRemoteExoUseCase = LocalUseCaseOfMediaRemoteExo.current
    var waveValue by remember {
        mutableFloatStateOf(0f)
    }
    var isPlaying by remember {
        mutableStateOf(false)
    }
    val audioPlayerState = mediaRemoteExoUseCase.audioPlayerState.value
    LaunchedEffect(audioPlayerState) {
        if (audioPlayerState.id == imMessage.id) {
            waveValue = audioPlayerState.progress
            isPlaying = mediaRemoteExoUseCase.isPlaying
        }
    }
    Column(
        modifier = Modifier
            .imMessageBackgroundMusicModifier(
                imMessage = imMessage
            )
            .width(200.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End
        ) {
            Icon(
                painterResource(xcj.app.compose_share.R.drawable.ic_audiotrack_24),
                contentDescription = null
            )

        }
        Text(text = imMessage.metadata.description, fontSize = 14.sp)
        WaveSlider(
            waveValue,
            onValueChange = {
                waveValue = it
            },
            modifier = Modifier.align(Alignment.CenterHorizontally),
            animationOptions = WaveSliderDefaults.animationOptions(animateWave = isPlaying),
            waveOptions = WaveSliderDefaults.waveOptions(
                amplitude = if (isPlaying) {
                    15f
                } else {
                    0f
                }
            ),
            colors = WaveSliderDefaults.colors(),
            steps = 0
        )
        IconButton(
            modifier = Modifier.align(Alignment.CenterHorizontally), onClick = {
                onImMessageContentClick(imMessage)
            }) {
            val playButtonRes = if (isPlaying) {
                xcj.app.compose_share.R.drawable.ic_round_pause_circle_filled_24
            } else {
                xcj.app.compose_share.R.drawable.ic_play_circle_filled_24
            }
            Icon(
                modifier = Modifier.size(42.dp),
                painter = painterResource(playButtonRes),
                contentDescription = null
            )
        }
    }
}

@Composable
private fun ImMessageItemVideoComponent(
    imMessage: VideoMessage,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
) {
    val videoLocalData = imMessage.metadata.localData as? Pair<*, *>
    val localVideoFirstFrameUri = (videoLocalData?.second as? UriProvider)?.provideUri()
    Box(
        modifier = Modifier
            .imMessageBackgroundVideoModifier(
                imMessage = imMessage
            )
            .clip(MaterialTheme.shapes.extraLarge)
            .clickable {
                onImMessageContentClick(imMessage)
            }, contentAlignment = Alignment.Center
    ) {
        AnyImage(
            modifier = Modifier
                .height(355.dp)
                .width(200.dp)
                .clip(MaterialTheme.shapes.extraLarge),
            model = imMessage.metadata.companionUrl,
            placeHolder = rememberAsyncImagePainter(localVideoFirstFrameUri),
            error = rememberAsyncImagePainter(localVideoFirstFrameUri)
        )
        IconButton(
            onClick = {
                onImMessageContentClick(imMessage)
            }, colors = IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer
            )
        ) {
            Icon(
                painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_slow_motion_video_24),
                contentDescription = null,
            )
        }
    }
}

@Composable
private fun ImMessageItemVoiceComponent(
    imMessage: VoiceMessage,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
) {
    val mediaRemoteExoUseCase = LocalUseCaseOfMediaRemoteExo.current
    var waveValue by remember {
        mutableFloatStateOf(0f)
    }
    var isPlaying by remember {
        mutableStateOf(false)
    }
    val audioPlayerState = mediaRemoteExoUseCase.audioPlayerState.value
    LaunchedEffect(audioPlayerState) {
        if (audioPlayerState.id == imMessage.id) {
            waveValue = audioPlayerState.progress
            isPlaying = mediaRemoteExoUseCase.isPlaying
        }
    }
    Row(
        modifier = Modifier
            .imMessageBackgroundVoiceModifier(
                imMessage = imMessage
            )
            .width(200.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painterResource(xcj.app.compose_share.R.drawable.ic_graphic_eq_24),
            contentDescription = null
        )
        WaveSlider(
            value = waveValue,
            onValueChange = {
                waveValue = it
            },
            modifier = Modifier.weight(1f),
            animationOptions = WaveSliderDefaults.animationOptions(animateWave = isPlaying),
            waveOptions = WaveSliderDefaults.waveOptions(
                amplitude = if (isPlaying) {
                    15f
                } else {
                    0f
                }
            ),
            steps = 0
        )
        IconButton(onClick = {
            onImMessageContentClick(imMessage)
        }) {
            val playButtonRes = if (isPlaying) {
                xcj.app.compose_share.R.drawable.ic_round_pause_circle_filled_24
            } else {
                xcj.app.compose_share.R.drawable.ic_play_circle_filled_24
            }
            Icon(
                painter = painterResource(playButtonRes), contentDescription = null
            )
        }
    }
}

@Composable
private fun ImMessageItemHTMLComponent(
    imMessage: HTMLMessage,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
) {
    Column(
        modifier = Modifier
            .imMessageBackgroundHTMLModifier(
                imMessage = imMessage
            )
            .clip(MaterialTheme.shapes.extraLarge)
            .clickable {
                onImMessageContentClick(imMessage)
            }) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                painterResource(xcj.app.compose_share.R.drawable.ic_outline_language_24),
                contentDescription = null
            )
            Text(stringResource(xcj.app.appsets.R.string.show_web_content))
        }
    }
}

@Composable
private fun ImMessageItemImageComponent(
    imMessage: ImageMessage,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
) {
    val localUri = (imMessage.metadata.localData as? UriProvider)?.provideUri()
    Box(
        modifier = Modifier
            .imMessageBackgroundImageModifier(
                imMessage = imMessage
            )
            .clip(MaterialTheme.shapes.extraLarge)
            .clickable {
                onImMessageContentClick(imMessage)
            }) {
        AnyImage(
            modifier = Modifier
                .height(355.dp)
                .width(200.dp)
                .clip(MaterialTheme.shapes.extraLarge),
            model = imMessage.metadata.url,
            placeHolder = rememberAsyncImagePainter(localUri),
            error = rememberAsyncImagePainter(localUri)
        )
    }
}

@Composable
private fun ImMessageItemTextComponent(
    appSetsModuleSettings: AppSetsModuleSettings,
    imMessage: TextMessage,
    onImMessageContentClick: (IMMessage<*>) -> Unit,
    contentAlignment: Alignment.Horizontal,
) {
    Box(
        modifier = Modifier.imMessageBackgroundTextModifier(
            appSetsModuleSettings = appSetsModuleSettings, imMessage = imMessage
        ),
        contentAlignment = if (contentAlignment == Alignment.End) {
            Alignment.CenterEnd
        } else {
            Alignment.CenterStart
        }
    ) {
        Text(
            text = imMessage.metadata.data
        )
    }
}

@Composable
private fun ImMessageItemStartComponent(
    appSetsModuleSettings: AppSetsModuleSettings,
    session: Session,
    imMessage: IMMessage<*>,
    onBioClick: (Bio) -> Unit,
) {
    Row(modifier = Modifier.padding(12.dp)) {
        when (appSetsModuleSettings.imBubbleAlignment) {
            AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_ALL_START -> {
                UserAvatarComponent(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(MaterialTheme.shapes.large)
                        .clickable {
                            onBioClick(imMessage.fromInfo)
                        },
                    imMessage = imMessage
                )
            }

            AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_START_END -> {
                if (imMessage.fromInfo.uid != LocalAccountManager.userInfo.uid) {
                    UserAvatarComponent(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(MaterialTheme.shapes.large)
                            .clickable {
                                onBioClick(imMessage.fromInfo)
                            },
                        imMessage = imMessage
                    )
                }

            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserInputComponent(
    modifier: Modifier = Modifier,
    inputTextState: TextFieldValue,
    textFieldAdviser: TextFieldAdviser,
    receiveContentListener: ReceiveContentListener,
    pendingAttachments: List<PendingAttachment>,
    onRemoveAttachment: (PendingAttachment) -> Unit,
    isShowJumpToLatestButton: Boolean,
    onJumpToLatestClick: () -> Unit,
    onTextChanged: (TextFieldValue) -> Unit,
    onSendClick: (Int) -> Unit,
    onSearchIconClick: (String) -> Unit,
    resetScroll: () -> Unit,
    onInputMoreAction: (String) -> Unit,
    onRemoveAdviseClick: (TextFieldAdviser.Advise) -> Unit,
) {
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val visibilityComposeStateProvider = LocalVisibilityComposeStateProvider.current
    val nowSpaceContentUseCase = LocalUseCaseOfNowSpaceContent.current
    val mediaRemoteExoUseCase = LocalUseCaseOfMediaRemoteExo.current
    val hapticFeedback = LocalHapticFeedback.current
    var expandUserInput by remember { mutableStateOf(false) }
    var currentInputSelector by rememberSaveable { mutableIntStateOf(InputSelector.NONE) }
    var textFieldFocusState by remember { mutableStateOf(false) }
    var previewAttachment by remember { mutableStateOf<PendingAttachment?>(null) }
    if (currentInputSelector != InputSelector.NONE) {
        val dismissKeyboard: (OnBackPressedCallback?) -> Unit = {
            currentInputSelector = InputSelector.NONE
            textFieldFocusState = false
        }
        BackPressHandler(onBackPressed = dismissKeyboard)
    }

    val paddingBottom = if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        52.dp
    } else {
        0.dp
    }
    Column(
        modifier = modifier.padding(
            bottom = paddingBottom + WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues()
                .calculateBottomPadding()
        ),
    ) {
        AnimatedVisibility(textFieldAdviser.advises.isNotEmpty()) {
            InputSuggestionsSpace(
                textFieldAdviser = textFieldAdviser,
                onSendClick = onSendClick,
                resetScroll = resetScroll,
                onRemoveAdviseClick = onRemoveAdviseClick
            )
        }

        AnimatedVisibility(
            visible = pendingAttachments.isNotEmpty(),
            enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 2 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 2 }
        ) {
            PendingAttachmentsSpace(
                attachments = pendingAttachments,
                onRemoveAttachment = onRemoveAttachment,
                onPreviewAttachment = { attachment ->
                    when (attachment.inputSelector) {
                        InputSelector.IMAGE -> {
                            showPictureViewDialog(
                                context = context,
                                visibilityComposeStateProvider = visibilityComposeStateProvider,
                                data = attachment.contentUri,
                                dataList = pendingAttachments
                                    .filter { it.inputSelector == InputSelector.IMAGE }
                                    .map { it.contentUri }
                            )
                        }

                        InputSelector.VIDEO -> {
                            navigateToVideoPlaybackActivity(context, attachment.content)
                        }

                        InputSelector.MUSIC -> {
                            val uriProvider = attachment.content as? UriProvider
                            if (uriProvider != null) {
                                navigateAudioPlayback(
                                    context = context,
                                    uriProvider = uriProvider,
                                    nowSpaceContentUseCase = nowSpaceContentUseCase,
                                    mediaRemoteExoUseCase = mediaRemoteExoUseCase
                                )
                            }
                        }

                        else -> {
                            previewAttachment = attachment
                        }
                    }
                }
            )
        }

        UserInputActionsSpace(
            textFieldValue = inputTextState,
            expandUserInput = expandUserInput,
            // Only show the keyboard if there's no input selector and text field has focus
            hasAttachments = pendingAttachments.isNotEmpty(),
            isShowJumpToLatestButton = isShowJumpToLatestButton,
            onExpandUserInputClick = {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                expandUserInput = !expandUserInput
            },
            // Close extended selector if text field receives focus

            onInputMoreAction = { requestKey ->
                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onInputMoreAction(requestKey)
            },
            onSendClick = {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                expandUserInput = false
                onSendClick(currentInputSelector)
                resetScroll()
            },
            onSearchIconClick = { keywords ->
                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSearchIconClick(keywords)
            },
            onJumpToLatestClick = onJumpToLatestClick
        )


        UserInputTextSpace(
            textFieldValue = inputTextState,
            onTextChanged = onTextChanged,
            receiveContentListener = receiveContentListener,
            expandUserInput = expandUserInput,
            // Only show the keyboard if there's no input selector and text field has focus
            keyboardShown = currentInputSelector == InputSelector.NONE && textFieldFocusState,
            focusState = textFieldFocusState,
            // Close extended selector if text field receives focus
            onTextFieldFocused = { focused ->
                if (focused) {
                    currentInputSelector = InputSelector.NONE
                    resetScroll()
                }
                textFieldFocusState = focused
            },
            onSendClick = {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                expandUserInput = false
                onSendClick(currentInputSelector)
                resetScroll()
            })
    }

    previewAttachment?.let { attachment ->
        AttachmentPreviewDialog(attachment) {
            previewAttachment = null
        }
    }
}

@Composable
fun InputSuggestionsSpace(
    modifier: Modifier = Modifier,
    textFieldAdviser: TextFieldAdviser,
    onSendClick: (Int) -> Unit,
    resetScroll: () -> Unit,
    onRemoveAdviseClick: (TextFieldAdviser.Advise) -> Unit,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val hazeState = LocalHazedStateMap.current[HAZE_KEY_OF_PAGE]
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End
    ) {
        LazyRow(
            modifier = modifier,
            reverseLayout = true,
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = textFieldAdviser.advises,
                key = { index, advise -> index }
            ) { index, advise ->
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .hazeEffectIfAvailable(hazeState, CircleShape)
                        .clickable {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val overrideInputSelect = advise.inputSelector
                            onSendClick(overrideInputSelect)
                            resetScroll()
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .animateItem(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp))
                {
                    when (advise) {
                        is TextFieldAdviser.WebContent -> {
                            Icon(
                                painter = painterResource(xcj.app.compose_share.R.drawable.ic_outline_language_24),
                                contentDescription = null
                            )
                            Text(
                                text = stringResource(xcj.app.appsets.R.string.send_as_web_content),
                                fontSize = 12.sp
                            )
                        }

                        is TextFieldAdviser.BaseUriContent -> {
                            Icon(
                                painter = painterResource(xcj.app.compose_share.R.drawable.ic_insert_drive_file_24),
                                contentDescription = null
                            )
                            Text(
                                text = stringResource(xcj.app.appsets.R.string.send_as_file),
                                fontSize = 12.sp
                            )
                        }

                        is TextFieldAdviser.ImageUriContent -> {
                            Icon(
                                painter = painterResource(xcj.app.compose_share.R.drawable.ic_photo_24),
                                contentDescription = null
                            )
                            Text(
                                text = stringResource(xcj.app.appsets.R.string.send_as_image),
                                fontSize = 12.sp
                            )

                            Icon(
                                modifier = Modifier.clickable {
                                    onRemoveAdviseClick(advise)
                                },
                                painter = painterResource(xcj.app.compose_share.R.drawable.ic_round_close_24),
                                contentDescription = null
                            )

                        }

                        is TextFieldAdviser.VideoUriContent -> {
                            Icon(
                                painter = painterResource(xcj.app.compose_share.R.drawable.ic_slow_motion_video_24),
                                contentDescription = null
                            )
                            Text(
                                text = stringResource(xcj.app.appsets.R.string.send_as_video),
                                fontSize = 12.sp
                            )
                            Icon(
                                modifier = Modifier.clickable {
                                    onRemoveAdviseClick(advise)
                                },
                                painter = painterResource(xcj.app.compose_share.R.drawable.ic_round_close_24),
                                contentDescription = null
                            )
                        }
                    }

                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun PendingAttachmentsSpace(
    attachments: List<PendingAttachment>,
    onRemoveAttachment: (PendingAttachment) -> Unit,
    onPreviewAttachment: (PendingAttachment) -> Unit,
) {
    val hazeState = LocalHazedStateMap.current[HAZE_KEY_OF_PAGE]
    val itemShape = CircleShape
    VerticalOverscrollBox2(modifier = Modifier.fillMaxWidth()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 220.dp)
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(
                items = attachments,
                key = { _, attachment -> attachment.contentUri }
            ) { _, attachment ->
                Row(
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .fillMaxWidth(0.72f)
                        .clip(itemShape)
                        .background(
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                            itemShape
                        )
                        .border(1.dp, MaterialTheme.colorScheme.outline, itemShape)
                        .hazeEffectIfAvailable(hazeState, itemShape)
                        .clickable { onPreviewAttachment(attachment) }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .animateItem(
                            fadeInSpec = tween(180),
                            placementSpec = tween(220),
                            fadeOutSpec = tween(240)
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (attachment.inputSelector) {
                        InputSelector.IMAGE -> {
                            AnyImage(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(MaterialTheme.shapes.medium),
                                model = attachment.previewModel
                                    ?: attachment.contentUri.toString()
                            )
                        }

                        InputSelector.VIDEO -> {
                            val videoPreview = attachment.previewModel
                            if (videoPreview != null) {
                                AnyImage(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(MaterialTheme.shapes.medium),
                                    model = videoPreview
                                )
                            } else {
                                AttachmentTypeThumbnail(
                                    iconRes = xcj.app.compose_share.R.drawable.ic_slow_motion_video_24
                                )
                            }
                        }

                        InputSelector.MUSIC -> {
                            AttachmentTypeThumbnail(
                                iconRes = xcj.app.compose_share.R.drawable.ic_audiotrack_24
                            )
                        }

                        else -> {
                            AttachmentTypeThumbnail(
                                iconRes = xcj.app.compose_share.R.drawable.ic_insert_drive_file_24
                            )
                        }
                    }
                    val mediaStoreData =
                        attachment.content as? MediaStoreDataUri
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = mediaStoreData?.displayName
                                ?: stringResource(
                                    attachmentLabelRes(attachment.inputSelector)
                                ),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val mediaSize = mediaStoreData?.sizeReadable
                        if (!mediaSize.isNullOrEmpty()) {
                            Text(
                                text = mediaSize,
                                fontSize = 10.sp,
                                maxLines = 1,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { onRemoveAttachment(attachment) },
                        painter = painterResource(xcj.app.compose_share.R.drawable.ic_round_close_24),
                        contentDescription = stringResource(xcj.app.appsets.R.string.remove)
                    )
                }
            }
        }
    }
}

@Composable
private fun AttachmentTypeThumbnail(
    iconRes: Int,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            modifier = Modifier.size(20.dp),
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AttachmentPreviewDialog(
    attachment: PendingAttachment,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            val context = LocalContext.current
            val isTextFile = attachment.isTextFile()
            var textContent by remember(attachment.contentUri) {
                mutableStateOf<String?>(null)
            }
            var textLoading by remember(attachment.contentUri) {
                mutableStateOf(isTextFile)
            }
            LaunchedEffect(attachment.contentUri, isTextFile) {
                if (!isTextFile) {
                    return@LaunchedEffect
                }
                textLoading = true
                textContent = withContext(Dispatchers.IO) {
                    runCatching {
                        attachment.contentUri.readTextLimited(context)
                    }.getOrNull()
                }
                textLoading = false
            }
            val previewModel = attachment.previewModel
                ?: attachment.contentUri.toString()
            if (isTextFile) {
                if (textLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = Color.White
                    )
                } else {
                    Text(
                        text = textContent
                            ?: stringResource(xcj.app.appsets.R.string.there_is_nothing_here),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 24.dp, top = 72.dp, end = 24.dp, bottom = 24.dp)
                            .verticalScroll(rememberScrollState()),
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                }
            } else {
                when (attachment.inputSelector) {
                    InputSelector.IMAGE,
                    InputSelector.VIDEO,
                        -> {
                        AnyImage(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            model = previewModel,
                            contentScale = ContentScale.Fit
                        )
                    }

                    InputSelector.MUSIC -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                modifier = Modifier.size(80.dp),
                                painter = painterResource(
                                    xcj.app.compose_share.R.drawable.ic_audiotrack_24
                                ),
                                contentDescription = null,
                                tint = Color.White
                            )
                            Text(
                                text = stringResource(attachmentLabelRes(attachment.inputSelector)),
                                color = Color.White
                            )
                        }
                    }

                    else -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                modifier = Modifier.size(80.dp),
                                painter = painterResource(
                                    xcj.app.compose_share.R.drawable.ic_insert_drive_file_24
                                ),
                                contentDescription = null,
                                tint = Color.White
                            )
                            Text(
                                text = stringResource(attachmentLabelRes(attachment.inputSelector)),
                                color = Color.White
                            )
                        }
                    }
                }

                if (attachment.inputSelector == InputSelector.VIDEO) {
                    Icon(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(56.dp),
                        painter = painterResource(
                            xcj.app.compose_share.R.drawable.ic_play_circle_filled_24
                        ),
                        contentDescription = null,
                        tint = Color.White
                    )
                }
            }

            Icon(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(onClick = onDismiss)
                    .padding(6.dp),
                painter = painterResource(xcj.app.compose_share.R.drawable.ic_round_close_24),
                contentDescription = stringResource(xcj.app.appsets.R.string.remove),
                tint = Color.White
            )
        }
    }
}

private fun PendingAttachment.isTextFile(): Boolean {
    val media = content as? MediaStoreDataUri
    val mimeType = media?.mimeType.orEmpty()
    if (mimeType.startsWith("text/")) {
        return true
    }
    if (mimeType in setOf(
            "application/json",
            "application/xml",
            "application/javascript",
            "application/x-yaml"
        )
    ) {
        return true
    }
    val name = media?.displayName ?: contentUri.lastPathSegment ?: return false
    val extension = name.substringAfterLast('.', "").lowercase()
    return extension in setOf(
        "txt", "md", "log", "json", "xml", "csv", "yml", "yaml",
        "ini", "conf", "properties", "kt", "kts", "java", "js", "ts",
        "html", "htm", "css", "sh", "py", "c", "cpp", "h", "gradle"
    )
}

private fun Uri.readTextLimited(
    context: Context,
    limit: Int = 512 * 1024,
): String {
    val reader = context.contentResolver
        .openInputStream(this)
        ?.bufferedReader()
        ?: return ""
    return reader.use { bufferedReader ->
        val builder = StringBuilder()
        val buffer = CharArray(4096)
        var total = 0
        while (total < limit) {
            val read = bufferedReader.read(buffer)
            if (read <= 0) {
                break
            }
            builder.append(buffer, 0, read)
            total += read
        }
        builder.toString()
    }
}

private fun attachmentLabelRes(inputSelector: Int): Int {
    return when (inputSelector) {
        InputSelector.IMAGE -> xcj.app.appsets.R.string.picture
        InputSelector.VIDEO -> xcj.app.appsets.R.string.video
        InputSelector.MUSIC -> xcj.app.appsets.R.string.audio
        else -> xcj.app.appsets.R.string.file
    }
}

@Composable
fun UserInputActionsSpace(
    modifier: Modifier = Modifier,
    textFieldValue: TextFieldValue,
    expandUserInput: Boolean,
    hasAttachments: Boolean,
    isShowJumpToLatestButton: Boolean,
    onExpandUserInputClick: () -> Unit,
    onInputMoreAction: (String) -> Unit,
    onSendClick: () -> Unit,
    onSearchIconClick: (String) -> Unit,
    onJumpToLatestClick: () -> Unit,
) {
    val context = LocalContext.current
    val hazeState = LocalHazedStateMap.current[HAZE_KEY_OF_PAGE]
    val hapticFeedback = LocalHapticFeedback.current
    val systemUseCase = LocalUseCaseOfSystem.current
    val nowSpaceContentUseCase = LocalUseCaseOfNowSpaceContent.current
    val mediaAudioRecorderUseCase = LocalUseCaseOfMediaAudioRecorder.current
    val coroutineScope = rememberCoroutineScope()
    var isShowAudioRecorder by remember {
        mutableStateOf(false)
    }
    Column(
        modifier = modifier
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 12.dp)
        ) {
            Row(
                modifier = Modifier.align(Alignment.CenterStart),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .hazeEffectIfAvailable(hazeState, CircleShape)
                        .clickable(onClick = {
                            onInputMoreAction("IM_CONTENT_SELECT_REQUEST")
                        })
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_round_add_24),
                        contentDescription = stringResource(xcj.app.appsets.R.string.more_action)
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .hazeEffectIfAvailable(hazeState, CircleShape)
                        .clickable(onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isShowAudioRecorder = true
                            coroutineScope.launch {
                                mediaAudioRecorderUseCase.startRecord(
                                    context, systemUseCase, nowSpaceContentUseCase
                                )
                            }
                        })
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_outline_keyboard_voice_24),
                        contentDescription = stringResource(xcj.app.appsets.R.string.voice_action),
                    )

                    AnimatedVisibility(isShowAudioRecorder) {
                        AudioRecordSpace(
                            onStopCallback = {
                                isShowAudioRecorder = false
                            })
                    }
                }
                AnimatedVisibility(isShowJumpToLatestButton) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .hazeEffectIfAvailable(hazeState, CircleShape)
                            .clickable(onClick = onJumpToLatestClick)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            painter = painterResource(xcj.app.compose_share.R.drawable.ic_keyboard_arrow_down_24),
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape),
                            contentDescription = null
                        )
                        Text(
                            modifier = Modifier,
                            text = stringResource(xcj.app.appsets.R.string.latest),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                modifier = Modifier.align(Alignment.CenterEnd),
                visible = textFieldValue.text.isNotEmpty() || hasAttachments,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .animateContentSize(
                            animationSpec = tween()
                        ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedContent(
                        targetState = expandUserInput, transitionSpec = {
                            fadeIn() togetherWith fadeOut()
                        }, contentAlignment = Alignment.Center
                    ) { targetExpandUserInput ->
                        val expandIconRes = if (targetExpandUserInput) {
                            xcj.app.compose_share.R.drawable.ic_round_close_fullscreen_24
                        } else {
                            xcj.app.compose_share.R.drawable.ic_open_in_full_24px
                        }
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .hazeEffectIfAvailable(hazeState, CircleShape)
                                .clickable(onClick = onExpandUserInputClick)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = expandIconRes),
                                contentDescription = stringResource(id = xcj.app.appsets.R.string.send)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .hazeEffectIfAvailable(hazeState, CircleShape)
                            .clickable(onClick = {
                                onSearchIconClick(textFieldValue.text)
                            })
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_round_search_24),
                            contentDescription = stringResource(id = xcj.app.appsets.R.string.search)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .hazeEffectIfAvailable(hazeState, CircleShape)
                            .clickable(onClick = onSendClick)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_send_24),
                            contentDescription = stringResource(id = xcj.app.appsets.R.string.send)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
fun AudioRecordSpace(
    modifier: Modifier = Modifier,
    onStopCallback: () -> Unit,
) {
    val context = LocalContext.current
    val conversationUseCase = LocalUseCaseOfConversation.current
    val mediaAudioRecorderUseCase = LocalUseCaseOfMediaAudioRecorder.current
    val recorderState by mediaAudioRecorderUseCase.recorderState
    val coroutineScope = rememberCoroutineScope()

    val stopCallback = remember {
        { shouldSend: Boolean ->
            onStopCallback()
            coroutineScope.launch {
                mediaAudioRecorderUseCase.stopRecord("UI click")
                if (!shouldSend) {
                    mediaAudioRecorderUseCase.cleanUp("user stop")
                    return@launch
                }
                val uriProvider = mediaAudioRecorderUseCase.getRecordFileUriProvider()
                if (uriProvider == null) {
                    return@launch
                }
                conversationUseCase.sendMessage(
                    context, InputSelector.VOICE, uriProvider
                )
            }
        }
    }

    LaunchedEffect(recorderState) {
        if (recorderState.seconds == recorderState.maxRecordSeconds) {
            PurpleLogger.current.d(TAG, "auto send record audio by reached max seconds!")
            val shouldSend = true
            stopCallback(shouldSend)
        }
    }
    val recordTextStyle = remember {
        TextStyle(
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        )
    }

    Row(
        modifier = modifier.animateContentSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedContent(
            targetState = recorderState.seconds,
            transitionSpec = {
                fadeIn(tween()) + slideInVertically(
                    tween(), initialOffsetY = { it }) togetherWith fadeOut(
                    tween()
                ) + slideOutVertically(tween(), targetOffsetY = { -it })
            },
            contentAlignment = Alignment.Center
        ) { targetSeconds ->
            Text(
                text = "${targetSeconds}s",
                style = recordTextStyle,
                maxLines = 1,
                softWrap = false
            )
        }
        if (recorderState.isStarted) {
            Row(
                modifier = Modifier.animateContentSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AudioRecordActionText(
                    text = stringResource(xcj.app.appsets.R.string.stop),
                    textStyle = recordTextStyle,
                    onClick = {
                        val shouldSend = false
                        stopCallback(shouldSend)
                    }
                )
                val textRes = if (recorderState.isPaused) {
                    xcj.app.appsets.R.string.resume
                } else {
                    xcj.app.appsets.R.string.pause
                }
                AudioRecordActionText(
                    text = stringResource(textRes),
                    textStyle = recordTextStyle,
                    onClick = {
                        if (recorderState.isPaused) {
                            mediaAudioRecorderUseCase.resumeRecord("UI click")
                        } else {
                            mediaAudioRecorderUseCase.pauseRecord("UI click")
                        }
                    }
                )

                if (recorderState.isPaused) {
                    AudioRecordActionText(
                        text = stringResource(xcj.app.appsets.R.string.send),
                        textStyle = recordTextStyle,
                        onClick = {
                            val shouldSend = true
                            stopCallback(shouldSend)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioRecordActionText(
    text: String,
    textStyle: TextStyle,
    onClick: () -> Unit,
) {
    Text(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        text = text,
        style = textStyle,
        maxLines = 1,
        softWrap = false
    )
}

@Composable
private fun UserInputTextSpace(
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    textFieldValue: TextFieldValue,
    receiveContentListener: ReceiveContentListener,
    expandUserInput: Boolean,
    keyboardShown: Boolean,
    focusState: Boolean,
    onTextChanged: (TextFieldValue) -> Unit,
    onTextFieldFocused: (Boolean) -> Unit,
    onSendClick: () -> Unit,
) {

    val context = LocalContext.current
    val hazeState = LocalHazedStateMap.current[HAZE_KEY_OF_PAGE]
    val activity = context.asComponentActivityOrNull()


    val userInputTargetHeight = getUserInputHeight(activity, expandUserInput)

    val userInputHeightState by animateDpAsState(
        targetValue = userInputTargetHeight, animationSpec = tween()
    )

    var lastFocusState by remember { mutableStateOf(false) }


    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .semantics {
                contentDescription =
                    ContextCompat.getString(context, xcj.app.appsets.R.string.input_something)
                keyboardShownProperty = keyboardShown
                //spk.setValue(keyboardShown)
            }) {
        val inputShape = if (expandUserInput) {
            MaterialTheme.shapes.extraLarge
        } else {
            CircleShape
        }
        val boxModifier = if (expandUserInput) {
            Modifier
                .height(userInputHeightState)
                .border(
                    2.dp,
                    MaterialTheme.colorScheme.primaryContainer,
                    inputShape
                )
                .clip(inputShape)
        } else {
            Modifier
                .height(userInputHeightState)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline,
                    inputShape
                )
                .clip(inputShape)

        }
        Box(
            modifier = boxModifier
                .hazeEffectIfAvailable(hazeState, inputShape)
        ) {

            BasicTextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp)
                    .align(Alignment.CenterStart)
                    .onFocusChanged { state ->
                        if (lastFocusState != state.isFocused) {
                            onTextFieldFocused(state.isFocused)
                        }
                        lastFocusState = state.isFocused
                    }
                    .contentReceiver(receiveContentListener),
                value = textFieldValue,
                onValueChange = {
                    onTextChanged(it)
                },
                keyboardActions = KeyboardActions(
                    onSend = {
                        onSendClick()
                    }),
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboardType, imeAction = ImeAction.Send
                ),
                maxLines = if (expandUserInput) {
                    Int.MAX_VALUE
                } else {
                    5
                },
                cursorBrush = SolidColor(LocalContentColor.current),
                textStyle = LocalTextStyle.current.copy(color = LocalContentColor.current)
            )

            val disableContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            if (textFieldValue.text.isEmpty() || !focusState) {
                Text(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 12.dp),
                    text = stringResource(xcj.app.appsets.R.string.text_something),
                    style = MaterialTheme.typography.bodyLarge.copy(color = disableContentColor)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

private fun getUserInputHeight(activity: ComponentActivity?, expand: Boolean): Dp {
    if (!expand) {
        return 64.dp
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return 640.dp
    }
    if (activity?.isLaunchedFromBubble == true) {
        return 320.dp
    } else {
        return 640.dp
    }
}

@Composable
private fun imMessageBubbleContentColor(
    appSetsModuleSettings: AppSetsModuleSettings,
    imMessage: IMMessage<*>,
): Color {
    return when (appSetsModuleSettings.imBubbleAlignment) {
        AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_ALL_START -> {
            MaterialTheme.colorScheme.onSecondaryContainer
        }

        AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_ALL_END -> {
            MaterialTheme.colorScheme.onTertiaryContainer
        }

        else -> {
            if (LocalAccountManager.isLoggedUser(imMessage.fromInfo.uid)) {
                MaterialTheme.colorScheme.onTertiaryContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            }
        }
    }
}

@Composable
private fun Modifier.imMessageBackgroundTextModifier(
    appSetsModuleSettings: AppSetsModuleSettings, imMessage: IMMessage<*>
): Modifier {
    return when (appSetsModuleSettings.imBubbleAlignment) {
        AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_ALL_START -> {
            this
                .background(
                    MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(
                        topStart = 2.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 20.dp
                    )
                )
                .widthIn(100.dp, max = TextFieldDefaults.MinWidth)
                .padding(12.dp)
        }

        AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_ALL_END -> {
            this
                .background(
                    MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(
                        topStart = 20.dp, topEnd = 2.dp, bottomEnd = 20.dp, bottomStart = 20.dp
                    )
                )
                .widthIn(100.dp, max = TextFieldDefaults.MinWidth)
                .padding(12.dp)
        }

        else -> {
            if (LocalAccountManager.isLoggedUser(imMessage.fromInfo.uid)) {
                this
                    .background(
                        MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(
                            topStart = 20.dp, topEnd = 2.dp, bottomEnd = 20.dp, bottomStart = 20.dp
                        )
                    )
                    .widthIn(100.dp, max = TextFieldDefaults.MinWidth)
                    .padding(12.dp)
            } else {
                this
                    .background(
                        MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(
                            topStart = 2.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 20.dp
                        )
                    )
                    .widthIn(100.dp, max = TextFieldDefaults.MinWidth)
                    .padding(12.dp)
            }
        }
    }
}

@Composable
private fun Modifier.imMessageBackgroundADModifier(imMessage: IMMessage<*>): Modifier {
    return if (LocalAccountManager.isLoggedUser(imMessage.fromInfo.uid)) {
        background(
            MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp)
            .padding(2.dp)
    } else {
        background(
            MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp)
            .padding(2.dp)
    }
}

@Composable
private fun Modifier.imMessageBackgroundLocationModifier(imMessage: IMMessage<*>): Modifier {
    return if (LocalAccountManager.isLoggedUser(imMessage.fromInfo.uid)) {
        background(
            MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp, max = TextFieldDefaults.MinWidth)
            .padding(2.dp)
    } else {
        background(
            MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp, max = TextFieldDefaults.MinWidth)
            .padding(2.dp)
    }
}

@Composable
private fun Modifier.imMessageBackgroundFileModifier(imMessage: IMMessage<*>): Modifier {
    return if (LocalAccountManager.isLoggedUser(imMessage.fromInfo.uid)) {
        background(
            MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp)
            .padding(2.dp)
    } else {
        background(
            MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp)
            .padding(2.dp)
    }
}

@Composable
private fun Modifier.imMessageBackgroundHTMLModifier(imMessage: IMMessage<*>): Modifier {
    return if (LocalAccountManager.isLoggedUser(imMessage.fromInfo.uid)) {
        background(
            MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp)
            .padding(2.dp)
    } else {
        background(
            MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp)
            .padding(2.dp)
    }
}

@Composable
private fun Modifier.imMessageBackgroundImageModifier(imMessage: IMMessage<*>): Modifier {
    return if (LocalAccountManager.isLoggedUser(imMessage.fromInfo.uid)) {
        background(
            MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp)
            .padding(2.dp)
    } else {
        background(
            MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp)
            .padding(2.dp)
    }
}

@Composable
private fun Modifier.imMessageBackgroundVideoModifier(imMessage: IMMessage<*>): Modifier {
    return if (LocalAccountManager.isLoggedUser(imMessage.fromInfo.uid)) {
        background(
            MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp)
            .padding(2.dp)
    } else {
        background(
            MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp)
            .padding(2.dp)
    }
}

@Composable
private fun Modifier.imMessageBackgroundVoiceModifier(imMessage: IMMessage<*>): Modifier {
    return if (LocalAccountManager.isLoggedUser(imMessage.fromInfo.uid)) {
        background(
            MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp)
            .padding(2.dp)
    } else {
        background(
            MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp)
            .padding(2.dp)
    }
}

@Composable
private fun Modifier.imMessageBackgroundMusicModifier(imMessage: IMMessage<*>): Modifier {
    return if (LocalAccountManager.isLoggedUser(imMessage.fromInfo.uid)) {
        background(
            MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp)
            .padding(2.dp)
    } else {
        background(
            MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.extraLarge
        )
            .widthIn(50.dp)
            .padding(2.dp)
    }
}

private data class PendingAttachment(
    val inputSelector: Int,
    val content: Any,
    val contentUri: Uri,
    val previewModel: Any? = null,
)

class TextFieldAdviser {

    abstract class Advise {
        var adopted: Boolean = false
        abstract var inputSelector: Int
    }

    data class WebContent(val uri: String, val tips: String? = null) : Advise() {
        override var inputSelector: Int = InputSelector.HTML
    }

    data class BaseUriContent(val uri: String, val tips: String? = null) : Advise() {
        override var inputSelector: Int = InputSelector.FILE
    }

    data class ImageUriContent(val uri: String, val tips: String? = null) : Advise() {
        override var inputSelector: Int = InputSelector.IMAGE
    }

    data class VideoUriContent(val uri: String, val tips: String? = null) : Advise() {
        override var inputSelector: Int = InputSelector.VIDEO
    }

    data class FileUriContent(val uri: String, val tips: String? = null) : Advise() {
        override var inputSelector: Int = InputSelector.FILE
    }

    data class MusicUriContent(val uri: String, val tips: String? = null) : Advise() {
        override var inputSelector: Int = InputSelector.MUSIC
    }

    private val _advise: MutableList<Advise> = mutableStateListOf()
    val advises: List<Advise> = _advise

    suspend fun makeAdviser(
        textFieldValue: TextFieldValue,
        receivedContents: SnapshotStateList<Uri>,
    ) {
        val advises = analysis(textFieldValue, receivedContents)
        _advise.clear()
        _advise.addAll(advises)
    }

    suspend fun analysis(
        textFieldValue: TextFieldValue,
        receivedContents: SnapshotStateList<Uri>,
    ): List<Advise> = withContext(Dispatchers.IO) {
        val results = mutableListOf<Advise>()
        if (textFieldValue.text.startWithHttpSchema()) {
            results.add(WebContent(textFieldValue.text))
        }
        if (textFieldValue.text.startsWith("content://") || textFieldValue.text.startsWith("file://")) {
            results.add(BaseUriContent(textFieldValue.text))
        }
        if (receivedContents.isNotEmpty()) {
            receivedContents.forEach { uri ->
                results.add(ImageUriContent(uri.toString()))
            }
        }
        return@withContext results
    }

    fun removeAdvise(advise: Advise) {
        _advise.remove(advise)
    }
}

@Composable
fun ComposeA() {
    DisposableEffect(true) {
        print("ComposeA DisposableEffect")
        onDispose {

        }
    }
    ComposeB()
}

@Composable
fun ComposeB() {
    SideEffect {
        print("ComposeB SideEffect")
    }
}



