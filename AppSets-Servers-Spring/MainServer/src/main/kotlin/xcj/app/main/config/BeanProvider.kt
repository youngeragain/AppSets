package xcj.app.main.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.web.client.RestTemplate
import xcj.app.main.util.TokenHelper
import java.time.Duration

@Configuration(proxyBeanMethods = false)
class BeanProvider {

    companion object {
        private const val TAG = "BeanProvider"
    }

    @Bean
    fun tokenHelper(
        stringRedisTemplate: StringRedisTemplate,
        @Value("\${appsets.auth.jwt-secret}") jwtSecret: String,
        @Value("\${appsets.auth.token-ttl-days:30}") tokenTtlDays: Long,
        @Value("\${appsets.auth.token-grace-minutes:15}") tokenGraceMinutes: Long,
        @Value("\${appsets.auth.token-idle-days:7}") tokenIdleDays: Long,
        @Value("\${appsets.auth.refresh-token-days:30}") refreshTokenDays: Long
    ): TokenHelper {
        return TokenHelper(
            stringRedisTemplate = stringRedisTemplate,
            jwtSecret = jwtSecret,
            tokenTtl = Duration.ofDays(tokenTtlDays),
            tokenGrace = Duration.ofMinutes(tokenGraceMinutes),
            idleTimeout = Duration.ofDays(tokenIdleDays),
            refreshTtl = Duration.ofDays(refreshTokenDays)
        )
    }

    @Bean
    fun restTemplate(): RestTemplate {
        val restTemplate = RestTemplate()
        restTemplate.interceptors = listOf(RestTemplateLoggInterceptor())
        return restTemplate
    }
}
