@file:OptIn(ExperimentalEncodingApi::class)

package xcj.app.share.http.service

import android.content.Context
import android.webkit.MimeTypeMap
import xcj.app.share.base.ClientInfo
import xcj.app.share.base.DataContent
import xcj.app.share.http.HttpShareMethod
import xcj.app.share.http.base.HttpShareDevice
import xcj.app.share.http.common.DataContentReadableData
import xcj.app.share.http.common.PostFileHelper
import xcj.app.share.http.common.ShareWebPageProvider
import xcj.app.share.http.model.ContentInfo
import xcj.app.share.http.model.ContentInfoList
import xcj.app.share.http.model.WebShareContent
import xcj.app.share.http.model.WebShareContentList
import xcj.app.share.ui.compose.AppSetsShareActivity
import xcj.app.share.util.ShareSystem
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.foundation.http.DesignResponse
import xcj.app.starter.util.ContentType
import xcj.app.web.webserver.base.ApiRequestMonitor
import xcj.app.web.webserver.base.ApiRouteStatus
import xcj.app.web.webserver.base.ContentDownloadN
import xcj.app.web.webserver.base.ContentUploadN
import xcj.app.web.webserver.base.DataProgressInfoPool
import xcj.app.web.webserver.base.ReadableData
import xcj.app.web.webserver.base.RecentRequestIds
import xcj.app.web.webserver.base.WebContent
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.net.URLEncoder
import java.util.UUID
import kotlin.io.encoding.ExperimentalEncodingApi

class ShareServiceImpl : ShareService {

    companion object Companion {
        private const val TAG = "AppSetsShareServiceImpl"
    }

    private val postFileHelper = PostFileHelper()

    /**
     * HTTP clients retry failed uploads. [RecentRequestIds] is shared with the
     * multipart decoder, so a retried upload is dropped before it creates a
     * duplicate file, and a retried text message is answered with success.
     */
    private fun beginContent(contentId: String?): Boolean {
        return RecentRequestIds.mark(contentId)
    }

    private fun rollbackContent(contentId: String?) {
        RecentRequestIds.unmark(contentId)
    }

    override fun greeting(context: Context, clientHost: String): DesignResponse<String> {
        return DesignResponse(data = "Hello, AppSets Share!")
    }

    override fun ping(context: Context, clientHost: String): DesignResponse<String> {
        return DesignResponse(data = "pong")
    }

    override fun isNeedPin(context: Context, clientHost: String): DesignResponse<Boolean> {
        val shareMethod = getShareMethod(context)
        if (shareMethod == null) {
            return DesignResponse(data = false)
        }
        val clientInfo = ClientInfo(clientHost)
        val isNeedPin = shareMethod.isNeedPin(clientInfo)
        PurpleLogger.current.d(
            TAG,
            "isNeedPin, clientHost:$clientHost, isNeedPin:$isNeedPin"
        )
        return DesignResponse(data = isNeedPin)
    }

    override fun pair(
        context: Context,
        clientHost: String,
        pin: Int
    ): DesignResponse<Boolean> {
        val shareMethod = getShareMethod(context)
        if (shareMethod == null) {
            return DesignResponse(data = false)
        }
        val clientInfo = ClientInfo(clientHost)
        PurpleLogger.current.d(TAG, "pair, clientHost:$clientHost, pin:$pin")
        shareMethod.onClientRequestPair(pin, clientInfo)
        return DesignResponse(data = true)
    }

    override fun pairResponse(
        context: Context,
        clientHost: String,
        shareToken: String
    ): DesignResponse<Boolean> {
        val shareMethod = getShareMethod(context)
        if (shareMethod == null) {
            return DesignResponse(data = false)
        }
        PurpleLogger.current.d(
            TAG,
            "pairResponse, clientHost:$clientHost, shareToken:$shareToken"
        )
        val clientInfo = ClientInfo(clientHost)
        shareMethod.onSeverPairResponse(shareToken, clientInfo)
        return DesignResponse(data = true)
    }

    override fun prepareSend(
        context: Context,
        clientHost: String,
        shareToken: String,
        uri: String,
    ): DesignResponse<Boolean> {
        val shareMethod = getShareMethod(context)
        if (shareMethod == null) {
            return DesignResponse(data = false)
        }
        val clientInfo = ClientInfo(clientHost)
        PurpleLogger.current.d(
            TAG,
            "prepareSend, clientHost:$clientHost, shareToken:$shareToken, uri:$uri"
        )
        shareMethod.onClientPrepareSend(clientInfo, uri)
        return DesignResponse(data = true)
    }

    override fun prepareSendResponse(
        context: Context,
        clientHost: String,
        shareToken: String,
        isAccept: Boolean,
        preferDownloadSelf: Boolean,
    ): DesignResponse<Boolean> {
        val shareMethod = getShareMethod(context)
        if (shareMethod == null) {
            return DesignResponse(data = false)
        }
        val clientInfo = ClientInfo(clientHost)
        PurpleLogger.current.d(
            TAG,
            "prepareSendResponse, clientHost:$clientHost, shareToken:$shareToken"
        )
        shareMethod.onServerPrepareSendResponse(clientInfo, isAccept, preferDownloadSelf)
        return DesignResponse(data = true)
    }

    override fun postText(
        context: Context,
        clientHost: String,
        shareToken: String,
        text: String,
        contentId: String?,
    ): DesignResponse<Boolean> {
        val shareMethod = getShareMethod(context)
        if (shareMethod == null) {
            return DesignResponse(data = false)
        }
        RecentRequestIds.initialize(ShareSystem.getShareDirPath())
        if (!beginContent(contentId)) {
            PurpleLogger.current.d(
                TAG,
                "postText, duplicate contentId:$contentId, ignore retry"
            )
            return DesignResponse(data = true)
        }
        return try {
            val clientInfo = ClientInfo(clientHost)
            val progressId = contentId ?: UUID.randomUUID().toString()
            val dataProgressInfo = DataProgressInfoPool.obtainById(progressId)
            dataProgressInfo.name = text
            val textLength = text.length.toLong()
            dataProgressInfo.total = textLength
            dataProgressInfo.current = textLength
            PurpleLogger.current.d(
                TAG,
                "postText, clientHost:$clientHost, shareToken:$shareToken, text:$text"
            )
            shareMethod.dataReceivedProgressListener.onProgress(dataProgressInfo)
            shareMethod.onContentReceived(
                DataContent.StringContent(text, clientInfo, id = progressId)
            )
            DesignResponse(data = true)
        } catch (e: Exception) {
            rollbackContent(contentId)
            throw e
        }
    }

    override fun postFile(
        context: Context,
        clientHost: String,
        shareToken: String,
        contentUploadN: ContentUploadN,
        contentId: String?,
    ): DesignResponse<Boolean> {
        val shareMethod = getShareMethod(context)
        if (shareMethod == null) {
            return DesignResponse(data = false)
        }
        RecentRequestIds.initialize(ShareSystem.getShareDirPath())
        if (!beginContent(contentId)) {
            PurpleLogger.current.d(
                TAG,
                "postFile, duplicate contentId:$contentId, ignore retry"
            )
            return DesignResponse(data = true)
        }
        return try {
            val clientInfo = ClientInfo(clientHost)
            PurpleLogger.current.d(
                TAG,
                "postFile, clientHost:$clientHost, shareToken:$shareToken, fileUploadN:$contentUploadN"
            )
            val handleResult = postFileHelper.handleFile(
                context,
                shareMethod,
                clientInfo,
                contentUploadN,
                contentId
            )
            if (!handleResult) {
                rollbackContent(contentId)
            }
            DesignResponse(data = handleResult)
        } catch (e: Exception) {
            rollbackContent(contentId)
            throw e
        }
    }


    override fun postFileChunked(
        context: Context,
        clientHost: String,
        shareToken: String,
        fileId: String,
        chunkCount: Int,
        chunk: Int,
        contentUploadN: ContentUploadN
    ): DesignResponse<Boolean> {
        val shareMethod = getShareMethod(context)
        if (shareMethod == null) {
            return DesignResponse(data = false)
        }
        PurpleLogger.current.d(
            TAG,
            "postFileChunked, clientHost:$clientHost, shareToken:$shareToken, fileUploadN:${contentUploadN}"
        )
        val handleResult =
            postFileHelper.handleChunkedFile(context, fileId, chunkCount, chunk, contentUploadN)
        return DesignResponse(data = handleResult)
    }

    override fun getContent(
        context: Context,
        clientHost: String,
        shareToken: String,
        contentId: String
    ): DesignResponse<ContentDownloadN> {
        val shareMethod = getShareMethod(context)
        if (shareMethod == null) {
            return DesignResponse(data = null)
        }
        val dataContent = findContentForContentUri(shareMethod, contentId)
        if (dataContent == null) {
            return DesignResponse(data = null)
        }
        when (dataContent) {
            is DataContent.FileContent -> {
                val length = dataContent.file.length()
                val inputStream: InputStream = dataContent.file.inputStream()
                val readableData: ReadableData = DataContentReadableData(length, inputStream)
                val contentDownloadN =
                    ContentDownloadN(
                        dataContent.id,
                        dataContent.name,
                        readableData
                    )
                return DesignResponse(data = contentDownloadN)
            }

            is DataContent.UriContent -> {
                val inputStream: InputStream? =
                    context.applicationContext.contentResolver.openInputStream(dataContent.uri)
                if (inputStream == null) {
                    return DesignResponse(data = null)
                }

                val length = dataContent.androidUriFile?.size ?: 0
                val readableData: ReadableData = DataContentReadableData(length, inputStream)
                val contentDownloadN =
                    ContentDownloadN(
                        dataContent.id,
                        dataContent.name,
                        readableData
                    )
                return DesignResponse(data = contentDownloadN)

            }

            is DataContent.ByteArrayContent -> {
                val length = dataContent.bytes.size.toLong()
                val dataInputStream: InputStream = ByteArrayInputStream(dataContent.bytes)
                val readableData: ReadableData = DataContentReadableData(length, dataInputStream)
                val contentDownloadN =
                    ContentDownloadN(
                        dataContent.id,
                        dataContent.name,
                        readableData
                    )
                return DesignResponse(data = contentDownloadN)
            }

            else -> {
                return DesignResponse(data = null)
            }
        }
        return DesignResponse(data = null)
    }

    override fun getContentList(
        context: Context,
        clientHost: String,
        shareToken: String,
        uri: String
    ): DesignResponse<ContentInfoList> {
        val shareMethod = getShareMethod(context)
        if (shareMethod == null) {
            return DesignResponse(data = null)
        }
        val dataContentList = findContentListForContentUri(shareMethod, uri)
        if (dataContentList == null) {
            return DesignResponse(data = null)
        }
        val contentInfoList = dataContentList.mapNotNull {
            when (it) {
                is DataContent.UriContent -> {
                    ContentInfo(
                        it.id,
                        it.androidUriFile?.displayName ?: "",
                        it.androidUriFile?.size ?: 0,
                        ContentInfo.TYPE_URI
                    )
                }

                is DataContent.FileContent -> {
                    ContentInfo(it.id, it.file.name, it.file.length(), ContentInfo.TYPE_FILE)

                }

                is DataContent.StringContent -> {
                    ContentInfo(it.id, it.name, it.content.length.toLong(), ContentInfo.TYPE_STRING)
                }

                is DataContent.ByteArrayContent -> {
                    ContentInfo(it.id, it.name, it.bytes.size.toLong(), ContentInfo.TYPE_BYTES)
                }
            }
        }
        val contentInfoListWrapper =
            ContentInfoList(uri, dataContentList.size, contentInfoList).encode()
        return DesignResponse(data = contentInfoListWrapper)
    }

    private fun getShareMethod(context: Context): HttpShareMethod? {
        if (context !is AppSetsShareActivity) {
            return null
        }
        val shareMethod = context.getShareMethod()
        if (shareMethod !is HttpShareMethod) {
            return null
        }
        return shareMethod
    }

    private fun findContentForContentUri(
        shareMethod: HttpShareMethod,
        contentUri: String
    ): DataContent? {
        val dataContent = shareMethod.findContentForContentUri(contentUri)
        return dataContent
    }

    private fun findContentListForContentUri(
        shareMethod: HttpShareMethod,
        uri: String
    ): List<DataContent>? {
        val pendingSendFileList = shareMethod.getPendingSendContentList(uri)

        return pendingSendFileList
    }

    override fun exchangeDeviceInfo(
        context: Context,
        clientHost: String,
        device: HttpShareDevice
    ): DesignResponse<HttpShareDevice> {
        val shareMethod = getShareMethod(context)
        if (shareMethod == null) {
            return DesignResponse(data = null)
        }
        val currentDeviceInfo = shareMethod.exchangeDeviceInfo(device)
        return DesignResponse(data = currentDeviceInfo)
    }

    override fun getWebIndex(context: Context, clientHost: String): WebContent {
        PurpleLogger.current.d(TAG, "getWebIndex, clientHost:$clientHost")
        return ShareWebPageProvider.indexPage()
    }

    override fun getWebContentList(
        context: Context,
        clientHost: String,
        uri: String
    ): DesignResponse<WebShareContentList> {
        val shareMethod = getShareMethod(context)
        if (shareMethod == null) {
            return DesignResponse(code = 404, info = "Share server is not ready")
        }
        val dataContentList = shareMethod.getPendingSendContentList(uri)
        val items = dataContentList.mapNotNull { dataContent ->
            runCatching {
                makeWebShareContent(dataContent)
            }.onFailure {
                PurpleLogger.current.d(
                    TAG,
                    "getWebContentList, makeWebShareContent failed, id:${dataContent.id}, " +
                            "error:${it.message}"
                )
            }.getOrNull()
        }
        PurpleLogger.current.d(
            TAG,
            "getWebContentList, clientHost:$clientHost, uri:$uri, count:${items.size}"
        )
        return DesignResponse(
            data = WebShareContentList(
                deviceName = currentDeviceName(shareMethod),
                uri = uri,
                count = items.size,
                items = items
            )
        )
    }

    override fun getWebContent(
        context: Context,
        clientHost: String,
        contentId: String,
        download: Boolean
    ): DesignResponse<ContentDownloadN> {
        val shareMethod = getShareMethod(context)
        if (shareMethod == null) {
            return DesignResponse(code = 404, info = "Share server is not ready")
        }
        val dataContent = shareMethod.findContentForContentUri(contentId)
        if (dataContent == null) {
            PurpleLogger.current.d(TAG, "getWebContent, content not found, id:$contentId")
            return DesignResponse(code = 404, info = "Content not found")
        }
        return try {
            when (dataContent) {
                is DataContent.StringContent -> {
                    val bytes = dataContent.content.toByteArray(Charsets.UTF_8)
                    DesignResponse(
                        data = ContentDownloadN(
                            id = dataContent.id,
                            name = "text-${dataContent.id.take(8)}.txt",
                            readableData = DataContentReadableData(
                                bytes.size.toLong(),
                                ByteArrayInputStream(bytes)
                            ),
                            contentType = if (download) {
                                ContentType.TEXT_PLAIN
                            } else {
                                "text/plain; charset=utf-8"
                            },
                            inline = !download
                        )
                    )
                }

                is DataContent.FileContent -> {
                    val name = dataContent.name.ifEmpty { dataContent.file.name }
                    DesignResponse(
                        data = ContentDownloadN(
                            id = dataContent.id,
                            name = name,
                            readableData = DataContentReadableData(
                                dataContent.file.length(),
                                dataContent.file.inputStream()
                            ),
                            contentType = guessMimeType(name),
                            inline = !download
                        )
                    )
                }

                is DataContent.UriContent -> {
                    val inputStream =
                        context.applicationContext.contentResolver
                            .openInputStream(dataContent.uri)
                    if (inputStream == null) {
                        return DesignResponse(code = 404, info = "Content is not readable")
                    }
                    val name = dataContent.androidUriFile?.displayName
                        ?: dataContent.name.ifEmpty { "shared-${dataContent.id.take(8)}" }
                    val declaredSize = dataContent.androidUriFile?.size ?: 0L
                    DesignResponse(
                        data = ContentDownloadN(
                            id = dataContent.id,
                            name = name,
                            readableData = DataContentReadableData(
                                if (declaredSize > 0) declaredSize else -1L,
                                inputStream
                            ),
                            contentType = guessMimeType(name),
                            inline = !download
                        )
                    )
                }

                is DataContent.ByteArrayContent -> {
                    val bytes = dataContent.bytes
                    DesignResponse(
                        data = ContentDownloadN(
                            id = dataContent.id,
                            name = dataContent.name.ifEmpty {
                                "shared-${dataContent.id.take(8)}.bin"
                            },
                            readableData = DataContentReadableData(
                                bytes.size.toLong(),
                                ByteArrayInputStream(bytes)
                            ),
                            contentType = ContentType.APPLICATION_OCTET_STREAM,
                            inline = !download
                        )
                    )
                }
            }
        } catch (e: Exception) {
            PurpleLogger.current.d(
                TAG,
                "getWebContent, id:$contentId, error:${e.message}"
            )
            DesignResponse(code = 500, info = e.message)
        }
    }

    override fun getWebText(
        context: Context,
        clientHost: String,
        contentId: String
    ): WebContent {
        val shareMethod = getShareMethod(context)
        if (shareMethod == null) {
            return ShareWebPageProvider.notFoundPage()
        }
        val dataContent = shareMethod.findContentForContentUri(contentId)
        if (dataContent !is DataContent.StringContent) {
            return ShareWebPageProvider.notFoundPage()
        }
        return ShareWebPageProvider.textPage(
            title = "文本内容",
            text = dataContent.content
        )
    }

    override fun getApiListPage(context: Context, clientHost: String): WebContent {
        PurpleLogger.current.d(TAG, "getApiListPage, clientHost:$clientHost")
        return ShareWebPageProvider.apiListPage()
    }

    override fun getApiListStatus(
        context: Context,
        clientHost: String
    ): DesignResponse<List<ApiRouteStatus>> {
        return DesignResponse(data = ApiRequestMonitor.snapshot())
    }

    private fun currentDeviceName(shareMethod: HttpShareMethod): String {
        val device = shareMethod.getCurrentShareDevice() ?: return "AppSets Share"
        return device.deviceName.nickName?.takeIf { it.isNotEmpty() }
            ?: device.deviceName.rawName.ifEmpty { "AppSets Share" }
    }

    private fun makeWebShareContent(dataContent: DataContent): WebShareContent {
        val encodedId = URLEncoder.encode(dataContent.id, "UTF-8")
        val inlineUrl = "/ui/content?id=$encodedId&download=false"
        val downloadUrl = "/ui/content?id=$encodedId&download=true"
        return when (dataContent) {
            is DataContent.StringContent -> {
                WebShareContent(
                    id = dataContent.id,
                    // The full text is sent as `text`; keep the title short so
                    // long messages do not appear twice in the JSON payload.
                    name = dataContent.content.take(80),
                    size = dataContent.content.toByteArray(Charsets.UTF_8).size.toLong(),
                    type = ContentInfo.TYPE_STRING,
                    mimeType = ContentType.TEXT_PLAIN,
                    text = dataContent.content,
                    inlineUrl = inlineUrl,
                    downloadUrl = downloadUrl
                )
            }

            is DataContent.FileContent -> {
                val name = dataContent.name.ifEmpty { dataContent.file.name }
                WebShareContent(
                    id = dataContent.id,
                    name = name,
                    size = dataContent.file.length(),
                    type = ContentInfo.TYPE_FILE,
                    mimeType = guessMimeType(name),
                    inlineUrl = inlineUrl,
                    downloadUrl = downloadUrl
                )
            }

            is DataContent.UriContent -> {
                val name = dataContent.androidUriFile?.displayName
                    ?: dataContent.name.ifEmpty { "shared-${dataContent.id.take(8)}" }
                WebShareContent(
                    id = dataContent.id,
                    name = name,
                    size = dataContent.androidUriFile?.size ?: 0L,
                    type = ContentInfo.TYPE_URI,
                    mimeType = guessMimeType(name),
                    inlineUrl = inlineUrl,
                    downloadUrl = downloadUrl
                )
            }

            is DataContent.ByteArrayContent -> {
                WebShareContent(
                    id = dataContent.id,
                    name = dataContent.name.ifEmpty {
                        "shared-${dataContent.id.take(8)}.bin"
                    },
                    size = dataContent.bytes.size.toLong(),
                    type = ContentInfo.TYPE_BYTES,
                    mimeType = ContentType.APPLICATION_OCTET_STREAM,
                    inlineUrl = inlineUrl,
                    downloadUrl = downloadUrl
                )
            }
        }
    }

    private fun guessMimeType(name: String): String {
        val extension = name.substringAfterLast('.', "").lowercase()
        if (extension.isEmpty()) {
            return ContentType.APPLICATION_OCTET_STREAM
        }
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: ContentType.APPLICATION_OCTET_STREAM
    }

}