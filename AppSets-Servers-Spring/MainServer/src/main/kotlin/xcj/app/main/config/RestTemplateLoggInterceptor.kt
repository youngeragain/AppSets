package xcj.app.main.config

import org.springframework.http.HttpRequest
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.http.client.ClientHttpResponse
import xcj.app.util.PurpleLogger

/**
 * 外部 HTTP 请求日志。
 *
 * 旧实现会把 Authorization、临时密钥、请求/响应 body 完整打印到日志。
 * 这里只保留排障必需的方法、URI、状态码、耗时和 body 长度。
 */
class RestTemplateLoggInterceptor : ClientHttpRequestInterceptor {

    companion object {
        private const val TAG = "RestTemplateLoggInterceptor"
        private const val MAX_URI_LENGTH = 512
    }

    override fun intercept(
        request: HttpRequest,
        body: ByteArray,
        execution: ClientHttpRequestExecution
    ): ClientHttpResponse {
        val start = System.currentTimeMillis()
        val safeUri = request.uri.toString().take(MAX_URI_LENGTH)
        PurpleLogger.current.d(
            TAG,
            "request: ${request.method.name()} $safeUri, bodyLength=${body.size}"
        )
        val response = execution.execute(request, body)
        val cost = System.currentTimeMillis() - start
        PurpleLogger.current.d(
            TAG,
            "response: ${request.method.name()} $safeUri, status=${response.statusCode.value()}, cost=${cost}ms"
        )
        return response
    }
}
