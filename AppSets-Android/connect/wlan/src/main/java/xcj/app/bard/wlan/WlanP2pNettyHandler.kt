package xcj.app.bard.wlan

import android.net.Uri
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.SimpleChannelInboundHandler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.io.FileOutputStream

class WlanP2pNettyHandler(
    private val uiState: MutableStateFlow<WlanP2pUiState>,
    private val localDeviceName: String,
    private val receivedFilesDir: File?,
    private val onVideoStreamChunk: (ByteArray, Boolean) -> Unit = { _, _ -> },
    private val onFilesUpdated: () -> Unit
) : SimpleChannelInboundHandler<P2pPacket>() {

    private var currentFileOutputStream: FileOutputStream? = null
    private var currentFileName: String? = null
    private var currentFileSize: Long = 0
    private var currentReceivedSize: Long = 0
    private var currentFileMsgId: String? = null

    override fun channelActive(ctx: ChannelHandlerContext) {
        super.channelActive(ctx)
        ctx.writeAndFlush(P2pPacket.Handshake(localDeviceName))
        uiState.update { it.copy(connectionState = WlanP2pConnectionState.CONNECTED) }
    }

    override fun channelRead0(ctx: ChannelHandlerContext, msg: P2pPacket) {
        when (msg) {
            is P2pPacket.Handshake -> {
                uiState.update { state ->
                    val updatedDevice = state.connectedDevice?.copy(deviceName = msg.deviceName)
                        ?: WlanP2pDeviceDomain(
                            deviceName = msg.deviceName,
                            deviceAddress = "",
                            status = 0
                        )
                    state.copy(connectedDevice = updatedDevice)
                }
            }

            is P2pPacket.Text -> {
                val message = WlanP2pMessage(
                    content = msg.content,
                    senderName = uiState.value.connectedDevice?.deviceName ?: "对方",
                    isFromLocal = false
                )
                uiState.update { it.copy(messages = it.messages + message) }
            }

            is P2pPacket.FileHeader -> {
                currentFileName = msg.fileName
                currentFileSize = msg.fileSize
                currentReceivedSize = 0
                val file = File(receivedFilesDir, msg.fileName)
                currentFileOutputStream = FileOutputStream(file)

                val message = WlanP2pMessage(
                    content = "正在接收文件: ${msg.fileName}",
                    senderName = uiState.value.connectedDevice?.deviceName ?: "对方",
                    isFromLocal = false,
                    isFile = true,
                    progress = 0.0f,
                    totalBytes = currentFileSize
                )
                currentFileMsgId = message.id
                uiState.update { it.copy(messages = it.messages + message) }
            }

            is P2pPacket.FileChunk -> {
                currentFileOutputStream?.write(msg.data)
                currentReceivedSize += msg.data.size

                val progress = currentReceivedSize.toFloat() / currentFileSize
                uiState.update { state ->
                    val lastMsg = state.messages.lastOrNull { it.id == currentFileMsgId }
                    if (lastMsg != null) {
                        val updatedMsg =
                            lastMsg.copy(progress = progress, currentBytes = currentReceivedSize)
                        state.copy(messages = state.messages.map { if (it.id == lastMsg.id) updatedMsg else it })
                    } else state
                }

                if (currentReceivedSize >= currentFileSize) {
                    currentFileOutputStream?.close()
                    currentFileOutputStream = null
                    val finishedFileName = currentFileName
                    if (finishedFileName != null) {
                        val file = File(receivedFilesDir, finishedFileName)
                        val uri = Uri.fromFile(file)
                        uiState.update { state ->
                            val lastMsg = state.messages.lastOrNull { it.id == currentFileMsgId }
                            if (lastMsg != null) {
                                val updatedMsg = lastMsg.copy(
                                    content = "文件接收完成: $finishedFileName",
                                    fileUri = uri,
                                    progress = 1.0f,
                                    currentBytes = currentFileSize
                                )
                                state.copy(messages = state.messages.map { if (it.id == lastMsg.id) updatedMsg else it })
                            } else state
                        }
                    }
                    currentFileMsgId = null
                    onFilesUpdated()
                }
            }

            is P2pPacket.VideoStreamChunk -> {
                onVideoStreamChunk(msg.data, msg.isKeyFrame)
            }

            is P2pPacket.Control -> {
                when (msg.command) {
                    P2pPacket.Control.CMD_START_SCREEN_STREAM -> {
                        uiState.update { it.copy(isReceivingScreen = true) }
                    }

                    P2pPacket.Control.CMD_START_CAMERA_STREAM -> {
                        uiState.update { it.copy(isReceivingCamera = true) }
                    }

                    P2pPacket.Control.CMD_STOP_VIDEO_STREAM -> {
                        uiState.update {
                            it.copy(
                                isReceivingScreen = false,
                                isReceivingCamera = false
                            )
                        }
                    }
                }
            }
        }
    }

    override fun exceptionCaught(ctx: ChannelHandlerContext, cause: Throwable) {
        cause.printStackTrace()
        ctx.close()
    }

    override fun channelInactive(ctx: ChannelHandlerContext) {
        super.channelInactive(ctx)
        uiState.update {
            it.copy(
                connectionState = WlanP2pConnectionState.DISCONNECTED,
                connectedDevice = null,
                messages = emptyList()
            )
        }
    }
}
