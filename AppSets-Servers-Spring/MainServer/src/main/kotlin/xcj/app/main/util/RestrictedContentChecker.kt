package xcj.app.main.util

import org.springframework.data.redis.core.StringRedisTemplate
import xcj.app.util.PurpleLogger

class RestrictedContentChecker(
    private val redisTemplate: StringRedisTemplate
) : ContentChecker {

    companion object {
        private val TAG = "RestrictedContentChecker"
        private const val KEY = "Content_KeyWords_Of_X_18"
    }

    override fun <I> check(input: I?): Boolean {
        PurpleLogger.current.d(TAG, "check")
        if (input !is String || input.isBlank()) {
            return true
        }
        val keywords = redisTemplate.opsForSet().members(KEY) ?: return true
        val content = input.lowercase()
        return keywords.none { keyword ->
            keyword.isNotBlank() && content.contains(keyword.lowercase())
        }
    }

    override fun <I, O> transform(input: I?): O? {
        return input as? O
    }
}
