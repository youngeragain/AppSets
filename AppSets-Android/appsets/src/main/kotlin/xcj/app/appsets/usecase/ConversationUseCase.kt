package xcj.app.appsets.usecase

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.RemoteInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import xcj.app.appsets.account.LocalAccountManager
import xcj.app.appsets.account.UserAccountStateAware
import xcj.app.appsets.db.room.repository.AgentProfileRepository
import xcj.app.appsets.db.room.repository.FlatImMessageRepository
import xcj.app.appsets.db.room.repository.GroupInfoRepository
import xcj.app.appsets.db.room.repository.UserInfoRepository
import xcj.app.appsets.im.Bio
import xcj.app.appsets.im.BrokerTest
import xcj.app.appsets.im.ConversationState
import xcj.app.appsets.im.GenerativeAISessions
import xcj.app.appsets.im.IMMessageGenerator
import xcj.app.appsets.im.IMObj
import xcj.app.appsets.im.ImState
import xcj.app.appsets.im.InputSelector
import xcj.app.appsets.im.MessageStatus
import xcj.app.appsets.im.Session
import xcj.app.appsets.im.message.IMMessage
import xcj.app.appsets.im.message.MessageSendInfo
import xcj.app.appsets.im.message.MessageSending
import xcj.app.appsets.util.ktx.toast
import xcj.app.appsets.im.message.SystemMessage
import xcj.app.appsets.im.message.parseFromImObj
import xcj.app.appsets.im.message.parseToImObj
import xcj.app.appsets.im.model.FriendRequestFeedbackJson
import xcj.app.appsets.im.model.GroupJoinRequestFeedbackJson
import xcj.app.appsets.notification.NotificationPusher
import xcj.app.appsets.server.model.Application
import xcj.app.appsets.server.model.GroupInfo
import xcj.app.appsets.server.model.UserInfo
import xcj.app.appsets.server.model.UserRole
import xcj.app.appsets.ui.model.state.NowSpaceContent
import xcj.app.compose_share.dynamic.ComposeLifecycleAware
import xcj.app.starter.android.util.LocalMessenger
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.test.LocalPurple
import xcj.app.starter.test.LocalPurpleCoroutineScope
import xcj.app.starter.test.SimplePurpleForAndroidContext
import kotlin.math.absoluteValue

sealed interface SessionState {
    object None : SessionState
    data class Normal(
        val session: Session
    ) : SessionState
}

class ConversationUseCase
private constructor() : ComposeLifecycleAware, UserAccountStateAware {

    companion object {
        private const val TAG = "ConversationUseCase"
        const val MESSAGE_KEY_SESSIONS_INIT_RESULT = "sessions_init_result"
        const val MESSAGE_PAGE_SIZE = 100
        const val AI = "ai"
        const val USER = "user"
        const val GROUP = "group"
        const val SYSTEM = "system"

        private var INSTANCE: ConversationUseCase? = null

        @Synchronized
        fun getInstance(): ConversationUseCase {
            return INSTANCE ?: run {
                val useCase = ConversationUseCase()
                INSTANCE = useCase
                useCase
            }
        }
    }

    private var sessionsInitTimes = 0

    /** Serializes outbox flushes so a message is never published twice concurrently. */
    private val outboxMutex = Mutex()
    private var outboxObserverStarted = false

    /** Persisted agents are restored once per process. */
    private var agentSessionsInitialized = false
    private val agentRestoreMutex = Mutex()

    /**
     * Session currently displayed by the chat page. Only this one is considered "read"
     * while messages arrive; closing the page clears it.
     */
    @Volatile
    private var foregroundSessionId: String? = null

    private var mNotificationPusher: NotificationPusher? = null
    private val sessionsMap: MutableMap<String, MutableList<Session>> = mutableMapOf()
    val currentTab: MutableState<String> = mutableStateOf(AI)

    val isShowActions: MutableState<Boolean> = mutableStateOf(false)
    private var lastSessionState: SessionState = SessionState.None

    val currentSessionState: MutableState<SessionState> = mutableStateOf(SessionState.None)
    val complexContentSendingState: MutableState<Boolean> = mutableStateOf(false)

    private var nowSpaceContentUseCase: NowSpaceContentUseCase? = null

    init {
        sessionsMap[SYSTEM] = mutableStateListOf()
        sessionsMap[USER] = mutableStateListOf()
        sessionsMap[GROUP] = mutableStateListOf()
        sessionsMap[AI] = mutableStateListOf()
    }

    fun setNowSpaceContentUseCase(nowSpaceContentUseCase: NowSpaceContentUseCase) {
        this.nowSpaceContentUseCase = nowSpaceContentUseCase
    }

    /**
     * @param imObj 用户或群组imObj,没有找到对应的session，则创建一个session
     */
    private fun findSessionByImObj(imObj: IMObj? = null): Session? {
        PurpleLogger.current.d(
            TAG,
            "findSessionByImObj, imObj:${imObj}"
        )
        if (imObj == null) {
            val currentSessionState = currentSessionState.value
            if (currentSessionState is SessionState.None) {
                PurpleLogger.current.d(
                    TAG,
                    "findSessionByImObj, imObj is null and session is null, return"
                )
            }
            return (currentSessionState as? SessionState.Normal)?.session
        }

        when (imObj) {
            is IMObj.IMSingle -> {
                val userRoles = imObj.userRoles
                if (userRoles != null) {
                    if (userRoles.contains(UserRole.ROLE_ADMIN)) {
                        return getOrCreateSession(sessionsMap, SYSTEM, imObj)
                    }
                }

                return getOrCreateSession(sessionsMap, USER, imObj)
            }

            is IMObj.IMGroup -> {
                return getOrCreateSession(sessionsMap, GROUP, imObj)
            }
        }
    }

    private fun getOrCreateSession(
        container: Map<String, MutableList<Session>>,
        type: String,
        imObj: IMObj,
    ): Session? {
        if (!container.containsKey(type)) {
            return null
        }
        val sessions = container[type]
        if (sessions == null) {
            return null
        }
        for (session in sessions) {
            if (session.id == imObj.id) {
                return session
            }
        }
        val session = Session(imObj, ConversationState())
        sessions.add(0, session)
        return session
    }

    fun updateCurrentSessionBySessionId(sessionId: String) {
        PurpleLogger.current.d(
            TAG,
            "updateCurrentSessionBySessionId, sessionId:${sessionId}"
        )
        val session: Session? = getSessionBySessionId(sessionId)
        if (session == null) {
            PurpleLogger.current.d(
                TAG,
                "updateCurrentSessionBySessionId, session is null for sessionId:$sessionId, return!"
            )
            return
        }
        updateCurrentSessionBySession(session)
    }

    fun updateCurrentSessionBySession(session: Session) {
        PurpleLogger.current.d(
            TAG,
            "updateCurrentSessionBySession, session:${session}"
        )
        updateCurrentSession(session)
    }

    fun updateCurrentSessionByUserInfo(userInfo: UserInfo) {
        PurpleLogger.current.d(TAG, "updateCurrentSessionByUserInfo, userinfo:${userInfo}")
        updateCurrentSessionByBio(userInfo)
    }

    fun updateCurrentSessionByGroupInfo(groupInfo: GroupInfo) {
        PurpleLogger.current.d(TAG, "updateCurrentSessionByGroupInfo, groupInfo:${groupInfo}")
        updateCurrentSessionByBio(groupInfo)
    }

    fun updateCurrentSessionByBio(bio: Bio) {
        PurpleLogger.current.d(
            TAG,
            "updateCurrentSessionByBio, bio:${bio}"
        )
        val session = findSessionByImObj(IMObj.fromBio(bio))
        if (session == null) {
            PurpleLogger.current.d(
                TAG,
                "updateCurrentSessionByBio, session is not found, return"
            )
            return
        }
        updateCurrentSession(session)
        val ifNeeded =
            RelationsUseCase.getInstance().updateRelatedGroupIfNeeded(bio)
        if (ifNeeded) {
            LocalPurpleCoroutineScope.current.launch {
                BrokerTest.updateImGroupBindIfNeeded()
            }
        }
    }

    fun updateCurrentSession(session: Session?) {
        val oldState = currentSessionState.value
        PurpleLogger.current.d(TAG, "updateCurrentSession, old:$oldState, new:$session")
        if (session == null) {
            lastSessionState = currentSessionState.value
            currentSessionState.value = SessionState.None
        } else {
            nowSpaceContentUseCase?.removeContentIf { nowSpaceContents ->
                nowSpaceContents.firstOrNull { nowSpaceContent ->
                    nowSpaceContent is NowSpaceContent.IMMessage && nowSpaceContent.session.id == session.id
                }
            }
            currentSessionState.value = SessionState.Normal(session)
        }
    }

    private fun getSessionBySessionId(sessionId: String): Session? {
        return sessionsMap.values.flatten().firstOrNull { it.id == sessionId }
    }

    /**
     * @param isLocal msg是从本机发送
     */
    suspend fun onMessage(
        context: Context,
        imMessage: IMMessage<*>,
        isLocal: Boolean,
        session: Session? = null,
    ) {
        PurpleLogger.current.d(
            TAG,
            "onMessage, isLocal:$isLocal, session:${session ?: currentSessionState.value}"
        )
        if (isLocal) {
            // Never rely on the global "current session" for a send: the message may
            // belong to another session (notification reply, quick actions, ...).
            val targetSession = session
                ?: (currentSessionState.value as? SessionState.Normal)?.session
                ?: return
            enqueueOutgoingMessage(context, targetSession, imMessage)
            return
        }
        val targetSession: Session = findSessionByImMessage(context, imMessage) ?: return
        addMessageToSession(context, targetSession, imMessage)
        saveMessageToLocalDB(imMessage)
        val isOwnMessage = imMessage.fromInfo.uid == LocalAccountManager.userInfo.uid
        if (!isOwnMessage) {
            markUnreadIfNeeded(targetSession)
            showNotificationForImMessages(context, targetSession, imMessage)
        }
    }

    /**
     * Counts a message as unread unless the user is currently looking at that
     * conversation in the foreground.
     */
    private fun markUnreadIfNeeded(session: Session) {
        val appInBackground = runCatching {
            (LocalPurple.current as SimplePurpleForAndroidContext)
                .isApplicationInBackground()
        }.getOrDefault(false)
        if (foregroundSessionId == session.id && !appInBackground) {
            session.markRead()
        } else {
            session.markUnread()
        }
    }

    private fun findSessionByImMessage(context: Context, imMessage: IMMessage<*>): Session? {
        PurpleLogger.current.d(
            TAG,
            "findSessionByImMessage, imMessage:${imMessage}"
        )
        val fromImObj = imMessage.parseFromImObj()
        if (fromImObj == null) {
            PurpleLogger.current.d(
                TAG,
                "findSessionByImMessage, parseFromImObj return null, return"
            )
            return null
        }
        when (fromImObj) {
            is IMObj.IMSingle -> {
                if (fromImObj.id == LocalAccountManager.userInfo.uid) {
                    //自己的其他设备发送的单聊消息,需要解析toImObj信息对应到相应的Session
                    val toImObj = imMessage.parseToImObj()
                    if (toImObj == null) {
                        return null
                    }
                    val session = findSessionByImObj(toImObj)
                    if (session == null) {
                        PurpleLogger.current.d(
                            TAG,
                            "findSessionByImMessage, session is not found 1, return"
                        )
                        return null
                    }

                    return session
                } else {
                    //来自他人的单聊消息
                    val session = findSessionByImObj(fromImObj)//获取消息From信息对应的Session
                    if (session == null) {
                        PurpleLogger.current.d(
                            TAG,
                            "findSessionByImMessage, session is not found 2, return"
                        )
                        return null
                    }
                    if (imMessage is SystemMessage) {
                        toHandleSystemMessageIfNeeded(context, session, imMessage)
                    }

                    return session
                }
            }

            is IMObj.IMGroup -> {
                //群组消息直接添加
                val session = findSessionByImObj(fromImObj)//获取消息From信息对应的Session
                if (session == null) {
                    PurpleLogger.current.d(
                        TAG,
                        "findSessionByImMessage, session is not found 3, return"
                    )
                    return null
                }

                return session
            }
        }
    }

    private fun addMessageToSession(
        context: Context,
        session: Session,
        imMessage: IMMessage<*>,
    ) {
        session.conversationState.addMessage(imMessage)
    }

    private fun toHandleSystemMessageIfNeeded(
        context: Context,
        session: Session,
        imMessage: SystemMessage,
    ) {
        val systemContentInterface = imMessage.systemContentInterface
        when (systemContentInterface) {
            is FriendRequestFeedbackJson -> {
                PurpleLogger.current.d(
                    TAG,
                    "toHandleSystemMessageIfNeeded, FriendRequestFeedbackJson:${systemContentInterface.isAccept}"
                )
                if (systemContentInterface.isAccept) {
                    SystemUseCase.startServiceToSyncFriendsFromServer(context)
                }
            }

            is GroupJoinRequestFeedbackJson -> {
                PurpleLogger.current.d(
                    TAG,
                    "toHandleSystemMessageIfNeeded, GroupJoinRequestFeedbackJson:${systemContentInterface.isAccept}"
                )
                if (systemContentInterface.isAccept) {
                    SystemUseCase.startServiceToSyncGroupsFromServer(context)
                }
            }

            else -> {

            }
        }
    }

    private suspend fun showNotificationForImMessages(
        context: Context,
        session: Session,
        imMessage: IMMessage<*>,
    ) {
        PurpleLogger.current.d(TAG, "showNotificationForImMessages")
        if (imMessage.fromInfo.uid == LocalAccountManager.userInfo.uid) {
            PurpleLogger.current.d(
                TAG,
                "showNotificationForImMessages, message from myself, return!"
            )
            return
        }
        addMessageToNowSpaceIfNeeded(context, session, imMessage)
        val notificationPusher = getNotificationPusher()
        pushNotificationIfNeeded(context, notificationPusher, session, imMessage)
    }

    private fun addMessageToNowSpaceIfNeeded(
        context: Context,
        session: Session,
        imMessage: IMMessage<*>,
    ) {
        val nowSpaceContentUseCase = nowSpaceContentUseCase
        if (nowSpaceContentUseCase == null) {
            return
        }
        // No floating message card while the conversation is on screen.
        if (foregroundSessionId == session.id) {
            return
        }

        nowSpaceContentUseCase.replaceOrAddContent { nowSpaceContents ->
            val oldNowSpaceContentOfIMMessage = nowSpaceContents.firstOrNull { nowSpaceContent ->
                nowSpaceContent is NowSpaceContent.IMMessage
            }
            val newNowSpaceContentOfIMMessage = NowSpaceContent.IMMessage(session, imMessage)
            oldNowSpaceContentOfIMMessage to newNowSpaceContentOfIMMessage
        }
    }

    private fun getNotificationPusher(): NotificationPusher {
        if (mNotificationPusher == null) {
            mNotificationPusher = NotificationPusher()
        }
        return mNotificationPusher!!
    }

    private suspend fun saveMessageToLocalDB(imMessage: IMMessage<*>) {
        if (imMessage.fromInfo.roles?.contains(UserRole.ROLE_ADMIN) == true) {
            return
        }
        runCatching {
            FlatImMessageRepository.getInstance()
                .saveImMessage(imMessage)
        }.onFailure {
            PurpleLogger.current.e(TAG, "saveMessageToLocalDB, failed, ${it.message}")
        }
    }

    fun sendMessage(context: Context, inputSelector: Int, content: Any, session: Session? = null) {
        if (!LocalAccountManager.isLogged()) {
            PurpleLogger.current.d(TAG, "sendMessage, user not logged! return")
            return
        }
        val currentSessionState = currentSessionState.value
        val currentSession = (currentSessionState as? SessionState.Normal)?.session
        val sessionOverride = session ?: currentSession
        if (sessionOverride == null) {
            PurpleLogger.current.d(TAG, "sendMessage, session object is null! return")
            return
        }
        ensureOutboxObserver()
        LocalPurpleCoroutineScope.current.launch {
            if (InputSelector.isComplex(inputSelector)) {
                complexContentSendingState.value = true
            }
            try {
                val imMessage = runCatching {
                    IMMessageGenerator.generateBySend(
                        context,
                        sessionOverride,
                        inputSelector,
                        content
                    )
                }.onFailure {
                    PurpleLogger.current.e(
                        TAG,
                        "sendMessage, ImMessageGenerator generate error! ${it.message}",
                        it
                    )
                }.getOrNull()

                if (imMessage == null) {
                    // Generation/upload failures used to be silent; tell the user.
                    context.getString(xcj.app.appsets.R.string.failure).toast()
                    return@launch
                }
                enqueueOutgoingMessage(context, sessionOverride, imMessage)
            } finally {
                if (InputSelector.isComplex(inputSelector)) {
                    complexContentSendingState.value = false
                }
            }
        }
    }

    /**
     * Writes the message to the local outbox, shows it in the session and lets the
     * outbox deliver it. The database is written first, so the message survives a
     * connection drop or a process kill.
     */
    private suspend fun enqueueOutgoingMessage(
        context: Context,
        session: Session,
        imMessage: IMMessage<*>,
    ) {
        if (session.imObj.bio is GenerativeAISessions.AIModelInfo) {
            // AI sessions are in-memory only and handled by the AI session itself.
            GenerativeAISessions.handleSessionNewMessage(session, imMessage)
            return
        }
        val sending = imMessage.messageSending
            ?: MessageSending().also { imMessage.messageSending = it }
        sending.updateSendInfo(MessageSendInfo(isSent = false))
        session.conversationState.addMessage(imMessage)
        runCatching {
            FlatImMessageRepository.getInstance().saveImMessage(
                imMessage,
                status = MessageStatus.SENDING
            )
        }.onFailure {
            PurpleLogger.current.e(
                TAG,
                "enqueueOutgoingMessage, persist failed: ${it.message}",
                it
            )
            context.getString(xcj.app.appsets.R.string.failure).toast()
        }
        flushOutbox()
    }

    /**
     * Delivers every pending outbox row, oldest first. Stops at the first failure so
     * the remaining messages are retried later instead of being sent out of order.
     */
    private suspend fun flushOutbox() {
        if (!LocalAccountManager.isLogged()) {
            return
        }
        outboxMutex.withLock {
            if (!BrokerTest.isConnected()) {
                PurpleLogger.current.d(TAG, "flushOutbox, broker not connected, keep pending")
                return
            }
            val pending = runCatching {
                FlatImMessageRepository.getInstance().getPendingImMessages()
            }.onFailure {
                PurpleLogger.current.e(
                    TAG,
                    "flushOutbox, load pending failed: ${it.message}",
                    it
                )
            }.getOrElse { return }
            if (pending.isEmpty()) {
                return
            }
            PurpleLogger.current.d(TAG, "flushOutbox, pending:${pending.size}")
            for (message in pending) {
                val recipient = message.parseToImObj()
                if (recipient == null) {
                    markMessageFailed(message, "invalid recipient")
                    continue
                }
                val sending = message.messageSending
                    ?: MessageSending().also { message.messageSending = it }
                val sent = runCatching {
                    BrokerTest.sendMessage(recipient, message)
                }.getOrDefault(false)
                if (sent) {
                    markMessageSent(message)
                } else {
                    markMessageFailed(message, sending.sendInfoState.value?.failureReason)
                    // The connection is probably gone; keep the rest queued.
                    break
                }
            }
        }
    }

    private suspend fun markMessageSent(message: IMMessage<*>) {
        updateLoadedMessageSendInfo(message.id, MessageSendInfo(isSent = true))
        runCatching {
            FlatImMessageRepository.getInstance().updateImMessageStatus(
                message.id,
                MessageStatus.SENT,
                0,
                null
            )
        }.onFailure {
            PurpleLogger.current.e(TAG, "markMessageSent failed: ${it.message}", it)
        }
    }

    private suspend fun markMessageFailed(message: IMMessage<*>, reason: String?) {
        updateLoadedMessageSendInfo(
            message.id,
            MessageSendInfo(isSent = false, failureReason = reason)
        )
        runCatching {
            FlatImMessageRepository.getInstance().updateImMessageStatus(
                message.id,
                MessageStatus.FAILED,
                1,
                reason
            )
        }.onFailure {
            PurpleLogger.current.e(TAG, "markMessageFailed failed: ${it.message}", it)
        }
    }

    private fun updateLoadedMessageSendInfo(messageId: String, info: MessageSendInfo) {
        sessionsMap.values.forEach { sessions ->
            sessions.forEach { session ->
                val message =
                    session.conversationState.messages.firstOrNull { it.id == messageId }
                if (message != null) {
                    val sending = message.messageSending
                        ?: MessageSending().also { message.messageSending = it }
                    sending.updateSendInfo(info)
                    return
                }
            }
        }
    }

    /** Retries a failed message (used by the failure bubble in the chat). */
    fun retryMessage(message: IMMessage<*>) {
        if (!LocalAccountManager.isLogged()) {
            return
        }
        val sending = message.messageSending
            ?: MessageSending().also { message.messageSending = it }
        sending.updateSendInfo(MessageSendInfo(isSent = false))
        ensureOutboxObserver()
        LocalPurpleCoroutineScope.current.launch {
            runCatching {
                FlatImMessageRepository.getInstance().saveImMessage(
                    message,
                    status = MessageStatus.SENDING
                )
            }.onFailure {
                PurpleLogger.current.e(TAG, "retryMessage, persist failed: ${it.message}", it)
            }
            flushOutbox()
        }
    }

    /**
     * Flushes the outbox whenever the broker comes back online. Started lazily
     * because the global coroutine scope is provided after startup.
     */
    private fun ensureOutboxObserver() {
        if (outboxObserverStarted) {
            return
        }
        outboxObserverStarted = true
        runCatching {
            LocalPurpleCoroutineScope.current.launch {
                BrokerTest.imStateFlow.collect { state ->
                    if (state is ImState.Online && LocalAccountManager.isLogged()) {
                        flushOutbox()
                    }
                }
            }
        }.onFailure {
            outboxObserverStarted = false
            PurpleLogger.current.e(
                TAG,
                "ensureOutboxObserver failed: ${it.message}",
                it
            )
        }
    }

    /** Marks the session as read and clears its notification. */
    fun onSessionOpened(context: Context, session: Session) {
        foregroundSessionId = session.id
        session.markRead()
        runCatching {
            getNotificationPusher().cancelNotification(
                context,
                session.id.hashCode().absoluteValue
            )
        }
    }

    /** The chat page left the screen: further messages are unread again. */
    fun onSessionClosed(session: Session) {
        if (foregroundSessionId == session.id) {
            foregroundSessionId = null
        }
    }

    fun currentTabSessions(): MutableList<Session> {
        return sessionsMap[currentTab.value] ?: mutableListOf<Session>()
    }

    fun updateCurrentTab(tab: String) {
        currentTab.value = tab
    }

    override fun onUserLogout(by: String?) {
        LocalPurpleCoroutineScope.current.launch {
            currentSessionState.value = SessionState.None
            sessionsMap.values.forEach(MutableCollection<*>::clear)
            currentTab.value = USER
        }
    }

    suspend fun initSessionsIfNeeded(force: Boolean = true) {
        PurpleLogger.current.d(TAG, "initSessionsIfNeeded")
        // Pending outbox messages must be flushed as soon as the IM connection is up,
        // even if the user does not send anything in this session.
        ensureOutboxObserver()
        if (force || sessionsInitTimes == 0) {
            initSessions()
        }
        restoreAgentSessionsIfNeeded()
    }

    /**
     * Restores the agents the user added from the market, together with the first page
     * of their conversations. Runs once per process; later agent additions are in
     * memory and persisted immediately.
     */
    suspend fun restoreAgentSessionsIfNeeded() {
        if (agentSessionsInitialized) {
            return
        }
        // Startup and the data-sync callback can both call this; without the lock the
        // two runs interleave at the database suspension point and insert the same
        // agent twice (duplicate lazy-list keys).
        agentRestoreMutex.withLock {
            if (agentSessionsInitialized) {
                return
            }
            restoreAgentSessionsLocked()
        }
    }

    private suspend fun restoreAgentSessionsLocked() {
        runCatching {
            val profiles = AgentProfileRepository.getInstance().getAll()
            if (profiles.isNotEmpty()) {
                val aiSessions = sessionsMap[AI] ?: return@runCatching
                val existing = aiSessions.associateBy { it.id }
                aiSessions.clear()
                profiles.distinctBy { it.bioId }.forEach { agentInfo ->
                    val session = existing[agentInfo.bioId]
                        ?: Session(IMObj.fromBio(agentInfo), ConversationState())
                    session.imObj = IMObj.fromBio(agentInfo)
                    session.conversationState.reset()
                    fillPagedAgentMessages(agentInfo, session, page = 1)
                    aiSessions.add(session)
                }
                agentSettingsRevision.value += 1
            }
            agentSessionsInitialized = true
        }.onFailure {
            // The database may not be ready yet on the very first call; leave the flag
            // unset so the next call retries.
            PurpleLogger.current.e(TAG, "restoreAgentSessions failed: ${it.message}", it)
        }
    }

    private suspend fun fillPagedAgentMessages(
        agentInfo: GenerativeAISessions.AIModelInfo,
        session: Session,
        page: Int,
    ) {
        val messages = runCatching {
            FlatImMessageRepository.getInstance()
                .getImMessageListByAgent(agentInfo, page, MESSAGE_PAGE_SIZE)
        }.getOrNull()
        if (messages.isNullOrEmpty()) {
            session.conversationState.hasMoreMessages = false
            return
        }
        if (page <= 1) {
            session.conversationState.addMessages(messages)
        } else {
            session.conversationState.addOlderMessages(messages)
        }
        session.conversationState.loadedPage = page
        session.conversationState.hasMoreMessages = messages.size >= MESSAGE_PAGE_SIZE
    }

    private suspend fun initSessions() {
        PurpleLogger.current.d(TAG, "initSessions")
        runCatching {
            // Keep the existing Session instances: the chat page holds one of them and
            // rebuilding them orphaned the open conversation (new messages went into a
            // fresh object the UI never saw).
            val existingSessions = sessionsMap.values
                .flatten()
                .associateBy { it.id }
            // AI/SYSTEM sessions are in-memory only and must not be dropped by a sync.
            sessionsMap[USER]?.clear()
            sessionsMap[GROUP]?.clear()
            //User sessions
            val userSessions = sessionsMap[USER]!!
            val userInfoRepository = UserInfoRepository.getInstance()
            userInfoRepository.getRelatedUserList().let { users ->
                PurpleLogger.current.d(
                    TAG,
                    "initSessions, RelatedUsers:${users}"
                )
                fillImMessageToSessions(userSessions, users, existingSessions)
            }
            userInfoRepository.getUnRelatedUserList().let { users ->
                PurpleLogger.current.d(
                    TAG,
                    "initSessions, UnRelatedUsers:${users}"
                )
                fillImMessageToSessions(userSessions, users, existingSessions)
            }

            //Group sessions
            val groupSessions = sessionsMap[GROUP]!!
            val groupsRoomRepository = GroupInfoRepository.getInstance()
            groupsRoomRepository.getRelatedGroupList().let { groups ->
                PurpleLogger.current.d(
                    TAG,
                    "initSessions, relatedGroups:${groups}"
                )
                fillImMessageToSessions(groupSessions, groups, existingSessions)
            }

            val unRelatedGroupList =
                groupsRoomRepository.getUnRelatedGroupList()
            val predicate: (GroupInfo) -> Boolean =
                { it.bioId.startsWith(Application.BIO_ID_PREFIX) }

            unRelatedGroupList.filterNot(predicate).let { filteredGroups ->
                PurpleLogger.current.d(
                    TAG,
                    "initSessions, UnRelatedGroups[Group]:${filteredGroups}"
                )
                fillImMessageToSessions(groupSessions, filteredGroups, existingSessions)
            }

            //Application sessions
            unRelatedGroupList.filter(predicate).let { filteredGroups ->
                PurpleLogger.current.d(
                    TAG,
                    "initSessions, UnRelatedGroups[Application]:${filteredGroups}"
                )
                val applications = filteredGroups.map { group ->
                    Application.basic(
                        group.bioId.substringAfter(Application.BIO_ID_PREFIX),
                        group.bioName,
                        group.iconUrl
                    )
                }
                fillImMessageToSessions(groupSessions, applications, existingSessions)
            }
        }.onSuccess {
            PurpleLogger.current.d(TAG, "initSessions successful!")
            sessionsInitTimes += 1
            LocalMessenger.post(MESSAGE_KEY_SESSIONS_INIT_RESULT, true)
        }.onFailure {
            LocalMessenger.post(MESSAGE_KEY_SESSIONS_INIT_RESULT, false)
            PurpleLogger.current.d(
                TAG,
                "initSessions failed, ${it.message}"
            )
        }
    }

    private suspend fun fillImMessageToSessions(
        sessionList: MutableList<Session>,
        bioList: List<Bio>,
        existingSessions: Map<String, Session> = emptyMap(),
    ) {
        if (bioList.isEmpty()) {
            PurpleLogger.current.d(
                TAG,
                "fillImMessageToSessions, bioList isEmpty, return"
            )
            return
        }
        bioList.mapTo(sessionList) { bio ->
            val imObj = IMObj.fromBio(bio)
            val session = existingSessions[imObj.id]
            if (session != null) {
                // Reuse the instance so an open chat stays connected to the same
                // ConversationState, and reload page 1 into it.
                session.imObj = imObj
                session.conversationState.reset()
                fillPagedImMessageToSession(bio, session, page = 1, pageSize = MESSAGE_PAGE_SIZE)
                session
            } else {
                Session(imObj, ConversationState()).also {
                    fillPagedImMessageToSession(bio, it, page = 1, pageSize = MESSAGE_PAGE_SIZE)
                }
            }
        }
    }

    suspend fun loadMoreMessagesIfNeeded(session: Session): Boolean {
        val conversationState = session.conversationState
        if (!conversationState.hasMoreMessages || conversationState.isLoadingMoreMessages) {
            return false
        }
        conversationState.isLoadingMoreMessages = true
        return try {
            val nextPage = conversationState.loadedPage + 1
            fillPagedImMessageToSession(
                session.imObj.bio,
                session,
                page = nextPage,
                pageSize = MESSAGE_PAGE_SIZE
            )
            conversationState.hasMoreMessages
        } catch (cancellationException: CancellationException) {
            throw cancellationException
        } catch (exception: Exception) {
            PurpleLogger.current.e(
                TAG,
                "loadMoreMessagesIfNeeded failed:${exception.message}"
            )
            conversationState.hasMoreMessages
        } finally {
            conversationState.isLoadingMoreMessages = false
        }
    }

    private suspend fun fillPagedImMessageToSession(
        bio: Bio,
        session: Session,
        page: Int,
        pageSize: Int,
    ) {
        val imMessageList = when (bio) {
            is UserInfo -> {
                FlatImMessageRepository.getInstance()
                    .getImMessageListByUser(bio, page, pageSize)
            }

            is GroupInfo -> {
                FlatImMessageRepository.getInstance()
                    .getImMessageListByGroup(bio, page, pageSize)
            }

            is Application -> {
                FlatImMessageRepository.getInstance()
                    .getImMessageListByApplication(bio, page, pageSize)
            }

            else -> null
        }
        PurpleLogger.current.d(
            TAG,
            "fillPageImMessageToSessions, " +
                    "bio:$bio, " +
                    "page:$page, " +
                    "pageSize:$pageSize, " +
                    "imMessageList size:${imMessageList?.size}"
        )
        if (imMessageList.isNullOrEmpty()) {
            session.conversationState.loadedPage = page
            session.conversationState.hasMoreMessages = false
            return
        }
        if (page <= 1) {
            session.conversationState.addMessages(imMessageList)
        } else {
            session.conversationState.addOlderMessages(imMessageList)
        }
        session.conversationState.loadedPage = page
        session.conversationState.hasMoreMessages = imMessageList.size >= pageSize
    }

    fun getAllSimpleSessionsCount(): Int {
        return (sessionsMap[AI]?.size ?: 0) +
                (sessionsMap[USER]?.size ?: 0) +
                (sessionsMap[GROUP]?.size ?: 0)
    }

    fun getAllSimpleSessionsByKeywords(keywords: String? = null): List<Session> {
        val currentSession =
            (currentSessionState.value as? SessionState.Normal)?.session ?: return emptyList()
        val overrideKeywords = if (getAllSimpleSessionsCount() > 2) {
            keywords
        } else {
            null
        }
        PurpleLogger.current.d(TAG, "getAllSimpleSessionsByKeywords, keywords:$keywords")

        val sessions = mutableListOf<Session>()
        sessionsMap.forEach {
            if (it.key != SYSTEM) {
                sessions.addAll(it.value)
            }
        }
        sessions.removeIf {
            if (it == currentSession) {
                true
            } else if (!overrideKeywords.isNullOrEmpty()) {
                !it.imObj.name.contains(overrideKeywords)
            } else {
                false
            }
        }
        return sessions.distinctBy { it.id }
    }

    fun toggleShowAddActions() {
        isShowActions.value = !isShowActions.value
    }

    @SuppressLint("MissingPermission")
    private fun handleSystemNotificationForReplyImMessage(context: Context, intent: Intent) {
        PurpleLogger.current.d(TAG, "handleSystemNotificationForReplyImMessage")
        val imMessageId = intent.getStringExtra(IMMessage.KEY_IM_MESSAGE_ID)
        val sessionId = intent.getStringExtra(IMMessage.KEY_SESSION_ID)
        val imMessageNotificationId =
            intent.getIntExtra(IMMessage.KEY_IM_MESSAGE_NOTIFICATION_ID, -1)
        PurpleLogger.current.d(
            TAG,
            "handleSystemNotificationForReplyImMessage, " +
                    "imMessageId:$imMessageId, " +
                    "sessionId:$sessionId, " +
                    "imMessageNotificationId:$imMessageNotificationId"
        )
        if (imMessageId.isNullOrEmpty()) {
            return
        }
        if (sessionId.isNullOrEmpty()) {
            return
        }
        if (imMessageNotificationId == -1) {
            return
        }
        val session: Session? = getSessionBySessionId(sessionId)
        if (session == null) {
            PurpleLogger.current.d(
                TAG,
                "handleSystemNotificationForReplyImMessage, session is null for sessionId:$sessionId, return!"
            )
            return
        }
        updateCurrentSessionBySession(session)
        val resultsBundle = RemoteInput.getResultsFromIntent(intent)
        val userInputContent =
            resultsBundle?.getCharSequence(NotificationPusher.REMOTE_BUILDER_KEY_IM_INPUT)
        PurpleLogger.current.d(
            TAG,
            "handleSystemNotificationForReplyImMessage, resultsBundle:$resultsBundle, userInputContent:$userInputContent"
        )
        if (userInputContent.isNullOrEmpty() || userInputContent.isBlank()) {
            PurpleLogger.current.d(
                TAG,
                "handleSystemNotificationForReplyImMessage, userInputContent is null or empty, or blank, return!"
            )
            return
        }
        getNotificationPusher().cancelNotification(context, imMessageNotificationId)
        sendMessage(context, InputSelector.TEXT, userInputContent)
    }

    private suspend fun pushNotificationIfNeeded(
        context: Context,
        notificationPusher: NotificationPusher,
        session: Session,
        imMessage: IMMessage<*>,
    ) {
        PurpleLogger.current.d(TAG, "pushNotificationIfNeeded")
        notificationPusher.pushConversionNotification(context, session, imMessage)
    }

    inline fun <reified T : IMMessage<*>> findCurrentSessionMessagesByMessageType(type: String): List<T> {
        val currentSessionState = currentSessionState.value
        if (currentSessionState !is SessionState.Normal) {
            return emptyList()
        }
        val session = currentSessionState.session
        return session.conversationState.messages
            .filter { imMessage -> imMessage.messageType == type }
            .filterIsInstance<T>()
    }

    override fun onComposeDispose(by: String?) {
        PurpleLogger.current.d(TAG, "onComposeDispose, by:$by")
    }

    /**
     * Adds an agent conversation, reusing the existing session (messages, unread
     * state and settings) when the same agent is added again.
     */
    fun addAIGCSessionIfAbsent(session: Session) {
        val aiSessions = sessionsMap[AI] ?: return
        val existing = aiSessions.firstOrNull { it.id == session.id }
        // Remove every entry with this id: older builds could leave duplicates behind
        // (and duplicate ids crash keyed lazy lists).
        aiSessions.removeAll { it.id == session.id }
        val sessionToKeep = existing ?: session
        aiSessions.add(0, sessionToKeep)
        persistAgentProfile(sessionToKeep)
    }

    private fun persistAgentProfile(session: Session) {
        val agentInfo = session.imObj.bio as? GenerativeAISessions.AIModelInfo ?: return
        LocalPurpleCoroutineScope.current.launch {
            runCatching {
                AgentProfileRepository.getInstance().save(agentInfo)
            }.onFailure {
                PurpleLogger.current.e(TAG, "persistAgentProfile failed: ${it.message}", it)
            }
        }
    }

    /** Saves edited agent settings and asks the lists to re-read the profile. */
    fun saveAgentSettings(agentInfo: GenerativeAISessions.AIModelInfo) {
        notifyAgentSettingsChanged()
        LocalPurpleCoroutineScope.current.launch {
            runCatching {
                AgentProfileRepository.getInstance().save(agentInfo)
            }.onFailure {
                PurpleLogger.current.e(TAG, "saveAgentSettings failed: ${it.message}", it)
            }
        }
    }

    /** Removes an agent, its settings and its stored conversation. */
    fun deleteAgentSession(session: Session) {
        sessionsMap[AI]?.removeAll { it.id == session.id }
        if ((currentSessionState.value as? SessionState.Normal)?.session?.id == session.id) {
            currentSessionState.value = SessionState.None
        }
        notifyAgentSettingsChanged()
        LocalPurpleCoroutineScope.current.launch {
            runCatching {
                AgentProfileRepository.getInstance().delete(session.id)
                FlatImMessageRepository.getInstance().deleteAgentConversation(session.id)
            }.onFailure {
                PurpleLogger.current.e(TAG, "deleteAgentSession failed: ${it.message}", it)
            }
        }
    }

    /**
     * Bumped whenever an agent's profile/instructions change. Lists that render agent
     * names or avatars read it so the new values show up immediately.
     */
    val agentSettingsRevision: MutableState<Int> = mutableStateOf(0)

    fun notifyAgentSettingsChanged() {
        agentSettingsRevision.value += 1
    }

    fun currentSession(): Session? {
        return (currentSessionState.value as? SessionState.Normal)?.session
    }

    fun findSessionById(sessionId: String): Session? {
        return sessionsMap.values.flatten().firstOrNull { it.id == sessionId }
    }

    /** Clears the loaded messages of a session (used by agent settings). */
    fun clearSessionMessages(session: Session) {
        session.conversationState.reset()
    }

    fun getRecentSessions(limit: Int = 4): List<Session> {
        val sessions = getAllSessions().sortedByDescending {
            it.latestIMMessage?.timestamp?.time ?: 0
        }
        return if (sessions.size <= limit) {
            sessions
        } else {
            sessions.subList(0, limit)
        }
    }

    fun getAllSessions(): List<Session> {
        val sessions = sessionsMap.values.flatten()
        return sessions
    }

    fun getSessionsByTab(tabType: String): List<Session> {
        val sessions = sessionsMap[tabType] ?: return emptyList()
        // Conversations are ordered by their latest message (new empty sessions fall
        // back to their creation time). Previously the list kept insertion order, so
        // an incoming message never moved its conversation to the top.
        // `distinctBy` protects the keyed lazy lists from duplicate session ids.
        return sessions.distinctBy { it.id }.sortedByDescending { session ->
            session.latestIMMessage?.timestamp?.time ?: session.createTime
        }
    }
}