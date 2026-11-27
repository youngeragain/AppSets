package xcj.app.proxy.ui.compose.vpn

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import xcj.app.starter.android.datastore.PreferencesStore
import xcj.app.starter.android.datastore.preferencesStore

data class VpnPreferenceData(
    val serverAddress: String = "",
    val serverPort: Int = 0,
    val sharedSecret: String = "",
    val proxyHostname: String = "",
    val proxyPort: Int = 0,
    val allow: Boolean = true,
    val packages: Set<String> = emptySet(),
)

object VpnPreferences {

    private val store: PreferencesStore by lazy {
        preferencesStore(AppSetsVpnActivity.Prefs.NAME)
    }

    private val serverAddressKey = stringPreferencesKey(AppSetsVpnActivity.Prefs.SERVER_ADDRESS)
    private val serverPortKey = intPreferencesKey(AppSetsVpnActivity.Prefs.SERVER_PORT)
    private val sharedSecretKey = stringPreferencesKey(AppSetsVpnActivity.Prefs.SHARED_SECRET)
    private val proxyHostnameKey = stringPreferencesKey(AppSetsVpnActivity.Prefs.PROXY_HOSTNAME)
    private val proxyPortKey = intPreferencesKey(AppSetsVpnActivity.Prefs.PROXY_PORT)
    private val allowKey = booleanPreferencesKey(AppSetsVpnActivity.Prefs.ALLOW)
    private val packagesKey = stringSetPreferencesKey(AppSetsVpnActivity.Prefs.PACKAGES)

    suspend fun read(): VpnPreferenceData {
        return VpnPreferenceData(
            serverAddress = store.get(serverAddressKey, ""),
            serverPort = store.get(serverPortKey, 0),
            sharedSecret = store.get(sharedSecretKey, ""),
            proxyHostname = store.get(proxyHostnameKey, ""),
            proxyPort = store.get(proxyPortKey, 0),
            allow = store.get(allowKey, true),
            packages = store.get(packagesKey, emptySet())
        )
    }

    suspend fun save(data: VpnPreferenceData) {
        store.edit { preferences ->
            preferences[serverAddressKey] = data.serverAddress
            preferences[serverPortKey] = data.serverPort
            preferences[sharedSecretKey] = data.sharedSecret
            preferences[proxyHostnameKey] = data.proxyHostname
            preferences[proxyPortKey] = data.proxyPort
            preferences[allowKey] = data.allow
            preferences[packagesKey] = data.packages
        }
    }
}
