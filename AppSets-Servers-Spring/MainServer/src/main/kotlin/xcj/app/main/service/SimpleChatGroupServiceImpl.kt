package xcj.app.main.service

import com.google.gson.Gson
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import xcj.app.ApiDesignCode
import xcj.app.DesignResponse
import xcj.app.main.dao.mysql.GroupDao
import xcj.app.main.dao.mysql.UserDao
import xcj.app.main.im.*
import xcj.app.main.model.req.*
import xcj.app.main.model.res.GroupInfoRes
import xcj.app.main.model.res.UserInfoRes
import xcj.app.main.model.table.mysql.ChatGroup
import xcj.app.main.util.Helpers
import xcj.app.main.util.TokenHelper
import java.time.Duration
import java.util.*

@Service
class SimpleChatGroupServiceImpl(
    private val tokenHelper: TokenHelper,
    private val groupDao: GroupDao,
    private val userDao: UserDao,
    private val messageBroker: MessageBroker,
    private val redisTemplate: StringRedisTemplate,
    private val authorizationService: AuthorizationService,
) : ChatGroupService {

    private val gson = Gson()

    override fun getGroupInfo(token: String, groupId: String): DesignResponse<GroupInfoRes> {
        val uid = tokenHelper.getUidByToken(token)
        val groupInfo = groupDao.getGroupInfoResByGroupId(groupId)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "No group found with this groupId:$groupId!")
        if (groupInfo.public != 1 && !groupDao.isUserExistInGroup(groupId, uid)) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FORBIDDEN, "You are not a member of this group!", null)
        }
        return DesignResponse(data = groupInfo)
    }

    override fun getUserIdsInGroup(token: String, groupId: String): DesignResponse<List<String>> {
        val uid = tokenHelper.getUidByToken(token)
        val groupInfo = groupDao.getGroupInfoResByGroupId(groupId)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "No group found with this groupId:$groupId!")
        if (groupInfo.public != 1 && !groupDao.isUserExistInGroup(groupId, uid)) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FORBIDDEN, "You are not a member of this group!", emptyList())
        }
        val userIdsInGroup = groupDao.getUserIdsInGroupByGroupId(groupId)
        return DesignResponse(data = userIdsInGroup.orEmpty())
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun createGroup(token: String, createGroupParams: CreateGroupParams): DesignResponse<Boolean> {
        val uid = tokenHelper.getUidByToken(token)
        val groupNameExist = groupDao.isGroupNameExist(createGroupParams.name)
        if (groupNameExist) {
            return DesignResponse(
                ApiDesignCode.ERROR_CODE_FATAL,
                info = "This group with name:${createGroupParams.name} is existed! Please use another group name"
            )
        }
        val groupId = Helpers.generateGroupId()
        val memberUids = (createGroupParams.userIds?.toMutableList() ?: mutableListOf()).apply {
            remove(uid)
            add(0, uid)
            // 去重，避免重复 uid 触发唯一键异常。
            val seen = mutableSetOf<String>()
            removeAll { !seen.add(it) }
        }
        if (memberUids.any { it.isBlank() }) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "userIds contains blank uid!", false)
        }
        val existingUserCount = userDao.findUserCountByUserIds(memberUids)
        if (existingUserCount != memberUids.size) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Some userIds do not exist!", false)
        }
        val maxMembers = createGroupParams.maxMembers?.takeIf { it > 0 } ?: 100
        if (memberUids.size > maxMembers) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Too many initial members!", false)
        }
        val createGroupResult = groupDao.createGroup(
            name = createGroupParams.name,
            groupId = groupId,
            type = createGroupParams.type,
            iconUrl = createGroupParams.iconUrl,
            introduction = createGroupParams.introduction,
            isPublic = if (createGroupParams.isPublic == true) 1 else 0,
            maxMembers = maxMembers,
            uid = uid
        )
        if (createGroupResult != 1) {
            return DesignResponse(
                ApiDesignCode.ERROR_CODE_FATAL,
                info = "Crate group with name:${createGroupParams.name} failed!",
                data = false
            )
        }
        val addMembersResult = groupDao.addUsersInGroup(groupId, memberUids)
        if (addMembersResult != memberUids.size) {
            throw IllegalStateException("Add group members failed, expected:${memberUids.size}, actual:$addMembersResult")
        }
        return DesignResponse(info = "Crate group with name:${createGroupParams.name} successful!", data = true)
    }

    override fun createGroupPreCheck(groupName: String): DesignResponse<Boolean> {
        val groupNameExist = groupDao.isGroupNameExist(groupName)
        return DesignResponse(data = !groupNameExist)
    }


    override fun getGroupInfoListByUserId(userId: String): DesignResponse<List<GroupInfoRes>> {
        val groupInfoList = groupDao.getGroupInfoResListByUserId(userId)
        // 空列表是正常业务结果，不是错误。
        return DesignResponse(data = groupInfoList.orEmpty())
    }

    override fun getGroupInfoListByToken(token: String): DesignResponse<List<GroupInfoRes>> {
        val uid = tokenHelper.getUidByToken(token)
        return getGroupInfoListByUserId(uid)
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun deleteGroup(token: String, deleteGroupParams: DeleteGroupParams): DesignResponse<Boolean> {
        val group = groupDao.getChatGroupInfoByGroupId(deleteGroupParams.groupId)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Group not found!", false)
        authorizationService.requireGroupOwner(token, group)
        // 先清理成员关系，再删除群，保证事务内不会留下孤儿成员记录。
        groupDao.deleteGroupUsers(deleteGroupParams.groupId)
        val deleteGroupResult = groupDao.deleteGroup(deleteGroupParams.groupId)
        return if (deleteGroupResult == 1) {
            DesignResponse(info = "Delete this group successful!, groupId:${deleteGroupParams.groupId}", data = true)
        } else {
            DesignResponse(
                ApiDesignCode.ERROR_CODE_FATAL,
                "Delete this group failed!, groupId:${deleteGroupParams.groupId}",
                false
            )
        }
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun deleteUsersInGroup(
        token: String,
        deleteUsersInGroupParams: DeleteUsersInGroupParams
    ): DesignResponse<Boolean> {
        val group = groupDao.getChatGroupInfoByGroupId(deleteUsersInGroupParams.groupId)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Group not found!", false)
        authorizationService.requireOwner(token, group.currentOwnerUid, "Group")
        val userIds = deleteUsersInGroupParams.userIds.distinct()
        if (userIds.contains(group.currentOwnerUid)) {
            return DesignResponse(
                ApiDesignCode.ERROR_CODE_FORBIDDEN,
                "Please transfer group ownership before removing the owner!",
                false
            )
        }
        if (userIds.isEmpty()) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "userIds is empty!", false)
        }
        val deleteUsersInGroupResult = groupDao.deleteUsersInGroup(deleteUsersInGroupParams.groupId, userIds)
        return if (deleteUsersInGroupResult == userIds.size) {
            DesignResponse(
                info = "Delete users in this group successful!, userIds:$userIds in groupId:${deleteUsersInGroupParams.groupId}",
                data = true
            )
        } else {
            DesignResponse(
                ApiDesignCode.ERROR_CODE_FATAL,
                "Delete users in this group failed!, userIds:$userIds in groupId:${deleteUsersInGroupParams.groupId}",
                false
            )
        }
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun requestJoinGroupFeedback(
        token: String,
        requestJoinGroupFeedbackParams: RequestJoinGroupFeedbackParams
    ): DesignResponse<Boolean> {
        val group = groupDao.getChatGroupInfoByGroupId(requestJoinGroupFeedbackParams.groupId)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Group not found!", false)
        // 只有群主可以处理入群申请；旧实现任何登录用户都可以同意申请并把任意用户拉进群。
        authorizationService.requireOwner(token, group.currentOwnerUid, "Group")
        val requestKey =
            "add_group_request_${requestJoinGroupFeedbackParams.requestUid}_${requestJoinGroupFeedbackParams.groupId}_${requestJoinGroupFeedbackParams.requestId}"
        if (!redisTemplate.hasKey(requestKey)) {
            return DesignResponse(
                data = false,
                info = "No corresponding request was found, the response for joining the group is invalid!"
            )
        }
        sendJoinGroupFeedbackImMessage(requestJoinGroupFeedbackParams)
        redisTemplate.delete(
            listOf(
                requestKey,
                "add_group_request_pending:${requestJoinGroupFeedbackParams.requestUid}:${requestJoinGroupFeedbackParams.groupId}"
            )
        )
        if (!requestJoinGroupFeedbackParams.isAccept) {
            return DesignResponse(data = true)
        }
        val userIds = requestJoinGroupFeedbackParams.userIds.distinct()
        if (userIds.isEmpty()) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "userIds is empty!", false)
        }
        val findUserCountByUserIdsResult = userDao.findUserCountByUserIds(userIds)
        if (findUserCountByUserIdsResult != userIds.size) {
            return DesignResponse(
                ApiDesignCode.ERROR_CODE_FATAL,
                "There are some userIds that don't exist, Please check!"
            )
        }
        val currentMembers = groupDao.getUserIdsInGroupByGroupId(requestJoinGroupFeedbackParams.groupId).orEmpty().toSet()
        val usersToAdd = userIds.filter { it !in currentMembers }
        if (usersToAdd.isEmpty()) {
            return DesignResponse(info = "All requested users are already in the group!", data = true)
        }
        val maxMembers = groupDao.getGroupInfoResByGroupId(requestJoinGroupFeedbackParams.groupId)?.maxMembers ?: 100
        if (currentMembers.size + usersToAdd.size > maxMembers) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Group is full!", false)
        }
        val addUsersInGroupResult =
            groupDao.addUsersInGroup(requestJoinGroupFeedbackParams.groupId, usersToAdd)
        return if (addUsersInGroupResult == usersToAdd.size) {
            DesignResponse(
                info = "Add users$usersToAdd to group:${requestJoinGroupFeedbackParams.groupId} successful!",
                data = true
            )
        } else {
            DesignResponse(
                ApiDesignCode.ERROR_CODE_FATAL,
                info = "Add users$usersToAdd to group:${requestJoinGroupFeedbackParams.groupId} failed!",
                data = false
            )
        }
    }

    private fun sendJoinGroupFeedbackImMessage(requestJoinGroupFeedbackParams: RequestJoinGroupFeedbackParams) {
        val requestUserInfo = userDao.getUserInfoResByUid(requestJoinGroupFeedbackParams.requestUid)

        val friendRequestFeedbackJson = SystemContentInterface.FriendRequestFeedbackJson(
            requestJoinGroupFeedbackParams.requestId,
            requestJoinGroupFeedbackParams.isAccept
        )

        val feedbackJson = gson.toJson(friendRequestFeedbackJson)
        val systemContentJson = SystemContentJson(SystemContentInterface.JOIN_GROUP_REQUEST_FEEDBACK, feedbackJson)

        val imMessage = ImMessageGenerator.generateBySend(requestUserInfo, systemContentJson)
        messageBroker.sendMessage(imMessage)
    }

    override fun searchChatGroupsByKeywords(
        keywords: String,
        page: Int?,
        pageSize: Int?
    ): DesignResponse<List<GroupInfoRes>> {
        val limit = (pageSize ?: 20).coerceIn(1, 100)
        val offset = (((page ?: 1).coerceAtLeast(1)) - 1) * limit
        val groupInfoResList = groupDao.searchChatGroupResListByKeywords(keywords, limit, offset)
        return DesignResponse(data = groupInfoResList)
    }

    override fun requestJoinGroup(
        token: String,
        requestJoinGroupParams: RequestJoinGroupParams
    ): DesignResponse<String?> {
        val uid = tokenHelper.getUidByToken(token)
        val existInGroup = groupDao.isUserExistInGroup(requestJoinGroupParams.groupId, uid)
        if (existInGroup) {
            return DesignResponse(data = null, info = "You are already in group!")
        }
        val requestToJoinGroupInfo = groupDao.getChatGroupInfoByGroupId(requestJoinGroupParams.groupId)
        if (requestToJoinGroupInfo == null) {
            return DesignResponse(data = null, info = "Request group doest not exist!")
        }
        val currentMembers = groupDao.getUserIdsInGroupByGroupId(requestJoinGroupParams.groupId).orEmpty()
        val maxMembers = groupDao.getGroupInfoResByGroupId(requestJoinGroupParams.groupId)?.maxMembers ?: 100
        if (currentMembers.size >= maxMembers) {
            return DesignResponse(data = null, info = "This group is full!")
        }
        val requestGroupOwnerUserInfo = userDao.getUserInfoResByUid(requestToJoinGroupInfo.currentOwnerUid)
        val requestUserInfo = userDao.getUserInfoResByUid(uid)
        val requestId = UUID.randomUUID().toString()
        // SET NX 作为去重锁，避免 keys(prefix) 扫描和并发重复申请。
        val pendingKey = "add_group_request_pending:${uid}:${requestJoinGroupParams.groupId}"
        val acquired = redisTemplate.opsForValue()
            .setIfAbsent(pendingKey, requestId, Duration.ofDays(7))
        if (acquired != true) {
            return DesignResponse(data = null, info = "You have already send a request, please wait result!")
        }

        val imMessage: ImMessage = sendJoinGroupRequestImMessage(
            gson, uid, requestId, requestUserInfo,
            requestGroupOwnerUserInfo, requestToJoinGroupInfo, requestJoinGroupParams
        )
        redisTemplate.opsForValue().set(
            "add_group_request_${uid}_${requestJoinGroupParams.groupId}_$requestId",
            gson.toJson(imMessage), Duration.ofDays(7)
        )
        return DesignResponse(data = requestId)
    }

    private fun sendJoinGroupRequestImMessage(
        gson: Gson,
        uid: String,
        requestId: String,
        requestUserInfo: UserInfoRes,
        requestGroupOwnerUserInfo: UserInfoRes,
        requestToJoinGroupInfo: ChatGroup,
        requestJoinGroupParams: RequestJoinGroupParams
    ): ImMessage {
        val groupRequestJson = SystemContentInterface.GroupRequestJson(
            requestId,
            uid,
            requestUserInfo.name,
            requestUserInfo.avatarUrl,
            requestJoinGroupParams.hello,
            requestJoinGroupParams.groupId,
            requestToJoinGroupInfo.name,
            requestToJoinGroupInfo.iconUrl
        )

        val systemContentJson =
            SystemContentJson(SystemContentInterface.JOIN_GROUP_REQUEST, gson.toJson(groupRequestJson))
        val imMessage = ImMessageGenerator.generateBySend(requestGroupOwnerUserInfo, systemContentJson)
        messageBroker.sendMessage(imMessage)
        return imMessage
    }
}