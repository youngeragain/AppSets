package xcj.app.main.controller

import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import xcj.app.ApiDesignPermission
import xcj.app.DesignResponse
import xcj.app.main.model.common.StringBody
import xcj.app.main.qr.MyCipherComponent

@RestController
class CipherController(
    private val myCipherComponent: MyCipherComponent
) {

    /**
     * AES 加解密本质上是“使用服务端密钥”的能力，必须登录后才能调用。
     * 生产环境建议进一步改为管理员专用，或从配置读取密钥并定期轮换。
     */
    @ApiDesignPermission.LoginRequired
    @PostMapping("/cipher/aes/encode")
    fun encodeWithAes(@RequestBody body: StringBody): DesignResponse<StringBody> {
        return DesignResponse(data = StringBody(myCipherComponent.encode(body.content)))
    }

    @ApiDesignPermission.LoginRequired
    @PostMapping("/cipher/aes/decode")
    fun decodeWithAes(@RequestBody body: StringBody): DesignResponse<StringBody> {
        return DesignResponse(data = StringBody(myCipherComponent.decode(body.content)))
    }
}
