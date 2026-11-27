package xcj.app.share.ui.compose

import BoxFocusInfo
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import xcj.app.compose_share.ui.viewmodel.VisibilityComposeStateViewModel
import xcj.app.share.base.BasicShareDevice
import xcj.app.share.base.DataContent
import xcj.app.share.base.DeviceAddress
import xcj.app.share.base.DeviceName
import xcj.app.share.base.ShareDevice
import xcj.app.share.base.ShareMethod
import xcj.app.share.http.HttpShareMethod
import xcj.app.share.http.base.HttpShareDevice
import xcj.app.share.http.model.ContentInfoList
import xcj.app.share.wlanp2p.WlanP2pShareMethod
import xcj.app.share.wlanp2p.base.P2pShareDevice
import xcj.app.starter.android.util.FileUtil
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.web.webserver.base.DataProgressInfo
import java.io.File
import java.text.DecimalFormat
import java.util.concurrent.ConcurrentHashMap

class AppSetsShareViewModel : VisibilityComposeStateViewModel() {

    companion object {
        private const val TAG = "AppSetsShareViewModel"
        private const val PROGRESS_UPDATE_MIN_DIFF = 0.05f
    }

    private val sendProgressDecimalFormat = DecimalFormat("#.00")
    private val receivedProgressDecimalFormat = DecimalFormat("#.00")

    private val progressUpdateTimes = ConcurrentHashMap<String, Long>()

    private fun shouldPublishProgress(key: String, percentage: Float): Boolean {
        if (percentage >= 99.9f) {
            progressUpdateTimes.remove(key)
            return true
        }
        val now = System.currentTimeMillis()
        val last = progressUpdateTimes[key] ?: 0L
        if (now - last < 60L) {
            return false
        }
        progressUpdateTimes[key] = now
        return true
    }

    val shareMethodTypeState: MutableState<Class<*>> =
        mutableStateOf(WlanP2pShareMethod::class.java)

    val deviceContentListMap: MutableMap<ShareDevice, ContentInfoList> = mutableStateMapOf()

    val pendingSendContentList: MutableList<DataContent> = mutableStateListOf()

    val receivedContentList: MutableList<DataContent> = mutableStateListOf()

    val isDiscoveringState: MutableState<Boolean> = mutableStateOf(false)

    val mShareDeviceState: MutableState<ShareDevice> = mutableStateOf(BasicShareDevice())

    val shareDeviceListState: MutableState<List<ShareDevice>> = mutableStateOf(emptyList())

    val receiveDataProgressState: MutableState<DataProgressInfo?> =
        mutableStateOf(null)

    val sendDataProgressState: MutableState<DataProgressInfo?> =
        mutableStateOf(null)

    /** Per-item progress keyed by [DataContent.id], used by the pending list. */
    val sendDataProgressMap: MutableMap<String, DataProgressInfo> =
        mutableStateMapOf()

    /** Per-item progress keyed by the transfer id of received content. */
    val receiveDataProgressMap: MutableMap<String, DataProgressInfo> =
        mutableStateMapOf()

    val boxFocusInfo: MutableState<BoxFocusInfo> = mutableStateOf(BoxFocusInfo())

    fun updateBoxFocusInfo(boxFocusInfo: BoxFocusInfo) {
        this.boxFocusInfo.value = boxFocusInfo
    }

    fun onShareMethodDestroy() {
        updateShareDeviceListState(emptyList())
        progressUpdateTimes.clear()
    }

    fun onContentReceived(content: DataContent) {
        PurpleLogger.current.d(
            TAG,
            "onContentReceived, content:\n${content}"
        )
        viewModelScope.launch(Dispatchers.Main) {
            val existingIndex = receivedContentList.indexOfFirst { it.id == content.id }
            if (existingIndex >= 0) {
                receivedContentList[existingIndex] = content
            } else {
                receivedContentList.add(0, content)
            }
        }
    }

    fun onContentReceiveStarted(content: DataContent) {
        viewModelScope.launch(Dispatchers.Main) {
            if (receivedContentList.none { it.id == content.id }) {
                receivedContentList.add(0, content)
            }
        }
    }

    fun updateDeviceName(shareMethod: ShareMethod, deviceName: DeviceName) {
        PurpleLogger.current.d(
            TAG,
            "updateDeviceName, deviceName:$deviceName, thread:${Thread.currentThread()}"
        )
        when (shareMethod) {
            is WlanP2pShareMethod -> {
                val shareDeviceList =
                    shareDeviceListState.value.filterIsInstance<P2pShareDevice>()
                if (!shareDeviceList.isEmpty()) {
                    PurpleLogger.current.d(
                        TAG,
                        "updateDeviceName, update ShareDeviceList, oldShareDeviceList:${shareDeviceList}"
                    )
                    val newShareDeviceList = mutableListOf<ShareDevice>()
                    var needToUpdate = false
                    shareDeviceList.forEach {
                        val newShareDevice = if (
                            it.deviceName.rawName == deviceName.rawName
                        ) {
                            needToUpdate = true
                            it.copy(deviceName = deviceName)
                        } else {
                            it.copy()
                        }
                        newShareDeviceList.add(newShareDevice)
                    }
                    PurpleLogger.current.d(
                        TAG,
                        "updateDeviceName, update ShareDeviceList, needToUpdate:${needToUpdate}"
                    )
                    if (needToUpdate) {
                        PurpleLogger.current.d(
                            TAG,
                            "updateDeviceName, update ShareDeviceList, newShareDeviceList:${newShareDeviceList}"
                        )

                        updateShareDeviceListWithDiff(shareMethod, newShareDeviceList)
                        PurpleLogger.current.d(
                            TAG,
                            "updateDeviceName, update ShareDeviceList, done!!!"
                        )
                    }
                }
            }
        }

        val mySelfShareDevice = mShareDeviceState.value
        PurpleLogger.current.d(
            TAG,
            "updateDeviceName, update mySelfShareDeviceName:${mySelfShareDevice.deviceName} ifNeeded, "
        )

        if (mySelfShareDevice.deviceName.rawName == deviceName.rawName) {
            when (mySelfShareDevice) {
                is P2pShareDevice -> {

                    val newMySelfShareDeviceP2pShareDevice =
                        mySelfShareDevice.copy(deviceName = deviceName)
                    updateShareDeviceState(newMySelfShareDeviceP2pShareDevice)
                    PurpleLogger.current.d(
                        TAG,
                        "updateDeviceName, update mySelfShareDeviceName done!!!"
                    )
                }

                is HttpShareDevice -> {

                }
            }
        }
    }

    fun updateShareDeviceListWithDiff(
        shareMethod: ShareMethod,
        upcomingDevices: List<ShareDevice>
    ) {
        val shareDeviceList = shareDeviceListState.value
        if (shareDeviceList.isEmpty()) {
            PurpleLogger.current.d(
                TAG,
                "updateShareDeviceListWithDiff, old is empty! update all, thread:${Thread.currentThread()}"
            )
            updateShareDeviceListState(upcomingDevices)
            return
        }
        PurpleLogger.current.d(
            TAG,
            "updateShareDeviceListWithDiff, old is not empty, update with diff, thread:${Thread.currentThread()}"
        )
        when (shareMethod) {
            is WlanP2pShareMethod -> {
                val newShareDeviceList = mutableListOf<ShareDevice>()

                val wifiP2pDeviceMapShareDevice =
                    shareDeviceList.filterIsInstance<P2pShareDevice>()
                        .associateBy { it.deviceName.rawName }

                upcomingDevices.filterIsInstance<P2pShareDevice>()
                    .forEach { upcomingDevice ->
                        val existed =
                            wifiP2pDeviceMapShareDevice[upcomingDevice.deviceName.rawName]
                        if (existed != null) {
                            PurpleLogger.current.d(
                                TAG,
                                "updateShareDeviceListWithDiff, upcomingDevice:${upcomingDevice.deviceName} has and old exist!, only change old deviceName"
                            )
                            if (existed.deviceName.nickName.isNullOrEmpty()) {
                                val newToAdd = existed.copy(deviceName = upcomingDevice.deviceName)
                                newShareDeviceList.add(newToAdd)
                            } else {
                                val newToAdd =
                                    existed.copy()
                                newShareDeviceList.add(newToAdd)
                            }
                        } else {
                            PurpleLogger.current.d(
                                TAG,
                                "updateShareDeviceListWithDiff, upcomingDevice:${upcomingDevice.deviceName} not have old!, use upcoming"
                            )
                            newShareDeviceList.add(upcomingDevice)
                        }
                    }
                updateShareDeviceListState(newShareDeviceList)
            }

            is HttpShareMethod -> {
                // Merge incrementally: discovery events arrive per interface,
                // so one event may only contain IPv6 while another contains the
                // IPv4 address. Replacing the address list lost the working
                // address and made the device unconnectable.
                val newShareDeviceList = mutableListOf<ShareDevice>()
                val existingDevices =
                    shareDeviceList.filterIsInstance<HttpShareDevice>().toMutableList()

                upcomingDevices.filterIsInstance<HttpShareDevice>().forEach { upcomingDevice ->
                    val index = existingDevices.indexOfFirst {
                        it.deviceName.rawName == upcomingDevice.deviceName.rawName
                    }
                    if (index >= 0) {
                        val existed = existingDevices[index]
                        val mergedIps =
                            (upcomingDevice.deviceAddress.ips + existed.deviceAddress.ips)
                                .distinctBy { it.ip }
                        val mergedDeviceName = DeviceName(
                            rawName = upcomingDevice.deviceName.rawName,
                            nickName = upcomingDevice.deviceName.nickName
                                ?: existed.deviceName.nickName
                        )
                        existingDevices[index] = existed.copy(
                            deviceName = mergedDeviceName,
                            deviceAddress = DeviceAddress(ips = mergedIps),
                            deviceType = upcomingDevice.deviceType,
                            discoveryEndPoint =
                                existed.discoveryEndPoint ?: upcomingDevice.discoveryEndPoint
                        )
                    } else {
                        existingDevices.add(upcomingDevice)
                    }
                }
                newShareDeviceList.addAll(existingDevices)
                updateShareDeviceListState(newShareDeviceList)
            }
        }
    }

    fun updateShareDeviceListState(shareDeviceList: List<ShareDevice>) {
        PurpleLogger.current.d(
            TAG,
            "updateShareDeviceListState, shareDeviceList:\n${shareDeviceList}"
        )
        viewModelScope.launch(Dispatchers.Main) {
            shareDeviceListState.value = shareDeviceList

        }
    }

    fun updateShareDeviceState(shareDevice: ShareDevice) {
        PurpleLogger.current.d(
            TAG,
            "updateShareDeviceState, shareDevice:\n${shareDevice}"
        )
        viewModelScope.launch(Dispatchers.Main) {
            mShareDeviceState.value = shareDevice
        }
    }

    fun updateIsDiscoveringState(isDiscovery: Boolean) {
        isDiscoveringState.value = isDiscovery
    }

    fun <SM : ShareMethod> updateShareMethodTypeState(shareMethodType: Class<SM>) {
        shareMethodTypeState.value = shareMethodType
    }

    fun addPendingContent(
        context: Context,
        content: Any,
        contentFrom: Int,
    ) {
        when (content) {
            is DataContent -> {
                pendingSendContentList.add(0, content)
            }

            is String -> {
                pendingSendContentList.add(0, DataContent.StringContent(content))
            }

            is Uri -> {
                val isDirectoryUri = FileUtil.isDirectoryUriByType(context, content)
                if (!isDirectoryUri) {

                }
                viewModelScope.launch(Dispatchers.Main) {
                    val androidUriFile = FileUtil.parseUriToAndroidUriFile(context, content)
                    pendingSendContentList.add(0, DataContent.UriContent(content, androidUriFile))
                }
            }

            is File -> {
                pendingSendContentList.add(0, DataContent.FileContent(content))
            }

            is List<*> -> {
                val listContent = content
                listContent.forEach { anyContent ->
                    if (anyContent != null) {
                        addPendingContent(context, anyContent, contentFrom)
                    }
                }
            }
        }
    }

    fun updateReceiveDataProgressState(dataProgressInfo: DataProgressInfo) {
        val percentage = dataProgressInfo.percentageInternal
        if (!shouldPublishProgress("receive:${dataProgressInfo.uuid}", percentage)) {
            return
        }
        /*val oldProgress = receiveDataProgressState.value
        val diff = percentage - (oldProgress?.percentage ?: 0f)
        if (diff < PROGRESS_UPDATE_MIN_DIFF) {
            PurpleLogger.current.d(
                TAG,
                "updateReceiveDataProgressState, diff is less than $PROGRESS_UPDATE_MIN_DIFF, diff:$diff, ignore, " +
                        "old:${oldProgress?.percentage}, new:${percentage}, " +
                        "newTotal:${dataProgressInfo.total}, newCurrent:${dataProgressInfo.current}"
            )
            return
        }*/

        val progressOverride =
            receivedProgressDecimalFormat.format(percentage).toFloat()
        val progressInfo = dataProgressInfo.copy()
        progressInfo.percentage = progressOverride
        viewModelScope.launch(Dispatchers.Main) {
            /* PurpleLogger.current.d(
                 TAG,
                 "updateReceiveDataProgressState on ui, progressOverride:$progressOverride"
             )*/
            receiveDataProgressState.value = progressInfo
            receiveDataProgressMap[dataProgressInfo.uuid] = progressInfo
            if (percentage >= 99.9) {
                delay(100)
                receiveDataProgressState.value = null
                // Only drop our own entry: a newer update may have replaced it.
                if (receiveDataProgressMap[dataProgressInfo.uuid] === progressInfo) {
                    receiveDataProgressMap.remove(dataProgressInfo.uuid)
                }
            }
        }
    }

    fun updateSendDataProgressState(dataProgressInfo: DataProgressInfo) {
        val percentage = dataProgressInfo.percentageInternal
        if (!shouldPublishProgress("send:${dataProgressInfo.uuid}", percentage)) {
            return
        }
        /* val oldProgress = sendDataProgressState.value
         val diff = percentage - (oldProgress?.percentage ?: 0f)
         if (diff < PROGRESS_UPDATE_MIN_DIFF) {
             PurpleLogger.current.d(
                 TAG,
                 "updateSendDataProgressState, diff is less than $PROGRESS_UPDATE_MIN_DIFF, diff:$diff, ignore, " +
                         "old:${oldProgress?.percentage}, new:$percentage, " +
                         "newTotal:${dataProgressInfo.total}, newCurrent:${dataProgressInfo.current}"
             )
             return
         }*/
        val progressOverride =
            receivedProgressDecimalFormat.format(percentage).toFloat()
        val progressInfo = dataProgressInfo.copy()
        progressInfo.percentage = progressOverride
        viewModelScope.launch(Dispatchers.Main) {
            /*  PurpleLogger.current.d(
                  TAG,
                  "updateSendDataProgressState on ui, progressOverride:$progressOverride"
              )*/
            sendDataProgressState.value = progressInfo
            sendDataProgressMap[dataProgressInfo.uuid] = progressInfo
            if (percentage >= 99.9) {
                delay(500)
                sendDataProgressState.value = null
                if (sendDataProgressMap[dataProgressInfo.uuid] === progressInfo) {
                    sendDataProgressMap.remove(dataProgressInfo.uuid)
                }
            }
        }
    }

    fun removeAllReceivedContent() {
        receivedContentList.clear()
        receiveDataProgressMap.clear()
    }

    fun removePendingSendContent(dataContent: DataContent) {
        pendingSendContentList.remove(dataContent)
        sendDataProgressMap.remove(dataContent.id)
    }

    fun removeAllPendingSendContent() {
        pendingSendContentList.clear()
        sendDataProgressMap.clear()
    }

    fun clearSendProgress(contentId: String) {
        sendDataProgressMap.remove(contentId)
        if (sendDataProgressState.value?.uuid == contentId) {
            sendDataProgressState.value = null
        }
    }

    fun updateDeviceContentList(
        shareDevice: ShareDevice,
        contentInfoList: ContentInfoList
    ) {
        viewModelScope.launch(Dispatchers.Main) {
            deviceContentListMap.put(shareDevice, contentInfoList)
        }
    }

}