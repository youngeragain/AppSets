package xcj.app.bard.ui.compose.ui

import android.Manifest
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil3.compose.AsyncImage
import xcj.app.bard.wlan.WlanP2pController
import xcj.app.bard.wlan.WlanP2pDeviceDomain
import xcj.app.bard.wlan.WlanP2pMessage
import xcj.app.bard.wlan.WlanP2pUiState
import xcj.app.bard.wlan.WlanP2pConnectionState
import xcj.app.bard.ui.compose.theme.BardTheme
import java.io.File
import java.util.Locale

class WlanP2pConnectActivity : ComponentActivity() {

    private lateinit var wlanP2pController: WlanP2pController

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        wlanP2pController = WlanP2pController(applicationContext)

        setContent {
            BardTheme {
                WlanP2pConnectPage(wlanP2pController = wlanP2pController)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        wlanP2pController.release()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WlanP2pConnectPage(wlanP2pController: WlanP2pController) {
    val context = LocalContext.current
    val uiState by wlanP2pController.uiState.collectAsState()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    LaunchedEffect(uiState.connectionState) {
        if (uiState.connectionState == WlanP2pConnectionState.CONNECTED) {
            if (currentRoute != "chat") {
                navController.navigate("chat") {
                    popUpTo("discovery")
                }
            }
        } else if (uiState.connectionState == WlanP2pConnectionState.DISCONNECTED) {
            if (currentRoute == "chat") {
                navController.popBackStack("discovery", inclusive = false)
            }
        }
    }

    val permissionsToRequest = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.NEARBY_WIFI_DEVICES,
                Manifest.permission.CAMERA
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.CAMERA
            )
        }
    }

    var permissionsDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            permissionsDenied = false
            wlanP2pController.startDiscovery()
        } else {
            permissionsDenied = true
            Toast.makeText(context, "需要位置和 WiFi 权限以发现设备", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(permissionsToRequest)
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            wlanP2pController.sendFile(it)
        }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK && result.data != null) {
            wlanP2pController.startStreaming(result.resultCode, result.data!!)
        }
    }

    LaunchedEffect(currentRoute) {
        if (currentRoute == "files") {
            wlanP2pController.loadReceivedFiles()
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            wlanP2pController.clearError()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    when (currentRoute) {
                        "files" -> Text("已接收的文件", fontWeight = FontWeight.Bold)
                        "chat" -> Text(
                            "与 ${uiState.connectedDevice?.deviceName} 聊天",
                            fontWeight = FontWeight.Bold
                        )

                        else -> Text("WiFi 直连", fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    if (currentRoute != "discovery") {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                painterResource(id = xcj.app.compose_share.R.drawable.ic_arrow_back_24),
                                contentDescription = "Back"
                            )
                        }
                    }
                },
                actions = {
                    if (currentRoute != "files") {
                        IconButton(onClick = { navController.navigate("files") }) {
                            Icon(
                                painterResource(id = xcj.app.compose_share.R.drawable.ic_folder_24),
                                contentDescription = "Files"
                            )
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        NavHost(navController = navController, startDestination = "discovery") {
            composable("discovery") {
                DeviceDiscoveryScreen(
                    uiState = uiState,
                    permissionsDenied = permissionsDenied,
                    onGrantPermissions = { permissionLauncher.launch(permissionsToRequest) },
                    onDeviceClick = { wlanP2pController.connectToDevice(it) },
                    onDisconnectClick = { wlanP2pController.disconnect() },
                    paddingValues = paddingValues,
                    onStartScan = { wlanP2pController.startDiscovery() }
                )
            }
            composable("chat") {
                val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                Box(modifier = Modifier.fillMaxSize()) {
                    ChatScreen(
                        messages = uiState.messages,
                        onSendMessage = { wlanP2pController.sendMessage(it) },
                        onSendFile = { filePickerLauncher.launch("*/*") },
                        paddingValues = paddingValues,
                        isStreaming = uiState.isStreamingScreen,
                        isStreamingCamera = uiState.isStreamingCamera,
                        onToggleScreenShare = {
                            if (uiState.isStreamingScreen) {
                                wlanP2pController.stopStreaming()
                            } else {
                                val mpManager =
                                    context.getSystemService(android.content.Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                screenCaptureLauncher.launch(mpManager.createScreenCaptureIntent())
                            }
                        },
                        onToggleCameraShare = {
                            if (uiState.isStreamingCamera) {
                                wlanP2pController.stopCameraStreaming()
                            } else {
                                wlanP2pController.startCameraStreaming(lifecycleOwner)
                            }
                        }
                    )

                    AnimatedVisibility(
                        visible = uiState.isReceivingScreen || uiState.isReceivingCamera,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = Color.Black
                        ) {
                            ScreenStreamPlayer(
                                onSurfaceReady = { wlanP2pController.startDecoding(it) },
                                onDispose = { wlanP2pController.stopDecoding() }
                            )
                        }
                    }
                }
            }
            composable("files") {
                ReceivedFilesScreen(
                    files = uiState.receivedFiles,
                    onDeleteFile = { wlanP2pController.deleteReceivedFile(it) },
                    paddingValues = paddingValues
                )
            }
        }
    }
}

@Composable
fun DeviceDiscoveryScreen(
    uiState: WlanP2pUiState,
    permissionsDenied: Boolean,
    onGrantPermissions: () -> Unit,
    onDeviceClick: (WlanP2pDeviceDomain) -> Unit,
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
            Button(
                onClick = onGrantPermissions,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("授予权限")
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("我的设备", style = MaterialTheme.typography.labelMedium)
                    Text(
                        uiState.localDevice?.deviceName ?: "未知",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (uiState.connectionState != WlanP2pConnectionState.DISCONNECTED) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val statusText =
                            if (uiState.connectionState == WlanP2pConnectionState.CONNECTING) {
                                "状态: ${uiState.connectionState.name} (${uiState.connectionRetryCount}/5)"
                            } else {
                                "状态: ${uiState.connectionState.name}"
                            }
                        Text(statusText)
                        if (uiState.connectionState == WlanP2pConnectionState.CONNECTED) {
                            Text(
                                "断开",
                                color = Color.Red,
                                modifier = Modifier.clickable { onDisconnectClick() })
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("发现设备", fontWeight = FontWeight.Bold)
                if (uiState.isScanning) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = onStartScan) {
                        Icon(
                            painterResource(id = xcj.app.compose_share.R.drawable.ic_round_search_24),
                            contentDescription = "Scan"
                        )
                    }
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.discoveredDevices) { device ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDeviceClick(device) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(device.deviceName, fontWeight = FontWeight.Bold)
                            Text(device.deviceAddress, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatScreen(
    messages: List<WlanP2pMessage>,
    onSendMessage: (String) -> Unit,
    onSendFile: () -> Unit,
    paddingValues: PaddingValues,
    isStreaming: Boolean = false,
    isStreamingCamera: Boolean = false,
    onToggleScreenShare: () -> Unit = {},
    onToggleCameraShare: () -> Unit = {}
) {
    var textState by remember { mutableStateOf("") }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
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
            tonalElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onSendFile) {
                    Icon(
                        painterResource(id = xcj.app.compose_share.R.drawable.ic_round_add_24),
                        contentDescription = "Add"
                    )
                }
                IconButton(onClick = onToggleScreenShare) {
                    Icon(
                        painter = painterResource(id = if (isStreaming) xcj.app.compose_share.R.drawable.ic_do_not_disturb_on_24 else xcj.app.compose_share.R.drawable.ic_computer_24),
                        contentDescription = "Screen Share",
                        tint = if (isStreaming) Color.Red else MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onToggleCameraShare) {
                    Icon(
                        painter = painterResource(id = if (isStreamingCamera) xcj.app.compose_share.R.drawable.ic_do_not_disturb_on_24 else xcj.app.compose_share.R.drawable.ic_photo_camera_black_24),
                        contentDescription = "Camera Share",
                        tint = if (isStreamingCamera) Color.Red else MaterialTheme.colorScheme.primary
                    )
                }
                androidx.compose.material3.TextField(
                    value = textState,
                    onValueChange = { textState = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("输入消息...") }
                )
                IconButton(onClick = {
                    if (textState.isNotBlank()) {
                        onSendMessage(textState); textState = ""
                    }
                }) {
                    Icon(
                        painterResource(id = xcj.app.compose_share.R.drawable.ic_send_24),
                        contentDescription = "Send"
                    )
                }
            }
        }
    }
}

@Composable
fun MessageBubble(message: WlanP2pMessage) {
    val context = LocalContext.current
    val alignment = if (message.isFromLocal) Alignment.CenterEnd else Alignment.CenterStart
    val containerColor =
        if (message.isFromLocal) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
        Surface(
            color = containerColor,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (!message.isFromLocal) {
                    Text(
                        message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                if (message.isFile && message.fileUri != null && (isImage(
                        context,
                        message.fileUri
                    ) || isVideo(context, message.fileUri))
                ) {
                    AsyncImage(
                        model = message.fileUri,
                        contentDescription = null,
                        modifier = Modifier
                            .height(180.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(message.content)
                if (message.isFile && message.progress < 1.0f) {
                    LinearProgressIndicator(
                        progress = { message.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ScreenStreamPlayer(
    onSurfaceReady: (android.view.Surface) -> Unit,
    onDispose: () -> Unit
) {
    AndroidView(
        factory = { context ->
            SurfaceView(context).apply {
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) {
                        onSurfaceReady(holder.surface)
                    }

                    override fun surfaceChanged(
                        holder: SurfaceHolder,
                        format: Int,
                        width: Int,
                        height: Int
                    ) {
                    }

                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                        onDispose()
                    }
                })
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
fun ReceivedFilesScreen(
    files: List<File>,
    onDeleteFile: (File) -> Unit,
    paddingValues: PaddingValues
) {
    val context = LocalContext.current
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
            val uri = Uri.fromFile(file)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isImage(context, uri) || isVideo(context, uri)) {
                            AsyncImage(
                                model = uri,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                painterResource(id = xcj.app.compose_share.R.drawable.ic_insert_drive_file_24),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(file.name, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            "${file.length() / 1024} KB",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    IconButton(onClick = { onDeleteFile(file) }) {
                        Icon(
                            painterResource(id = xcj.app.compose_share.R.drawable.ic_delete_24),
                            contentDescription = "Delete",
                            tint = Color.Red
                        )
                    }
                }
            }
        }
    }
}

private fun isImage(context: android.content.Context, uri: Uri): Boolean {
    val mimeType = context.contentResolver.getType(uri)
    if (mimeType?.startsWith("image/") == true) return true
    val path = uri.path?.lowercase() ?: return false
    return path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".png") || path.endsWith(
        ".webp"
    ) || path.endsWith(".gif")
}

private fun isVideo(context: android.content.Context, uri: Uri): Boolean {
    val mimeType = context.contentResolver.getType(uri)
    if (mimeType?.startsWith("video/") == true) return true
    val path = uri.path?.lowercase() ?: return false
    return path.endsWith(".mp4") || path.endsWith(".mkv") || path.endsWith(".webm") || path.endsWith(
        ".avi"
    )
}
