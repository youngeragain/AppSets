package xcj.app.main.model.redis

import xcj.app.main.model.req.LoginParams
import java.util.Calendar

class TokenInRedisWrapper(
    var createTime: Long,
    var expireAt: Long,
    var lastToken: String?,
    var canMultiOnline: Boolean?,
    val loginParams: LoginParams?,
    /**
     * 稳定设备标识。老数据可能为 null，由 TokenHelper 从 loginParams 兜底计算。
     */
    var deviceId: String? = null,
    /**
     * 最近一次有效请求时间。0 表示老数据，按 createTime 处理。
     */
    var lastSeenAt: Long = 0L,
    var lastIp: String? = null,
    var userAgent: String? = null
) {
    val isExpire: Boolean
        get() {
            return Calendar.getInstance().time.time > expireAt
        }

    fun isIdleExpired(idleTimeoutMillis: Long, now: Long = System.currentTimeMillis()): Boolean {
        if (idleTimeoutMillis <= 0) {
            return false
        }
        val last = if (lastSeenAt > 0) lastSeenAt else createTime
        return now - last > idleTimeoutMillis
    }
}
