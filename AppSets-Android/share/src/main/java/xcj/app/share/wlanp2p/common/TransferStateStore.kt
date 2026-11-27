package xcj.app.share.wlanp2p.common

import com.google.gson.Gson
import com.google.gson.JsonParser
import xcj.app.share.util.ShareSystem
import xcj.app.starter.android.util.PurpleLogger
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException

/**
 * Stores partially received files so an interrupted transfer can continue on a
 * later connection (even after an app restart).
 *
 * Each transfer is identified by a stable resume key computed by the sender
 * from the source (path + size + modified time / uri + size). The key maps to
 * `<shareDir>/.partial/<key>.part` plus a small JSON meta file holding the
 * expected total length. Nothing here is Android specific, which keeps it easy
 * to unit test.
 */
internal class TransferStateStore {

    companion object {
        private const val TAG = "TransferStateStore"
        private const val PARTIAL_DIR_NAME = ".partial"
        private const val META_SUFFIX = ".meta"
        private const val PART_SUFFIX = ".part"
    }

    data class Meta(
        val name: String,
        val totalLength: Long,
    )

    data class ResumeState(
        val key: String,
        val partFile: File,
        val offset: Long,
        val outputStream: BufferedOutputStream,
    )

    class ResumeMismatchException(message: String) : IOException(message)

    private val gson = Gson()

    private fun partialDir(): File {
        return File(ShareSystem.getShareDirPath(), PARTIAL_DIR_NAME)
    }

    private fun partFile(key: String): File {
        return File(partialDir(), "$key$PART_SUFFIX")
    }

    private fun metaFile(key: String): File {
        return File(partialDir(), "$key$META_SUFFIX")
    }

    private fun sanitizeKey(key: String): String {
        val cleaned = key.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
        return if (cleaned.isEmpty()) "unknown" else cleaned.take(FrameProtocol.RESUME_KEY_SIZE)
    }

    private fun readMeta(key: String): Meta? {
        val metaFile = metaFile(key)
        if (!metaFile.exists()) {
            return null
        }
        return runCatching {
            val json = JsonParser.parseString(metaFile.readText()).asJsonObject
            Meta(
                name = json.get("name")?.asString ?: "",
                totalLength = json.get("totalLength")?.asLong ?: 0L
            )
        }.onFailure {
            PurpleLogger.current.d(TAG, "readMeta, ${metaFile.name} invalid:${it.message}")
        }.getOrNull()
    }

    private fun writeMeta(key: String, meta: Meta) {
        val metaFile = metaFile(key)
        metaFile.parentFile?.mkdirs()
        metaFile.writeText(gson.toJson(meta))
    }

    /**
     * @return bytes already available for [key], or 0 when there is nothing to
     * resume (no partial file, size changed, stale meta...).
     */
    @Synchronized
    fun findOffset(key: String, name: String, totalLength: Long): Long {
        if (key.isEmpty() || totalLength <= 0) {
            return 0
        }
        val safeKey = sanitizeKey(key)
        val meta = readMeta(safeKey) ?: return 0
        val partFile = partFile(safeKey)
        if (!partFile.exists()) {
            cleanup(safeKey)
            return 0
        }
        if (meta.totalLength != totalLength) {
            PurpleLogger.current.d(
                TAG,
                "findOffset, size changed for $key (${meta.totalLength} -> $totalLength), drop partial"
            )
            cleanup(safeKey)
            return 0
        }
        val offset = partFile.length()
        if (offset <= 0 || offset > totalLength) {
            cleanup(safeKey)
            return 0
        }
        PurpleLogger.current.d(
            TAG,
            "findOffset, resume $key at $offset/$totalLength for ${meta.name}"
        )
        return offset
    }

    /**
     * Opens (or creates) the partial file for an incoming v2 file frame.
     *
     * @throws ResumeMismatchException when the sender starts at an offset that
     * does not match what this device has stored; the caller aborts the
     * connection and the file is transferred again from zero.
     */
    @Synchronized
    fun open(
        key: String,
        name: String,
        totalLength: Long,
        resumeOffset: Long,
    ): ResumeState {
        require(totalLength >= 0L) { "invalid totalLength: $totalLength" }
        val safeKey = sanitizeKey(key)
        val partFile = partFile(safeKey)
        if (resumeOffset == 0L) {
            cleanup(safeKey)
            partFile.parentFile?.mkdirs()
            writeMeta(safeKey, Meta(name = name, totalLength = totalLength))
            if (!partFile.exists() && !partFile.createNewFile()) {
                throw IOException("can not create partial file: $partFile")
            }
            return ResumeState(
                key = safeKey,
                partFile = partFile,
                offset = 0L,
                outputStream = partFile.outputStream().buffered(FrameProtocol.TRANSFER_BUFFER_SIZE)
            )
        }

        val meta = readMeta(safeKey)
            ?: throw ResumeMismatchException("no resume meta for $safeKey")
        if (meta.totalLength != totalLength) {
            cleanup(safeKey)
            throw ResumeMismatchException(
                "resume size mismatch for $safeKey, stored:${meta.totalLength}, offered:$totalLength"
            )
        }
        if (!partFile.exists() || partFile.length() != resumeOffset) {
            val storedLength = if (partFile.exists()) partFile.length() else -1L
            cleanup(safeKey)
            throw ResumeMismatchException(
                "resume offset mismatch for $safeKey, stored:$storedLength, offered:$resumeOffset"
            )
        }
        return ResumeState(
            key = safeKey,
            partFile = partFile,
            offset = resumeOffset,
            outputStream = java.io.FileOutputStream(partFile, true)
                .buffered(FrameProtocol.TRANSFER_BUFFER_SIZE)
        )
    }

    /**
     * Moves the completed partial file to its visible name and returns it.
     * The partial file is removed on success.
     */
    @Synchronized
    fun complete(key: String, fallbackName: String): File? {
        val safeKey = sanitizeKey(key)
        val partFile = partFile(safeKey)
        if (!partFile.exists()) {
            cleanup(safeKey)
            return null
        }
        val name = readMeta(safeKey)?.name?.ifEmpty { fallbackName } ?: fallbackName
        // Ask for an unused destination without creating it, then rename
        // atomically. If the destination appeared in the meantime, fall back to
        // a freshly reserved unique file and copy the content.
        val candidate = ShareSystem.makeFileIfNeeded(name, createFile = false)
        if (candidate == null) {
            PurpleLogger.current.d(TAG, "complete, can not reserve destination for ${name}")
            return null
        }
        var finalFile: File? = candidate
        var moved = runCatching { partFile.renameTo(candidate) }.getOrDefault(false)
        if (!moved) {
            val uniqueFile = ShareSystem.makeFileIfNeeded(name)
            if (uniqueFile == null) {
                PurpleLogger.current.d(
                    TAG,
                    "complete, move failed for $partFile -> $candidate"
                )
                return null
            }
            val copied = runCatching {
                partFile.inputStream().use { input ->
                    uniqueFile.outputStream().use { output -> input.copyTo(output) }
                }
                true
            }.getOrDefault(false)
            if (!copied) {
                PurpleLogger.current.d(
                    TAG,
                    "complete, copy failed for $partFile -> $uniqueFile"
                )
                return null
            }
            finalFile = uniqueFile
            partFile.delete()
            moved = true
        }
        if (!moved) {
            return null
        }
        cleanup(safeKey)
        PurpleLogger.current.d(TAG, "complete, $safeKey -> ${finalFile.name}")
        return finalFile
    }

    /** Drops the partial file, used when the checksum fails or data is stale. */
    @Synchronized
    fun discard(key: String) {
        cleanup(sanitizeKey(key))
    }

    /**
     * Removes abandoned partial transfers so interrupted uploads can not grow
     * the share directory forever. Called when the share page opens.
     */
    @Synchronized
    fun cleanupExpired(maxAgeMs: Long = 3L * 24 * 60 * 60 * 1000) {
        val dir = partialDir()
        val files = dir.listFiles() ?: return
        val cutoff = System.currentTimeMillis() - maxAgeMs
        files.forEach { file ->
            if (file.lastModified() < cutoff) {
                val key = file.name.substringBefore('.')
                PurpleLogger.current.d(TAG, "cleanupExpired, drop $key")
                cleanup(sanitizeKey(key))
            }
        }
    }

    private fun cleanup(safeKey: String) {
        runCatching { partFile(safeKey).delete() }
        runCatching { metaFile(safeKey).delete() }
        // Best effort: remove the directory when it became empty.
        runCatching {
            val dir = partialDir()
            if (dir.isDirectory && dir.list()?.isEmpty() == true) {
                dir.delete()
            }
        }
    }
}
