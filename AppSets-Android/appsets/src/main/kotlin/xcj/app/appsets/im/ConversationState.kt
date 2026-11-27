package xcj.app.appsets.im

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import xcj.app.appsets.im.message.IMMessage

class ConversationState(
    initialMessages: List<IMMessage<*>> = emptyList()
) {
    /**
     * Newest first.
     *
     * Insertion is ordered by timestamp (id as tie breaker) instead of blindly
     * inserting at index 0: messages can arrive out of order (broker recovery,
     * echoes of our own sends, history pages racing with new messages), and a
     * position-only insert put them in the wrong place.
     */
    private val _messages: MutableList<IMMessage<*>> =
        mutableStateListOf(*initialMessages.toTypedArray())

    private val indexById: MutableMap<String, Int> = HashMap()

    val messages: List<IMMessage<*>> = _messages

    var loadedPage: Int = 0
    var hasMoreMessages: Boolean = true
    var isLoadingMoreMessages by mutableStateOf(false)

    init {
        rebuildIndex()
    }

    fun addMessage(message: IMMessage<*>) {
        addOrUpdateMessage(message)
    }

    private fun addOrUpdateMessage(message: IMMessage<*>) {
        val existingIndex = indexById[message.id]
        if (existingIndex != null && existingIndex in _messages.indices &&
            _messages[existingIndex].id == message.id
        ) {
            // Same id: replace in place (send status, echoed copy, edited content).
            _messages[existingIndex] = message
            return
        }
        val insertIndex = findInsertIndex(message)
        _messages.add(insertIndex, message)
        rebuildIndex()
    }

    fun addMessages(messages: List<IMMessage<*>>) {
        messages.forEach { addOrUpdateMessage(it) }
    }

    /**
     * Appends a page of older messages while keeping the newest-first order.
     * [messages] is expected to be ordered from oldest to newest.
     */
    fun addOlderMessages(messages: List<IMMessage<*>>) {
        messages.forEach { addOrUpdateMessage(it) }
    }

    fun removeMessage(message: IMMessage<*>) {
        _messages.removeIf { it.id == message.id }
        rebuildIndex()
    }

    /** Clears the loaded window while keeping the same instance (session identity). */
    fun reset() {
        _messages.clear()
        indexById.clear()
        loadedPage = 0
        hasMoreMessages = true
        isLoadingMoreMessages = false
    }

    private fun findInsertIndex(message: IMMessage<*>): Int {
        val timestamp = message.timestamp.time
        var low = 0
        var high = _messages.size
        while (low < high) {
            val mid = (low + high) ushr 1
            val candidate = _messages[mid]
            val candidateTime = candidate.timestamp.time
            val candidateIsNewer = candidateTime > timestamp ||
                    (candidateTime == timestamp && candidate.id > message.id)
            if (candidateIsNewer) {
                low = mid + 1
            } else {
                high = mid
            }
        }
        return low
    }

    private fun rebuildIndex() {
        indexById.clear()
        _messages.forEachIndexed { index, message ->
            indexById[message.id] = index
        }
    }
}
