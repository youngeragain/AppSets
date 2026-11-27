package xcj.app.share.wlanp2p

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import xcj.app.share.base.DataContent
import xcj.app.share.base.DeviceName
import xcj.app.share.wlanp2p.base.DataHandleExceptionListener
import xcj.app.share.wlanp2p.base.P2pShareDevice
import xcj.app.share.wlanp2p.common.FrameProtocol
import xcj.app.share.wlanp2p.common.P2pOneThread
import xcj.app.share.wlanp2p.common.ReadThread
import xcj.app.share.wlanp2p.common.WriteThread
import xcj.app.starter.test.AndroidContextFileDir
import xcj.app.starter.test.LocalAndroidContextFileDir
import xcj.app.web.webserver.interfaces.ContentReceivedListener
import java.io.File
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class ShareTransferTest {

    private fun device(name: String) = P2pShareDevice(deviceName = DeviceName(name))

    @Test
    fun `v2 header carries resume data and checksum slots`() {
        val frame = FrameProtocol.encodeStartFrameV2(
            uuid = "uuid",
            contentType = "application/file",
            fileName = "file.bin",
            contentLength = 1024L,
            chunkCount = 1,
            resumeOffset = 512L,
            checksum = 0x12345678,
            resumeKey = "k".repeat(FrameProtocol.RESUME_KEY_SIZE)
        )
        assertEquals(
            FrameProtocol.FRAME_PREFIX_SIZE + FrameProtocol.V2_HEADER_PAYLOAD_SIZE,
            frame.size
        )
    }

    @Test
    fun `frame header is fixed size and long names are truncated`() {
        val longName = "a".repeat(2000)
        val frame = FrameProtocol.encodeStartFrame(
            uuid = "uuid",
            contentType = "application/file",
            fileName = longName,
            contentLength = 42L,
            isContentChunked = true,
            chunkCount = 3
        )
        assertEquals(
            FrameProtocol.FRAME_PREFIX_SIZE + FrameProtocol.HEADER_PAYLOAD_SIZE,
            frame.size
        )

        val payload = frame.copyOfRange(
            FrameProtocol.FRAME_PREFIX_SIZE,
            FrameProtocol.FRAME_PREFIX_SIZE + FrameProtocol.HEADER_PAYLOAD_SIZE
        )
        val nameBytes = payload.copyOfRange(
            FrameProtocol.HEADER_FILE_NAME_OFFSET,
            FrameProtocol.HEADER_FILE_NAME_OFFSET + FrameProtocol.FILE_NAME_SIZE
        )
        assertEquals(FrameProtocol.FILE_NAME_SIZE, nameBytes.size)
        assertTrue(nameBytes.all { it == 'a'.code.toByte() })
    }

    @Test
    fun `multiple payloads arrive in order`() {
        ServerSocket(0).use { serverSocket ->
            val clientSocket = Socket("127.0.0.1", serverSocket.localPort)
            val serverSideSocket = serverSocket.accept()

            val received = Collections.synchronizedList(mutableListOf<String>())
            val largePayload = "x".repeat(300 * 1024)
            val latch = CountDownLatch(3)
            val listener = object : ContentReceivedListener {
                override fun onContentReceived(content: Any) {
                    if (content is DataContent.StringContent) {
                        received.add(content.content)
                        latch.countDown()
                    }
                }
            }

            val readThread = ReadThread(
                P2pOneThread(
                    device("receiver"),
                    "127.0.0.1",
                    serverSocket.localPort,
                    null,
                    null,
                    listener,
                    null,
                    null,
                    null
                ),
                serverSideSocket,
                null,
                listener,
                null
            )
            val writeThread = WriteThread(device("sender"), clientSocket, null, null)

            readThread.start()
            writeThread.start()
            try {
                writeThread.writeString("first", "id-1")
                writeThread.writeString("second", "id-2")
                writeThread.writeString(largePayload, "id-3")

                assertTrue("payloads were not received", latch.await(10, TimeUnit.SECONDS))
                assertEquals(listOf("first", "second", largePayload), received)
            } finally {
                readThread.setExit(true)
                writeThread.setClosed(true)
                runCatching { clientSocket.close() }
                runCatching { serverSideSocket.close() }
            }
        }
    }

    @Test
    fun `v2 file payload is checksum verified and saved completely`() {
        val shareDir = kotlin.io.path.createTempDirectory("share-v2-test").toFile()
        val sourceFile = File.createTempFile("source-v2", ".bin").apply {
            writeBytes(ByteArray(128 * 1024) { (it % 249).toByte() })
        }
        LocalAndroidContextFileDir provide AndroidContextFileDir(
            appSetsShareDir = shareDir.absolutePath
        )
        try {
            ServerSocket(0).use { serverSocket ->
                val clientSocket = Socket("127.0.0.1", serverSocket.localPort)
                val serverSideSocket = serverSocket.accept()
                val latch = CountDownLatch(1)
                var receivedFile: File? = null
                val listener = object : ContentReceivedListener {
                    override fun onContentReceived(content: Any) {
                        if (content is DataContent.FileContent) {
                            receivedFile = content.file
                            latch.countDown()
                        }
                    }
                }
                val readThread = ReadThread(
                    P2pOneThread(
                        device("receiver"),
                        "127.0.0.1",
                        serverSocket.localPort,
                        null,
                        null,
                        listener,
                        null,
                        null,
                        null
                    ),
                    serverSideSocket,
                    null,
                    listener,
                    null
                )
                val writeThread = WriteThread(device("sender"), clientSocket, null, null)
                readThread.start()
                writeThread.start()
                try {
                    val resumeKey = "k".repeat(FrameProtocol.RESUME_KEY_SIZE)
                    runBlocking {
                        writeThread.writeFileContent(
                            file = sourceFile,
                            uuid = "v2-file-id",
                            frameVersion = 2,
                            resumeOffset = 0L,
                            resumeKey = resumeKey
                        )
                    }
                    assertTrue(runBlocking { writeThread.awaitIdle() })
                    assertTrue(latch.await(10, TimeUnit.SECONDS))
                    assertArrayEquals(sourceFile.readBytes(), receivedFile!!.readBytes())
                    assertTrue(
                        "partial file should be removed",
                        !File(shareDir, ".partial").exists()
                    )
                } finally {
                    readThread.setExit(true)
                    writeThread.setClosed(true)
                    runCatching { clientSocket.close() }
                    runCatching { serverSideSocket.close() }
                }
            }
        } finally {
            sourceFile.delete()
            shareDir.deleteRecursively()
        }
    }

    @Test
    fun `v2 file payload resumes from an existing partial file`() {
        val shareDir = kotlin.io.path.createTempDirectory("share-resume-test").toFile()
        val sourceFile = File.createTempFile("source-resume", ".bin").apply {
            writeBytes(ByteArray(96 * 1024) { (it % 241).toByte() })
        }
        LocalAndroidContextFileDir provide AndroidContextFileDir(
            appSetsShareDir = shareDir.absolutePath
        )
        val resumeKey = "r".repeat(FrameProtocol.RESUME_KEY_SIZE)
        val resumeOffset = 32L * 1024
        try {
            val partialDir = File(shareDir, ".partial").apply { mkdirs() }
            File(partialDir, "$resumeKey.part").writeBytes(
                sourceFile.readBytes().copyOfRange(0, resumeOffset.toInt())
            )
            File(partialDir, "$resumeKey.meta").writeText(
                """{"name":"resumed.bin","totalLength":${sourceFile.length()}}"""
            )

            ServerSocket(0).use { serverSocket ->
                val clientSocket = Socket("127.0.0.1", serverSocket.localPort)
                val serverSideSocket = serverSocket.accept()
                val latch = CountDownLatch(1)
                var receivedFile: File? = null
                val errors = Collections.synchronizedList(mutableListOf<String>())
                val listener = object : ContentReceivedListener {
                    override fun onContentReceived(content: Any) {
                        if (content is DataContent.FileContent) {
                            receivedFile = content.file
                            latch.countDown()
                        }
                    }
                }
                val errorListener = DataHandleExceptionListener { type, e ->
                    errors.add("$type:${e.message}")
                }
                val readThread = ReadThread(
                    P2pOneThread(
                        device("receiver"),
                        "127.0.0.1",
                        serverSocket.localPort,
                        null,
                        null,
                        listener,
                        null,
                        null,
                        null
                    ),
                    serverSideSocket,
                    null,
                    listener,
                    errorListener
                )
                val writeThread = WriteThread(device("sender"), clientSocket, null, errorListener)
                readThread.start()
                writeThread.start()
                try {
                    runBlocking {
                        writeThread.writeFileContent(
                            file = sourceFile,
                            uuid = "resume-file-id",
                            frameVersion = 2,
                            resumeOffset = resumeOffset,
                            resumeKey = resumeKey
                        )
                    }
                    assertTrue(runBlocking { writeThread.awaitIdle() })
                    assertTrue(
                        "resume failed, errors=$errors, " +
                                "partial=${partialDir.list()?.toList()}, " +
                                "received=$receivedFile",
                        latch.await(10, TimeUnit.SECONDS)
                    )
                    assertArrayEquals(sourceFile.readBytes(), receivedFile!!.readBytes())
                    assertTrue(
                        "partial file should be removed after completion",
                        !File(partialDir, "$resumeKey.part").exists()
                    )
                } finally {
                    readThread.setExit(true)
                    writeThread.setClosed(true)
                    runCatching { clientSocket.close() }
                    runCatching { serverSideSocket.close() }
                }
            }
        } finally {
            sourceFile.delete()
            shareDir.deleteRecursively()
        }
    }

    @Test
    fun `v2 frame with a bad checksum is rejected and removed`() {
        val shareDir = kotlin.io.path.createTempDirectory("share-corrupt-test").toFile()
        LocalAndroidContextFileDir provide AndroidContextFileDir(
            appSetsShareDir = shareDir.absolutePath
        )
        try {
            ServerSocket(0).use { serverSocket ->
                val clientSocket = Socket("127.0.0.1", serverSocket.localPort)
                val serverSideSocket = serverSocket.accept()
                val delivered = Collections.synchronizedList(mutableListOf<String>())
                val errors = Collections.synchronizedList(mutableListOf<String>())
                val listener = object : ContentReceivedListener {
                    override fun onContentReceived(content: Any) {
                        delivered.add(content.toString())
                    }
                }
                val errorListener = DataHandleExceptionListener { type, e ->
                    errors.add("$type:${e.message}")
                }
                val readThread = ReadThread(
                    P2pOneThread(
                        device("receiver"),
                        "127.0.0.1",
                        serverSocket.localPort,
                        null,
                        null,
                        listener,
                        null,
                        null,
                        null
                    ),
                    serverSideSocket,
                    null,
                    listener,
                    errorListener
                )
                readThread.start()
                try {
                    val payload = ByteArray(8 * 1024) { it.toByte() }
                    val frame = FrameProtocol.encodeStartFrameV2(
                        uuid = "corrupt-frame",
                        contentType = xcj.app.starter.util.ContentType.APPLICATION_FILE,
                        fileName = "corrupt.bin",
                        contentLength = payload.size.toLong(),
                        chunkCount = 1,
                        resumeOffset = 0L,
                        checksum = 0x0BADBEEF,
                        resumeKey = ""
                    )
                    clientSocket.getOutputStream().apply {
                        write(frame)
                        write(payload)
                        flush()
                    }
                    readThread.join(5_000)
                    assertTrue("reader should stop after checksum failure", !readThread.isAlive)
                    assertTrue("no content should be delivered", delivered.isEmpty())
                    assertTrue(
                        "checksum failure should be reported, errors=$errors",
                        errors.any { it.contains("checksum", ignoreCase = true) }
                    )
                    assertTrue(
                        "corrupt file should be deleted",
                        !File(shareDir, "corrupt.bin").exists()
                    )
                } finally {
                    readThread.setExit(true)
                    runCatching { clientSocket.close() }
                    runCatching { serverSideSocket.close() }
                }
            }
        } finally {
            shareDir.deleteRecursively()
        }
    }

    @Test
    fun `file payload is framed completely and saved with the same content`() {
        val shareDir = kotlin.io.path.createTempDirectory("share-test").toFile()
        val sourceFile = File.createTempFile("source", ".bin").apply {
            writeBytes(ByteArray(256 * 1024) { (it % 251).toByte() })
        }
        LocalAndroidContextFileDir provide AndroidContextFileDir(
            appSetsShareDir = shareDir.absolutePath
        )

        try {
            ServerSocket(0).use { serverSocket ->
                val clientSocket = Socket("127.0.0.1", serverSocket.localPort)
                val serverSideSocket = serverSocket.accept()

                val latch = CountDownLatch(1)
                var receivedFile: File? = null
                val listener = object : ContentReceivedListener {
                    override fun onContentReceived(content: Any) {
                        if (content is DataContent.FileContent) {
                            receivedFile = content.file
                            latch.countDown()
                        }
                    }
                }
                val readThread = ReadThread(
                    P2pOneThread(
                        device("receiver"),
                        "127.0.0.1",
                        serverSocket.localPort,
                        null,
                        null,
                        listener,
                        null,
                        null,
                        null
                    ),
                    serverSideSocket,
                    null,
                    listener,
                    null
                )
                val writeThread = WriteThread(device("sender"), clientSocket, null, null)
                readThread.start()
                writeThread.start()
                try {
                    runBlocking { writeThread.writeFileContent(sourceFile, "file-id") }
                    assertTrue(
                        "file was not received",
                        runBlocking { writeThread.awaitIdle() }
                    )
                    assertTrue("file callback missing", latch.await(10, TimeUnit.SECONDS))
                    val savedFile = receivedFile
                    assertTrue("saved file is null", savedFile != null)
                    assertTrue("saved file does not exist", savedFile!!.exists())
                    assertEquals(sourceFile.length(), savedFile.length())
                    assertArrayEquals(sourceFile.readBytes(), savedFile.readBytes())
                } finally {
                    readThread.setExit(true)
                    writeThread.setClosed(true)
                    runCatching { clientSocket.close() }
                    runCatching { serverSideSocket.close() }
                }
            }
        } finally {
            sourceFile.delete()
            shareDir.deleteRecursively()
        }
    }
}
