package xcj.app

interface BaseResponseException<T> {
    val response: DesignResponse<T>

    /**
     * 对应的 HTTP 状态码。业务接口可以通过覆盖该值来区分 401/403/429 等语义。
     */
    val httpStatus: Int
        get() = 200
}

class ApiDesignPermissionException(
    override val message: String? = null,
    code: Int = ApiDesignCode.ERROR_CODE_FATAL
) : BaseResponseException<String>, Exception(message) {
    override val response: DesignResponse<String> = DesignResponse(code, message)

    override val httpStatus: Int = when (code) {
        ApiDesignCode.ERROR_CODE_TOKEN_MISSING,
        ApiDesignCode.ERROR_CODE_TOKEN_NOT_FOUND,
        ApiDesignCode.ERROR_CODE_TOKEN_EXPIRED,
        ApiDesignCode.ERROR_CODE_TOKEN_INVALID,
        ApiDesignCode.ERROR_CODE_TOKEN_TRADE_IN_MISMATCH -> 401

        ApiDesignCode.ERROR_CODE_FORBIDDEN -> 403
        ApiDesignCode.ERROR_CODE_RATE_LIMITED -> 429
        ApiDesignCode.ERROR_CODE_INVALID_PARAMS,
        ApiDesignCode.ERROR_CODE_TOKEN_NOT_EXPIRED -> 400

        else -> 400
    }
}
