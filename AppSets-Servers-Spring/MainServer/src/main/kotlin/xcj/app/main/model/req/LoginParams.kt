package xcj.app.main.model.req

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size


data class LoginParams(
    @field:NotBlank(message = "account is required")
    @field:Size(min = 3, max = 64, message = "account length must be between 3 and 64")
    var account: String? = null,

    @field:NotBlank(message = "password is required")
    @field:Size(min = 6, max = 128, message = "password length must be between 6 and 128")
    var password: String? = null,

    @field:NotNull(message = "signInDeviceInfo is required")
    @field:Valid
    val signInDeviceInfo: DeviceInfo?,

    val signInLocation: String?,
    /** 已开启 2FA 的账号登录时提供 6 位动态验证码。 */
    val otpCode: String? = null
) {    fun compareToOtherLoginParams(loginParams: LoginParams): Boolean {
        val currentDevice = signInDeviceInfo
        val otherDevice = loginParams.signInDeviceInfo
        val currentDeviceId = currentDevice?.deviceId
        val otherDeviceId = otherDevice?.deviceId
        if (!currentDeviceId.isNullOrBlank() && !otherDeviceId.isNullOrBlank()) {
            return account == loginParams.account && currentDeviceId == otherDeviceId
        }
        return account == loginParams.account &&
                currentDevice?.platform == otherDevice?.platform &&
                currentDevice?.vendor == otherDevice?.vendor &&
                currentDevice?.model == otherDevice?.model &&
                currentDevice?.modelCode == otherDevice?.modelCode
    }
}


data class SignupParams(
    @field:NotBlank(message = "account is required")
    @field:Size(min = 3, max = 64, message = "account length must be between 3 and 64")
    val account: String,

    @field:NotBlank(message = "password is required")
    @field:Size(min = 6, max = 128, message = "password length must be between 6 and 128")
    val password: String,

    @field:NotBlank(message = "name is required")
    @field:Size(max = 64, message = "name is too long")
    val name: String,

    @field:NotBlank(message = "avatarUrl is required")
    val avatarUrl: String,

    val introduction: String? = null,

    val tags: String? = null,

    val sex: String? = null,

    val age: Int? = null,
    val phone: String? = null,
    val email: String? = null,
    val area: String? = null,
    val address: String? = null,
    val website: String? = null,
    /** 新客户端应显式传 true；老客户端缺省按已同意处理，避免直接中断注册。 */
    val agreementAccepted: Boolean = true,
    /** 开启注册验证码校验时使用，target 为 email 或 phone。 */
    val verificationCode: String? = null,
)


data class ChangePasswordParams(
    @field:NotBlank(message = "oldPassword is required")
    val oldPassword: String,
    @field:NotBlank(message = "newPassword is required")
    @field:Size(min = 8, max = 128, message = "newPassword length must be between 8 and 128")
    val newPassword: String
)


data class LoginByOtherDeviceParams(
    val account: String? = null,
    @field:NotNull(message = "signInDeviceInfo is required")
    @field:Valid
    val signInDeviceInfo: DeviceInfo?,
    val signInLocation: String? = null
)
