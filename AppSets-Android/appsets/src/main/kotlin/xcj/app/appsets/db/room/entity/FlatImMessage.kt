package xcj.app.appsets.db.room.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import xcj.app.appsets.im.IMMessageDesignType
import xcj.app.appsets.im.IMMessageGenerator
import xcj.app.appsets.im.MessageStatus
import xcj.app.appsets.im.message.IMMessage
import xcj.app.starter.android.util.PurpleLogger
import java.util.Date

/**
 * @param content 文字类型为字面值，如果是文件，图片等，此值为url
 * @param messageType
 */
@Entity
data class FlatImMessage(
    @PrimaryKey(autoGenerate = false)
    var id: String,
    var content: String,
    var uid: String,
    var roles: String?,
    var timestamp: Date,
    var toId: String?,
    var toType: String?,
    var messageGroupTag: String?,
    var messageType: String,
    /** One of [MessageStatus]. Older rows are treated as [MessageStatus.SENT]. */
    var status: String = MessageStatus.SENT,
    /** Number of delivery attempts, used for backoff/debugging. */
    var attempts: Int = 0,
    /** Last delivery failure, kept so the UI can offer a retry. */
    var failureReason: String? = null,
) {
    constructor() : this(
        "",
        "",
        "",
        null,
        Date(),
        null,
        null,
        null,
        IMMessageDesignType.TYPE_TEXT,
        MessageStatus.SENT,
        0,
        null
    )

    companion object {

        private const val TAG = "FlatImMessage"

        fun parseFromImMessage(
            imMessage: IMMessage<*>,
            status: String = MessageStatus.SENT,
            attempts: Int = 0,
            failureReason: String? = null,
        ): FlatImMessage {
            val content = IMMessageGenerator.makeMessageMetadataAsJsonString(imMessage)
            PurpleLogger.current.d(TAG, "parseFromImMessage, content:$content")
            return FlatImMessage(
                id = imMessage.id,
                content = content,
                uid = imMessage.fromInfo.uid,
                roles = imMessage.fromInfo.roles,
                timestamp = imMessage.timestamp,
                toId = imMessage.toInfo.bioId,
                toType = imMessage.toInfo.toType,
                messageGroupTag = imMessage.messageGroupTag,
                messageType = IMMessageDesignType.getType(imMessage),
                status = status,
                attempts = attempts,
                failureReason = failureReason
            )
        }
    }
}