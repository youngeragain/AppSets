package xcj.app.web.webserver.base

import java.util.UUID

/**
 * Shared progress records, keyed by transfer id.
 *
 * Progress is written from several read/write threads at once and used to grow
 * without limit (one entry per transferred file), so the pool is synchronized
 * and bounded. Old entries are evicted in least-recently-used order; callers
 * always receive a live object for the id they ask for.
 */
object DataProgressInfoPool {
    private const val MAX_POOL_SIZE = 64

    //key is UUID
    private val pool: LinkedHashMap<String, DataProgressInfo> =
        object : LinkedHashMap<String, DataProgressInfo>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DataProgressInfo>?): Boolean {
                return size > MAX_POOL_SIZE
            }
        }

    fun obtain(): DataProgressInfo {
        synchronized(pool) {
            val firstKey = pool.keys.firstOrNull()
            if (firstKey != null) {
                return pool[firstKey] ?: DataProgressInfo(firstKey, null)
            }
        }
        return obtainById(UUID.randomUUID().toString())
    }

    fun obtainById(uuid: String): DataProgressInfo {
        synchronized(pool) {
            pool[uuid]?.let { return it }
            val new = DataProgressInfo(uuid, null)
            pool[uuid] = new
            return new
        }
    }

    fun makeStart(uuid: String): DataProgressInfo {
        return obtainById(uuid).apply {
            total = 1
            current = 0
        }
    }

    fun makeEnd(uuid: String): DataProgressInfo {
        return obtainById(uuid).apply {
            total = 1
            current = 1
        }
    }

    fun clear() {
        synchronized(pool) {
            pool.clear()
        }
    }
}
