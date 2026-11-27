package xcj.app.share.wlanp2p.stream

import com.google.gson.GsonBuilder
import xcj.app.share.base.ClientInfo
import xcj.app.share.base.ContentCombiner
import xcj.app.share.base.DataContent
import xcj.app.share.base.DeviceNameAddress
import xcj.app.share.util.ShareSystem
import xcj.app.share.wlanp2p.base.DataHandleExceptionListener
import xcj.app.share.wlanp2p.base.ReadMethod
import xcj.app.share.wlanp2p.common.FrameProtocol
import xcj.app.share.wlanp2p.common.P2pOneThread
import xcj.app.share.wlanp2p.common.ReadThread
import xcj.app.share.wlanp2p.common.ReadThread.Companion.HEADER_CHUNK_COUNT
import xcj.app.share.wlanp2p.common.ReadThread.Companion.HEADER_CONTENT_CHUNKED
import xcj.app.share.wlanp2p.common.ReadThread.Companion.HEADER_CONTENT_LENGTH
import xcj.app.share.wlanp2p.common.ReadThread.Companion.HEADER_CONTENT_TYPE
import xcj.app.share.wlanp2p.common.ReadThread.Companion.HEADER_FILE_NAME
import xcj.app.share.wlanp2p.common.ReadThread.Companion.HEADER_UUID
import xcj.app.share.wlanp2p.common.ReadThread.Companion.SYSTEM_CONTENT_TYPES
import xcj.app.share.wlanp2p.common.TransferRequest
import xcj.app.share.wlanp2p.common.TransferResponse
import xcj.app.share.wlanp2p.common.TransferStateStore
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.util.ByteUtil
import xcj.app.starter.util.ContentType
import xcj.app.web.webserver.base.DataProgressInfoPool
import xcj.app.web.webserver.base.ProgressThrottle
import xcj.app.web.webserver.interfaces.ContentReceivedListener
import xcj.app.web.webserver.interfaces.ProgressListener
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.zip.CRC32

/**
 * Framed stream reader.
 *
 * Each call to [doRead] consumes exactly one frame:
 * `header length (4) + content length (8) + header (601 or 653) + content`.
 *
 * v2 headers add resume metadata and a CRC32 of the frame content, so a broken
 * transfer can continue from a `.part` file and corrupted bytes are detected.
 */
class StreamReadMethod(
    socket: Socket,
    private val p2pOneThread: P2pOneThread,
    private val readThread: ReadThread,
    private val progressListener: ProgressListener?,
    private val contentReceivedListener: ContentReceivedListener?,
    private val dataHandleExceptionListener: DataHandleExceptionListener?
) : ReadMethod {

    companion object {
        private const val TAG = "StreamReadMethod"
    }

    private val remoteClientInfo: ClientInfo = ClientInfo(
        (socket.remoteSocketAddress as? InetSocketAddress)?.hostString ?: ""
    )

    private val gson = GsonBuilder().create()

    private val inputStream: BufferedInputStream =
        socket.inputStream.buffered(FrameProtocol.TRANSFER_BUFFER_SIZE)

    private val transferStateStore = TransferStateStore()

    private var contentCombiner: ContentCombiner? = null
    private var requiredLength = 0L
    private var readLength = 0L
    private var progressTotal = 0L
    private var startTimeMills = 0L

    private val transferBuffer = ByteArray(FrameProtocol.TRANSFER_BUFFER_SIZE)
    private val framePrefix = ByteArray(FrameProtocol.FRAME_PREFIX_SIZE)

    private var byteArrayBuffer: ByteArrayOutputStream? = null
    private var pendingFile: File? = null

    private var frameVersion = 1
    private var resumeOffset = 0L
    private var expectedChecksum = 0
    private var resumeKey: String = ""
    private var frameUuid: String = ""
    private var crc32: CRC32? = null
    private var resumeState: TransferStateStore.ResumeState? = null
    private val progressThrottle = ProgressThrottle()

    override fun reset() {
        contentCombiner = null
        requiredLength = 0
        readLength = 0
        progressTotal = 0
        startTimeMills = 0L
        byteArrayBuffer = null
        pendingFile = null
        frameVersion = 1
        resumeOffset = 0L
        expectedChecksum = 0
        resumeKey = ""
        frameUuid = ""
        crc32 = null
        resumeState = null
        progressThrottle.reset()
    }

    override fun doRead() {
        reset()
        try {
            readFully(framePrefix, 0, framePrefix.size)
            val headerCount = ByteUtil.byteArrayToInt(framePrefix.copyOfRange(0, 4))
            val bodyCount = ByteUtil.byteArrayToLong(framePrefix.copyOfRange(4, 12))
            if (headerCount < FrameProtocol.HEADER_PAYLOAD_SIZE ||
                headerCount > FrameProtocol.MAX_HEADER_PAYLOAD_SIZE
            ) {
                throw IOException("invalid header size: $headerCount")
            }
            if (bodyCount < 0) {
                throw IOException("invalid content length: $bodyCount")
            }
            val headerBytes = ByteArray(headerCount)
            readFully(headerBytes, 0, headerCount)
            readHeaderContent(headerBytes)
            requiredLength = bodyCount
            if (resumeState != null || frameVersion >= 2) {
                progressTotal = resumeOffset + bodyCount
            } else {
                progressTotal = bodyCount
            }
            if (bodyCount == 0L) {
                finishContent()
                return
            }
            if (frameVersion >= 2) {
                crc32 = CRC32()
            }
            while (readLength < requiredLength) {
                if (readThread.isExit()) {
                    throw IOException("read cancelled")
                }
                val toRead = minOf(
                    FrameProtocol.TRANSFER_BUFFER_SIZE.toLong(),
                    requiredLength - readLength
                ).toInt()
                val readCount = inputStream.read(transferBuffer, 0, toRead)
                if (readCount < 0) {
                    throw EOFException(
                        "unexpected end of stream, expected: $requiredLength, read: $readLength"
                    )
                }
                if (readCount == 0) {
                    continue
                }
                appendContent(transferBuffer, 0, readCount)
                readLength += readCount
                reportProgress()
            }
            finishContent()
        } catch (e: Exception) {
            abortContent(e)
            throw e
        }
    }

    private fun readFully(buffer: ByteArray, offset: Int, length: Int) {
        var read = 0
        while (read < length) {
            val count = inputStream.read(buffer, offset + read, length - read)
            if (count < 0) {
                throw EOFException("unexpected end of stream while reading frame header")
            }
            read += count
        }
    }

    private fun readHeaderContent(byteArray: ByteArray) {
        if (byteArray.size < FrameProtocol.HEADER_PAYLOAD_SIZE) {
            throw IOException(
                "header too small: ${byteArray.size}, expected: ${FrameProtocol.HEADER_PAYLOAD_SIZE}"
            )
        }
        startTimeMills = System.currentTimeMillis()

        val header = mutableMapOf<String, Any>()
        val uuid = readFixedString(
            byteArray,
            FrameProtocol.HEADER_UUID_OFFSET,
            FrameProtocol.UUID_SIZE
        )
        header[HEADER_UUID] = uuid
        frameUuid = uuid

        val contentType = readFixedString(
            byteArray,
            FrameProtocol.HEADER_CONTENT_TYPE_OFFSET,
            FrameProtocol.CONTENT_TYPE_SIZE
        )
        header[HEADER_CONTENT_TYPE] = contentType

        val fileName = readFixedString(
            byteArray,
            FrameProtocol.HEADER_FILE_NAME_OFFSET,
            FrameProtocol.FILE_NAME_SIZE
        )
        if (fileName.isNotEmpty()) {
            header[HEADER_FILE_NAME] = fileName
        }

        val contentLength = ByteUtil.byteArrayToLong(
            readBytes(
                byteArray,
                FrameProtocol.HEADER_CONTENT_LENGTH_OFFSET,
                FrameProtocol.CONTENT_LENGTH_SIZE
            )
        )
        header[HEADER_CONTENT_LENGTH] = contentLength

        val isContentChunked =
            byteArray[FrameProtocol.HEADER_CHUNKED_OFFSET].toInt() == 1
        header[HEADER_CONTENT_CHUNKED] = isContentChunked

        val chunkCount = ByteUtil.byteArrayToInt(
            readBytes(
                byteArray,
                FrameProtocol.HEADER_CHUNK_COUNT_OFFSET,
                FrameProtocol.CHUNK_COUNT_SIZE
            )
        )
        header[HEADER_CHUNK_COUNT] = chunkCount

        val isV2 = byteArray.size >= FrameProtocol.V2_HEADER_PAYLOAD_SIZE
        if (isV2) {
            frameVersion = 2
            resumeOffset = ByteUtil.byteArrayToLong(
                readBytes(
                    byteArray,
                    FrameProtocol.V2_RESUME_OFFSET_OFFSET,
                    FrameProtocol.HEADER_RESUME_OFFSET_SIZE
                )
            )
            expectedChecksum = ByteUtil.byteArrayToInt(
                readBytes(
                    byteArray,
                    FrameProtocol.V2_CHECKSUM_OFFSET,
                    FrameProtocol.HEADER_CHECKSUM_SIZE
                )
            )
            resumeKey = readFixedString(
                byteArray,
                FrameProtocol.V2_RESUME_KEY_OFFSET,
                FrameProtocol.RESUME_KEY_SIZE
            )
            if (resumeOffset < 0) {
                throw IOException("invalid resume offset: $resumeOffset")
            }
            header["resume-offset"] = resumeOffset
            header["resume-key"] = resumeKey
        }

        requiredLength = contentLength
        readLength = 0L
        progressTotal = if (frameVersion >= 2) {
            resumeOffset + contentLength
        } else {
            contentLength
        }

        val dataContent: DataContent? = if (contentType == ContentType.APPLICATION_FILE) {
            if (frameVersion >= 2) {
                createResumableFileContent(
                    uuid = uuid,
                    fileName = fileName.ifEmpty { uuid },
                    totalLength = progressTotal,
                    resumeOffset = resumeOffset,
                    resumeKey = resumeKey
                )
            } else {
                createFileContent(fileName.ifEmpty { uuid }, uuid)
            }
        } else {
            byteArrayBuffer = ByteArrayOutputStream(
                if (contentLength in 1..Int.MAX_VALUE.toLong()) {
                    minOf(contentLength, 64L * 1024).toInt()
                } else {
                    1024
                }
            )
            DataContent.ByteArrayContent(ByteArray(0))
        }
        contentCombiner = ContentCombiner(header, dataContent)

        reportProgress()
        PurpleLogger.current.d(TAG, "readHeaderContent:$uuid\nheader:\n$header")
    }

    /**
     * v2 file: continue in a `.part` file when possible. When [resumeKey] is
     * empty or the receiver has no partial state, a normal file is used.
     */
    private fun createResumableFileContent(
        uuid: String,
        fileName: String,
        totalLength: Long,
        resumeOffset: Long,
        resumeKey: String,
    ): DataContent.FileContent? {
        if (resumeKey.isEmpty()) {
            return createFileContent(fileName, uuid)
        }
        return try {
            val state = transferStateStore.open(
                key = resumeKey,
                name = fileName,
                totalLength = totalLength,
                resumeOffset = resumeOffset
            )
            resumeState = state
            pendingFile = state.partFile
            PurpleLogger.current.d(
                TAG,
                "createResumableFileContent, $resumeKey offset:${state.offset}/$totalLength"
            )
            val content = DataContent.FileContent(
                file = state.partFile,
                out = state.outputStream,
                id = uuid,
                displayName = fileName
            )
            contentReceivedListener?.onContentReceiveStarted(content)
            content
        } catch (e: Exception) {
            // A resume mismatch must abort the connection: silently starting
            // over would produce a file with a missing prefix.
            PurpleLogger.current.d(
                TAG,
                "createResumableFileContent, $resumeKey failed:${e.message}"
            )
            throw e
        }
    }

    private fun createFileContent(
        fileName: String,
        uuid: String,
    ): DataContent.FileContent? {
        return try {
            val file = ShareSystem.makeFileIfNeeded(fileName) ?: return null
            if (!file.canWrite()) {
                PurpleLogger.current.d(
                    TAG,
                    "createFileContent, file:${fileName}, can't be write"
                )
                return null
            }
            pendingFile = file
            PurpleLogger.current.d(
                TAG,
                "createFileContent, file:${fileName}, create and open output stream"
            )
            val content = DataContent.FileContent(
                file = file,
                out = file.outputStream().buffered(FrameProtocol.TRANSFER_BUFFER_SIZE),
                id = uuid,
                displayName = fileName
            )
            contentReceivedListener?.onContentReceiveStarted(content)
            content
        } catch (e: Exception) {
            PurpleLogger.current.d(
                TAG,
                "createFileContent, exception:${e.message}"
            )
            null
        }
    }

    private fun appendContent(buffer: ByteArray, startIndex: Int, length: Int) {
        val combiner = contentCombiner ?: return
        crc32?.update(buffer, startIndex, length)
        when (val content = combiner.content) {
            is DataContent.FileContent -> {
                val outputStream = content.out as? BufferedOutputStream ?: return
                outputStream.write(buffer, startIndex, length)
            }

            else -> {
                byteArrayBuffer?.write(buffer, startIndex, length)
            }
        }
    }

    private fun finishContent() {
        val combiner = contentCombiner ?: return
        if (readLength != requiredLength) {
            throw IOException("content length mismatch, expected:$requiredLength read:$readLength")
        }
        val contentType = combiner.contentHeader[HEADER_CONTENT_TYPE]?.toString() ?: ""
        reportProgressFinish()
        when (contentType) {
            ContentType.APPLICATION_FILE -> {
                finishFileContent(combiner)
            }

            ContentType.APPSETS_SHARE_SYSTEM_SERVER_SEND_CLIENT_IP_AND_SELF_NAME,
            ContentType.APPSETS_SHARE_SYSTEM_CLIENT_SEND_IP_AND_SELF_NAME,
                -> {
                val json = takeByteArrayContent()?.decodeToString() ?: return
                runCatching {
                    val deviceNameAndAddress = gson.fromJson<DeviceNameAddress>(
                        json,
                        DeviceNameAddress::class.java
                    )
                    if (contentType ==
                        ContentType.APPSETS_SHARE_SYSTEM_SERVER_SEND_CLIENT_IP_AND_SELF_NAME
                    ) {
                        p2pOneThread.onServerSendClientAddressAndServerDeviceName(
                            readThread,
                            deviceNameAndAddress
                        )
                    } else {
                        p2pOneThread.onClientSendClientAddressAndClientDeviceName(
                            readThread,
                            deviceNameAndAddress
                        )
                    }
                }.onFailure {
                    PurpleLogger.current.d(TAG, "finishContent system exception:${it.message}")
                }
            }

            ContentType.APPSETS_SHARE_SYSTEM_TRANSFER_REQUEST -> {
                val json = takeByteArrayContent()?.decodeToString() ?: return
                runCatching {
                    p2pOneThread.onTransferRequest(
                        readThread,
                        gson.fromJson(json, TransferRequest::class.java)
                    )
                }.onFailure {
                    PurpleLogger.current.d(
                        TAG,
                        "finishContent transfer request exception:${it.message}"
                    )
                }
            }

            ContentType.APPSETS_SHARE_SYSTEM_TRANSFER_RESPONSE -> {
                val json = takeByteArrayContent()?.decodeToString() ?: return
                runCatching {
                    p2pOneThread.onTransferResponse(
                        gson.fromJson(json, TransferResponse::class.java)
                    )
                }.onFailure {
                    PurpleLogger.current.d(
                        TAG,
                        "finishContent transfer response exception:${it.message}"
                    )
                }
            }

            ContentType.APPSETS_SHARE_SYSTEM -> {
                val message = takeByteArrayContent()?.decodeToString() ?: return
                PurpleLogger.current.d(TAG, "finishContent share system message:$message")
            }

            ContentType.APPLICATION_TEXT -> {
                val bytes = takeByteArrayContent() ?: return
                val stringContent = DataContent.StringContent(
                    content = bytes.decodeToString(),
                    clientInfo = remoteClientInfo,
                    id = frameUuid
                )
                contentReceivedListener?.onContentReceived(stringContent)
            }
        }
        PurpleLogger.current.d(
            TAG,
            "finishContent, type:$contentType, time spend:" +
                    "${(System.currentTimeMillis() - startTimeMills) / 1000f}s"
        )
    }

    private fun finishFileContent(combiner: ContentCombiner) {
        val content = combiner.content
        if (content !is DataContent.FileContent) {
            return
        }
        runCatching {
            (content.out as? BufferedOutputStream)?.flush()
            (content.out as? BufferedOutputStream)?.close()
        }.onFailure {
            PurpleLogger.current.d(
                TAG,
                "finishFileContent, close file exception:${it.message}"
            )
        }
        content.out = null

        val crc = crc32
        val actualChecksum = crc?.value?.toInt() ?: 0
        // checksum == 0 from a v2 sender means "not pre-computed" (large file),
        // so there is nothing to verify in that case.
        val checksumMismatch = frameVersion >= 2 &&
                crc != null &&
                expectedChecksum != 0 &&
                actualChecksum != expectedChecksum
        if (checksumMismatch) {
            val key = resumeKey
            if (resumeState != null) {
                transferStateStore.discard(key)
            } else {
                pendingFile?.let { runCatching { it.delete() } }
            }
            resumeState = null
            pendingFile = null
            throw IOException(
                "checksum mismatch for $frameUuid, expected:$expectedChecksum actual:$actualChecksum"
            )
        }

        if (resumeState != null) {
            val finalFile = transferStateStore.complete(
                key = resumeKey,
                fallbackName = combiner.contentHeader[HEADER_FILE_NAME]?.toString() ?: frameUuid
            )
            resumeState = null
            pendingFile = null
            if (finalFile == null) {
                throw IOException("can not finalize resumed file: $resumeKey")
            }
            val receivedContent = DataContent.FileContent(
                file = finalFile,
                out = null,
                clientInfo = remoteClientInfo,
                id = frameUuid
            )
            contentReceivedListener?.onContentReceived(receivedContent)
        } else {
            pendingFile = null
            content.clientInfo = remoteClientInfo
            contentReceivedListener?.onContentReceived(content)
        }
    }

    private fun takeByteArrayContent(): ByteArray? {
        val bytes = byteArrayBuffer?.toByteArray() ?: return null
        byteArrayBuffer = null
        return bytes
    }

    private fun abortContent(e: Exception) {
        val combiner = contentCombiner
        if (combiner?.content is DataContent.FileContent) {
            runCatching {
                (combiner.content as? DataContent.FileContent)?.out?.close()
            }
            (combiner.content as? DataContent.FileContent)?.out = null
            if (resumeState != null) {
                // Keep the partial file so the next connection can resume it.
                PurpleLogger.current.d(
                    TAG,
                    "abortContent, keep partial ${resumeState?.partFile} for resume"
                )
            } else {
                val file = pendingFile
                if (file != null && file.exists()) {
                    runCatching { file.delete() }
                        .onFailure {
                            PurpleLogger.current.d(
                                TAG,
                                "abortContent, delete partial file exception:${it.message}"
                            )
                        }
                }
            }
        }
        resumeState = null
        pendingFile = null
        byteArrayBuffer = null
        // ReadThread reports this exception to the listener.
        PurpleLogger.current.d(TAG, "abortContent, exception:${e.message}")
    }

    private fun reportProgress() {
        val combiner = contentCombiner ?: return
        val contentType = combiner.contentHeader[HEADER_CONTENT_TYPE]?.toString() ?: ""
        if (SYSTEM_CONTENT_TYPES.contains(contentType)) {
            return
        }
        val progressListener = progressListener ?: return
        val current = if (frameVersion >= 2) {
            resumeOffset + readLength
        } else {
            readLength
        }
        if (!progressThrottle.shouldReport(current, progressTotal)) {
            return
        }
        val dataProgressInfo = DataProgressInfoPool.obtainById(frameUuid)
        dataProgressInfo.name = combiner.contentHeader[HEADER_FILE_NAME]?.toString() ?: ""
        dataProgressInfo.total = progressTotal
        dataProgressInfo.current = current
        progressListener.onProgress(dataProgressInfo)
    }

    private fun reportProgressFinish() {
        if (progressTotal <= 0) {
            return
        }
        val combiner = contentCombiner ?: return
        val contentType = combiner.contentHeader[HEADER_CONTENT_TYPE]?.toString() ?: ""
        if (SYSTEM_CONTENT_TYPES.contains(contentType)) {
            return
        }
        val progressListener = progressListener ?: return
        val dataProgressInfo = DataProgressInfoPool.obtainById(frameUuid)
        dataProgressInfo.total = progressTotal
        dataProgressInfo.current = progressTotal
        progressListener.onProgress(dataProgressInfo)
    }

    private fun readFixedString(byteArray: ByteArray, startIndex: Int, length: Int): String {
        val bytes = readBytes(byteArray, startIndex, length)
        val end = lastNoneZeroPositionInBytes(bytes) ?: return ""
        return bytes.decodeToString(0, end)
    }

    private fun readBytes(byteArray: ByteArray, startIndex: Int, length: Int): ByteArray {
        val destBytes = ByteArray(length)
        System.arraycopy(byteArray, startIndex, destBytes, 0, length)
        return destBytes
    }

    private fun lastNoneZeroPositionInBytes(byteArray: ByteArray): Int? {
        for (i in byteArray.indices.reversed()) {
            if (byteArray[i].toInt() != 0) {
                return i + 1
            }
        }
        return null
    }

    override fun close() {
        PurpleLogger.current.d(TAG, "close")
        runCatching { inputStream.close() }
            .onFailure {
                PurpleLogger.current.d(TAG, "close, exception:${it.message}")
            }
    }
}
