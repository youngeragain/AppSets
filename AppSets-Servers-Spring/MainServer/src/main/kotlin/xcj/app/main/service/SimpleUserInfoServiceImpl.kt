package xcj.app.main.service

import org.springframework.stereotype.Service
import org.springframework.util.DigestUtils
import xcj.app.ApiDesignCode
import xcj.app.DesignResponse
import xcj.app.main.dao.mysql.UserDao
import xcj.app.main.dao.mysql.UserInfoDao
import xcj.app.main.model.req.UpdateUserInfoParams
import xcj.app.main.model.res.UserInfoRes
import xcj.app.main.util.TokenHelper
import xcj.app.util.PurpleLogger

@Service
class SimpleUserInfoServiceImpl(
    private val tokenHelper: TokenHelper,
    private val userDao: UserDao,
    private val userInfoDao: UserInfoDao
) : UserInfoService {

    companion object {
        private const val TAG = "SimpleUserInfoServiceImpl"
    }

    /**
     * @param viewerUid 当前请求者；非本人查看时隐藏 email/phone/address 等敏感字段。
     */
    override fun getUserInfoByUid(uid: String, viewerUid: String?): DesignResponse<UserInfoRes> {
        val userInfo = userDao.getUserInfoResByUid(uid)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "User not found!")
        return DesignResponse(data = if (viewerUid == uid) userInfo else userInfo.publicView())
    }

    override fun getUserInfoByToken(token: String): DesignResponse<UserInfoRes> {
        val uid = tokenHelper.getUidByToken(token)
        return getUserInfoByUid(uid, uid)
    }

    override fun updateUserInfo(token: String, updateUserInfoParam: UpdateUserInfoParams): DesignResponse<Boolean> {
        PurpleLogger.current.d(TAG, message = "updateUserInfo:${updateUserInfoParam}")
        val uid = tokenHelper.getUidByToken(token)
        if (uid != updateUserInfoParam.uid) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FORBIDDEN, "You can only update your own userInfo!", false)
        }
        val updateUserInfoResult = userInfoDao.updateUserInfo(updateUserInfoParam.toUserInfo())
        return if (updateUserInfoResult == 1) {
            DesignResponse(info = "Update userInfo with userId:${updateUserInfoParam.uid} successful!", data = true)
        } else {
            DesignResponse(
                ApiDesignCode.ERROR_CODE_FATAL,
                "Update userInfo with userId:${updateUserInfoParam.uid} failed!",
                data = false
            )
        }
    }

    override fun searchUsersByKeywords(
        keywords: String,
        page: Int?,
        pageSize: Int?,
        viewerUid: String?
    ): DesignResponse<List<UserInfoRes>> {
        if (keywords.isBlank() || keywords.length > 64) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "keywords is invalid!")
        }
        val accountEnc = DigestUtils.md5DigestAsHex(keywords.toByteArray())
        val limit = (pageSize ?: 20).coerceIn(1, 100)
        val offset = (((page ?: 1).coerceAtLeast(1)) - 1) * limit
        val userList = userDao.searchUserInfoResByKeywords(accountEnc, keywords, limit, offset)
        return DesignResponse(data = userList.map { if (it.uid == viewerUid) it else it.publicView() })
    }

    private fun UserInfoRes.publicView(): UserInfoRes {
        return copy(email = null, phone = null, address = null)
    }
}
