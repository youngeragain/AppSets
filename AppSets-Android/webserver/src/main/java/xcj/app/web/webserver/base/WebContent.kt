package xcj.app.web.webserver.base

import xcj.app.starter.util.ContentType

/**
 * A raw response body that is meant to be consumed by a browser.
 *
 * Normal controller return values are serialized as JSON (or treated as a file
 * download). [WebContent] lets a controller return HTML/CSS/JavaScript/plain
 * text and choose the entity headers by itself, which is required for pages
 * such as the share web console.
 */
class WebContent(
    val bytes: ByteArray,
    val contentType: String = ContentType.TEXT_HTML,
    val charset: String? = "UTF-8",
    val statusCode: Int = 200,
    val headers: Map<String, String> = emptyMap(),
) {
    constructor(
        text: String,
        contentType: String = ContentType.TEXT_HTML,
        charset: String? = "UTF-8",
        statusCode: Int = 200,
        headers: Map<String, String> = emptyMap(),
    ) : this(
        text.toByteArray(Charsets.UTF_8),
        contentType,
        charset,
        statusCode,
        headers
    )

    companion object {
        fun html(
            html: String,
            headers: Map<String, String> = emptyMap(),
            statusCode: Int = 200
        ): WebContent {
            return WebContent(
                text = html,
                contentType = ContentType.TEXT_HTML,
                charset = "UTF-8",
                statusCode = statusCode,
                headers = headers
            )
        }

        fun redirect(location: String, statusCode: Int = 302): WebContent {
            return WebContent(
                bytes = ByteArray(0),
                contentType = ContentType.TEXT_PLAIN,
                charset = null,
                statusCode = statusCode,
                headers = mapOf(
                    "Location" to location,
                    "Cache-Control" to "no-store"
                )
            )
        }
    }
}