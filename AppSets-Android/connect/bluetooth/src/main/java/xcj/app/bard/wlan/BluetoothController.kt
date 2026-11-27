package xcj.app.bard.wlan

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattConnectionSettings
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import android.provider.OpenableColumns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

enum class BluetoothDeviceType {
    CLASSIC,
    BLE,
    DUAL,
    UNKNOWN
}

data class BluetoothDeviceDomain(
    val name: String?,
    val address: String,
    val isBonded: Boolean = false,
    val type: BluetoothDeviceType = BluetoothDeviceType.UNKNOWN
)

data class BluetoothMessage(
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

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class BluetoothUiState(
    val isEnabled: Boolean = false,
    val isScanning: Boolean = false,
    val isClassicListening: Boolean = false,
    val isBleListening: Boolean = false,
    val isDiscoverable: Boolean = false,
    val localName: String? = null,
    val bondedDevices: List<BluetoothDeviceDomain> = emptyList(),
    val discoveredDevices: List<BluetoothDeviceDomain> = emptyList(),
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val connectedDevice: BluetoothDeviceDomain? = null,
    val connectedVia: BluetoothDeviceType? = null,
    val messages: List<BluetoothMessage> = emptyList(),
    val receivedFiles: List<File> = emptyList(),
    val errorMessage: String? = null
)

class BluetoothController(private val context: Context) {

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val bleScanner = bluetoothAdapter?.bluetoothLeScanner

    private val _uiState = MutableStateFlow(BluetoothUiState())
    val uiState: StateFlow<BluetoothUiState> = _uiState.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.IO)
    private var currentSocket: BluetoothSocket? = null
    private var serverSocket: BluetoothServerSocket? = null
    private var bluetoothGatt: BluetoothGatt? = null
    private var bluetoothGattServer: BluetoothGattServer? = null
    private var bleAdvertiser: BluetoothLeAdvertiser? = null

    // Standard SPP UUID
    private val DEFAULT_UUID: UUID = UUID.fromString("00001101-0000-0000-0000-00805F9B34FB")

    // BLE Service and Characteristic UUIDs
    private val SERVICE_UUID: UUID = UUID.fromString("0000FF01-0000-1000-8000-00805F9B34FB")
    private val MESSAGE_CHAR_UUID: UUID = UUID.fromString("0000FFF1-0000-1000-8000-00805F9B34FB")

    // Protocol Constants
    private val TYPE_TEXT = 0x00
    private val TYPE_FILE_HEADER = 0x01
    private val TYPE_FILE_DATA = 0x02

    private val bluetoothReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state =
                        intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    val isEnabled = state == BluetoothAdapter.STATE_ON
                    val name = if (isEnabled) {
                        try {
                            bluetoothAdapter?.name
                        } catch (e: SecurityException) {
                            null
                        }
                    } else null
                    _uiState.update { it.copy(isEnabled = isEnabled, localName = name) }
                    if (isEnabled) {
                        updateBondedDevices()
                    }
                }

                BluetoothAdapter.ACTION_LOCAL_NAME_CHANGED -> {
                    _uiState.update { it.copy(localName = intent.getStringExtra(BluetoothAdapter.EXTRA_LOCAL_NAME)) }
                }

                BluetoothAdapter.ACTION_SCAN_MODE_CHANGED -> {
                    val mode = intent.getIntExtra(
                        BluetoothAdapter.EXTRA_SCAN_MODE,
                        BluetoothAdapter.SCAN_MODE_NONE
                    )
                    _uiState.update { it.copy(isDiscoverable = mode == BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE) }
                }

                BluetoothDevice.ACTION_FOUND -> {
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(
                            BluetoothDevice.EXTRA_DEVICE,
                            BluetoothDevice::class.java
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    device?.let { dev ->
                        val domainDevice = BluetoothDeviceDomain(
                            name = dev.name ?: dev.address,
                            address = dev.address,
                            isBonded = dev.bondState == BluetoothDevice.BOND_BONDED,
                            type = when (dev.type) {
                                BluetoothDevice.DEVICE_TYPE_CLASSIC -> BluetoothDeviceType.CLASSIC
                                BluetoothDevice.DEVICE_TYPE_LE -> BluetoothDeviceType.BLE
                                BluetoothDevice.DEVICE_TYPE_DUAL -> BluetoothDeviceType.DUAL
                                else -> BluetoothDeviceType.UNKNOWN
                            }
                        )
                        _uiState.update { state ->
                            val existing = state.discoveredDevices
                            if (existing.none { it.address == domainDevice.address }) {
                                state.copy(discoveredDevices = existing + domainDevice)
                            } else state
                        }
                    }
                }

                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                    _uiState.update { it.copy(isScanning = true) }
                }

                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _uiState.update { it.copy(isScanning = false) }
                }
            }
        }
    }

    private val bleScanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val dev = result.device
            val domainDevice = BluetoothDeviceDomain(
                name = dev.name ?: dev.address,
                address = dev.address,
                isBonded = dev.bondState == BluetoothDevice.BOND_BONDED,
                type = BluetoothDeviceType.BLE
            )
            _uiState.update { state ->
                val existing = state.discoveredDevices
                if (existing.none { it.address == domainDevice.address }) {
                    state.copy(discoveredDevices = existing + domainDevice)
                } else state
            }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt?, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                val dev = gatt?.device
                val domainDevice = dev?.let {
                    BluetoothDeviceDomain(
                        name = it.name ?: it.address,
                        address = it.address,
                        isBonded = it.bondState == BluetoothDevice.BOND_BONDED,
                        type = BluetoothDeviceType.BLE
                    )
                }
                _uiState.update {
                    it.copy(
                        connectionState = ConnectionState.CONNECTED,
                        connectedDevice = domainDevice,
                        connectedVia = BluetoothDeviceType.BLE,
                        isBleListening = false
                    )
                }
                stopDiscovery()
                stopBleListening()

                // Request larger MTU and start service discovery
                gatt?.requestMtu(512)
                // Fallback: discover services if MTU request doesn't trigger it
                scope.launch {
                    kotlinx.coroutines.delay(1000)
                    gatt?.discoverServices()
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                closeConnection()
            }
        }

        @SuppressLint("MissingPermission")
        override fun onMtuChanged(gatt: BluetoothGatt?, mtu: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                println("BLE MTU changed to: $mtu")
                // 2. Discover services AFTER MTU is negotiated for stability
                gatt?.discoverServices()
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt?, status: Int) {
            println("BLE_DEBUG: Client Services Discovered, Status: $status")
            if (status == BluetoothGatt.GATT_SUCCESS) {
                val service = gatt?.getService(SERVICE_UUID)
                if (service != null) {
                    println("BLE_DEBUG: Client found通讯服务")
                    val characteristic = service.getCharacteristic(MESSAGE_CHAR_UUID)
                    if (characteristic != null) {
                        println("BLE_DEBUG: Client found通讯特征")
                        gatt.setCharacteristicNotification(characteristic, true)
                        val descriptor =
                            characteristic.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
                        if (descriptor != null) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                gatt.writeDescriptor(
                                    descriptor,
                                    android.bluetooth.BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                                )
                            } else {
                                @Suppress("DEPRECATION")
                                descriptor.value =
                                    android.bluetooth.BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                                @Suppress("DEPRECATION")
                                gatt.writeDescriptor(descriptor)
                            }
                        }
                    }
                }
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt?,
            characteristic: BluetoothGattCharacteristic?,
            status: Int
        ) {
            println("BLE_DEBUG: Client Write Result, Status: $status, UUID: ${characteristic?.uuid}")
        }

        @SuppressLint("MissingPermission")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            println("BLE Client Received Data: ${String(value)}")
            if (characteristic.uuid == MESSAGE_CHAR_UUID) {
                val content = String(value)
                val senderName = try {
                    gatt.device.name ?: gatt.device.address
                } catch (e: SecurityException) {
                    gatt.device.address
                }
                val message = BluetoothMessage(
                    content = content,
                    senderName = senderName,
                    isFromLocal = false
                )
                _uiState.update { it.copy(messages = it.messages + message) }
            }
        }

        @Deprecated("Deprecated in Java")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt?,
            characteristic: BluetoothGattCharacteristic?
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                characteristic?.let {
                    onCharacteristicChanged(gatt!!, it, it.value)
                }
            }
        }
    }

    private val gattServerCallback = object : BluetoothGattServerCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(device: BluetoothDevice?, status: Int, newState: Int) {
            println("BLE_DEBUG: Server Connection State Change: $newState, Status: $status")
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                val domainDevice = device?.let {
                    BluetoothDeviceDomain(
                        name = try {
                            it.name ?: it.address
                        } catch (e: SecurityException) {
                            it.address
                        },
                        address = it.address,
                        isBonded = it.bondState == BluetoothDevice.BOND_BONDED,
                        type = BluetoothDeviceType.BLE
                    )
                }
                _uiState.update {
                    it.copy(
                        connectionState = ConnectionState.CONNECTED,
                        connectedDevice = domainDevice,
                        connectedVia = BluetoothDeviceType.BLE,
                        isBleListening = true
                    )
                }
                stopDiscovery()
                stopBleAdvertising()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                println("BLE_DEBUG: Server Disconnected")
                closeConnection()
            }
        }

        override fun onServiceAdded(status: Int, service: BluetoothGattService?) {
            println("BLE_DEBUG: Server Service Added, Status: $status")
            if (status == BluetoothGatt.GATT_SUCCESS) {
                startBleAdvertisingActual()
            }
        }

        @SuppressLint("MissingPermission")
        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice?,
            requestId: Int,
            characteristic: BluetoothGattCharacteristic?,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray?
        ) {
            println("BLE_DEBUG: Server Received Write Request on ${characteristic?.uuid}")
            if (characteristic?.uuid == MESSAGE_CHAR_UUID) {
                value?.let { data ->
                    val content = String(data)
                    println("BLE_DEBUG: Server Received Data: $content")
                    val senderName = try {
                        device?.name ?: device?.address
                    } catch (e: SecurityException) {
                        device?.address
                    } ?: "对方 (BLE)"
                    val message = BluetoothMessage(
                        content = content,
                        senderName = senderName,
                        isFromLocal = false
                    )
                    _uiState.update { it.copy(messages = it.messages + message) }
                }
                if (responseNeeded && device != null) {
                    bluetoothGattServer?.sendResponse(
                        device,
                        requestId,
                        BluetoothGatt.GATT_SUCCESS,
                        offset,
                        value
                    )
                }
            }
        }
    }

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            println("BLE Advertising started successfully")
        }

        override fun onStartFailure(errorCode: Int) {
            println("BLE Advertising failed with error code: $errorCode")
        }
    }

    init {
        val isEnabled = bluetoothAdapter?.isEnabled == true
        val isDiscoverable = try {
            bluetoothAdapter?.scanMode == BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE
        } catch (e: SecurityException) {
            false
        }
        val name = if (isEnabled) {
            try {
                bluetoothAdapter.name
            } catch (e: SecurityException) {
                null
            }
        } else null
        _uiState.update {
            it.copy(
                isEnabled = isEnabled,
                localName = name,
                isDiscoverable = isDiscoverable
            )
        }

        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_LOCAL_NAME_CHANGED)
            addAction(BluetoothAdapter.ACTION_SCAN_MODE_CHANGED)
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        context.registerReceiver(bluetoothReceiver, filter)
        loadReceivedFiles()
    }

    fun loadReceivedFiles() {
        scope.launch {
            val dir = context.getExternalFilesDir("bluetooth_received")
            val files = dir?.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()
            _uiState.update { it.copy(receivedFiles = files) }
        }
    }

    fun deleteReceivedFile(file: File) {
        scope.launch {
            if (file.exists()) {
                file.delete()
                loadReceivedFiles()
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun updateBondedDevices() {
        if (bluetoothAdapter?.isEnabled != true) return
        try {
            val bonded = bluetoothAdapter.bondedDevices?.map { dev ->
                BluetoothDeviceDomain(
                    name = dev.name ?: dev.address,
                    address = dev.address,
                    isBonded = true,
                    type = when (dev.type) {
                        BluetoothDevice.DEVICE_TYPE_CLASSIC -> BluetoothDeviceType.CLASSIC
                        BluetoothDevice.DEVICE_TYPE_LE -> BluetoothDeviceType.BLE
                        BluetoothDevice.DEVICE_TYPE_DUAL -> BluetoothDeviceType.DUAL
                        else -> BluetoothDeviceType.UNKNOWN
                    }
                )
            } ?: emptyList()
            _uiState.update { it.copy(bondedDevices = bonded) }
        } catch (e: SecurityException) {
            e.printStackTrace()
            _uiState.update { it.copy(errorMessage = "缺少蓝牙连接权限") }
        }
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery() {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            _uiState.update { it.copy(errorMessage = "蓝牙未开启") }
            return
        }
        try {
            if (bluetoothAdapter.isDiscovering) {
                bluetoothAdapter.cancelDiscovery()
            }
            _uiState.update { it.copy(discoveredDevices = emptyList(), errorMessage = null) }
            bluetoothAdapter.startDiscovery()
            bleScanner?.startScan(bleScanCallback)
        } catch (e: SecurityException) {
            e.printStackTrace()
            _uiState.update { it.copy(errorMessage = "开启扫描失败：缺少权限") }
        }
    }

    @SuppressLint("MissingPermission")
    fun stopDiscovery() {
        try {
            if (bluetoothAdapter?.isDiscovering == true) {
                bluetoothAdapter.cancelDiscovery()
            }
            bleScanner?.stopScan(bleScanCallback)
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    private fun listenForMessages() {
        val socket = currentSocket ?: return
        scope.launch {
            val inputStream = try {
                DataInputStream(socket.inputStream)
            } catch (e: IOException) {
                e.printStackTrace()
                return@launch
            }

            var receivingFile: File? = null
            var receivingFileOutputStream: FileOutputStream? = null
            var expectedFileSize = 0L
            var receivedFileSize = 0L

            while (socket.isConnected) {
                try {
                    val type = try {
                        inputStream.readByte().toInt()
                    } catch (e: Exception) {
                        break
                    }

                    when (type) {
                        TYPE_TEXT -> {
                            val length = inputStream.readInt()
                            val buffer = ByteArray(length)
                            inputStream.readFully(buffer)
                            val content = String(buffer)
                            val message = BluetoothMessage(
                                content = content,
                                senderName = _uiState.value.connectedDevice?.name ?: "对方",
                                isFromLocal = false
                            )
                            _uiState.update { it.copy(messages = it.messages + message) }
                        }

                        TYPE_FILE_HEADER -> {
                            val headerJson = inputStream.readUTF() // Format: "filename|size"
                            val parts = headerJson.split("|")
                            val fileName = parts[0]
                            expectedFileSize = parts[1].toLong()
                            receivedFileSize = 0L

                            val dir = context.getExternalFilesDir("bluetooth_received")
                            if (dir?.exists() == false) dir.mkdirs()
                            val file = File(dir, fileName)
                            receivingFile = file
                            receivingFileOutputStream = FileOutputStream(file)

                            val message = BluetoothMessage(
                                content = "正在接收文件: $fileName (${expectedFileSize / 1024} KB)",
                                senderName = _uiState.value.connectedDevice?.name ?: "对方",
                                isFromLocal = false,
                                isFile = true,
                                progress = 0.0f,
                                currentBytes = 0,
                                totalBytes = expectedFileSize
                            )
                            _uiState.update { it.copy(messages = it.messages + message) }
                        }

                        TYPE_FILE_DATA -> {
                            val chunkLength = inputStream.readInt()
                            val buffer = ByteArray(chunkLength)
                            inputStream.readFully(buffer)
                            receivingFileOutputStream?.write(buffer)
                            receivedFileSize += chunkLength

                            val currentProgress = receivedFileSize.toFloat() / expectedFileSize
                            _uiState.update { state ->
                                val lastMsg =
                                    state.messages.lastOrNull { it.isFile && !it.isFromLocal && it.progress < 1.0f }
                                if (lastMsg != null) {
                                    val updatedMsg = lastMsg.copy(
                                        progress = currentProgress,
                                        currentBytes = receivedFileSize
                                    )
                                    state.copy(messages = state.messages.map { if (it.id == lastMsg.id) updatedMsg else it })
                                } else state
                            }

                            if (receivedFileSize >= expectedFileSize) {
                                receivingFileOutputStream?.close()
                                receivingFileOutputStream = null
                                val finalFile = receivingFile
                                _uiState.update { state ->
                                    val lastMsg =
                                        state.messages.lastOrNull { it.isFile && !it.isFromLocal && it.progress >= 0.0f }
                                    if (lastMsg != null) {
                                        val updatedMsg = lastMsg.copy(
                                            content = "文件接收完成: ${finalFile?.name}",
                                            fileUri = finalFile?.let { Uri.fromFile(it) },
                                            progress = 1.0f,
                                            currentBytes = expectedFileSize
                                        )
                                        state.copy(messages = state.messages.map { if (it.id == lastMsg.id) updatedMsg else it })
                                    } else state
                                }
                                receivingFile = null
                                loadReceivedFiles()
                            }
                        }
                    }
                } catch (e: IOException) {
                    e.printStackTrace()
                    receivingFileOutputStream?.close()
                    break
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun sendMessage(text: String) {
        if (text.isBlank()) return

        val currentState = _uiState.value
        if (currentState.connectedVia == BluetoothDeviceType.BLE) {
            sendBleMessage(text)
            return
        }

        val socket = currentSocket ?: return
        scope.launch {
            try {
                val outputStream = DataOutputStream(socket.outputStream)
                val bytes = text.toByteArray()
                outputStream.writeByte(TYPE_TEXT)
                outputStream.writeInt(bytes.size)
                outputStream.write(bytes)
                outputStream.flush()

                val message = BluetoothMessage(
                    content = text,
                    senderName = currentState.localName ?: "我",
                    isFromLocal = true
                )
                _uiState.update { it.copy(messages = it.messages + message) }
            } catch (e: IOException) {
                e.printStackTrace()
                _uiState.update { it.copy(errorMessage = "发送失败: ${e.localizedMessage}") }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendBleMessage(text: String) {
        val bytes = text.toByteArray()
        val senderName = _uiState.value.localName ?: "我"

        // 1. If we are the Master (GATT Client), write to Slave's characteristic
        bluetoothGatt?.let { gatt ->
            println("BLE_DEBUG: Client attempting to send message...")
            val service = gatt.getService(SERVICE_UUID)
            if (service == null) {
                println("BLE_DEBUG: Client error - Service not found")
                return@let
            }
            val characteristic = service.getCharacteristic(MESSAGE_CHAR_UUID)
            if (characteristic != null) {
                // Force WRITE_TYPE_DEFAULT for better compatibility and ACK mechanism
                val writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT

                println("BLE_DEBUG: Client writing to characteristic using type $writeType")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeCharacteristic(characteristic, bytes, writeType)
                } else {
                    @Suppress("DEPRECATION")
                    characteristic.value = bytes
                    @Suppress("DEPRECATION")
                    characteristic.writeType = writeType
                    @Suppress("DEPRECATION")
                    gatt.writeCharacteristic(characteristic)
                }

                val message = BluetoothMessage(
                    content = text,
                    senderName = senderName,
                    isFromLocal = true
                )
                _uiState.update { it.copy(messages = it.messages + message) }
                return
            } else {
                println("BLE_DEBUG: Client error - Characteristic not found")
            }
        }

        // 2. If we are the Slave (GATT Server), notify the connected Master
        bluetoothGattServer?.let { server ->
            println("BLE_DEBUG: Server attempting to send notification...")
            val connectedDeviceAddress = _uiState.value.connectedDevice?.address
            if (connectedDeviceAddress == null) {
                println("BLE_DEBUG: Server error - No connected device address")
                return@let
            }
            val device = bluetoothAdapter?.getRemoteDevice(connectedDeviceAddress)
            val service = server.getService(SERVICE_UUID)
            if (service == null) {
                println("BLE_DEBUG: Server error - Service not found")
                return@let
            }
            val characteristic = service.getCharacteristic(MESSAGE_CHAR_UUID)

            if (device != null && characteristic != null) {
                println("BLE_DEBUG: Server notifying device ${device.address}")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    server.notifyCharacteristicChanged(device, characteristic, false, bytes)
                } else {
                    @Suppress("DEPRECATION")
                    characteristic.value = bytes
                    @Suppress("DEPRECATION")
                    server.notifyCharacteristicChanged(device, characteristic, false)
                }

                val message = BluetoothMessage(
                    content = text,
                    senderName = senderName,
                    isFromLocal = true
                )
                _uiState.update { it.copy(messages = it.messages + message) }
            } else {
                println("BLE_DEBUG: Server error - Device or Characteristic is null")
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun sendFile(uri: Uri) {
        val socket = currentSocket ?: return
        scope.launch {
            try {
                val contentResolver = context.contentResolver
                var fileName = "unknown_file"
                var fileSize = 0L

                contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        fileName = cursor.getString(nameIndex)
                        fileSize = cursor.getLong(sizeIndex)
                    }
                }

                val outputStream = DataOutputStream(socket.outputStream)

                // 1. Send Header
                outputStream.writeByte(TYPE_FILE_HEADER)
                outputStream.writeUTF("$fileName|$fileSize")
                outputStream.flush()

                val initialMessage = BluetoothMessage(
                    content = "正在发送文件: $fileName...",
                    senderName = _uiState.value.localName ?: "我",
                    isFromLocal = true,
                    isFile = true,
                    fileUri = uri,
                    progress = 0.0f,
                    currentBytes = 0,
                    totalBytes = fileSize
                )
                _uiState.update { it.copy(messages = it.messages + initialMessage) }

                // 2. Send Data Chunks
                withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { inputStream ->
                        val buffer = ByteArray(16 * 1024) // 16KB chunks
                        var bytesRead: Int
                        var totalSent = 0L
                        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                            outputStream.writeByte(TYPE_FILE_DATA)
                            outputStream.writeInt(bytesRead)
                            outputStream.write(buffer, 0, bytesRead)
                            outputStream.flush()

                            totalSent += bytesRead
                            val currentProgress = totalSent.toFloat() / fileSize
                            _uiState.update { state ->
                                val lastMsg =
                                    state.messages.lastOrNull { it.id == initialMessage.id }
                                if (lastMsg != null) {
                                    val updatedMsg = lastMsg.copy(
                                        progress = currentProgress,
                                        currentBytes = totalSent
                                    )
                                    state.copy(messages = state.messages.map { if (it.id == lastMsg.id) updatedMsg else it })
                                } else state
                            }
                        }
                    }
                }

                _uiState.update { state ->
                    val lastMsg =
                        state.messages.lastOrNull { it.isFile && it.isFromLocal && it.fileUri == uri }
                    if (lastMsg != null) {
                        val updatedMsg = lastMsg.copy(
                            content = "文件发送完成: $fileName",
                            currentBytes = fileSize
                        )
                        state.copy(messages = state.messages.map { if (it == lastMsg) updatedMsg else it })
                    } else state
                }

            } catch (e: Exception) {
                e.printStackTrace()
                _uiState.update { it.copy(errorMessage = "文件发送失败: ${e.localizedMessage}") }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(deviceDomain: BluetoothDeviceDomain) {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) return
        stopDiscovery()
        stopClassicListening()
        stopBleListening()

        scope.launch {
            _uiState.update {
                it.copy(
                    connectionState = ConnectionState.CONNECTING,
                    connectedDevice = deviceDomain,
                    errorMessage = null
                )
            }

            try {
                val device: BluetoothDevice = bluetoothAdapter.getRemoteDevice(deviceDomain.address)
                currentSocket?.close()

                // Create RFCOMM socket using standard SPP UUID
                val socket = device.createRfcommSocketToServiceRecord(DEFAULT_UUID)
                currentSocket = socket
                socket.connect()

                _uiState.update {
                    it.copy(
                        connectionState = ConnectionState.CONNECTED,
                        connectedDevice = deviceDomain,
                        connectedVia = BluetoothDeviceType.CLASSIC,
                        messages = emptyList()
                    )
                }
                listenForMessages()
            } catch (e: IOException) {
                e.printStackTrace()
                closeConnection()
                _uiState.update {
                    it.copy(
                        connectionState = ConnectionState.ERROR,
                        errorMessage = "连接失败: ${e.localizedMessage ?: "无法建立连接"}"
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startClassicListening() {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) return
        if (_uiState.value.isClassicListening) return

        _uiState.update { it.copy(isClassicListening = true, errorMessage = null) }

        scope.launch {
            try {
                serverSocket = bluetoothAdapter.listenUsingRfcommWithServiceRecord(
                    "AppSetsService",
                    DEFAULT_UUID
                )
                while (_uiState.value.isClassicListening) {
                    val socket = try {
                        serverSocket?.accept()
                    } catch (e: IOException) {
                        null
                    }

                    socket?.let { acceptedSocket ->
                        currentSocket?.close()
                        currentSocket = acceptedSocket

                        val remoteDevice = acceptedSocket.remoteDevice
                        val deviceDomain = BluetoothDeviceDomain(
                            name = remoteDevice.name ?: remoteDevice.address,
                            address = remoteDevice.address,
                            isBonded = remoteDevice.bondState == BluetoothDevice.BOND_BONDED,
                            type = BluetoothDeviceType.CLASSIC
                        )

                        _uiState.update {
                            it.copy(
                                connectionState = ConnectionState.CONNECTED,
                                connectedDevice = deviceDomain,
                                connectedVia = BluetoothDeviceType.CLASSIC,
                                isClassicListening = false,
                                messages = emptyList()
                            )
                        }
                        listenForMessages()
                        serverSocket?.close()
                        serverSocket = null
                        return@launch
                    }
                }
            } catch (e: IOException) {
                e.printStackTrace()
                _uiState.update { it.copy(isClassicListening = false) }
            }
        }
    }

    fun stopClassicListening() {
        try {
            serverSocket?.close()
        } catch (e: IOException) {
            e.printStackTrace()
        } finally {
            serverSocket = null
            _uiState.update { it.copy(isClassicListening = false) }
        }
    }

    @SuppressLint("MissingPermission")
    fun startBleListening() {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) return
        if (_uiState.value.isBleListening) return

        _uiState.update { it.copy(isBleListening = true, errorMessage = null) }

        try {
            bluetoothGattServer = bluetoothManager?.openGattServer(context, gattServerCallback)
            val service =
                BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)
            val char = BluetoothGattCharacteristic(
                MESSAGE_CHAR_UUID,
                BluetoothGattCharacteristic.PROPERTY_WRITE or
                        BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE or
                        BluetoothGattCharacteristic.PROPERTY_READ or
                        BluetoothGattCharacteristic.PROPERTY_NOTIFY,
                BluetoothGattCharacteristic.PERMISSION_WRITE or
                        BluetoothGattCharacteristic.PERMISSION_READ
            )
            val descriptor = android.bluetooth.BluetoothGattDescriptor(
                UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"),
                android.bluetooth.BluetoothGattDescriptor.PERMISSION_WRITE or android.bluetooth.BluetoothGattDescriptor.PERMISSION_READ
            )
            char.addDescriptor(descriptor)
            service.addCharacteristic(char)
            bluetoothGattServer?.addService(service)
            // Wait for onServiceAdded callback to start advertising
        } catch (e: SecurityException) {
            e.printStackTrace()
            _uiState.update { it.copy(isBleListening = false, errorMessage = "缺少蓝牙广播权限") }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startBleAdvertisingActual() {
        val bleAdvertiser = bluetoothAdapter?.bluetoothLeAdvertiser ?: return
        this.bleAdvertiser = bleAdvertiser

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(true)
            .setTimeout(0)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .build()
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(true)
            .addServiceUuid(android.os.ParcelUuid(SERVICE_UUID))
            .build()

        bleAdvertiser.startAdvertising(settings, data, advertiseCallback)
        println("BLE_DEBUG: Server Advertising Started")
    }

    @SuppressLint("MissingPermission")
    fun stopBleListening() {
        stopBleAdvertising()
        closeBleServer()
        _uiState.update { it.copy(isBleListening = false) }
    }

    @SuppressLint("MissingPermission")
    private fun stopBleAdvertising() {
        try {
            bleAdvertiser?.stopAdvertising(advertiseCallback)
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            bleAdvertiser = null
        }
    }

    @SuppressLint("MissingPermission")
    private fun closeBleServer() {
        try {
            bluetoothGattServer?.close()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            bluetoothGattServer = null
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToBleDevice(deviceDomain: BluetoothDeviceDomain) {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) return
        stopDiscovery()
        stopClassicListening()
        stopBleListening()
        closeConnection()

        _uiState.update {
            it.copy(
                connectionState = ConnectionState.CONNECTING,
                connectedDevice = deviceDomain,
                errorMessage = null
            )
        }

        val device = bluetoothAdapter.getRemoteDevice(deviceDomain.address)
        bluetoothGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
            val settings = BluetoothGattConnectionSettings.Builder()
                .setAutoConnectEnabled(false)
                .setTransport(BluetoothDevice.TRANSPORT_LE)
                .build()
            device.connectGatt(
                settings,
                ContextCompat.getMainExecutor(context),
                gattCallback
            )
        } else {
            @Suppress("DEPRECATION")
            device.connectGatt(
                context,
                false,
                gattCallback,
                BluetoothDevice.TRANSPORT_LE
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun closeConnection() {
        try {
            currentSocket?.close()
            bluetoothGatt?.disconnect()
            bluetoothGatt?.close()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            currentSocket = null
            bluetoothGatt = null
            _uiState.update {
                it.copy(
                    connectionState = ConnectionState.DISCONNECTED,
                    connectedDevice = null,
                    connectedVia = null
                )
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun release() {
        try {
            context.unregisterReceiver(bluetoothReceiver)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        stopClassicListening()
        stopBleListening()
        closeConnection()
        closeBleServer()
    }
}
