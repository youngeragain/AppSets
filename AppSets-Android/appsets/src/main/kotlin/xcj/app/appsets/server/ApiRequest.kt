package xcj.app.appsets.server

import xcj.app.appsets.account.LocalAccountManager
import xcj.app.starter.foundation.http.DesignResponse
import xcj.app.starter.server.HttpRequestFail
import xcj.app.starter.server.request as starterRequest
import xcj.app.starter.server.requestRaw as starterRequestRaw

/**
 * Requests to the AppSets backend, with unified auth error handling.
 */
suspend inline fun <T> request(
    action: suspend () -> DesignResponse<T>,
): Result<T> {
    val result = starterRequest(action)
    val code = (result.exceptionOrNull() as? HttpRequestFail)?.response?.code
    if (code == AUTH_ERROR_TOKEN_NOT_FOUND || code == AUTH_ERROR_TOKEN_EXPIRED) {
        LocalAccountManager.produceTokenError()
    }
    return result
}

suspend inline fun <T> requestRaw(
    action: suspend () -> T,
): Result<T> {
    return starterRequestRaw(action)
}

const val AUTH_ERROR_TOKEN_NOT_FOUND = -3
const val AUTH_ERROR_TOKEN_EXPIRED = -4
