package xcj.app.share.wlanp2p.common

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import kotlinx.coroutines.delay
import xcj.app.share.base.DataContent
import xcj.app.share.base.DataSendContent
import xcj.app.share.base.DeviceAddress
import xcj.app.share.base.DeviceNameAddress
import xcj.app.share.base.ShareDevice
import xcj.app.share.wlanp2p.base.DataHandleExceptionListener
import xcj.app.share.wlanp2p.base.ISocketState
import xcj.app.share.wlanp2p.base.IThreadWriter
import xcj.app.share.wlanp2p.base.P2pShareDevice
import xcj.app.share.wlanp2p.base.WlanP2pContent
import xcj.app.share.wlanp2p.base.WriteFunction
import xcj.app.share.wlanp2p.base.WriteMethod
import xcj.app.share.wlanp2p.stream.StreamWriteMethod
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.util.ContentType
import xcj.app.web.webserver.interfaces.ProgressListener
import java.io.File
import java.io.IOException
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Serial writer.
 *
 * All payloads are appended to a FIFO queue and written by this thread in
 * order. Previously only a single pending [WriteFunction] slot existed, so
 * sending several files in a row silently dropped every payload except the
 * last one and could interleave frames.
 */
class WriteThread(
    private val shareDevice: P2pShareDevice,
    private val socket: Socket,
    progressListener: ProgressListener?,
    private val dataHandleExceptionListener: DataHandleExceptionListener?
) : Thread(), ISocketState, IThreadWriter {

    companion object {
        private const val TAG: String = "WriteThread"
        private const val IDLE_POLL_INTERVAL_MS = 5L
        private const val SYSTEM_MESSAGE_TIMEOUT_MS = 1500L
    }

    // See ReadThread: the unsupported NIO writer was removed, all transfers use
    // the framed stream implementation.
    private val writeMethod: WriteMethod =
        StreamWriteMethod(socket, this, progressListener, dataHandleExceptionListener)

    private val gson = Gson()

    @Volatile
    private var exit = false

    private val queueLock = ReentrantLock()
    private val queueCondition = queueLock.newCondition()

    private val pendingFunctions: ArrayDeque<WriteFunction> = ArrayDeque()

    private var writing: Boolean = false

    @Volatile
    private var lastWriteError: Exception? = null

    fun hasWriteError(): Boolean = lastWriteError != null

    fun clearWriteError() {
        lastWriteError = null
    }

    override fun isSocketClosed(): Boolean {
        return socket.isClosed
    }

    override fun run() {
        try {
            while (true) {
                val writeFunction = takeNextFunction() ?: break
                try {
                    writeFunction.writeContent(TAG)
                } catch (e: Exception) {
                    PurpleLogger.current.d(
                        TAG,
                        "run writeFunction exception, ${e.message}"
                    )
                    lastWriteError = e
                    dataHandleExceptionListener?.onException(TAG, e)
                } finally {
                    queueLock.withLock {
                        writing = false
                        queueCondition.signalAll()
                    }
                }
            }
        } catch (e: InterruptedException) {
            PurpleLogger.current.d(TAG, "run interrupted")
        } catch (e: Exception) {
            PurpleLogger.current.d(TAG, "run exception:" + e.message)
            dataHandleExceptionListener?.onException(TAG, e)
        } finally {
            queueLock.withLock {
                writing = false
                pendingFunctions.clear()
                queueCondition.signalAll()
            }
            runCatching { writeMethod.close() }
                .onFailure {
                    PurpleLogger.current.d(TAG, "close writeMethod exception:${it.message}")
                }
        }
    }

    private fun takeNextFunction(): WriteFunction? {
        queueLock.withLock {
            while (pendingFunctions.isEmpty() && !exit) {
                if (isSocketClosed()) {
                    // The read side closes the socket on EOF; stop waiting so a
                    // disconnected peer does not leak this thread forever.
                    exit = true
                    break
                }
                // Timed wait: the socket can close without notifying this lock.
                queueCondition.await(1000L, TimeUnit.MILLISECONDS)
            }
            if (pendingFunctions.isEmpty()) {
                return null
            }
            writing = true
            return pendingFunctions.removeFirst()
        }
    }

    /**
     * Queues [writeFunction] for the writer thread.
     *
     * @return false when the writer is already closed, so callers can report a
     * failed transfer instead of silently losing the payload.
     */
    fun writeWithFunction(writeFunction: WriteFunction, urgent: Boolean = false): Boolean {
        if (exit || isSocketClosed()) {
            PurpleLogger.current.d(TAG, "writeWithFunction, writer closed, drop payload")
            return false
        }
        queueLock.withLock {
            if (exit || isSocketClosed()) {
                PurpleLogger.current.d(TAG, "writeWithFunction, writer closed, drop payload")
                return false
            }
            if (urgent) {
                // Control messages (resume responses) must not wait behind a
                // large queued file, otherwise the sender times out.
                pendingFunctions.addFirst(writeFunction)
            } else {
                pendingFunctions.addLast(writeFunction)
            }
            queueCondition.signalAll()
        }
        return true
    }

    /**
     * Queues [writeFunction] and waits until the writer thread has finished it.
     * Used for control messages where ordering matters (for example the close
     * notification) and for callers that need a success/failure result.
     */
    fun writeWithFunctionAndAwait(
        writeFunction: WriteFunction,
        timeoutMs: Long = SYSTEM_MESSAGE_TIMEOUT_MS,
    ): Boolean {
        val latch = CountDownLatch(1)
        val queued = writeWithFunction(
            WriteFunction { tag ->
                try {
                    writeFunction.writeContent(tag)
                } finally {
                    latch.countDown()
                }
            }
        )
        if (!queued) {
            return false
        }
        return try {
            latch.await(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        }
    }

    fun hasPendingWork(): Boolean {
        queueLock.withLock {
            return pendingFunctions.isNotEmpty() || writing
        }
    }

    /**
     * Suspends until every queued payload has been written.
     *
     * @return true when the writer went idle, false when it closed or died first.
     */
    suspend fun awaitIdle(): Boolean {
        while (true) {
            if (!hasPendingWork()) {
                return lastWriteError == null
            }
            if (exit || isSocketClosed() || !isAlive) {
                return false
            }
            delay(IDLE_POLL_INTERVAL_MS)
        }
    }

    private fun writeBytesContent(
        uuid: String,
        byteArray: ByteArray,
        contentType: String,
        fileName: String?,
        contentLength: Long,
        isContentChunked: Boolean,
        chunkCount: Int?,
    ) {
        if (byteArray.isEmpty()) {
            // An empty text payload is meaningless and breaks legacy readers
            // that do not handle zero-length frames.
            PurpleLogger.current.d(TAG, "writeBytesContent, empty payload dropped")
            return
        }
        val queued = writeWithFunction(
            WriteFunction {
                writeMethod.writeBytesContent(
                    uuid,
                    byteArray,
                    contentType,
                    fileName,
                    contentLength,
                    isContentChunked,
                    chunkCount
                )
            }
        )
        if (!queued) {
            throw IOException("share writer is closed, payload dropped")
        }
    }

    fun writeString(str: String, uuid: String) {
        val byteArray = str.toByteArray()
        writeBytesContent(
            uuid,
            byteArray,
            ContentType.APPLICATION_TEXT,
            null,
            byteArray.size.toLong(),
            false,
            1
        )
    }

    fun writeBytes(byteArray: ByteArray, uuid: String) {
        writeBytesContent(
            uuid,
            byteArray,
            ContentType.APPLICATION_BYTES,
            null,
            byteArray.size.toLong(),
            false,
            1
        )
    }

    fun writeShareSystemMessage(
        contentType: String,
        message: String,
        uuid: String,
        urgent: Boolean = false,
    ) {
        val bytes = message.toByteArray()
        val queued = writeWithFunction(
            WriteFunction {
                writeMethod.writeBytesContent(
                    uuid,
                    bytes,
                    contentType,
                    null,
                    bytes.size.toLong(),
                    false,
                    1
                )
            },
            urgent
        )
        if (!queued) {
            throw IOException("share writer is closed, system message dropped")
        }
    }

    /**
     * Sends a system message and waits until it has been flushed. The close
     * notification used to be queued right before the socket was closed, so it
     * never reached the peer.
     */
    fun writeShareSystemMessageAndAwait(
        contentType: String,
        message: String,
        uuid: String,
        timeoutMs: Long = SYSTEM_MESSAGE_TIMEOUT_MS,
    ): Boolean {
        val bytes = message.toByteArray()
        return writeWithFunctionAndAwait(
            WriteFunction {
                writeMethod.writeBytesContent(
                    uuid,
                    bytes,
                    contentType,
                    null,
                    bytes.size.toLong(),
                    false,
                    1
                )
            },
            timeoutMs
        )
    }

    /**
     * 如果是服务端，则服务端发送客户端的ip和服务端自己的设备名称
     * 如果是客户端，则客户端发送从服务端收到的自己的ip和客户端自己的名称
     */
    fun exchangePreInformation(isServer: Boolean, clientDeviceAddress: DeviceAddress) {
        val wifiP2pDevice = shareDevice.wifiP2pDevice
        if (wifiP2pDevice == null) {
            return
        }
        PurpleLogger.current.d(
            TAG,
            "exchangePreInformation, shareDevice.deviceName:${shareDevice.deviceName}," +
                    " clientDeviceAddress:$clientDeviceAddress"
        )
        val deviceNameAndAddress = DeviceNameAddress(
            deviceName = shareDevice.deviceName,
            deviceAddress = clientDeviceAddress,
            protocolVersion = FrameProtocol.PROTOCOL_VERSION
        )
        val deviceNameAndAddressJsonString = gson.toJson(deviceNameAndAddress)

        if (isServer) {
            writeShareSystemMessage(
                ContentType.APPSETS_SHARE_SYSTEM_SERVER_SEND_CLIENT_IP_AND_SELF_NAME,
                deviceNameAndAddressJsonString,
                uuid = "system-server-name"
            )
        } else {
            writeShareSystemMessage(
                ContentType.APPSETS_SHARE_SYSTEM_CLIENT_SEND_IP_AND_SELF_NAME,
                deviceNameAndAddressJsonString,
                uuid = "system-client-name"
            )
        }
    }

    suspend fun writeFileContent(
        file: File,
        uuid: String,
        frameVersion: Int = 1,
        resumeOffset: Long = 0L,
        resumeKey: String? = null,
    ) {
        writeMethod.writeFileContent(file, uuid, frameVersion, resumeOffset, resumeKey)
    }

    suspend fun writeUriContent(
        context: Context,
        uri: Uri,
        uuid: String,
        frameVersion: Int = 1,
        resumeOffset: Long = 0L,
        resumeKey: String? = null,
    ) {
        writeMethod.writeUriContent(context, uri, uuid, frameVersion, resumeOffset, resumeKey)
    }

    fun setClosed(closed: Boolean) {
        this.exit = closed
        if (closed) {
            queueLock.withLock {
                pendingFunctions.clear()
                queueCondition.signalAll()
            }
            // Abort a blocking socket write so this thread can leave run().
            runCatching { writeMethod.close() }
        } else {
            queueLock.withLock {
                queueCondition.signalAll()
            }
        }
    }

    override suspend fun writeContent(
        context: Context,
        dataSendContent: DataSendContent,
    ): Boolean {
        return writeContent(context, dataSendContent, 1, 0L, null)
    }

    suspend fun writeContent(
        context: Context,
        dataSendContent: DataSendContent,
        frameVersion: Int,
        resumeOffset: Long,
        resumeKey: String?,
    ): Boolean {
        if (exit || isSocketClosed()) {
            return false
        }
        lastWriteError = null
        val dataContent = dataSendContent.content
        val uuid = dataContent.id
        when (dataContent) {
            is DataContent.StringContent -> {
                writeContentInternal(
                    uuid,
                    context,
                    dataContent.content,
                    frameVersion,
                    resumeOffset,
                    resumeKey
                )
            }

            is DataContent.FileContent -> {
                writeContentInternal(
                    uuid,
                    context,
                    dataContent.file,
                    frameVersion,
                    resumeOffset,
                    resumeKey
                )
            }

            is DataContent.ByteArrayContent -> {
                writeContentInternal(
                    uuid,
                    context,
                    dataContent.bytes,
                    frameVersion,
                    resumeOffset,
                    resumeKey
                )
            }

            is DataContent.UriContent -> {
                writeContentInternal(
                    uuid,
                    context,
                    dataContent.uri,
                    frameVersion,
                    resumeOffset,
                    resumeKey
                )
            }
        }
        return true
    }

    private suspend fun writeContentInternal(
        uuid: String,
        context: Context,
        content: Any,
        frameVersion: Int,
        resumeOffset: Long,
        resumeKey: String?,
    ) {
        when (content) {
            is String -> {
                writeString(content, uuid)
            }

            is ByteArray -> {
                writeBytes(content, uuid)
            }

            is File -> {
                writeFileContent(content, uuid, frameVersion, resumeOffset, resumeKey)
            }

            is Uri -> {
                writeUriContent(context, content, uuid, frameVersion, resumeOffset, resumeKey)
            }
        }
    }
}
