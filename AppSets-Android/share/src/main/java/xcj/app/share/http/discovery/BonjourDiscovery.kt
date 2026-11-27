package xcj.app.share.http.discovery

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xcj.app.share.base.DeviceAddress
import xcj.app.share.base.DeviceIP
import xcj.app.share.base.DeviceName
import xcj.app.share.base.ShareDevice
import xcj.app.share.http.HttpShareMethod
import xcj.app.share.http.base.HttpShareDevice
import xcj.app.share.http.common.ServerBootStateInfo
import xcj.app.starter.android.util.PurpleLogger
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.jmdns.JmDNS
import javax.jmdns.ServiceEvent
import javax.jmdns.ServiceInfo
import javax.jmdns.ServiceListener

/**
 * mDNS/Bonjour discovery with two service types:
 *
 * - `_appsets-share._tcp.local.` is the dedicated type, avoiding collisions
 *   with the many unrelated `_http._tcp` printers/routers/websites.
 * - `_http._tcp.local.` is kept for compatibility with older AppSets builds.
 *
 * New builds register both and listen to both, so discovery works in both
 * directions (old → new and new → old).
 */
class BonjourDiscovery(
    private val httpShareMethod: HttpShareMethod
) : Discovery, ServiceListener {
    companion object {
        private const val TAG = "BonjourDiscovery"
        private const val SERVICE_TYPE = "_appsets-share._tcp.local."
        private const val LEGACY_SERVICE_TYPE = "_http._tcp.local."
        private val SERVICE_TYPES = listOf(SERVICE_TYPE, LEGACY_SERVICE_TYPE)

        private const val TXT_SERVICE_ID = "share_id"

        private const val DISCOVERY_POLL_COUNT = 8
        private const val DISCOVERY_POLL_INTERVAL_MS = 700L
        private const val RESOLVE_TIMEOUT_MS = 1500L
        private const val DEVICE_TTL_MS = 30_000L
    }

    private val jmDNSMap = ConcurrentHashMap<String, JmDNS>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val serviceInstanceId = UUID.randomUUID().toString()
    private val instanceIdToRawName = ConcurrentHashMap<String, String>()
    private val lastSeenAt = ConcurrentHashMap<String, Long>()
    private var pollJob: Job? = null

    override suspend fun startService(inetAddressList: List<InetAddress>) = withContext(
        Dispatchers.IO
    ) {
        val currentShareDevice = httpShareMethod.getCurrentShareDevice() ?: return@withContext
        // A new discovery service replaces the previous one; never leave old
        // JmDNS instances registered under the same interface.
        stopJmDnsInstances()
        inetAddressList
            .filterIsInstance<Inet4Address>()
            .filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }
            .forEach { inetAddress ->
                runCatching {
                    val jmdns = JmDNS.create(inetAddress)
                    val properties = mapOf(
                        ShareDevice.RAW_NAME to currentShareDevice.deviceName.rawName,
                        ShareDevice.NICK_NAME to
                                (currentShareDevice.deviceName.nickName
                                    ?: currentShareDevice.deviceName.rawName),
                        ShareDevice.DEVICE_TYPE to
                                currentShareDevice.deviceType.toString(),
                        TXT_SERVICE_ID to serviceInstanceId
                    )
                    SERVICE_TYPES.forEach { serviceType ->
                        val serviceInfo = ServiceInfo.create(
                            serviceType,
                            serviceInstanceId,
                            HttpShareMethod.SHARE_SERVER_API_PORT,
                            0,
                            0,
                            false,
                            properties
                        )
                        jmdns.registerService(serviceInfo)
                        jmdns.addServiceListener(serviceType, this@BonjourDiscovery)
                    }
                    jmDNSMap[inetAddress.hostAddress ?: ""] = jmdns
                    PurpleLogger.current.d(
                        TAG,
                        "startService, registered on ${inetAddress.hostAddress}"
                    )
                }.onFailure {
                    PurpleLogger.current.d(
                        TAG,
                        "startService, interface ${inetAddress.hostAddress} failed:${it.message}"
                    )
                }
            }
        schedulePolling()
    }

    override suspend fun stopService() {
        withContext(Dispatchers.IO) {
            stopJmDnsInstances()
            scope.cancel()
            PurpleLogger.current.d(TAG, "stopService, done")
        }
    }

    override suspend fun startDiscovery() {
        withContext(Dispatchers.IO) {
            parseAllDnsServiceInfos()
            schedulePolling()
        }
    }

    override suspend fun cancelDiscovery() {
        pollJob?.cancel()
        pollJob = null
    }

    private fun schedulePolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            // mDNS responses often arrive after the initial query. Poll the
            // JmDNS cache a few times so late devices are not missed.
            repeat(DISCOVERY_POLL_COUNT) { index ->
                delay(if (index == 0) 300L else DISCOVERY_POLL_INTERVAL_MS)
                parseAllDnsServiceInfos()
            }
        }
    }

    private fun parseAllDnsServiceInfos() {
        jmDNSMap.values.toList().forEach { jmDNS ->
            parseDnsServiceInfos(jmDNS)
        }
        // JmDNS normally sends serviceRemoved, but a lost multicast packet
        // should not leave a device in the list forever.
        val now = System.currentTimeMillis()
        lastSeenAt.entries.toList().forEach { entry ->
            if (now - entry.value > DEVICE_TTL_MS) {
                lastSeenAt.remove(entry.key, entry.value)
                httpShareMethod.notifyShareDeviceRemovedOnDiscovery(entry.key)
            }
        }
    }

    override fun serviceAdded(event: ServiceEvent) {
        PurpleLogger.current.d(TAG, "serviceAdded, $event")
        // serviceAdded only tells us the instance name. Resolve it explicitly;
        // relying solely on serviceResolved missed devices on many networks.
        runCatching {
            event.dns.requestServiceInfo(
                event.type,
                event.name,
                true,
                RESOLVE_TIMEOUT_MS
            )
        }.onFailure {
            PurpleLogger.current.d(TAG, "serviceAdded resolve failed:${it.message}")
        }
    }

    override fun serviceRemoved(event: ServiceEvent) {
        PurpleLogger.current.d(TAG, "serviceRemoved, $event")
        val rawName = event.info?.getPropertyString(ShareDevice.RAW_NAME)
            ?: instanceIdToRawName.remove(event.name)
        if (!rawName.isNullOrEmpty()) {
            lastSeenAt.remove(rawName)
            httpShareMethod.notifyShareDeviceRemovedOnDiscovery(rawName)
        }
    }

    override fun serviceResolved(event: ServiceEvent) {
        PurpleLogger.current.d(TAG, "serviceResolved, $event")
        val serviceInfo = event.info ?: return
        val device = parseServiceInfo(event.dns, serviceInfo) ?: return
        instanceIdToRawName[serviceInfo.name] = device.deviceName.rawName
        lastSeenAt[device.deviceName.rawName] = System.currentTimeMillis()
        httpShareMethod.notifyShareDeviceFoundOnDiscovery(
            BonjourDiscoveryEndpoint(event.dns),
            listOf(device)
        )
    }

    private fun parseDnsServiceInfos(jmDNS: JmDNS) {
        val endpoint = BonjourDiscoveryEndpoint(jmDNS)
        val foundDevices = LinkedHashMap<String, HttpShareDevice>()
        SERVICE_TYPES.forEach { serviceType ->
            val serviceInfos = runCatching {
                // Cached list only: never block the polling loop for seconds.
                jmDNS.list(serviceType)
            }.getOrElse {
                PurpleLogger.current.d(
                    TAG,
                    "parseDnsServiceInfos, list $serviceType failed:${it.message}"
                )
                emptyArray()
            }
            serviceInfos.forEach { serviceInfo ->
                if (serviceInfo.inetAddresses.isEmpty()) {
                    runCatching {
                        jmDNS.requestServiceInfo(
                            serviceType,
                            serviceInfo.name,
                            true,
                            RESOLVE_TIMEOUT_MS
                        )
                    }
                }
                parseServiceInfo(jmDNS, serviceInfo)?.let { device ->
                    instanceIdToRawName[serviceInfo.name] = device.deviceName.rawName
                    lastSeenAt[device.deviceName.rawName] = System.currentTimeMillis()
                    foundDevices[device.deviceName.rawName] = device
                }
            }
        }
        if (foundDevices.isNotEmpty()) {
            PurpleLogger.current.d(
                TAG,
                "parseDnsServiceInfos, found:${foundDevices.keys}"
            )
            httpShareMethod.notifyShareDeviceFoundOnDiscovery(
                endpoint,
                foundDevices.values.toList()
            )
        }
    }

    private fun parseServiceInfo(
        jmDNS: JmDNS,
        serviceInfo: ServiceInfo,
    ): HttpShareDevice? {
        val rawName = serviceInfo.getPropertyString(ShareDevice.RAW_NAME)
        if (rawName.isNullOrEmpty()) {
            return null
        }
        // Ignore our own advertisements. The stable service id also catches
        // self-instances on other interfaces.
        val serviceId = serviceInfo.getPropertyString(TXT_SERVICE_ID)
        if (serviceId == serviceInstanceId) {
            return null
        }
        val nickName = serviceInfo.getPropertyString(ShareDevice.NICK_NAME)
            ?.takeIf { it.isNotEmpty() }
        val deviceType = serviceInfo.getPropertyString(ShareDevice.DEVICE_TYPE)
            ?.toIntOrNull() ?: ShareDevice.DEVICE_TYPE_PHONE

        val ips = serviceInfo.inetAddresses.mapNotNull {
            when (it) {
                is Inet4Address -> DeviceIP(it.hostAddress ?: "", DeviceIP.IP_4)
                is Inet6Address -> DeviceIP(it.hostAddress ?: "", DeviceIP.IP_6)
                else -> null
            }
        }.filter { it.ip.isNotEmpty() }
            .distinctBy { it.ip }
        if (ips.isEmpty()) {
            return null
        }

        val currentShareDevice = httpShareMethod.getCurrentShareDevice()
        if (currentShareDevice != null &&
            currentShareDevice.deviceName.rawName == rawName
        ) {
            val booted = httpShareMethod.serverBootStateInfoState.value
            if (booted is ServerBootStateInfo.Booted &&
                ips.any { ip ->
                    booted.availableAddressInfo.any { it.contains(ip.ip) }
                }
            ) {
                return null
            }
        }

        return HttpShareDevice(
            deviceName = DeviceName(rawName, nickName),
            deviceAddress = DeviceAddress(ips = ips),
            deviceType = deviceType,
            discoveryEndPoint = BonjourDiscoveryEndpoint(jmDNS)
        )
    }

    private fun stopJmDnsInstances() {
        pollJob?.cancel()
        pollJob = null
        jmDNSMap.values.toList().forEach { jmDNS ->
            runCatching {
                SERVICE_TYPES.forEach { serviceType ->
                    jmDNS.removeServiceListener(serviceType, this)
                }
                jmDNS.unregisterAllServices()
                jmDNS.close()
            }.onFailure {
                PurpleLogger.current.d(TAG, "stopJmDnsInstances failed:${it.message}")
            }
        }
        jmDNSMap.clear()
        instanceIdToRawName.clear()
        lastSeenAt.clear()
    }
}
