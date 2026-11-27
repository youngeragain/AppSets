package xcj.app.main.util

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.interfaces.DecodedJWT
import com.google.gson.Gson
import org.springframework.data.redis.connection.DataType
import org.springframework.data.redis.core.ScanOptions
import org.springframework.data.redis.core.SetOperations
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.script.DefaultRedisScript
import xcj.app.ApiDesignCode
import xcj.app.ApiDesignPermissionException
import xcj.app.main.ktx.jsonStr
import xcj.app.main.model.redis.AuthTokenBundle
import xcj.app.main.model.redis.RefreshTokenData
import xcj.app.main.model.redis.TokenInRedisWrapper
import xcj.app.main.model.req.DeviceInfo
import xcj.app.main.model.req.LoginParams
import xcj.app.main.model.req.TokenTradeInParams
import xcj.app.util.PurpleLogger
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Duration
import java.util.*
import java.util.concurrent.TimeUnit

/**
 * Token 与会话的唯一入口。
 *
 * 会话模型：
 * - JWT 只保存 uid；真正的会话状态在 Redis。
 * - wrapper 中保存 deviceId、lastSeenAt，用于设备维度的撤销和空闲超时。
 * - 每个设备一个 Set：DEV:{uid}:{hash(deviceId)}，保存该设备的 token key。
 * - 登录/换新/撤销使用 Redis 短锁串行化，避免并发产生多个有效 token。
 *
 * Redis key：
 * - T{token}                 -> TokenInRedisWrapper JSON
 * - {uid}                    -> token key ZSet
 * - DEV:{uid}:{deviceHash}   -> token key Set
 * - auth:lock:{uid}          -> 登录/换新互斥锁
 */
class TokenHelper(
    private val stringRedisTemplate: StringRedisTemplate,
    private val jwtSecret: String,
    private val tokenTtl: Duration = Duration.ofDays(30),
    private val tokenGrace: Duration = Duration.ofMinutes(15),
    private val idleTimeout: Duration = Duration.ofDays(7),
    private val refreshTtl: Duration = Duration.ofDays(30)
) {
    companion object {
        private const val TAG = "TokenHelper"
        const val TOKEN_IN_REDIS_PREFIX = "T"
        private const val UID_KEY_PREFIX = "U"
        private const val DEVICE_TOKEN_PREFIX = "DEV:"
        private const val USER_LOCK_PREFIX = "auth:lock:"
        private const val REFRESH_PREFIX = "R:"
        private const val TOUCH_INTERVAL_MILLIS = 60_000L

        fun tokenKeyInRedis(token: String): String {
            return "$TOKEN_IN_REDIS_PREFIX$token"
        }

        fun unWrapperTokenKeyInRedis(tokenKey: String): String {
            return tokenKey.removePrefix(TOKEN_IN_REDIS_PREFIX)
        }
    }

    private val gson = Gson()
    private val valueOps = stringRedisTemplate.opsForValue()
    private val hashOps = stringRedisTemplate.opsForHash<String, String>()
    private val zSetOps = stringRedisTemplate.opsForZSet()
    private val setOps: SetOperations<String, String> = stringRedisTemplate.opsForSet()

    private val algorithm: Algorithm = Algorithm.HMAC256(jwtSecret)

    private val jwtVerifier: JWTVerifier by lazy {
        JWT.require(algorithm).build()
    }

    private val unlockScript = DefaultRedisScript(
        """
        if redis.call('GET', KEYS[1]) == ARGV[1] then
            return redis.call('DEL', KEYS[1])
        end
        return 0
        """.trimIndent(),
        Long::class.java
    )

    init {
        require(jwtSecret.length >= 32) {
            "appsets.auth.jwt-secret must be configured and at least 32 characters long!"
        }
    }

    /**
     * 稳定设备标识：
     * - 新客户端传 deviceId，直接使用；
     * - 老客户端没有 deviceId，用稳定字段生成指纹。
     */
    fun resolveDeviceId(deviceInfo: DeviceInfo?): String {
        val explicit = deviceInfo?.deviceId?.trim()
        if (!explicit.isNullOrEmpty()) {
            return explicit.take(64)
        }
        val fingerprint = listOf(
            deviceInfo?.platform.orEmpty(),
            deviceInfo?.vendor.orEmpty(),
            deviceInfo?.model.orEmpty(),
            deviceInfo?.modelCode.orEmpty()
        ).joinToString("|")
        return "fp_${sha256Hex(fingerprint).take(24)}"
    }

    fun generateTokenAndSaveToRedis(uid: String, loginParams: LoginParams, canMultiOnline: Boolean): String {
        return generateTokenAndSaveToRedis(uid, loginParams, canMultiOnline, tokenTtl)
    }

    fun generateTokenAndSaveToRedis(
        uid: String,
        loginParams: LoginParams,
        canMultiOnline: Boolean,
        accessTtl: Duration
    ): String {
        val now = Date()
        val expiresAt = Date(now.time + accessTtl.toMillis())
        val deviceId = resolveDeviceId(loginParams.signInDeviceInfo)
        val wrapper = TokenInRedisWrapper(
            createTime = now.time,
            expireAt = expiresAt.time,
            lastToken = null,
            canMultiOnline = canMultiOnline,
            loginParams = loginParams.copy(password = null, otpCode = null),
            deviceId = deviceId,
            lastSeenAt = now.time,
            lastIp = loginParams.signInDeviceInfo?.ip,
            userAgent = null
        )
        return withUserLock(uid) {
            generateTokenInternal(uid, wrapper, now, expiresAt, replacingToken = null)
        }
    }

    private fun generateTokenInternal(
        uid: String,
        tokenInRedisWrapper: TokenInRedisWrapper,
        genDate: Date,
        withExpiresAt: Date,
        replacingToken: String?
    ): String {
        tokenInRedisWrapper.loginParams
            ?: throw ApiDesignPermissionException("tokenInRedisWrapper.loginParams is null!")
        val deviceId = tokenInRedisWrapper.deviceId
            ?: resolveDeviceId(tokenInRedisWrapper.loginParams.signInDeviceInfo)
        tokenInRedisWrapper.deviceId = deviceId

        val token = JWT.create()
            .withPayload(mapOf("uid" to uid))
            .withIssuedAt(genDate)
            .withExpiresAt(withExpiresAt)
            .sign(algorithm)

        val newTokenKey = tokenKeyInRedis(token)
        val replacingTokenKey = replacingToken?.let(::tokenKeyInRedis)

        // 清理 zset 中已经失效的成员。
        val existingTokenKeys = zSetOps.range(uid, 0, -1)?.toMutableSet() ?: mutableSetOf()
        val staleTokenKeys = existingTokenKeys.filter { it != replacingTokenKey && !stringRedisTemplate.hasKey(it) }
        if (staleTokenKeys.isNotEmpty()) {
            zSetOps.remove(uid, *staleTokenKeys.toTypedArray())
            existingTokenKeys.removeAll(staleTokenKeys.toSet())
        }

        if (replacingTokenKey != null) {
            stringRedisTemplate.delete(replacingTokenKey)
            zSetOps.remove(uid, replacingTokenKey)
            existingTokenKeys.remove(replacingTokenKey)
        }

        // 单端登录：同设备或换设备都只保留最新会话。
        if (tokenInRedisWrapper.canMultiOnline != true && existingTokenKeys.isNotEmpty()) {
            val tokensToRevoke = existingTokenKeys.toList()
            revokeTokenKeys(uid, tokensToRevoke)
            existingTokenKeys.removeAll(tokensToRevoke.toSet())
        }

        val ttlMillis = (withExpiresAt.time - genDate.time) + tokenGrace.toMillis()
        valueOps.set(newTokenKey, tokenInRedisWrapper.jsonStr(gson), ttlMillis, TimeUnit.MILLISECONDS)
        zSetOps.add(uid, newTokenKey, genDate.time.toDouble())
        val deviceKey = deviceTokenKey(uid, deviceId)
        setOps.add(deviceKey, newTokenKey)
        stringRedisTemplate.expire(deviceKey, ttlMillis, TimeUnit.MILLISECONDS)
        stringRedisTemplate.expire(uid, ttlMillis, TimeUnit.MILLISECONDS)
        return token
    }

    private fun verifySignatureOnly(token: String): DecodedJWT {
        val decodedJWT = try {
            JWT.decode(token)
        } catch (e: Exception) {
            throw ApiDesignPermissionException(
                "Token is malformed!",
                ApiDesignCode.ERROR_CODE_TOKEN_INVALID
            )
        }
        try {
            algorithm.verify(decodedJWT)
        } catch (e: Exception) {
            throw ApiDesignPermissionException(
                "Token signature is invalid!",
                ApiDesignCode.ERROR_CODE_TOKEN_INVALID
            )
        }
        return decodedJWT
    }

    fun getUidByToken(token: String): String {
        val decodedJWT = verifySignatureOnly(token)
        val uidClaim = decodedJWT.getClaim("uid")
        if (uidClaim.isMissing || uidClaim.isNull) {
            throw ApiDesignPermissionException("Token has no uid claim!", ApiDesignCode.ERROR_CODE_TOKEN_INVALID)
        }
        val uidString = uidClaim.asString()
        if (uidString.isNullOrEmpty()) {
            throw ApiDesignPermissionException("Token uid claim is empty!", ApiDesignCode.ERROR_CODE_TOKEN_INVALID)
        }
        return uidString
    }

    fun verify(token: String): DecodedJWT = jwtVerifier.verify(token)

    fun getDeviceIdByToken(token: String): String? {
        val wrapper = getTokenInRedisWrapper(token) ?: return null
        return wrapper.deviceId ?: resolveDeviceId(wrapper.loginParams?.signInDeviceInfo)
    }

    fun isDeviceOnline(uid: String, deviceId: String): Boolean {
        val tokenKeys = setOps.members(deviceTokenKey(uid, deviceId)).orEmpty()
        return tokenKeys.any { stringRedisTemplate.hasKey(it) }
    }

    fun isIdleExpired(wrapper: TokenInRedisWrapper): Boolean {
        return wrapper.isIdleExpired(idleTimeout.toMillis())
    }

    /**
     * 对有效会话做节流后的 lastSeenAt 更新，避免每个请求都写 Redis。
     */
    fun touchToken(token: String) {
        val wrapper = getTokenInRedisWrapper(token) ?: return
        if (wrapper.isExpire || isIdleExpired(wrapper)) {
            return
        }
        val now = System.currentTimeMillis()
        val last = if (wrapper.lastSeenAt > 0) wrapper.lastSeenAt else wrapper.createTime
        if (now - last < TOUCH_INTERVAL_MILLIS) {
            return
        }
        wrapper.lastSeenAt = now
        val ttlMillis = (wrapper.expireAt - now).coerceAtLeast(0L) + tokenGrace.toMillis()
        valueOps.set(tokenKeyInRedis(token), wrapper.jsonStr(gson), ttlMillis, TimeUnit.MILLISECONDS)
    }

    fun deleteTokenInRedis(token: String) {
        val wrapper = getTokenInRedisWrapper(token)
        val uid = try {
            getUidByToken(token)
        } catch (e: Exception) {
            PurpleLogger.current.d(TAG, "deleteTokenInRedis, ignore invalid token:${e.message}")
            null
        }
        val tokenKey = tokenKeyInRedis(token)
        if (uid != null) {
            zSetOps.remove(uid, tokenKey)
            wrapper?.deviceId?.let { setOps.remove(deviceTokenKey(uid, it), tokenKey) }
        }
        stringRedisTemplate.delete(tokenKey)
    }

    fun deleteAllTokensOfUid(uid: String) {
        withUserLock(uid) {
            val zsetKeys = zSetOps.range(uid, 0, -1)?.toList().orEmpty()
            val deviceSetKeys = scanKeys("$DEVICE_TOKEN_PREFIX$uid:*")
            val deviceMembers = deviceSetKeys.flatMap { setOps.members(it).orEmpty() }
            val allKeys = (zsetKeys + deviceMembers).distinct()
            revokeTokenKeys(uid, allKeys)
            stringRedisTemplate.delete(uid)
            deviceSetKeys.forEach { stringRedisTemplate.delete(it) }
        }
    }

    /**
     * 为已经签发的 access token 追加 refresh token。
     */
    fun createTokenBundle(
        accessToken: String,
        uid: String,
        loginParams: LoginParams,
        canMultiOnline: Boolean,
        accessTtl: Duration = tokenTtl
    ): AuthTokenBundle {
        val now = System.currentTimeMillis()
        val refreshToken = createRefreshToken(uid, loginParams, canMultiOnline, now)
        return AuthTokenBundle(
            accessToken = accessToken,
            refreshToken = refreshToken,
            accessExpiresAt = now + accessTtl.toMillis(),
            refreshExpiresAt = now + refreshTtl.toMillis()
        )
    }

    /**
     * refresh token 一次性轮换：旧 refresh 立即失效。
     */
    fun refresh(refreshToken: String, accessTtl: Duration = tokenTtl): AuthTokenBundle {
        val oldKey = refreshKey(refreshToken)
        val json = valueOps.getAndDelete(oldKey)
            ?: throw ApiDesignPermissionException("Refresh token is invalid or already used!", ApiDesignCode.ERROR_CODE_TOKEN_INVALID)
        val data = runCatching { gson.fromJson(json, RefreshTokenData::class.java) }.getOrNull()
            ?: throw ApiDesignPermissionException("Refresh token payload is broken!", ApiDesignCode.ERROR_CODE_TOKEN_INVALID)
        val now = System.currentTimeMillis()
        if (data.expireAt < now) {
            throw ApiDesignPermissionException("Refresh token expired!", ApiDesignCode.ERROR_CODE_TOKEN_EXPIRED)
        }
        removeFromDeviceSets(data.uid, listOf(oldKey))
        val loginParams = LoginParams(
            account = data.account,
            password = null,
            signInDeviceInfo = data.deviceInfo,
            signInLocation = data.signInLocation,
            otpCode = null
        )
        val accessToken = generateTokenAndSaveToRedis(data.uid, loginParams, data.canMultiOnline, accessTtl)
        val newRefresh = createRefreshToken(data.uid, loginParams, data.canMultiOnline, now)
        return AuthTokenBundle(
            accessToken = accessToken,
            refreshToken = newRefresh,
            accessExpiresAt = now + accessTtl.toMillis(),
            refreshExpiresAt = now + refreshTtl.toMillis()
        )
    }

    fun revokeRefreshToken(refreshToken: String) {
        val key = refreshKey(refreshToken)
        val json = valueOps.get(key)
        if (json != null) {
            val data = runCatching { gson.fromJson(json, RefreshTokenData::class.java) }.getOrNull()
            data?.let { removeFromDeviceSets(it.uid, listOf(key)) }
        }
        valueOps.getAndDelete(key)
    }

    /**
     * 撤销某台设备的全部 token。
     */
    fun deleteTokensOfDevice(uid: String, deviceId: String) {
        withUserLock(uid) {
            val key = deviceTokenKey(uid, deviceId)
            val tokenKeys = setOps.members(key)?.toList().orEmpty()
            revokeTokenKeys(uid, tokenKeys)
            stringRedisTemplate.delete(key)
        }
    }

    fun tokenExistInRedis(token: String): Boolean {
        return stringRedisTemplate.hasKey(tokenKeyInRedis(token))
    }

    fun getTokenInRedisWrapper(token: String): TokenInRedisWrapper? {
        if (!tokenExistInRedis(token)) {
            return null
        }
        val wrapperJson = valueOps.get(tokenKeyInRedis(token)) ?: return null
        return try {
            gson.fromJson(wrapperJson, TokenInRedisWrapper::class.java)
        } catch (e: Exception) {
            PurpleLogger.current.d(TAG, "getTokenInRedisWrapper, broken wrapper, remove it")
            stringRedisTemplate.delete(tokenKeyInRedis(token))
            null
        }
    }

    fun countToken(): Int = scanKeys("$TOKEN_IN_REDIS_PREFIX*").size

    fun countNotExpireToken(): Int {
        return scanKeys("$TOKEN_IN_REDIS_PREFIX*").count { key ->
            getTokenInRedisWrapper(unWrapperTokenKeyInRedis(key))?.isExpire == false
        }
    }

    fun updateAllTokenInRedis() {
        val uids = scanKeys("$UID_KEY_PREFIX*")
        if (uids.isEmpty()) {
            return
        }
        val uidsToRemove = mutableListOf<String>()
        for (uid in uids) {
            if (stringRedisTemplate.type(uid) != DataType.ZSET) {
                continue
            }
            val tokensForUid = zSetOps.range(uid, 0, -1)
            if (tokensForUid.isNullOrEmpty()) {
                uidsToRemove.add(uid)
                continue
            }
            val stale = tokensForUid.filter { !stringRedisTemplate.hasKey(it) }
            if (stale.isNotEmpty()) {
                zSetOps.remove(uid, *stale.toTypedArray())
            }
        }
        if (uidsToRemove.isNotEmpty()) {
            stringRedisTemplate.delete(uidsToRemove)
        }
    }

    fun isTokenExpiredFlag(token: String): Boolean {
        return getTokenInRedisWrapper(token)?.isExpire == true
    }

    fun tokenTradeIn(token: String, tokenTradeInParams: TokenTradeInParams): String {
        val uid = getUidByToken(token)
        return withUserLock(uid) {
            val tokenInRedisWrapper = getTokenInRedisWrapper(token)
                ?: throw ApiDesignPermissionException(
                    "Token not exist when trade-in!",
                    ApiDesignCode.ERROR_CODE_TOKEN_NOT_FOUND
                )
            if (!tokenInRedisWrapper.isExpire) {
                throw ApiDesignPermissionException("Token not expired!", ApiDesignCode.ERROR_CODE_TOKEN_NOT_EXPIRED)
            }
            val loginParams = tokenInRedisWrapper.loginParams
                ?: throw ApiDesignPermissionException(
                    "The login information corresponding to the token does not exist [this is rare]!"
                )
            if (!tokenTradeInParams.compareToLoginParams(loginParams)) {
                throw ApiDesignPermissionException(
                    "The information does not correspond when changing a new token!",
                    ApiDesignCode.ERROR_CODE_TOKEN_TRADE_IN_MISMATCH
                )
            }
            val now = Date()
            val expiresAt = Date(now.time + tokenTtl.toMillis())
            val newWrapper = TokenInRedisWrapper(
                createTime = now.time,
                expireAt = expiresAt.time,
                lastToken = token,
                canMultiOnline = tokenInRedisWrapper.canMultiOnline,
                loginParams = loginParams,
                deviceId = tokenInRedisWrapper.deviceId ?: resolveDeviceId(loginParams.signInDeviceInfo),
                lastSeenAt = now.time,
                lastIp = tokenInRedisWrapper.lastIp,
                userAgent = tokenInRedisWrapper.userAgent
            )
            generateTokenInternal(uid, newWrapper, now, expiresAt, replacingToken = token)
        }
    }

    fun getTokenInRedisIsExistByUids(uids: List<String>): Map<String, Boolean> {
        return uids.associate { uid ->
            val tokens = zSetOps.range(uid, 0, -1)
            uid to (!tokens.isNullOrEmpty() && tokens.any { stringRedisTemplate.hasKey(it) })
        }
    }

    fun generateAppToken(publicKey: String, expiresAt: Date? = null): String {
        val privatePayload = mapOf("key" to publicKey)
        val builder = JWT.create().withPayload(privatePayload)
        if (expiresAt != null) {
            builder.withExpiresAt(expiresAt)
        }
        return builder.sign(algorithm)
    }

    fun verifyAppToken(appToken: String): String? {
        return try {
            val decoded = jwtVerifier.verify(appToken)
            decoded.getClaim("key").asString()?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            null
        }
    }

    fun hashOps(): org.springframework.data.redis.core.HashOperations<String, String, String> = hashOps

    private fun revokeTokenKeys(uid: String, tokenKeys: List<String>) {
        if (tokenKeys.isEmpty()) {
            return
        }
        stringRedisTemplate.delete(tokenKeys)
        zSetOps.remove(uid, *tokenKeys.toTypedArray())
        removeFromDeviceSets(uid, tokenKeys)
    }

    private fun removeFromDeviceSets(uid: String, tokenKeys: List<String>) {
        if (tokenKeys.isEmpty()) {
            return
        }
        scanKeys("$DEVICE_TOKEN_PREFIX$uid:*").forEach { setKey ->
            setOps.remove(setKey, *tokenKeys.toTypedArray())
        }
    }

    private fun deviceTokenKey(uid: String, deviceId: String): String {
        return "$DEVICE_TOKEN_PREFIX$uid:${sha256Hex(deviceId).take(32)}"
    }

    private fun refreshKey(refreshToken: String): String {
        return "$REFRESH_PREFIX${sha256Hex(refreshToken)}"
    }

    private fun createRefreshToken(
        uid: String,
        loginParams: LoginParams,
        canMultiOnline: Boolean,
        now: Long
    ): String {
        val raw = ByteArray(48).also { java.security.SecureRandom().nextBytes(it) }
        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw)
        val data = RefreshTokenData(
            uid = uid,
            account = loginParams.account.orEmpty(),
            deviceInfo = loginParams.signInDeviceInfo,
            signInLocation = loginParams.signInLocation,
            canMultiOnline = canMultiOnline,
            deviceId = resolveDeviceId(loginParams.signInDeviceInfo),
            createdAt = now,
            expireAt = now + refreshTtl.toMillis()
        )
        val key = refreshKey(token)
        valueOps.set(key, gson.toJson(data), refreshTtl.toMillis(), TimeUnit.MILLISECONDS)
        val deviceKey = deviceTokenKey(uid, data.deviceId)
        setOps.add(deviceKey, key)
        stringRedisTemplate.expire(deviceKey, refreshTtl.toMillis(), TimeUnit.MILLISECONDS)
        return token
    }

    private fun <T> withUserLock(uid: String, block: () -> T): T {
        val lockKey = "$USER_LOCK_PREFIX$uid"
        val lockValue = UUID.randomUUID().toString()
        var acquired = false
        for (i in 0 until 20) {
            val result = valueOps.setIfAbsent(lockKey, lockValue, 5, TimeUnit.SECONDS)
            if (result == true) {
                acquired = true
                break
            }
            Thread.sleep(25)
        }
        if (!acquired) {
            throw ApiDesignPermissionException(
                "Concurrent login operation, please retry later!",
                ApiDesignCode.ERROR_CODE_RATE_LIMITED
            )
        }
        return try {
            block()
        } finally {
            runCatching {
                stringRedisTemplate.execute(unlockScript, listOf(lockKey), lockValue)
            }
        }
    }

    private fun scanKeys(pattern: String): Set<String> {
        val keys = mutableSetOf<String>()
        val options = ScanOptions.scanOptions().match(pattern).count(1000).build()
        stringRedisTemplate.scan(options).use { cursor ->
            while (cursor.hasNext()) {
                keys.add(cursor.next())
            }
        }
        return keys
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
