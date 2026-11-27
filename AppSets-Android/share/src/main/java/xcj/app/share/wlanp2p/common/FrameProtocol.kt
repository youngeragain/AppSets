package xcj.app.share.wlanp2p.common

import xcj.app.starter.util.ByteUtil

/**
 * Wire format used by the WLAN P2P share channel.
 *
 * Every transfer is one frame:
 *
 * ```
 * | header payload size (4) | content length (8) | header payload (601) | content (content length) |
 * ```
 *
 * The header payload itself is fixed size:
 *
 * ```
 * | uuid (40) | content type (36) | file name (512) | content length (8) | chunked (1) | chunk count (4) |
 * ```
 *
 * Both sides must agree on these numbers, so keep them in one place and never
 * write a longer value than the fixed slot: a longer file name used to shift the
 * whole frame and desynchronize the reader.
 */
internal object FrameProtocol {
    const val UUID_SIZE = 40
    const val CONTENT_TYPE_SIZE = 36
    const val FILE_NAME_SIZE = 512
    const val CONTENT_LENGTH_SIZE = 8
    const val CHUNKED_SIZE = 1
    const val CHUNK_COUNT_SIZE = 4

    const val HEADER_PAYLOAD_SIZE =
        UUID_SIZE + CONTENT_TYPE_SIZE + FILE_NAME_SIZE +
                CONTENT_LENGTH_SIZE + CHUNKED_SIZE + CHUNK_COUNT_SIZE

    const val FRAME_PREFIX_SIZE = 4 + 8

    /**
     * Protocol v2 extends the v1 header with resume metadata and a checksum.
     * The first 601 bytes keep the v1 layout, so older peers (which ignore the
     * extra bytes) can still read the frame, while new peers detect v2 by the
     * header payload size.
     */
    const val PROTOCOL_VERSION = 2
    const val RESUME_KEY_SIZE = 40
    const val HEADER_CHECKSUM_SIZE = 4
    const val HEADER_RESUME_OFFSET_SIZE = 8

    const val V2_RESUME_OFFSET_OFFSET = HEADER_PAYLOAD_SIZE
    const val V2_CHECKSUM_OFFSET = V2_RESUME_OFFSET_OFFSET + HEADER_RESUME_OFFSET_SIZE
    const val V2_RESUME_KEY_OFFSET = V2_CHECKSUM_OFFSET + HEADER_CHECKSUM_SIZE
    const val V2_HEADER_PAYLOAD_SIZE = V2_RESUME_KEY_OFFSET + RESUME_KEY_SIZE

    /** A malformed peer must not be able to allocate an unbounded header buffer. */
    const val MAX_HEADER_PAYLOAD_SIZE = 64 * 1024

    const val TRANSFER_BUFFER_SIZE = 64 * 1024

    const val HEADER_UUID_OFFSET = 0
    const val HEADER_CONTENT_TYPE_OFFSET = HEADER_UUID_OFFSET + UUID_SIZE
    const val HEADER_FILE_NAME_OFFSET = HEADER_CONTENT_TYPE_OFFSET + CONTENT_TYPE_SIZE
    const val HEADER_CONTENT_LENGTH_OFFSET = HEADER_FILE_NAME_OFFSET + FILE_NAME_SIZE
    const val HEADER_CHUNKED_OFFSET = HEADER_CONTENT_LENGTH_OFFSET + CONTENT_LENGTH_SIZE
    const val HEADER_CHUNK_COUNT_OFFSET = HEADER_CHUNKED_OFFSET + CHUNKED_SIZE

    /**
     * Encodes [value] into exactly [size] bytes.
     *
     * Longer values are truncated on a UTF-8 character boundary and padded with
     * zero bytes, which is what the reader expects for every fixed slot.
     */
    fun fixedUtf8(value: String?, size: Int): ByteArray {
        val result = ByteArray(size)
        if (value.isNullOrEmpty()) {
            return result
        }
        val bytes = value.toByteArray(Charsets.UTF_8)
        val count = if (bytes.size <= size) bytes.size else safeUtf8End(bytes, size)
        System.arraycopy(bytes, 0, result, 0, count)
        return result
    }

    private fun safeUtf8End(bytes: ByteArray, limit: Int): Int {
        var end = limit
        while (end > 0 && (bytes[end].toInt() and 0xC0) == 0x80) {
            end--
        }
        return end
    }

    fun encodeHeaderPayload(
        uuid: String,
        contentType: String,
        fileName: String?,
        contentLength: Long,
        isContentChunked: Boolean,
        chunkCount: Int,
    ): ByteArray {
        require(contentLength >= 0L) { "contentLength must not be negative: $contentLength" }
        val payload = ByteArray(HEADER_PAYLOAD_SIZE)
        var offset = 0

        fun put(bytes: ByteArray) {
            System.arraycopy(bytes, 0, payload, offset, bytes.size)
            offset += bytes.size
        }

        put(fixedUtf8(uuid, UUID_SIZE))
        put(fixedUtf8(contentType, CONTENT_TYPE_SIZE))
        put(fixedUtf8(fileName, FILE_NAME_SIZE))
        put(ByteUtil.longToByteArray(contentLength))
        put(byteArrayOf(if (isContentChunked) 1 else 0))
        put(ByteUtil.intToByteArray(chunkCount))
        check(offset == HEADER_PAYLOAD_SIZE) { "header payload size mismatch: $offset" }
        return payload
    }

    /** Builds the complete frame prefix + header payload that precedes the content bytes. */
    fun encodeStartFrame(
        uuid: String,
        contentType: String,
        fileName: String?,
        contentLength: Long,
        isContentChunked: Boolean,
        chunkCount: Int,
    ): ByteArray {
        val headerPayload = encodeHeaderPayload(
            uuid,
            contentType,
            fileName,
            contentLength,
            isContentChunked,
            chunkCount
        )
        return encodeFrame(headerPayload, contentLength)
    }

    /**
     * v2 frame used for files that may be resumed. [contentLength] is the size
     * of this segment only; [resumeOffset] is where it starts inside the whole
     * file and [checksum] is the CRC32 of the bytes that follow the header.
     */
    fun encodeStartFrameV2(
        uuid: String,
        contentType: String,
        fileName: String?,
        contentLength: Long,
        chunkCount: Int,
        resumeOffset: Long,
        checksum: Int,
        resumeKey: String?,
    ): ByteArray {
        require(contentLength >= 0L) { "contentLength must not be negative: $contentLength" }
        require(resumeOffset >= 0L) { "resumeOffset must not be negative: $resumeOffset" }
        val v1Payload = encodeHeaderPayload(
            uuid,
            contentType,
            fileName,
            contentLength,
            true,
            chunkCount
        )
        val payload = ByteArray(V2_HEADER_PAYLOAD_SIZE)
        System.arraycopy(v1Payload, 0, payload, 0, v1Payload.size)
        System.arraycopy(
            ByteUtil.longToByteArray(resumeOffset),
            0,
            payload,
            V2_RESUME_OFFSET_OFFSET,
            HEADER_RESUME_OFFSET_SIZE
        )
        System.arraycopy(
            ByteUtil.intToByteArray(checksum),
            0,
            payload,
            V2_CHECKSUM_OFFSET,
            HEADER_CHECKSUM_SIZE
        )
        System.arraycopy(
            fixedUtf8(resumeKey, RESUME_KEY_SIZE),
            0,
            payload,
            V2_RESUME_KEY_OFFSET,
            RESUME_KEY_SIZE
        )
        return encodeFrame(payload, contentLength)
    }

    private fun encodeFrame(headerPayload: ByteArray, contentLength: Long): ByteArray {
        val frame = ByteArray(FRAME_PREFIX_SIZE + headerPayload.size)
        System.arraycopy(
            ByteUtil.intToByteArray(headerPayload.size),
            0,
            frame,
            0,
            4
        )
        System.arraycopy(
            ByteUtil.longToByteArray(contentLength),
            0,
            frame,
            4,
            CONTENT_LENGTH_SIZE
        )
        System.arraycopy(
            headerPayload,
            0,
            frame,
            FRAME_PREFIX_SIZE,
            headerPayload.size
        )
        return frame
    }
}
