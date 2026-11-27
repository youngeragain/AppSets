package xcj.app.appsets.ui.compose.settings

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import xcj.app.appsets.account.LocalAccountManager
import xcj.app.appsets.settings.AppSetsModuleSettings
import xcj.app.appsets.settings.LogOverlaySettings
import xcj.app.appsets.settings.ServerConfig
import xcj.app.appsets.settings.ServerConfigPreferences
import xcj.app.appsets.ui.compose.custom_component.AnyImage
import xcj.app.appsets.ui.model.state.AccountStatus
import xcj.app.appsets.ui.compose.custom_component.ShowNavBar
import xcj.app.appsets.ui.compose.LocalUseCaseOfNavigation
import xcj.app.appsets.ui.compose.custom_component.VerticalOverscrollBox
import xcj.app.appsets.ui.compose.theme.ExtraLarge2
import xcj.app.appsets.ui.compose.custom_component.preview_tooling.DesignPreviewCompositionLocalProvider
import xcj.app.compose_share.components.HAZE_KEY_OF_PAGE
import xcj.app.compose_share.components.LocalHazedStateMap
import xcj.app.compose_share.components.LiquidGlassDialog
import xcj.app.compose_share.components.rememberSyncedSliderState
import xcj.app.compose_share.modifier.hazeEffectIfAvailable
import xcj.app.compose_share.modifier.hazeSourceIfAvailable
import xcj.app.starter.android.logging.AppLogManager
import xcj.app.starter.test.LocalPurpleCoroutineScope
import dev.chrisbanes.haze.rememberHazeState

private val SettingsRailWidth = 100.dp
private val SettingsRailSpace = SettingsRailWidth + 20.dp

@Preview(showBackground = true)
@Composable
fun SettingsPagePreView() {
    DesignPreviewCompositionLocalProvider {
        SettingsPage({}, {})
    }
}

@Composable
fun SettingsGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
        )
        content()
    }
}

@Composable
fun SettingsPage(
    onAboutClick: () -> Unit,
    onPrivacyAndPermissionClick: () -> Unit,
    onLogClick: () -> Unit = {},
    onCliClick: () -> Unit = {},
    onUserProfileClick: () -> Unit = {},
    onAccountActionClick: () -> Unit = {},
) {
    ShowNavBar()
    val settingsTabTitleRes = remember {
        listOf(
            xcj.app.appsets.R.string.session,
            xcj.app.appsets.R.string.ui_effect,
            xcj.app.appsets.R.string.home_page,
            xcj.app.appsets.R.string.server,
            xcj.app.appsets.R.string.logs,
            xcj.app.appsets.R.string.developer_tools,
            xcj.app.appsets.R.string.permissions_and_privacy,
            xcj.app.appsets.R.string.about,
        )
    }
    var selectedIndex by remember { mutableIntStateOf(0) }
    val pageHazeState = rememberHazeState()
    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val hazeStateMap = LocalHazedStateMap.current
    DisposableEffect(pageHazeState) {
        hazeStateMap[HAZE_KEY_OF_PAGE] = pageHazeState
        onDispose {
            if (hazeStateMap[HAZE_KEY_OF_PAGE] === pageHazeState) {
                hazeStateMap.remove(HAZE_KEY_OF_PAGE)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = SettingsRailSpace)
                .hazeSourceIfAvailable(pageHazeState)
        ) {
            AnimatedContent(
                targetState = selectedIndex,
                modifier = Modifier.fillMaxSize(),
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
                label = "settings_page_switch"
            ) { page ->
                VerticalOverscrollBox(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = TextFieldDefaults.MinWidth * 2)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                top = statusBarTopPadding + 12.dp,
                                bottom = 98.dp
                            )
                    ) {
                        if (page == 0) {
                            UserSettingsComponent(
                                onUserProfileClick = onUserProfileClick,
                                onAccountActionClick = onAccountActionClick
                            )
                        } else when (page - 1) {
                            0 -> SessionSettingsComponent()
                            1 -> InterfaceEffectSettingsComponent()
                            2 -> HomePageTabsSettingsComponent()
                            3 -> ServerSettingsComponent()
                            4 -> LogSettingsComponent(onViewLogs = onLogClick)
                            5 -> {
                                Spacer(modifier = Modifier.height(8.dp))
                                SettingsClickableItem(
                                    icon = xcj.app.compose_share.R.drawable.ic_notes_24,
                                    title = stringResource(xcj.app.appsets.R.string.cli),
                                    onClick = onCliClick
                                )
                            }

                            6 -> {
                                Spacer(modifier = Modifier.height(8.dp))
                                SettingsClickableItem(
                                    icon = xcj.app.compose_share.R.drawable.ic_outline_privacy_tip_24,
                                    title = stringResource(id = xcj.app.appsets.R.string.check),
                                    onClick = onPrivacyAndPermissionClick
                                )
                            }

                            7 -> {
                                Spacer(modifier = Modifier.height(8.dp))
                                SettingsClickableItem(
                                    icon = xcj.app.compose_share.R.drawable.ic_info_24,
                                    title = stringResource(id = xcj.app.appsets.R.string.check),
                                    onClick = onAboutClick
                                )
                            }
                        }
                    }
                }
            }
        }

        SettingsTabsRail(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 8.dp, top = statusBarTopPadding + 12.dp),
            titleResList = settingsTabTitleRes,
            selectedIndex = selectedIndex,
            onTabClick = { selectedIndex = it }
        )
    }
}

@Composable
private fun SettingsTabsRail(
    modifier: Modifier = Modifier,
    titleResList: List<Int>,
    selectedIndex: Int,
    onTabClick: (Int) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        listState.animateScrollToItem(selectedIndex)
    }
    LazyColumn(
        modifier = modifier
            .width(SettingsRailWidth)
            .heightIn(max = 420.dp),
        state = listState,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        item(key = "user") {
            SettingsRailItem(
                text = stringResource(xcj.app.appsets.R.string.user),
                selected = selectedIndex == 0,
                onClick = { onTabClick(0) }
            )
        }
        itemsIndexed(titleResList) { index, titleRes ->
            SettingsRailItem(
                text = stringResource(titleRes),
                selected = index + 1 == selectedIndex,
                onClick = { onTabClick(index + 1) }
            )
        }
    }
}

@Composable
private fun SettingsRailItem(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val selectionProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.74f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "settingsRailSelection"
    )
    val containerColor = colorScheme.onSurface.copy(alpha = 0.09f * selectionProgress)
    val contentColor = lerp(
        colorScheme.onSurfaceVariant,
        colorScheme.onSurface,
        selectionProgress
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp)
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            letterSpacing = 0.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = contentColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun UserSettingsComponent(
    onUserProfileClick: () -> Unit,
    onAccountActionClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val accountStatus by LocalAccountManager.accountStatus
    val isLoggedIn = accountStatus is AccountStatus.Logged
    var showLogoutConfirm by remember { mutableStateOf(false) }

    AnimatedContent(
        targetState = isLoggedIn,
        transitionSpec = {
            (fadeIn(tween(durationMillis = 220, delayMillis = 30)) + slideInVertically(
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                initialOffsetY = { it / 14 }
            )).togetherWith(
                fadeOut(tween(durationMillis = 140)) + slideOutVertically(
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    targetOffsetY = { -it / 18 }
                )
            ).using(
                SizeTransform(
                    clip = false,
                    sizeAnimationSpec = { _, _ ->
                        tween(durationMillis = 260, easing = FastOutSlowInEasing)
                    }
                )
            )
        },
        label = "userLoginStateContent"
    ) { loggedIn ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!loggedIn) {
                SettingsClickableItem(
                    icon = xcj.app.compose_share.R.drawable.ic_face_24,
                    title = stringResource(xcj.app.appsets.R.string.login_or_signup),
                    onClick = onAccountActionClick
                )
                return@Column
            }

            val userInfo = accountStatus.userInfo
            val displayName = userInfo.bioName
                ?: stringResource(xcj.app.appsets.R.string.user)
            val avatarModel = if (isLoggedIn) {
                LocalAccountManager.userAvatarRevision.value
                userInfo.bioUrl
            } else {
                null
            }

            Box(
                modifier = Modifier
                    .size(250.dp)
                    .clip(ExtraLarge2)
                    .background(colorScheme.surfaceVariant.copy(alpha = 0.7f))
                    .border(1.dp, colorScheme.outline, ExtraLarge2),
                contentAlignment = Alignment.Center
            ) {
                if (avatarModel != null) {
                    AnyImage(
                        modifier = Modifier.matchParentSize(),
                        model = avatarModel
                    )
                } else {
                    Icon(
                        painter = painterResource(
                            xcj.app.compose_share.R.drawable.ic_outline_face_24
                        ),
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = displayName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(28.dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsClickableItem(
                    icon = xcj.app.compose_share.R.drawable.ic_face_24,
                    title = stringResource(xcj.app.appsets.R.string.my_profile),
                    onClick = onUserProfileClick
                )
                SettingsClickableItem(
                    icon = xcj.app.compose_share.R.drawable.ic_round_forward_24,
                    title = stringResource(xcj.app.appsets.R.string.logout),
                    onClick = { showLogoutConfirm = true }
                )
            }
        }
    }

    LiquidGlassDialog(
        visible = showLogoutConfirm,
        onDismissRequest = { showLogoutConfirm = false },
        maxWidth = 420.dp
    ) {
        Text(
            text = stringResource(xcj.app.appsets.R.string.logout_confirm_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(xcj.app.appsets.R.string.logout_confirm_message),
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { showLogoutConfirm = false }) {
                Text(stringResource(xcj.app.appsets.R.string.cancel))
            }
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(
                onClick = {
                    showLogoutConfirm = false
                    onAccountActionClick()
                }
            ) {
                Text(stringResource(xcj.app.appsets.R.string.logout))
            }
        }
    }
}

@Composable
fun SettingsClickableItem(
    icon: Int,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Icon(
            painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_round_chevron_right_24),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
fun SettingsValueItem(
    icon: Int,
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_round_chevron_right_24),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
fun ServerSettingsComponent() {
    val context = LocalContext.current
    var serverConfig by remember {
        mutableStateOf(ServerConfigPreferences.read(context) ?: ServerConfig.default())
    }
    var showDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp)
    ) {
        SettingsValueItem(
            icon = xcj.app.compose_share.R.drawable.ic_cloud_24,
            title = stringResource(xcj.app.appsets.R.string.server_address),
            value = serverConfig.url,
            onClick = { showDialog = true }
        )
    }

    ServerConfigDialog(
        visible = showDialog,
        initialConfig = serverConfig,
        onDismiss = { showDialog = false },
        onConfirm = { newConfig ->
            showDialog = false
            if (newConfig != serverConfig) {
                LocalPurpleCoroutineScope.current.launch {
                    // Let the dialog finish its 1x -> 1.3x exit animation.
                    delay(320)
                    ServerConfigPreferences.save(context, newConfig)
                    try {
                        LocalAccountManager.onServerChanged()
                    } finally {
                        ServerConfigPreferences.restartApp(context)
                    }
                }
            }
        }
    )
}

private enum class ServerInputMode {
    URL,
    IP_PORT,
}

@Composable
private fun ServerConfigDialog(
    visible: Boolean,
    initialConfig: ServerConfig,
    onDismiss: () -> Unit,
    onConfirm: (ServerConfig) -> Unit,
) {
    var inputMode by remember { mutableStateOf(ServerInputMode.URL) }
    var urlText by remember { mutableStateOf(initialConfig.url) }
    var schema by remember { mutableStateOf(initialConfig.schema) }
    var hostText by remember { mutableStateOf(initialConfig.host) }
    var portText by remember { mutableStateOf(initialConfig.port.toString()) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val invalidAddressText = stringResource(xcj.app.appsets.R.string.invalid_server_address)

    LaunchedEffect(visible, initialConfig) {
        if (visible) {
            inputMode = ServerInputMode.URL
            urlText = initialConfig.url
            schema = initialConfig.schema
            hostText = initialConfig.host
            portText = initialConfig.port.toString()
            errorText = null
        }
    }

    LiquidGlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp)
    ) {
        Text(
            text = stringResource(xcj.app.appsets.R.string.server_address),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilterChip(
                    selected = inputMode == ServerInputMode.URL,
                    onClick = {
                        inputMode = ServerInputMode.URL
                        errorText = null
                    },
                    shape = CircleShape,
                    label = { Text(text = "URL") }
                )
                FilterChip(
                    selected = inputMode == ServerInputMode.IP_PORT,
                    onClick = {
                        inputMode = ServerInputMode.IP_PORT
                        errorText = null
                    },
                    shape = CircleShape,
                    label = {
                        Text(text = stringResource(xcj.app.appsets.R.string.server_ip_port))
                    }
                )
            }

            if (inputMode == ServerInputMode.URL) {
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = urlText,
                    onValueChange = {
                        urlText = it
                        errorText = null
                    },
                    label = {
                        Text(text = stringResource(xcj.app.appsets.R.string.server_url))
                    },
                    placeholder = { Text(text = "https://example.com:3401") },
                    singleLine = true
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilterChip(
                        selected = schema == "https",
                        onClick = {
                            schema = "https"
                            errorText = null
                        },
                        shape = CircleShape,
                        label = { Text(text = "HTTPS") }
                    )
                    FilterChip(
                        selected = schema == "http",
                        onClick = {
                            schema = "http"
                            errorText = null
                        },
                        shape = CircleShape,
                        label = { Text(text = "HTTP") }
                    )
                }
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = hostText,
                    onValueChange = {
                        hostText = it
                        errorText = null
                    },
                    label = {
                        Text(text = stringResource(xcj.app.appsets.R.string.server_host))
                    },
                    placeholder = { Text(text = "192.168.1.10") },
                    singleLine = true
                )
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = portText,
                    onValueChange = {
                        portText = it.filter(Char::isDigit)
                        errorText = null
                    },
                    label = {
                        Text(text = stringResource(xcj.app.appsets.R.string.server_port))
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }

            Text(
                text = stringResource(xcj.app.appsets.R.string.server_switch_warning),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (errorText != null) {
                Text(
                    text = errorText!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(xcj.app.appsets.R.string.cancel))
            }
            TextButton(
                onClick = {
                    val config = if (inputMode == ServerInputMode.URL) {
                        ServerConfig.parse(urlText)
                    } else {
                        val port = portText.toIntOrNull()
                        if (hostText.isBlank() || port == null || port !in 1..65535) {
                            null
                        } else {
                            ServerConfig(schema, hostText, port)
                        }
                    }
                    if (config == null) {
                        errorText = invalidAddressText
                    } else {
                        onConfirm(config.normalized())
                    }
                }
            ) {
                Text(text = stringResource(xcj.app.appsets.R.string.save))
            }
        }
    }
}

@Composable
fun LogSettingsComponent(
    onViewLogs: () -> Unit,
) {
    val context = LocalContext.current
    // Persist on the application scope so leaving the page cannot cancel the write.
    val coroutineScope = LocalPurpleCoroutineScope.current
    val appSetsModuleSettings = remember { AppSetsModuleSettings.get() }
    var loggingEnabled by remember { mutableStateOf(appSetsModuleSettings.isLoggingEnabled) }
    val logOverlayEnabled = LogOverlaySettings.visible
    var showCrashConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp)
    ) {
        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_bug_report_24,
            title = xcj.app.appsets.R.string.enable_logging,
            checked = loggingEnabled,
            onCheckedChange = {
                loggingEnabled = it
                coroutineScope.launch {
                    appSetsModuleSettings.onLoggingEnabledChanged(it)
                }
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_open_in_full_24px,
            title = xcj.app.appsets.R.string.enable_log_overlay,
            subtitle = xcj.app.appsets.R.string.enable_log_overlay_tips,
            checked = logOverlayEnabled,
            onCheckedChange = {
                LogOverlaySettings.visible = it
                coroutineScope.launch {
                    appSetsModuleSettings.onLogOverlayEnabledChanged(it)
                }
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        SettingsClickableItem(
            icon = xcj.app.compose_share.R.drawable.ic_notes_24,
            title = stringResource(xcj.app.appsets.R.string.view_logs),
            onClick = onViewLogs
        )
        SettingsClickableItem(
            icon = xcj.app.compose_share.R.drawable.ic_insert_drive_file_24,
            title = stringResource(xcj.app.appsets.R.string.export_logs),
            onClick = {
                coroutineScope.launch {
                    val exported = exportAndShareLogs(context)
                    if (!exported) {
                        Toast.makeText(
                            context,
                            context.getString(xcj.app.appsets.R.string.logs_export_failed),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        )
        SettingsClickableItem(
            icon = xcj.app.compose_share.R.drawable.ic_delete_24,
            title = stringResource(xcj.app.appsets.R.string.clear_logs),
            onClick = {
                coroutineScope.launch {
                    AppLogManager.clearLogs()
                    Toast.makeText(
                        context,
                        context.getString(xcj.app.appsets.R.string.logs_cleared),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
        SettingsClickableItem(
            icon = xcj.app.compose_share.R.drawable.ic_round_error_outline_24,
            title = stringResource(xcj.app.appsets.R.string.simulate_crash),
            onClick = { showCrashConfirm = true }
        )
    }

    LiquidGlassDialog(
        visible = showCrashConfirm,
        onDismissRequest = { showCrashConfirm = false },
        shape = RoundedCornerShape(28.dp)
    ) {
        Text(
            text = stringResource(xcj.app.appsets.R.string.simulate_crash),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(xcj.app.appsets.R.string.simulate_crash_message),
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { showCrashConfirm = false }) {
                Text(text = stringResource(xcj.app.appsets.R.string.cancel))
            }
            TextButton(
                onClick = {
                    showCrashConfirm = false
                    throw RuntimeException("Simulated crash triggered from Settings")
                }
            ) {
                Text(
                    text = stringResource(xcj.app.appsets.R.string.simulate_crash_action),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun SessionSettingsComponent() {
    // Persist on the application scope so leaving the page cannot cancel the write.
    val coroutineScope = LocalPurpleCoroutineScope.current
    val appSetsModuleSettings = remember { AppSetsModuleSettings.get() }

    var imMessageReliability by remember { mutableStateOf(appSetsModuleSettings.isBackgroundIMEnable) }
    var imBubbleAlignment by remember { mutableStateOf(appSetsModuleSettings.imBubbleAlignment) }
    var imMessageShowDate by remember { mutableStateOf(appSetsModuleSettings.isImMessageShowDate) }
    var imMessageSendType by remember { mutableStateOf(appSetsModuleSettings.imMessageDeliveryType) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp)
    ) {
        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_round_check_24,
            title = xcj.app.appsets.R.string.message_reliability,
            subtitle = xcj.app.appsets.R.string.message_reliability_tips,
            checked = imMessageReliability,
            onCheckedChange = {
                imMessageReliability = it
                coroutineScope.launch { appSetsModuleSettings.onIsIMMessageReliabilityChanged(it) }
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        SwitchSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_round_access_time_24,
            title = xcj.app.appsets.R.string.show_time,
            checked = imMessageShowDate,
            onCheckedChange = {
                imMessageShowDate = it
                coroutineScope.launch { appSetsModuleSettings.onIsIMMessageShowDateChanged(it) }
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        SingleChoiceInRowComponent(
            icon = xcj.app.compose_share.R.drawable.ic_bubble_chart_24,
            choiceTitle = xcj.app.appsets.R.string.chat_bubble_alignment,
            currentChoice = imBubbleAlignment,
            choices = listOf(
                AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_START_END to xcj.app.appsets.R.string.alignment_to_start_end,
                AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_ALL_START to xcj.app.appsets.R.string.alignment_all_to_start,
                AppSetsModuleSettings.IM_BUBBLE_ALIGNMENT_ALL_END to xcj.app.appsets.R.string.alignment_all_to_end
            ),
            onChoiceClick = {
                imBubbleAlignment = it
                coroutineScope.launch { appSetsModuleSettings.onIMBubbleAlignmentChanged(it) }
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        SingleChoiceInRowComponent(
            icon = xcj.app.compose_share.R.drawable.ic_send_24,
            choiceTitle = xcj.app.appsets.R.string.data_sending_method,
            currentChoice = imMessageSendType,
            choices = listOf(
                AppSetsModuleSettings.IM_MESSAGE_DELIVERY_TYPE_RT to
                        xcj.app.appsets.R.string.relay_delivery,
                AppSetsModuleSettings.IM_MESSAGE_DELIVERY_TYPE_DI to
                        xcj.app.appsets.R.string.send_directly
            ),
            onChoiceClick = {
                imMessageSendType = it
                coroutineScope.launch {
                    appSetsModuleSettings.onIMMessageDeliveryTypeChanged(it)
                }
            }
        )
    }
}

@Composable
fun InterfaceEffectSettingsComponent() {
    // Persist on the application scope so leaving the page cannot cancel the write.
    val coroutineScope = LocalPurpleCoroutineScope.current
    val appSetsModuleSettings = remember { AppSetsModuleSettings.get() }

    var hazeEffectType by remember {
        mutableStateOf(appSetsModuleSettings.hazeEffectType)
    }
    var hazeEffectIntensity by remember {
        mutableFloatStateOf(appSetsModuleSettings.hazeEffectIntensity)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp)
    ) {
        SingleChoiceInRowComponent(
            icon = xcj.app.compose_share.R.drawable.ic_stars_2_24,
            choiceTitle = xcj.app.appsets.R.string.haze_effect_type,
            currentChoice = hazeEffectType,
            choices = listOf(
                AppSetsModuleSettings.HAZE_EFFECT_TYPE_GLASS to
                        xcj.app.appsets.R.string.haze_effect_glass,
                AppSetsModuleSettings.HAZE_EFFECT_TYPE_BLUR to
                        xcj.app.appsets.R.string.haze_effect_blur
            ),
            onChoiceClick = {
                hazeEffectType = it
                // Apply immediately so leaving this page cannot cancel the change.
                appSetsModuleSettings.applyHazeEffectType(it)
                coroutineScope.launch {
                    appSetsModuleSettings.onHazeEffectTypeChanged(it)
                }
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        SliderSettingsItem(
            icon = xcj.app.compose_share.R.drawable.ic_graphic_eq_24,
            title = xcj.app.appsets.R.string.haze_effect_intensity,
            subtitle = xcj.app.appsets.R.string.haze_effect_intensity_subtitle,
            value = hazeEffectIntensity,
            onValueChange = {
                hazeEffectIntensity = it
                appSetsModuleSettings.applyHazeEffectIntensity(it)
            },
            onValueChangeFinished = {
                coroutineScope.launch {
                    appSetsModuleSettings.onHazeEffectIntensityChanged(hazeEffectIntensity)
                }
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        HazeEffectPreview(modifier = Modifier.padding(horizontal = 24.dp))
    }
}

@Composable
private fun HazeEffectPreview(modifier: Modifier = Modifier) {
    val hazeState = rememberHazeState()
    val colorScheme = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(22.dp)
    val pillShape = CircleShape
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(26.dp))
    ) {
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .hazeSourceIfAvailable(hazeState)
        ) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        colorScheme.primary,
                        colorScheme.tertiary,
                        colorScheme.secondary
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.18f),
                radius = size.minDimension * 0.45f,
                center = Offset(size.width * 0.15f, size.height * 0.2f)
            )
            drawCircle(
                color = colorScheme.surface.copy(alpha = 0.22f),
                radius = size.minDimension * 0.55f,
                center = Offset(size.width * 0.9f, size.height * 0.85f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .clip(pillShape)
                    .background(Color.White.copy(alpha = 0.10f), pillShape)
                    .hazeEffectIfAvailable(hazeState, pillShape)
                    .border(1.dp, Color.White.copy(alpha = 0.26f), pillShape)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.28f))
                )
                Box(
                    modifier = Modifier
                        .width(54.dp)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.55f))
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(Color.White.copy(alpha = 0.08f), cardShape)
                    .hazeEffectIfAvailable(hazeState, cardShape)
                    .border(1.dp, Color.White.copy(alpha = 0.24f), cardShape)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.26f))
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.6f))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.8f)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.3f))
                    )
                }
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(22.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f))
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(3) { index ->
                    Box(
                        modifier = Modifier
                            .width(if (index == 0) 62.dp else 52.dp)
                            .height(24.dp)
                            .clip(CircleShape)
                            .background(
                                Color.White.copy(alpha = if (index == 0) 0.24f else 0.12f)
                            )
                            .border(
                                1.dp,
                                Color.White.copy(alpha = if (index == 0) 0.35f else 0.18f),
                                CircleShape
                            )
                    )
                }
            }
        }
    }
}

@Composable
fun SliderSettingsItem(
    icon: Int,
    title: Int,
    subtitle: Int? = null,
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    val normalizedValue = value.coerceIn(0f, 1f)
    Column(
        modifier = Modifier.padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                painter = painterResource(id = icon),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(title),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                if (subtitle != null) {
                    Text(
                        text = stringResource(subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            }
            Text(
                text = "${(normalizedValue * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val sliderState = rememberSyncedSliderState(normalizedValue)
        Slider(
            modifier = Modifier.padding(start = 38.dp),
            state = sliderState,
            onValueChange = {
                sliderState.value = it
                onValueChange(it)
            },
            onValueChangeFinished = onValueChangeFinished
        )
    }
}

private data class HomeTabSetting(
    val key: String,
    val titleRes: Int,
    val iconRes: Int,
)

private val homeTabSettings: Map<String, HomeTabSetting> = listOf(
    HomeTabSetting(
        key = AppSetsModuleSettings.NAV_TAB_CONVERSATION,
        titleRes = xcj.app.appsets.R.string.conversation,
        iconRes = xcj.app.compose_share.R.drawable.ic_bubble_chart_24,
    ),
    HomeTabSetting(
        key = AppSetsModuleSettings.NAV_TAB_OUTSIDE,
        titleRes = xcj.app.appsets.R.string.out_side,
        iconRes = xcj.app.compose_share.R.drawable.ic_explore_24,
    ),
    HomeTabSetting(
        key = AppSetsModuleSettings.NAV_TAB_APP_CENTER,
        titleRes = xcj.app.appsets.R.string.application,
        iconRes = xcj.app.compose_share.R.drawable.ic_outline_shopping_bag_24,
    ),
    HomeTabSetting(
        key = AppSetsModuleSettings.NAV_TAB_MUSIC,
        titleRes = xcj.app.appsets.R.string.music,
        iconRes = xcj.app.compose_share.R.drawable.ic_audiotrack_24,
    ),
).associateBy { it.key }

@Composable
fun HomePageTabsSettingsComponent() {
    val appSetsModuleSettings = remember { AppSetsModuleSettings.get() }
    val navigationUseCase = LocalUseCaseOfNavigation.current
    // Use the application scope so a quick back gesture cannot cancel the
    // DataStore write and leave the old order/visibility behind.
    val persistenceScope = LocalPurpleCoroutineScope.current
    val features = appSetsModuleSettings.appFeatures.homePageFeatures

    var order by remember { mutableStateOf(appSetsModuleSettings.navTabOrder) }
    var enabledTabKeys by remember {
        mutableStateOf(
            buildSet {
                if (features.isEnableConversation) {
                    add(AppSetsModuleSettings.NAV_TAB_CONVERSATION)
                }
                if (features.isEnableOutSide) {
                    add(AppSetsModuleSettings.NAV_TAB_OUTSIDE)
                }
                if (features.isEnableAppCentral) {
                    add(AppSetsModuleSettings.NAV_TAB_APP_CENTER)
                }
                if (features.isEnableMusicLibrary) {
                    add(AppSetsModuleSettings.NAV_TAB_MUSIC)
                }
            }
        )
    }

    fun persistOrder(newOrder: List<String>) {
        order = newOrder
        persistenceScope.launch {
            appSetsModuleSettings.onNavTabOrderChanged(newOrder)
        }
    }

    fun persistVisibility(tabKey: String, enabled: Boolean) {
        enabledTabKeys = if (enabled) {
            enabledTabKeys + tabKey
        } else {
            enabledTabKeys - tabKey
        }
        persistenceScope.launch {
            when (tabKey) {
                AppSetsModuleSettings.NAV_TAB_CONVERSATION ->
                    appSetsModuleSettings.onIsEnableConversationChanged(enabled)

                AppSetsModuleSettings.NAV_TAB_OUTSIDE ->
                    appSetsModuleSettings.onIsEnableOutsideChanged(enabled)

                AppSetsModuleSettings.NAV_TAB_APP_CENTER ->
                    appSetsModuleSettings.onIsEnableAppCentralChanged(enabled)

                AppSetsModuleSettings.NAV_TAB_MUSIC ->
                    appSetsModuleSettings.onIsEnableMusicLibraryChanged(enabled)
            }
        }
    }

    // Rebuilding the navigation bar while this page is open can make the
    // settings destination disappear. Apply the new order and visibility when
    // leaving the page instead.
    DisposableEffect(Unit) {
        onDispose {
            navigationUseCase.initTabItems()
        }
    }

    val orderedTabs = order.mapNotNull(homeTabSettings::get)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp)
    ) {
        Text(
            text = stringResource(xcj.app.appsets.R.string.navigation_tab_order_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
        )
        val rowHeight = 64.dp
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight * orderedTabs.size),
            userScrollEnabled = false
        ) {
            itemsIndexed(
                items = orderedTabs,
                key = { _, tabSetting -> tabSetting.key }
            ) { index, tabSetting ->
                val enabled = tabSetting.key in enabledTabKeys
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(
                            placementSpec = spring(
                                dampingRatio = 0.75f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                        .padding(start = 24.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        painter = painterResource(tabSetting.iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                            alpha = if (enabled) 0.8f else 0.4f
                        )
                    )
                    Text(
                        text = stringResource(tabSetting.titleRes),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (enabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        enabled = index > 0,
                        onClick = {
                            val swapped = order.toMutableList()
                            val previous = swapped[index - 1]
                            swapped[index - 1] = swapped[index]
                            swapped[index] = previous
                            persistOrder(swapped)
                        }
                    ) {
                        Icon(
                            painter = painterResource(
                                xcj.app.compose_share.R.drawable.ic_keyboard_arrow_up_24
                            ),
                            contentDescription = stringResource(
                                xcj.app.appsets.R.string.move_up
                            )
                        )
                    }
                    IconButton(
                        enabled = index < orderedTabs.lastIndex,
                        onClick = {
                            val swapped = order.toMutableList()
                            val next = swapped[index + 1]
                            swapped[index + 1] = swapped[index]
                            swapped[index] = next
                            persistOrder(swapped)
                        }
                    ) {
                        Icon(
                            painter = painterResource(
                                xcj.app.compose_share.R.drawable.ic_keyboard_arrow_down_24
                            ),
                            contentDescription = stringResource(
                                xcj.app.appsets.R.string.move_down
                            )
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { persistVisibility(tabSetting.key, it) }
                    )
                }
            }
        }
    }
}

@Composable
fun SwitchSettingsItem(
    icon: Int,
    title: Int,
    subtitle: Int? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(id = title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = stringResource(id = subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
fun <C> SingleChoiceInRowComponent(
    icon: Int,
    choiceTitle: Int,
    choiceSubTitle: Int? = null,
    currentChoice: C,
    choices: List<Pair<C, Int>>,
    onChoiceClick: (C) -> Unit
) {
    Column(
        modifier = Modifier.padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                painter = painterResource(id = icon),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(choiceTitle),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                if (choiceSubTitle != null) {
                    Text(
                        text = stringResource(choiceSubTitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            choices.forEachIndexed { index, choice ->
                FilterChip(
                    selected = choice.first == currentChoice,
                    onClick = { onChoiceClick(choice.first) },
                    shape = CircleShape,
                    label = {
                        Text(
                            text = stringResource(id = choice.second),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.MiddleEllipsis
                        )
                    },
                    leadingIcon = if (choice.first == currentChoice) {
                        {
                            Icon(
                                painterResource(xcj.app.compose_share.R.drawable.ic_round_check_24),
                                null
                            )
                        }
                    } else null
                )
            }
        }
    }
}
