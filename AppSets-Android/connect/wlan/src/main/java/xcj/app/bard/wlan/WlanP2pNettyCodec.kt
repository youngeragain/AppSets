package xcj.app.bard.wlan

import io.netty.buffer.ByteBuf
import io.netty.channel.ChannelHandlerContext
import io.netty.handler.codec.ByteToMessageDecoder
import io.netty.handler.codec.MessageToByteEncoder
import java.nio.charset.StandardCharsets

class P2pPacketEncoder : MessageToByteEncoder<P2pPacket>() {
    override fun encode(ctx: ChannelHandlerContext, msg: P2pPacket, out: ByteBuf) {
        out.writeShort(0xABCD) // Magic Number
        when (msg) {
            is P2pPacket.Handshake -> {
                out.writeByte(0x00)
                val bytes = msg.deviceName.toByteArray(StandardCharsets.UTF_8)
                out.writeInt(bytes.size)
                out.writeBytes(bytes)
            }

            is P2pPacket.Text -> {
                out.writeByte(0x01)
                val bytes = msg.content.toByteArray(StandardCharsets.UTF_8)
                out.writeInt(bytes.size)
                out.writeBytes(bytes)
            }

            is P2pPacket.FileHeader -> {
                out.writeByte(0x02)
                val nameBytes = msg.fileName.toByteArray(StandardCharsets.UTF_8)
                out.writeInt(nameBytes.size + 12) // 4 (nameLength) + nameLength + 8 (fileSize)
                out.writeInt(nameBytes.size)
                out.writeBytes(nameBytes)
                out.writeLong(msg.fileSize)
            }

            is P2pPacket.FileChunk -> {
                out.writeByte(0x03)
                out.writeInt(msg.data.size)
                out.writeBytes(msg.data)
            }

            is P2pPacket.VideoStreamChunk -> {
                out.writeByte(0x04)
                out.writeInt(msg.data.size + 1) // data length + isKeyFrame (1 byte)
                out.writeBytes(msg.data)
                out.writeByte(if (msg.isKeyFrame) 1 else 0)
            }

            is P2pPacket.Control -> {
                out.writeByte(0x05)
                val bytes = msg.command.toByteArray(StandardCharsets.UTF_8)
                out.writeInt(bytes.size)
                out.writeBytes(bytes)
            }
        }
    }
}

class P2pPacketDecoder : ByteToMessageDecoder() {
    override fun decode(ctx: ChannelHandlerContext, inBuf: ByteBuf, out: MutableList<Any>) {
        if (inBuf.readableBytes() < 7) return // Magic(2) + Type(1) + Length(4)

        inBuf.markReaderIndex()
        val magic = inBuf.readUnsignedShort().toInt()
        if (magic != 0xABCD) {
            inBuf.clear()
            ctx.close()
            return
        }

        val type = inBuf.readByte()
        val length = inBuf.readInt()

        if (inBuf.readableBytes() < length) {
            inBuf.resetReaderIndex()
            return
        }

        when (type.toInt()) {
            0x00 -> {
                val bytes = ByteArray(length)
                inBuf.readBytes(bytes)
                out.add(P2pPacket.Handshake(String(bytes, StandardCharsets.UTF_8)))
            }

            0x01 -> {
                val bytes = ByteArray(length)
                inBuf.readBytes(bytes)
                out.add(P2pPacket.Text(String(bytes, StandardCharsets.UTF_8)))
            }

            0x02 -> {
                val nameLength = inBuf.readInt()
                val nameBytes = ByteArray(nameLength)
                inBuf.readBytes(nameBytes)
                val fileSize = inBuf.readLong()
                out.add(P2pPacket.FileHeader(String(nameBytes, StandardCharsets.UTF_8), fileSize))
            }

            0x03 -> {
                val bytes = ByteArray(length)
                inBuf.readBytes(bytes)
                out.add(P2pPacket.FileChunk(bytes))
            }

            0x04 -> {
                val data = ByteArray(length - 1)
                inBuf.readBytes(data)
                val isKeyFrame = inBuf.readByte().toInt() == 1
                out.add(P2pPacket.VideoStreamChunk(data, isKeyFrame))
            }

            0x05 -> {
                val bytes = ByteArray(length)
                inBuf.readBytes(bytes)
                out.add(P2pPacket.Control(String(bytes, StandardCharsets.UTF_8)))
            }

            else -> {
                inBuf.clear()
                ctx.close()
            }
        }
    }
}
