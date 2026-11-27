package xcj.app.main

import jakarta.servlet.Filter
import jakarta.servlet.FilterChain
import jakarta.servlet.ServletRequest
import jakarta.servlet.ServletResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component

/**
 * CORS 处理。
 *
 * 旧实现同时返回 `Access-Control-Allow-Origin: *` 和 `Access-Control-Allow-Credentials: true`，
 * 浏览器会直接拒绝该组合，而且 `*` 对带 token 的接口没有实际安全收益。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class CorsFilter(
    @Value("\${appsets.cors.allowed-origins:*}") allowedOriginsConfig: String
) : Filter {

    companion object {
        private const val TAG = "CorsFilter"
    }

    private val allowedOrigins: List<String> = allowedOriginsConfig
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    override fun doFilter(request: ServletRequest, response: ServletResponse, chain: FilterChain) {
        if (request !is HttpServletRequest || response !is HttpServletResponse) {
            chain.doFilter(request, response)
            return
        }

        val origin = request.getHeader("Origin")
        if (origin != null) {
            val allowAll = allowedOrigins.contains("*")
            val originAllowed = allowAll || allowedOrigins.contains(origin)
            if (originAllowed) {
                // 回显具体 Origin，避免与 credentials 冲突。
                response.setHeader("Access-Control-Allow-Origin", origin)
                response.setHeader("Vary", "Origin")
                if (!allowAll) {
                    response.setHeader("Access-Control-Allow-Credentials", "true")
                }
            }
        }
        response.setHeader("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,PATCH,OPTIONS")
        response.setHeader("Access-Control-Allow-Headers", "Content-Type,Authorization,*")
        response.setHeader("Access-Control-Max-Age", "3600")

        if (request.method.equals("OPTIONS", ignoreCase = true)) {
            response.status = HttpServletResponse.SC_NO_CONTENT
            return
        }
        chain.doFilter(request, response)
    }
}
