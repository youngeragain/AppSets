package xcj.app.web.webserver.base

/**
 * A streamed response body.
 *
 * @param contentType entity content type. When null the handler falls back to
 *   `application/octet-stream` (the historical behaviour).
 * @param inline when true the browser may render the body in place instead of
 *   downloading it. Text/API clients keep the default attachment behaviour.
 */
data class ContentDownloadN(
    val id: String,
    val name: String,
    val readableData: ReadableData,
    val contentType: String? = null,
    val inline: Boolean = false,
)