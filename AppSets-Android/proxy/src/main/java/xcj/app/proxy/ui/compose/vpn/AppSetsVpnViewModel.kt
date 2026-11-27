package xcj.app.proxy.ui.compose.vpn

import android.app.Activity.RESULT_OK
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.net.VpnService
import android.widget.Toast
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xcj.app.starter.android.ui.base.platform.DesignViewModel
import java.util.Arrays
import java.util.stream.Collectors

data class AppSetsVpnData(
    var serverAddress: String = "127.0.0.1",
    var serverPort: String = "9999",
    var sharedSecret: String = "",
    var httpProxyHostname: String = "",
    var httpProxyPort: String = "",
    var packagesCommaSeparated: String = "",
    var packagesCommaSeparatedAllowed: String? = null
)

class AppSetsVpnViewModel : DesignViewModel() {

    val appsetsVpnData: MutableState<AppSetsVpnData> = mutableStateOf(AppSetsVpnData())

    fun updateAppsetsVpnData(appSetsVpnData: AppSetsVpnData) {
        appsetsVpnData.value = appSetsVpnData
    }

    fun onActivityCreated() {
        viewModelScope.launch {
            val vpnPreferenceData = VpnPreferences.read()
            appsetsVpnData.value = AppSetsVpnData(
                serverAddress = vpnPreferenceData.serverAddress,
                serverPort = if (vpnPreferenceData.serverPort == 0) {
                    ""
                } else {
                    vpnPreferenceData.serverPort.toString()
                },
                sharedSecret = vpnPreferenceData.sharedSecret,
                httpProxyHostname = vpnPreferenceData.proxyHostname,
                httpProxyPort = if (vpnPreferenceData.proxyPort == 0) {
                    ""
                } else {
                    vpnPreferenceData.proxyPort.toString()
                },
                packagesCommaSeparated = vpnPreferenceData.packages.joinToString(", "),
                packagesCommaSeparatedAllowed = if (vpnPreferenceData.allow) {
                    "Allow"
                } else {
                    "Disallow"
                }
            )
        }
    }

    fun onConnectButtonClick(
        activity: AppSetsVpnActivity,
        connect: Boolean,
        onRequestVpnPrepare: (Intent?) -> Unit,
    ) {
        if (!connect) {
            activity.disConnectVpnService()
            return
        }
        viewModelScope.launch {
            val appSetsVpnData = appsetsVpnData.value
            if (!checkProxyConfigs(
                    activity,
                    appSetsVpnData.httpProxyHostname,
                    appSetsVpnData.httpProxyPort
                )
            ) {
                return@launch
            }
            val packageSet =
                Arrays.stream(
                    appSetsVpnData.packagesCommaSeparated.split(",".toRegex())
                        .dropLastWhile { it.isEmpty() }
                        .toTypedArray())
                    .map { obj: String -> obj.trim { it <= ' ' } }
                    .filter { s: String -> !s.isEmpty() }
                    .collect(Collectors.toSet())
            if (!checkPackages(activity, packageSet)) {
                return@launch
            }
            val serverPortNum = try {
                appSetsVpnData.serverPort.toInt()
            } catch (e: NumberFormatException) {
                0
            }
            val proxyPortNum = try {
                appSetsVpnData.httpProxyPort.toInt()
            } catch (e: NumberFormatException) {
                0
            }

            VpnPreferences.save(
                VpnPreferenceData(
                    serverAddress = appSetsVpnData.serverAddress,
                    serverPort = serverPortNum,
                    sharedSecret = appSetsVpnData.sharedSecret,
                    proxyHostname = appSetsVpnData.httpProxyHostname,
                    proxyPort = proxyPortNum,
                    allow = appSetsVpnData.packagesCommaSeparatedAllowed == "Allow",
                    packages = packageSet
                )
            )
            if (activity.isFinishing || activity.isDestroyed) {
                return@launch
            }
            onRequestVpnPrepare(VpnService.prepare(activity))
        }
    }

    private fun checkProxyConfigs(context: Context, proxyHost: String, proxyPort: String): Boolean {
        val hasIncompleteProxyConfigs = proxyHost.isEmpty() != proxyPort.isEmpty()
        if (hasIncompleteProxyConfigs) {
            Toast.makeText(
                context,
                xcj.app.proxy.R.string.incomplete_proxy_settings,
                Toast.LENGTH_SHORT
            ).show()
        }
        return !hasIncompleteProxyConfigs
    }

    private suspend fun checkPackages(
        activity: AppSetsVpnActivity,
        packageNames: Set<String>,
    ): Boolean {
        val hasCorrectPackageNames = packageNames.isEmpty() || withContext(Dispatchers.IO) {
            activity.packageManager.getInstalledPackages(0).stream()
                .map { pi: PackageInfo -> pi.packageName }
                .collect(Collectors.toSet())
                .containsAll(packageNames)
        }
        if (!hasCorrectPackageNames) {
            Toast.makeText(
                activity,
                xcj.app.proxy.R.string.unknown_package_names,
                Toast.LENGTH_SHORT
            ).show()
        }
        return hasCorrectPackageNames
    }
}