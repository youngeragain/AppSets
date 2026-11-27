@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

import android.content.ClipData
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import xcj.app.compose_share.components.BottomSheetContainer
import xcj.app.compose_share.components.CenteredDialogContainer
import xcj.app.compose_share.components.DesignHDivider
import xcj.app.compose_share.components.DesignTextField
import xcj.app.compose_share.components.LocalVisibilityComposeStateProvider
import xcj.app.compose_share.modifier.combinedClickableSingle
import xcj.app.share.base.DataContent
import xcj.app.share.base.ShareDevice
import xcj.app.share.http.HttpShareMethod
import xcj.app.share.http.common.ServerBootStateInfo
import xcj.app.share.ui.compose.AppSetsShareActivity
import xcj.app.share.ui.compose.AppSetsShareViewModel
import xcj.app.starter.util.QrCodeUtil

data class BoxFocusInfo(
    val receiveBoxFocus: Boolean = false,
    val devicesBoxFocus: Boolean = false,
    val sendBoxFocus: Boolean = false
) {
    fun isAllNotFocus(): Boolean {
        return !receiveBoxFocus && !devicesBoxFocus && !sendBoxFocus
    }
}

@Composable
fun AppSetsShareMainContent(
    onBackClick: () -> Unit,
    onDiscoveryClick: () -> Unit,
    onCloseEstablishCLick: () -> Unit,
    onShareDeviceClick: (ShareDevice, Int) -> Unit,
    onAddFileContentClick: () -> Unit,
    onAddTextContentClick: (String) -> Unit,
    onContentViewClick: (DataContent) -> Unit,
    onScanClick: () -> Unit
) {
    val viewModel = viewModel<AppSetsShareViewModel>()
    CompositionLocalProvider(
        LocalVisibilityComposeStateProvider provides viewModel
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AppSetsShareContainer(
                receivedSpaceContent = {
                    ReceivedSpace(
                        onContentViewClick = onContentViewClick
                    )
                },

                sendSpaceContent = {
                    SendSpaceWithDevices(
                        onBackClick = onBackClick,
                        onAddFileContentClick = onAddFileContentClick,
                        onAddTextContentClick = onAddTextContentClick,
                        onDiscoveryClick = onDiscoveryClick,
                        onCloseEstablishCLick = onCloseEstablishCLick,
                        onShareDeviceClick = onShareDeviceClick,
                        onScanClick = onScanClick
                    )
                }
            )
            BottomSheetContainer()
        }
    }

}

@Composable
fun AppSetsShareContainer(
    modifier: Modifier = Modifier,
    receivedSpaceContent: @Composable () -> Unit,
    sendSpaceContent: @Composable () -> Unit
) {
    val viewModel = viewModel<AppSetsShareViewModel>()
    val receivedContentList = viewModel.receivedContentList
    val receiveDataProgress by viewModel.receiveDataProgressState
    var selectedTab by rememberSaveable {
        mutableIntStateOf(0)
    }
    val saveableStateHolder = rememberSaveableStateHolder()

    fun selectTab(index: Int) {
        viewModel.updateBoxFocusInfo(boxFocusFor(index))
        selectedTab = index
    }

    LaunchedEffect(selectedTab) {
        viewModel.updateBoxFocusInfo(boxFocusFor(selectedTab))
    }

    LaunchedEffect(receiveDataProgress != null) {
        if (receiveDataProgress != null && selectedTab != SHARE_TAB_SETTINGS) {
            selectTab(0)
        }
    }

    LaunchedEffect(receivedContentList.size) {
        if (receivedContentList.isNotEmpty() && selectedTab != SHARE_TAB_SETTINGS) {
            selectTab(0)
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .displayCutoutPadding()
                .navigationBarsPadding()
        ) {
            ShareTopTabBar(
                selectedIndex = selectedTab,
                onSelect = { selectTab(it) },
                modifier = Modifier.fillMaxWidth()
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(24.dp),
                    color = if (isSystemInDarkTheme()) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 1.dp
                ) {
                    AnimatedContent(
                        targetState = selectedTab,
                        modifier = Modifier.fillMaxSize(),
                        label = "sharePage"
                    ) { tab ->
                        saveableStateHolder.SaveableStateProvider(tab) {
                            when (tab) {
                                SHARE_TAB_RECEIVE -> receivedSpaceContent()
                                SHARE_TAB_SEND -> sendSpaceContent()
                                else -> SettingsSpace()
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val SHARE_TAB_RECEIVE = 0
private const val SHARE_TAB_SEND = 1
private const val SHARE_TAB_SETTINGS = 2

private data class SharePageTab(
    val title: String,
    val icon: Int
)

private fun boxFocusFor(index: Int): BoxFocusInfo {
    return when (index) {
        SHARE_TAB_RECEIVE -> BoxFocusInfo(receiveBoxFocus = true)
        SHARE_TAB_SEND -> BoxFocusInfo(devicesBoxFocus = true, sendBoxFocus = true)
        else -> BoxFocusInfo()
    }
}

@Composable
private fun ShareTopTabBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf(
        SharePageTab(
            stringResource(xcj.app.share.R.string.receive_space),
            xcj.app.compose_share.R.drawable.ic_call_received_24
        ),
        SharePageTab(
            stringResource(xcj.app.share.R.string.send_space),
            xcj.app.compose_share.R.drawable.ic_send_24
        ),
        SharePageTab(
            stringResource(xcj.app.share.R.string.share_settings_tab),
            xcj.app.compose_share.R.drawable.ic_settings_24
        )
    )
    Surface(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(percent = 50),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == selectedIndex
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(percent = 50))
                        .clickable { onSelect(index) },
                    shape = RoundedCornerShape(percent = 50),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.Transparent
                    },
                    contentColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(tab.icon),
                            contentDescription = tab.title,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tab.title,
                            fontSize = 12.sp,
                            fontWeight = if (selected) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SendSpaceWithDevices(
    onBackClick: () -> Unit,
    onAddFileContentClick: () -> Unit,
    onAddTextContentClick: (String) -> Unit,
    onDiscoveryClick: () -> Unit,
    onCloseEstablishCLick: () -> Unit,
    onShareDeviceClick: (ShareDevice, Int) -> Unit,
    onScanClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.45f)
        ) {
            DevicesSpace(
                onDiscoveryClick = onDiscoveryClick,
                onCloseEstablishCLick = onCloseEstablishCLick,
                onShareDeviceClick = onShareDeviceClick,
                onScanClick = onScanClick
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 12.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.55f)
        ) {
            SendSpace(
                onBackClick = onBackClick,
                onAddFileContentClick = onAddFileContentClick,
                onAddTextContentClick = onAddTextContentClick
            )
        }
    }
}

@Composable
fun DevicesSpace(
    onDiscoveryClick: () -> Unit,
    onCloseEstablishCLick: () -> Unit,
    onShareDeviceClick: (ShareDevice, Int) -> Unit,
    onScanClick: () -> Unit
) {
    val hapticFeedback = LocalHapticFeedback.current
    val context = LocalContext.current
    val appSetsShareActivity = context as AppSetsShareActivity
    val viewModel = viewModel<AppSetsShareViewModel>()
    val isDiscovering by viewModel.isDiscoveringState
    val shareDeviceList by viewModel.shareDeviceListState
    val sendProgress by viewModel.sendDataProgressState
    val boxFocusInfo by viewModel.boxFocusInfo
    val shareMethodType by viewModel.shareMethodTypeState
    val shareDevice by viewModel.mShareDeviceState

    val coroutineScope = rememberCoroutineScope()

    var isShowDeviceContentList by remember {
        mutableStateOf(false)
    }
    var whichIsShowDeviceContentList: ShareDevice? by remember {
        mutableStateOf(null)
    }

    var shouldShowTips by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(isDiscovering, shareDeviceList) {
        coroutineScope.launch {
            delay(5000)
            shouldShowTips = shareDeviceList.isEmpty()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        AnimatedVisibility(
            visible = boxFocusInfo.devicesBoxFocus,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(68.dp),
                modifier = Modifier
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 12.dp,
                    bottom = 12.dp
                )
            ) {
                items(
                    items = shareDeviceList,
                    key = { item ->
                        item.deviceAddress.ip4 ?: item.deviceAddress.ip6 ?: item.toString()
                    }
                ) { shareDevice ->
                    Box(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.large)
                            .combinedClickableSingle(
                                onClick = {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onShareDeviceClick(
                                        shareDevice,
                                        ShareDevice.CLICK_TYPE_NORMAL
                                    )
                                },
                                onLongClick = {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onShareDeviceClick(
                                        shareDevice,
                                        ShareDevice.CLICK_TYPE_LONG
                                    )
                                    if (shareMethodType == HttpShareMethod::class.java) {
                                        isShowDeviceContentList = true
                                        whichIsShowDeviceContentList = shareDevice
                                    }
                                },
                                onDoubleClick = {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onShareDeviceClick(
                                        shareDevice,
                                        ShareDevice.CLICK_TYPE_DOUBLE
                                    )
                                }
                            )
                            .animateItem(
                                fadeInSpec = tween()
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        ShareDeviceNormalComponent(
                            modifier = Modifier,
                            shareDevice = shareDevice
                        )
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = boxFocusInfo.devicesBoxFocus && shareDeviceList.isEmpty(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(text = stringResource(xcj.app.share.R.string.no_devices))
            }
        }
        AnimatedVisibility(
            visible = !boxFocusInfo.devicesBoxFocus,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                val rotate = if (isDiscovering) {
                    720f
                } else {
                    0f
                }
                val rotateSate by animateFloatAsState(
                    targetValue = rotate,
                    animationSpec = tween(3000)
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onDiscoveryClick)
                            .padding(12.dp)
                            .animateContentSize(alignment = Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                modifier = Modifier.rotate(rotateSate),
                                painter = painterResource(xcj.app.compose_share.R.drawable.ic_round_refresh_24),
                                contentDescription = null
                            )
                            val tipsText = if (shareDeviceList.isEmpty()) {
                                stringResource(xcj.app.share.R.string.devices)
                            } else {
                                "${stringResource(xcj.app.share.R.string.devices)}(${shareDeviceList.size})"
                            }
                            Text(text = tipsText)
                        }
                    }
                    Text(
                        text = shareDevice.deviceName.name,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (shareMethodType == HttpShareMethod::class.java) {
                        val httpShareMethod =
                            appSetsShareActivity.getShareMethod() as? HttpShareMethod
                        if (httpShareMethod != null) {
                            val serverBootStateInfo =
                                httpShareMethod.serverBootStateInfoState.value
                            if (serverBootStateInfo is ServerBootStateInfo.Booted) {
                                Text(
                                    text = serverBootStateInfo.availableIPSuffixesForDevice,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = boxFocusInfo.isAllNotFocus() && shareDeviceList.isEmpty() && shouldShowTips,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    text = stringResource(xcj.app.share.R.string.share_device_connect_tips),
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(horizontal = 12.dp)
                .animateContentSize(animationSpec = tween()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (shareMethodType == HttpShareMethod::class.java) {
                Icon(
                    modifier = Modifier
                        .clickable(
                            onClick = onScanClick
                        )
                        .padding(12.dp),
                    painter = painterResource(xcj.app.compose_share.R.drawable.ic_outline_qr_code_scanner_24),
                    contentDescription = null
                )
            }
        }
        DeviceContentListSheet(
            isShow = isShowDeviceContentList,
            shareDevice = whichIsShowDeviceContentList,
            onDismissRequest = {
                isShowDeviceContentList = false
                whichIsShowDeviceContentList = null
            }
        )
    }
}

@Composable
fun DeviceContentListSheet(
    isShow: Boolean,
    shareDevice: ShareDevice?,
    onDismissRequest: () -> Unit,
) {

    var lastShareDevice by remember { mutableStateOf<ShareDevice?>(shareDevice) }
    LaunchedEffect(shareDevice) {
        if (shareDevice != null) {
            lastShareDevice = shareDevice
        }
    }
    val displayDevice = shareDevice ?: lastShareDevice
    CenteredDialogContainer(
        visible = isShow && displayDevice != null,
        onDismissRequest = onDismissRequest,
        maxWidth = 560.dp
    ) {
        displayDevice?.let { device ->
            Box(modifier = Modifier.padding(16.dp)) {
                DeviceContentListComponent(
                    shareDevice = device,
                    isShowBackButton = false
                )
            }
        }
    }
}

@Composable
fun DeviceContentListComponent(
    shareDevice: ShareDevice,
    isShowBackButton: Boolean,
    onBackClick: (() -> Unit)? = null
) {
    val viewModel = viewModel<AppSetsShareViewModel>()
    val deviceContentListMap = viewModel.deviceContentListMap
    val contentInfoList = deviceContentListMap[shareDevice]
    Column(
        modifier = Modifier
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            .fillMaxWidth()
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (isShowBackButton) {
                Icon(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.extraLarge)
                        .clickable(
                            onClick = {
                                onBackClick?.invoke()
                            }
                        )
                        .align(Alignment.TopStart),
                    painter = painterResource(xcj.app.compose_share.R.drawable.ic_arrow_back_24),
                    contentDescription = null
                )
            }
            Column(
                modifier = Modifier.align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val titleText = if (contentInfoList?.infoList.isNullOrEmpty()) {
                    stringResource(xcj.app.share.R.string.share_content_list)
                } else {
                    "${stringResource(xcj.app.share.R.string.share_content_list)}(${(contentInfoList.infoList.size)})"
                }
                Text(
                    text = titleText,
                    fontWeight = FontWeight.Bold
                )
            }

        }
        Row {
            ShareDeviceSmallComponent(modifier = Modifier, shareDevice)
            Spacer(modifier = Modifier.weight(1f))
        }
        DesignHDivider()
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            if (contentInfoList == null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(xcj.app.share.R.string.getting_in),
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                if (contentInfoList.infoList.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(xcj.app.share.R.string.no_content),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
                items(
                    items = contentInfoList.infoList,
                    key = { item -> item.id }
                ) { contentInfo ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            text = contentInfo.name,
                            fontSize = 12.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        DesignHDivider()
                    }

                }
            }

        }
    }
}


@Composable
fun SettingsSpace() {
    val context = LocalContext.current
    val appSetsShareActivity = context as AppSetsShareActivity
    val viewModel = viewModel<AppSetsShareViewModel>()
    val mShareDevice by viewModel.mShareDeviceState
    val shareMethod by rememberUpdatedState(
        appSetsShareActivity.getShareMethod()
    )
    var isShowQrCode by rememberSaveable {
        mutableStateOf(false)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 12.dp, bottom = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Text(
                text = stringResource(xcj.app.share.R.string.share_settings),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                modifier = Modifier.padding(top = 4.dp),
                text = stringResource(xcj.app.share.R.string.share_settings_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        ShareSettingsGroup(
            title = stringResource(xcj.app.share.R.string.share_device_storage)
        ) {
            ShareSettingsValueRow(
                icon = xcj.app.compose_share.R.drawable.ic_smartphone_24,
                title = stringResource(xcj.app.share.R.string.nike_name),
                value = mShareDevice.deviceName.name
            )
            ShareSettingsValueRow(
                icon = xcj.app.compose_share.R.drawable.ic_folder_24,
                title = stringResource(xcj.app.share.R.string.content_save_path),
                value = shareMethod.shareContentLocationState.value
            )
        }

        ShareSettingsDivider()

        ShareSettingsGroup(
            title = stringResource(xcj.app.share.R.string.share_method)
        ) {
            ShareSettingsValueRow(
                icon = xcj.app.compose_share.R.drawable.ic_outline_share_24,
                title = stringResource(xcj.app.share.R.string.share_protocol),
                value = HttpShareMethod.NAME
            )
            ShareSettingsTextRow(
                text = stringResource(xcj.app.share.R.string.share_http_tips)
            )
        }

        val httpShareMethod = shareMethod as? HttpShareMethod
        if (httpShareMethod != null) {
            val serverBootStateInfo = httpShareMethod.serverBootStateInfoState.value
            ShareSettingsDivider()

            ShareSettingsGroup(
                title = stringResource(xcj.app.share.R.string.share_transfer_settings)
            ) {
                ShareSettingsSwitchRow(
                    icon = xcj.app.compose_share.R.drawable.ic_token_24px,
                    title = stringResource(xcj.app.share.R.string.need_a_pin),
                    checked = httpShareMethod.isNeedPinState.value,
                    onCheckedChange = {
                        httpShareMethod.updateIsNeedPinState(it)
                    }
                )
                ShareSettingsSwitchRow(
                    icon = xcj.app.compose_share.R.drawable.ic_round_check_24,
                    title = stringResource(xcj.app.share.R.string.auto_accept),
                    checked = httpShareMethod.isAutoAcceptState.value,
                    onCheckedChange = {
                        httpShareMethod.updateIsAutoAcceptState(it)
                    }
                )
                ShareSettingsSwitchRow(
                    icon = xcj.app.compose_share.R.drawable.ic_cloud_24,
                    title = stringResource(xcj.app.share.R.string.prefer_download_self),
                    checked = httpShareMethod.isPreferDownloadSelfState.value,
                    onCheckedChange = {
                        httpShareMethod.updateIsPreferDownloadSelfState(it)
                    }
                )
            }

            ShareSettingsDivider()

            ShareSettingsGroup(
                title = stringResource(xcj.app.share.R.string.share_connection_status)
            ) {
                ShareSettingsSwitchRow(
                    icon = xcj.app.compose_share.R.drawable.ic_language_24,
                    title = stringResource(xcj.app.share.R.string.server_status),
                    subtitle = when (serverBootStateInfo) {
                        is ServerBootStateInfo.NotBooted ->
                            stringResource(xcj.app.share.R.string.server_is_not_boot)

                        is ServerBootStateInfo.Booted ->
                            stringResource(xcj.app.share.R.string.server_booted)

                        is ServerBootStateInfo.BootFailed ->
                            stringResource(
                                xcj.app.share.R.string.sever_boot_failed,
                                serverBootStateInfo.reason ?: ""
                            )
                    },
                    checked = serverBootStateInfo is ServerBootStateInfo.Booted,
                    onCheckedChange = {
                        httpShareMethod.toggleServer()
                    }
                )
                when (serverBootStateInfo) {
                    is ServerBootStateInfo.Booted -> {
                        ShareSettingsValueRow(
                            icon = xcj.app.compose_share.R.drawable.ic_outline_language_24,
                            title = stringResource(xcj.app.share.R.string.share_server_address),
                            value = serverBootStateInfo.availableAddressInfo.joinToString(
                                "\n"
                            ) { "${it}:${serverBootStateInfo.port}" }
                        )
                        ShareSettingsValueRow(
                            icon = xcj.app.compose_share.R.drawable.ic_language_24,
                            title = stringResource(
                                xcj.app.share.R.string.share_web_interfaces
                            ),
                            value = serverBootStateInfo.availableDeviceIp.joinToString(
                                "\n"
                            ) {
                                "http://${it.ip}:${serverBootStateInfo.port}/ui/index"
                            },
                            onClick = { appSetsShareActivity.openWebInterfaceList() }
                        )
                        ShareSettingsValueRow(
                            icon = xcj.app.compose_share.R.drawable.ic_outline_qr_code_24,
                            title = stringResource(
                                xcj.app.share.R.string.share_web_qr_title
                            ),
                            value = stringResource(
                                xcj.app.share.R.string.share_web_qr_hint
                            ),
                            onClick = {
                                isShowQrCode = !isShowQrCode
                            }
                        )
                        AnimatedVisibility(
                            visible = isShowQrCode,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            ShareQrCodeCard(
                                modifier = Modifier.padding(
                                    horizontal = 24.dp,
                                    vertical = 8.dp
                                )
                            )
                        }
                    }

                    is ServerBootStateInfo.BootFailed -> {
                        ShareSettingsTextRow(
                            text = stringResource(
                                xcj.app.share.R.string.sever_boot_failed,
                                serverBootStateInfo.reason ?: ""
                            ),
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    is ServerBootStateInfo.NotBooted -> Unit
                }
            }
        }
    }
}

@Composable
private fun ShareQrCodeCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val appSetsShareActivity = context as AppSetsShareActivity
    var webUiUrl by remember {
        mutableStateOf("")
    }
    var webQrCode by remember {
        mutableStateOf<Bitmap?>(null)
    }
    var pairingQrCode by remember {
        mutableStateOf<Bitmap?>(null)
    }
    val shareMethod = appSetsShareActivity.getShareMethod() as? HttpShareMethod
    val serverBootStateInfo = shareMethod?.serverBootStateInfoState?.value

    LaunchedEffect(serverBootStateInfo) {
        webUiUrl = ""
        webQrCode = null
        pairingQrCode = null
        if (serverBootStateInfo !is ServerBootStateInfo.Booted) {
            return@LaunchedEffect
        }
        val ip = serverBootStateInfo.availableDeviceIp.firstOrNull()?.ip
        if (ip.isNullOrEmpty()) {
            return@LaunchedEffect
        }
        webUiUrl = "http://$ip:${serverBootStateInfo.port}/ui/index"
        webQrCode = QrCodeUtil.encodeAsBitmap(webUiUrl)
        val pairingContent = serverBootStateInfo.availableDeviceIp.joinToString(
            separator = ":",
            prefix = "asqr:appsets_share:"
        ) { it.ip }
        pairingQrCode = QrCodeUtil.encodeAsBitmap(pairingContent)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(xcj.app.share.R.string.share_web_qr_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(xcj.app.share.R.string.share_web_qr_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (webQrCode != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .padding(10.dp)
                ) {
                    AsyncImage(
                        model = webQrCode,
                        modifier = Modifier.size(190.dp),
                        contentDescription = "Web UI QR code"
                    )
                }
            } else {
                Box(
                    modifier = Modifier.height(190.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(xcj.app.share.R.string.getting_in),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = webUiUrl,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 2.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
            Text(
                text = stringResource(xcj.app.share.R.string.share_qr_pairing_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (pairingQrCode != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .padding(8.dp)
                ) {
                    AsyncImage(
                        model = pairingQrCode,
                        modifier = Modifier.size(100.dp),
                        contentDescription = "AppSets device QR code"
                    )
                }
            }
        }
    }
}

@Composable
private fun ShareSettingsGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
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
private fun ShareSettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

@Composable
private fun ShareSettingsValueRow(
    icon: Int,
    title: String,
    value: String,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 24.dp, vertical = 12.dp),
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
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onClick != null) {
            Icon(
                painter = painterResource(
                    xcj.app.compose_share.R.drawable.ic_round_chevron_right_24
                ),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
private fun ShareSettingsSwitchRow(
    icon: Int,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 24.dp, vertical = 10.dp),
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
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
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
private fun ShareSettingsTextRow(
    text: String,
    color: Color? = null,
) {
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 4.dp),
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = color ?: MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    )
}

@Composable
fun AppSetsShareActionsSpace(
    onBackClick: () -> Unit,
    onAddFileContentClick: () -> Unit,
    onAddTextContentClick: (String) -> Unit
) {
    val hapticFeedback = LocalHapticFeedback.current
    val context = LocalContext.current
    val appSetsShareActivity = context as AppSetsShareActivity
    val viewModel = viewModel<AppSetsShareViewModel>()
    val pendingSendContentList = viewModel.pendingSendContentList

    var inputContentText by rememberSaveable {
        mutableStateOf("")
    }

    var isShowInputContentSheet by rememberSaveable {
        mutableStateOf(false)
    }
    Row(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .animateContentSize(animationSpec = tween()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            modifier = Modifier
                .clickable(onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onAddFileContentClick()
                })
                .padding(12.dp),
            painter = painterResource(xcj.app.compose_share.R.drawable.ic_insert_drive_file_24),
            contentDescription = null
        )
        Icon(
            modifier = Modifier
                .clickable(onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    inputContentText = ""
                    isShowInputContentSheet = true
                })
                .padding(12.dp),
            painter = painterResource(xcj.app.compose_share.R.drawable.ic_notes_24),
            contentDescription = null
        )
        if (pendingSendContentList.isNotEmpty()) {
            Icon(
                modifier = Modifier
                    .clickable(onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        appSetsShareActivity.sendAll()
                    })
                    .padding(12.dp),
                painter = painterResource(xcj.app.compose_share.R.drawable.ic_ios_share_24),
                contentDescription = null
            )
            Icon(
                modifier = Modifier
                    .clickable(onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.removeAllPendingSendContent()
                    })
                    .padding(12.dp),
                painter = painterResource(xcj.app.compose_share.R.drawable.ic_delete_forever_24),
                contentDescription = null
            )
        }
    }

    CenteredDialogContainer(
        visible = isShowInputContentSheet,
        onDismissRequest = {
            isShowInputContentSheet = false
        },
        maxWidth = 560.dp
    ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row {
                    Spacer(modifier = Modifier.weight(1f))
                    FilledTonalButton(onClick = {
                        isShowInputContentSheet = false
                        onAddTextContentClick(inputContentText)
                    }) {
                        Text(text = stringResource(xcj.app.starter.R.string.ok))
                    }
                }
                DesignTextField(
                    value = inputContentText,
                    onValueChange = {
                        inputContentText = it
                    },
                    placeholder = {
                        Text(
                            text = stringResource(xcj.app.share.R.string.appsets_share_send_tips),
                            fontSize = 12.sp
                        )
                    },
                    modifier = Modifier
                        .height(350.dp)
                        .fillMaxWidth(),
                    colors = TextFieldDefaults.colors(
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent
                    )
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
}

@Composable
fun SendSpace(
    onBackClick: () -> Unit,
    onAddFileContentClick: () -> Unit,
    onAddTextContentClick: (String) -> Unit
) {
    val context = LocalContext.current
    val viewModel = viewModel<AppSetsShareViewModel>()
    val sendDataProgress by viewModel.sendDataProgressState
    val sendDataProgressMap = viewModel.sendDataProgressMap
    val boxFocusInfo by viewModel.boxFocusInfo
    val pendingSendContentList = viewModel.pendingSendContentList

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        AnimatedVisibility(
            visible = sendDataProgress != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (sendDataProgress != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .align(Alignment.BottomCenter),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val contentName =
                            sendDataProgress?.name
                        if (!contentName.isNullOrEmpty()) {
                            Text(text = contentName, fontSize = 6.sp)
                        }
                        LinearProgressIndicator(
                            progress = {
                                (sendDataProgress?.percentage ?: 0f) / 100f
                            }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = boxFocusInfo.sendBoxFocus,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(
                        top = 12.dp,
                        start = 12.dp,
                        end = 12.dp,
                        bottom = 48.dp
                    )
                ) {
                    itemsIndexed(items = pendingSendContentList) { index, dataContent ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when (dataContent) {
                                is DataContent.StringContent -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(text = "${index + 1}", fontSize = 10.sp)
                                        Icon(
                                            painter = painterResource(xcj.app.compose_share.R.drawable.ic_notes_24),
                                            contentDescription = "text"
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = dataContent.content,
                                                fontSize = 12.sp,
                                                modifier = Modifier,
                                                maxLines = 4,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            modifier = Modifier
                                                .clickable(onClick = {
                                                    viewModel.removePendingSendContent(dataContent)
                                                })
                                                .padding(12.dp),
                                            painter = painterResource(xcj.app.compose_share.R.drawable.ic_delete_forever_24),
                                            contentDescription = null
                                        )
                                    }
                                }

                                is DataContent.FileContent -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(text = "${index + 1}", fontSize = 10.sp)
                                        Icon(
                                            painter = painterResource(xcj.app.compose_share.R.drawable.ic_insert_drive_file_24),
                                            contentDescription = "file"
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = dataContent.name,
                                                fontSize = 12.sp,
                                            )
                                        }
                                        Icon(
                                            modifier = Modifier
                                                .clickable(onClick = {
                                                    viewModel.removePendingSendContent(dataContent)
                                                })
                                                .padding(12.dp),
                                            painter = painterResource(xcj.app.compose_share.R.drawable.ic_delete_forever_24),
                                            contentDescription = null
                                        )
                                    }
                                }

                                is DataContent.UriContent -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(text = "${index + 1}", fontSize = 10.sp)
                                        Icon(
                                            painter = painterResource(xcj.app.compose_share.R.drawable.ic_insert_drive_file_24),
                                            contentDescription = "file"
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = dataContent.androidUriFile?.displayName
                                                    ?: "",
                                                fontSize = 12.sp,
                                            )
                                        }
                                        Icon(
                                            modifier = Modifier
                                                .clickable(onClick = {
                                                    viewModel.removePendingSendContent(dataContent)
                                                })
                                                .padding(12.dp),
                                            painter = painterResource(xcj.app.compose_share.R.drawable.ic_delete_forever_24),
                                            contentDescription = null
                                        )
                                    }
                                }

                                else -> {}
                            }

                            val contentProgress = sendDataProgressMap[dataContent.id]
                            if (contentProgress != null) {
                                LinearProgressIndicator(
                                    progress = {
                                        (contentProgress.percentage / 100f)
                                            .coerceIn(0f, 1f)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                )
                            }

                            DesignHDivider()
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = pendingSendContentList.isEmpty() && boxFocusInfo.sendBoxFocus,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Text(
                    modifier = Modifier.align(Alignment.Center),
                    text = stringResource(xcj.app.share.R.string.content_here_can_send)
                )
            }
        }

        AnimatedVisibility(
            visible = !boxFocusInfo.sendBoxFocus,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(12.dp)
                        .animateContentSize(animationSpec = tween()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            painter = painterResource(xcj.app.compose_share.R.drawable.ic_call_made_24),
                            contentDescription = null
                        )
                        val tipsText = if (pendingSendContentList.isEmpty()) {
                            stringResource(xcj.app.share.R.string.send_space)
                        } else {
                            "${stringResource(xcj.app.share.R.string.send_space)}(${pendingSendContentList.size})"
                        }
                        Text(text = tipsText)
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd),
        ) {
            AppSetsShareActionsSpace(
                onBackClick = onBackClick,
                onAddFileContentClick = onAddFileContentClick,
                onAddTextContentClick = onAddTextContentClick
            )
        }
    }
}

@Composable
fun ReceivedSpace(
    onContentViewClick: (DataContent) -> Unit,
) {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val appSetsShareActivity = context as AppSetsShareActivity
    val viewModel = viewModel<AppSetsShareViewModel>()
    val receivedContentList = viewModel.receivedContentList
    val receiveDataProgress by viewModel.receiveDataProgressState
    val receiveDataProgressMap = viewModel.receiveDataProgressMap
    val boxFocusInfo by viewModel.boxFocusInfo

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        AnimatedVisibility(
            visible = receiveDataProgress != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                if (receiveDataProgress != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .align(Alignment.TopCenter),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        LinearProgressIndicator(
                            progress = {
                                (receiveDataProgress?.percentage ?: 0f) / 100f
                            }
                        )
                        val contentName =
                            receiveDataProgress?.name
                        if (!contentName.isNullOrEmpty()) {
                            Text(text = contentName, fontSize = 6.sp)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = boxFocusInfo.receiveBoxFocus,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(
                        top = 12.dp,
                        start = 12.dp,
                        end = 12.dp,
                        bottom = 48.dp
                    )
                ) {

                    itemsIndexed(items = receivedContentList) { index, dataContent ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val contentProgress = receiveDataProgressMap[dataContent.id]

                            when (dataContent) {
                                is DataContent.StringContent -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(text = "${index + 1}", fontSize = 10.sp)
                                        Icon(
                                            painter = painterResource(xcj.app.compose_share.R.drawable.ic_notes_24),
                                            contentDescription = "text"
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            val shareDevice =
                                                appSetsShareActivity.getShareMethod()
                                                    .findShareDeviceForClientInfo(dataContent.clientInfo)
                                            if (shareDevice != null) {
                                                ShareDeviceSmallComponent(
                                                    modifier = Modifier,
                                                    shareDevice = shareDevice
                                                )
                                            }
                                            Text(
                                                text = dataContent.content,
                                                fontSize = 12.sp,
                                                modifier = Modifier,
                                                maxLines = 4,
                                                overflow = TextOverflow.Ellipsis
                                            )

                                        }
                                        FilledTonalButton(
                                            onClick = {
                                                val newPlainText =
                                                    ClipData.newPlainText("", dataContent.content)
                                                val clipEntry = ClipEntry(newPlainText)
                                                coroutineScope.launch {
                                                    clipboard.setClipEntry(clipEntry)
                                                }
                                            }
                                        ) {
                                            Text(
                                                text = stringResource(xcj.app.share.R.string.copy),
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }

                                is DataContent.FileContent -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(text = "${index + 1}", fontSize = 10.sp)
                                        Icon(
                                            painter = painterResource(xcj.app.compose_share.R.drawable.ic_insert_drive_file_24),
                                            contentDescription = "file"
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            val shareDevice =
                                                appSetsShareActivity.getShareMethod()
                                                    .findShareDeviceForClientInfo(dataContent.clientInfo)
                                            if (shareDevice != null) {
                                                ShareDeviceSmallComponent(
                                                    modifier = Modifier,
                                                    shareDevice = shareDevice
                                                )
                                            }
                                            Text(
                                                text = dataContent.name,
                                                fontSize = 12.sp,
                                            )
                                        }
                                        if (contentProgress == null) {
                                            FilledTonalButton(
                                                onClick = {
                                                    onContentViewClick(dataContent)
                                                }
                                            ) {
                                                Text(
                                                    text = stringResource(xcj.app.share.R.string.view),
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                }

                                else -> {}
                            }

                            if (contentProgress != null) {
                                LinearProgressIndicator(
                                    progress = {
                                        (contentProgress.percentage / 100f)
                                            .coerceIn(0f, 1f)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                )
                            }

                            DesignHDivider()
                        }
                    }
                }
                if (receivedContentList.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                    ) {
                        Icon(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clickable(
                                    onClick = {
                                        viewModel.removeAllReceivedContent()
                                    }
                                )
                                .padding(12.dp),
                            painter = painterResource(xcj.app.compose_share.R.drawable.ic_delete_forever_24),
                            contentDescription = null
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = receivedContentList.isEmpty() && boxFocusInfo.receiveBoxFocus,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Text(
                    modifier = Modifier.align(Alignment.Center),
                    text = stringResource(xcj.app.share.R.string.show_content_here_when_received)
                )
            }
        }

        AnimatedVisibility(
            visible = !boxFocusInfo.receiveBoxFocus,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            painter = painterResource(xcj.app.compose_share.R.drawable.ic_call_received_24),
                            contentDescription = null
                        )
                        val tipsText = if (receivedContentList.isEmpty()) {
                            stringResource(xcj.app.share.R.string.receive_space)
                        } else {
                            "${stringResource(xcj.app.share.R.string.receive_space)}(${receivedContentList.size})"
                        }
                        Text(text = tipsText)
                    }
                }
            }
        }

    }
}

@Composable
fun ShareDeviceSmallComponent(modifier: Modifier, shareDevice: ShareDevice) {
    Row(
        modifier = modifier
            .animateContentSize(
                animationSpec = tween(),
                alignment = Alignment.TopCenter
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val deviceIconResource = getDeviceIconResource(shareDevice)
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(deviceIconResource),
            contentDescription = null
        )
        val nikeName = shareDevice.deviceName.nickName
        if (!nikeName.isNullOrEmpty()) {
            Text(
                text = nikeName,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false
            )
        }
        val rawNameText = shareDevice.deviceName.rawName
        Text(
            text = rawNameText,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
    }
}

@Composable
fun ShareDeviceMiddleComponent(modifier: Modifier, shareDevice: ShareDevice) {
    Row(
        modifier = modifier
            .animateContentSize(
                animationSpec = tween(),
                alignment = Alignment.TopCenter
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val deviceIconResource = getDeviceIconResource(shareDevice)
        Icon(
            modifier = Modifier.size(24.dp),
            painter = painterResource(deviceIconResource),
            contentDescription = null
        )
        val nikeName = shareDevice.deviceName.nickName
        if (!nikeName.isNullOrEmpty()) {
            Text(
                text = nikeName,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false
            )
        }
        val rawNameText = shareDevice.deviceName.rawName
        Text(
            text = rawNameText,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
    }
}

@Composable
fun ShareDeviceNormalComponent(modifier: Modifier, shareDevice: ShareDevice) {
    Column(
        modifier = modifier
            .padding(vertical = 6.dp)
            .animateContentSize(
                animationSpec = tween(),
                alignment = Alignment.TopCenter
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val deviceIconResource = getDeviceIconResource(shareDevice)
        DeviceIcon(
            modifier = Modifier,
            resource = deviceIconResource
        )
        val nikeName = shareDevice.deviceName.nickName
        if (!nikeName.isNullOrEmpty()) {
            Text(
                text = nikeName,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false
            )
        }
        val rawNameText = shareDevice.deviceName.rawName
        Text(
            text = rawNameText,
            fontSize = 8.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )

    }
}

@Composable
fun AppSetsSharePinSheetContent(
    shareDevice: ShareDevice,
    pin: Int,
    onConfirmClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "PIN: $pin", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        FilledTonalIconButton(onClick = onConfirmClick) {
            Icon(
                modifier = Modifier
                    .size(32.dp),
                painter = painterResource(xcj.app.compose_share.R.drawable.ic_round_check_24),
                contentDescription = null
            )
        }
        Row {
            ShareDeviceSmallComponent(modifier = Modifier, shareDevice)
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}


@Composable
fun AppSetsShareClientPreSendSheetContent(
    shareDevice: ShareDevice,
    isAutoAccept: Boolean,
    onAcceptClick: (Boolean) -> Unit,
    onAutoAcceptChanged: (Boolean) -> Unit,
    onContentListShowClick: () -> Unit,
) {
    var isShowDeviceContentList by remember {
        mutableStateOf(false)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        AnimatedContent(isShowDeviceContentList) { targetIsShowDeviceContentList ->
            if (!targetIsShowDeviceContentList) {
                ShareClientPreSendComponent(
                    shareDevice = shareDevice,
                    isAutoAccept = isAutoAccept,
                    onAcceptClick = onAcceptClick,
                    onAutoAcceptChanged = onAutoAcceptChanged,
                    onContentListShowClick = {
                        isShowDeviceContentList = true
                        onContentListShowClick()
                    }
                )
            } else {
                DeviceContentListComponent(
                    shareDevice = shareDevice,
                    isShowBackButton = true,
                    onBackClick = {
                        isShowDeviceContentList = false
                    }
                )
            }
        }
    }
}

@Composable
fun ShareClientPreSendComponent(
    shareDevice: ShareDevice,
    isAutoAccept: Boolean,
    onAcceptClick: (Boolean) -> Unit,
    onAutoAcceptChanged: (Boolean) -> Unit,
    onContentListShowClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(xcj.app.share.R.string.new_share_content_to_you),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Card(
            modifier = Modifier
                .clip(MaterialTheme.shapes.large)
                .clickable(
                    onClick = onContentListShowClick
                ),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 8.dp, horizontal = 12.dp),
            ) {
                Text(
                    text = stringResource(xcj.app.share.R.string.see_share_content_list),
                    fontSize = 12.sp
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalIconButton(onClick = {
                onAcceptClick(false)
            }) {
                Icon(
                    modifier = Modifier
                        .size(32.dp),
                    painter = painterResource(xcj.app.compose_share.R.drawable.ic_round_close_24),
                    contentDescription = null
                )
            }

            FilledTonalIconButton(onClick = {
                onAcceptClick(true)
            }) {
                Icon(
                    modifier = Modifier
                        .size(32.dp),
                    painter = painterResource(xcj.app.compose_share.R.drawable.ic_round_check_24),
                    contentDescription = null
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            ShareDeviceSmallComponent(modifier = Modifier, shareDevice)
            Spacer(modifier = Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(text = stringResource(xcj.app.share.R.string.auto_accept), fontSize = 10.sp)
                Switch(checked = isAutoAccept, onCheckedChange = onAutoAcceptChanged)
            }
        }
    }
}

@Composable
fun DeviceIcon(modifier: Modifier, resource: Int) {
    Box(
        modifier = modifier
            .size(42.dp)
            .background(
                MaterialTheme.colorScheme.secondaryContainer,
                CircleShape
            )
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(resource),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}

private fun getDeviceIconResource(shareDevice: ShareDevice): Int {
    val deviceIconResource = when (shareDevice.deviceType) {
        ShareDevice.DEVICE_TYPE_TABLET -> {
            xcj.app.compose_share.R.drawable.ic_tablet_24
        }

        ShareDevice.DEVICE_TYPE_COMPUTER -> {
            xcj.app.compose_share.R.drawable.ic_computer_24
        }

        ShareDevice.DEVICE_TYPE_TV -> {
            xcj.app.compose_share.R.drawable.ic_tv_gen_24
        }

        ShareDevice.DEVICE_TYPE_WEB_DEVICE -> {
            xcj.app.compose_share.R.drawable.ic_language_24
        }

        else -> xcj.app.compose_share.R.drawable.ic_smartphone_24
    }
    return deviceIconResource
}