package xcj.app.share.wlanp2p.base

import android.content.Context
import xcj.app.share.base.DataSendContent

interface IThreadWriter {
    /**
     * @return true when the payload was handed to the wire (or fully queued),
     * false when there is no usable connection and the payload was dropped.
     */
    suspend fun writeContent(
        context: Context,
        dataSendContent: DataSendContent,
    ): Boolean
}
