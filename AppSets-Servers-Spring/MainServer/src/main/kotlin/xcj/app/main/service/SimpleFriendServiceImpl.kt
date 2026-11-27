package xcj.app.main.service

import com.google.gson.Gson
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import xcj.app.ApiDesignCode
import xcj.app.DesignResponse
import xcj.app.main.dao.mysql.FriendDao
import xcj.app.main.dao.mysql.UserDao
import xcj.app.main.im.*
import xcj.app.main.model.req.DeleteFriendsParams
import xcj.app.main.model.req.RequestAddFriendFeedbackParams
import xcj.app.main.model.req.RequestAddFriendParams
import xcj.app.main.model.res.UserInfoRes
import xcj.app.main.util.TokenHelper
import java.time.Duration
import java.util.*

@Service
class SimpleFriendServiceImpl(
    private val tokenHelper: TokenHelper,
    private val friendDao: FriendDao,
    private val userDao: UserDao,
    private val messageBroker: MessageBroker,
    private val redisTemplate: StringRedisTemplate
) : FriendService {

    private val gson = Gson()

    override fun getAllFriendsByToken(token: String): DesignResponse<List<UserInfoRes>> {
        val uid = tokenHelper.getUidByToken(token)
        return getAllFriendsByUid(uid)
    }

    override fun getAllFriendsByUid(uid: String): DesignResponse<List<UserInfoRes>> {
        val friendUids = friendDao.getFriendUidsByUid(uid)
        return if (friendUids.isNullOrEmpty()) {
            DesignResponse(data = emptyList())
        } else {
            val userInfoList = userDao.getUserInfoResList(friendUids)
            DesignResponse(data = userInfoList)
        }
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun deleteFriendByTokenAndFriendUid(
        token: String,
        deleteFriendParams: DeleteFriendsParams
    ): DesignResponse<Boolean> {
        val uid = tokenHelper.getUidByToken(token)
        return deleteFriendByUidAndFriendUid(uid, deleteFriendParams)
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun deleteFriendByUidAndFriendUid(
        uid: String,
        deleteFriendParams: DeleteFriendsParams
    ): DesignResponse<Boolean> {
        val friendUids = deleteFriendParams.friendUids.distinct()
        if (friendUids.isEmpty()) {
            return DesignResponse(info = "nothing to delete!", data = false)
        }
        if (friendUids.contains(uid)) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "You cannot delete yourself!", false)
        }
        // 好友关系是双向的，旧实现只删除 uid -> friend 一个方向，导致对方仍保留好友。
        var deletedAtLeastOne = false
        friendUids.forEach { friendUid ->
            val deleteForward = friendDao.deleteFriend(uid, friendUid)
            val deleteBackward = friendDao.deleteFriend(friendUid, uid)
            if (deleteForward == 1 || deleteBackward == 1) {
                deletedAtLeastOne = true
            }
        }
        return if (deletedAtLeastOne) {
            DesignResponse(info = "Delete the friend with friendUids:$friendUids successful!", data = true)
        } else {
            DesignResponse(info = "Delete the friend with friendUids:$friendUids failed!", data = false)
        }
    }

    fun sendAddFriendFeedbackImMessage(requestAddFriendFeedbackParams: RequestAddFriendFeedbackParams) {
        val requestUserInfo = userDao.getUserInfoResByUid(requestAddFriendFeedbackParams.requestUid)

        val friendRequestFeedbackJson = SystemContentInterface.FriendRequestFeedbackJson(
            requestAddFriendFeedbackParams.requestId,
            requestAddFriendFeedbackParams.isAccept
        )

        val feedbackJson = gson.toJson(friendRequestFeedbackJson)
        val systemContentJson = SystemContentJson(SystemContentInterface.ADD_FRIEND_REQUEST_FEEDBACK, feedbackJson)

        val imMessage = ImMessageGenerator.generateBySend(requestUserInfo, systemContentJson)

        messageBroker.sendMessage(imMessage)
    }

    fun sendAddFriendRequestImMessage(
        gson: Gson,
        requestId: String,
        requestUserInfo: UserInfoRes,
        requestAddFriendParams: RequestAddFriendParams
    ): ImMessage {
        val requestToAddUserInfo = userDao.getUserInfoResByUid(requestAddFriendParams.uid)
        val friendRequestJson = SystemContentInterface.FriendRequestJson(
            requestId, requestUserInfo.uid, requestUserInfo.name,
            requestUserInfo.avatarUrl, requestAddFriendParams.hello
        )

        val systemContentJson =
            SystemContentJson(SystemContentInterface.ADD_FRIEND_REQUEST, gson.toJson(friendRequestJson))

        val imMessage = ImMessageGenerator.generateBySend(requestToAddUserInfo, systemContentJson)
        messageBroker.sendMessage(imMessage)
        return imMessage
    }


    /**
     * 双向好友
     */
    @Transactional(rollbackFor = [Exception::class])
    override fun requestAddFriendFeedback(
        token: String,
        requestAddFriendFeedbackParams: RequestAddFriendFeedbackParams
    ): DesignResponse<Boolean> {
        val uid = tokenHelper.getUidByToken(token)
        if (requestAddFriendFeedbackParams.requestUid == uid) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "You cannot handle your own request!", false)
        }
        val requestKey =
            "add_friend_request_${requestAddFriendFeedbackParams.requestUid}_${uid}_${requestAddFriendFeedbackParams.requestId}"
        if (!redisTemplate.hasKey(requestKey)) {
            return DesignResponse(
                data = false,
                info = "No corresponding request was found, the response to the request to add friends is invalid!"
            )
        }
        sendAddFriendFeedbackImMessage(requestAddFriendFeedbackParams)

        redisTemplate.delete(
            listOf(
                requestKey,
                "add_friend_request_pending:${requestAddFriendFeedbackParams.requestUid}:$uid"
            )
        )

        if (!requestAddFriendFeedbackParams.isAccept) {
            return DesignResponse(data = true)
        }

        val userIdExist = userDao.isUserIdExist(requestAddFriendFeedbackParams.requestUid)
        if (!userIdExist) {
            return DesignResponse(
                ApiDesignCode.ERROR_CODE_FATAL,
                "This userId:${requestAddFriendFeedbackParams.requestUid} is not exist!",
                false
            )
        }
        val shipExist1 = friendDao.isShipExist(uid, requestAddFriendFeedbackParams.requestUid)
        val shipExist2 = friendDao.isShipExist(requestAddFriendFeedbackParams.requestUid, uid)
        if (shipExist1 && shipExist2) {
            return DesignResponse(info = "You are already friends!", data = false)
        }
        val addFriendResult1 = friendDao.addFriend(uid, requestAddFriendFeedbackParams.requestUid)
        val addFriendResult2 = friendDao.addFriend(requestAddFriendFeedbackParams.requestUid, uid)
        return if (addFriendResult1 == 1 && addFriendResult2 == 1) {
            DesignResponse(info = "Add friend successful!", data = true)
        } else {
            DesignResponse(ApiDesignCode.ERROR_CODE_FATAL, info = "Add friend failed!", data = false)
        }
    }

    override fun requestAddFriend(
        token: String,
        requestAddFriendParams: RequestAddFriendParams
    ): DesignResponse<String?> {
        val uid = tokenHelper.getUidByToken(token)
        val userIdExist = userDao.isUserIdExist(requestAddFriendParams.uid)
        if (!userIdExist) {
            return DesignResponse(
                ApiDesignCode.ERROR_CODE_FATAL,
                "This userId:${requestAddFriendParams.uid} is not exist!",
                null
            )
        }
        val shipExist1 = friendDao.isShipExist(uid, requestAddFriendParams.uid)
        val shipExist2 = friendDao.isShipExist(requestAddFriendParams.uid, uid)
        if (shipExist1 && shipExist2) {
            return DesignResponse(info = "You are already friends!", data = null)
        }
        val requestUserInfo = userDao.getUserInfoResByUid(uid)

        if (requestAddFriendParams.uid == uid) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "You cannot add yourself!", null)
        }
        val requestId = UUID.randomUUID().toString()
        val pendingKey = "add_friend_request_pending:${uid}:${requestAddFriendParams.uid}"
        val acquired = redisTemplate.opsForValue()
            .setIfAbsent(pendingKey, requestId, Duration.ofDays(7))
        if (acquired != true) {
            return DesignResponse(data = null, info = "You have already send a request, please wait result!")
        }
        val imMessage = sendAddFriendRequestImMessage(
            gson,
            requestId,
            requestUserInfo,
            requestAddFriendParams
        )
        redisTemplate.opsForValue().set(
            "add_friend_request_${uid}_${requestAddFriendParams.uid}_$requestId",
            gson.toJson(imMessage), Duration.ofDays(7)
        )
        return DesignResponse(data = requestId)
    }


    override fun onlineFriendUids(token: String): DesignResponse<Map<String, Boolean>> {
        val uid = tokenHelper.getUidByToken(token)
        val uids = friendDao.getFriendUidsByUid(uid)
        if (uids.isNullOrEmpty()) {
            return DesignResponse()
        }
        val tokenInRedisIsExistByUids = tokenHelper.getTokenInRedisIsExistByUids(uids)
        return DesignResponse(data = tokenInRedisIsExistByUids)
    }
}










