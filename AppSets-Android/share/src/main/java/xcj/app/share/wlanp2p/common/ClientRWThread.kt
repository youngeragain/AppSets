package xcj.app.share.wlanp2p.common

import xcj.app.share.wlanp2p.base.P2pShareDevice
import java.net.Socket

/**
 * One active peer connection.
 *
 * [shareDevice] is kept as a mutable reference inside the connection instead of
 * being used as a map key: the device name/address is updated in place when the
 * devices exchange names, and using it as a hash key used to corrupt the map.
 */
data class ClientRWThread(
    val key: String,
    @Volatile var shareDevice: P2pShareDevice,
    @Volatile var active: Boolean = true,
    @Volatile var peerProtocolVersion: Int = 0,
    val socket: Socket,
    val readThread: ReadThread,
    val writeThread: WriteThread,
)
