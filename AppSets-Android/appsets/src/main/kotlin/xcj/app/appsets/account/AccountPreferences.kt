package xcj.app.appsets.account

import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import xcj.app.appsets.purple_module.ModuleConstant
import xcj.app.starter.android.datastore.PreferencesStore
import xcj.app.starter.android.datastore.preferencesStore
import xcj.app.starter.server.ApiDesignKeys

data class LocalLoginPreferences(
    val token: String?,
    val userInfoJson: String?,
)

object AccountPreferences {

    private const val KEY_USER_INFO = "USER_INFO"
    private const val KEY_APP_TOKEN = "APP_TOKEN"

    private val store: PreferencesStore by lazy {
        preferencesStore(ModuleConstant.MODULE_SHARED_PREFERENCES_DEFAULT)
    }

    private val tokenKey = stringPreferencesKey(ApiDesignKeys.TOKEN_MD5)
    private val userInfoKey = stringPreferencesKey(KEY_USER_INFO)
    private val appTokenKey = stringPreferencesKey(KEY_APP_TOKEN)

    suspend fun readLogin(): LocalLoginPreferences {
        val preferences = store.preferences.first()
        return LocalLoginPreferences(
            token = preferences[tokenKey]?.ifEmpty { null },
            userInfoJson = preferences[userInfoKey]?.ifEmpty { null }
        )
    }

    suspend fun saveLogin(token: String, userInfoJson: String) {
        store.edit { preferences ->
            preferences[tokenKey] = token
            preferences[userInfoKey] = userInfoJson
        }
    }

    suspend fun readAppToken(): String? {
        return store.get(appTokenKey, "").ifEmpty { null }
    }

    suspend fun saveAppToken(token: String) {
        store.put(appTokenKey, token)
    }

    suspend fun clearAppToken() {
        store.remove(appTokenKey)
    }

    suspend fun clearLogin() {
        store.edit { preferences ->
            preferences.remove(tokenKey)
            preferences.remove(userInfoKey)
        }
    }
}
