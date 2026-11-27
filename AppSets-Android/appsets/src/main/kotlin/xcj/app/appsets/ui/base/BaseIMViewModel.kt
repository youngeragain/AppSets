package xcj.app.appsets.ui.base

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import xcj.app.appsets.account.LocalAccountManager
import xcj.app.appsets.annotation.CallStep
import xcj.app.appsets.im.BrokerTest
import xcj.app.appsets.im.MessageBrokerConstants
import xcj.app.appsets.im.message.IMMessage
import xcj.app.appsets.purple_module.ModuleConstant
import xcj.app.appsets.server.repository.AppSetsRepository
import xcj.app.appsets.server.repository.ScreenRepository
import xcj.app.appsets.server.repository.UserRepository
import xcj.app.appsets.ui.compose.content_selection.ContentSelectionRequest
import xcj.app.appsets.ui.compose.content_selection.ContentSelectionResult
import xcj.app.appsets.usecase.ConversationUseCase
import xcj.app.appsets.usecase.GroupInfoUseCase
import xcj.app.appsets.usecase.MediaAudioRecorderUseCase
import xcj.app.appsets.usecase.MediaRemoteExoUseCase
import xcj.app.appsets.usecase.NowSpaceContentUseCase
import xcj.app.appsets.usecase.ScreenUseCase
import xcj.app.appsets.usecase.SystemUseCase
import xcj.app.appsets.usecase.ThirdPartUseCase
import xcj.app.appsets.usecase.UserInfoUseCase
import xcj.app.appsets.worker.LastSyncWorker
import xcj.app.compose_share.ui.viewmodel.VisibilityComposeStateViewModel
import xcj.app.starter.android.util.LocalMessenger
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.test.AndroidContexts
import xcj.app.starter.test.LocalPurple

abstract class BaseIMViewModel : VisibilityComposeStateViewModel() {

    companion object {
        private const val TAG = "BaseIMViewModel"
        private const val PURPLE_READY_TIMEOUT_MS = 5_000L
    }

    @Volatile
    private var sessionInitJob: Job? = null

    @Volatile
    private var isSessionInitialized = false

    val systemUseCase: SystemUseCase = SystemUseCase.getInstance()

    val nowSpaceContentUseCase: NowSpaceContentUseCase = NowSpaceContentUseCase()
    val userInfoUseCase: UserInfoUseCase =
        UserInfoUseCase(
            UserRepository.getInstance(),
            AppSetsRepository.getInstance()
        )
    val groupInfoUseCase: GroupInfoUseCase = GroupInfoUseCase(
        UserRepository.getInstance()
    )
    val screensUseCase: ScreenUseCase = ScreenUseCase(
        ScreenRepository.getInstance()
    )
    val conversationUseCase: ConversationUseCase = ConversationUseCase.getInstance()

    val mediaRemoteExoUseCase: MediaRemoteExoUseCase = MediaRemoteExoUseCase(
        AppSetsRepository.getInstance()
    )
    val mediaAudioRecorderUseCase: MediaAudioRecorderUseCase = MediaAudioRecorderUseCase()

    init {
        conversationUseCase.setNowSpaceContentUseCase(nowSpaceContentUseCase)
    }

    @CallStep(1)
    open fun onActivityCreated(activity: ComponentActivity) {
        PurpleLogger.current.d(TAG, "onActivityCreated")
        observeSomeThingsOnCreated(activity)
        doActionsOnCreated()
        mediaRemoteExoUseCase.setLifecycleOwner(activity)
        mediaAudioRecorderUseCase.setLifecycleOwner(activity)
        initializeSession(activity)
    }

    @CallStep(2)
    open fun observeSomeThingsOnCreated(activity: ComponentActivity) {
        PurpleLogger.current.d(TAG, "observeSomeThingsOnCreated")

        LocalMessenger.observe<String, ContentSelectionRequest>(
            activity,
            ModuleConstant.MESSAGE_KEY_ON_CONTENT_SELECTION_CLOSE
        ) { contentSelectionRequest ->
            onContentSelectSheetClosed(contentSelectionRequest)
        }

        LocalMessenger.observe<String, ContentSelectionRequest>(
            activity,
            ModuleConstant.MESSAGE_KEY_ON_CONTENT_SELECT_REQUEST
        ) { contentSelectionRequest ->
            onContentSelectionRequest(contentSelectionRequest)
        }

        LocalMessenger.observe<String, ContentSelectionResult<*>>(
            activity,
            ModuleConstant.MESSAGE_KEY_ON_CONTENT_SELECT_RESULT
        ) { contentSelectionResult ->
            onContentSelectionResult(contentSelectionResult)
        }

        LocalMessenger.observe<String, IMMessage<*>>(
            activity,
            MessageBrokerConstants.MESSAGE_KEY_ON_IM_MESSAGE
        ) { iMMessage ->
            PurpleLogger.current.d(TAG, "MESSAGE_KEY_ON_IM_MESSAGE, iMMessage:$iMMessage")
        }

        LocalMessenger.observe<String, String>(
            activity,
            LocalAccountManager.MESSAGE_KEY_ON_APP_TOKEN_GOT
        ) {
            PurpleLogger.current.d(TAG, "MESSAGE_KEY_ON_APP_TOKEN_GOT")
        }

        LocalMessenger.observe<String, Boolean>(
            activity,
            AndroidContexts.MESSAGE_KEY_ON_APP_GO_BACKGROUND
        ) { isAppInBackground ->
            PurpleLogger.current.d(TAG, "isAppInBackground:$isAppInBackground")
            SystemUseCase.startIMServiceIfNeeded(activity, isAppInBackground)
        }

        LocalMessenger.observe<String, String>(
            activity,
            LocalAccountManager.MESSAGE_KEY_ON_LOGIN
        ) { loginBy ->
            if (loginBy == LocalAccountManager.LOGIN_BY_NEW) {
                SystemUseCase.startServiceToSyncAllFromServer(activity)
            } else if (loginBy == LocalAccountManager.LOGIN_BY_RESTORE) {
                SystemUseCase.startServiceToSyncAllFromLocal(activity)
            }
            viewModelScope.launch {
                BrokerTest.start()
            }
        }

        LocalMessenger.observe<String, Boolean>(
            activity,
            LastSyncWorker.MESSAGE_KEY_DATA_SYNC_FINISH
        ) {
            viewModelScope.launch {
                conversationUseCase.initSessionsIfNeeded()
                BrokerTest.start()
                BrokerTest.updateImGroupBindIfNeeded()
            }
        }
    }

    @CallStep(3)
    open fun doActionsOnCreated() {
        PurpleLogger.current.d(TAG, "doActionsOnCreated")
    }

    @CallStep(4)
    private fun initializeSession(activity: ComponentActivity) {
        if (isSessionInitialized || sessionInitJob?.isActive == true) {
            return
        }
        sessionInitJob = viewModelScope.launch {
            PurpleLogger.current.d(TAG, "initializeSession")
            LocalAccountManager.restoreLoginStatusStateIfNeeded(notifyLogin = false)
            // Local agents and their settings are independent from the login state.
            conversationUseCase.restoreAgentSessionsIfNeeded()

            val cachedAppToken = LocalAccountManager.restoreAppTokenIfNeeded()
            if (cachedAppToken.isNullOrEmpty()) {
                if (!systemUseCase.initAppTokenWithRetry()) {
                    PurpleLogger.current.e(
                        TAG,
                        "initializeSession, app token is unavailable, stop loading home data"
                    )
                    return@launch
                }
            } else {
                // Use the cached app token for the first frame, then refresh it in background.
                launch {
                    systemUseCase.initAppTokenWithRetry()
                }
            }

            ThirdPartUseCase.newInstance().initSimpleFileIO()

            // Settings and module-dependent work below must wait for Purple.
            val purpleReady = try {
                withTimeoutOrNull(PURPLE_READY_TIMEOUT_MS) {
                    LocalPurple.current.awaitReady()
                }
            } catch (cancellationException: CancellationException) {
                throw cancellationException
            } catch (throwable: Throwable) {
                PurpleLogger.current.e(TAG, "wait for Purple readiness failed", throwable)
                null
            }
            if (purpleReady == null) {
                PurpleLogger.current.e(
                    TAG,
                    "Purple not ready within ${PURPLE_READY_TIMEOUT_MS}ms, continue with defaults"
                )
            }
            // The restored avatar could not be signed before FileIO was available.
            runCatching {
                LocalAccountManager.refreshUserBioUrlIfNeeded()
            }.onFailure {
                PurpleLogger.current.e(
                    TAG,
                    "refreshUserBioUrlIfNeeded failed: ${it.message}",
                    it
                )
            }
            LocalAccountManager.notifyLoginRestoredIfNeeded()
            // Do not depend on WorkManager's data-sync callback for IM: some
            // networks are reported as partially connected and the sync work can
            // be delayed indefinitely. BrokerTest is idempotent.
            launch {
                BrokerTest.start()
            }
            doActionWhenFileIOInitialed(activity)
            isSessionInitialized = true
        }
    }

    @CallStep(5)
    open suspend fun doActionWhenFileIOInitialed(context: Context) {
        PurpleLogger.current.d(TAG, "doActionWhenFileIOInitialed")
        systemUseCase.restoreLoginStatusStateIfNeeded()
    }

    open fun onContentSelectSheetClosed(
        contentSelectionRequest: ContentSelectionRequest
    ) {

    }

    /**
     * 请求选择内容时
     */
    open fun onContentSelectionRequest(
        contentSelectionRequest: ContentSelectionRequest
    ) {

    }

    /**
     * 选择内容后
     */
    open fun onContentSelectionResult(
        contentSelectionResult: ContentSelectionResult<*>
    ) {

    }
}