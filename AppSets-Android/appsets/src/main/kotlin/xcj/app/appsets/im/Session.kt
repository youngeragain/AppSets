package xcj.app.appsets.im

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import xcj.app.appsets.im.message.IMMessage

data class Session(
    var imObj: IMObj,
    val conversationState: ConversationState,
) {

    /** Stable identity of the conversation, independent of [imObj] updates. */
    val id: String
        get() = imObj.id

    val latestIMMessage: IMMessage<*>?
        get() = conversationState.messages.firstOrNull()

    val isO2O: Boolean = imObj is IMObj.IMSingle

    val createTime = System.currentTimeMillis()

    /**
     * Number of messages received while this session was not being read. Shown as a
     * badge in the conversation list and cleared when the session is opened.
     */
    var unreadCount by mutableIntStateOf(0)
        private set

    fun markRead() {
        if (unreadCount != 0) {
            unreadCount = 0
        }
    }

    fun markUnread() {
        // Cap the counter so a long absence cannot grow it unbounded.
        if (unreadCount < UNREAD_COUNT_MAX) {
            unreadCount += 1
        }
    }

    private companion object {
        const val UNREAD_COUNT_MAX = 999
    }
}
