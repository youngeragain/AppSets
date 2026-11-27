package xcj.app.share.wlanp2p.stream

import android.content.Context
import android.net.Uri
import xcj.app.share.wlanp2p.base.DataHandleExceptionListener
import xcj.app.share.wlanp2p.base.WriteFunction
import xcj.app.share.wlanp2p.base.WriteMethod
import xcj.app.share.wlanp2p.common.FrameProtocol
import xcj.app.share.wlanp2p.common.ReadThread
import xcj.app.share.wlanp2p.common.WriteThread
import xcj.app.starter.android.util.FileUtil
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.util.ContentType
import xcj.app.web.webserver.base.DataProgressInfoPool
import xcj.app.web.webserver.base.ProgressThrottle
import xcj.app.web.webserver.interfaces.ProgressListener
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.Socket
import java.util.zip.CRC32

class StreamWriteMethod(
    socket: Socket,
    private val writeThread: WriteThread,
    private val progressListener: ProgressListener? = null,
    private val dataHandleExceptionListener: DataHandleExceptionListener? = null
) : WriteMethod {

    companion object {
        private const val TAG = "StreamWriteMethod"

        // Pre-computing the checksum means reading the source twice. For large
        // files the second pass costs more than the safety is worth on a local
        // Wi-Fi link; the receiver skips verification when checksum == 0.
        private const val CHECKSUM_PRECOMPUTE_MAX_BYTES = 64L * 1024 * 1024
    }

    private val outputStream: BufferedOutputStream =
        socket.outputStream.buffered(FrameProtocol.TRANSFER_BUFFER_SIZE)

    @Volatile
    private var closed = false

    private val progressThrottle = ProgressThrottle()
    private var progressUuid: String = ""

    private fun checkOpen() {
        if (closed) {
            throw IOException("share output stream is closed")
        }
    }

    override fun writeChunkStartBytes(
        uuid: String,
        contentType: String,
        fileName: String?,
        contentLength: Long,
        isContentChunked: Boolean,
        chunkCount: Int?
    ) {
        checkOpen()
        val frame = FrameProtocol.encodeStartFrame(
            uuid = uuid,
            contentType = contentType,
            fileName = fileName,
            contentLength = contentLength,
            isContentChunked = isContentChunked,
            chunkCount = chunkCount ?: 0
        )
        outputStream.write(frame)
    }

    private fun writeChunkStartBytesV2(
        uuid: String,
        contentType: String,
        fileName: String?,
        segmentLength: Long,
        chunkCount: Int,
        resumeOffset: Long,
        checksum: Int,
        resumeKey: String?,
    ) {
        checkOpen()
        val frame = FrameProtocol.encodeStartFrameV2(
            uuid = uuid,
            contentType = contentType,
            fileName = fileName,
            contentLength = segmentLength,
            chunkCount = chunkCount,
            resumeOffset = resumeOffset,
            checksum = checksum,
            resumeKey = resumeKey
        )
        outputStream.write(frame)
    }

    override fun writeChunkContentBytes(
        uuid: String,
        contentType: String,
        name: String?,
        totalLength: Long,
        writtenLength: Long,
        contentChunkBytes: ByteArray,
        startIndex: Int,
        length: Int
    ) {
        checkOpen()
        outputStream.write(contentChunkBytes, startIndex, length)
        if (!ReadThread.SYSTEM_CONTENT_TYPES.contains(contentType)) {
            val progressListener = progressListener
            if (progressListener != null) {
                if (progressUuid != uuid) {
                    progressUuid = uuid
                    progressThrottle.reset()
                }
                if (progressThrottle.shouldReport(writtenLength, totalLength)) {
                    val dataProgressInfo = DataProgressInfoPool.obtainById(uuid)
                    dataProgressInfo.name = name
                    dataProgressInfo.total = totalLength
                    dataProgressInfo.current = writtenLength
                    progressListener.onProgress(dataProgressInfo)
                }
            }
        }
    }

    override suspend fun writeUriContent(
        context: Context,
        uri: Uri,
        uuid: String,
        frameVersion: Int,
        resumeOffset: Long,
        resumeKey: String?,
    ) {
        val androidUriFile = FileUtil.parseUriToAndroidUriFile(context, uri)
        if (androidUriFile == null) {
            throw IOException("can not resolve uri: $uri")
        }
        val name = androidUriFile.displayName ?: uuid
        var size = androidUriFile.size
        var tempFile: File? = null
        if (size <= 0) {
            val statSize = runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
            }.getOrNull() ?: -1L
            if (statSize > 0) {
                size = statSize
            } else {
                // Some providers report no size (and no asset length). Copy to a
                // cache file so the frame can carry a real content length
                // instead of silently sending an empty payload.
                val copiedFile = File(context.cacheDir, "share_uri_$uuid.tmp")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    copiedFile.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IOException("openInputStream returned null for $uri")
                tempFile = copiedFile
                size = copiedFile.length()
            }
        }
        val resolvedTempFile = tempFile
        enqueueInputStreamWrite(
            name = name,
            size = size,
            uuid = uuid,
            cleanupFile = resolvedTempFile,
            frameVersion = frameVersion,
            resumeOffset = resumeOffset,
            resumeKey = resumeKey,
            // Reading a provider stream twice may download it twice when the
            // provider has no local file. Only pre-compute for local files or
            // for the cache copy made above.
            allowChecksumPrecompute = resolvedTempFile != null ||
                    androidUriFile.file != null,
            openStream = {
                if (resolvedTempFile != null) {
                    resolvedTempFile.inputStream()
                } else {
                    context.contentResolver.openInputStream(uri)
                        ?: throw IOException("openInputStream returned null for $uri")
                }
            }
        )
    }

    override suspend fun writeFileContent(
        file: File,
        uuid: String,
        frameVersion: Int,
        resumeOffset: Long,
        resumeKey: String?,
    ) {
        if (!file.canRead()) {
            throw IOException("file can not be read: ${file.name}")
        }
        enqueueInputStreamWrite(
            name = file.name,
            size = file.length(),
            uuid = uuid,
            cleanupFile = null,
            frameVersion = frameVersion,
            resumeOffset = resumeOffset,
            resumeKey = resumeKey,
            allowChecksumPrecompute = true,
            openStream = { file.inputStream() }
        )
    }

    override fun writeBytesContent(
        uuid: String,
        byteArray: ByteArray,
        contentType: String,
        fileName: String?,
        contentLength: Long,
        isContentChunked: Boolean,
        chunkCount: Int?,
    ) {
        checkOpen()
        writeChunkStartBytes(
            uuid,
            contentType,
            fileName,
            contentLength,
            isContentChunked,
            chunkCount
        )
        if (byteArray.isNotEmpty()) {
            writeChunkContentBytes(
                uuid,
                contentType,
                fileName,
                byteArray.size.toLong(),
                byteArray.size.toLong(),
                byteArray,
                0,
                byteArray.size
            )
        }
        outputStream.flush()
    }

    private fun enqueueInputStreamWrite(
        name: String,
        size: Long,
        uuid: String,
        cleanupFile: File?,
        frameVersion: Int,
        resumeOffset: Long,
        resumeKey: String?,
        allowChecksumPrecompute: Boolean,
        openStream: () -> InputStream,
    ) {
        if (size < 0) {
            throw IOException("unknown content length for $name")
        }
        if (frameVersion < 2 && size == 0L) {
            // Legacy readers mishandle zero-length frames and lose the frame
            // boundary, so do not send an empty file to an old peer.
            throw IOException("legacy peer does not support empty file: $name")
        }
        val effectiveOffset = if (frameVersion >= 2 && resumeOffset in 0..size) {
            resumeOffset
        } else {
            0L
        }
        val segmentLength = size - effectiveOffset
        // The checksum covers only the bytes in this frame (the tail when a
        // transfer is resumed), so the receiver can verify exactly what it
        // appended to its partial file.
        val checksum = if (frameVersion >= 2 &&
            segmentLength > 0 &&
            allowChecksumPrecompute &&
            segmentLength <= CHECKSUM_PRECOMPUTE_MAX_BYTES
        ) {
            computeChecksum(openStream, name, effectiveOffset, segmentLength)
        } else {
            0
        }

        // The stream is opened on the writer thread, so queued transfers never
        // hold a file descriptor and a failure is reported from a single place.
        val writeFunction = WriteFunction {
            var inputStream: InputStream? = null
            try {
                checkOpen()
                var bis: BufferedInputStream? = null
                if (segmentLength > 0) {
                    inputStream = openStream()
                    bis = if (inputStream is BufferedInputStream) {
                        inputStream
                    } else {
                        inputStream.buffered(FrameProtocol.TRANSFER_BUFFER_SIZE)
                    }
                    if (effectiveOffset > 0) {
                        skipFully(bis, effectiveOffset, name)
                    }
                }
                writeFromInputStream(
                    bis = bis,
                    uuid = uuid,
                    name = name,
                    totalSize = size,
                    resumeOffset = effectiveOffset,
                    segmentLength = segmentLength,
                    frameVersion = frameVersion,
                    resumeKey = resumeKey,
                    checksum = checksum
                )
            } finally {
                runCatching { inputStream?.close() }
                cleanupFile?.let { runCatching { it.delete() } }
            }
        }
        val queued = writeThread.writeWithFunction(writeFunction)
        if (!queued) {
            throw IOException("share writer is closed, payload dropped: $name")
        }
    }

    private fun computeChecksum(
        openStream: () -> InputStream,
        name: String,
        offset: Long,
        length: Long,
    ): Int {
        openStream().use { raw ->
            val bis = raw.buffered(FrameProtocol.TRANSFER_BUFFER_SIZE)
            if (offset > 0) {
                skipFully(bis, offset, name)
            }
            val crc = CRC32()
            val buffer = ByteArray(FrameProtocol.TRANSFER_BUFFER_SIZE)
            var remaining = length
            while (remaining > 0) {
                val read = bis.read(
                    buffer,
                    0,
                    minOf(buffer.size.toLong(), remaining).toInt()
                )
                if (read < 0) {
                    throw EOFException(
                        "stream [$name] ended while computing checksum, remaining:$remaining"
                    )
                }
                crc.update(buffer, 0, read)
                remaining -= read
            }
            return crc.value.toInt()
        }
    }

    private fun skipFully(inputStream: InputStream, offset: Long, name: String) {
        var remaining = offset
        while (remaining > 0) {
            val skipped = inputStream.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
                continue
            }
            if (inputStream.read() < 0) {
                throw EOFException("stream [$name] ended before resume offset:$offset")
            }
            remaining -= 1
        }
    }

    private fun writeFromInputStream(
        bis: BufferedInputStream?,
        uuid: String,
        name: String,
        totalSize: Long,
        resumeOffset: Long,
        segmentLength: Long,
        frameVersion: Int,
        resumeKey: String?,
        checksum: Int,
    ) {
        val contentType = ContentType.APPLICATION_FILE
        val bufferSize = FrameProtocol.TRANSFER_BUFFER_SIZE
        val fileBytesBuffer = ByteArray(bufferSize)
        var chunkCount = (segmentLength / bufferSize).toInt()
        if (segmentLength % bufferSize != 0L) {
            chunkCount += 1
        }
        val startTimeMills = System.currentTimeMillis()
        if (frameVersion >= 2) {
            writeChunkStartBytesV2(
                uuid = uuid,
                contentType = contentType,
                fileName = name,
                segmentLength = segmentLength,
                chunkCount = chunkCount,
                resumeOffset = resumeOffset,
                checksum = checksum,
                resumeKey = resumeKey
            )
        } else {
            writeChunkStartBytes(
                uuid,
                contentType,
                name,
                totalSize,
                true,
                chunkCount
            )
        }
        var writtenBytesSize = 0L
        while (writtenBytesSize < segmentLength) {
            val input = bis ?: throw IOException("missing input stream for $name")
            val toRead = minOf(bufferSize.toLong(), segmentLength - writtenBytesSize).toInt()
            val readCount = input.read(fileBytesBuffer, 0, toRead)
            if (readCount < 0) {
                break
            }
            if (readCount == 0) {
                continue
            }
            writeChunkContentBytes(
                uuid,
                contentType,
                name,
                totalSize,
                resumeOffset + writtenBytesSize + readCount,
                fileBytesBuffer,
                0,
                readCount
            )
            writtenBytesSize += readCount
        }
        outputStream.flush()
        if (writtenBytesSize != segmentLength) {
            throw IOException(
                "stream [$name] size mismatch, declared:$segmentLength written:$writtenBytesSize"
            )
        }
        PurpleLogger.current.d(
            TAG,
            "writeFromInputStream, write to bos finish, time spend:" +
                    "${(System.currentTimeMillis() - startTimeMills) / 1000f}s," +
                    " offset:$resumeOffset, bytesWriteSize:$writtenBytesSize"
        )
    }

    override fun close() {
        PurpleLogger.current.d(TAG, "close")
        if (closed) {
            return
        }
        closed = true
        runCatching { outputStream.flush() }
            .onFailure {
                PurpleLogger.current.d(TAG, "close, flush exception:${it.message}")
            }
        runCatching { outputStream.close() }
            .onFailure {
                PurpleLogger.current.d(TAG, "close, close exception:${it.message}")
            }
    }
}
