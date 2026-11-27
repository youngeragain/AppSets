package xcj.app.main.service.extra_feature

import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service
import xcj.app.ApiDesignCode
import xcj.app.DesignResponse
import xcj.app.main.model.req.TimeMessage

@Service
class StatelessTimeMessageServiceImpl(
    stringRedisTemplate: StringRedisTemplate
) {
    companion object {
        private const val TAG = "StatelessTimeMessageServiceImpl"
        private const val KEY_TIME_MESSAGE = "TIME_MESSAGES"
    }

    private val zSetOps = stringRedisTemplate.opsForZSet()

    fun addTimeMessage(timeMessage: TimeMessage): DesignResponse<Boolean> {
        val content = timeMessage.content.trim()
        if (content.isEmpty() || content.length > 500) {
            return DesignResponse(code = ApiDesignCode.ERROR_CODE_INVALID_PARAMS, info = "Message length is invalid!", data = false)
        }
        val addResult = zSetOps.add(KEY_TIME_MESSAGE, content, System.currentTimeMillis().toDouble())
        return if (addResult == true) {
            DesignResponse(data = true)
        } else {
            DesignResponse(code = ApiDesignCode.ERROR_CODE_FATAL, data = false)
        }
    }

    fun getStatelessTimeMessage(): DesignResponse<String?> {
        val randomMember = zSetOps.randomMember(KEY_TIME_MESSAGE)
        return DesignResponse(data = randomMember)
    }
}