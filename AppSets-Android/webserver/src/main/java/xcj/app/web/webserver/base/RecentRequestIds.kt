package xcj.app.web.webserver.base

import xcj.app.starter.android.util.PurpleLogger
import java.io.File

/**
 * Small LRU set of recently processed request/content ids.
 *
 * HTTP clients retry failed uploads. Sharing this set between the multipart
 * decoder (which saves uploaded files) and the service layer lets a retried
 * upload be discarded before it creates a duplicate file on disk. Entries are
 * persisted next to the shared files so an app restart does not defeat the
 * retry protection.
 */
object RecentRequestIds {
    private const val TAG = "RecentRequestIds"
    private const val MAX_SIZE = 256
    private const val FILE_NAME = ".share_recent_ids.txt"
    private const val MAX_AGE_MS = 24L * 60 * 60 * 1000

    private val ids: LinkedHashMap<String, Long> =
        object : LinkedHashMap<String, Long>(16, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<String, Long>?,
            ): Boolean {
                return size > MAX_SIZE
            }
        }

    private var storageDir: String? = null
    private var storageFile: File? = null

    /**
     * Points the id set at [dir]. Safe to call on every request; loading only
     * happens when the directory changes.
     */
    fun initialize(dir: String?) {
        if (dir.isNullOrEmpty()) {
            return
        }
        synchronized(ids) {
            if (storageDir == dir) {
                return
            }
            storageDir = dir
            storageFile = File(dir, FILE_NAME)
            ids.clear()
            loadLocked()
        }
    }

    private fun loadLocked() {
        val file = storageFile ?: return
        if (!file.exists()) {
            return
        }
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        runCatching {
            file.readLines().forEach { line ->
                if (line.isBlank()) {
                    return@forEach
                }
                val separator = line.lastIndexOf('|')
                val id = if (separator >= 0) line.substring(0, separator) else line
                val timestamp = if (separator >= 0) {
                    line.substring(separator + 1).toLongOrNull() ?: 0L
                } else {
                    0L
                }
                if (id.isNotBlank() && timestamp >= cutoff) {
                    ids[id] = timestamp
                }
            }
        }.onFailure {
            PurpleLogger.current.d(TAG, "load failed:${it.message}")
        }
    }

    private fun persistLocked() {
        val file = storageFile ?: return
        runCatching {
            file.parentFile?.mkdirs()
            val content = ids.entries.joinToString("\n") { "${it.key}|${it.value}" }
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(content)
            if (!tmp.renameTo(file)) {
                file.writeText(content)
                tmp.delete()
            }
        }.onFailure {
            PurpleLogger.current.d(TAG, "persist failed:${it.message}")
        }
    }

    fun contains(id: String?): Boolean {
        if (id.isNullOrEmpty()) {
            return false
        }
        synchronized(ids) {
            return ids.containsKey(id)
        }
    }

    /** @return true when [id] was not seen before. */
    fun mark(id: String?): Boolean {
        if (id.isNullOrEmpty()) {
            return true
        }
        synchronized(ids) {
            if (ids.containsKey(id)) {
                return false
            }
            ids[id] = System.currentTimeMillis()
            persistLocked()
            return true
        }
    }

    fun unmark(id: String?) {
        if (id.isNullOrEmpty()) {
            return
        }
        synchronized(ids) {
            if (ids.remove(id) != null) {
                persistLocked()
            }
        }
    }

    fun clear() {
        synchronized(ids) {
            ids.clear()
            runCatching { storageFile?.delete() }
        }
    }
}
