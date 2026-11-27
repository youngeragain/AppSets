package xcj.app.web.webserver.interfaces

fun interface ContentReceivedListener {
    fun onContentReceived(content: Any)

    /**
     * Called as soon as a transfer starts, so the UI can show a placeholder for
     * the item and attach live progress to it. Implementations that only care
     * about completed content can ignore it.
     */
    fun onContentReceiveStarted(content: Any) {
    }
}
