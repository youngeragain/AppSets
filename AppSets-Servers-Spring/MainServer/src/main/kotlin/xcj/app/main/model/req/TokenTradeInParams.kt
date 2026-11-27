package xcj.app.main.model.req

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull


data class TokenTradeInParams(
    @field:NotBlank(message = "account is required")
    val account: String,
    @field:NotNull(message = "signInDeviceInfo is required")
    @field:Valid
    val signInDeviceInfo: DeviceInfo?,
    val signInLocation: String?
) {
    fun compareToLoginParams(loginParams: LoginParams): Boolean {
        if (account != loginParams.account) {
            return false
        }
        val currentDevice = signInDeviceInfo
        val loginDevice = loginParams.signInDeviceInfo
        val currentDeviceId = currentDevice?.deviceId
        val loginDeviceId = loginDevice?.deviceId
        if (!currentDeviceId.isNullOrBlank() && !loginDeviceId.isNullOrBlank()) {
            return currentDeviceId == loginDeviceId
        }
        // 老客户端没有 deviceId 时用稳定字段兜底；不比较 IP、定位和 App 版本。
        return currentDevice?.platform == loginDevice?.platform &&
                currentDevice?.vendor == loginDevice?.vendor &&
                currentDevice?.model == loginDevice?.model &&
                currentDevice?.modelCode == loginDevice?.modelCode
    }
}
