package xcj.app.share.http.controller

import android.content.Context
import xcj.app.share.http.model.WebShareContentList
import xcj.app.share.http.service.ShareService
import xcj.app.share.http.service.ShareServiceImpl
import xcj.app.starter.foundation.http.DesignResponse
import xcj.app.web.webserver.base.ApiRouteStatus
import xcj.app.web.webserver.base.ContentDownloadN
import xcj.app.web.webserver.base.WebContent
import xcj.app.web.webserver.interfaces.AndroidContext
import xcj.app.web.webserver.interfaces.Controller
import xcj.app.web.webserver.interfaces.HttpMethod
import xcj.app.web.webserver.interfaces.HttpQueryParam
import xcj.app.web.webserver.interfaces.RequestInfo
import xcj.app.web.webserver.interfaces.RequestMapping

/**
 * Browser-facing routes.
 *
 * The native share API uses custom headers (`share_token`, `content_id`) which
 * a browser cannot conveniently set when the user clicks a link. These routes
 * expose the same shared content through plain GET requests. All UI routes
 * live under `/ui`; `/` redirects to the canonical `/ui/index` page.
 */
@Controller
class ShareWebController {

    private val shareService: ShareService = ShareServiceImpl()

    @RequestMapping(path = "/", [HttpMethod.GET])
    fun root(): WebContent {
        return WebContent.redirect("/ui/index")
    }

    @RequestMapping(path = "/ui", [HttpMethod.GET])
    fun uiIndex(
        @AndroidContext(AndroidContext.TYPE_ACTIVITY) context: Context,
        @RequestInfo(what = RequestInfo.WHAT_REQUEST_REMOTE_HOST) clientHost: String,
    ): WebContent {
        return shareService.getWebIndex(context, clientHost)
    }

    @RequestMapping(path = "/ui/", [HttpMethod.GET])
    fun uiIndexWithSlash(
        @AndroidContext(AndroidContext.TYPE_ACTIVITY) context: Context,
        @RequestInfo(what = RequestInfo.WHAT_REQUEST_REMOTE_HOST) clientHost: String,
    ): WebContent {
        return shareService.getWebIndex(context, clientHost)
    }

    @RequestMapping(path = "/ui/index", [HttpMethod.GET])
    fun uiIndexPage(
        @AndroidContext(AndroidContext.TYPE_ACTIVITY) context: Context,
        @RequestInfo(what = RequestInfo.WHAT_REQUEST_REMOTE_HOST) clientHost: String,
    ): WebContent {
        return shareService.getWebIndex(context, clientHost)
    }

    @RequestMapping(path = "/ui/index.html", [HttpMethod.GET])
    fun uiIndexHtml(
        @AndroidContext(AndroidContext.TYPE_ACTIVITY) context: Context,
        @RequestInfo(what = RequestInfo.WHAT_REQUEST_REMOTE_HOST) clientHost: String,
    ): WebContent {
        return shareService.getWebIndex(context, clientHost)
    }

    @RequestMapping(path = "/ui/contents", [HttpMethod.GET])
    fun contents(
        @AndroidContext(AndroidContext.TYPE_ACTIVITY) context: Context,
        @RequestInfo(what = RequestInfo.WHAT_REQUEST_REMOTE_HOST) clientHost: String,
        @HttpQueryParam("uri") uri: String?,
    ): DesignResponse<WebShareContentList> {
        return shareService.getWebContentList(
            context,
            clientHost,
            uri?.takeIf { it.isNotEmpty() } ?: "/"
        )
    }

    /**
     * Raw content for the browser.
     *
     * `download=false` is used for `<img>`, `<video>` and `<audio>` tags so the
     * body is rendered in place; the default is an attachment download.
     */
    @RequestMapping(path = "/ui/content", [HttpMethod.GET])
    fun content(
        @AndroidContext(AndroidContext.TYPE_ACTIVITY) context: Context,
        @RequestInfo(what = RequestInfo.WHAT_REQUEST_REMOTE_HOST) clientHost: String,
        @HttpQueryParam("id") id: String?,
        @HttpQueryParam("download") download: String?,
    ): DesignResponse<ContentDownloadN> {
        val inline = download == "false"
        return shareService.getWebContent(
            context,
            clientHost,
            id.orEmpty(),
            download = !inline
        )
    }

    /**
     * Renders a text content as a standalone HTML page.
     */
    @RequestMapping(path = "/ui/apis", [HttpMethod.GET])
    fun apis(
        @AndroidContext(AndroidContext.TYPE_ACTIVITY) context: Context,
        @RequestInfo(what = RequestInfo.WHAT_REQUEST_REMOTE_HOST) clientHost: String,
    ): WebContent {
        return shareService.getApiListPage(context, clientHost)
    }

    @RequestMapping(path = "/ui/apis/status", [HttpMethod.GET])
    fun apisStatus(
        @AndroidContext(AndroidContext.TYPE_ACTIVITY) context: Context,
        @RequestInfo(what = RequestInfo.WHAT_REQUEST_REMOTE_HOST) clientHost: String,
    ): DesignResponse<List<ApiRouteStatus>> {
        return shareService.getApiListStatus(context, clientHost)
    }

    @RequestMapping(path = "/ui/text", [HttpMethod.GET])
    fun text(
        @AndroidContext(AndroidContext.TYPE_ACTIVITY) context: Context,
        @RequestInfo(what = RequestInfo.WHAT_REQUEST_REMOTE_HOST) clientHost: String,
        @HttpQueryParam("id") id: String?,
    ): WebContent {
        return shareService.getWebText(context, clientHost, id.orEmpty())
    }
}
