package xcj.app.appsets.ui.compose.media.music

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import xcj.app.appsets.ui.compose.LocalUseCaseOfMediaRemoteExo
import xcj.app.appsets.ui.compose.custom_component.HideNavBar

/**
 * Immersive full-screen audio player.
 *
 * The cover is the default view. Tapping the cover or the lyrics entry switches
 * to the lyrics view: the cover becomes a blurred full-page background and the
 * controls move to the bottom with reduced opacity. Tapping the lyrics (or the
 * "show cover" control) returns to the cover.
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
        stringResource(xcj.app.appsets.R.string.audio)
    }
    val artist = audioPlayerState.art.ifBlank {
        stringResource(xcj.app.appsets.R.string.unknown_artist)
    }
    val lyrics = remember(metadata) {
        extractLyrics(metadata)
    }
    val progress = if (isScrubbing) scrubPosition else audioPlayerState.progress

    val density = LocalDensity.current
    val dismissThreshold = with(density) { 100.dp.toPx() }
    var dismissing by remember { mutableStateOf(false) }
    val dismissAction: () -> Unit = {
        if (!dismissing) {
            dismissing = true
            mediaRemoteExoUseCase.isAudioCardVisible.value = false
            onBackClick()
        }
    }
    val currentDismiss by rememberUpdatedState(dismissAction)
    var nestedDragDistance by remember { mutableFloatStateOf(0f) }
    val dismissNestedScrollConnection = remember(dismissThreshold) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (available.y > 0f) {
                    nestedDragDistance += available.y
                    if (nestedDragDistance > dismissThreshold) {
                        nestedDragDistance = 0f
                        currentDismiss()
                    }
                } else if (available.y < 0f) {
                    nestedDragDistance = 0f
                }
                return Offset.Zero
            }
        }
    }
    val dismissDragModifier = if (showLyrics) {
        Modifier
    } else {
        Modifier.pointerInput(Unit) {
            var drag = 0f
            detectVerticalDragGestures(
                onVerticalDrag = { change, amount ->
                    if (amount > 0f) {
                        drag += amount
                        change.consume()
                    } else {
                        drag = 0f
                    }
                },
                onDragEnd = {
                    if (drag > dismissThreshold) {
                        dismissAction()
                    }
                    drag = 0f
                },
                onDragCancel = { drag = 0f }
            )
        }
    }
    val handleDragModifier = Modifier.pointerInput(Unit) {
        var drag = 0f
        detectVerticalDragGestures(
            onVerticalDrag = { change, amount ->
                if (amount > 0f) {
                    drag += amount
                    change.consume()
                } else {
                    drag = 0f
                }
            },
            onDragEnd = {
                if (drag > dismissThreshold) {
                    dismissAction()
                }
                drag = 0f
            },
            onDragCancel = { drag = 0f }
        )
    }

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(dismissNestedScrollConnection)
            .then(dismissDragModifier)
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
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .then(handleDragModifier),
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
            Spacer(modifier = Modifier.height(4.dp))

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
                            lyrics = lyrics,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .clickable { showLyrics = false }
                                .padding(horizontal = 24.dp, vertical = 12.dp)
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
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                        .clip(CircleShape)
                                        .background(colorScheme.surface.copy(alpha = 0.82f))
                                        .border(
                                            width = 1.dp,
                                            color = colorScheme.outline.copy(alpha = 0.18f),
                                            shape = CircleShape
                                        )
                                ) {
                                    TextButton(
                                        onClick = { showLyrics = true },
                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                        colors = ButtonDefaults.textButtonColors(
                                            contentColor = colorScheme.onSurfaceVariant
                                        )
                                    ) {
                                        Text(
                                            text = stringResource(
                                                xcj.app.appsets.R.string.lyrics
                                            )
                                        )
                                    }
                                }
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

@Composable
private fun LyricsForeground(
    lyrics: String?,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(xcj.app.appsets.R.string.lyrics),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            modifier = Modifier.fillMaxWidth(),
            text = lyrics ?: stringResource(xcj.app.appsets.R.string.no_lyrics),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 18.sp,
                lineHeight = 32.sp
            ),
            fontWeight = if (lyrics == null) FontWeight.Normal else FontWeight.Medium,
            color = if (lyrics == null) {
                colorScheme.onSurfaceVariant
            } else {
                colorScheme.onSurface
            },
            textAlign = TextAlign.Center
        )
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
