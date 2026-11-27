package xcj.app.appsets.ui.compose.log

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import xcj.app.appsets.settings.AppSetsModuleSettings
import xcj.app.appsets.settings.LogOverlaySettings
import xcj.app.compose_share.components.HAZE_KEY_OF_MAIN
import xcj.app.compose_share.components.rememberHazeStateOf
import xcj.app.compose_share.modifier.hazeEffectIfAvailable
import xcj.app.starter.android.logging.AppLogManager
import kotlin.math.roundToInt

@Composable
fun FloatingLogWindow(
    modifier: Modifier = Modifier,
) {
    if (!LogOverlaySettings.visible) {
        return
    }

    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val hazeState = rememberHazeStateOf(HAZE_KEY_OF_MAIN)
    val shape = RoundedCornerShape(18.dp)
    val listState = rememberLazyListState()
    var lines by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        while (true) {
            lines = AppLogManager.snapshotLines(180)
            delay(500)
        }
    }
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            listState.scrollToItem(lines.lastIndex)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val minWidth = 220.dp
        val minHeight = 140.dp
        val maxPanelWidth = maxOf(minWidth, maxWidth - 8.dp)
        val maxPanelHeight = maxOf(minHeight, maxHeight - 8.dp)
        val initialWidth = minOf(300.dp, maxPanelWidth)
        val initialHeight = minOf(200.dp, maxPanelHeight)

        var panelWidth by remember { mutableStateOf(initialWidth) }
        var panelHeight by remember { mutableStateOf(initialHeight) }
        var offset by remember {
            mutableStateOf(
                Offset(
                    x = (maxWidthPx - with(density) { initialWidth.toPx() } -
                            with(density) { 12.dp.toPx() }).coerceAtLeast(0f),
                    y = with(density) { 96.dp.toPx() }
                )
            )
        }

        LaunchedEffect(maxWidthPx, maxHeightPx) {
            panelWidth = panelWidth.coerceIn(minWidth, maxPanelWidth)
            panelHeight = panelHeight.coerceIn(minHeight, maxPanelHeight)
            val maxX = (maxWidthPx - with(density) { panelWidth.toPx() }).coerceAtLeast(0f)
            val maxY = (maxHeightPx - with(density) { panelHeight.toPx() }).coerceAtLeast(0f)
            offset = Offset(offset.x.coerceIn(0f, maxX), offset.y.coerceIn(0f, maxY))
        }

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(offset.x.roundToInt(), offset.y.roundToInt())
                }
                .size(panelWidth, panelHeight)
                .shadow(
                    elevation = 20.dp,
                    shape = shape,
                    ambientColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.20f),
                    spotColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.26f)
                )
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.82f))
                .hazeEffectIfAvailable(hazeState, shape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.18f))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                    shape = shape
                )
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .pointerInput(maxWidthPx, maxHeightPx) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val currentMaxX =
                                    (maxWidthPx - with(density) { panelWidth.toPx() })
                                        .coerceAtLeast(0f)
                                val currentMaxY =
                                    (maxHeightPx - with(density) { panelHeight.toPx() })
                                        .coerceAtLeast(0f)
                                offset = Offset(
                                    (offset.x + dragAmount.x).coerceIn(0f, currentMaxX),
                                    (offset.y + dragAmount.y).coerceIn(0f, currentMaxY)
                                )
                            }
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(xcj.app.appsets.R.string.logs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        modifier = Modifier
                            .size(18.dp)
                            .clickable {
                                LogOverlaySettings.visible = false
                                coroutineScope.launch {
                                    AppSetsModuleSettings.get().onLogOverlayEnabledChanged(false)
                                }
                            },
                        painter = painterResource(xcj.app.compose_share.R.drawable.ic_round_close_24),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )

                if (lines.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(xcj.app.appsets.R.string.no_logs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        items(lines) { line ->
                            Text(
                                text = line,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                lineHeight = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(26.dp)
                    .pointerInput(maxWidthPx, maxHeightPx) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val deltaWidth = with(density) { dragAmount.x.toDp() }
                            val deltaHeight = with(density) { dragAmount.y.toDp() }
                            panelWidth = (panelWidth + deltaWidth).coerceIn(
                                minWidth,
                                maxPanelWidth
                            )
                            panelHeight = (panelHeight + deltaHeight).coerceIn(
                                minHeight,
                                maxPanelHeight
                            )
                            val newMaxX =
                                (maxWidthPx - with(density) { panelWidth.toPx() })
                                    .coerceAtLeast(0f)
                            val newMaxY =
                                (maxHeightPx - with(density) { panelHeight.toPx() })
                                    .coerceAtLeast(0f)
                            offset = Offset(
                                offset.x.coerceIn(0f, newMaxX),
                                offset.y.coerceIn(0f, newMaxY)
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    modifier = Modifier.size(14.dp),
                    painter = painterResource(xcj.app.compose_share.R.drawable.ic_open_in_full_24px),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }
        }
    }
}
