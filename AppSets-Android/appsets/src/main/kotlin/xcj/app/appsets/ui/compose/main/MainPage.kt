package xcj.app.appsets.ui.compose.main

import android.annotation.SuppressLint
import android.os.Bundle
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavDirections
import androidx.navigation.NavGraph
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import xcj.app.appsets.ui.compose.LocalNavControllers
import xcj.app.appsets.ui.compose.LocalQuickStepContentHandlerRegistry
import xcj.app.appsets.ui.compose.LocalUseCaseOfAppCreation
import xcj.app.appsets.ui.compose.LocalUseCaseOfApps
import xcj.app.appsets.ui.compose.LocalUseCaseOfConversation
import xcj.app.appsets.ui.compose.LocalUseCaseOfGroupInfo
import xcj.app.appsets.ui.compose.LocalUseCaseOfMediaAudioRecorder
import xcj.app.appsets.ui.compose.LocalUseCaseOfNavigation
import xcj.app.appsets.ui.compose.LocalUseCaseOfNowSpaceContent
import xcj.app.appsets.ui.compose.LocalUseCaseOfQRCode
import xcj.app.appsets.ui.compose.LocalUseCaseOfScreen
import xcj.app.appsets.ui.compose.LocalUseCaseOfScreenPost
import xcj.app.appsets.ui.compose.LocalUseCaseOfSearch
import xcj.app.appsets.ui.compose.LocalUseCaseOfSystem
import xcj.app.appsets.ui.compose.LocalUseCaseOfUserInfo
import xcj.app.appsets.ui.compose.PageRouteNames
import xcj.app.appsets.ui.compose.log.FloatingLogWindow
import xcj.app.appsets.ui.compose.quickstep.QuickStepContentHandlerRegistry
import xcj.app.appsets.ui.model.state.NowSpaceContent
import xcj.app.appsets.ui.viewmodel.MainViewModel
import xcj.app.compose_share.components.AudioNowSpaceContentSink
import xcj.app.compose_share.components.BackStackMenuHandler
import xcj.app.compose_share.components.BottomSheetContainer
import xcj.app.compose_share.components.HAZE_KEY_OF_MAIN
import xcj.app.compose_share.components.LocalAudioNowSpaceContentSink
import xcj.app.compose_share.components.LocalBackStackMenuHandler
import xcj.app.compose_share.components.LocalHazedStateMap
import xcj.app.compose_share.components.LocalNavigationBarVisibleState
import xcj.app.compose_share.components.LocalUseCaseOfComposeDynamic
import xcj.app.compose_share.components.LocalVisibilityComposeStateProvider
import xcj.app.compose_share.modifier.rememberHazeStateIfAvailable
import xcj.app.compose_share.ui.viewmodel.VisibilityComposeStateViewModel.Companion.bottomSheetState
import xcj.app.compose_share.ui.viewmodel.VisibilityComposeStateViewModel.Companion.immerseContentState
import xcj.app.music.LocalUseCaseOfMediaRemoteExo
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.android.util.UriProvider
import xcj.app.starter.test.LocalPurple
import kotlin.time.Duration.Companion.milliseconds

private const val TAG = "MainPages"

const val KEY_MAIN_NAVI_CONTROLLER = "MAIN_NAVI_CONTROLLER"

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun MainPage() {

    val viewModel = viewModel<MainViewModel>()
    val navController = rememberNavController()
    val pendingUserProfileId by viewModel.pendingUserProfileId
    LaunchedEffect(pendingUserProfileId) {
        val uid = pendingUserProfileId ?: return@LaunchedEffect
        viewModel.consumePendingUserProfile()
        navController.navigate(PageRouteNames.UserProfilePage) {
            launchSingleTop = true
        }
        viewModel.userInfoUseCase.updateCurrentUserInfoByUid(uid)
    }
    val quickStepContentHandlerRegistry = remember {
        QuickStepContentHandlerRegistry()
    }
    val hazeState = rememberHazeStateIfAvailable()
    var firstFrameDrawn by remember { mutableStateOf(false) }
    // Keep a stable map instance so attaching Haze after the first frame only
    // invalidates the composables that read the state, instead of recomposing
    // the whole screen subtree.
    val hazeStateMap = remember {
        mutableStateMapOf<String, dev.chrisbanes.haze.HazeState?>()
    }
    LaunchedEffect(Unit) {
        // Keep blur effects and non-critical overlays off the first-frame
        // critical path. Waiting for two frame callbacks guarantees that the
        // first content frame has already been drawn before they are attached.
        withFrameNanos { }
        withFrameNanos { }
        hazeStateMap[HAZE_KEY_OF_MAIN] = hazeState
        firstFrameDrawn = true
    }
    val startPageRoute by remember {
        derivedStateOf {
            viewModel.navigationUseCase.getStartPageRoute()
        }
    }
    val context = LocalContext.current
    val backStackMenuState = remember { BackStackMenuState() }
    val recentSessionsMenuState = remember { RecentSessionsMenuState() }
    val recentSessionsMenuHandler = remember(recentSessionsMenuState) {
        object : RecentSessionsMenuHandler {
            override fun open(
                items: List<RecentSessionMenuItem>,
                anchorCenter: Offset,
            ) {
                if (items.isNotEmpty()) {
                    recentSessionsMenuState.show(items, anchorCenter)
                }
            }
        }
    }
    val backStackMenuHandler = remember(navController, backStackMenuState, context) {
        object : BackStackMenuHandler {
            override fun open(anchorCenter: Offset) {
                val currentEntryId = navController.currentBackStackEntry?.id
                val entries = navController.currentBackStack.value.filter {
                    it.destination !is NavGraph && it.destination.route != null
                }
                if (entries.size <= 1) {
                    return
                }
                val items = entries.asReversed().map { entry ->
                    val isCurrent = entry.id == currentEntryId
                    BackStackMenuItem(
                        id = entry.id,
                        title = backStackTitle(
                            context,
                            entry.destination.route.orEmpty()
                        ),
                        isCurrent = isCurrent,
                        onClick = {
                            if (!isCurrent) {
                                navController.popBackStack(entry.destination.id, false)
                            }
                        }
                    )
                }
                backStackMenuState.show(items, anchorCenter)
            }
        }
    }

    CompositionLocalProvider(
        LocalUseCaseOfNavigation provides viewModel.navigationUseCase,
        LocalUseCaseOfComposeDynamic provides viewModel.composeDynamicUseCase,
        LocalUseCaseOfSystem provides viewModel.systemUseCase,
        LocalUseCaseOfScreenPost provides viewModel.screenPostUseCase,
        LocalUseCaseOfSearch provides viewModel.searchUseCase,
        LocalUseCaseOfQRCode provides viewModel.qrCodeUseCase,
        LocalUseCaseOfAppCreation provides viewModel.appCreationUseCase,
        LocalUseCaseOfGroupInfo provides viewModel.groupInfoUseCase,
        LocalUseCaseOfScreen provides viewModel.screensUseCase,
        LocalUseCaseOfMediaRemoteExo provides viewModel.mediaRemoteExoUseCase,
        LocalUseCaseOfMediaAudioRecorder provides viewModel.mediaAudioRecorderUseCase,
        LocalUseCaseOfConversation provides viewModel.conversationUseCase,
        LocalUseCaseOfApps provides viewModel.appsUseCase,
        LocalUseCaseOfUserInfo provides viewModel.userInfoUseCase,
        LocalUseCaseOfNowSpaceContent provides viewModel.nowSpaceContentUseCase,
        LocalNavControllers provides mapOf(KEY_MAIN_NAVI_CONTROLLER to navController),
        LocalVisibilityComposeStateProvider provides viewModel,
        LocalQuickStepContentHandlerRegistry provides quickStepContentHandlerRegistry,
        LocalHazedStateMap provides hazeStateMap,
        LocalNavigationBarVisibleState provides viewModel.navigationUseCase.barVisible,
        LocalAudioNowSpaceContentSink provides remember {
            object : AudioNowSpaceContentSink {
                override fun setAudioContent(uriString: String) {
                    viewModel.nowSpaceContentUseCase.setAudioPlayerContent(
                        NowSpaceContent.AudioPlayer(
                            uriProvider = UriProvider.fromUri(
                                android.net.Uri.parse(uriString)
                            )
                        )
                    )
                }
            }
        },
        LocalBackStackMenuHandler provides backStackMenuHandler,
        LocalRecentSessionsMenuHandler provides recentSessionsMenuHandler
    ) {
        Surface {
            OnScaffoldLaunch()
            Box {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .mainScaffoldHandle(),
                ) {

                    MainNaviHostPagesContainer(
                        modifier = Modifier.fillMaxSize(),
                        startPageRoute = startPageRoute,
                        hostContextName = MainActivity.TAG
                    )

                    NavigationBarContainer(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                    )
                    BottomSheetContainer()
                }

                if (firstFrameDrawn) {
                    ImmerseContentContainer()

                    NowSpaceContainer()

                    FloatingLogWindow()

                    BackStackMenuOverlay(state = backStackMenuState)

                    RecentSessionsMenuOverlay(state = recentSessionsMenuState)
                }
            }
        }
    }
}

@Composable
private fun OnScaffoldLaunch() {
    val context = LocalContext.current
    val nowSpaceContentUseCase = LocalUseCaseOfNowSpaceContent.current
    val navigationUseCase = LocalUseCaseOfNavigation.current
    val visibilityComposeStateProvider = LocalVisibilityComposeStateProvider.current
    val localQuickStepContentHandlerRegistry = LocalQuickStepContentHandlerRegistry.current
    val navController = LocalNavControllers.current[KEY_MAIN_NAVI_CONTROLLER]
    val nowSpaceContents = nowSpaceContentUseCase.contents

    val appVersionChecked: NowSpaceContent.AppVersionChecked? by remember {
        derivedStateOf {
            nowSpaceContents.firstOrNull { it is NowSpaceContent.AppVersionChecked } as? NowSpaceContent.AppVersionChecked
        }
    }

    LaunchedEffect(Unit) {
        val bottomSheetState = visibilityComposeStateProvider.bottomSheetState()
        bottomSheetState.markComposeAvailableState(true)
    }
    LaunchedEffect(Unit) {
        try {
            withTimeoutOrNull(5_000L.milliseconds) {
                LocalPurple.current.awaitReady()
            }
        } catch (cancellationException: CancellationException) {
            throw cancellationException
        } catch (throwable: Throwable) {
            PurpleLogger.current.e(
                "MainPages",
                "wait for Purple readiness failed, use default tab settings",
                throwable
            )
        }
        // The first composition may happen before module settings finish
        // loading. Rebuild tabs once settings are ready, then restore the
        // selection for the current route.
        navigationUseCase.initTabItems()
        navigationUseCase.currentRouteState.value?.let { route ->
            navigationUseCase.invalidateTabItemsOnRouteChanged(route, "Purple ready")
        }
    }
    LaunchedEffect(key1 = appVersionChecked, block = {
        appVersionChecked?.let {
            if (it.updateCheckResult.forceUpdate == true) {
                navigationUseCase.barVisible.value = false
            }
        }
    })

    DisposableEffect(key1 = Unit, effect = {
        navigationUseCase.initTabItems()
        val destinationChangedListener: NavController.OnDestinationChangedListener =
            NavController.OnDestinationChangedListener { _, destination, _ ->
                val bottomSheetState = visibilityComposeStateProvider.bottomSheetState()
                bottomSheetState.hide()
                navigationUseCase.invalidateTabItemsOnRouteChanged(
                    destination.route,
                    "On Destination Changed"
                )
            }
        navController?.addOnDestinationChangedListener(destinationChangedListener)

        QuickStepContentHandlerRegistry.initHandlers(context, localQuickStepContentHandlerRegistry)

        onDispose {
            navController?.removeOnDestinationChangedListener(destinationChangedListener)
            QuickStepContentHandlerRegistry.deInitHandlers(localQuickStepContentHandlerRegistry)
        }
    })
}

const val BLUR_RADIUS_MAX = 30f

@Composable
private fun Modifier.mainScaffoldHandle(): Modifier = composed {
    val visibilityComposeStateProvider = LocalVisibilityComposeStateProvider.current
    val immerseContentState = visibilityComposeStateProvider.immerseContentState()
    val renderEffectAnimateState = remember {
        AnimationState(0f)
    }
    val coroutineScope = rememberCoroutineScope()
    LaunchedEffect(immerseContentState.isShow) {
        coroutineScope.launch {
            val target = if (immerseContentState.isShow) {
                BLUR_RADIUS_MAX
            } else {
                0f
            }
            renderEffectAnimateState.animateTo(target)
        }
    }
    graphicsLayer {
        if (immerseContentState.isShow) {
            renderEffect =
                BlurEffect(
                    renderEffectAnimateState.value,
                    renderEffectAnimateState.value
                )
        }
    }
}

@SuppressLint("RestrictedApi")
fun NavHostController.navigateWithBundle(
    route: String,
    bundleCreator: () -> Bundle,
) {
    val destinationId = findDestination(route)?.id
    if (destinationId == null) {
        PurpleLogger.current.d(
            TAG,
            "navigateWithBundle, route:$route, destinationId is null, return"
        )
        return
    }
    val navDirections: NavDirections = object : NavDirections {
        override val actionId: Int = destinationId
        override val arguments: Bundle = bundleCreator()
    }
    navigate(navDirections)
}

fun NavHostController.navigateWithClearStack(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            inclusive = true
        }
        launchSingleTop = true
    }
}