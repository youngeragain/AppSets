package xcj.app.music.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaMetadata
import kotlinx.coroutines.flow.first
import xcj.app.music.LocalUseCaseOfMediaRemoteExo
import kotlin.math.abs

/**
 * Immersive full-screen audio player.
 *
 * The cover is the default view. Tapping the cover or the lyrics entry switches
 * to the lyrics view: the cover becomes a blurred full-page background and the
 * controls move to the bottom with reduced opacity. The lyrics view has no top
 * toolbar; its vertical / horizontal mode switch sits below the progress bar.
 *
 * The page is dismissed by dragging the top handle bar downwards: it follows
 * the finger and exits once it has been pulled down by two thirds, otherwise it
 * springs back.
 */
@Composable
fun AudioPlaybackPage(
    onBackClick: () -> Unit,
) {
    HideNavBar()
    val mediaRemoteExoUseCase = LocalUseCaseOfMediaRemoteExo.current
    val audioPlayerState by mediaRemoteExoUseCase.audioPlayerState
    val colorScheme = MaterialTheme.colorScheme

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPosition by remember { mutableFloatStateOf(0f) }
    var showLyrics by remember { mutableStateOf(false) }
    LaunchedEffect(audioPlayerState.currentDurationRawValue, isScrubbing) {
        if (!isScrubbing) {
            scrubPosition = audioPlayerState.progress
        }
    }

    val metadata = audioPlayerState.mediaMetadata
    val title = audioPlayerState.title.ifBlank {
        stringResource(xcj.app.music.R.string.audio)
    }
    val artist = audioPlayerState.art.ifBlank {
        stringResource(xcj.app.music.R.string.unknown_artist)
    }
    val lyrics = remember(metadata) {
        extractLyrics(metadata)
    }
    val parsedLyrics = remember(lyrics) {
        LyricsParser.parse(lyrics)
    }
    val progress = if (isScrubbing) scrubPosition else audioPlayerState.progress

    val density = LocalDensity.current
    var dismissing by remember { mutableStateOf(false) }
    val dismissAction: () -> Unit = {
        if (!dismissing) {
            dismissing = true
            mediaRemoteExoUseCase.isAudioCardVisible.value = false
            onBackClick()
        }
    }
    val currentDismiss by rememberUpdatedState(dismissAction)

    // The page itself follows the top handle bar while it is dragged down.
    // Releasing below two thirds springs back; passing two thirds finishes the
    // exit even if the finger is still down.
    var isDragging by remember { mutableStateOf(false) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var exitOffsetPx by remember { mutableFloatStateOf(0f) }
    val sheetOffset by animateFloatAsState(
        targetValue = if (isDragging) dragOffsetPx else exitOffsetPx,
        animationSpec = when {
            isDragging -> snap()
            exitOffsetPx > 0f -> tween(
                durationMillis = 200,
                easing = FastOutSlowInEasing,
            )

            else -> spring(
                dampingRatio = 1f,
                stiffness = Spring.StiffnessMediumLow,
            )
        },
        finishedListener = { value ->
            if (!isDragging && exitOffsetPx > 0f && value >= exitOffsetPx - 1f) {
                currentDismiss()
            }
        },
        label = "audioSheetOffset",
    )
    val currentSheetOffset by rememberUpdatedState(sheetOffset)

    val controlsAlpha by animateFloatAsState(
        targetValue = if (showLyrics) 0.30f else 1f,
        animationSpec = tween(280),
        label = "audio_controls_alpha"
    )
    val controlsOffset by animateDpAsState(
        targetValue = if (showLyrics) 14.dp else 0.dp,
        animationSpec = tween(280),
        label = "audio_controls_offset"
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val pageHeightPx = with(density) { maxHeight.toPx() }
        val dismissThresholdPx = pageHeightPx * 2f / 3f
        val startExit: () -> Unit = {
            if (!dismissing && exitOffsetPx == 0f) {
                isDragging = false
                exitOffsetPx = pageHeightPx
            }
        }
        val handleDragModifier = Modifier.pointerInput(dismissThresholdPx) {
            detectVerticalDragGestures(
                onDragStart = {
                    if (!dismissing && exitOffsetPx == 0f) {
                        isDragging = true
                        dragOffsetPx = currentSheetOffset.coerceAtLeast(0f)
                    }
                },
                onVerticalDrag = { change, amount ->
                    if (!dismissing && exitOffsetPx == 0f) {
                        if (amount > 0f || dragOffsetPx > 0f) {
                            change.consume()
                            dragOffsetPx =
                                (dragOffsetPx + amount).coerceAtLeast(0f)
                            if (dismissThresholdPx > 0f &&
                                dragOffsetPx >= dismissThresholdPx
                            ) {
                                // Dragged far enough: finish the exit even
                                // while the finger is still down.
                                startExit()
                            }
                        }
                    }
                },
                onDragEnd = {
                    if (!dismissing && exitOffsetPx == 0f) {
                        if (dismissThresholdPx > 0f &&
                            dragOffsetPx >= dismissThresholdPx
                        ) {
                            startExit()
                        } else {
                            isDragging = false
                            exitOffsetPx = 0f
                        }
                    }
                },
                onDragCancel = {
                    if (!dismissing && exitOffsetPx == 0f) {
                        isDragging = false
                        exitOffsetPx = 0f
                    }
                }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = sheetOffset }
                .clipToBounds()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                colorScheme.surfaceVariant.copy(alpha = 0.52f),
                                colorScheme.surface,
                                colorScheme.surface
                            )
                        )
                    )
        )

        AnimatedVisibility(
            visible = showLyrics,
            enter = fadeIn(animationSpec = tween(280)),
            exit = fadeOut(animationSpec = tween(200)),
            modifier = Modifier.matchParentSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AudioArtwork(
                    metadata = metadata,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(42.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded),
                    fallback = {}
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    colorScheme.surface.copy(alpha = 0.76f),
                                    colorScheme.surface.copy(alpha = 0.88f),
                                    colorScheme.surface.copy(alpha = 0.94f)
                                )
                            )
                        )
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .then(handleDragModifier)
                    .pointerInput(Unit) {
                        detectTapGestures {
                            if (!dismissing) {
                                showLyrics = !showLyrics
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(colorScheme.onSurface.copy(alpha = 0.16f))
                )
            }
            Spacer(modifier = Modifier.height(2.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val coverSize = minOf(maxWidth * 0.86f, maxHeight * 0.92f, 380.dp)
                AnimatedContent(
                    modifier = Modifier.fillMaxSize(),
                    targetState = showLyrics,
                    contentAlignment = Alignment.Center,
                    transitionSpec = {
                        (fadeIn(tween(280, delayMillis = 40)) +
                                scaleIn(tween(300), initialScale = 0.94f)) togetherWith
                                (fadeOut(tween(180)) +
                                        scaleOut(tween(220), targetScale = 0.96f))
                    },
                    label = "audio_cover_lyrics"
                ) { lyricsVisible ->
                    if (lyricsVisible) {
                        LyricsForeground(
                            lyrics = parsedLyrics,
                            currentTimeMs = audioPlayerState.currentDurationRawValue,
                            onSeek = { timeMs ->
                                mediaRemoteExoUseCase.requestSeekTo(timeMs)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(coverSize)
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                    .border(
                                        width = 1.dp,
                                        color = colorScheme.onSurface.copy(alpha = 0.08f),
                                        shape = RoundedCornerShape(28.dp)
                                    )
                                    .clickable { showLyrics = true }
                            ) {
                                AudioArtwork(
                                    metadata = metadata,
                                    modifier = Modifier.fillMaxSize(),
                                    fallback = {
                                        Icon(
                                            modifier = Modifier.size(72.dp),
                                            painter = painterResource(
                                                xcj.app.compose_share.R.drawable.ic_audiotrack_24
                                            ),
                                            contentDescription = null,
                                            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        alpha = controlsAlpha
                        translationY = controlsOffset.toPx()
                    }
            ) {
                AnimatedVisibility(
                    visible = !showLyrics,
                    enter = fadeIn(animationSpec = tween(220)) +
                            expandVertically(animationSpec = tween(240)),
                    exit = fadeOut(animationSpec = tween(160)) +
                            shrinkVertically(animationSpec = tween(200))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Start,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Start,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Slider(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = audioPlayerState.durationRawValue > 0L,
                    value = progress.coerceIn(0f, 1f),
                    onValueChange = {
                        isScrubbing = true
                        scrubPosition = it
                    },
                    onValueChangeFinished = {
                        mediaRemoteExoUseCase.requestSeekTo(
                            (audioPlayerState.durationRawValue * scrubPosition).toLong()
                        )
                        isScrubbing = false
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = colorScheme.onSurface,
                        activeTrackColor = colorScheme.onSurface,
                        inactiveTrackColor = colorScheme.onSurfaceVariant.copy(alpha = 0.22f),
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent
                    )
                )
                AnimatedVisibility(
                    visible = !showLyrics,
                    enter = fadeIn(animationSpec = tween(160)),
                    exit = fadeOut(animationSpec = tween(140))
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = audioPlayerState.currentDuration.ifBlank { "00:00" },
                            fontSize = 12.sp,
                            color = colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = audioPlayerState.duration.ifBlank { "00:00" },
                            fontSize = 12.sp,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }

                AnimatedVisibility(
                    visible = !showLyrics,
                    enter = fadeIn(animationSpec = tween(200)) +
                            expandVertically(animationSpec = tween(220)),
                    exit = fadeOut(animationSpec = tween(150)) +
                            shrinkVertically(animationSpec = tween(180))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AudioPlayPauseButton(
                            isPlaying = audioPlayerState.isPlaying,
                            onClick = {
                                if (audioPlayerState.isPlaying) {
                                    mediaRemoteExoUseCase.requestPause()
                                } else {
                                    mediaRemoteExoUseCase.requestPlay()
                                }
                            },
                            size = 72.dp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
    }
}

@Composable
private fun LyricsForeground(
    lyrics: ParsedLyrics,
    currentTimeMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    if (lyrics.lines.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(xcj.app.music.R.string.no_lyrics),
                style = MaterialTheme.typography.bodyLarge,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val activeIndex = remember(lyrics, currentTimeMs) {
        if (!lyrics.timed) {
            -1
        } else {
            var index = -1
            lyrics.lines.forEachIndexed { lineIndex, line ->
                if ((line.timeMs ?: Long.MAX_VALUE) <= currentTimeMs + 250L) {
                    index = lineIndex
                }
            }
            index
        }
    }

    if (lyrics.timed) {
        HorizontalLyrics(
            lyrics = lyrics,
            activeIndex = activeIndex,
            onSeek = onSeek,
            modifier = modifier,
        )
        return
    }

    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) {
            // Wait for the first layout so the viewport height is known,
            // then keep the current line near the vertical center instead of
            // pinning it to the top edge.
            val viewportHeight = snapshotFlow {
                listState.layoutInfo.viewportSize.height
            }.first { it > 0 }
            listState.animateScrollToItem(
                index = activeIndex,
                scrollOffset = -(viewportHeight / 3),
            )
        }
    }
    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        itemsIndexed(lyrics.lines) { index, line ->
            val isActive = index == activeIndex
            val timeMs = line.timeMs
            Text(
                text = line.text,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = timeMs != null) {
                        timeMs?.let(onSeek)
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = if (isActive) 19.sp else 17.sp,
                    lineHeight = 30.sp
                ),
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isActive) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        item {
            Spacer(modifier = Modifier.height(96.dp))
        }
    }
}

private const val HORIZONTAL_VISIBLE_RADIUS = 3
private val HORIZONTAL_LINE_SPACING = 78.dp
private val HORIZONTAL_BASE_FONT_SIZE = 21.sp

/**
 * Horizontal lyric mode: a focused stack of straight, full-width lines.
 *
 * The stack only shows the lines around the current one. As playback advances
 * the whole stack glides vertically, the focused line grows and darkens while
 * the lines leaving the focus shrink and fade, so the lyrics refresh with the
 * song instead of sitting on static rows.
 */
@Composable
private fun HorizontalLyrics(
    lyrics: ParsedLyrics,
    activeIndex: Int,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val focalIndex = activeIndex.coerceAtLeast(0)
    val animatedIndex by animateFloatAsState(
        targetValue = focalIndex.toFloat(),
        animationSpec = tween(
            durationMillis = 520,
            easing = FastOutSlowInEasing,
        ),
        label = "horizontalLyricsIndex",
    )
    val visibleIndices = remember(lyrics, focalIndex) {
        ((focalIndex - HORIZONTAL_VISIBLE_RADIUS)..(focalIndex + HORIZONTAL_VISIBLE_RADIUS))
            .filter { it in lyrics.lines.indices }
    }
    val density = LocalDensity.current
    val spacingPx = with(density) { HORIZONTAL_LINE_SPACING.toPx() }

    Box(modifier = modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        // Soft focal band behind the current line.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            colorScheme.primary.copy(alpha = 0.06f),
                            Color.Transparent,
                        )
                    )
                )
        )
        visibleIndices.forEach { lineIndex ->
            val line = lyrics.lines[lineIndex]
            val relative = lineIndex - animatedIndex
            val distance = abs(relative)
                .coerceAtMost(HORIZONTAL_VISIBLE_RADIUS.toFloat())
            val fraction = distance / HORIZONTAL_VISIBLE_RADIUS
            val lineAlpha = 1f - 0.82f * fraction
            val lineScale = 1.15f - 0.10f * fraction
            val isActive = lineIndex == activeIndex
            Text(
                text = line.text.replace('\n', ' '),
                modifier = Modifier
                    .graphicsLayer {
                        translationY = relative * spacingPx
                        scaleX = lineScale
                        scaleY = lineScale
                        alpha = lineAlpha
                    }
                    .fillMaxWidth(0.84f)
                    .clickable(enabled = line.timeMs != null) {
                        line.timeMs?.let(onSeek)
                    }
                    .padding(vertical = 8.dp),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = HORIZONTAL_BASE_FONT_SIZE,
                    lineHeight = 30.sp,
                ),
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                color = if (isActive) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun extractLyrics(metadata: MediaMetadata?): String? {
    val extras = metadata?.extras ?: return null
    return listOf(
        "lyrics",
        "LYRICS",
        "unsynchronized_lyric",
        "USLT"
    ).firstNotNullOfOrNull { key ->
        extras.getString(key)?.takeIf { it.isNotBlank() }
    }
}
