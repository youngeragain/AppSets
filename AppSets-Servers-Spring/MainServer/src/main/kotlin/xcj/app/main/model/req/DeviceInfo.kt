package xcj.app.main.model.req

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class DeviceInfo(
    @field:NotBlank(message = "platform is required")
    @field:Size(max = 32, message = "platform is too long")
    val platform: String?,
    @field:Size(max = 64, message = "screenResolution is too long")
    val screenResolution: String?,
    @field:Size(max = 64, message = "screenSize is too long")
    val screenSize: String?,
    @field:Size(max = 64, message = "version is too long")
    val version: String?,
    @field:Size(max = 64, message = "vendor is too long")
    val vendor: String?,
    @field:Size(max = 128, message = "model is too long")
    val model: String?,
    @field:Size(max = 128, message = "modelCode is too long")
    val modelCode: String?,
    @field:Size(max = 64, message = "ip is too long")
    val ip: String?,
    /**
     * 客户端首次启动生成的稳定设备标识。
     * 老客户端可能不传，服务端会用稳定字段生成指纹兜底。
     */
    @field:Size(max = 64, message = "deviceId is too long")
    val deviceId: String? = null
) {
    val allEmpty: Boolean
        get() {
            return platform.isNullOrEmpty() &&
                    version.isNullOrEmpty() &&
                    vendor.isNullOrEmpty() &&
                    model.isNullOrEmpty() &&
                    modelCode.isNullOrEmpty() &&
                    ip.isNullOrEmpty() &&
                    deviceId.isNullOrEmpty()
        }
}
