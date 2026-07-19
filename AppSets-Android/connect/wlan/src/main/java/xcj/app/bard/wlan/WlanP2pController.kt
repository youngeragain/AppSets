package xcj.app.bard.wlan

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.NetworkInfo
import android.net.Uri
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import io.netty.bootstrap.Bootstrap
import io.netty.bootstrap.ServerBootstrap
import io.netty.channel.Channel
import io.netty.channel.ChannelInitializer
import io.netty.channel.ChannelOption
import io.netty.channel.EventLoopGroup
import io.netty.channel.nio.NioEventLoopGroup
import io.netty.channel.socket.SocketChannel
import io.netty.channel.socket.nio.NioServerSocketChannel
import io.netty.channel.socket.nio.NioSocketChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class WlanP2pController(private val context: Context) {

    companion object {
        private const val TAG = "WlanP2pController"
    }

    private val wifiP2pManager =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null

    private val _uiState = MutableStateFlow(WlanP2pUiState())
    val uiState: StateFlow<WlanP2pUiState> = _uiState.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.IO)
    private var nettyChannel: Channel? = null
    private var bossGroup: EventLoopGroup? = null
    private var workerGroup: EventLoopGroup? = null
    private var connectionJob: Job? = null

    private var screenStreamManager: ScreenStreamManager? = null
    private var cameraStreamManager: CameraStreamManager? = null
    private var streamDecoder: StreamDecoder? = null

    private val PORT = 10101

    private val receiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                    val state = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1)
                    _uiState.update { it.copy(isWifiP2pEnabled = state == WifiP2pManager.WIFI_P2P_STATE_ENABLED) }
                }

                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                    wifiP2pManager?.requestPeers(channel) { peerList ->
                        val devices =
                            peerList.deviceList.map { WlanP2pDeviceDomain.fromWifiP2pDevice(it) }
                        _uiState.update { it.copy(discoveredDevices = devices) }
                    }
                }

                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                    val networkInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(
                            WifiP2pManager.EXTRA_NETWORK_INFO,
                            NetworkInfo::class.java
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(WifiP2pManager.EXTRA_NETWORK_INFO)
                    }

                    if (networkInfo?.isConnected == true) {
                        wifiP2pManager?.requestConnectionInfo(channel) { info ->
                            handleConnectionInfo(info)
                        }
                    } else {
                        closeConnection()
                    }
                }

                WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION -> {
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(
                            WifiP2pManager.EXTRA_WIFI_P2P_DEVICE,
                            WifiP2pDevice::class.java
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(WifiP2pManager.EXTRA_WIFI_P2P_DEVICE)
                    }
                    device?.let { dev ->
                        _uiState.update {
                            it.copy(
                                localDevice = WlanP2pDeviceDomain.fromWifiP2pDevice(
                                    dev
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    init {
        channel = wifiP2pManager?.initialize(context, context.mainLooper, null)
        val filter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
        }
        context.registerReceiver(receiver, filter)
        loadReceivedFiles()
    }

    private fun handleConnectionInfo(info: WifiP2pInfo) {
        if (!info.groupFormed) return
        if (uiState.value.connectionState == WlanP2pConnectionState.CONNECTED ||
            uiState.value.connectionState == WlanP2pConnectionState.CONNECTING
        ) {
            return
        }

        val host = info.groupOwnerAddress?.hostAddress ?: return

        connectionJob?.cancel()
        connectionJob = scope.launch {
            if (info.isGroupOwner) {
                startServer()
            } else {
                connectToServer(host)
            }
        }
    }

    private suspend fun startServer() {
        Log.d(TAG, "startServer")
        bossGroup = NioEventLoopGroup(1)
        workerGroup = NioEventLoopGroup()
        try {
            val b = ServerBootstrap()
            b.group(bossGroup, workerGroup)
                .channel(NioServerSocketChannel::class.java)
                .childHandler(object : ChannelInitializer<SocketChannel>() {
                    override fun initChannel(ch: SocketChannel) {
                        nettyChannel = ch
                        ch.pipeline().addLast(P2pPacketEncoder())
                        ch.pipeline().addLast(P2pPacketDecoder())
                        val localName = _uiState.value.localDevice?.deviceName ?: "Android Device"
                        ch.pipeline().addLast(
                            WlanP2pNettyHandler(
                            _uiState,
                            localName,
                            context.getExternalFilesDir("wlan_p2p_received"),
                            onVideoStreamChunk = { data, isKeyFrame ->
                                streamDecoder?.decodeChunk(data, isKeyFrame)
                            }
                        ) {
                            loadReceivedFiles()
                        })
                    }
                })

            val f = b.bind(PORT).sync()
            f.channel().closeFuture().sync()
        } catch (e: Exception) {
            e.printStackTrace()
            _uiState.update {
                it.copy(
                    connectionState = WlanP2pConnectionState.ERROR,
                    errorMessage = "服务端启动失败: ${e.message}"
                )
            }
        } finally {
            closeConnection()
        }
    }

    private suspend fun connectToServer(host: String) {
        Log.d(TAG, "connectToServer, host:$host")
        _uiState.update {
            it.copy(
                connectionState = WlanP2pConnectionState.CONNECTING,
                connectionRetryCount = 0
            )
        }
        var retryCount = 0
        while (retryCount < 5) {
            try {
                _uiState.update { it.copy(connectionRetryCount = retryCount + 1) }
                stopNetty() // Ensure resources are cleaned up before each attempt
                workerGroup = NioEventLoopGroup()
                val b = Bootstrap()
                b.group(workerGroup)
                    .channel(NioSocketChannel::class.java)
                    .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 5000)
                    .handler(object : ChannelInitializer<SocketChannel>() {
                        override fun initChannel(ch: SocketChannel) {
                            ch.pipeline().addLast(P2pPacketEncoder())
                            ch.pipeline().addLast(P2pPacketDecoder())
                            val localName =
                                _uiState.value.localDevice?.deviceName ?: "Android Device"
                            ch.pipeline().addLast(
                                WlanP2pNettyHandler(
                                _uiState,
                                localName,
                                context.getExternalFilesDir("wlan_p2p_received"),
                                onVideoStreamChunk = { data, isKeyFrame ->
                                    streamDecoder?.decodeChunk(data, isKeyFrame)
                                }
                            ) {
                                loadReceivedFiles()
                            })
                        }
                    })

                val f = b.connect(host, PORT).sync()
                nettyChannel = f.channel()
                f.channel().closeFuture().sync()
                break
            } catch (e: Exception) {
                Log.e(TAG, "Connect attempt ${retryCount + 1} failed: ${e.message}")
                retryCount++
                if (retryCount == 5) {
                    _uiState.update {
                        it.copy(
                            connectionState = WlanP2pConnectionState.ERROR,
                            errorMessage = "连接失败: ${e.message}"
                        )
                    }
                } else {
                    delay(1500)
                }
            }
        }
    }

    private fun stopNetty() {
        nettyChannel?.close()
        bossGroup?.shutdownGracefully()
        workerGroup?.shutdownGracefully()
        nettyChannel = null
        bossGroup = null
        workerGroup = null
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery() {
        _uiState.update { it.copy(isScanning = true, errorMessage = null) }
        wifiP2pManager?.discoverPeers(channel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {}
            override fun onFailure(reason: Int) {
                _uiState.update { it.copy(isScanning = false, errorMessage = "搜索失败: $reason") }
            }
        })
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(device: WlanP2pDeviceDomain) {
        val config = WifiP2pConfig().apply {
            deviceAddress = device.deviceAddress
        }
        _uiState.update {
            it.copy(
                connectionState = WlanP2pConnectionState.CONNECTING,
                connectedDevice = device
            )
        }
        wifiP2pManager?.connect(channel, config, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {}
            override fun onFailure(reason: Int) {
                _uiState.update {
                    it.copy(
                        connectionState = WlanP2pConnectionState.ERROR,
                        errorMessage = "发起连接失败: $reason"
                    )
                }
            }
        })
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        wifiP2pManager?.removeGroup(channel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                closeConnection()
            }

            override fun onFailure(reason: Int) {}
        })
    }

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        val channel = nettyChannel ?: return
        if (!channel.isActive) return

        scope.launch {
            channel.writeAndFlush(P2pPacket.Text(text))
            val message = WlanP2pMessage(
                content = text,
                senderName = "我",
                isFromLocal = true
            )
            _uiState.update { it.copy(messages = it.messages + message) }
        }
    }

    fun sendFile(uri: Uri) {
        val channel = nettyChannel ?: return
        if (!channel.isActive) return

        scope.launch {
            try {
                val contentResolver = context.contentResolver
                var fileName = "unknown"
                var fileSize = 0L

                contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        fileName = cursor.getString(nameIndex)
                        fileSize = cursor.getLong(sizeIndex)
                    }
                }

                channel.writeAndFlush(P2pPacket.FileHeader(fileName, fileSize))

                val initialMessage = WlanP2pMessage(
                    content = "正在发送文件: $fileName",
                    senderName = "我",
                    isFromLocal = true,
                    isFile = true,
                    fileUri = uri,
                    progress = 0.0f,
                    totalBytes = fileSize
                )
                _uiState.update { it.copy(messages = it.messages + initialMessage) }

                contentResolver.openInputStream(uri)?.use { inputStream ->
                    val buffer = ByteArray(1024 * 32)
                    var bytesRead: Int
                    var totalSent = 0L
                    while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                        val chunk =
                            if (bytesRead == buffer.size) buffer.copyOf() else buffer.copyOfRange(
                                0,
                                bytesRead
                            )
                        channel.writeAndFlush(P2pPacket.FileChunk(chunk)).sync()
                        totalSent += bytesRead
                        val currentProgress = totalSent.toFloat() / fileSize
                        _uiState.update { state ->
                            val lastMsg = state.messages.lastOrNull { it.id == initialMessage.id }
                            if (lastMsg != null) {
                                val updatedMsg = lastMsg.copy(
                                    progress = currentProgress,
                                    currentBytes = totalSent
                                )
                                state.copy(messages = state.messages.map { if (it.id == lastMsg.id) updatedMsg else it })
                            } else state
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun loadReceivedFiles() {
        scope.launch {
            val dir = context.getExternalFilesDir("wlan_p2p_received")
            val files = dir?.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()
            _uiState.update { it.copy(receivedFiles = files) }
        }
    }

    fun deleteReceivedFile(file: File) {
        if (file.exists()) {
            file.delete()
            loadReceivedFiles()
        }
    }

    fun closeConnection() {
        try {
            stopStreaming()
            stopDecoding()
            nettyChannel?.close()
            bossGroup?.shutdownGracefully()
            workerGroup?.shutdownGracefully()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            nettyChannel = null
            bossGroup = null
            workerGroup = null
            _uiState.update {
                it.copy(
                    connectionState = WlanP2pConnectionState.DISCONNECTED,
                    connectedDevice = null,
                    connectionRetryCount = 0,
                    isStreamingScreen = false,
                    isReceivingScreen = false,
                    messages = emptyList()
                )
            }
        }
    }

    fun startStreaming(resultCode: Int, data: Intent) {
        if (nettyChannel == null) return
        stopStreaming() // Ensure only one stream at a time
        stopCameraStreaming()
        screenStreamManager = ScreenStreamManager(context) { chunk, isKeyFrame ->
            nettyChannel?.writeAndFlush(P2pPacket.VideoStreamChunk(chunk, isKeyFrame))
        }
        screenStreamManager?.startStreaming(resultCode, data)
        nettyChannel?.writeAndFlush(P2pPacket.Control(P2pPacket.Control.CMD_START_SCREEN_STREAM))
        _uiState.update { it.copy(isStreamingScreen = true) }
    }

    fun stopStreaming() {
        screenStreamManager?.stopStreaming()
        screenStreamManager = null
        nettyChannel?.writeAndFlush(P2pPacket.Control(P2pPacket.Control.CMD_STOP_VIDEO_STREAM))
        _uiState.update { it.copy(isStreamingScreen = false) }
    }

    fun startCameraStreaming(lifecycleOwner: androidx.lifecycle.LifecycleOwner) {
        if (nettyChannel == null) return
        stopStreaming()
        stopCameraStreaming()
        cameraStreamManager = CameraStreamManager(context) { chunk, isKeyFrame ->
            nettyChannel?.writeAndFlush(P2pPacket.VideoStreamChunk(chunk, isKeyFrame))
        }
        cameraStreamManager?.startStreaming(lifecycleOwner)
        nettyChannel?.writeAndFlush(P2pPacket.Control(P2pPacket.Control.CMD_START_CAMERA_STREAM))
        _uiState.update { it.copy(isStreamingCamera = true) }
    }

    fun stopCameraStreaming() {
        cameraStreamManager?.stopStreaming()
        cameraStreamManager = null
        nettyChannel?.writeAndFlush(P2pPacket.Control(P2pPacket.Control.CMD_STOP_VIDEO_STREAM))
        _uiState.update { it.copy(isStreamingCamera = false) }
    }

    fun startDecoding(surface: android.view.Surface) {
        streamDecoder = StreamDecoder(surface)
    }

    fun stopDecoding() {
        streamDecoder?.release()
        streamDecoder = null
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun release() {
        try {
            context.unregisterReceiver(receiver)
        } catch (e: Exception) {
        }
        connectionJob?.cancel()
        closeConnection()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            channel?.close()
        }
    }
}
