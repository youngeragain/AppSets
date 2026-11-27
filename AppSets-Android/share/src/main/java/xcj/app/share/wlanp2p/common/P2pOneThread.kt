package xcj.app.share.wlanp2p.common

import android.content.Context
import com.google.gson.Gson
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import xcj.app.share.base.DataContent
import xcj.app.share.base.DataSendContent
import xcj.app.share.base.DeviceAddress
import xcj.app.share.base.DeviceIP
import xcj.app.share.base.DeviceName
import xcj.app.share.base.DeviceNameAddress
import xcj.app.share.base.DeviceNameExchangeListener
import xcj.app.share.base.ShareDevice
import xcj.app.share.util.ShareSystem
import xcj.app.share.wlanp2p.base.DataHandleExceptionListener
import xcj.app.share.wlanp2p.base.ISocketExceptionListener
import xcj.app.share.wlanp2p.base.IThreadWriter
import xcj.app.share.wlanp2p.base.LogicEstablishListener
import xcj.app.share.wlanp2p.base.P2pShareDevice
import xcj.app.share.wlanp2p.base.WlanP2pContent
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.util.ContentType
import xcj.app.web.webserver.interfaces.ContentReceivedListener
import xcj.app.web.webserver.interfaces.ProgressListener
import java.io.Closeable
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class P2pOneThread(
    private val shareDevice: P2pShareDevice,
    private val host: String? = null,
    private val port: Int = SERVER_PORT,
    private val readProgressListener: ProgressListener?,
    private val writeProgressListener: ProgressListener?,
    private val contentReceivedListener: ContentReceivedListener?,
    private val logicEstablishListener: LogicEstablishListener?,
    private val socketExceptionListener: ISocketExceptionListener?,
    private val deviceNameExchangeListener: DeviceNameExchangeListener?
) : Thread(), IThreadWriter {
    companion object {
        private const val TAG = "P2pOneThread"
        const val SERVER_PORT = 10101
        private const val CLOSE_MESSAGE_TIMEOUT_MS = 1500L
        private const val RESUME_RESPONSE_TIMEOUT_MS = 3000L

        // Resuming a tiny file costs a round trip and saves almost nothing.
        private const val MIN_RESUME_SIZE_BYTES = 1024L * 1024
    }

    private val isServer: Boolean
        get() {
            return host.isNullOrEmpty()
        }

    //if is server this will be ServerSocket,
    //if is client this will be Socket
    private var socket: Closeable? = null

    /**
     * Keyed by the peer address (immutable) instead of [P2pShareDevice]:
     * the device name/address are updated in place when peers exchange names,
     * so using them as keys used to break lookups and leaks entries.
     */
    private val clientRWThreadMap: ConcurrentHashMap<String, ClientRWThread> =
        ConcurrentHashMap()

    @Volatile
    private var socketClosed = true

    private val closeGuard = AtomicBoolean(false)

    private val gson = Gson()

    private val transferStateStore = TransferStateStore()

    private val pendingTransferResponses =
        ConcurrentHashMap<String, CompletableDeferred<Long>>()

    override suspend fun writeContent(
        context: Context,
        dataSendContent: DataSendContent,
    ): Boolean {
        if (dataSendContent !is WlanP2pContent) {
            return false
        }
        if (socketClosed) {
            PurpleLogger.current.d(TAG, "writeContent, socket closed, drop payload")
            return false
        }
        val clientRWThread = if (isServer) {
            findClientRWThread(dataSendContent.dstDevice)
        } else {
            clientRWThreadMap.values.firstOrNull()
        }
        val writeThread = clientRWThread?.writeThread
        PurpleLogger.current.d(
            TAG,
            "writeContent, isServer:$isServer, forDevice:${dataSendContent.dstDevice}, " +
                    "writeThread:$writeThread"
        )
        if (writeThread == null) {
            PurpleLogger.current.d(
                TAG,
                "writeContent, no active connection for device:${dataSendContent.dstDevice}"
            )
            return false
        }
        return withContext(Dispatchers.IO) {
            try {
                val frameVersion =
                    if (clientRWThread.peerProtocolVersion >= FrameProtocol.PROTOCOL_VERSION) {
                        FrameProtocol.PROTOCOL_VERSION
                    } else {
                        1
                    }
                val resumeKey = if (frameVersion >= 2) {
                    computeResumeKey(
                        context,
                        shareDevice.deviceName.rawName,
                        dataSendContent.content
                    )
                } else {
                    null
                }
                val resumeOffset = if (resumeKey != null) {
                    requestResumeOffset(clientRWThread, resumeKey, dataSendContent.content)
                } else {
                    0L
                }
                val queued = writeThread.writeContent(
                    context,
                    dataSendContent,
                    frameVersion,
                    resumeOffset,
                    resumeKey
                )
                if (!queued) {
                    return@withContext false
                }
                // Keep transfers ordered and avoid holding one file descriptor
                // per pending payload: the caller waits for this one to finish.
                writeThread.awaitIdle()
            } catch (e: Exception) {
                PurpleLogger.current.d(TAG, "writeContent exception:${e.message}")
                false
            }
        }
    }

    private suspend fun requestResumeOffset(
        connection: ClientRWThread,
        key: String,
        content: DataContent,
    ): Long {
        val totalLength = when (content) {
            is DataContent.FileContent -> content.file.length()
            is DataContent.UriContent -> content.androidUriFile?.size ?: 0L
            else -> 0L
        }
        if (totalLength < MIN_RESUME_SIZE_BYTES) {
            return 0L
        }
        val name = when (content) {
            is DataContent.FileContent -> content.file.name
            is DataContent.UriContent ->
                content.androidUriFile?.displayName ?: content.uri.toString()

            else -> ""
        }
        val deferred = CompletableDeferred<Long>()
        pendingTransferResponses[key] = deferred
        val request = TransferRequest(key = key, name = name, size = totalLength)
        connection.writeThread.writeShareSystemMessage(
            ContentType.APPSETS_SHARE_SYSTEM_TRANSFER_REQUEST,
            gson.toJson(request),
            uuid = "tr-req-$key"
        )
        val offset = withTimeoutOrNull(RESUME_RESPONSE_TIMEOUT_MS) { deferred.await() }
        pendingTransferResponses.remove(key)
        return (offset ?: 0L).coerceIn(0L, totalLength)
    }

    internal fun onTransferRequest(readThread: ReadThread, request: TransferRequest) {
        val connection = clientRWThreadMap.values.firstOrNull {
            it.readThread == readThread
        } ?: return
        val offset = transferStateStore.findOffset(
            key = request.key,
            name = request.name,
            totalLength = request.size
        )
        val response = TransferResponse(key = request.key, offset = offset)
        PurpleLogger.current.d(
            TAG,
            "onTransferRequest, key:${request.key}, name:${request.name}, offset:$offset"
        )
        connection.writeThread.writeShareSystemMessage(
            ContentType.APPSETS_SHARE_SYSTEM_TRANSFER_RESPONSE,
            gson.toJson(response),
            uuid = "tr-resp-${request.key}",
            urgent = true
        )
    }

    internal fun onTransferResponse(response: TransferResponse) {
        PurpleLogger.current.d(
            TAG,
            "onTransferResponse, key:${response.key}, offset:${response.offset}"
        )
        pendingTransferResponses[response.key]?.complete(response.offset)
    }

    override fun run() {
        if (isServer) {
            runAsServer()
        } else {
            runAsClient()
        }
    }

    private fun runAsClient() {
        val host = host ?: return
        try {
            val clientSocket = Socket()
            clientSocket.bind(null)
            PurpleLogger.current.d(TAG, "runAsClient, socket opened")
            clientSocket.connect(InetSocketAddress(host, port), 5000)
            setupSocketStream(clientSocket, shareDevice)
            this.socket = clientSocket
            socketClosed = false
            PurpleLogger.current.d(TAG, "runAsClient, done")
        } catch (e: Exception) {
            PurpleLogger.current.d(TAG, "runAsClient, exception:$e.message")
            socketExceptionListener?.onException(TAG, e)
            logicEstablishListener?.onEstablishResult(false)
            socketClosed = true
        }
    }

    private fun runAsServer() {
        var serverSocket: ServerSocket? = null
        try {
            serverSocket = ServerSocket(port)
            runCatching {
                serverSocket.receiveBufferSize = 512 * 1024
            }
            this.socket = serverSocket
            socketClosed = false
            PurpleLogger.current.d(TAG, "runAsServer, socket opened")
            while (!socketClosed) {
                PurpleLogger.current.d(TAG, "runAsServer accept waiting...")
                val clientSocket = serverSocket.accept()
                PurpleLogger.current.d(TAG, "runAsServer accept one, handle clientSocket start")
                setupSocketStream(clientSocket, shareDevice)
                PurpleLogger.current.d(TAG, "runAsServer accept one, handle clientSocket done")
            }
        } catch (e: IOException) {
            if (socketClosed) {
                PurpleLogger.current.d(TAG, "runAsServer, closed")
            } else {
                PurpleLogger.current.d(TAG, "runAsServer, exception:${e.message}")
                socketExceptionListener?.onException(TAG, e)
                logicEstablishListener?.onEstablishResult(false)
            }
            socketClosed = true
        } finally {
            runCatching { serverSocket?.close() }
        }
    }

    private fun setupSocketStream(
        clientSocket: Socket,
        currentDeviceShareDevice: P2pShareDevice
    ) {
        try {
            PurpleLogger.current.d(
                TAG,
                "setupSocketStream, start, clientSocket:${clientSocket}"
            )
            // Larger TCP buffers and no Nagle delay: frames are written in
            // 64KB chunks and control messages should not wait for coalescing.
            runCatching {
                clientSocket.tcpNoDelay = true
                clientSocket.sendBufferSize = maxOf(
                    clientSocket.sendBufferSize,
                    512 * 1024
                )
                clientSocket.receiveBufferSize = maxOf(
                    clientSocket.receiveBufferSize,
                    512 * 1024
                )
            }
            val clientHostAddressIp4 = clientSocket.inetAddress.hostAddress
            if (clientHostAddressIp4.isNullOrEmpty()) {
                PurpleLogger.current.d(
                    TAG,
                    "setupSocketStream, clientHostAddressIp4 isNullOrEmpty, return"
                )
                runCatching { clientSocket.close() }
                return
            }
            val key = connectionKey(clientSocket)
            var connectionRef: ClientRWThread? = null

            // A failed client connection means the whole share session is gone;
            // on the server one peer dropping must not tear down the others.
            fun notifyConnectionFailure(type: String, exception: Exception) {
                if (!isServer && !socketClosed && connectionRef?.active == true) {
                    socketExceptionListener?.onException(type, exception)
                }
            }

            val dataHandleExceptionListenerForRead = object : DataHandleExceptionListener {
                override fun onException(type: String, exception: Exception) {
                    PurpleLogger.current.d(
                        TAG,
                        "read exception[$type]:${exception.message}"
                    )
                    notifyConnectionFailure(type, exception)
                }
            }
            val dataHandleExceptionListenerForWrite = object : DataHandleExceptionListener {
                override fun onException(type: String, exception: Exception) {
                    PurpleLogger.current.d(
                        TAG,
                        "write exception[$type]:${exception.message}"
                    )
                    notifyConnectionFailure(type, exception)
                }
            }
            val readThread = ReadThread(
                this,
                clientSocket,
                readProgressListener,
                contentReceivedListener,
                dataHandleExceptionListenerForRead
            )

            val writeThread = WriteThread(
                currentDeviceShareDevice,
                clientSocket,
                writeProgressListener,
                dataHandleExceptionListenerForWrite
            )

            val deviceForConnection = if (isServer) {
                val deviceIPS = listOf(DeviceIP(ip = clientHostAddressIp4))
                P2pShareDevice(
                    deviceName = DeviceName.NONE,
                    deviceAddress = DeviceAddress(ips = deviceIPS)
                )
            } else {
                currentDeviceShareDevice
            }
            val clientRWThread = ClientRWThread(
                key = key,
                shareDevice = deviceForConnection,
                socket = clientSocket,
                readThread = readThread,
                writeThread = writeThread
            )
            connectionRef = clientRWThread
            val previous = clientRWThreadMap.put(key, clientRWThread)
            if (previous != null) {
                // A reconnecting peer reuses the same address: stop the stale
                // connection before serving the new one.
                closeClientRWThread(previous, notifyPeer = false)
            }

            readThread.start()
            writeThread.start()

            if (isServer) {
                writeThread.exchangePreInformation(
                    true,
                    DeviceAddress(ips = listOf(DeviceIP(ip = clientHostAddressIp4)))
                )
            } else {
                //client wait server to send client's ip and server's name, then client send self name to the sever!
            }

            logicEstablishListener?.onEstablishResult(true)
            PurpleLogger.current.d(TAG, "setupSocketStream, done")
        } catch (e: Exception) {
            PurpleLogger.current.d(TAG, "setupSocketStream, exception:${e.message}")
            runCatching { clientSocket.close() }
            if (!isServer) {
                // On the server a single broken client must not mark the whole
                // share session as disconnected.
                socketExceptionListener?.onException(TAG, e)
                logicEstablishListener?.onEstablishResult(false)
            }
        }
    }

    private fun connectionKey(clientSocket: Socket): String {
        val address = clientSocket.inetAddress.hostAddress ?: ""
        return if (isServer) "client:$address" else "server"
    }

    fun hasClosed(): Boolean {
        return socketClosed
    }

    /** Highest protocol version announced by any connected peer. */
    fun currentPeerProtocolVersion(): Int {
        return clientRWThreadMap.values.maxOfOrNull { it.peerProtocolVersion } ?: 0
    }

    fun close(shareDevice: P2pShareDevice? = null) {
        // Closing flushes a best-effort close message, so never block the
        // caller (usually the UI thread) while the socket drains.
        if (shareDevice != null) {
            Thread(
                { closeServerClientThreadForDevice(shareDevice) },
                "p2p-close-client"
            ).start()
        } else {
            Thread({ closeThreads() }, "p2p-close-all").start()
        }
    }

    private fun closeThreads() {
        if (!closeGuard.compareAndSet(false, true)) {
            return
        }
        try {
            socketClosed = true
            val connections = clientRWThreadMap.values.toList()
            clientRWThreadMap.clear()
            connections.forEach { connection ->
                closeClientRWThread(connection, notifyPeer = isServer)
            }
        } finally {
            runCatching { socket?.close() }
                .onFailure {
                    PurpleLogger.current.d(TAG, "closeThreads, exception:${it.message}")
                }
        }
    }

    private fun closeServerClientThreadForDevice(shareDevice: P2pShareDevice) {
        PurpleLogger.current.d(
            TAG,
            "closeServerClientThreadForDevice, shareDevice:$shareDevice"
        )
        val connection = findClientRWThread(shareDevice) ?: return
        clientRWThreadMap.remove(connection.key)
        closeClientRWThread(connection, notifyPeer = true)
    }

    private fun closeClientRWThread(connection: ClientRWThread, notifyPeer: Boolean) {
        PurpleLogger.current.d(
            TAG,
            "closeClientRWThread, key:${connection.key}, notifyPeer:$notifyPeer"
        )
        if (notifyPeer) {
            // Wait for the close message so it is actually flushed before the
            // socket goes away (it used to be queued and then dropped).
            runCatching {
                connection.writeThread.writeShareSystemMessageAndAwait(
                    ContentType.APPSETS_SHARE_SYSTEM,
                    ShareSystem.SHARE_SYSTEM_CLOSE,
                    uuid = "system-close-${connection.key}",
                    timeoutMs = CLOSE_MESSAGE_TIMEOUT_MS
                )
            }.onFailure {
                PurpleLogger.current.d(
                    TAG,
                    "closeClientRWThread, close message exception:${it.message}"
                )
            }
        }
        connection.active = false
        connection.readThread.setExit(true)
        connection.writeThread.setClosed(true)
        // Closing the peer socket also unblocks a read that is waiting for
        // data; otherwise a closed connection leaked its read thread.
        runCatching { connection.socket.close() }
    }

    fun updateClientNameForShareDevice(
        readThread: ReadThread,
        deviceNameAddress: DeviceNameAddress
    ) {
        val deviceName = deviceNameAddress.deviceName
        val deviceAddress = deviceNameAddress.deviceAddress
        if (deviceName.rawName.isEmpty()) {
            return
        }
        val connection = clientRWThreadMap.values.firstOrNull {
            it.readThread == readThread && it.shareDevice.deviceAddress.ip4 == deviceAddress.ip4
        }
        if (connection != null) {
            connection.shareDevice.deviceName = deviceName
            connection.shareDevice.deviceAddress = deviceAddress
            connection.peerProtocolVersion = maxOf(
                connection.peerProtocolVersion,
                deviceNameAddress.protocolVersion
            )
        } else {
            PurpleLogger.current.d(
                TAG,
                "updateClientNameForShareDevice, connection not found for $deviceNameAddress"
            )
        }
        PurpleLogger.current.d(
            TAG,
            "updateClientNameForShareDevice, connections:${clientRWThreadMap.values.map { it.key }}"
        )
        notifyClientsDeviceNameExchanged(deviceName)
    }

    private fun notifyClientsDeviceNameExchanged(deviceName: DeviceName) {
        deviceNameExchangeListener?.onDeviceNameExchange(deviceName)
    }

    //Client will receive, and call this method
    fun onServerSendClientAddressAndServerDeviceName(
        readThread: ReadThread,
        deviceNameAddress: DeviceNameAddress
    ) {
        val writeThread = findWriteThread(readThread)
        PurpleLogger.current.d(
            TAG, """
            onServerSendClientAddressAndServerDeviceName
            serverDeviceName:${deviceNameAddress.deviceName},
            currentClientAddress:${deviceNameAddress.deviceAddress}
            readThread:$readThread
            writeThread:$writeThread
        """.trimIndent()
        )

        writeThread?.exchangePreInformation(false, deviceNameAddress.deviceAddress)

        updateClientNameForShareDevice(
            readThread,
            deviceNameAddress
        )
    }

    //Server will receive, and call this method
    fun onClientSendClientAddressAndClientDeviceName(
        readThread: ReadThread,
        deviceNameAddress: DeviceNameAddress
    ) {
        PurpleLogger.current.d(
            TAG, """
            onClientSendClientAddressAndClientDeviceName
            clientDeviceName:${deviceNameAddress.deviceName},
            currentClientAddress:${deviceNameAddress.deviceAddress}
            readThread:$readThread
        """.trimIndent()
        )

        updateClientNameForShareDevice(
            readThread,
            deviceNameAddress
        )
    }

    private fun findClientRWThread(device: P2pShareDevice?): ClientRWThread? {
        if (device == null) {
            return null
        }
        val rawName = device.deviceName.rawName
        if (rawName.isNotEmpty()) {
            clientRWThreadMap.values.firstOrNull {
                it.shareDevice.deviceName.rawName == rawName
            }?.let { return it }
        }
        val ip4 = device.deviceAddress.ip4
        if (!ip4.isNullOrEmpty()) {
            clientRWThreadMap.values.firstOrNull {
                it.shareDevice.deviceAddress.ip4 == ip4
            }?.let { return it }
        }
        return null
    }

    private fun findWriteThread(readThread: ReadThread): WriteThread? {
        return clientRWThreadMap.values.firstOrNull {
            it.readThread == readThread
        }?.writeThread
    }

    private fun findReadThread(writeThread: WriteThread): ReadThread? {
        return clientRWThreadMap.values.firstOrNull {
            it.writeThread == writeThread
        }?.readThread
    }
}
