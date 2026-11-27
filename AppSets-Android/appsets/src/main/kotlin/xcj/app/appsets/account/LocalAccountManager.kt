package xcj.app.appsets.account

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xcj.app.appsets.db.room.AppDatabase
import xcj.app.appsets.im.BrokerTest
import xcj.app.appsets.purple_module.ModuleConstant
import xcj.app.appsets.server.model.UserInfo
import xcj.app.appsets.ui.model.state.AccountStatus
import xcj.app.appsets.util.PictureUrlMapper
import xcj.app.starter.android.ModuleHelper
import xcj.app.starter.android.util.LocalMessenger
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.foundation.Identifiable
import xcj.app.starter.test.LocalPurpleCoroutineScope

object LocalAccountManager {
    private const val TAG = "LocalAccountManager"

    const val MESSAGE_KEY_ON_APP_TOKEN_GOT = "on_app_token_got"

    const val LOGIN_BY_NEW = "by_new"
    const val LOGIN_BY_RESTORE = "by_restore_status"
    const val LOGOUT_BY_MANUALLY = "by_manually"
    const val LOGOUT_BY_TOKEN_EXPIRE = "by_token_expire"
    const val LOGOUT_BY_SERVER_CHANGE = "by_server_change"

    const val MESSAGE_KEY_ON_LOGIN = "on_login"

    const val MESSAGE_KEY_ON_LOGOUT = "on_logout"

    val accountStatus: MutableState<AccountStatus> =
        mutableStateOf(AccountStatus.NotLogged())

    /**
     * Bumped when [refreshUserBioUrlIfNeeded] resolves an avatar that could not be
     * signed while the login state was restored. UserInfo.bioUrl is not part of the
     * data class equals(), so this drives recomposition for avatar consumers.
     */
    val userAvatarRevision: MutableState<Int> = mutableStateOf(0)

    private var appToken: String? = null

    @Volatile
    private var loginSaveJob: Job? = null

    @Volatile
    private var pendingLoginRestoreNotification: Boolean = false

    val token: String?
        get() {
            val statusState = accountStatus.value
            if (statusState is AccountStatus.Logged) {
                return statusState.token
            } else if (statusState is AccountStatus.TempLogged) {
                return statusState.token
            }
            return null
        }

    val userInfo: UserInfo
        get() {
            return accountStatus.value.userInfo
        }

    fun provideAppToken(): String? {
        return appToken
    }

    suspend fun restoreAppTokenIfNeeded(): String? {
        if (!appToken.isNullOrEmpty()) {
            return appToken
        }
        appToken = AccountPreferences.readAppToken()
        return appToken
    }

    suspend fun saveAppToken(token: String?) {
        appToken = token
        if (!token.isNullOrEmpty()) {
            AccountPreferences.saveAppToken(token)
        }
        LocalMessenger.post(MESSAGE_KEY_ON_APP_TOKEN_GOT, token)
    }

    fun isLogged(): Boolean {
        return accountStatus.value is AccountStatus.Logged
    }

    suspend fun restoreLoginStatusStateIfNeeded(notifyLogin: Boolean = true) {
        PurpleLogger.current.d(TAG, "restoreLoginStateIfNeeded, notifyLogin:$notifyLogin")
        if (accountStatus.value is AccountStatus.Logged) {
            PurpleLogger.current.d(TAG, "restoreLoginStateIfNeeded, already logged, return")
            if (notifyLogin) {
                notifyLoginRestoredIfNeeded()
            }
            return
        }
        val loginPreferences = AccountPreferences.readLogin()
        val token = loginPreferences.token
        if (token.isNullOrEmpty()) {
            PurpleLogger.current.d(TAG, "restoreLoginStateIfNeeded, token is nullOrEmpty, return")
            return
        }
        PurpleLogger.current.d(TAG, "restoreLoginStateIfNeeded, token:$token")

        val userInfoJsonString = loginPreferences.userInfoJson
        if (userInfoJsonString.isNullOrEmpty()) {
            PurpleLogger.current.d(TAG, "restoreLoginStateIfNeeded, userInfo is nullOrEmpty, clear")
            AccountPreferences.clearLogin()
            return
        }
        try {
            val userInfo = Gson().fromJson(
                userInfoJsonString,
                UserInfo::class.java
            )
            PictureUrlMapper.mapPictureUrl(userInfo)
            onUserLogged(
                userInfo = userInfo,
                token = token,
                isTemp = false,
                isFromLocal = true,
                notifyLogin = notifyLogin
            )
        } catch (cancellationException: CancellationException) {
            throw cancellationException
        } catch (exception: Exception) {
            PurpleLogger.current.e(TAG, "restoreLoginStateIfNeeded failed", exception)
        }
    }

    /**
     * The restored login state is mapped before FileIO/COS is available, so the
     * account avatar URL can still be null at that point. Resolve it once the file
     * layer is ready; conversation avatars and the navigation avatar depend on it.
     */
    suspend fun refreshUserBioUrlIfNeeded() {
        val userInfo = accountStatus.value.userInfo
        if (userInfo.bioUrl != null || userInfo.avatarUrl.isNullOrEmpty()) {
            return
        }
        PictureUrlMapper.mapPictureUrl(userInfo)
        PurpleLogger.current.d(
            TAG,
            "refreshUserBioUrlIfNeeded, resolved:${userInfo.bioUrl != null}"
        )
        if (userInfo.bioUrl != null) {
            userAvatarRevision.value += 1
        }
    }

    private fun saveLogin(userInfo: UserInfo, token: String) {
        PurpleLogger.current.d(TAG, "saveLogin")
        loginSaveJob?.cancel()
        loginSaveJob = LocalPurpleCoroutineScope.current.launch(Dispatchers.IO) {
            AccountPreferences.saveLogin(token, Gson().toJson(userInfo))
        }
    }

    fun onUserLogged(
        userInfo: UserInfo,
        token: String,
        isTemp: Boolean,
        isFromLocal: Boolean = false,
        notifyLogin: Boolean = true,
    ) {
        PurpleLogger.current.d(
            TAG,
            "onUserLogged, isTemp:$isTemp, isFromLocal:$isFromLocal, userInfo:$userInfo, bioUrl:${userInfo.bioUrl}"
        )

        if (isTemp) {
            accountStatus.value = AccountStatus.TempLogged(userInfo, token)
            return
        }

        if (!isFromLocal) {
            pendingLoginRestoreNotification = false
        }
        accountStatus.value = AccountStatus.Logged(userInfo, token, isFromLocal)

        if (isFromLocal) {
            if (notifyLogin) {
                LocalMessenger.post(MESSAGE_KEY_ON_LOGIN, LOGIN_BY_RESTORE)
            } else {
                pendingLoginRestoreNotification = true
            }
        } else {
            saveLogin(userInfo, token)
            LocalMessenger.post(MESSAGE_KEY_ON_LOGIN, LOGIN_BY_NEW)
        }
    }

    fun notifyLoginRestoredIfNeeded() {
        if (!pendingLoginRestoreNotification) {
            return
        }
        pendingLoginRestoreNotification = false
        PurpleLogger.current.d(TAG, "notifyLoginRestoredIfNeeded")
        LocalMessenger.post(MESSAGE_KEY_ON_LOGIN, LOGIN_BY_RESTORE)
    }

    suspend fun onServerChanged() {
        appToken = null
        AccountPreferences.clearAppToken()
        onUserLogout(LOGOUT_BY_SERVER_CHANGE)
    }

    suspend fun onUserLogout(by: String = LOGOUT_BY_MANUALLY) {
        PurpleLogger.current.d(TAG, "onUserLogout, by:$by")
        pendingLoginRestoreNotification = false
        loginSaveJob?.cancelAndJoin()
        loginSaveJob = null
        withContext(Dispatchers.IO) {
            BrokerTest.close()
            AccountPreferences.clearLogin()
            val database =
                ModuleHelper.get<AppDatabase>(Identifiable.fromString(ModuleConstant.MODULE_NAME + "/database"))
            database?.clearAllTables()
        }
        accountStatus.value = AccountStatus.NotLogged()
        LocalMessenger.post(MESSAGE_KEY_ON_LOGOUT, by)
    }

    fun isLoggedUser(uid: String?): Boolean {
        return uid == userInfo.uid
    }

    fun produceTokenError() {
        LocalPurpleCoroutineScope.current.launch {
            if (accountStatus.value !is AccountStatus.Logged) {
                return@launch
            }
            PurpleLogger.current.d(TAG, "produceTokenError, token is invalid, logout")
            accountStatus.value = AccountStatus.Expired()
            onUserLogout(LOGOUT_BY_TOKEN_EXPIRE)
        }
    }

    fun updateUserInfoIfNeeded(userInfo: UserInfo) {
        if (!isLogged()) {
            return
        }
        if (!isLoggedUser(userInfo.uid)) {
            return
        }
        if (UserInfo.isContentSame(accountStatus.value.userInfo, userInfo)) {
            return
        }
        accountStatus.value =
            (accountStatus.value as AccountStatus.Logged).copy(userInfo = userInfo)
        token?.let { saveLogin(userInfo, it) }
    }
}