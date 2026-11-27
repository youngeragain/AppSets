package xcj.app.web.webserver.base

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * In-memory route registry and request statistics for the HTTP servers.
 *
 * The web console uses this to list every registered controller endpoint and
 * to show which endpoints have received requests. It is intentionally small:
 * the data is diagnostic UI state, not business data, and is reset when the
 * app process exits.
 */
data class ApiRouteStatus(
    val path: String,
    val methods: List<String>,
    val controller: String,
    val requestCount: Long,
    val lastRequestAt: Long,
    val lastRemoteHost: String?,
    val lastMethod: String?,
)

object ApiRequestMonitor {

    private class RouteMeta(
        val path: String,
        val methods: List<String>,
        val controller: String,
    )

    private class RouteStats {
        val count = AtomicLong(0)

        @Volatile
        var lastRequestAt: Long = 0L

        @Volatile
        var lastRemoteHost: String? = null

        @Volatile
        var lastMethod: String? = null
    }

    private val routes = ConcurrentHashMap<String, RouteMeta>()
    private val stats = ConcurrentHashMap<String, RouteStats>()

    fun register(path: String, methods: List<String>, controller: String) {
        if (path.isEmpty() || path == "/" || path.startsWith("/ui")) {
            // UI/monitoring routes are not part of the business API list.
            return
        }
        routes.putIfAbsent(
            path,
            RouteMeta(
                path = path,
                methods = methods.distinct().sorted(),
                controller = controller.ifEmpty { "Other" }
            )
        )
        stats.putIfAbsent(path, RouteStats())
    }

    fun onRequest(path: String, method: String, remoteHost: String?) {
        val routeStats = stats[path] ?: return
        routeStats.count.incrementAndGet()
        routeStats.lastRequestAt = System.currentTimeMillis()
        routeStats.lastRemoteHost = remoteHost
        routeStats.lastMethod = method
    }

    fun snapshot(): List<ApiRouteStatus> {
        return routes.values
            .sortedWith(compareBy({ it.controller }, { it.path }))
            .map { meta ->
                val routeStats = stats[meta.path] ?: RouteStats()
                ApiRouteStatus(
                    path = meta.path,
                    methods = meta.methods,
                    controller = meta.controller,
                    requestCount = routeStats.count.get(),
                    lastRequestAt = routeStats.lastRequestAt,
                    lastRemoteHost = routeStats.lastRemoteHost,
                    lastMethod = routeStats.lastMethod
                )
            }
    }
}
