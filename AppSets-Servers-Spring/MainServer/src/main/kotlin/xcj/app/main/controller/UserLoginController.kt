package xcj.app.main.controller

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.*
import xcj.app.ApiDesignKeys
import xcj.app.ApiDesignPermission
import xcj.app.DesignResponse
import xcj.app.main.model.req.ChangePasswordParams
import xcj.app.main.model.req.LoginByOtherDeviceParams
import xcj.app.main.model.req.LoginParams
import xcj.app.main.model.req.SignupParams
import xcj.app.main.model.req.TokenTradeInParams
import xcj.app.main.model.table.mongo.User
import xcj.app.main.service.UserLoginService
import xcj.app.main.util.ClientIpResolver

@RequestMapping("/user")
@RestController
class UserLoginController(
    private val loginService: UserLoginService,
    private val clientIpResolver: ClientIpResolver
) {

    /**
     * token过期后以旧换新
     */
    @ApiDesignPermission.VersionRequired(200)
    @ApiDesignPermission.LoginRequired(ApiDesignPermission.LoginRequired.TOKEN_STATE_VALID_HAS_EXPIRED)
    @RequestMapping("token/trade-in")
    fun tokenTradeIn(
        @RequestHeader(name = ApiDesignKeys.TOKEN_MD5) token: String,
        @Valid @RequestBody tokenTradeInParams: TokenTradeInParams
    ): DesignResponse<String> {
        return loginService.tokenTradeIn(token, tokenTradeInParams)
    }

    @ApiDesignPermission.VersionRequired(200)
    @RequestMapping("login", method = [RequestMethod.POST])
    fun logIn(
        @Valid @RequestBody loginParams: LoginParams,
        request: HttpServletRequest
    ): DesignResponse<String> {
        return loginService.logIn(loginParams, clientIpResolver.resolve(request))
    }

    /**
     * 已登录设备给另外设备登录使用
     */
    @ApiDesignPermission.LoginRequired
    @ApiDesignPermission.VersionRequired(200)
    @RequestMapping("login2", method = [RequestMethod.POST])
    fun logInByOtherDevice(
        @RequestHeader(name = ApiDesignKeys.TOKEN_MD5) token: String,
        @Valid @RequestBody loginParams: LoginByOtherDeviceParams,
        request: HttpServletRequest
    ): DesignResponse<String> {
        return loginService.logInByOtherDevice(token, loginParams, clientIpResolver.resolve(request))
    }

    @ApiDesignPermission.VersionRequired(200)
    @RequestMapping("signup", method = [RequestMethod.POST])
    fun signUp(
        @Valid @RequestBody signupParams: SignupParams,
        request: HttpServletRequest
    ): DesignResponse<Boolean> {
        return loginService.signUp(signupParams, clientIpResolver.resolve(request))
    }

    @ApiDesignPermission.VersionRequired(200)
    @RequestMapping("signup/pre", method = [RequestMethod.POST])
    fun preSignUp(
        @RequestParam("ac", required = true) account: String,
        request: HttpServletRequest
    ): DesignResponse<Boolean> {
        return loginService.preSignUp(account, clientIpResolver.resolve(request))
    }


    @ApiDesignPermission.LoginRequired
    @PutMapping("password")
    fun changePassword(
        @RequestHeader(name = ApiDesignKeys.TOKEN_MD5) token: String,
        @Valid @RequestBody params: ChangePasswordParams
    ): DesignResponse<Boolean> {
        return loginService.changePassword(token, params)
    }

    @ApiDesignPermission.LoginRequired
    @RequestMapping("signout", method = [RequestMethod.GET])
    fun signOut(
        @RequestHeader(name = ApiDesignKeys.TOKEN_MD5) token: String
    ): DesignResponse<Boolean> {
        return loginService.signOut(token)
    }

    @ApiDesignPermission.VersionRequired(200)
    @ApiDesignPermission.LoginRequired
    @RequestMapping("logout/{deleteData}")
    fun logOut(
        @RequestHeader(name = ApiDesignKeys.TOKEN_MD5) token: String,
        @PathVariable(name = "deleteData") deleteData: Boolean
    ): DesignResponse<String> {
        return loginService.logOut(token, deleteData)
    }

    @ApiDesignPermission.VersionRequired(200)
    @ApiDesignPermission.LoginRequired
    @ApiDesignPermission.AdministratorRequired
    @RequestMapping("admin/logout/{userId}/{deleteData}")
    fun logOutAdmin(
        @PathVariable(name = "deleteData") deleteData: Boolean,
        @PathVariable(name = "userId") userId: String
    ): DesignResponse<String> {
        return loginService.logOutByUserId(userId, deleteData)
    }

    /**
     * 数据迁移/调试接口：必须由管理员调用，禁止匿名写入 Mongo。
     */
    @ApiDesignPermission.LoginRequired
    @ApiDesignPermission.AdministratorRequired
    @RequestMapping("mongo/add", method = [RequestMethod.POST])
    fun addUserToMongo(
        @RequestBody user: User
    ): DesignResponse<String> {
        return loginService.addUserToMongo(user)
    }

}
