package xcj.app.share.wlanp2p.common

/**
 * Control payload sent before a resumable file transfer: the receiver answers
 * with the number of bytes it already has for [key].
 */
internal data class TransferRequest(
    val key: String = "",
    val name: String = "",
    val size: Long = 0L,
)

internal data class TransferResponse(
    val key: String = "",
    val offset: Long = 0L,
)
