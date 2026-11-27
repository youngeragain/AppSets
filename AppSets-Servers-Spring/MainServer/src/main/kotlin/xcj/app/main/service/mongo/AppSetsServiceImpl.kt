package xcj.app.main.service.mongo

import com.google.gson.Gson
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service
import xcj.app.ApiDesignCode
import xcj.app.DesignResponse
import xcj.app.main.dao.mongo.AppTokenDao
import xcj.app.main.model.common.AddAppSetsVersionForPlatformParams
import xcj.app.main.model.common.AppSetsVersionForPlatform
import xcj.app.main.model.common.UpdateCheckResult
import xcj.app.main.model.req.AddAppTokenParam
import xcj.app.main.model.req.GetAppTokenParam
import xcj.app.main.model.table.mongo.AppToken
import xcj.app.main.util.Helpers
import xcj.app.main.util.TokenHelper
import java.util.*

@Service
class AppSetsServiceImpl(
    private val appTokenDao: AppTokenDao,
    private val tokenHelper: TokenHelper,
    private val redisTemplate: StringRedisTemplate,
    @Value("\${appsets.auth.app-token-ttl-days:90}") private val appTokenTtlDays: Long
) : AppSetsService {

    private val gson = Gson()

    override fun getTokenAppSetsAppId(getAppTokenParams: GetAppTokenParam): DesignResponse<String?> {
        val storedToken = appTokenDao.getAppTokenByAppSetsAppId(getAppTokenParams.appSetsAppId)
            ?: return DesignResponse(code = ApiDesignCode.ERROR_CODE_FATAL, data = null)
        val now = System.currentTimeMillis()
        val notExpired = storedToken.expireAt == null || storedToken.expireAt > now
        val signatureValid = tokenHelper.verifyAppToken(storedToken.appToken) != null
        if (notExpired && signatureValid) {
            return DesignResponse(data = storedToken.appToken)
        }
        // 历史 token（随机密钥签名 / 无过期时间）或已过期 token：自动轮换。
        val expireAt = now + java.util.concurrent.TimeUnit.DAYS.toMillis(appTokenTtlDays)
        val newToken = tokenHelper.generateAppToken(
            getAppTokenParams.appSetsAppId,
            Date(expireAt)
        )
        appTokenDao.updateToken(
            storedToken.copy(
                appToken = newToken,
                createdAt = storedToken.createdAt ?: now,
                expireAt = expireAt
            )
        )
        return DesignResponse(data = newToken)
    }

    override fun createAppSetsId(addAppTokenParam: AddAppTokenParam): DesignResponse<String> {
        // 该接口已在 Controller 上限制为管理员；不再使用硬编码账号/口令。
        val appSetsAppId: String = Helpers.generateAppSetsAppId()
        val now = System.currentTimeMillis()
        val expireAt = now + java.util.concurrent.TimeUnit.DAYS.toMillis(appTokenTtlDays)
        val appToken = tokenHelper.generateAppToken(appSetsAppId, Date(expireAt))
        appTokenDao.addToken(
            AppToken(
                id = null,
                appSetsAppId = appSetsAppId,
                appToken = appToken,
                createdAt = now,
                expireAt = expireAt
            )
        )
        return DesignResponse(data = appSetsAppId)
    }

    override fun appsetsClientCheckUpdate(versionCode: Int, platform: String): DesignResponse<UpdateCheckResult?> {
        val opsForZSet = redisTemplate.opsForZSet()
        val keyOfPlatform = "AppSets-appclient-for-${platform}-versions"
        if (!redisTemplate.hasKey(keyOfPlatform)) {
            return DesignResponse()
        }
        val appsetsAppClientVersionsForPlatform = opsForZSet.range(keyOfPlatform, 0, Short.MAX_VALUE.toLong())
        if (appsetsAppClientVersionsForPlatform.isNullOrEmpty()) {
            return DesignResponse()
        }
        val addAppSetsVersionForPlatformParamsList = appsetsAppClientVersionsForPlatform.map {
            gson.fromJson(it, AppSetsVersionForPlatform::class.java)
        }.sortedByDescending { it.versionCode }
        val newestVersionForPlatform = addAppSetsVersionForPlatformParamsList.first()
        return if (versionCode > newestVersionForPlatform.versionCode) {
            DesignResponse()
        } else if (versionCode == newestVersionForPlatform.versionCode) {
            DesignResponse(
                data = UpdateCheckResult(
                    versionCode, versionCode,
                    newestVersionForPlatform.version, newestVersionForPlatform.updateChangesHtml,
                    newestVersionForPlatform.forceUpdate,
                    newestVersionForPlatform.downloadUrl,
                    newestVersionForPlatform.publishDateTime ?: "1970/01/01 00:00:00",
                    false
                )
            )
        } else {
            DesignResponse(
                data = UpdateCheckResult(
                    versionCode, newestVersionForPlatform.versionCode,
                    newestVersionForPlatform.version, newestVersionForPlatform.updateChangesHtml,
                    newestVersionForPlatform.forceUpdate, newestVersionForPlatform.downloadUrl,
                    newestVersionForPlatform.publishDateTime ?: "1970/01/01 00:00:00",
                    true
                )
            )
        }
    }

    override fun addAppSetsClientUpdate(addAppSetsClientUpdateParams: AddAppSetsVersionForPlatformParams): DesignResponse<Boolean> {
        val keyOfPlatform = "AppSets-appclient-for-${addAppSetsClientUpdateParams.platform}-versions"
        val opsForZSet = redisTemplate.opsForZSet()
        val isAddVersionExist = opsForZSet.range(keyOfPlatform, 0, Short.MAX_VALUE.toLong())?.map {
            gson.fromJson(it, AddAppSetsVersionForPlatformParams::class.java)
        }?.firstOrNull {
            it.versionCode == addAppSetsClientUpdateParams.versionCode
        } != null
        if (isAddVersionExist) {
            return DesignResponse(data = false, info = "A same version has been added!")
        }
        val appSetsVersionForPlatform = AppSetsVersionForPlatform.fromAddParams(addAppSetsClientUpdateParams)
        val appSetsVersionForPlatformJson = gson.toJson(appSetsVersionForPlatform)
        val addResult = opsForZSet.add(keyOfPlatform, appSetsVersionForPlatformJson, 0.0)
        return DesignResponse(data = addResult)
    }

    override fun getApplicationClientUpdateHistory(
        minVersionCode: Int?,
        platform: String
    ): DesignResponse<List<UpdateCheckResult>?> {
        val keyOfPlatform = "AppSets-appclient-for-${platform}-versions"
        val opsForZSet = redisTemplate.opsForZSet()
        val meetWithVersions = opsForZSet.range(keyOfPlatform, 0, Short.MAX_VALUE.toLong())?.map {
            gson.fromJson(it, AppSetsVersionForPlatform::class.java)
        }?.filter {
            if (minVersionCode != null) {
                it.versionCode >= minVersionCode
            } else
                true
        }?.map {
            UpdateCheckResult(
                it.versionCode, it.versionCode,
                it.version, it.updateChangesHtml,
                it.forceUpdate,
                it.downloadUrl,
                it.publishDateTime ?: "1970/01/01 00:00:00",
                false
            )
        }
        return DesignResponse(data = meetWithVersions)
    }

    override fun updateAppSetsClientUpdate(addAppSetsVersionForPlatformParams: AddAppSetsVersionForPlatformParams): DesignResponse<Boolean> {
        val keyOfPlatform = "AppSets-appclient-for-${addAppSetsVersionForPlatformParams.platform}-versions"
        val opsForZSet = redisTemplate.opsForZSet()
        val existingMembers = opsForZSet.range(keyOfPlatform, 0, -1).orEmpty()
        val existingMember = existingMembers.firstOrNull { member ->
            runCatching {
                gson.fromJson(member, AppSetsVersionForPlatform::class.java)?.versionCode
            }.getOrNull() == addAppSetsVersionForPlatformParams.versionCode
        }
        if (existingMember == null) {
            return DesignResponse(data = false, info = "no version founded when update!")
        }
        // 必须删除原始 member 字符串；重新序列化后的 JSON 可能与 Redis 中的 member 不一致。
        opsForZSet.remove(keyOfPlatform, existingMember)
        val appSetsVersionForPlatform = AppSetsVersionForPlatform.fromAddParams(addAppSetsVersionForPlatformParams)
        val appSetsVersionForPlatformJson = gson.toJson(appSetsVersionForPlatform)
        val addResult = opsForZSet.add(keyOfPlatform, appSetsVersionForPlatformJson, 0.0)
        return DesignResponse(data = addResult)
    }

    override fun getIMBrokerProperties(): DesignResponse<String?> {
        val str = redisTemplate.opsForValue().get(KEY_IM_BROKER_PROPERTIES)
        if (str.isNullOrEmpty()) {
            return DesignResponse()
        }
        val encoded = Base64.getEncoder().encodeToString(str.toByteArray())
        return DesignResponse(data = encoded)
    }

    companion object {
        private const val KEY_IM_BROKER_PROPERTIES = "im_broker_properties"
    }
}