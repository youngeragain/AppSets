package xcj.app.bard.ui.compose.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import xcj.app.bard.ui.compose.theme.BardTheme
import xcj.app.bard.wlan.BluetoothController
import xcj.app.bard.wlan.BluetoothDeviceDomain
import xcj.app.bard.wlan.BluetoothMessage
import xcj.app.bard.wlan.BluetoothUiState
import xcj.app.bard.wlan.ConnectionState
import xcj.app.compose_share.components.LiquidGlassDialog
import java.io.File
import java.util.Locale

class BlueToothFinderActivity : ComponentActivity() {

    private lateinit var bluetoothController: BluetoothController

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        bluetoothController = BluetoothController(applicationContext)

        setContent {
            BardTheme {
                BlueToothFinderPage(bluetoothController = bluetoothController)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        bluetoothController.release()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlueToothFinderPage(bluetoothController: BluetoothController) {
    val context = LocalContext.current
    val uiState by bluetoothController.uiState.collectAsState()
    var isShowingFiles by remember { mutableStateOf(false) }
    var isViewingChat by remember { mutableStateOf(false) }

    // Auto switch to chat when connected
    LaunchedEffect(uiState.connectionState) {
        if (uiState.connectionState == ConnectionState.CONNECTED) {
            isViewingChat = true
        } else if (uiState.connectionState == ConnectionState.DISCONNECTED) {
            isViewingChat = false
        }
    }

    // Required permissions depending on Android version
    val permissionsToRequest = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }
    }

    var permissionsDenied by remember { mutableStateOf(false) }
    var deviceToConnectInDualMode by remember { mutableStateOf<BluetoothDeviceDomain?>(null) }

    LiquidGlassDialog(
        visible = deviceToConnectInDualMode != null,
        onDismissRequest = { deviceToConnectInDualMode = null },
        maxWidth = 480.dp
    ) {
        deviceToConnectInDualMode?.let { device ->
            Text(
                text = "选择连接方式",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "该设备支持多种蓝牙模式，请选择您希望使用的连接方式：",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(20.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        bluetoothController.connectToDevice(device)
                        deviceToConnectInDualMode = null
                    }
                ) {
                    Text("经典模式 (聊天/文件)")
                }
                androidx.compose.material3.TextButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        bluetoothController.connectToBleDevice(device)
                        deviceToConnectInDualMode = null
                    }
                ) {
                    Text("低功耗模式 (BLE)")
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            permissionsDenied = false
            bluetoothController.updateBondedDevices()
            bluetoothController.startDiscovery()
        } else {
            permissionsDenied = true
            Toast.makeText(context, "需要蓝牙和位置权限以显示设备", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(permissionsToRequest)
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        bluetoothController.updateBondedDevices()
    }

    val requestDiscoverableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        // Result handled by system
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            bluetoothController.sendFile(it)
        }
    }

    LaunchedEffect(isShowingFiles) {
        if (isShowingFiles) {
            bluetoothController.loadReceivedFiles()
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            bluetoothController.clearError()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            bluetoothController.stopDiscovery()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    if (isShowingFiles) {
                        Text(
                            "已接收的文件",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    } else if (isViewingChat && uiState.connectionState == ConnectionState.CONNECTED) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "与 ${uiState.connectedDevice?.name} 聊天",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            uiState.connectedVia?.let { type ->
                                Text(
                                    text = "连接方式: ${type.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                ),
                navigationIcon = {
                    if (isShowingFiles || (isViewingChat && uiState.connectionState == ConnectionState.CONNECTED)) {
                        IconButton(onClick = {
                            if (isShowingFiles) {
                                isShowingFiles = false
                            } else {
                                isViewingChat = false
                            }
                        }) {
                            Icon(
                                painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_arrow_back_24),
                                contentDescription = "Back"
                            )
                        }
                    }
                },
                actions = {
                    if (!isShowingFiles) {
                        IconButton(onClick = { isShowingFiles = true }) {
                            Icon(
                                painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_folder_24),
                                contentDescription = "Files"
                            )
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize()) {
            if (isShowingFiles) {
                ReceivedFilesScreen(
                    files = uiState.receivedFiles,
                    onDeleteFile = { bluetoothController.deleteReceivedFile(it) },
                    paddingValues = paddingValues
                )
            } else {
                Crossfade(
                    targetState = isViewingChat && uiState.connectionState == ConnectionState.CONNECTED,
                    label = "ScreenSwitch"
                ) { isConnected ->
                    if (isConnected) {
                        ChatScreen(
                            messages = uiState.messages,
                            onSendMessage = { bluetoothController.sendMessage(it) },
                            onSendFile = { filePickerLauncher.launch("*/*") },
                            paddingValues = paddingValues
                        )
                    } else {
                        DeviceDiscoveryScreen(
                            uiState = uiState,
                            permissionsDenied = permissionsDenied,
                            onGrantPermissions = { permissionLauncher.launch(permissionsToRequest) },
                            onEnableBluetooth = {
                                val intent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                                enableBluetoothLauncher.launch(intent)
                            },
                            onMakeDiscoverable = {
                                val intent =
                                    Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                                        putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
                                    }
                                requestDiscoverableLauncher.launch(intent)
                            },
                            onToggleListening = {
                                if (uiState.isClassicListening) {
                                    bluetoothController.stopClassicListening()
                                } else {
                                    bluetoothController.startClassicListening()
                                }
                            },
                            onToggleBleListening = {
                                if (uiState.isBleListening) {
                                    bluetoothController.stopBleListening()
                                } else {
                                    bluetoothController.startBleListening()
                                }
                            },
                            onDeviceClick = {
                                if (it.address == uiState.connectedDevice?.address && uiState.connectionState == ConnectionState.CONNECTED) {
                                    isViewingChat = true
                                } else {
                                    when (it.type) {
                                        xcj.app.bard.wlan.BluetoothDeviceType.BLE -> {
                                            bluetoothController.connectToBleDevice(it)
                                        }

                                        xcj.app.bard.wlan.BluetoothDeviceType.DUAL -> {
                                            deviceToConnectInDualMode = it
                                        }

                                        else -> {
                                            bluetoothController.connectToDevice(it)
                                        }
                                    }
                                }
                            },
                            onDisconnectClick = { bluetoothController.closeConnection() },
                            paddingValues = paddingValues,
                            onStartScan = { bluetoothController.startDiscovery() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReceivedFilesScreen(
    files: List<File>,
    onDeleteFile: (File) -> Unit,
    paddingValues: PaddingValues
) {
    val context = LocalContext.current
    var previewUri by remember { mutableStateOf<Uri?>(null) }

    if (previewUri != null) {
        ImagePreviewDialog(uri = previewUri!!, onDismiss = { previewUri = null })
    }

    if (files.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "还没有收到的文件",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = paddingValues.calculateTopPadding() + 16.dp,
                bottom = 16.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(files) { file ->
                val fileUri = Uri.fromFile(file)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    onClick = {
                        if (isImageFile(context, fileUri)) {
                            previewUri = fileUri
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_insert_drive_file_24),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = file.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = "${file.length() / 1024} KB",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteFile(file) }) {
                            Icon(
                                painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_delete_24),
                                contentDescription = "Delete",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DeviceDiscoveryScreen(
    uiState: BluetoothUiState,
    permissionsDenied: Boolean,
    onGrantPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onToggleListening: () -> Unit,
    onToggleBleListening: () -> Unit,
    onDeviceClick: (BluetoothDeviceDomain) -> Unit,
    onDisconnectClick: () -> Unit,
    paddingValues: PaddingValues,
    onStartScan: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = paddingValues.calculateTopPadding())
            .padding(horizontal = 16.dp)
    ) {
        if (permissionsDenied) {
            PermissionDeniedCard(onGrantClick = onGrantPermissions)
        } else if (!uiState.isEnabled) {
            BluetoothDisabledCard(onEnableClick = onEnableBluetooth)
        } else {
            ConnectionStatusHeader(
                connectionState = uiState.connectionState,
                connectedDevice = uiState.connectedDevice,
                connectedVia = uiState.connectedVia,
                onDisconnectClick = onDisconnectClick
            )

            Spacer(modifier = Modifier.height(8.dp))

            MyDeviceCard(
                localName = uiState.localName,
                isClassicListening = uiState.isClassicListening,
                isBleListening = uiState.isBleListening,
                isDiscoverable = uiState.isDiscoverable,
                onMakeDiscoverable = onMakeDiscoverable,
                onToggleClassicListening = onToggleListening,
                onToggleBleListening = onToggleBleListening
            )

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (uiState.bondedDevices.isNotEmpty()) {
                    items(uiState.bondedDevices) { device ->
                        BluetoothDeviceItem(
                            device = device,
                            isConnecting = uiState.connectionState == ConnectionState.CONNECTING &&
                                    uiState.connectedDevice?.address == device.address,
                            isConnected = uiState.connectionState == ConnectionState.CONNECTED &&
                                    uiState.connectedDevice?.address == device.address,
                            onClick = { onDeviceClick(device) }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "发现附近的设备",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (uiState.isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            IconButton(onClick = onStartScan) {
                                Icon(
                                    painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_round_search_24),
                                    contentDescription = "Scan",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                if (uiState.discoveredDevices.isEmpty() && !uiState.isScanning) {
                    item {
                        Text(
                            text = "未发现附近的设备，点击上方搜索按钮开始扫描",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                } else {
                    items(uiState.discoveredDevices) { device ->
                        BluetoothDeviceItem(
                            device = device,
                            isConnecting = uiState.connectionState == ConnectionState.CONNECTING &&
                                    uiState.connectedDevice?.address == device.address,
                            isConnected = uiState.connectionState == ConnectionState.CONNECTED &&
                                    uiState.connectedDevice?.address == device.address,
                            onClick = { onDeviceClick(device) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChatScreen(
    messages: List<BluetoothMessage>,
    onSendMessage: (String) -> Unit,
    onSendFile: () -> Unit,
    paddingValues: PaddingValues
) {
    var textState by remember { mutableStateOf("") }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = paddingValues.calculateTopPadding() + 16.dp,
                bottom = 100.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(messages) { message ->
                MessageBubble(message)
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            tonalElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onSendFile,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_round_add_24),
                        contentDescription = "Attach File",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                androidx.compose.material3.TextField(
                    value = textState,
                    onValueChange = { textState = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("输入消息...") },
                    colors = androidx.compose.material3.TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    maxLines = 4
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (textState.isNotBlank()) {
                            onSendMessage(textState)
                            textState = ""
                        }
                    },
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .size(40.dp)
                ) {
                    Icon(
                        painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_send_24),
                        contentDescription = "Send",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MessageBubble(message: BluetoothMessage) {
    val context = LocalContext.current
    var showPreview by remember { mutableStateOf(false) }

    val alignment = if (message.isFromLocal) Alignment.CenterEnd else Alignment.CenterStart
    val containerColor = if (message.isFromLocal) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val shape = if (message.isFromLocal) {
        RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp)
    } else {
        RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp)
    }

    if (showPreview && message.fileUri != null) {
        ImagePreviewDialog(uri = message.fileUri, onDismiss = { showPreview = false })
    }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
        Surface(
            color = containerColor,
            shape = shape,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                if (!message.isFromLocal) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }

                if (message.isFile && isImageFile(context, message.fileUri)) {
                    AsyncImage(
                        model = message.fileUri,
                        contentDescription = "Image preview",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showPreview = true },
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium
                )

                if (message.isFile) {
                    Spacer(modifier = Modifier.height(8.dp))
                    if (message.progress < 1.0f) {
                        Column {
                            LinearProgressIndicator(
                                progress = { message.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${formatBytes(message.currentBytes)} / ${formatBytes(message.totalBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    } else {
                        Surface(
                            onClick = { /* Could open with Intent */ },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_insert_drive_file_24),
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "查看文件",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImagePreviewDialog(uri: Uri, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.9f))
                .clickable { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = uri,
                contentDescription = "Full image preview",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }
    }
}

private fun isImageFile(context: android.content.Context, uri: Uri?): Boolean {
    if (uri == null) return false
    val contentResolver = context.contentResolver
    val mimeType = contentResolver.getType(uri)
    if (mimeType?.startsWith("image/") == true) return true

    val extension = android.webkit.MimeTypeMap.getFileExtensionFromUrl(uri.toString())
    if (extension != null) {
        val type = android.webkit.MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(extension.lowercase())
        return type?.startsWith("image/") == true
    }

    val path = uri.path ?: return false
    val lastDot = path.lastIndexOf('.')
    if (lastDot != -1) {
        val ext = path.substring(lastDot + 1).lowercase()
        return listOf("jpg", "jpeg", "png", "gif", "webp", "bmp").contains(ext)
    }

    return false
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
    return String.format(
        Locale.getDefault(),
        "%.1f %s",
        bytes / Math.pow(1024.0, digitGroups.toDouble()),
        units[digitGroups]
    )
}

@Composable
fun MyDeviceCard(
    localName: String?,
    isClassicListening: Boolean,
    isBleListening: Boolean,
    isDiscoverable: Boolean,
    onMakeDiscoverable: () -> Unit,
    onToggleClassicListening: () -> Unit,
    onToggleBleListening: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "我的设备",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = localName ?: "正在获取名称...",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Discoverable Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isDiscoverable) Color(0xFF4CAF50) else MaterialTheme.colorScheme.outline)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isDiscoverable) "附近设备可见" else "附近设备不可见",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isDiscoverable) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                androidx.compose.material3.Switch(
                    checked = isDiscoverable,
                    onCheckedChange = { if (!isDiscoverable) onMakeDiscoverable() },
                    thumbContent = if (isDiscoverable) {
                        {
                            Icon(
                                painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_round_check_24),
                                contentDescription = null,
                                modifier = Modifier.size(MaterialTheme.typography.labelSmall.fontSize.value.dp)
                            )
                        }
                    } else null
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f))
            Spacer(modifier = Modifier.height(8.dp))

            // Classic Listening Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isClassicListening) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outline)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isClassicListening) "经典服务已开启" else "经典服务已关闭",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isClassicListening) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                androidx.compose.material3.Switch(
                    checked = isClassicListening,
                    onCheckedChange = { onToggleClassicListening() },
                    thumbContent = if (isClassicListening) {
                        {
                            Icon(
                                painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_round_check_24),
                                contentDescription = null,
                                modifier = Modifier.size(MaterialTheme.typography.labelSmall.fontSize.value.dp)
                            )
                        }
                    } else null
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // BLE Listening Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isBleListening) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outline)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBleListening) "低功耗服务已开启" else "低功耗服务已关闭",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isBleListening) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                androidx.compose.material3.Switch(
                    checked = isBleListening,
                    onCheckedChange = { onToggleBleListening() },
                    thumbContent = if (isBleListening) {
                        {
                            Icon(
                                painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_round_check_24),
                                contentDescription = null,
                                modifier = Modifier.size(MaterialTheme.typography.labelSmall.fontSize.value.dp)
                            )
                        }
                    } else null
                )
            }
        }
    }
}

@Composable
fun PermissionDeniedCard(onGrantClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.1f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                painter = painterResource(id = xcj.app.compose_share.R.drawable.ic_outline_privacy_tip_24),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "权限缺失",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "应用需要蓝牙和位置权限才能扫描并连接设备。请授予权限以继续使用功能。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onGrantClick) {
                Text("授予权限")
            }
        }
    }
}

@Composable
fun BluetoothDisabledCard(onEnableClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.error.copy(alpha = 0.3f)
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "蓝牙未开启",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "请开启蓝牙以搜索并连接附近的设备",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onEnableClick) {
                Text("开启蓝牙")
            }
        }
    }
}

@Composable
fun ConnectionStatusHeader(
    connectionState: ConnectionState,
    connectedDevice: BluetoothDeviceDomain?,
    connectedVia: xcj.app.bard.wlan.BluetoothDeviceType?,
    onDisconnectClick: () -> Unit
) {
    val statusText = when (connectionState) {
        ConnectionState.CONNECTING -> "正在连接到 ${connectedDevice?.name ?: connectedDevice?.address}..."
        ConnectionState.CONNECTED -> {
            val via = connectedVia?.let { " (通过 ${it.name})" } ?: ""
            "已连接至 ${connectedDevice?.name ?: connectedDevice?.address}$via"
        }

        ConnectionState.ERROR -> "连接出现错误"
        ConnectionState.DISCONNECTED -> return
    }

    val statusColor = when (connectionState) {
        ConnectionState.CONNECTED -> Color(0xFF4CAF50)
        ConnectionState.CONNECTING -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = statusColor.copy(alpha = 0.15f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (connectionState == ConnectionState.CONNECTED) {
                Text(
                    text = "断开",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onDisconnectClick() }
                )
            }
        }
    }
}

@Composable
fun BluetoothDeviceItem(
    device: BluetoothDeviceDomain,
    isConnecting: Boolean,
    isConnected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = !isConnecting) { onClick() },
        color = if (isConnected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = device.name ?: "未知设备",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (device.type != xcj.app.bard.wlan.BluetoothDeviceType.UNKNOWN) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = device.type.name,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = device.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }

            if (isConnecting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
            } else if (isConnected) {
                Text(
                    text = "已连接",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

