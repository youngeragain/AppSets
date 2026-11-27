package xcj.app.appsets.db.room.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xcj.app.appsets.account.LocalAccountManager
import xcj.app.appsets.db.room.dao.FlatImMessageDao
import xcj.app.appsets.db.room.dao.GroupInfoDao
import xcj.app.appsets.db.room.dao.UserInfoDao
import xcj.app.appsets.db.room.dao.UserRelationDao
import xcj.app.appsets.db.room.entity.FlatImMessage
import xcj.app.appsets.db.room.entity.UserRelation
import xcj.app.appsets.im.GenerativeAISessions
import xcj.app.appsets.im.IMMessageGenerator
import xcj.app.appsets.im.MessageFromInfo
import xcj.app.appsets.im.MessageStatus
import xcj.app.appsets.im.MessageToInfo
import xcj.app.appsets.im.message.IMMessage
import xcj.app.appsets.server.model.Application
import xcj.app.appsets.server.model.GroupInfo
import xcj.app.appsets.server.model.UserInfo
import xcj.app.appsets.server.model.UserRole
import xcj.app.appsets.usecase.RelationsUseCase
import xcj.app.appsets.util.PictureUrlMapper
import xcj.app.starter.android.util.PurpleLogger

class FlatImMessageRepository private constructor(
    private val flatImMessageDao: FlatImMessageDao,
    private val userInfoDao: UserInfoDao,
    private val groupInfoDao: GroupInfoDao,
    private val userRelationDao: UserRelationDao
) {

    /**
     * 保存消息，消息的发送者信息和接收者信息单独保存避免过多重复数据
     * 如果是单聊消息，接收者信息为当前登录者
     * 如果是群组消息，接收者信息为群组，暂时不需要考虑
     */
    suspend fun saveImMessage(
        imMessage: IMMessage<*>,
        status: String = MessageStatus.SENT,
        attempts: Int = 0,
        failureReason: String? = null,
    ) {
        PurpleLogger.current.d(TAG, "saveImMessage, status:$status")
        addFlatImMessage(imMessage, status, attempts, failureReason)
        saveUserInfoIfNeeded(imMessage)
        saveGroupInfoIfNeeded(imMessage)
    }

    private suspend fun addFlatImMessage(
        imMessage: IMMessage<*>,
        status: String,
        attempts: Int,
        failureReason: String?,
    ) = withContext(Dispatchers.IO) {
        PurpleLogger.current.d(TAG, "addFlatImMessage, status:$status")
        val flatImMessage = FlatImMessage.parseFromImMessage(
            imMessage,
            status = status,
            attempts = attempts,
            failureReason = failureReason
        )
        flatImMessageDao.addFlatImMessage(flatImMessage)
    }

    suspend fun updateImMessageStatus(
        id: String,
        status: String,
        attempts: Int,
        failureReason: String?,
    ) {
        flatImMessageDao.updateImMessageStatus(id, status, attempts, failureReason)
    }

    /**
     * The outbox: messages that were written locally but not delivered yet, oldest
     * first. They are re-sent when the IM connection becomes available.
     */
    suspend fun getPendingImMessages(): List<IMMessage<*>> = withContext(Dispatchers.IO) {
        val rows = flatImMessageDao.getPendingImMessages()
        if (rows.isEmpty()) {
            return@withContext emptyList()
        }
        rows.mapNotNull { row -> generateFromFlatImMessage(row) }
    }

    private suspend fun generateFromFlatImMessage(
        flatImMessage: FlatImMessage,
    ): IMMessage<*>? {
        val loggedUserInfo = LocalAccountManager.userInfo
        val fromInfo = if (flatImMessage.uid == loggedUserInfo.uid) {
            MessageFromInfo(
                loggedUserInfo.uid,
                loggedUserInfo.bioName,
                loggedUserInfo.avatarUrl,
                loggedUserInfo.roles
            ).also { it.bioUrl = loggedUserInfo.bioUrl }
        } else {
            val userInfo = userInfoDao.getUserInfoByUid(flatImMessage.uid)
            MessageFromInfo(
                flatImMessage.uid,
                userInfo?.bioName,
                userInfo?.avatarUrl,
                userInfo?.roles
            ).also { it.bioUrl = userInfo?.bioUrl }
        }
        val toId = flatImMessage.toId ?: return null
        val toInfo = if (flatImMessage.toType == IMMessage.TYPE_O2M) {
            val group = groupInfoDao.getGroups(toId).firstOrNull()
            MessageToInfo(
                IMMessage.TYPE_O2M,
                group?.iconUrl,
                null,
                toId,
                group?.bioName
            ).also { it.bioUrl = group?.bioUrl }
        } else {
            val userInfo = userInfoDao.getUserInfoByUid(toId)
            MessageToInfo(
                IMMessage.TYPE_O2O,
                userInfo?.avatarUrl,
                userInfo?.roles,
                toId,
                userInfo?.bioName
            ).also { it.bioUrl = userInfo?.bioUrl }
        }
        return IMMessageGenerator.generateByLocalDb(flatImMessage, fromInfo, toInfo)
    }

    private suspend fun saveGroupInfoIfNeeded(imMessage: IMMessage<*>) =
        withContext(Dispatchers.IO) {
        if (imMessage.toInfo.toType != IMMessage.TYPE_O2M) {
            PurpleLogger.current.d(
                TAG,
                "saveGroupInfoIfNeeded, imMessage toType is not TYPE_O2M, return"
            )
            return@withContext
        }
        if (RelationsUseCase.getInstance().hasGroupRelated(imMessage.toInfo.bioId)) {
            PurpleLogger.current.d(
                TAG,
                "saveGroupInfoIfNeeded, imMessage toInfo has relate, return"
            )
            return@withContext
        }
        val groupInfo = GroupInfo.basic(
            imMessage.toInfo.bioId,
            imMessage.toInfo.bioName,
            imMessage.toInfo.iconUrl
        )
        PurpleLogger.current.d(TAG, "saveGroupInfoIfNeeded, save groupInfo, $groupInfo")
        groupInfoDao.addGroup(groupInfo)
        val userRelation = UserRelation(imMessage.toInfo.bioId, UserRelation.TYPE_GROUP, 0)
        userRelationDao.addUserRelation(userRelation)
    }

    private suspend fun saveUserInfoIfNeeded(imMessage: IMMessage<*>) =
        withContext(Dispatchers.IO) {
        if (imMessage.toInfo.toType != IMMessage.TYPE_O2O) {
            PurpleLogger.current.d(
                TAG,
                "saveUserInfoIfNeeded, imMessage toType is not TYPE_O2O, return"
            )
            return@withContext
        }

        if (imMessage.fromInfo.uid != LocalAccountManager.userInfo.uid &&
            !RelationsUseCase.getInstance().hasUserRelated(imMessage.fromInfo.uid)
        ) {
            val fromUserInfo = UserInfo.basic(
                imMessage.fromInfo.uid,
                imMessage.fromInfo.bioName,
                imMessage.fromInfo.avatarUrl
            )

            PurpleLogger.current.d(TAG, "saveUserInfoIfNeeded, save fromUserInfo:$fromUserInfo")
            RelationsUseCase.getInstance().addUnRelatedUid(fromUserInfo.uid)
            userInfoDao.addUserInfo(fromUserInfo)
            val userRelation = UserRelation(fromUserInfo.uid, UserRelation.TYPE_USER, 0)
            userRelationDao.addUserRelation(userRelation)
        }

        if (imMessage.toInfo.bioId != LocalAccountManager.userInfo.uid &&
            !RelationsUseCase.getInstance().hasUserRelated(imMessage.toInfo.bioId)
        ) {
            //基本不会到此
            val toUserInfo = UserInfo.basic(
                imMessage.toInfo.bioId,
                imMessage.toInfo.bioName,
                imMessage.toInfo.iconUrl
            )
            PurpleLogger.current.d(TAG, "saveUserInfoIfNeeded, save toUserInfo:$toUserInfo")
            RelationsUseCase.getInstance().addUnRelatedUid(toUserInfo.uid)
            userInfoDao.addUserInfo(toUserInfo)
            val userRelation = UserRelation(toUserInfo.uid, UserRelation.TYPE_USER, 0)
            userRelationDao.addUserRelation(userRelation)
        }
    }

    suspend fun getImMessageListByUser(
        user: UserInfo,
        page: Int = 1,
        pageSize: Int = 20
    ): List<IMMessage<*>>? = withContext(Dispatchers.IO) {
        PurpleLogger.current.d(TAG, "getImMessageListByUser, user:$user")
        val loggedUserInfo = LocalAccountManager.userInfo
        val flatImMessageList = flatImMessageDao.getFlatImMessageByUid(
            user.uid,
            loggedUserInfo.uid,
            pageSize,
            (page - 1) * pageSize
        ).reversed()
        if (flatImMessageList.isEmpty()) {
            return@withContext null
        }
        val fromInfoByUser = MessageFromInfo(
            user.uid,
            user.bioName,
            user.avatarUrl,
            user.roles
        )
        fromInfoByUser.bioUrl = user.bioUrl

        val toInfo =
            MessageToInfo(
                IMMessage.TYPE_O2O,
                loggedUserInfo.avatarUrl,
                loggedUserInfo.roles,
                loggedUserInfo.bioId,
                loggedUserInfo.bioName,
            )
        toInfo.bioUrl = loggedUserInfo.bioUrl

        val fromInfoByLoggedUser =
            MessageFromInfo(
                loggedUserInfo.uid,
                loggedUserInfo.bioName,
                loggedUserInfo.avatarUrl,
                loggedUserInfo.roles
            )
        fromInfoByLoggedUser.bioUrl = loggedUserInfo.bioUrl

        val imMessageList = flatImMessageList.mapNotNull { flatImMessage ->
            val fromInfo = if (flatImMessage.uid == user.uid) {
                fromInfoByUser
            } else {
                fromInfoByLoggedUser
            }
            IMMessageGenerator.generateByLocalDb(flatImMessage, fromInfo, toInfo)
        }
        return@withContext imMessageList
    }

    suspend fun getImMessageListByGroup(
        group: GroupInfo,
        page: Int = 1,
        pageSize: Int = 20
    ): List<IMMessage<*>>? = withContext(Dispatchers.IO) {
        PurpleLogger.current.d(TAG, "getImMessageListByGroup, group:$group")
        val flatImMessageList = flatImMessageDao.getFlatImMessageByGroupId(
            group.groupId,
            pageSize,
            (page - 1) * pageSize
        ).reversed()
        if (flatImMessageList.isEmpty()) {
            return@withContext null
        }
        val toInfo =
            MessageToInfo(
                IMMessage.TYPE_O2M,
                group.iconUrl,
                null,
                group.bioId,
                group.bioName
            )
        toInfo.bioUrl = group.bioUrl

        val uids = flatImMessageList.distinctBy { it.uid }.map { it.uid }

        val userInfoList = getUserInfoByUids(uids)
        if (userInfoList.isEmpty()) {
            return@withContext null
        }
        val userInfoMap =
            userInfoList.associateBy { it.uid }

        val imMessageList = flatImMessageList.mapNotNull { flatImMessage ->

            val messageFromUserInfo = userInfoMap[flatImMessage.uid]

            val fromInfo = MessageFromInfo(
                flatImMessage.uid,
                messageFromUserInfo?.bioName,
                messageFromUserInfo?.avatarUrl,
                UserRole.ROLE_UNDEFINED
            )

            fromInfo.bioUrl = messageFromUserInfo?.bioUrl

            IMMessageGenerator.generateByLocalDb(flatImMessage, fromInfo, toInfo)
        }
        return@withContext imMessageList
    }

    suspend fun getImMessageListByApplication(
        application: Application,
        page: Int = 1,
        pageSize: Int = 20
    ): List<IMMessage<*>>? = withContext(Dispatchers.IO) {
        PurpleLogger.current.d(TAG, "getImMessageListByApplication, application:$application")
        val flatImMessageList = flatImMessageDao.getFlatImMessageByGroupId(
            application.bioId,
            pageSize,
            (page - 1) * pageSize
        ).reversed()
        if (flatImMessageList.isEmpty()) {
            return@withContext null
        }
        val toInfo =
            MessageToInfo(
                IMMessage.TYPE_O2M,
                application.iconUrl,
                null,
                application.bioId,
                application.bioName,
            )
        toInfo.bioUrl = application.bioUrl

        val uids = flatImMessageList.distinctBy { it.uid }.map { it.uid }

        val userInfoList = getUserInfoByUids(uids)
        if (userInfoList.isEmpty()) {
            return@withContext null
        }
        val userInfoMap =
            userInfoList.associateBy { it.uid }

        val imMessageList = flatImMessageList.mapNotNull { flatImMessage ->

            val messageFromUserInfo = userInfoMap[flatImMessage.uid]

            val fromInfo = MessageFromInfo(
                flatImMessage.uid,
                messageFromUserInfo?.bioName,
                messageFromUserInfo?.avatarUrl,
                UserRole.ROLE_UNDEFINED
            )

            fromInfo.bioUrl = messageFromUserInfo?.bioUrl

            IMMessageGenerator.generateByLocalDb(flatImMessage, fromInfo, toInfo)
        }
        return@withContext imMessageList
    }

    /**
     * Messages of an agent conversation. Agent messages live in the normal message
     * table, marked with `toType = agent` and the stable agent id as `toId`.
     */
    suspend fun getImMessageListByAgent(
        agentInfo: GenerativeAISessions.AIModelInfo,
        page: Int = 1,
        pageSize: Int = 20,
    ): List<IMMessage<*>>? = withContext(Dispatchers.IO) {
        val flatImMessageList = flatImMessageDao.getFlatImMessageByAgentId(
            agentInfo.bioId,
            pageSize,
            (page - 1) * pageSize
        ).reversed()
        if (flatImMessageList.isEmpty()) {
            return@withContext null
        }
        val loggedUserInfo = LocalAccountManager.userInfo
        val agentFromInfo = MessageFromInfo(
            agentInfo.bioId,
            agentInfo.bioName,
            null
        ).apply { bioUrl = agentInfo.bioUrl }
        val loggedFromInfo = MessageFromInfo(
            loggedUserInfo.uid,
            loggedUserInfo.bioName,
            loggedUserInfo.avatarUrl,
            loggedUserInfo.roles
        ).apply { bioUrl = loggedUserInfo.bioUrl }
        val agentToInfo = MessageToInfo(
            IMMessage.TYPE_AGENT,
            agentInfo.bioUrl?.toString(),
            null,
            agentInfo.bioId,
            agentInfo.bioName
        ).apply { bioUrl = agentInfo.bioUrl }
        val loggedToInfo = MessageToInfo(
            IMMessage.TYPE_O2O,
            loggedUserInfo.avatarUrl,
            loggedUserInfo.roles,
            loggedUserInfo.bioId,
            loggedUserInfo.bioName
        ).apply { bioUrl = loggedUserInfo.bioUrl }
        flatImMessageList.mapNotNull { flatImMessage ->
            val fromLoggedUser = flatImMessage.uid == loggedUserInfo.uid
            IMMessageGenerator.generateByLocalDb(
                flatImMessage,
                messageFromInfo = if (fromLoggedUser) loggedFromInfo else agentFromInfo,
                messageToInfo = if (fromLoggedUser) agentToInfo else loggedToInfo
            )
        }
    }

    suspend fun deleteAgentConversation(agentId: String) = withContext(Dispatchers.IO) {
        flatImMessageDao.deleteFlatImMessagesByAgentId(agentId)
    }

    private suspend fun getUserInfoByUids(uids: List<String>): List<UserInfo> = withContext(
        Dispatchers.IO
    ) {
        PurpleLogger.current.d(TAG, "getUserInfoByUids, uids:$uids")
        val userInfoList = userInfoDao.getUserInfoByUids(*uids.toTypedArray())
        PictureUrlMapper.mapPictureUrl(userInfoList)
        return@withContext userInfoList
    }

    companion object {

        private const val TAG = "FlatImMessageRepository"

        private var INSTANCE: FlatImMessageRepository? = null

        fun getInstance(): FlatImMessageRepository {
            return INSTANCE ?: synchronized(this) {
                val repository = FlatImMessageRepository(
                    FlatImMessageDao.getInstance(),
                    UserInfoDao.getInstance(),
                    GroupInfoDao.getInstance(),
                    UserRelationDao.getInstance()
                )
                INSTANCE = repository
                repository
            }
        }
    }
}