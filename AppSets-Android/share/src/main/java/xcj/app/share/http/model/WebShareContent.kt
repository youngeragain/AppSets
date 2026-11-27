package xcj.app.share.http.model

/**
 * Browser-friendly view of one shared [xcj.app.share.base.DataContent].
 *
 * [id] is the original [xcj.app.share.base.DataContent.id]. The browser never
 * sees the original model directly: it only gets URLs that can be opened
 * without the custom `share_token` / `content_id` headers used by the native
 * API.
 */
data class WebShareContent(
    val id: String,
    val name: String,
    val size: Long,
    val type: Int,
    val mimeType: String,
    val text: String? = null,
    val inlineUrl: String,
    val downloadUrl: String,
)

/**
 * Payload of `GET /ui/contents`.
 */
data class WebShareContentList(
    val deviceName: String,
    val uri: String,
    val count: Int,
    val items: List<WebShareContent>,
)
