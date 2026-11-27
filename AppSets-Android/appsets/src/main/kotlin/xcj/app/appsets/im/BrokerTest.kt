package xcj.app.appsets.im

import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import xcj.app.appsets.account.LocalAccountManager
import xcj.app.appsets.im.message.IMMessage
import xcj.app.appsets.settings.ModuleConfig
import xcj.app.appsets.usecase.SystemUseCase
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.test.LocalPurpleCoroutineScope
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

object BrokerTest {

    private const val TAG = "BrokerTest"

    private val broker = RabbitMQBroker()

    private val startMutex = Mutex()

    @Volatile
    private var retryScheduled = false

    private const val CONNECT_RETRY_DELAY_MS = 30_000L

    val imStateFlow: StateFlow<ImState> = MutableStateFlow(ImState.Offline())

    fun pushImState(imState: ImState) {
        (imStateFlow as MutableStateFlow).value = imState
    }

    fun isConnected(): Boolean {
        return broker.isConnected()
    }

    suspend fun start() {
        startMutex.withLock {
            startInternal()
        }
        scheduleRetryIfNeeded()
    }

    /**
     * Keeps trying to bring the IM connection up. Startup can race with the broker
     * configuration download, so a single failed attempt used to leave IM offline until
     * some unrelated event triggered another start.
     */
    private fun scheduleRetryIfNeeded() {
        if (retryScheduled || !LocalAccountManager.isLogged() || broker.isConnected()) {
            return
        }
        retryScheduled = true
        runCatching {
            LocalPurpleCoroutineScope.current.launch {
                delay(CONNECT_RETRY_DELAY_MS)
                retryScheduled = false
                start()
            }
        }.onFailure {
            retryScheduled = false
            PurpleLogger.current.e(TAG, "scheduleRetryIfNeeded failed: ${it.message}", it)
        }
    }

    @OptIn(ExperimentalEncodingApi::class)
    private suspend fun startInternal() {
        PurpleLogger.current.d(TAG, "start")
        if (!LocalAccountManager.isLogged()) {
            PurpleLogger.current.d(
                TAG,
                "start, failed! because of use not login! return"
            )
            return
        }

        if (broker.isConnected()) {
            PurpleLogger.current.d(TAG, "start, broker already connected, return")
            return
        }

        if (ModuleConfig.isNeedUpdateImBrokerProperties()) {
            // The broker config is fetched asynchronously during startup. If the
            // data-sync worker finishes first, make sure it is available before
            // deciding that IM cannot start.
            SystemUseCase.getInstance().updateIMBrokerProperties()
        }

        val appConfig = ModuleConfig.moduleConfiguration
        if (appConfig.imBrokerProperties.isEmpty()) {
            PurpleLogger.current.d(
                TAG,
                "start, failed!" +
                        " because of imBrokerProperties isNullOrEmpty, return"
            )
            return
        }
        PurpleLogger.current.d(
            TAG,
            "start, AppConfig.appConfiguration.imBrokerProperties:${appConfig.imBrokerProperties}"
        )

        val decodeConfig =
            Base64.decode(appConfig.imBrokerProperties.toByteArray())
                .decodeToString()
        PurpleLogger.current.d(
            TAG,
            "start, decodeConfig:$decodeConfig"
        )
        if (decodeConfig.isEmpty()) {
            PurpleLogger.current.d(
                TAG,
                "start, failed!" +
                        " decode RabbitProperties get null, return"
            )
            return
        }
        runCatching {
            val jsonObject = Gson().fromJson<JsonObject>(
                decodeConfig,
                JsonObject::class.java
            )
            PurpleLogger.current.d(
                TAG,
                "start, configMap:${jsonObject}"
            )
            val rabbitMqBrokerConfig = RabbitMQBrokerConfig(
                RabbitMQBrokerProperty(
                    host = jsonObject["rabbit-host"].asString,
                    port = jsonObject["rabbit-port"].asInt,
                    username = jsonObject["rabbit-admin-username"].asString,
                    password = jsonObject["rabbit-admin-password"].asString,
                    virtualHost = jsonObject["rabbit-virtual-host"].asString,
                    queuePrefix = jsonObject["queue-prefix"].asString,
                    routingKeyPrefix = jsonObject["routing-key-prefix"].asString,
                    groupExchangePrefix = "one2many-fanout-",
                    groupExchangeParent = "one2many-topic",
                    groupRootExchange = "one2many-fanout-root",
                    groupSubRootExchange = "one2many-fanout-subroot"
                )
            )
            rabbitMqBrokerConfig
        }.onSuccess { config ->
            broker.bootstrap(config)
        }.onFailure {
            PurpleLogger.current.d(
                TAG,
                "start, failed!" +
                        " RabbitProperties map get failed, ${it.message}\n ${it.stackTraceToString()}"
            )
        }
    }

    suspend fun sendMessage(imObj: IMObj, imMessage: IMMessage<*>): Boolean {
        PurpleLogger.current.d(TAG, "sendMessage")
        return broker.sendMessage(imObj, imMessage)
    }

    suspend fun close() {
        broker.close()
    }

    suspend fun updateImGroupBindIfNeeded() {
        broker.updateImGroupBindIfNeeded()
    }

}