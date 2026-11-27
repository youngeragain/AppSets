package xcj.app.main.controller

import com.google.gson.Gson
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.script.DefaultRedisScript
import org.springframework.web.bind.annotation.*
import xcj.app.ApiDesignKeys
import xcj.app.ApiDesignPermission
import xcj.app.ApiDesignCode
import xcj.app.DesignResponse
import xcj.app.main.model.common.StringBody
import xcj.app.main.model.req.DeviceInfo
import xcj.app.main.model.req.LoginParams
import xcj.app.main.dao.mysql.UserDao
import xcj.app.main.service.UserDeviceService
import xcj.app.main.util.TokenHelper
import xcj.app.util.PurpleLogger
import java.time.Duration
import java.util.*

/**
 * 扫码登录（二维码）状态机。
 *
 * Redis 结构（每个 providerId）：
 * - Hash `qr:code:{providerId}`：code / state / info / providerInfo / scannerUid / scannerInfo / extra
 * - String `qr:ticket:{providerId}`：确认后生成的一次性登录 token
 *
 * 状态：
 * - 0 new：PC 生成二维码
 * - 1 scanned：已登录手机扫码，等待确认
 * - 2 confirmed：手机确认，PC 轮询 state 可一次性取出 token
 *
 * 安全约束：
 * - scan / confirm 必须携带登录 token；
 * - confirm 只能由扫码者本人完成；
 * - state 必须同时匹配 providerId + code；
 * - token 通过 GETDEL 一次性取出，避免被重复使用。
 */
@RestController
class QRCodeController(
    private val redisTemplate: StringRedisTemplate,
    private val tokenHelper: TokenHelper,
    private val userDao: UserDao,
    private val userDeviceService: UserDeviceService,
    @Value("\${appsets.qrcode.ttl-seconds:90}") private val qrCodeTtlSeconds: Long
) {

    companion object {
        private const val TAG = "QRCodeController"
        private const val KEY_PREFIX = "qr:code:"
        private const val TICKET_PREFIX = "qr:ticket:"
        private const val STATE_NEW = "0"
        private const val STATE_SCANNED = "1"
        private const val STATE_CONFIRMED = "2"
        private const val MAX_PROVIDER_INFO_LENGTH = 4096
    }

    private val gson = Gson()
    private val hashOps = redisTemplate.opsForHash<String, String>()
    private val valueOps = redisTemplate.opsForValue()

    private val compareAndSetStateScript = DefaultRedisScript(
        """
        local state = redis.call('HGET', KEYS[1], 'state')
        if not state then return -1 end
        if state ~= ARGV[1] then return 0 end
        redis.call('HSET', KEYS[1], 'state', ARGV[2])
        return 1
        """.trimIndent(),
        Long::class.java
    )

    @PostMapping("/login/qrcode_code/gen")
    fun generateQRCodeCode(
        @RequestParam(name = "providerId", required = false) providerId: String? = null,
        @RequestParam(name = "force", required = false) force: Boolean = false,
        @RequestParam(name = "expireTimes", required = false) expireTimes: Long? = null,
        @RequestBody providerInfo: StringBody
    ): DesignResponse<Map<String, String>> {
        if (providerInfo.content.length > MAX_PROVIDER_INFO_LENGTH) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "providerInfo is too large!")
        }
        if (!force && !providerId.isNullOrBlank()) {
            val existing = findQrCode(providerId)
            if (existing != null) {
                return DesignResponse(
                    data = mapOf(
                        "providerId" to providerId,
                        "code" to existing["code"].orEmpty(),
                        "state" to existing["state"].orEmpty()
                    )
                )
            }
        }
        val newProviderId = UUID.randomUUID().toString()
        val code = newQrCode()
        val key = key(newProviderId)
        hashOps.putAll(
            key,
            mapOf(
                "code" to code,
                "state" to STATE_NEW,
                "info" to "new",
                "providerInfo" to providerInfo.content,
                "scannerUid" to "",
                "scannerInfo" to "",
                "extra" to ""
            )
        )
        redisTemplate.expire(key, Duration.ofSeconds(qrCodeTtlSeconds))
        PurpleLogger.current.d(TAG, "generateQRCodeCode, providerId:$newProviderId")
        return DesignResponse(
            data = mapOf(
                "providerId" to newProviderId,
                "code" to code,
                "state" to STATE_NEW
            )
        )
    }

    @GetMapping("/login/qrcode_code/state")
    fun qrCodeCodeStatus(
        @RequestParam(name = "providerId") providerId: String,
        @RequestParam(name = "code") qrCodeCode: String
    ): DesignResponse<Map<String, String?>> {
        val qrCode = findQrCode(providerId)
            ?: return DesignResponse(info = "not exist or expired!")
        if (qrCode["code"] != qrCodeCode) {
            return DesignResponse(info = "code not matched!")
        }
        val state = qrCode["state"].orEmpty()
        if (state == STATE_CONFIRMED) {
            // 一次性取出 token：GETDEL 保证同一个二维码只能登录一台设备一次。
            val token = valueOps.getAndDelete(TICKET_PREFIX + providerId)
                ?: return DesignResponse(info = "login is confirming, please retry!")
            redisTemplate.delete(key(providerId))
            return DesignResponse(
                data = mapOf(
                    "code" to qrCodeCode,
                    "state" to state,
                    "info" to "operated",
                    "token" to token
                )
            )
        }
        return DesignResponse(
            data = mapOf(
                "code" to qrCode["code"],
                "state" to state,
                "info" to qrCode["info"],
                "extra" to qrCode["extra"],
                "scannerInfo" to qrCode["scannerInfo"]
            )
        )
    }

    @ApiDesignPermission.LoginRequired
    @PostMapping("/login/qrcode_code/scan")
    fun scanQRCode(
        @RequestHeader(name = ApiDesignKeys.TOKEN_MD5) token: String,
        @RequestParam(name = "providerId") providerId: String,
        @RequestParam(name = "code") code: String,
        @RequestBody scannerInfo: StringBody
    ): DesignResponse<Map<String, String>> {
        val uid = tokenHelper.getUidByToken(token)
        val qrCode = findQrCode(providerId)
            ?: return DesignResponse(info = "not exist or expired!")
        if (qrCode["code"] != code) {
            return DesignResponse(info = "code not matched!")
        }
        if (scannerInfo.content.length > MAX_PROVIDER_INFO_LENGTH) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "scannerInfo is too large!")
        }
        val casResult = compareAndSetState(providerId, STATE_NEW, STATE_SCANNED)
        if (casResult != 1L) {
            return when (casResult) {
                -1L -> DesignResponse(info = "not exist or expired!")
                0L -> DesignResponse(info = "code is scanned or operated!")
                else -> DesignResponse(info = "scan failed!")
            }
        }
        hashOps.put(key(providerId), "scannerUid", uid)
        hashOps.put(key(providerId), "scannerInfo", scannerInfo.content)
        hashOps.put(key(providerId), "info", "scan_but_no_operation")
        return DesignResponse(
            data = mapOf(
                "code" to code,
                "state" to STATE_SCANNED,
                "providerInfo" to qrCode["providerInfo"].orEmpty()
            )
        )
    }

    @ApiDesignPermission.LoginRequired
    @PostMapping("/login/qrcode_code/confirm")
    fun confirmQRCode(
        @RequestHeader(name = ApiDesignKeys.TOKEN_MD5) token: String,
        @RequestParam(name = "providerId") providerId: String,
        @RequestParam(name = "code") code: String,
        @RequestBody confirmExtra: StringBody
    ): DesignResponse<Map<String, String>> {
        val uid = tokenHelper.getUidByToken(token)
        val qrCode = findQrCode(providerId)
            ?: return DesignResponse(info = "not exist or expired!")
        if (qrCode["code"] != code) {
            return DesignResponse(info = "code not matched!")
        }
        if (qrCode["scannerUid"] != uid) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FORBIDDEN, "Only the scanner can confirm this login!")
        }
        if (confirmExtra.content.length > MAX_PROVIDER_INFO_LENGTH) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "confirmExtra is too large!")
        }
        val user = userDao.getUserByUid(uid)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_ACCOUNT_DOES_NOT_EXIST, "User not found!")
        val casResult = compareAndSetState(providerId, STATE_SCANNED, STATE_CONFIRMED)
        if (casResult != 1L) {
            return when (casResult) {
                -1L -> DesignResponse(info = "not exist or expired!")
                0L -> DesignResponse(info = "code is not scanned or already operated!")
                else -> DesignResponse(info = "confirm failed!")
            }
        }
        val deviceInfo = parseDeviceInfo(qrCode["providerInfo"])
        val loginParams = LoginParams(
            account = user.account,
            password = null,
            signInDeviceInfo = deviceInfo,
            signInLocation = "qrcode"
        )
        val loginToken = tokenHelper.generateTokenAndSaveToRedis(
            uid,
            loginParams,
            user.canMultiOnline == 1
        )
        userDeviceService.recordLogin(uid, deviceInfo, null)
        // token 单独存为一次性票据，state 接口用 GETDEL 取走。
        valueOps.set(TICKET_PREFIX + providerId, loginToken, Duration.ofSeconds(qrCodeTtlSeconds))
        hashOps.put(key(providerId), "extra", confirmExtra.content)
        hashOps.put(key(providerId), "info", "operated")
        return DesignResponse(
            data = mapOf(
                "code" to code,
                "state" to STATE_CONFIRMED
            )
        )
    }

    private fun key(providerId: String): String = KEY_PREFIX + providerId

    private fun findQrCode(providerId: String): Map<String, String>? {
        val entries = hashOps.entries(key(providerId))
        return entries.takeIf { it.isNotEmpty() }
    }

    private fun compareAndSetState(providerId: String, from: String, to: String): Long {
        return redisTemplate.execute(
            compareAndSetStateScript,
            listOf(key(providerId)),
            from,
            to
        ) ?: -1L
    }

    private fun newQrCode(): String {
        return UUID.randomUUID().toString().replace("-", "").take(8).uppercase(Locale.ROOT)
    }

    private fun parseDeviceInfo(providerInfo: String?): DeviceInfo {
        if (!providerInfo.isNullOrBlank()) {
            val parsed = runCatching {
                gson.fromJson(providerInfo, DeviceInfo::class.java)
            }.getOrNull()
            if (parsed != null && !parsed.platform.isNullOrBlank()) {
                return parsed
            }
        }
        return DeviceInfo(
            platform = "qrcode",
            screenResolution = null,
            screenSize = null,
            version = null,
            vendor = null,
            model = null,
            modelCode = null,
            ip = null
        )
    }
}
