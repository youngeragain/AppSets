package xcj.app.appsets.im

sealed interface ImState {
    data class Offline(val info: Any? = null) : ImState

    data class Online(val info: Any? = null) : ImState
}