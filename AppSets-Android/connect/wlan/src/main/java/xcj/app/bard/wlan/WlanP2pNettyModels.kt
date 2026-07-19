package xcj.app.bard.wlan

import java.io.Serializable

sealed class P2pPacket : Serializable {
    data class Handshake(val deviceName: String) : P2pPacket()
    data class Text(val content: String) : P2pPacket()
    data class FileHeader(val fileName: String, val fileSize: Long) : P2pPacket()
    data class FileChunk(val data: ByteArray) : P2pPacket()
    data class VideoStreamChunk(val data: ByteArray, val isKeyFrame: Boolean) : P2pPacket()
    data class Control(val command: String) : P2pPacket() {
        companion object {
            const val CMD_START_SCREEN_STREAM = "START_SCREEN_STREAM"
            const val CMD_START_CAMERA_STREAM = "START_CAMERA_STREAM"
            const val CMD_STOP_VIDEO_STREAM = "STOP_VIDEO_STREAM"
        }
    }
}
