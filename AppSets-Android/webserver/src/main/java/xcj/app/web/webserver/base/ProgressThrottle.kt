package xcj.app.web.webserver.base

/**
 * Limits progress callbacks to a UI-friendly rate.
 *
 * Transfers produce a callback for every buffer (tens of thousands per file at
 * high speed). Each callback used to allocate/refresh a progress object and
 * launch a main-thread coroutine, which dominated the cost of small-buffer
 * transfers. Reporting at most every ~80ms keeps the UI smooth while still
 * sending a final callback.
 */
class ProgressThrottle(
    private val minIntervalMs: Long = 80L,
) {
    private var lastReportAtMs: Long = 0L
    private var lastCurrent: Long = -1L

    fun shouldReport(current: Long, total: Long): Boolean {
        if (total > 0 && current >= total) {
            lastCurrent = current
            lastReportAtMs = nowMs()
            return true
        }
        if (lastCurrent < 0 || current < lastCurrent) {
            // New transfer or a reset (resume offset changed).
            lastCurrent = current
            lastReportAtMs = nowMs()
            return true
        }
        val now = nowMs()
        if (now - lastReportAtMs >= minIntervalMs) {
            lastCurrent = current
            lastReportAtMs = now
            return true
        }
        return false
    }

    fun reset() {
        lastCurrent = -1L
        lastReportAtMs = 0L
    }

    private fun nowMs(): Long = System.nanoTime() / 1_000_000L
}
