package xcj.app.main.util

import org.springframework.data.redis.core.StringRedisTemplate
import xcj.app.util.PurpleLogger

class SimpleKeywordsVerifier(private val redisTemplate: StringRedisTemplate) : ContentChecker {

    companion object {
        private const val TAG = "SimpleKeywordsVerifier"
        private const val KEY = "Content_KeyWords_Of_Swearing"
    }

    override fun <I> check(input: I?): Boolean {
        PurpleLogger.current.d(TAG, "check")
        if (input !is String || input.isBlank()) {
            return true
        }
        val keywords = redisTemplate.opsForSet().members(KEY) ?: return true
        val content = input.lowercase()
        // 旧实现用 Set.contains(input) 比较“整段文本是否等于某个敏感词”，实际上永远拦不住。
        return keywords.none { keyword ->
            keyword.isNotBlank() && content.contains(keyword.lowercase())
        }
    }

    override fun <I, O> transform(input: I?): O? {
        return input as? O
    }
}
