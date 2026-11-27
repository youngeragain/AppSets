package xcj.app.main.controller

import org.springframework.web.bind.annotation.*
import xcj.app.ApiDesignKeys
import xcj.app.ApiDesignPermission
import xcj.app.DesignResponse
import xcj.app.main.model.req.UpdateUserInfoParams
import xcj.app.main.model.res.UserInfoRes
import xcj.app.main.service.UserInfoService
import xcj.app.main.util.TokenHelper

@RequestMapping("/user")
@RestController
class UserInfoController(
    private val simpleUserInfoServiceImpl: UserInfoService,
    private val tokenHelper: TokenHelper
) {

    @ApiDesignPermission.LoginRequired
    @ApiDesignPermission.VersionRequired(200)
    @RequestMapping("info/get/{uid}")
    fun getInfo(
        @RequestHeader(name = ApiDesignKeys.TOKEN_MD5) token: String,
        @PathVariable(name = "uid") uid: String,
    ): DesignResponse<UserInfoRes> {
        val viewerUid = tokenHelper.getUidByToken(token)
        return simpleUserInfoServiceImpl.getUserInfoByUid(uid, viewerUid)
    }

    @ApiDesignPermission.LoginRequired
    @ApiDesignPermission.VersionRequired(200)
    @RequestMapping("info/get", method = [RequestMethod.GET])
    fun getLoginUserInfo(
        @RequestHeader(name = ApiDesignKeys.TOKEN_MD5) token: String
    ): DesignResponse<UserInfoRes> {
        return simpleUserInfoServiceImpl.getUserInfoByToken(token)
    }

    @ApiDesignPermission.LoginRequired
    @ApiDesignPermission.VersionRequired(200)
    @PutMapping("info/update")
    fun updateUserInfo(
        @RequestHeader(name = ApiDesignKeys.TOKEN_MD5) token: String,
        @RequestBody updateUserInfoParam: UpdateUserInfoParams
    ): DesignResponse<Boolean> {
        return simpleUserInfoServiceImpl.updateUserInfo(token, updateUserInfoParam)
    }

    @ApiDesignPermission.LoginRequired
    @ApiDesignPermission.VersionRequired(200)
    @GetMapping("info/search")
    fun searchUsersByKeywords(
        @RequestHeader(name = ApiDesignKeys.TOKEN_MD5) token: String,
        @RequestParam(name = "keywords") keywords: String,
        @RequestParam(name = "page", required = false) page: Int? = 1,
        @RequestParam(name = "size", required = false) pageSize: Int? = 20,
    ): DesignResponse<List<UserInfoRes>> {
        val viewerUid = tokenHelper.getUidByToken(token)
        return simpleUserInfoServiceImpl.searchUsersByKeywords(keywords, page, pageSize, viewerUid)
    }

}
