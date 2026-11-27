@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package xcj.app.appsets.ui.compose.search

import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Brush.Companion.linearGradient
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import kotlinx.coroutines.launch
import xcj.app.appsets.cli.AppCommand
import xcj.app.appsets.im.Bio
import xcj.app.appsets.im.GenerativeAISessions
import xcj.app.appsets.im.IMObj
import xcj.app.appsets.im.Session
import xcj.app.appsets.server.model.Application
import xcj.app.appsets.server.model.GroupInfo
import xcj.app.appsets.server.model.ScreenMediaFileUrl
import xcj.app.appsets.server.model.UserInfo
import xcj.app.appsets.ui.compose.LocalUseCaseOfSearch
import xcj.app.appsets.usecase.ConversationUseCase
import xcj.app.appsets.ui.compose.PageRouteNames
import xcj.app.appsets.ui.compose.apps.SimpleApplicationList
import xcj.app.appsets.ui.compose.conversation.ConversationOverviewSimpleItemComponent
import xcj.app.appsets.ui.compose.custom_component.AnyImage
import xcj.app.appsets.ui.compose.custom_component.HorizontalOverscrollBox2
import xcj.app.appsets.ui.compose.custom_component.ShowNavBar
import xcj.app.appsets.ui.compose.custom_component.VerticalOverscrollBox
import xcj.app.appsets.ui.compose.outside.ScreensList
import xcj.app.appsets.ui.model.page_state.SearchPageUIState
import xcj.app.appsets.ui.model.state.SearchResult
import xcj.app.compose_share.components.DesignTextField
import xcj.app.compose_share.components.HAZE_KEY_OF_PAGE
import xcj.app.compose_share.components.LocalHazedStateMap
import xcj.app.compose_share.modifier.hazeEffectIfAvailable
import xcj.app.compose_share.modifier.hazeSourceIfAvailable
import xcj.app.compose_share.modifier.rememberHazeStateIfAvailable
import xcj.app.starter.android.util.PurpleLogger
import java.util.Locale

private const val TAG = "SearchPage"

@Composable
fun SearchPage(
    onBioClick: (Bio) -> Unit,
    onApplicationLongPress: (Application) -> Unit,
    onScreenMediaClick: (ScreenMediaFileUrl, List<ScreenMediaFileUrl>) -> Unit,
    onSessionClick: (Session) -> Unit,
    onCommandClick: (AppCommand) -> Unit,
) {

    ShowNavBar()
    val coroutineScope = rememberCoroutineScope()
    val searchUseCase = LocalUseCaseOfSearch.current
    val searchState by searchUseCase.searchPageUIState
    val hazeState = rememberHazeStateIfAvailable()
    val hazeStateMap = LocalHazedStateMap.current
    DisposableEffect(key1 = true, effect = {
        hazeStateMap[HAZE_KEY_OF_PAGE] = hazeState
        searchUseCase.attachToSearchFlow(coroutineScope)
        onDispose {
            hazeStateMap.remove(HAZE_KEY_OF_PAGE)
            searchUseCase.detachToSearchFlow()
        }
    })

    SearchResultsPage(
        searchPageUIState = searchState,
        onBioClick = onBioClick,
        onApplicationLongPress = onApplicationLongPress,
        onScreenMediaClick = onScreenMediaClick,
        onSessionClick = onSessionClick,
        onCommandClick = onCommandClick
    )
}

@Composable
fun SearchInputBar(
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit,
    onInputContent: (String) -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchUseCase = LocalUseCaseOfSearch.current
    val searchPageState by searchUseCase.searchPageUIState
    val focusRequester = remember {
        FocusRequester()
    }
    var inputContent by remember {
        mutableStateOf(TextFieldValue())
    }

    var textFiledIsFocused by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(key1 = true, block = {

        val searchKeywords = searchPageState.keywords
        if (!searchKeywords.isNullOrEmpty()) {
            inputContent = inputContent.copy(searchKeywords, TextRange(searchKeywords.length))
        }
        if (searchKeywords.isNullOrEmpty()) {
            //focusRequester.requestFocus()
        }
    })

    Box(modifier = modifier) {
        DesignTextField(
            value = inputContent.text,
            onValueChange = {
                inputContent = TextFieldValue(it)
                onInputContent(it)
            },
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = CircleShape
                )
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    shape = CircleShape
                )
                .focusRequester(focusRequester)
                .onFocusChanged {
                    textFiledIsFocused = it.hasFocus
                },
            leadingIcon = {
                Icon(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = {
                            if (textFiledIsFocused) {
                                focusRequester.freeFocus()
                                keyboardController?.hide()
                                textFiledIsFocused = false
                                return@clickable
                            }
                            onBackClick()
                        })
                        .padding(4.dp),
                    painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_arrow_back_24),
                    contentDescription = stringResource(id = xcj.app.appsets.R.string.return_)
                )
            },
            trailingIcon = {
                Icon(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            onInputContent(inputContent.text)
                        }
                        .padding(4.dp),
                    painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_round_search_24),
                    contentDescription = stringResource(xcj.app.appsets.R.string.search))
            },
            placeholder = {
                Text(text = stringResource(xcj.app.appsets.R.string.search))
            },
            maxLines = 1,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                unfocusedIndicatorColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent
            )
        )
    }
}

@Composable
fun searchBarBorderStroke(searchPageUIState: SearchPageUIState): BorderStroke {
    val targetWidth = if (searchPageUIState is SearchPageUIState.Searching) {
        2.dp
    } else {
        1.dp
    }
    val targetWidthState = animateDpAsState(
        targetValue = targetWidth,
        label = "search_border_stroke_animate",
        animationSpec = tween(450)
    )
    val outlineColor = MaterialTheme.colorScheme.outline
    val stroke by rememberUpdatedState(
        if (searchPageUIState is SearchPageUIState.Searching) {
            BorderStroke(
                targetWidthState.value, linearGradient(
                    0.0f to Color.Red,
                    0.2f to Color.Green,
                    0.4f to Color.Yellow,
                    0.6f to Color.Cyan,
                    0.8f to Color.Magenta,
                    1.0f to Color.Blue
                )
            )
        } else {
            BorderStroke(targetWidthState.value, SolidColor(outlineColor))
        }
    )
    return stroke
}

@Composable
fun SearchResultsPage(
    searchPageUIState: SearchPageUIState,
    onBioClick: (Bio) -> Unit,
    onApplicationLongPress: (Application) -> Unit,
    onScreenMediaClick: (ScreenMediaFileUrl, List<ScreenMediaFileUrl>) -> Unit,
    onSessionClick: (Session) -> Unit,
    onCommandClick: (AppCommand) -> Unit,
) {
    AnimatedContent(
        targetState = searchPageUIState, contentAlignment = Alignment.TopCenter, transitionSpec = {
            if (searchPageUIState is SearchPageUIState.SearchStart) {
                (fadeIn(
                    animationSpec = snap()
                ) + slideInVertically()).togetherWith(
                    fadeOut(
                        animationSpec = snap()
                    )
                )
            } else {
                (fadeIn(
                    animationSpec = tween(220)
                ) + scaleIn(
                    initialScale = 0.97f, animationSpec = tween(220)
                )).togetherWith(
                    (fadeOut(
                        animationSpec = tween(100)
                    ) + scaleOut(
                        targetScale = 1.02f, animationSpec = tween(100)
                    ))
                )
            }

        }) { targetSearchState ->
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            when (targetSearchState) {
                is SearchPageUIState.SearchStart -> {

                }

                is SearchPageUIState.Searching -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        LoadingIndicator()
                        Text(
                            text = stringResource(id = targetSearchState.tips)
                        )
                        targetSearchState.subTips?.let {
                            Text(
                                text = stringResource(id = it), fontSize = 12.sp
                            )
                        }
                    }
                }

                is SearchPageUIState.SearchFailed -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        targetSearchState.tips?.let {
                            Text(
                                text = stringResource(id = it)
                            )
                        }
                        targetSearchState.subTips?.let {
                            Text(
                                text = stringResource(id = it), fontSize = 12.sp
                            )
                        }
                    }

                }

                is SearchPageUIState.SearchSuccess -> {
                    if (targetSearchState.results.isEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            targetSearchState.tips?.let {
                                Text(
                                    text = stringResource(id = it)
                                )
                            }
                            targetSearchState.subTips?.let {
                                Text(
                                    text = stringResource(id = it), fontSize = 12.sp
                                )
                            }
                        }
                    } else {
                        SearchSuccessPages(
                            searchSuccess = targetSearchState,
                            onBioClick = onBioClick,
                            onScreenMediaClick = onScreenMediaClick,
                            onApplicationLongPress = onApplicationLongPress,
                            onSessionClick = onSessionClick,
                            onCommandClick = onCommandClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SearchSuccessPages(
    searchSuccess: SearchPageUIState.SearchSuccess,
    onBioClick: (Bio) -> Unit,
    onApplicationLongPress: (Application) -> Unit,
    onScreenMediaClick: (ScreenMediaFileUrl, List<ScreenMediaFileUrl>) -> Unit,
    onSessionClick: (Session) -> Unit,
    onCommandClick: (AppCommand) -> Unit,
) {
    val hazeState = LocalHazedStateMap.current[HAZE_KEY_OF_PAGE]
    val pagerState = rememberPagerState { searchSuccess.results.size }
    val coroutineScope = rememberCoroutineScope()
    Box {
        HorizontalPager(
            modifier = Modifier.hazeSourceIfAvailable(hazeState),
            state = pagerState,
            verticalAlignment = Alignment.Top
        )
        { index ->
            when (val searchResult = searchSuccess.results[index]) {
                is SearchResult.SearchedApplications -> {
                    SearchedApplicationsPage(
                        searchedApplications = searchResult,
                        onBioClick = onBioClick,
                        onApplicationLongPress = onApplicationLongPress
                    )
                }

                is SearchResult.SearchedUsers -> {
                    SearchedUsersPage(
                        searchedUsers = searchResult, onBioClick = onBioClick
                    )
                }

                is SearchResult.SearchedGroups -> {
                    SearchedGroupsPage(
                        searchedGroups = searchResult, onBioClick = onBioClick
                    )
                }

                is SearchResult.SearchedScreens -> {
                    SearchedScreensPage(
                        searchedScreens = searchResult,
                        onBioClick = onBioClick,
                        onScreenMediaClick = onScreenMediaClick
                    )
                }

                is SearchResult.SearchedGoods -> {
                    SearchedGoodsListPage(
                        searchedGoodsList = searchResult
                    )
                }

                is SearchResult.SearchedSessions -> {
                    SearchedSessionsPage(
                        searchedSessions = searchResult,
                        onSessionClick = onSessionClick
                    )
                }

                is SearchResult.SearchedCommands -> {
                    SearchedCommandsPage(
                        searchedCommands = searchResult,
                        onCommandClick = onCommandClick
                    )
                }
            }
        }
        StatusBarAreaGradient(
            modifier = Modifier.align(Alignment.TopCenter)
        )
        NavigationBarAreaGradient(
            modifier = Modifier.align(Alignment.BottomCenter)
        )
        if (searchSuccess.results.size > 1) {
            HorizontalOverscrollBox2(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 92.dp)
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    searchSuccess.results.forEachIndexed { index, searchResult ->
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .hazeEffectIfAvailable(hazeState, CircleShape)
                                .clickable {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(index)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val tabName = when (searchResult) {
                                is SearchResult.SearchedApplications -> {
                                    stringResource(xcj.app.appsets.R.string.application)
                                }

                                is SearchResult.SearchedUsers -> {
                                    stringResource(xcj.app.appsets.R.string.user)
                                }

                                is SearchResult.SearchedGroups -> {
                                    stringResource(xcj.app.appsets.R.string.group)
                                }

                                is SearchResult.SearchedScreens -> {
                                    "Screen"
                                }

                                is SearchResult.SearchedGoods -> {
                                    stringResource(xcj.app.appsets.R.string.goods)
                                }

                                is SearchResult.SearchedSessions -> {
                                    stringResource(xcj.app.appsets.R.string.session)
                                }

                                is SearchResult.SearchedCommands -> {
                                    stringResource(xcj.app.appsets.R.string.local_functions)
                                }
                            }
                            Text(
                                text = String.format(
                                    Locale.ENGLISH,
                                    "%s(%d)",
                                    tabName,
                                    searchResult.count
                                ),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusBarAreaGradient(
    modifier: Modifier = Modifier
) {
    val isSystemInDarkTheme = isSystemInDarkTheme()
    val gradientColors = listOf(
        if (isSystemInDarkTheme) {
            Color.Black
        } else {
            Color.White
        },
        Color.Transparent,
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(WindowInsets.systemBars.asPaddingValues().calculateTopPadding() + 12.dp)
            .background(
                brush = Brush.verticalGradient(
                    colors = gradientColors, startY = 0f, endY = Float.POSITIVE_INFINITY
                )
            ),
    ) {}
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NavigationBarAreaGradient(
    modifier: Modifier = Modifier
) {
    val isSystemInDarkTheme = isSystemInDarkTheme()
    val gradientColors = listOf(
        Color.Transparent,
        if (isSystemInDarkTheme) {
            Color.Black
        } else {
            Color.White
        },
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(
                WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues()
                    .calculateTopPadding() + 12.dp
            )
            .background(
                brush = Brush.verticalGradient(
                    colors = gradientColors, startY = 0f, endY = Float.POSITIVE_INFINITY
                )
            ),
    ) {}
}

@Composable
fun SearchedCommandsPage(
    modifier: Modifier = Modifier,
    searchedCommands: SearchResult.SearchedCommands,
    onCommandClick: (AppCommand) -> Unit,
) {
    VerticalOverscrollBox {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .widthIn(max = TextFieldDefaults.MinWidth * 2),
            contentPadding = PaddingValues(
                top = WindowInsets.systemBars.asPaddingValues().calculateTopPadding(),
                bottom = 150.dp
            )
        ) {
            items(
                items = searchedCommands.commands,
                key = { command -> command.id }
            ) { command ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCommandClick(command) }
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        painter = painterResource(command.iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                    Text(
                        text = stringResource(command.titleRes),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        painter = painterResource(
                            xcj.app.compose_share.R.drawable.ic_round_chevron_right_24
                        ),
                        contentDescription = stringResource(xcj.app.appsets.R.string.open),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}

@Composable
fun SearchedSessionsPage(
    modifier: Modifier = Modifier,
    searchedSessions: SearchResult.SearchedSessions,
    onSessionClick: (Session) -> Unit,
) {
    VerticalOverscrollBox {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .widthIn(max = TextFieldDefaults.MinWidth * 2),
            contentPadding = PaddingValues(
                top = WindowInsets.systemBars.asPaddingValues().calculateTopPadding(),
                bottom = 150.dp
            )
        ) {
            items(
                items = searchedSessions.sessions,
                key = { session -> session.id }
            ) { session ->
                val currentTabType = when {
                    session.imObj.bio is GenerativeAISessions.AIModelInfo ->
                        ConversationUseCase.AI

                    session.imObj is IMObj.IMGroup ->
                        ConversationUseCase.GROUP

                    else -> ConversationUseCase.USER
                }
                ConversationOverviewSimpleItemComponent(
                    modifier = Modifier.fillMaxWidth(),
                    currentTabType = currentTabType,
                    session = session,
                    onConversionSessionClick = onSessionClick
                )
            }
        }
    }
}

@Composable
fun SearchedGoodsListPage(
    modifier: Modifier = Modifier, searchedGoodsList: SearchResult.SearchedGoods
) {
    VerticalOverscrollBox {
        LazyColumn(
            modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(
                top = WindowInsets.systemBars.asPaddingValues().calculateTopPadding(),
                bottom = 150.dp
            )
        ) {
            items(
                items = searchedGoodsList.goodsList,
                key = { item -> item.id }
            ) { goods ->

            }
        }
    }
}

@Composable
fun SearchedScreensPage(
    modifier: Modifier = Modifier,
    searchedScreens: SearchResult.SearchedScreens,
    onBioClick: (Bio) -> Unit,
    onScreenMediaClick: (ScreenMediaFileUrl, List<ScreenMediaFileUrl>) -> Unit,
) {
    ScreensList(
        modifier = modifier.fillMaxSize(),
        pageRouteName = PageRouteNames.SearchPage,
        screens = searchedScreens.screens,
        onBioClick = onBioClick,
        onScreenMediaClick = onScreenMediaClick,
        onLoadMore = {})
}

@Composable
fun SearchedGroupsPage(
    modifier: Modifier = Modifier,
    searchedGroups: SearchResult.SearchedGroups,
    onBioClick: (Bio) -> Unit
) {
    VerticalOverscrollBox {
        LazyColumn(
            modifier = Modifier.widthIn(max = TextFieldDefaults.MinWidth * 2),
            contentPadding = PaddingValues(
                top = WindowInsets.systemBars.asPaddingValues().calculateTopPadding(),
                bottom = 150.dp
            )
        ) {
            items(
                items = searchedGroups.groups,
                key = GroupInfo::groupId
            ) { groupInfo ->
                SearchedGroupComponent(
                    modifier = Modifier.clickable {
                        onBioClick.invoke(groupInfo)
                    }, groupInfo = groupInfo
                )
            }
        }
    }
}

@Composable
fun SearchedUsersPage(
    searchedUsers: SearchResult.SearchedUsers,
    onBioClick: (Bio) -> Unit,
) {
    VerticalOverscrollBox {
        LazyColumn(
            modifier = Modifier.widthIn(max = TextFieldDefaults.MinWidth * 2),
            contentPadding = PaddingValues(
                top = WindowInsets.systemBars.asPaddingValues().calculateTopPadding(),
                bottom = 150.dp
            )
        ) {
            items(
                items = searchedUsers.users,
                key = UserInfo::uid
            ) { userInfo ->
                SearchedUserComponent(
                    modifier = Modifier.clickable {
                        onBioClick.invoke(userInfo)
                    }, userInfo = userInfo
                )
            }
        }
    }
}

@Composable
fun SearchedApplicationsPage(
    modifier: Modifier = Modifier,
    searchedApplications: SearchResult.SearchedApplications,
    onBioClick: (Bio) -> Unit,
    onApplicationLongPress: (Application) -> Unit
) {
    SimpleApplicationList(
        apps = searchedApplications.applications,
        pageRouteName = PageRouteNames.SearchPage,
        onBioClick = onBioClick,
        onApplicationLongPress = onApplicationLongPress
    )
}


@Composable
fun SearchedUserComponent(modifier: Modifier, userInfo: UserInfo) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnyImage(
            modifier = Modifier
                .size(48.dp)
                .background(
                    color = MaterialTheme.colorScheme.outline, shape = MaterialTheme.shapes.large
                )
                .clip(MaterialTheme.shapes.large), model = userInfo.bioUrl
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = userInfo.bioName ?: "")
            Text(text = userInfo.introduction ?: "", fontSize = 10.sp)
        }
    }
}

@Composable
fun SearchedGroupComponent(modifier: Modifier, groupInfo: GroupInfo) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnyImage(
            modifier = Modifier
                .size(48.dp)
                .background(
                    color = MaterialTheme.colorScheme.outline, shape = MaterialTheme.shapes.large
                )
                .clip(MaterialTheme.shapes.large), model = groupInfo.bioUrl
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = groupInfo.bioName ?: "")
            Text(text = groupInfo.introduction ?: "", fontSize = 10.sp)
        }
    }
}