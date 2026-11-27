package xcj.app.appsets.ui.compose.media.video

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.util.AttributeSet
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.util.Util
import androidx.media3.ui.TimeBar
import androidx.media3.ui.TimeBar.OnScrubListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import xcj.app.appsets.ui.compose.custom_component.AnyImage
import xcj.app.compose_share.components.LiquidGlassDialog
import xcj.app.compose_share.components.rememberSyncedSliderState
import xcj.app.starter.android.util.PurpleLogger
import java.util.Formatter
import java.util.Locale
import java.util.concurrent.CopyOnWriteArraySet

data class VideoStats(
    val views: Int,
    val authorName: String?,
    val title: String?,
)

@SuppressLint("UnsafeOptInUsageError", "ViewConstructor")
class DesignComposedTimeBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr), TimeBar {

    private var customNightThemeState: MutableState<Boolean> = mutableStateOf(false)
    private var aspectRadioState: MutableState<Boolean> = mutableStateOf(false)
    private var zoomScaleState: MutableState<Float>? = null
    private var onResetZoom: (() -> Unit)? = null
    private var avatarUrlState: MutableState<Any?>? = null
    private var avatarFallbackState: MutableState<String?>? = null
    private var statsState: MutableState<VideoStats?>? = null
    private var onAvatarLongClick: (() -> Unit)? = null

    private val composeView = ComposeView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            LayoutParams.MATCH_PARENT,
            LayoutParams.WRAP_CONTENT
        )
    }

    fun configure(
        customNightThemeState: MutableState<Boolean>,
        aspectRadioState: MutableState<Boolean>,
        zoomScaleState: MutableState<Float>? = null,
        onResetZoom: (() -> Unit)? = null,
        avatarUrlState: MutableState<Any?>? = null,
        avatarFallbackState: MutableState<String?>? = null,
        statsState: MutableState<VideoStats?>? = null,
        onAvatarLongClick: (() -> Unit)? = null,
    ) {
        this.customNightThemeState = customNightThemeState
        this.aspectRadioState = aspectRadioState
        this.zoomScaleState = zoomScaleState
        this.onResetZoom = onResetZoom
        this.avatarUrlState = avatarUrlState
        this.avatarFallbackState = avatarFallbackState
        this.statsState = statsState
        this.onAvatarLongClick = onAvatarLongClick
        renderContent()
    }
    companion object {
        private const val TAG = "DesignTimeBar"
    }

    private var durationState: MutableState<Long> = mutableLongStateOf(0)
    private var positionState: MutableState<Long> = mutableLongStateOf(0)
    private var bufferPositionState: MutableState<Long> = mutableLongStateOf(0)

    private val formatBuilder = StringBuilder()
    private val formatter = Formatter(formatBuilder, Locale.getDefault())

    private val listeners: CopyOnWriteArraySet<OnScrubListener> =
        CopyOnWriteArraySet<OnScrubListener>()

    override fun addListener(listener: OnScrubListener) {
        PurpleLogger.current.d(TAG, "addListener")
        listeners.add(listener)
    }

    override fun removeListener(listener: OnScrubListener) {
        PurpleLogger.current.d(TAG, "removeListener")
        listeners.remove(listener)
    }

    override fun setEnabled(enabled: Boolean) {
        PurpleLogger.current.d(TAG, "setEnabled, enable:$enabled")
    }

    override fun setKeyTimeIncrement(time: Long) {
        PurpleLogger.current.d(TAG, "setKeyTimeIncrement, time:$time")
    }

    override fun setKeyCountIncrement(count: Int) {
        PurpleLogger.current.d(TAG, "setKeyCountIncrement, count:$count")
    }

    override fun setPosition(position: Long) {
        this.positionState.value = position
        PurpleLogger.current.d(TAG, "setPosition, position:$position")
    }

    override fun setBufferedPosition(bufferedPosition: Long) {
        this.bufferPositionState.value = bufferedPosition
        PurpleLogger.current.d(TAG, "setBufferedPosition, bufferedPosition:$bufferedPosition")
    }

    override fun setDuration(duration: Long) {
        this.durationState.value = duration
    }

    override fun getPreferredUpdateDelay(): Long {
        if (durationState.value == 0L || durationState.value == C.TIME_UNSET) {
            return Long.MAX_VALUE
        }
        return 1000
    }

    override fun setAdGroupTimesMs(
        adGroupTimesMs: LongArray?,
        playedAdGroups: BooleanArray?,
        adGroupCount: Int
    ) {
        PurpleLogger.current.d(TAG, "setAdGroupTimesMs")
    }

    init {
        addView(composeView)
        renderContent()
    }

    private fun renderContent() {
        composeView.setContent {
            TimerBarComposeContent()
        }
    }

    @Composable
    fun TimerBarComposeContent() {
        val density = LocalDensity.current
        var boxSize = remember {
            mutableStateOf(IntSize.Zero)
        }
        val bufferBoxWidth = remember {
            derivedStateOf {
                val duration = durationState.value
                val bufferPosition = bufferPositionState.value
                if (duration == 0L || duration == C.TIME_UNSET) {
                    0.dp
                } else {
                    with(density) {
                        val availableWidth = boxSize.value.width
                        val percentage = bufferPosition.toFloat() / duration.toFloat()
                        (availableWidth * percentage).toDp()
                    }
                }
            }
        }
        val bufferBoxWidthAnimateState = animateDpAsState(bufferBoxWidth.value)
        val hapticFeedback = LocalHapticFeedback.current
        val backDispatcherOwner = LocalOnBackPressedDispatcherOwner.current
        val avatarDescription = stringResource(xcj.app.appsets.R.string.user)
        /*
         * The player page always renders its own background (black in night mode,
         * surface in day mode) independently from the app theme, so the control card
         * must not take its colors from MaterialTheme alone: a light themed surface
         * over a black video reads as a gray slab, and a dark themed surface has no
         * contrast at all. Everything inside the card follows the local night mode
         * state instead, which keeps icons and the card itself readable over any
         * frame (including an empty/black one).
         */
        val isNightMode = customNightThemeState.value
        val colorScheme = MaterialTheme.colorScheme
        val controlContentColor = if (isNightMode) {
            Color.White.copy(alpha = 0.94f)
        } else {
            colorScheme.onSurface
        }
        // A pure black scrim would disappear on a black/empty video frame, so the
        // night card keeps a very dark gray body with a light rim instead.
        val controlSurfaceColor = if (isNightMode) {
            Color(0xFF1A1B1F).copy(alpha = 0.86f)
        } else {
            colorScheme.surface.copy(alpha = 0.88f)
        }
        val controlBorderColor = if (isNightMode) {
            Color.White.copy(alpha = 0.22f)
        } else {
            colorScheme.outline.copy(alpha = 0.38f)
        }
        val controlPillColor = if (isNightMode) {
            Color.White.copy(alpha = 0.14f)
        } else {
            colorScheme.onSurface.copy(alpha = 0.07f)
        }
        val controlPillBorderColor = if (isNightMode) {
            Color.White.copy(alpha = 0.22f)
        } else {
            colorScheme.outline.copy(alpha = 0.32f)
        }
        val controlTrackColor = if (isNightMode) {
            Color.White.copy(alpha = 0.28f)
        } else {
            colorScheme.onSurface.copy(alpha = 0.16f)
        }
        Box(
            modifier = androidx.compose.ui.Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            val configuration = LocalConfiguration.current
            val overrideModifier =
                if (configuration.orientation == Configuration.ORIENTATION_PORTRAIT) {
                    Modifier
                        .shadow(8.dp, MaterialTheme.shapes.extraLarge)
                        .background(
                            controlSurfaceColor,
                            MaterialTheme.shapes.extraLarge
                        )
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.extraLarge)
                        .border(
                            1.dp,
                            controlBorderColor,
                            MaterialTheme.shapes.extraLarge
                        )
                } else {
                    Modifier
                        .shadow(8.dp, MaterialTheme.shapes.extraLarge)
                        .background(
                            controlSurfaceColor,
                            MaterialTheme.shapes.extraLarge
                        )
                        .width(TextFieldDefaults.MinWidth + 72.dp)
                        .clip(MaterialTheme.shapes.extraLarge)
                        .border(
                            1.dp,
                            controlBorderColor,
                            MaterialTheme.shapes.extraLarge
                        )
                }
            Box(
                modifier = overrideModifier
            ) {
                Column(
                    Modifier
                        .clip(MaterialTheme.shapes.extraLarge)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    backDispatcherOwner?.onBackPressedDispatcher?.onBackPressed()
                                }
                                .padding(4.dp),
                            painter = painterResource(xcj.app.compose_share.R.drawable.ic_round_chevron_left_24),
                            contentDescription = stringResource(xcj.app.appsets.R.string.return_),
                            tint = controlContentColor
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = androidx.compose.ui.Modifier
                                .background(
                                    controlPillColor,
                                    CircleShape
                                )
                                .padding(
                                    horizontal = 6.dp,
                                    vertical = 2.dp
                                )
                                .clip(CircleShape)
                        ) {
                            val positionText =
                                Util.getStringForTime(formatBuilder, formatter, positionState.value)
                            val durationText =
                                Util.getStringForTime(formatBuilder, formatter, durationState.value)
                            Text(
                                "$positionText / $durationText",
                                fontSize = 10.sp,
                                color = controlContentColor
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                // The zoom badge adds/removes width at the end of this
                                // pill; animating the size keeps the icons from jumping
                                // sideways when the badge finishes disappearing.
                                .animateContentSize(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                                .background(
                                    controlPillColor,
                                    CircleShape
                                )
                                .border(
                                    1.dp,
                                    controlPillBorderColor,
                                    CircleShape
                                )
                                .clip(CircleShape)
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val lightThemeIconId = if (customNightThemeState.value) {
                                xcj.app.compose_share.R.drawable.ic_outline_light_mode_24
                            } else {
                                xcj.app.compose_share.R.drawable.ic_outline_nightlight_24
                            }
                            Icon(
                                modifier = Modifier
                                    .clickable(onClick = {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        customNightThemeState.value = !customNightThemeState.value
                                    })
                                    .padding(4.dp),
                                painter = painterResource(id = lightThemeIconId),
                                contentDescription = "change ui mode",
                                tint = controlContentColor
                            )
                            val zoomIconResId = if (aspectRadioState.value) {
                                xcj.app.compose_share.R.drawable.ic_round_close_fullscreen_24
                            } else {
                                xcj.app.compose_share.R.drawable.ic_open_in_full_24px
                            }
                            Icon(
                                modifier = Modifier
                                    .clickable(onClick = {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        aspectRadioState.value = !aspectRadioState.value
                                    })
                                    .padding(4.dp),
                                painter = painterResource(id = zoomIconResId),
                                contentDescription = "change ui mode",
                                tint = controlContentColor
                            )
                            val zoomScale = zoomScaleState?.value ?: 1f
                            // The badge lives at the end of a Row, so the default
                            // horizontal expand/shrink animation clipped the rounded
                            // pill (and the text inside it) while disappearing. Fade
                            // and scale it instead, and keep it visible for a short
                            // moment after returning to 1x so the crossing of the
                            // visibility threshold does not flicker.
                            var showZoomBadge by remember { mutableStateOf(false) }
                            LaunchedEffect(zoomScale) {
                                if (zoomScale > 1.01f) {
                                    showZoomBadge = true
                                } else if (showZoomBadge) {
                                    delay(400)
                                    showZoomBadge = false
                                }
                            }
                            AnimatedVisibility(
                                visible = showZoomBadge,
                                enter = fadeIn(tween(160)) +
                                        scaleIn(animationSpec = tween(200), initialScale = 0.85f),
                                exit = fadeOut(tween(140)) +
                                        scaleOut(animationSpec = tween(180), targetScale = 0.85f)
                            ) {
                                Text(
                                    modifier = Modifier
                                        .background(
                                            MaterialTheme.colorScheme.primaryContainer,
                                            CircleShape
                                        )
                                        .clip(CircleShape)
                                        .clickable { onResetZoom?.invoke() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    text = String.format(Locale.US, "%.1fx", zoomScale),
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        val avatarUrl = avatarUrlState?.value
                        val avatarFallback = avatarFallbackState?.value
                        if (avatarUrl != null || avatarFallback != null) {
                            Spacer(Modifier.width(8.dp))
                            val showStats = remember { mutableStateOf(false) }
                            Box {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .background(
                                            controlPillColor,
                                            CircleShape
                                        )
                                        .clip(CircleShape)
                                        .border(
                                            1.dp,
                                            controlPillBorderColor,
                                            CircleShape
                                        )
                                        .combinedClickable(
                                            onClick = { showStats.value = true },
                                            onLongClick = {
                                                hapticFeedback.performHapticFeedback(
                                                    HapticFeedbackType.LongPress
                                                )
                                                onAvatarLongClick?.invoke()
                                            }
                                        )
                                        .semantics {
                                            contentDescription = avatarDescription
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (avatarUrl != null) {
                                        AnyImage(
                                            modifier = Modifier.fillMaxSize(),
                                            model = avatarUrl
                                        )
                                    } else {
                                        Text(
                                            text = avatarFallback
                                                ?.trim()
                                                ?.takeIf { it.isNotEmpty() }
                                                ?.take(1)
                                                ?: "?",
                                            fontSize = 12.sp,
                                            color = controlContentColor
                                        )
                                    }
                                }
                                VideoStatsDialog(
                                    visible = showStats.value,
                                    avatarUrl = avatarUrl,
                                    avatarFallback = avatarFallback,
                                    stats = statsState?.value,
                                    isNightMode = isNightMode,
                                    onDismiss = { showStats.value = false }
                                )
                            }
                        }
                    }


                    val sliderPosition = remember {
                        mutableFloatStateOf(0f)
                    }
                    LaunchedEffect(positionState.value) {
                        val newSliderPosition =
                            if (durationState.value == 0L || durationState.value == C.TIME_UNSET) {
                                0f
                            } else {
                                positionState.value.toFloat() / durationState.value.toFloat()
                            }
                        if (sliderPosition.floatValue != newSliderPosition) {
                            sliderPosition.floatValue = newSliderPosition
                        }
                    }

                    val coroutineScope = rememberCoroutineScope()

                    val interactionSource: MutableInteractionSource =
                        remember { MutableInteractionSource() }

                    LaunchedEffect(interactionSource) {
                        interactionSource.interactions.collect { interaction ->
                            when (interaction) {
                                is DragInteraction.Start -> {
                                    dispatchScrubStart(coroutineScope, sliderPosition.floatValue)
                                }

                                is DragInteraction.Cancel -> {
                                    dispatchScrubStop(coroutineScope, sliderPosition.floatValue, true)
                                }

                                is DragInteraction.Stop -> {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    dispatchScrubStop(coroutineScope, sliderPosition.floatValue, false)
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .fillMaxWidth()
                            .onSizeChanged {
                                boxSize.value = it
                            },
                    ) {
                        Spacer(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .background(
                                    controlTrackColor,
                                    CircleShape
                                )
                                .clip(CircleShape)
                                .width(bufferBoxWidthAnimateState.value)
                                .height(20.dp)
                        )
                        val sliderState = rememberSyncedSliderState(
                            sliderPosition.floatValue
                        )
                        Slider(
                            state = sliderState,
                            interactionSource = interactionSource,
                            onValueChange = { progress ->
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                sliderPosition.floatValue = progress
                                sliderState.value = progress
                                dispatchScrubMove(coroutineScope, progress)
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = controlContentColor,
                                activeTrackColor = controlContentColor,
                                inactiveTrackColor = controlTrackColor,
                                activeTickColor = Color.Transparent,
                                inactiveTickColor = Color.Transparent
                            )
                        )
                    }
                }
            }
        }
    }

    fun dispatchScrubMove(scope: CoroutineScope, progress: Float) {
        val duration = durationState.value
        if (duration == 0L || duration == C.TIME_UNSET) {
            return
        }
        PurpleLogger.current.d(TAG, "dispatchScrubMove, progress:$progress")
        scope.launch {
            listeners.forEach {
                it.onScrubMove(
                    this@DesignComposedTimeBar,
                    (progress * duration).toLong()
                )
            }
        }
    }

    fun dispatchScrubStart(scope: CoroutineScope, progress: Float) {
        val duration = durationState.value
        if (duration == 0L || duration == C.TIME_UNSET) {
            return
        }
        PurpleLogger.current.d(TAG, "dispatchScrubStart, progress:$progress")
        scope.launch {
            listeners.forEach {
                it.onScrubStart(
                    this@DesignComposedTimeBar,
                    (progress * duration).toLong()
                )
            }
        }
    }

    fun dispatchScrubStop(scope: CoroutineScope, progress: Float, cancel: Boolean) {
        val duration = durationState.value
        if (duration == 0L || duration == C.TIME_UNSET) {
            return
        }
        PurpleLogger.current.d(TAG, "dispatchScrubStop, progress:$progress")
        scope.launch {
            listeners.forEach {
                it.onScrubStop(
                    this@DesignComposedTimeBar,
                    (progress * duration).toLong(),
                    cancel
                )
            }
        }
    }
}

@Composable
private fun VideoStatsDialog(
    visible: Boolean,
    avatarUrl: Any?,
    avatarFallback: String?,
    stats: VideoStats?,
    isNightMode: Boolean,
    onDismiss: () -> Unit,
) {
    /*
     * The dialog floats above the video page, which has its own background mode
     * (night = black, day = surface) independent from the app theme. Taking the glass
     * colors from MaterialTheme made the dialog look like a washed out light card on a
     * black player while the control card right below it was dark. Follow the player
     * mode here as well so both surfaces match.
     */
    val dialogSurfaceColor = if (isNightMode) {
        Color(0xFF15161A)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val dialogSurfaceVariantColor = if (isNightMode) {
        Color(0xFF1E1F24)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val dialogContentColor = if (isNightMode) {
        Color.White.copy(alpha = 0.94f)
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val avatarBackgroundColor = if (isNightMode) {
        Color.White.copy(alpha = 0.10f)
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val avatarContentColor = if (isNightMode) {
        dialogContentColor
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val avatarBorderColor = if (isNightMode) {
        Color.White.copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }
    LiquidGlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 320.dp),
        // The dialog floats above video frames, which can be completely black, so it
        // needs a bit more body than a fully transparent glass card.
        surfaceAlpha = 0.94f,
        surfaceVariantAlpha = 0.88f,
        highlightAlpha = if (isNightMode) 0.06f else 0f,
        surfaceColor = dialogSurfaceColor,
        surfaceVariantColor = dialogSurfaceVariantColor,
        contentColor = dialogContentColor
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .background(
                        avatarBackgroundColor,
                        CircleShape
                    )
                    .padding(2.dp)
                    .clip(CircleShape)
                    .border(
                        1.dp,
                        avatarBorderColor,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (avatarUrl != null) {
                    AnyImage(
                        modifier = Modifier.fillMaxSize(),
                        model = avatarUrl
                    )
                } else {
                    Text(
                        text = avatarFallback
                            ?.trim()
                            ?.firstOrNull()
                            ?.toString()
                            ?: "?",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = avatarContentColor
                    )
                }
            }
            Text(
                text = stats?.authorName?.takeIf { it.isNotBlank() }
                    ?: avatarFallback?.takeIf { it.isNotBlank() }
                    ?: stringResource(xcj.app.appsets.R.string.user),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = dialogContentColor
            )
            if (stats != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(xcj.app.appsets.R.string.video_views_label),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = dialogContentColor
                    )
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.bodySmall,
                        color = dialogContentColor.copy(alpha = 0.55f)
                    )
                    Text(
                        text = String.format(Locale.getDefault(), "%,d", stats.views),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = dialogContentColor
                    )
                }
                stats.title
                    ?.takeIf { it.isNotBlank() }
                    ?.let { title ->
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = dialogContentColor,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
            } else {
                Text(
                    text = stringResource(xcj.app.appsets.R.string.no_content),
                    style = MaterialTheme.typography.bodySmall,
                    color = dialogContentColor.copy(alpha = 0.7f)
                )
            }
        }
    }
}
