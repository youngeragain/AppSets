package xcj.app.bard.wlan

import android.net.Uri
import android.net.wifi.p2p.WifiP2pDevice
import java.io.File
import java.util.UUID

data class WlanP2pDeviceDomain(
    val deviceName: String,
    val deviceAddress: String,
    val status: Int, // From WifiP2pDevice
    val isGroupOwner: Boolean = false
) {
    companion object {
        fun fromWifiP2pDevice(device: WifiP2pDevice): WlanP2pDeviceDomain {
            return WlanP2pDeviceDomain(
                deviceName = device.deviceName ?: "Unknown Device",
                deviceAddress = device.deviceAddress,
                status = device.status
            )
        }
    }
}

data class WlanP2pMessage(
    val id: String = UUID.randomUUID().toString(),
    val content: String,
    val senderName: String,
    val isFromLocal: Boolean,
    val fileUri: Uri? = null,
    val isFile: Boolean = false,
    val progress: Float = 1.0f,
    val currentBytes: Long = 0,
    val totalBytes: Long = 0,
    val timestamp: Long = System.currentTimeMillis()
)

enum class WlanP2pConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class WlanP2pUiState(
    val isWifiP2pEnabled: Boolean = false,
    val isScanning: Boolean = false,
    val isDiscoverable: Boolean = false,
    val localDevice: WlanP2pDeviceDomain? = null,
    val discoveredDevices: List<WlanP2pDeviceDomain> = emptyList(),
    val connectionState: WlanP2pConnectionState = WlanP2pConnectionState.DISCONNECTED,
    val connectedDevice: WlanP2pDeviceDomain? = null,
    val connectionRetryCount: Int = 0,
    val messages: List<WlanP2pMessage> = emptyList(),
    val receivedFiles: List<File> = emptyList(),
    val isStreamingScreen: Boolean = false,
    val isReceivingScreen: Boolean = false,
    val isStreamingCamera: Boolean = false,
    val isReceivingCamera: Boolean = false,
    val errorMessage: String? = null
)
