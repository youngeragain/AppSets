package xcj.app.appsets.im

import com.rabbitmq.client.AMQP
import com.rabbitmq.client.BlockedListener
import com.rabbitmq.client.BuiltinExchangeType
import com.rabbitmq.client.CancelCallback
import com.rabbitmq.client.Channel
import com.rabbitmq.client.ConnectionFactory
import com.rabbitmq.client.DeliverCallback
import com.rabbitmq.client.Delivery
import com.rabbitmq.client.Recoverable
import com.rabbitmq.client.RecoveryListener
import com.rabbitmq.client.impl.recovery.AutorecoveringConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import xcj.app.appsets.account.LocalAccountManager
import xcj.app.appsets.im.message.IMMessage
import xcj.app.appsets.im.message.MessageSendInfo
import xcj.app.appsets.settings.AppSetsModuleSettings
import xcj.app.appsets.usecase.ConversationUseCase
import xcj.app.appsets.usecase.RelationsUseCase
import xcj.app.starter.android.util.LocalMessenger
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.test.LocalApplication
import xcj.app.starter.test.LocalPurpleCoroutineScope
import java.util.UUID
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

class RabbitMQBroker : MessageBroker<RabbitMQBrokerConfig>,
    DeliverCallback, CancelCallback,
    RecoveryListener, BlockedListener {

    companion object {
        private const val TAG = "RabbitMQBroker"
    }

    private lateinit var property: RabbitMQBrokerProperty

    private var connection: AutorecoveringConnection? = null

    private var channel: Channel? = null

    private var queueName: String? = null

    private var uid: String? = null

    private var brokerDeliveryMode = 2//1->non-persistent, 2->persistent

    /** RabbitMQ channels are not thread safe; every channel operation goes through it. */
    private val channelMutex = Mutex()

    /** Group exchanges the current queue is bound to; used to unbind removed groups. */
    private val boundGroupIds: MutableSet<String> = mutableSetOf()

    /**
     * One message at a time: chat ordering matters and the ack/nack of a delivery must
     * not interleave with the next message.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val consumerDispatcher = Dispatchers.IO.limitedParallelism(1)

    fun isConnected(): Boolean {
        return checkConnection()
    }

    override suspend fun retry() {
        if (!::property.isInitialized) {
            return
        }
        updateUserChannel(property)
    }

    /**
     * start point
     */
    override suspend fun bootstrap(config: RabbitMQBrokerConfig) {
        return updateUserChannel(config.getRabbitProperty())
    }

    private suspend fun updateUserChannel(property: RabbitMQBrokerProperty) {
        PurpleLogger.current.d(TAG, "updateUserChannel")
        withContext(Dispatchers.IO) {
            this@RabbitMQBroker.property = property
            val userGroupsChanged = true
            val loggedUserUid = LocalAccountManager.userInfo.uid
            val userChanged = uid != loggedUserUid
            uid = loggedUserUid
            basicConnect()
            handleUserChannel(userChanged, userGroupsChanged)
        }
    }

    suspend fun updateImGroupBindIfNeeded() {
        PurpleLogger.current.d(TAG, "updateImGroupBindIfNeeded")
        if (!::property.isInitialized) {
            return
        }
        updateUserChannel(property)
    }

    override suspend fun close() {
        withContext(Dispatchers.IO) {
            deleteUserQueue()
            closeConnection()
        }
    }

    private suspend fun deleteUserQueue() {
        if (!checkConnection()) {
            return
        }
        if (queueName.isNullOrEmpty()) {
            return
        }
        runCatching {
            channelMutex.withLock {
                channel?.queueDelete(queueName)
            }
        }.onSuccess {
            PurpleLogger.current.d(TAG, "deleteUserQueue, success")
        }.onFailure {
            PurpleLogger.current.d(TAG, "deleteUserQueue, failed")
        }
    }

    private fun closeConnection() {
        runCatching {
            connection?.removeBlockedListener(this)
            connection?.removeRecoveryListener(this)
            channel?.close()
            connection?.close()
            channel = null
            connection = null
            queueName = null
            uid = null
            boundGroupIds.clear()
        }.onSuccess {
            BrokerTest.pushImState(ImState.Offline())
            PurpleLogger.current.d(TAG, "closeConnection, success")
        }.onFailure {
            PurpleLogger.current.d(TAG, "closeConnection, failed")
        }
    }

    override fun handleBlocked(reason: String?) {
        PurpleLogger.current.d(TAG, "handleBlocked, reason:$reason")
    }

    override fun handleUnblocked() {
        PurpleLogger.current.d(TAG, "handleUnblocked")
    }

    override fun handleRecovery(recoverable: Recoverable?) {
        PurpleLogger.current.d(TAG, "handleRecovery")
        BrokerTest.pushImState(ImState.Online())
    }

    override fun handleRecoveryStarted(recoverable: Recoverable?) {
        PurpleLogger.current.d(TAG, "handleRecoveryStarted")
        BrokerTest.pushImState(ImState.Offline())
    }

    private suspend fun basicConnect() {
        if (checkConnection()) {
            PurpleLogger.current.d(
                TAG,
                "basicConnect! connection is connected, return"
            )
            return
        }
        PurpleLogger.current.d(
            TAG,
            "basicConnect, start, rabbit host:port: ${property.host}:${property.port}"
        )

        val factory = ConnectionFactory().apply {
            host = property.host
            port = property.port
            username = property.username
            password = property.password
            virtualHost = property.virtualHost
            connectionTimeout = 10_000
            handshakeTimeout = 10_000
            netty()
            setNetworkRecoveryInterval(500)//millis seconds, 0.5s
            //requestedHeartbeat = 10//seconds
        }
        val maxAttempts = 3
        repeat(maxAttempts) { attempt ->
            try {
                val autoRecoveringConnection =
                    factory.newConnection() as AutorecoveringConnection
                autoRecoveringConnection.addRecoveryListener(this)
                autoRecoveringConnection.addBlockedListener(this)
                connection = autoRecoveringConnection
                channel = autoRecoveringConnection.createChannel()
                BrokerTest.pushImState(ImState.Online())
                PurpleLogger.current.d(
                    TAG,
                    "basicConnect, final connection connected!"
                )
                return
            } catch (exception: Exception) {
                PurpleLogger.current.d(
                    TAG,
                    "basicConnect, attempt:${attempt + 1}/$maxAttempts, exception! ${exception.message}"
                )
                runCatching {
                    channel?.close()
                    connection?.close()
                }
                channel = null
                connection = null
                if (attempt < maxAttempts - 1) {
                    delay(1000L * (attempt + 1))
                }
            }
        }
        BrokerTest.pushImState(ImState.Offline())
        PurpleLogger.current.d(TAG, "basicConnect, failed after $maxAttempts attempts")
    }

    private suspend fun handleUserChannel(userChanged: Boolean, groupsChanged: Boolean) {
        if (userChanged) {
            runCatching {
                fullDeclare()
            }.onFailure {
                PurpleLogger.current.d(
                    TAG,
                    "handleUserChannel, fullDeclare exception! ${it.message}"
                )
            }
        } else if (groupsChanged) {
            runCatching {
                someDeclare()
            }.onFailure {
                PurpleLogger.current.d(
                    TAG,
                    "handleUserChannel, someDeclare exception! ${it.message}"
                )
            }
        }
    }

    private fun checkConnection(): Boolean {
        val autoRecoveringConnection = connection
        if (autoRecoveringConnection == null) {
            PurpleLogger.current.d(TAG, "checkConnection, connection is null, return")
            return false
        }
        if (!autoRecoveringConnection.isOpen) {
            PurpleLogger.current.d(TAG, "checkConnection, connection is not open, return")
            return false
        }
        val channel = channel
        if (channel == null) {
            PurpleLogger.current.d(TAG, "checkConnection, channel is null, return")
            return false
        }
        if (!channel.isOpen) {
            PurpleLogger.current.d(TAG, "checkConnection, channel is not open, return")
            return false
        }
        return true
    }

    private suspend fun someDeclare() {
        if (!checkConnection()) {
            PurpleLogger.current.d(TAG, "someDeclare, connection not ready， return")
            return
        }
        PurpleLogger.current.d(TAG, "someDeclare, start")
        val channel = channel ?: return
        val queueName = this.queueName ?: return
        val routingKey = "${property.routingKeyPrefix}${property.queuePrefix}${uid}"
        val allExchanges: MutableList<Triple<String, String, BuiltinExchangeType>> = mutableListOf()

        RelationsUseCase.getInstance().getGroupIds().forEach {
            val exchange =
                Triple(it, "${property.groupExchangePrefix}$it", BuiltinExchangeType.FANOUT)
            allExchanges.add(exchange)
        }

        val currentGroupIds = RelationsUseCase.getInstance().getGroupIds()
        val removedGroupIds = boundGroupIds - currentGroupIds
        channelMutex.withLock {
            // Leaving a group used to keep the queue bound, so the device kept
            // receiving messages of groups it was no longer part of.
            removedGroupIds.forEach { groupId ->
                runCatching {
                    channel.queueUnbind(
                        queueName,
                        "${property.groupExchangePrefix}$groupId",
                        routingKey
                    )
                }.onFailure {
                    PurpleLogger.current.d(
                        TAG,
                        "someDeclare, unbind group:$groupId failed! ${it.message}"
                    )
                }
            }
            allExchanges.forEach { exchange ->
                PurpleLogger.current.d(
                    TAG,
                    "someDeclare, exchange:${exchange.second}, type:${exchange.third}"
                )
                channel.exchangeDeclare(exchange.second, exchange.third, false, false, null)
                channel.queueBind(queueName, exchange.second, routingKey)
                if (exchange.third == BuiltinExchangeType.FANOUT) {
                    channel.exchangeBind(
                        exchange.second,
                        property.groupExchangeParent,
                        "msg.to.group_${exchange.first}"
                    )
                }
            }
        }
        boundGroupIds.clear()
        boundGroupIds.addAll(currentGroupIds)
        PurpleLogger.current.d(TAG, "someDeclare, final")
    }

    private suspend fun fullDeclare() {
        if (!checkConnection()) {
            PurpleLogger.current.d(TAG, "fullDeclare, connection not ready, return")
            return
        }
        PurpleLogger.current.d(TAG, "fullDeclare, start")
        val channel = channel ?: return
        val uid = uid ?: return
        val queueName = "${property.queuePrefix}${uid}_CUUID_${UUID.randomUUID()}"
        this.queueName = queueName
        val routingKey = "${property.routingKeyPrefix}${property.queuePrefix}${uid}"

        channel.queueDeclare(queueName, false, true, false, null)

        channel.exchangeDeclare(property.groupExchangeParent, BuiltinExchangeType.TOPIC, true)

        channel.exchangeDeclare(property.groupSubRootExchange, BuiltinExchangeType.FANOUT, true)


        channel.exchangeBind(property.groupExchangeParent, property.groupSubRootExchange, "")

        val allExchanges: MutableList<Triple<String, String, BuiltinExchangeType>> = mutableListOf()
        allExchanges.add(
            Triple(
                uid,
                "${property.groupExchangePrefix}$uid",
                BuiltinExchangeType.FANOUT
            )
        )
        RelationsUseCase.getInstance().getGroupIds().forEach {
            val exchange =
                Triple(it, "${property.groupExchangePrefix}$it", BuiltinExchangeType.FANOUT)
            allExchanges.add(exchange)
        }

        channelMutex.withLock {
            allExchanges.forEach { exchange ->
                PurpleLogger.current.d(
                    TAG,
                    "fullDeclare, exchange:${exchange.second}, type:${exchange.third}"
                )
                channel.exchangeDeclare(exchange.second, exchange.third, false, false, null)
                channel.queueBind(queueName, exchange.second, routingKey)
                if (exchange.third == BuiltinExchangeType.FANOUT) {
                    channel.exchangeBind(
                        exchange.second,
                        property.groupExchangeParent,
                        "msg.to.group_${exchange.first}"
                    )
                }
            }
            // Manual ack: a message is only acknowledged after it has been stored and
            // handed to the conversation state. Auto-ack dropped messages whenever
            // processing failed or the process died in between.
            channel.basicConsume(queueName, false, this@RabbitMQBroker, this@RabbitMQBroker)
        }
        boundGroupIds.clear()
        boundGroupIds.addAll(RelationsUseCase.getInstance().getGroupIds())
        PurpleLogger.current.d(TAG, "fullDeclare, final")
    }

    override fun handle(consumerTag: String?) {
        PurpleLogger.current.d(TAG, "message consume cancel, consume tag is:$consumerTag!")
    }

    override fun handle(consumerTag: String?, message: Delivery?) {
        PurpleLogger.current.d(
            TAG,
            "message delivery from rabbitmq!, consume tag is:$consumerTag, message:$message"
        )
        if (message == null) {
            return
        }
        val deliveryTag = message.envelope.deliveryTag
        // Serial consumer: the conversation state relies on processing order.
        LocalPurpleCoroutineScope.current.launch(consumerDispatcher) {
            try {
                val imMessage = IMMessageGenerator.generateByReceived(message)
                if (imMessage == null) {
                    // Malformed payload: ack it so it does not poison the queue.
                    ackDelivery(deliveryTag)
                    return@launch
                }
                ConversationUseCase.getInstance()
                    .onMessage(LocalApplication.current, imMessage, false)
                LocalMessenger.post(MessageBrokerConstants.MESSAGE_KEY_ON_IM_MESSAGE, imMessage)
                ackDelivery(deliveryTag)
            } catch (throwable: Throwable) {
                PurpleLogger.current.e(
                    TAG,
                    "consume message failed: ${throwable.message}",
                    throwable
                )
                nackDelivery(deliveryTag, requeue = !message.envelope.isRedeliver)
            }
        }
    }

    private suspend fun ackDelivery(deliveryTag: Long) {
        runCatching {
            channelMutex.withLock {
                channel?.basicAck(deliveryTag, false)
            }
        }.onFailure {
            PurpleLogger.current.e(TAG, "ack failed: ${it.message}", it)
        }
    }

    private suspend fun nackDelivery(deliveryTag: Long, requeue: Boolean) {
        runCatching {
            channelMutex.withLock {
                channel?.basicNack(deliveryTag, false, requeue)
            }
        }.onFailure {
            PurpleLogger.current.e(TAG, "nack failed: ${it.message}", it)
        }
    }

    @OptIn(ExperimentalEncodingApi::class)
    override suspend fun sendMessage(imObj: IMObj, imMessage: IMMessage<*>): Boolean {
        if (!checkConnection()) {
            PurpleLogger.current.d(
                TAG,
                "sendMessage, broker connection not ready! return"
            )
            imMessage.updateSending(
                MessageSendInfo(
                    isSent = false,
                    failureReason = "connection not ready!"
                )
            )
            return false
        }
        val channel = channel
        if (channel == null) {
            imMessage.updateSending(
                MessageSendInfo(
                    isSent = false,
                    failureReason = "channel not ready!"
                )
            )
            return false
        }

        return withContext(Dispatchers.IO) {
            PurpleLogger.current.d(TAG, "sendMessage")
            val properties = AMQP.BasicProperties.Builder().apply {
                timestamp(imMessage.timestamp)
                type(imMessage.messageType)
                deliveryMode(brokerDeliveryMode)

                val headers = mutableMapOf<String, Any?>()
                headers[IMMessage.HEADER_MESSAGE_MESSAGE_DELIVERY_TYPE] =
                    AppSetsModuleSettings.get().imMessageDeliveryType
                headers[IMMessage.HEADER_MESSAGE_ID] = imMessage.id
                headers[IMMessage.HEADER_MESSAGE_UID] = imMessage.fromInfo.uid
                headers[IMMessage.HEADER_MESSAGE_NAME] = imMessage.fromInfo.bioName
                headers[IMMessage.HEADER_MESSAGE_NAME_BASE64] =
                    Base64.encode(imMessage.fromInfo.bioName.toByteArray())
                headers[IMMessage.HEADER_MESSAGE_AVATAR_URL] =
                    imMessage.fromInfo.avatarUrl
                headers[IMMessage.HEADER_MESSAGE_ROLES] = imMessage.fromInfo.roles

                if (!imMessage.messageGroupTag.isNullOrEmpty()) {
                    headers[IMMessage.HEADER_MESSAGE_MESSAGE_GROUP_TAG] =
                        imMessage.messageGroupTag
                }
                if (imMessage.toInfo.bioId.isNotEmpty()) {
                    headers[IMMessage.HEADER_MESSAGE_TO_ID] = imMessage.toInfo.bioId
                }
                if (!imMessage.toInfo.bioName.isNullOrEmpty()) {
                    headers[IMMessage.HEADER_MESSAGE_TO_NAME] = imMessage.toInfo.bioName
                    headers[IMMessage.HEADER_MESSAGE_TO_NAME_BASE64] =
                        imMessage.toInfo.bioName?.let {
                            Base64.encode(it.toByteArray())
                        }
                }
                if (imMessage.toInfo.toType.isNotEmpty()) {
                    headers[IMMessage.HEADER_MESSAGE_TO_TYPE] = imMessage.toInfo.toType
                }
                if (!imMessage.toInfo.iconUrl.isNullOrEmpty()) {
                    headers[IMMessage.HEADER_MESSAGE_TO_ICON_URL] =
                        imMessage.toInfo.iconUrl
                }
                if (!imMessage.toInfo.roles.isNullOrEmpty()) {
                    headers[IMMessage.HEADER_MESSAGE_TO_ROLES] = imMessage.toInfo.roles
                }

                headers(headers)
            }.build()
            val exchange = property.groupSubRootExchange
            val routingKey = "msg.to.group_${imObj.id}"
            val contentBytes =
                IMMessageGenerator.makeMessageMetadataAsJsonString(imMessage).toByteArray()
            PurpleLogger.current.d(
                TAG,
                "sendMessage, exchange:$exchange, routingKey:$routingKey"
            )
            runCatching {
                channelMutex.withLock {
                    channel.basicPublish(exchange, routingKey, properties, contentBytes)
                }
                imMessage.updateSending(MessageSendInfo(isSent = true))
                true
            }.getOrElse {
                PurpleLogger.current.e(TAG, "sendMessage, failed, ${it.message}")
                imMessage.updateSending(
                    MessageSendInfo(
                        isSent = false,
                        failureReason = it.localizedMessage
                    )
                )
                false
            }
        }
    }
}
