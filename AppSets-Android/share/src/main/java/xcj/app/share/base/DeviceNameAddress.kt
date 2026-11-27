package xcj.app.share.base

data class DeviceNameAddress(
    val deviceName: DeviceName,
    val deviceAddress: DeviceAddress,
    /**
     * Highest WLAN share protocol the sender understands. Older versions omit
     * this field (Gson leaves the default), so it is safe to always send it.
     */
    val protocolVersion: Int = 0,
)
