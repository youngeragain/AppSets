@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)

package xcj.app.appsets.ui.compose.content_selection

import android.Manifest
import android.graphics.Color
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.result.PickVisualMediaRequest.Builder
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.SingleMimeType
import androidx.camera.view.PreviewView
import androidx.camera.view.PreviewView.ImplementationMode
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import xcj.app.appsets.ui.compose.LocalUseCaseOfNowSpaceContent
import xcj.app.appsets.ui.compose.LocalUseCaseOfSystem
import xcj.app.appsets.ui.compose.camera.CameraComponents
import xcj.app.appsets.ui.compose.content_selection.ContentSelectionResult.RichMediaContentSelectionResult
import xcj.app.appsets.ui.compose.custom_component.AnyImage
import xcj.app.appsets.ui.compose.custom_component.LoadMoreHandler
import xcj.app.compose_share.components.VerticalOverscrollBox2
import xcj.app.starter.android.ActivityThemeInterface
import xcj.app.starter.android.SystemContentSelectionCallback
import xcj.app.starter.android.ktx.asComponentActivityOrNull
import xcj.app.starter.android.ui.model.PlatformPermissionsUsage
import xcj.app.starter.android.usecase.PlatformUseCase
import xcj.app.starter.android.util.UriProvider
import xcj.app.starter.android.util.model.MediaStoreDataUri
import xcj.app.starter.android.util.model.isAudioType
import xcj.app.starter.android.util.model.isImageType
import xcj.app.starter.android.util.model.isVideoType
import java.io.File

/** Width reserved on the left for the floating vertical tab rail. */
private val SelectionSideTabSpace = 72.dp

/** Zero when only one selection type exists, so the content can use the full width. */
private val LocalSelectionSideTabSpace = staticCompositionLocalOf { SelectionSideTabSpace }

/**
 * Preferred size of one media grid cell. The column count is derived from the
 * available width so phones show three comfortable columns instead of four
 * cramped ones, while tablets and landscape show more.
 */
private val SelectionGridTargetCellSize = 104.dp

sealed interface ContentSelectionPageState {
    object StartPrompt : ContentSelectionPageState
    object AppImplementation : ContentSelectionPageState
    data class SystemImplConfirm(
        val systemSelectedContents: List<UriProvider>
    ) : ContentSelectionPageState

    data class AppImplConfirm(
        val contents: List<UriProvider>,
        val result: ContentSelectionResult<*>,
    ) : ContentSelectionPageState
}

@Composable
fun ContentSelectionPromptSheetContent(
    contentSelectionRequest: ContentSelectionRequest,
    shouldConfirmIfUseSystemImplementation: Boolean = true,
    onContentSelected: (ContentSelectionResult<*>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val nowSpaceContentUseCase = LocalUseCaseOfNowSpaceContent.current
    val systemUseCase = LocalUseCaseOfSystem.current
    val coroutineScope = rememberCoroutineScope()
    var contentSelectionPageState by remember {
        mutableStateOf<ContentSelectionPageState>(ContentSelectionPageState.StartPrompt)
    }
    val launchSystemContentSelection: () -> Unit = {
        val activity = context.asComponentActivityOrNull()
        if (activity is ActivityThemeInterface) {
            val systemContentSelectionCallback =
                object : SystemContentSelectionCallback {
                    override fun onSystemContentSelected(content: UriProvider) {
                        if (shouldConfirmIfUseSystemImplementation) {
                            contentSelectionPageState =
                                ContentSelectionPageState.SystemImplConfirm(listOf(content))
                        } else {
                            val results =
                                RichMediaContentSelectionResult(
                                    contentSelectionRequest,
                                    contentSelectionRequest.defaultSelectionType
                                ) { listOf(content) }
                            onContentSelected(results)
                            onDismiss()
                        }
                    }

                    override fun onSystemContentSelected(contents: List<UriProvider>) {
                        if (shouldConfirmIfUseSystemImplementation) {
                            contentSelectionPageState =
                                ContentSelectionPageState.SystemImplConfirm(contents)
                        } else {
                            val results =
                                RichMediaContentSelectionResult(
                                    contentSelectionRequest,
                                    contentSelectionRequest.defaultSelectionType
                                ) { contents }
                            onContentSelected(results)
                            onDismiss()
                        }
                    }
                }
            activity.setSystemContentSelectionCallback(systemContentSelectionCallback)
            val activityResultLauncher =
                activity.getActivityResultLauncher(
                    ActivityResultContracts.PickVisualMedia::class.java,
                    null
                )
            val singleMimeType =
                SingleMimeType(contentSelectionRequest.defaultSelectionType)
            activityResultLauncher?.launch(
                Builder().setMediaType(singleMimeType).build()
            )
        }
    }
    Box {
        AnimatedContent(
            targetState = contentSelectionPageState,
            contentAlignment = Alignment.TopCenter,
            transitionSpec = {
                val isReselect =
                    (initialState is ContentSelectionPageState.AppImplConfirm ||
                            initialState is ContentSelectionPageState.SystemImplConfirm) &&
                            targetState is ContentSelectionPageState.AppImplementation
                if (isReselect) {
                    // Reselect glides back to the picker instead of quietly
                    // fading, so the action feels connected to the previous
                    // selection step.
                    (fadeIn(tween(200)) + slideInHorizontally(
                        initialOffsetX = { -it / 10 },
                        animationSpec = spring(
                            dampingRatio = 0.80f,
                            stiffness = Spring.StiffnessMedium
                        )
                    ) + scaleIn(
                        initialScale = 0.97f,
                        animationSpec = tween(
                            durationMillis = 260,
                            easing = FastOutSlowInEasing
                        )
                    )).togetherWith(
                        fadeOut(tween(120)) + slideOutHorizontally(
                            targetOffsetX = { it / 12 },
                            animationSpec = tween(
                                durationMillis = 220,
                                easing = FastOutSlowInEasing
                            )
                        ) + scaleOut(
                            targetScale = 0.98f,
                            animationSpec = tween(
                                durationMillis = 200,
                                easing = FastOutSlowInEasing
                            )
                        )
                    ).using(
                        SizeTransform(clip = false, sizeAnimationSpec = { _, _ -> tween(0) })
                    )
                } else {
                    // Keep the other page changes quiet: inner lists/selection
                    // animations should not replay just because the sheet moved
                    // to another step.
                    fadeIn(tween(80))
                        .togetherWith(fadeOut(tween(60)))
                        .using(
                            SizeTransform(clip = false, sizeAnimationSpec = { _, _ -> tween(0) })
                        )
                }
            }
        ) { targetContentSelectionPageState ->
            when (targetContentSelectionPageState) {
                is ContentSelectionPageState.StartPrompt -> {
                    ContentSelectPromptContent(
                        onUseSystemImplClick = launchSystemContentSelection,
                        onUseAppImplClick = {
                            val platformFilePermission =
                                PlatformPermissionsUsage.provideFilePermission(context)
                            if (!platformFilePermission.granted) {
                                onDismiss()
                                coroutineScope.launch {
                                    systemUseCase.showPlatformPermissionUsageTipsIfNeeded(
                                        nowSpaceContentUseCase = nowSpaceContentUseCase
                                    )
                                }
                                return@ContentSelectPromptContent
                            }
                            contentSelectionPageState = ContentSelectionPageState.AppImplementation
                        }
                    )
                }

                is ContentSelectionPageState.AppImplementation -> {
                    AppImplContentSelectionContent(
                        contentSelectionRequest = contentSelectionRequest,
                        onContentSelected = { contentSelectionResult ->
                            val mediaResult =
                                contentSelectionResult as? RichMediaContentSelectionResult
                            if (mediaResult == null ||
                                mediaResult.selectedProvider.provide().isEmpty()
                            ) {
                                onContentSelected(contentSelectionResult)
                                onDismiss()
                            } else {
                                contentSelectionPageState =
                                    ContentSelectionPageState.AppImplConfirm(
                                        contents = mediaResult.selectedProvider.provide(),
                                        result = contentSelectionResult
                                    )
                            }
                        },
                    )
                }

                is ContentSelectionPageState.AppImplConfirm -> {
                    val result = targetContentSelectionPageState.result
                    SelectionConfirmContent(
                        contents = targetContentSelectionPageState.contents,
                        onSystemReselect = launchSystemContentSelection,
                        onAppReselect = {
                            contentSelectionPageState =
                                ContentSelectionPageState.AppImplementation
                        },
                        onConfirm = {
                            onContentSelected(result)
                            onDismiss()
                        }
                    )
                }

                is ContentSelectionPageState.SystemImplConfirm -> {
                    SystemImplContentSelectionConfirmContent(
                        systemImplConfirm = targetContentSelectionPageState,
                        onSystemReselect = launchSystemContentSelection,
                        onAppReselect = {
                            contentSelectionPageState =
                                ContentSelectionPageState.AppImplementation
                        },
                        onConfirm = {
                            val selectedContents =
                                targetContentSelectionPageState.systemSelectedContents
                            val results =
                                RichMediaContentSelectionResult(
                                    contentSelectionRequest,
                                    contentSelectionRequest.defaultSelectionType
                                ) { selectedContents }
                            onContentSelected(results)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SystemImplContentSelectionConfirmContent(
    modifier: Modifier = Modifier,
    systemImplConfirm: ContentSelectionPageState.SystemImplConfirm,
    onSystemReselect: () -> Unit,
    onAppReselect: () -> Unit,
    onConfirm: () -> Unit,
) {
    SelectionConfirmContent(
        modifier = modifier,
        contents = systemImplConfirm.systemSelectedContents,
        onSystemReselect = onSystemReselect,
        onAppReselect = onAppReselect,
        onConfirm = onConfirm
    )
}

@Composable
private fun SelectionConfirmContent(
    modifier: Modifier = Modifier,
    contents: List<UriProvider>,
    onSystemReselect: () -> Unit,
    onAppReselect: () -> Unit,
    onConfirm: () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.965f),
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SelectedContentsStack(
            contents = contents,
            modifier = Modifier.fillMaxSize()
        )
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    modifier = Modifier.size(16.dp),
                    painter = painterResource(
                        xcj.app.compose_share.R.drawable.ic_round_check_24
                    ),
                    contentDescription = null
                )
                Text(
                    text = contents.size.toString(),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SelectionActionPill(
                modifier = Modifier.weight(1f),
                text = stringResource(xcj.app.appsets.R.string.system_content_selection),
                onClick = onSystemReselect
            )
            SelectionActionPill(
                modifier = Modifier.weight(1f),
                text = stringResource(xcj.app.appsets.R.string.app_custom_content_selection),
                onClick = onAppReselect
            )
            // Keep the confirm action neutral instead of using a strong accent
            // or inverted fill.
            SelectionActionPill(
                modifier = Modifier.weight(1f),
                text = stringResource(xcj.app.appsets.R.string.ok),
                onClick = onConfirm
            )
        }
    }
}

@Composable
private fun SelectionActionPill(
    modifier: Modifier = Modifier,
    text: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .height(46.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SelectedContentsStack(
    contents: List<UriProvider>,
    modifier: Modifier = Modifier,
) {
    if (contents.isEmpty()) {
        return
    }
    if (contents.size == 1) {
        BoxWithConstraints(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            val side = if (maxWidth * 0.86f < maxHeight * 0.62f) {
                maxWidth * 0.86f
            } else {
                maxHeight * 0.62f
            }
            var entered by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { entered = true }
            val scaleProgress by animateFloatAsState(
                targetValue = if (entered) 1f else 0f,
                animationSpec = spring(
                    // Quick settle with only a hint of overshoot so the card
                    // still feels alive without the old low-damping wobble.
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "single_selection_scale"
            )
            val fadeProgress by animateFloatAsState(
                targetValue = if (entered) 1f else 0f,
                animationSpec = tween(140),
                label = "single_selection_fade"
            )
            SelectedContentCard(
                uriProvider = contents.first(),
                modifier = Modifier
                    .size(side)
                    .graphicsLayer {
                        alpha = fadeProgress
                        val scale = 0.88f + 0.12f * scaleProgress
                        scaleX = scale
                        scaleY = scale
                    },
                contentScale = ContentScale.Fit
            )
        }
        return
    }

    var expanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    BoxWithConstraints(
        modifier = modifier.clickable(
            interactionSource = interactionSource,
            indication = null
        ) {
            expanded = !expanded
        },
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = expanded,
            transitionSpec = {
                (fadeIn(tween(170)) + scaleIn(
                    initialScale = 0.92f,
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMedium
                    )
                )).togetherWith(
                    fadeOut(tween(110)) + scaleOut(targetScale = 0.96f)
                )
            },
            label = "selection_preview_layout",
            contentAlignment = Alignment.Center
        ) { isFlat ->
            if (isFlat) {
                FlatSelectionRow(
                    contents = contents,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                StackedSelectionCards(
                    contents = contents,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun StackedSelectionCards(
    contents: List<UriProvider>,
    modifier: Modifier = Modifier,
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val visibleCount = minOf(contents.size, 6)
        val cardWidth = if (maxWidth * 0.54f < 260.dp) {
            maxWidth * 0.54f
        } else {
            260.dp
        }
        val cardHeight = if (maxHeight * 0.46f < 340.dp) {
            maxHeight * 0.46f
        } else {
            340.dp
        }
        // Back-to-front, with a short staggered fan-out on entry. The spring
        // keeps a small amount of life but settles quickly instead of
        // wobbling for a long tail.
        for (index in (visibleCount - 1) downTo 0) {
            val depth = index
            val direction = if (index % 2 == 0) 1 else -1
            val progress = remember { Animatable(0f) }
            val fade = remember { Animatable(0f) }
            LaunchedEffect(entered) {
                if (entered) {
                    delay(index * 32L)
                    launch {
                        fade.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(150)
                        )
                    }
                    progress.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                } else {
                    progress.snapTo(0f)
                    fade.snapTo(0f)
                }
            }
            SelectedContentCard(
                uriProvider = contents[index],
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        val value = progress.value
                        translationX = direction * depth * 16.dp.toPx() * value
                        translationY = -depth * 12.dp.toPx() * value
                        rotationZ = direction * depth * 2.8f * value
                        val scale = 0.86f + 0.14f * value
                        scaleX = scale
                        scaleY = scale
                        alpha = fade.value.coerceIn(0f, 1f)
                    }
                    .size(cardWidth, cardHeight),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
private fun FlatSelectionRow(
    contents: List<UriProvider>,
    modifier: Modifier = Modifier,
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val cardWidth = if (maxWidth * 0.62f < 280.dp) {
            maxWidth * 0.62f
        } else {
            280.dp
        }
        val cardHeight = if (maxHeight * 0.42f < 360.dp) {
            maxHeight * 0.42f
        } else {
            360.dp
        }
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            itemsIndexed(contents) { index, uriProvider ->
                val progress by animateFloatAsState(
                    targetValue = if (entered) 1f else 0f,
                    animationSpec = tween(
                        durationMillis = 320,
                        delayMillis = index * 35,
                        easing = FastOutSlowInEasing
                    ),
                    label = "flat_card_enter_$index"
                )
                SelectedContentCard(
                    uriProvider = uriProvider,
                    modifier = Modifier
                        .size(cardWidth, cardHeight)
                        .graphicsLayer {
                            alpha = progress
                            val scale = 0.9f + 0.1f * progress
                            scaleX = scale
                            scaleY = scale
                            translationY = (1f - progress) * 26.dp.toPx()
                        },
                    contentScale = ContentScale.Crop,
                    showShadow = false
                )
            }
        }
    }
}

@Composable
private fun SelectedContentCard(
    uriProvider: UriProvider,
    modifier: Modifier = Modifier,
    contentScale: ContentScale,
    showShadow: Boolean = true,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .then(
                if (showShadow) {
                    Modifier.shadow(elevation = 20.dp, shape = shape, clip = false)
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface, shape)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                shape
            ),
        contentAlignment = Alignment.Center
    ) {
        val isAudio = uriProvider.isAudioType()
        val isFile = uriProvider is MediaStoreDataUri &&
                !uriProvider.isImageType() &&
                !uriProvider.isVideoType() &&
                !isAudio
        if (isAudio || isFile) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    modifier = Modifier.size(48.dp),
                    painter = painterResource(
                        if (isAudio) {
                            xcj.app.compose_share.R.drawable.ic_audiotrack_24
                        } else {
                            xcj.app.compose_share.R.drawable.ic_insert_drive_file_24
                        }
                    ),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            AnyImage(
                modifier = Modifier.fillMaxSize(),
                model = uriProvider.provideUri(),
                contentScale = contentScale
            )
        }
        if (uriProvider.isVideoType()) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    modifier = Modifier.size(24.dp),
                    painter = painterResource(
                        xcj.app.compose_share.R.drawable.ic_slow_motion_video_24
                    ),
                    contentDescription = null,
                    tint = androidx.compose.ui.graphics.Color.White
                )
            }
        }
    }
}

@Composable
private fun ContentSelectPromptContent(
    modifier: Modifier = Modifier,
    onUseSystemImplClick: () -> Unit,
    onUseAppImplClick: () -> Unit,
) {
    val promptShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(promptShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.965f),
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            )
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 14.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(xcj.app.appsets.R.string.choose_implementation),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        SelectionImplementationCard(
            icon = xcj.app.compose_share.R.drawable.ic_photo_24,
            title = stringResource(xcj.app.appsets.R.string.system_content_selection),
            description = stringResource(
                xcj.app.appsets.R.string.system_content_selection_des
            ),
            badge = stringResource(xcj.app.appsets.R.string.recommended),
            badgeContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            badgeContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onUseSystemImplClick
        )
        SelectionImplementationCard(
            icon = xcj.app.compose_share.R.drawable.ic_folder_24,
            title = stringResource(xcj.app.appsets.R.string.app_custom_content_selection),
            description = stringResource(
                xcj.app.appsets.R.string.app_custom_content_selection_des
            ),
            badge = stringResource(xcj.app.appsets.R.string.deprecated),
            badgeContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            badgeContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onUseAppImplClick
        )
    }
}

@Composable
private fun SelectionImplementationCard(
    icon: Int,
    title: String,
    description: String,
    badge: String?,
    badgeContainerColor: androidx.compose.ui.graphics.Color,
    badgeContentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = spring(
            dampingRatio = 0.7f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "selection_impl_scale"
    )
    val shape = MaterialTheme.shapes.extraLarge
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (pressed) 0.92f else 1f
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        shape = shape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.20f),
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                modifier = Modifier.size(24.dp),
                painter = painterResource(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    if (!badge.isNullOrEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = badgeContainerColor,
                            contentColor = badgeContentColor
                        ) {
                            Text(
                                text = badge,
                                modifier = Modifier.padding(
                                    horizontal = 8.dp,
                                    vertical = 2.dp
                                ),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                modifier = Modifier.size(20.dp),
                painter = painterResource(
                    xcj.app.compose_share.R.drawable.ic_round_chevron_right_24
                ),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

@Composable
private fun getTabName(selectionType: String): String {
    return when (selectionType) {
        ContentSelectionTypes.IMAGE -> stringResource(xcj.app.appsets.R.string.picture)
        ContentSelectionTypes.VIDEO -> stringResource(xcj.app.appsets.R.string.video)
        ContentSelectionTypes.AUDIO -> stringResource(xcj.app.appsets.R.string.audio)
        ContentSelectionTypes.FILE -> stringResource(xcj.app.appsets.R.string.file)
        ContentSelectionTypes.LOCATION -> stringResource(xcj.app.appsets.R.string.location)
        ContentSelectionTypes.CAMERA -> stringResource(xcj.app.appsets.R.string.camera)
        else -> ""
    }
}

@Composable
private fun AppImplContentSelectionContent(
    modifier: Modifier = Modifier,
    contentSelectionRequest: ContentSelectionRequest,
    onContentSelected: (ContentSelectionResult<*>) -> Unit,
) {

    val selectionTypes = remember {
        val contentSelectionTabs = mutableListOf(
            ContentSelectionTypes.IMAGE,
            ContentSelectionTypes.VIDEO,
            ContentSelectionTypes.AUDIO,
            ContentSelectionTypes.FILE,
            ContentSelectionTypes.LOCATION,
            ContentSelectionTypes.CAMERA,
        )
        contentSelectionTabs.removeIf { selectionType ->
            contentSelectionRequest.selectionTypeParams.firstOrNull {
                it.selectionType == selectionType
            } == null
        }
        contentSelectionTabs
    }
    var defaultSelectionTypeIndex =
        selectionTypes.indexOfFirst { selectionType -> selectionType == contentSelectionRequest.defaultSelectionType }
    if (defaultSelectionTypeIndex == -1) {
        defaultSelectionTypeIndex = 0
    }
    var selectedIndex by remember { mutableIntStateOf(defaultSelectionTypeIndex) }
    var searchText by remember { mutableStateOf("") }
    // Keep selections alive across tab switches. Each page receives its own
    // stable list instead of creating a new remember-scoped list every time.
    val selectedContentsByType = remember(selectionTypes) {
        selectionTypes.associateWith { mutableStateListOf<UriProvider>() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.965f),
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val hasMultipleSelectionTypes = selectionTypes.size > 1
            CompositionLocalProvider(
                LocalSelectionSideTabSpace provides if (hasMultipleSelectionTypes) {
                    SelectionSideTabSpace
                } else {
                    0.dp
                }
            ) {
            AnimatedContent(
                modifier = Modifier.fillMaxSize(),
                targetState = selectedIndex,
                contentAlignment = Alignment.TopCenter,
                transitionSpec = {
                    (fadeIn(tween(200, delayMillis = 20)) + scaleIn(
                        initialScale = 0.97f,
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessMedium
                        )
                    ) + slideInVertically(
                        initialOffsetY = { it / 18 },
                        animationSpec = tween(260, easing = FastOutSlowInEasing)
                    )).togetherWith(
                        fadeOut(tween(130)) + scaleOut(
                            targetScale = 0.99f,
                            animationSpec = tween(160, easing = FastOutSlowInEasing)
                        ) + slideOutVertically(
                            targetOffsetY = { -it / 24 },
                            animationSpec = tween(180, easing = FastOutSlowInEasing)
                        )
                    ).using(
                        SizeTransform(
                            clip = false,
                            sizeAnimationSpec = { _, _ -> tween(0) }
                        )
                    )
                },
                label = "selection_page_switch"
        ) { index ->
                val tabSelectionType = selectionTypes.getOrNull(index) ?: return@AnimatedContent
            when (tabSelectionType) {
                ContentSelectionTypes.CAMERA -> {
                    CameraContentSelection(
                        choiceSegmentedButtonSize = IntSize.Zero,
                        request = contentSelectionRequest,
                        onContentSelected = onContentSelected
                    )
                }

                ContentSelectionTypes.LOCATION -> {
                    LocationContentSelection(
                        choiceSegmentedButtonSize = IntSize.Zero,
                        request = contentSelectionRequest,
                        onContentSelected = onContentSelected
                    )
                }

                ContentSelectionTypes.IMAGE -> {
                    PictureContentSelection(
                        choiceSegmentedButtonSize = IntSize.Zero,
                        request = contentSelectionRequest,
                        searchText = searchText,
                        selectedContents = selectedContentsByType.getValue(tabSelectionType),
                        onContentSelected = onContentSelected
                    )
                }

                ContentSelectionTypes.VIDEO -> {
                    VideoContentSelection(
                        choiceSegmentedButtonSize = IntSize.Zero,
                        request = contentSelectionRequest,
                        searchText = searchText,
                        selectedContents = selectedContentsByType.getValue(tabSelectionType),
                        onContentSelected = onContentSelected
                    )
                }

                ContentSelectionTypes.AUDIO -> {
                    AudioContentSelection(
                        choiceSegmentedButtonSize = IntSize.Zero,
                        request = contentSelectionRequest,
                        searchText = searchText,
                        selectedContents = selectedContentsByType.getValue(tabSelectionType),
                        onContentSelected = onContentSelected
                    )
                }

                ContentSelectionTypes.FILE -> {
                    FileContentSelection(
                        choiceSegmentedButtonSize = IntSize.Zero,
                        request = contentSelectionRequest,
                        searchText = searchText,
                        selectedContents = selectedContentsByType.getValue(tabSelectionType),
                        onContentSelected = onContentSelected
                    )
                }
            }
            }
            }
            // Tabs float vertically on the left; when there are multiple
            // selection types every page reserves the rail width on the left.
            if (hasMultipleSelectionTypes) {
                SelectionSideTabRail(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 10.dp),
                    selectionTypes = selectionTypes,
                    selectedIndex = selectedIndex,
                    onSelect = { index -> selectedIndex = index }
                )
            }
            val currentSelectionType = selectionTypes.getOrNull(selectedIndex)
            val showSearch = currentSelectionType == ContentSelectionTypes.IMAGE ||
                    currentSelectionType == ContentSelectionTypes.VIDEO ||
                    currentSelectionType == ContentSelectionTypes.AUDIO ||
                    currentSelectionType == ContentSelectionTypes.FILE
            androidx.compose.animation.AnimatedVisibility(
                visible = showSearch,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
                enter = fadeIn(tween(160)) + slideInVertically(
                    initialOffsetY = { -it / 3 },
                    animationSpec = tween(240, easing = FastOutSlowInEasing)
                ),
                exit = fadeOut(tween(110)) + slideOutVertically(
                    targetOffsetY = { -it / 3 },
                    animationSpec = tween(180, easing = FastOutSlowInEasing)
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SelectionSearchPill(
                        modifier = Modifier
                            .fillMaxWidth(0.68f)
                            .widthIn(max = 300.dp)
                            .height(44.dp),
                        value = searchText,
                        onValueChange = { searchText = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionSideTabRail(
    modifier: Modifier = Modifier,
    selectionTypes: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val hapticFeedback = LocalHapticFeedback.current
    Surface(
        modifier = modifier.width(56.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
        )
    ) {
        LazyColumn(
            modifier = Modifier.heightIn(max = 360.dp),
            contentPadding = PaddingValues(horizontal = 5.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            itemsIndexed(selectionTypes) { index, selectionType ->
                val selected = index == selectedIndex
                val containerColor by androidx.compose.animation.animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                    } else {
                        androidx.compose.ui.graphics.Color.Transparent
                    },
                    animationSpec = tween(160),
                    label = "side_tab_container"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(containerColor)
                        .clickable {
                            hapticFeedback.performHapticFeedback(
                                HapticFeedbackType.TextHandleMove
                            )
                            onSelect(index)
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = getTabName(selectionType),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionSearchPill(
    modifier: Modifier = Modifier,
    value: String,
    onValueChange: (String) -> Unit,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                CircleShape
            )
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(
                xcj.app.compose_share.R.drawable.ic_round_search_24
            ),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(6.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = stringResource(xcj.app.appsets.R.string.search),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            BasicTextField(
                modifier = Modifier.fillMaxWidth(),
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface)
            )
        }
    }
}

@Composable
private fun CameraContentSelection(
    choiceSegmentedButtonSize: IntSize,
    request: ContentSelectionRequest,
    onContentSelected: (ContentSelectionResult<*>) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val hapticFeedback = LocalHapticFeedback.current
    val sideTabSpace = LocalSelectionSideTabSpace.current
    val cameraComponents = remember {
        CameraComponents().apply {
            prepare(context)
        }
    }
    var hasCameraPermission by remember {
        mutableStateOf(
            PlatformUseCase.hasPlatformPermissions(
                context,
                listOf(Manifest.permission.CAMERA)
            )
        )
    }
    var cameraPreviewEnabled by remember {
        mutableStateOf(false)
    }
    var isCapturing by remember {
        mutableStateOf(false)
    }
    var capturedPictureFile by remember {
        mutableStateOf<File?>(null)
    }
    var capturedPictureIsSelect by remember {
        mutableStateOf(false)
    }
    val previewAlpha by animateFloatAsState(
        targetValue = if (cameraPreviewEnabled) 1f else 0f,
        animationSpec = tween(320),
        label = "camera_preview_alpha"
    )

    val discardCapturedPicture: () -> Unit = {
        val pictureFile = capturedPictureFile
        capturedPictureFile = null
        capturedPictureIsSelect = false
        if (pictureFile != null && pictureFile.exists()) {
            pictureFile.delete()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCameraPermission = PlatformUseCase.hasPlatformPermissions(
                    context,
                    listOf(Manifest.permission.CAMERA)
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    DisposableEffect(lifecycleOwner, hasCameraPermission) {
        if (hasCameraPermission) {
            cameraComponents.bindToLifecycle(lifecycleOwner)
        }
        onDispose {
            cameraComponents.stopCamera()
        }
    }
    LaunchedEffect(cameraPreviewEnabled, hasCameraPermission, capturedPictureFile) {
        if (cameraPreviewEnabled && hasCameraPermission && capturedPictureFile == null) {
            cameraComponents.startCamera()
        } else {
            // Let the preview fade before releasing the camera; restarting is
            // cheap and an immediate stop caused a visible black flash.
            delay(300)
            if (!cameraPreviewEnabled || !hasCameraPermission || capturedPictureFile != null) {
                cameraComponents.stopCamera()
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            cameraComponents.close()
            if (!capturedPictureIsSelect) {
                capturedPictureFile?.takeIf { it.exists() }?.delete()
            }
            capturedPictureFile = null
        }
    }
    BackHandler(enabled = capturedPictureFile != null) {
        discardCapturedPicture()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.5f to androidx.compose.ui.graphics.Color.Transparent,
                        1f to MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                    )
                )
                .padding(
                    start = sideTabSpace + 8.dp,
                    top = 12.dp,
                    end = 8.dp,
                    bottom = with(density) { choiceSegmentedButtonSize.height.toDp() } + 12.dp
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.32f))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        MaterialTheme.shapes.extraLarge
                    ),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = previewAlpha },
                        factory = {
                            PreviewView(it).apply {
                                // SurfaceView would be faster, but TextureView is
                                // required so the preview can be clipped to the
                                // rounded card.
                                setImplementationMode(ImplementationMode.COMPATIBLE)
                                setBackgroundColor(Color.TRANSPARENT)
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                            }.also { preview ->
                                cameraComponents.attachPreview(preview)
                            }
                        }
                    )
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !cameraPreviewEnabled || !hasCameraPermission,
                        enter = fadeIn(tween(220)),
                        exit = fadeOut(tween(300))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.68f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.animateContentSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    modifier = Modifier.size(42.dp),
                                    painter = painterResource(
                                        xcj.app.compose_share.R.drawable.ic_camera_24
                                    ),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = stringResource(
                                        xcj.app.appsets.R.string.enable_camera_preview_hint
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!hasCameraPermission) {
                                    FilledTonalButton(
                                        colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                                                alpha = 0.6f
                                            ),
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        ),
                                        onClick = {
                                            PlatformUseCase.requestPermission(
                                                context,
                                                listOf(Manifest.permission.CAMERA)
                                            )
                                        }
                                    ) {
                                        Text(
                                            text = stringResource(
                                                xcj.app.appsets.R.string.no_x_permission,
                                                stringResource(xcj.app.appsets.R.string.camera)
                                            ),
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                PreviewTogglePill(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp),
                    text = stringResource(xcj.app.appsets.R.string.camera_preview),
                    checked = cameraPreviewEnabled,
                    onCheckedChange = { enabled ->
                        hapticFeedback.performHapticFeedback(
                            if (enabled) HapticFeedbackType.ToggleOn
                            else HapticFeedbackType.ToggleOff
                        )
                        cameraPreviewEnabled = enabled
                        if (enabled && !hasCameraPermission) {
                            PlatformUseCase.requestPermission(
                                context,
                                listOf(Manifest.permission.CAMERA)
                            )
                        }
                    }
                )
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = cameraPreviewEnabled && hasCameraPermission,
                    enter = fadeIn(tween(180)) + scaleIn(
                        initialScale = 0.9f,
                        animationSpec = spring(
                            dampingRatio = 0.8f,
                            stiffness = Spring.StiffnessMedium
                        )
                    ),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.94f)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .clickable(
                                enabled = !isCapturing
                            ) {
                                if (isCapturing || !cameraPreviewEnabled || !hasCameraPermission) {
                                    return@clickable
                                }
                                isCapturing = true
                                cameraComponents.takePicture(
                                    onPictureTaken = { pictureFile ->
                                        val previousPicture = capturedPictureFile
                                        capturedPictureFile = pictureFile
                                        capturedPictureIsSelect = false
                                        isCapturing = false
                                        if (previousPicture != null &&
                                            previousPicture != pictureFile
                                        ) {
                                            previousPicture.delete()
                                        }
                                    },
                                    onCaptureError = {
                                        isCapturing = false
                                    }
                                )
                            },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.onSurface,
                        contentColor = MaterialTheme.colorScheme.surface
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCapturing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.surface
                                )
                            } else {
                                Icon(
                                    modifier = Modifier.size(30.dp),
                                    painter = painterResource(
                                        xcj.app.compose_share.R.drawable.ic_camera_24
                                    ),
                                    contentDescription = "camera_capture"
                                )
                            }
                        }
                    }
                }
            }
        }

        capturedPictureFile?.let { pictureFile ->
            CapturedPicturePreview(
                file = pictureFile,
                onDiscard = discardCapturedPicture,
                onUse = {
                    val uriProvider = UriProvider.fromFile(pictureFile)
                    if (uriProvider != null) {
                        capturedPictureIsSelect = true
                        capturedPictureFile = null
                        val selectedContents = listOf(uriProvider)
                        val results =
                            RichMediaContentSelectionResult(
                                request,
                                ContentSelectionTypes.IMAGE
                            ) {
                                selectedContents
                            }
                        onContentSelected(results)
                    }
                }
            )
        }
    }
}

@Composable
private fun LocationContentSelection(
    choiceSegmentedButtonSize: IntSize,
    request: ContentSelectionRequest,
    onContentSelected: (ContentSelectionResult<*>) -> Unit,
) {
    val density = LocalDensity.current
    val hapticFeedback = LocalHapticFeedback.current
    val sideTabSpace = LocalSelectionSideTabSpace.current
    var isPreviewEnabled by remember { mutableStateOf(false) }
    val address = "四川省成都市武侯区锦悦西路2"
    val coordinate = "104.066284, 30.572938"
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.5f to androidx.compose.ui.graphics.Color.Transparent,
                    1f to MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                )
            )
            .padding(
                start = sideTabSpace + 8.dp,
                top = 12.dp,
                end = 8.dp,
                bottom = with(density) { choiceSegmentedButtonSize.height.toDp() } + 12.dp
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(MaterialTheme.shapes.extraLarge)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.32f))
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    MaterialTheme.shapes.extraLarge
                ),
            contentAlignment = Alignment.Center
        ) {
            val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 42.dp.toPx()
                var x = 0f
                while (x <= size.width) {
                    drawLine(
                        color = gridColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1f
                    )
                    x += step
                }
                var y = 0f
                while (y <= size.height) {
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                    y += step
                }
            }

            Icon(
                modifier = Modifier.size(42.dp),
                painter = painterResource(
                    xcj.app.compose_share.R.drawable.ic_location_on_24
                ),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface
            )

            PreviewTogglePill(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                text = stringResource(xcj.app.appsets.R.string.location_preview),
                checked = isPreviewEnabled,
                containerAlpha = 0.68f,
                onCheckedChange = { enabled ->
                    hapticFeedback.performHapticFeedback(
                        if (enabled) HapticFeedbackType.ToggleOn
                        else HapticFeedbackType.ToggleOff
                    )
                    isPreviewEnabled = enabled
                }
            )

            androidx.compose.animation.AnimatedVisibility(
                visible = isPreviewEnabled,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                enter = fadeIn(tween(180)) + slideInVertically(
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    initialOffsetY = { -it / 6 }
                ),
                exit = fadeOut(tween(120))
            ) {
                Surface(
                    modifier = Modifier.widthIn(max = 200.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = androidx.compose.foundation.BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                modifier = Modifier.size(16.dp),
                                painter = painterResource(
                                    xcj.app.compose_share.R.drawable.ic_home_24
                                ),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = address,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = coordinate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            FilledTonalButton(
                enabled = isPreviewEnabled,
                onClick = {
                    val locationInfo =
                        ContentSelectionResult.LocationContentSelectionResult.LocationInfo(
                            coordinate = coordinate,
                            info = address
                        )
                    val results =
                        ContentSelectionResult.LocationContentSelectionResult(
                            request,
                            ContentSelectionTypes.LOCATION
                        ) {
                            locationInfo
                        }
                    onContentSelected(results)
                },
                shape = CircleShape,
                colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Icon(
                    modifier = Modifier.size(18.dp),
                    painter = painterResource(
                        xcj.app.compose_share.R.drawable.ic_location_on_24
                    ),
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(xcj.app.appsets.R.string.select_location))
            }
        }
    }
}

@Composable
private fun PreviewTogglePill(
    modifier: Modifier = Modifier,
    text: String,
    checked: Boolean,
    containerAlpha: Float = 0.90f,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = containerAlpha),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 4.dp, end = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@Composable
private fun CapturedPicturePreview(
    file: File,
    onDiscard: () -> Unit,
    onUse: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Black)
    ) {
        AnyImage(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 16.dp, bottom = 90.dp),
            model = file,
            contentScale = ContentScale.Fit
        )
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 16.dp),
            shape = CircleShape,
            color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f),
            contentColor = androidx.compose.ui.graphics.Color.White
        ) {
            IconButton(onClick = onDiscard) {
                Icon(
                    modifier = Modifier.size(22.dp),
                    painter = painterResource(
                        xcj.app.compose_share.R.drawable.ic_arrow_back_24
                    ),
                    contentDescription = "back"
                )
            }
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SelectionActionPill(
                modifier = Modifier.width(140.dp),
                text = stringResource(xcj.app.appsets.R.string.retake),
                onClick = onDiscard
            )
            SelectionActionPill(
                modifier = Modifier.width(140.dp),
                text = stringResource(xcj.app.appsets.R.string.use_photo),
                onClick = onUse
            )
        }
    }
}


private fun List<UriProvider>.filterContentsBySearch(query: String): List<UriProvider> {
    if (query.isEmpty()) {
        return this
    }
    return filter {
        it !is MediaStoreDataUri || it.displayName?.contains(query, true) == true
    }
}

@Composable
private fun SelectionSearchContentAnimation(
    searchText: String,
    modifier: Modifier = Modifier,
    content: @Composable (query: String) -> Unit,
) {
    var activeQuery by remember { mutableStateOf(searchText) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(searchText) {
        if (searchText == activeQuery) {
            return@LaunchedEffect
        }
        progress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 110)
        )
        activeQuery = searchText
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 240,
                easing = FastOutSlowInEasing
            )
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val value = progress.value
                val scale = 0.985f + 0.015f * value
                scaleX = scale
                scaleY = scale
                translationY = (1f - value) * 8.dp.toPx()
                alpha = value.coerceIn(0f, 1f)
            }
    ) {
        content(activeQuery)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PictureContentSelection(
    choiceSegmentedButtonSize: IntSize,
    request: ContentSelectionRequest,
    searchText: String,
    selectedContents: MutableList<UriProvider>,
    onContentSelected: (ContentSelectionResult<*>) -> Unit,
) {

    val context = LocalContext.current
    val density = LocalDensity.current
    val hapticFeedback = LocalHapticFeedback.current
    val sideTabSpace = LocalSelectionSideTabSpace.current
    val contentSelectionResultsProvider = remember {
        ContentSelectionResultsProvider(MediaStore.Images::class.java)
    }
    val contentUris = contentSelectionResultsProvider.contentUris
    LaunchedEffect(true) {
        contentSelectionResultsProvider.load(context, true)
    }
    val gridState = rememberLazyGridState()
    LoadMoreHandler(scrollableState = gridState) {
        contentSelectionResultsProvider.load(context, false)
    }

    var boxSize by remember {
        mutableStateOf(IntSize.Zero)
    }

    val gridCount by remember {
        derivedStateOf {
            val availableWidth = with(density) {
                boxSize.width.toDp() - sideTabSpace - 8.dp
            }
            if (availableWidth <= 0.dp) {
                3
            } else {
                // Floor instead of rounding so a cell is never squeezed below
                // the comfortable target size.
                (availableWidth / SelectionGridTargetCellSize)
                    .toInt()
                    .coerceIn(3, 10)
            }
        }
    }

    val itemHeightDp by remember {
        derivedStateOf {
            with(density) {
                val availableWidth = boxSize.width.toDp() -
                        sideTabSpace - 8.dp
                ((availableWidth - 2.dp * gridCount * 2) / gridCount)
                    .coerceAtLeast(0.dp)
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged {
                boxSize = it
            },
        contentAlignment = Alignment.Center
    )
    {
        VerticalOverscrollBox2(modifier = Modifier.fillMaxSize()) {
            SelectionSearchContentAnimation(searchText = searchText) { query ->
                val visibleContents = contentUris.filterContentsBySearch(query)
        LazyVerticalGrid(
            columns = GridCells.Fixed(gridCount),
            modifier = Modifier.fillMaxSize(),
            state = gridState,
            contentPadding = PaddingValues(
                start = sideTabSpace + 4.dp,
                top = 64.dp,
                end = 4.dp,
                bottom = 96.dp
            )
        ) {
            items(
                items = visibleContents
            ) { contentUriProvider ->
                Box(
                    modifier = Modifier.padding(2.dp)
                ) {
                    val isSelected = selectedContents.any { it == contentUriProvider }
                    val itemShape = RoundedCornerShape(12.dp)
                    val itemScale by animateFloatAsState(
                        targetValue = if (isSelected) 0.96f else 1f,
                        animationSpec = spring(
                            dampingRatio = 0.58f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "picture_selected_scale"
                    )
                    val itemBorderColor by androidx.compose.animation.animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        },
                        animationSpec = tween(160),
                        label = "picture_selected_border"
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box {
                            AnyImage(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(itemHeightDp)
                                    .graphicsLayer {
                                        scaleX = itemScale
                                        scaleY = itemScale
                                    }
                                    .clip(itemShape)
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = itemBorderColor,
                                        shape = itemShape
                                    )
                                    .clickable(
                                        onClick = {
                                            val selectionTypeMaxCount =
                                                request.selectionTypeMaxCount(ContentSelectionTypes.IMAGE)
                                            if (isSelected) {
                                                hapticFeedback.performHapticFeedback(
                                                    HapticFeedbackType.ToggleOff
                                                )
                                                selectedContents.removeIf { it == contentUriProvider }
                                            } else if (selectionTypeMaxCount == 1) {
                                                selectedContents.clear()
                                                selectedContents.add(contentUriProvider)
                                            } else if (selectedContents.size >= selectionTypeMaxCount) {
                                                return@clickable
                                            } else {
                                                hapticFeedback.performHapticFeedback(
                                                    HapticFeedbackType.ToggleOn
                                                )
                                                selectedContents.add(contentUriProvider)
                                            }
                                        }
                                    ),
                                model = contentUriProvider.provideUri()
                            )
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isSelected,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp),
                                enter = fadeIn(tween(120)) + scaleIn(
                                    initialScale = 0.4f,
                                    animationSpec = spring(
                                        dampingRatio = 0.55f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ),
                                exit = fadeOut(tween(90)) + scaleOut(targetScale = 0.6f)
                            ) {
                                Surface(
                                    modifier = Modifier.size(22.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                    contentColor = MaterialTheme.colorScheme.surface
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            modifier = Modifier.size(15.dp),
                                            painter = painterResource(
                                                xcj.app.compose_share.R.drawable.ic_round_check_24
                                            ),
                                            contentDescription = null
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
        if (contentUris.isEmpty()) {
            if (contentSelectionResultsProvider.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(stringResource(xcj.app.appsets.R.string.there_is_nothing_here))
            }
        }


        ActionsAndTips(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = with(density) { choiceSegmentedButtonSize.height.toDp() }),
            request = request,
            contentSelectionType = ContentSelectionTypes.IMAGE,
            selectedContents = selectedContents,
            onContentSelected = onContentSelected,
        )
    }
}

@Composable
private fun VideoContentSelection(
    choiceSegmentedButtonSize: IntSize,
    request: ContentSelectionRequest,
    searchText: String,
    selectedContents: MutableList<UriProvider>,
    onContentSelected: (ContentSelectionResult<*>) -> Unit,
) {
    val density = LocalDensity.current
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val sideTabSpace = LocalSelectionSideTabSpace.current
    val contentSelectionResultsProvider = remember {
        ContentSelectionResultsProvider(MediaStore.Video::class.java)
    }
    val contentUris = contentSelectionResultsProvider.contentUris

    val gridState = rememberLazyGridState()
    LaunchedEffect(true) {
        contentSelectionResultsProvider.load(context, true)
    }

    LoadMoreHandler(scrollableState = gridState) {
        contentSelectionResultsProvider.load(context, false)
    }
    var boxSize by remember {
        mutableStateOf(IntSize.Zero)
    }

    val gridCount by remember {
        derivedStateOf {
            val availableWidth = with(density) {
                boxSize.width.toDp() - sideTabSpace - 8.dp
            }
            if (availableWidth <= 0.dp) {
                3
            } else {
                // Floor instead of rounding so a cell is never squeezed below
                // the comfortable target size.
                (availableWidth / SelectionGridTargetCellSize)
                    .toInt()
                    .coerceIn(3, 10)
            }
        }
    }

    val itemHeightDp by remember {
        derivedStateOf {
            with(density) {
                val availableWidth = boxSize.width.toDp() -
                        sideTabSpace - 8.dp
                ((availableWidth - 2.dp * gridCount * 2) / gridCount)
                    .coerceAtLeast(0.dp)
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged {
                boxSize = it
            },
        contentAlignment = Alignment.Center
    ) {

        VerticalOverscrollBox2(modifier = Modifier.fillMaxSize()) {
            SelectionSearchContentAnimation(searchText = searchText) { query ->
                val visibleContents = contentUris.filterContentsBySearch(query)
        LazyVerticalGrid(
            columns = GridCells.Fixed(gridCount),
            modifier = Modifier.fillMaxSize(),
            state = gridState,
            contentPadding = PaddingValues(
                start = sideTabSpace + 4.dp,
                top = 64.dp,
                end = 4.dp,
                bottom = 96.dp
            )
        ) {
            items(
                items = visibleContents,
                key = UriProvider::provideUri
            ) { contentUriProvider ->
                val isSelected = selectedContents.any { it == contentUriProvider }
                val itemShape = RoundedCornerShape(12.dp)
                val itemScale by animateFloatAsState(
                    targetValue = if (isSelected) 0.96f else 1f,
                    animationSpec = spring(
                        dampingRatio = 0.58f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "video_selected_scale"
                )
                val itemBorderColor by androidx.compose.animation.animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    },
                    animationSpec = tween(160),
                    label = "video_selected_border"
                )
                Column {
                    Box(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AnyImage(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(itemHeightDp)
                                .graphicsLayer {
                                    scaleX = itemScale
                                    scaleY = itemScale
                                }
                                .clip(itemShape)
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = itemBorderColor,
                                    shape = itemShape
                                )
                                .clickable(
                                    onClick = {
                                        val selectionTypeMaxCount =
                                            request.selectionTypeMaxCount(ContentSelectionTypes.VIDEO)
                                        if (isSelected) {
                                            hapticFeedback.performHapticFeedback(HapticFeedbackType.ToggleOff)
                                            selectedContents.removeIf { it == contentUriProvider }
                                        } else if (selectionTypeMaxCount == 1) {
                                            selectedContents.clear()
                                            selectedContents.add(contentUriProvider)
                                        } else if (selectedContents.size >= selectionTypeMaxCount) {
                                            return@clickable
                                        } else {
                                            hapticFeedback.performHapticFeedback(HapticFeedbackType.ToggleOn)
                                            selectedContents.add(contentUriProvider)
                                        }
                                    }
                                ),
                            model = contentUriProvider.provideUri()
                        )

                        // Non-interactive affordance: it must not consume the
                        // tap, otherwise tapping the center would not select.
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(34.dp)
                                .background(
                                    androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.34f),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                painter = painterResource(xcj.app.compose_share.R.drawable.ic_slow_motion_video_24),
                                contentDescription = "play",
                                tint = androidx.compose.ui.graphics.Color.White
                            )
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isSelected,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp),
                            enter = fadeIn(tween(120)) + scaleIn(
                                initialScale = 0.4f,
                                animationSpec = spring(
                                    dampingRatio = 0.55f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ),
                            exit = fadeOut(tween(90)) + scaleOut(targetScale = 0.6f)
                        ) {
                            Surface(
                                modifier = Modifier.size(22.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                contentColor = MaterialTheme.colorScheme.surface
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        modifier = Modifier.size(15.dp),
                                        painter = painterResource(
                                            xcj.app.compose_share.R.drawable.ic_round_check_24
                                        ),
                                        contentDescription = null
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
        if (contentUris.isEmpty()) {
            if (contentSelectionResultsProvider.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(stringResource(xcj.app.appsets.R.string.there_is_nothing_here))
            }
        }
        ActionsAndTips(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = with(density) { choiceSegmentedButtonSize.height.toDp() }),
            request = request,
            contentSelectionType = ContentSelectionTypes.VIDEO,
            selectedContents = selectedContents,
            onContentSelected = onContentSelected
        )
    }
}

@Composable
private fun AudioContentSelection(
    choiceSegmentedButtonSize: IntSize,
    request: ContentSelectionRequest,
    searchText: String,
    selectedContents: MutableList<UriProvider>,
    onContentSelected: (ContentSelectionResult<*>) -> Unit,
) {
    val density = LocalDensity.current
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val sideTabSpace = LocalSelectionSideTabSpace.current
    val contentSelectionResultsProvider = remember {
        ContentSelectionResultsProvider(MediaStore.Audio::class.java)
    }
    val contentUris = contentSelectionResultsProvider.contentUris

    val columnState = rememberLazyListState()

    LaunchedEffect(true) {
        contentSelectionResultsProvider.load(context, true)
    }

    LoadMoreHandler(scrollableState = columnState) {
        contentSelectionResultsProvider.load(context, false)
    }



    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        VerticalOverscrollBox2(modifier = Modifier.fillMaxSize()) {
            SelectionSearchContentAnimation(searchText = searchText) { query ->
                val visibleContents = contentUris.filterContentsBySearch(query)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = columnState,
            contentPadding = PaddingValues(
                start = sideTabSpace + 4.dp,
                top = 64.dp,
                end = 4.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(
                items = visibleContents,
                key = UriProvider::provideUri
            ) { contentUriProvider ->
                val isSelected = selectedContents.any { it == contentUriProvider }
                val itemShape = RoundedCornerShape(16.dp)
                val containerColor by androidx.compose.animation.animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.10f)
                    },
                    animationSpec = tween(160),
                    label = "audio_selected_container"
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(itemShape)
                        .clickable {
                            val selectionTypeMaxCount =
                                request.selectionTypeMaxCount(ContentSelectionTypes.AUDIO)
                            if (isSelected) {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.ToggleOff)
                                selectedContents.removeIf { it == contentUriProvider }
                            } else if (selectionTypeMaxCount == 1) {
                                selectedContents.clear()
                                selectedContents.add(contentUriProvider)
                            } else if (selectedContents.size >= selectionTypeMaxCount) {
                                return@clickable
                            } else {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.ToggleOn)
                                selectedContents.add(contentUriProvider)
                            }
                        },
                    shape = itemShape,
                    color = containerColor,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
                {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            modifier = Modifier.size(20.dp),
                            painter = painterResource(xcj.app.compose_share.R.drawable.ic_audiotrack_24),
                            contentDescription = "file_icon",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val mediaStoreWrapper =
                            (contentUriProvider as? MediaStoreDataUri)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(text = mediaStoreWrapper?.displayName ?: "")
                            Text(text = mediaStoreWrapper?.sizeReadable ?: "", fontSize = 12.sp)
                        }
                        Surface(
                            modifier = Modifier.size(20.dp),
                            shape = CircleShape,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                            } else {
                                androidx.compose.ui.graphics.Color.Transparent
                            },
                            border = androidx.compose.foundation.BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isSelected,
                                enter = fadeIn(tween(120)) + scaleIn(
                                    initialScale = 0.4f,
                                    animationSpec = spring(
                                        dampingRatio = 0.55f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ),
                                exit = fadeOut(tween(90)) + scaleOut(targetScale = 0.6f)
                            ) {
                                Icon(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(3.dp),
                                    painter = painterResource(
                                        xcj.app.compose_share.R.drawable.ic_round_check_24
                                    ),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.surface
                                )
                            }
                        }
                    }
                }
            }
        }
            }
        }
        if (contentUris.isEmpty()) {
            if (contentSelectionResultsProvider.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(stringResource(xcj.app.appsets.R.string.there_is_nothing_here))
            }
        }

        ActionsAndTips(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = with(density) { choiceSegmentedButtonSize.height.toDp() }),
            request = request,
            contentSelectionType = ContentSelectionTypes.AUDIO,
            selectedContents = selectedContents,
            onContentSelected = onContentSelected
        )
    }

}

@Composable
private fun FileContentSelection(
    choiceSegmentedButtonSize: IntSize,
    request: ContentSelectionRequest,
    searchText: String,
    selectedContents: MutableList<UriProvider>,
    onContentSelected: (ContentSelectionResult<*>) -> Unit,
) {
    val density = LocalDensity.current
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val sideTabSpace = LocalSelectionSideTabSpace.current
    val contentSelectionResultsProvider = remember {
        ContentSelectionResultsProvider(MediaStore.Files::class.java)
    }
    val contentUris = contentSelectionResultsProvider.contentUris

    val columnState = rememberLazyListState()
    LaunchedEffect(true) {
        contentSelectionResultsProvider.load(context, true)
    }
    LoadMoreHandler(scrollableState = columnState) {
        contentSelectionResultsProvider.load(context, false)
    }

    val itemShape = MaterialTheme.shapes.extraLarge

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            VerticalOverscrollBox2(modifier = Modifier.fillMaxSize()) {
                SelectionSearchContentAnimation(searchText = searchText) { query ->
                    val visibleContents = contentUris.filterContentsBySearch(query)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = columnState,
                        contentPadding = PaddingValues(
                            start = sideTabSpace + 12.dp,
                            top = 64.dp,
                            end = 12.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = visibleContents,
                key = { item -> item.provideUri() }
            ) { contentUriProvider ->
                val isSelected = selectedContents.any { it == contentUriProvider }
                val containerColor by androidx.compose.animation.animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
                    } else {
                        androidx.compose.ui.graphics.Color.Transparent
                    },
                    animationSpec = tween(180),
                    label = "file_item_container"
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(itemShape)
                        .clickable {
                            val selectionTypeMaxCount =
                                request.selectionTypeMaxCount(ContentSelectionTypes.FILE)
                            if (isSelected) {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.ToggleOff)
                                selectedContents.removeIf { it == contentUriProvider }
                            } else if (selectionTypeMaxCount == 1) {
                                selectedContents.clear()
                                selectedContents.add(contentUriProvider)
                            } else if (selectedContents.size >= selectionTypeMaxCount) {
                                return@clickable
                            } else {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.ToggleOn)
                                selectedContents.add(contentUriProvider)
                            }
                        },
                    shape = itemShape,
                    color = containerColor,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            modifier = Modifier.size(22.dp),
                            painter = painterResource(
                                xcj.app.compose_share.R.drawable.ic_insert_drive_file_24
                            ),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val mediaStoreWrapper =
                            contentUriProvider as? MediaStoreDataUri
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = mediaStoreWrapper?.displayName ?: "",
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = mediaStoreWrapper?.sizeReadable ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier.size(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                modifier = Modifier.size(20.dp),
                                shape = CircleShape,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                } else {
                                    androidx.compose.ui.graphics.Color.Transparent
                                },
                                border = androidx.compose.foundation.BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = isSelected,
                                    enter = fadeIn(tween(120)) + scaleIn(
                                        initialScale = 0.5f,
                                        animationSpec = spring(
                                            dampingRatio = 0.6f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ),
                                    exit = fadeOut(tween(90)) + scaleOut(targetScale = 0.5f)
                                ) {
                                    Icon(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(3.dp),
                                        painter = painterResource(
                                            xcj.app.compose_share.R.drawable.ic_round_check_24
                                        ),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.surface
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

            if (contentUris.isEmpty()) {
                if (contentSelectionResultsProvider.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(28.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            modifier = Modifier.size(36.dp),
                            painter = painterResource(
                                xcj.app.compose_share.R.drawable.ic_folder_24
                            ),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                        Text(
                            text = stringResource(xcj.app.appsets.R.string.there_is_nothing_here),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
        }

        ActionsAndTips(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = with(density) { choiceSegmentedButtonSize.height.toDp() }),
            request = request,
            contentSelectionType = ContentSelectionTypes.FILE,
            selectedContents = selectedContents,
            onContentSelected = onContentSelected
        )
        }
    }
}

@Composable
private fun ActionsAndTips(
    modifier: Modifier,
    request: ContentSelectionRequest,
    contentSelectionType: String,
    selectedContents: List<UriProvider>,
    onContentSelected: (ContentSelectionResult<*>) -> Unit,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val isReachMinCount by rememberUpdatedState(selectedContents.isNotEmpty())
    Box(modifier = modifier) {
        androidx.compose.animation.AnimatedVisibility(
            visible = isReachMinCount,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            enter = fadeIn(tween(160)) + slideInVertically(tween(220)) { it / 2 },
            exit = fadeOut(tween(120)) + slideOutVertically(tween(160)) { it / 2 }
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    androidx.compose.ui.graphics.Color.Transparent,
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    androidx.compose.animation.AnimatedContent(
                        targetState = selectedContents.size,
                        transitionSpec = {
                            (fadeIn(tween(160)) + slideInVertically { -it / 2 })
                                .togetherWith(
                                    fadeOut(tween(120)) + slideOutVertically { it / 2 }
                                )
                        },
                        label = "selected_count"
                    ) { count ->
                        Text(
                            text = "$count/${
                                request.selectionTypeMaxCount(contentSelectionType)
                            }",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(
                            items = selectedContents,
                            key = { item -> item.provideUri() }
                        ) { uriProvider ->
                            AnyImage(
                                modifier = Modifier
                                    .animateItem(
                                        fadeInSpec = tween(180),
                                        placementSpec = spring(
                                            dampingRatio = 0.7f,
                                            stiffness = Spring.StiffnessMediumLow
                                        ),
                                        fadeOutSpec = tween(120)
                                    )
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                        CircleShape
                                    ),
                                model = uriProvider.provideUri()
                            )
                        }
                    }
                    FilledTonalButton(
                        modifier = Modifier.height(TextFieldDefaults.MinHeight),
                        colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                            val results =
                                ContentSelectionResult.RichMediaContentSelectionResult(
                                    request,
                                    contentSelectionType
                                ) {
                                    selectedContents
                                }
                            onContentSelected(results)
                        }
                    ) {
                        Text(text = stringResource(xcj.app.appsets.R.string.ok))
                    }
                }
            }
        }
    }
}

@Preview
@Composable
fun ContentSelectionSheetContentPreview() {
    val contentSelectionRequest = remember {
        val selectionTypeParams = defaultAllSelectionTypeParam()
        ContentSelectionRequest(
            "contextName",
            "requestKey",
            selectionTypeParams,
            selectionTypeParams.first().selectionType
        )
    }
    AppImplContentSelectionContent(
        contentSelectionRequest = contentSelectionRequest,
        onContentSelected = { contentSelectionResult ->

        }
    )
}