package xcj.app.appsets.ui.compose.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import xcj.app.appsets.R
import xcj.app.appsets.ui.compose.custom_component.HideNavBar
import xcj.app.compose_share.components.BackActionTopBar
import xcj.app.compose_share.components.HAZE_KEY_OF_PAGE
import xcj.app.compose_share.components.LocalHazedStateMap
import xcj.app.compose_share.modifier.hazeEffectIfAvailable
import xcj.app.compose_share.modifier.hazeSourceIfAvailable
import xcj.app.compose_share.modifier.rememberHazeStateIfAvailable
import xcj.app.starter.android.logging.AppLogManager

@Composable
fun LogViewerPage(
    onBackClick: () -> Unit,
) {
    HideNavBar()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var logsText by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var refreshToken by remember { mutableIntStateOf(0) }
    val lines = remember(logsText) {
        if (logsText.isBlank()) emptyList() else logsText.lines()
    }
    val listState = rememberLazyListState()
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
    val navigationBarHeight =
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomBarSpace = 64.dp + navigationBarHeight

    LaunchedEffect(refreshToken) {
        loading = true
        logsText = AppLogManager.readRecentLogs(3000)
        loading = false
    }
    LaunchedEffect(lines) {
        if (lines.isNotEmpty()) {
            listState.scrollToItem(lines.lastIndex)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSourceIfAvailable(pageHazeState)
        ) {
            when {
                loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                lines.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.no_logs),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            top = 0.dp,
                            end = 12.dp,
                            bottom = bottomBarSpace + 12.dp
                        )
                    ) {
                        items(lines) { line ->
                            Text(
                                text = line,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }
        }

        LogBottomActions(
            hazeState = pageHazeState,
            modifier = Modifier.align(Alignment.BottomCenter),
            onRefresh = { refreshToken++ },
            onExport = {
                coroutineScope.launch {
                    val exported = exportAndShareLogs(context)
                    if (!exported) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.logs_export_failed),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            onClear = {
                coroutineScope.launch {
                    AppLogManager.clearLogs()
                    refreshToken++
                    Toast.makeText(
                        context,
                        context.getString(R.string.logs_cleared),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )

        BackActionTopBar(
            backButtonText = null,
            onBackClick = onBackClick
        )
    }
}

@Composable
private fun LogBottomActions(
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit,
    onExport: () -> Unit,
    onClear: () -> Unit,
) {
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
            .hazeEffectIfAvailable(hazeState, shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.16f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f),
                shape = shape
            )
            .navigationBarsPadding()
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onRefresh) {
            Text(text = stringResource(R.string.refresh))
        }
        TextButton(onClick = onExport) {
            Text(text = stringResource(R.string.export_logs))
        }
        TextButton(onClick = onClear) {
            Text(
                text = stringResource(R.string.clear_logs),
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
