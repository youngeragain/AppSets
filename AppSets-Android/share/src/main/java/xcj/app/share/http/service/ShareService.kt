package xcj.app.share.http.service

import android.content.Context
import xcj.app.share.http.base.HttpShareDevice
import xcj.app.share.http.model.ContentInfoList
import xcj.app.share.http.model.WebShareContentList
import xcj.app.starter.foundation.http.DesignResponse
import xcj.app.web.webserver.base.ApiRouteStatus
import xcj.app.web.webserver.base.ContentDownloadN
import xcj.app.web.webserver.base.ContentUploadN
import xcj.app.web.webserver.base.WebContent

interface ShareService {
    fun greeting(context: Context, clientHost: String): DesignResponse<String>

    fun ping(context: Context, clientHost: String): DesignResponse<String>

    fun isNeedPin(context: Context, clientHost: String): DesignResponse<Boolean>

    fun pair(
        context: Context,
        clientHost: String,
        pin: Int
    ): DesignResponse<Boolean>

    fun pairResponse(
        context: Context,
        clientHost: String,
        shareToken: String
    ): DesignResponse<Boolean>

    fun prepareSend(
        context: Context,
        clientHost: String,
        shareToken: String,
        uri: String
    ): DesignResponse<Boolean>

    fun prepareSendResponse(
        context: Context,
        clientHost: String,
        shareToken: String,
        isAccept: Boolean,
        preferDownloadSelf: Boolean,
    ): DesignResponse<Boolean>

    fun postText(
        context: Context,
        clientHost: String,
        shareToken: String,
        text: String,
        contentId: String?,
    ): DesignResponse<Boolean>

    fun postFile(
        context: Context,
        clientHost: String,
        shareToken: String,
        contentUploadN: ContentUploadN,
        contentId: String?,
    ): DesignResponse<Boolean>

    fun postFileChunked(
        context: Context,
        clientHost: String,
        shareToken: String,
        fileId: String,
        chunkCount: Int,
        chunk: Int,
        contentUploadN: ContentUploadN
    ): DesignResponse<Boolean>

    fun getContent(
        context: Context,
        clientHost: String,
        shareToken: String,
        contentId: String
    ): DesignResponse<ContentDownloadN>

    fun getContentList(
        context: Context,
        clientHost: String,
        shareToken: String,
        uri: String
    ): DesignResponse<ContentInfoList>

    fun exchangeDeviceInfo(
        context: Context,
        clientHost: String,
        device: HttpShareDevice
    ): DesignResponse<HttpShareDevice>

    // ---------------------------------------------------------------------
    // Browser-facing API. These routes are used by ShareWebController and do
    // not require the custom headers of the native share API.
    // ---------------------------------------------------------------------

    fun getWebIndex(context: Context, clientHost: String): WebContent

    fun getWebContentList(
        context: Context,
        clientHost: String,
        uri: String
    ): DesignResponse<WebShareContentList>

    fun getWebContent(
        context: Context,
        clientHost: String,
        contentId: String,
        download: Boolean
    ): DesignResponse<ContentDownloadN>

    fun getWebText(
        context: Context,
        clientHost: String,
        contentId: String
    ): WebContent

    fun getApiListPage(context: Context, clientHost: String): WebContent

    fun getApiListStatus(
        context: Context,
        clientHost: String
    ): DesignResponse<List<ApiRouteStatus>>
}
