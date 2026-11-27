package xcj.app

object ApiDesignCode {
    //error codes
    const val ERROR_CODE_FATAL = -1
    const val ERROR_CODE_ACCOUNT_DOES_NOT_EXIST = -2
    // 兼容历史客户端，暂不改动；新代码请使用 -5 起的独立错误码。
    const val ERROR_CODE_TOKEN_MISSING = -2
    const val ERROR_CODE_TOKEN_NOT_FOUND = -3
    const val ERROR_CODE_TOKEN_EXPIRED = -4
    const val ERROR_CODE_TOKEN_INVALID = -5
    const val ERROR_CODE_TOKEN_NOT_EXPIRED = -6
    const val ERROR_CODE_TOKEN_TRADE_IN_MISMATCH = -7

    const val ERROR_CODE_FORBIDDEN = -8
    const val ERROR_CODE_INVALID_PARAMS = -9
    const val ERROR_CODE_RATE_LIMITED = -10
    const val ERROR_CODE_2FA_REQUIRED = -11
    const val ERROR_CODE_2FA_INVALID = -12
    const val ERROR_CODE_VERIFICATION_REQUIRED = -13

    //none error
    const val CODE_DEFAULT = 0
}