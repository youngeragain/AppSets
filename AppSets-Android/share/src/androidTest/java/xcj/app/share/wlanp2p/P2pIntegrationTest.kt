package xcj.app.share.wlanp2p

import android.net.wifi.p2p.WifiP2pDevice
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import xcj.app.share.base.DataContent
import xcj.app.share.base.DeviceAddress
import xcj.app.share.base.DeviceIP
import xcj.app.share.base.DeviceName
import xcj.app.share.wlanp2p.base.LogicEstablishListener
import xcj.app.share.wlanp2p.base.P2pShareDevice
import xcj.app.share.wlanp2p.base.WlanP2pContent
import xcj.app.share.wlanp2p.common.P2pOneThread
import xcj.app.share.wlanp2p.common.computeResumeKey
import xcj.app.starter.test.AndroidContextFileDir
import xcj.app.starter.test.LocalAndroidContextFileDir
import xcj.app.web.webserver.base.DataProgressInfo
import xcj.app.web.webserver.interfaces.ContentReceivedListener
import xcj.app.web.webserver.interfaces.ProgressListener
import java.io.File
import java.net.ServerSocket
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class P2pIntegrationTest {

    private fun device(name: String) = P2pShareDevice(
        wifiP2pDevice = WifiP2pDevice().apply { deviceName = name },
        deviceName = DeviceName(name),
        deviceAddress = DeviceAddress(ips = listOf(DeviceIP("127.0.0.1")))
    )

    @Test
    fun fileTransferNegotiatesV2AndResumes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val shareDir = File(context.cacheDir, "share-it-${System.currentTimeMillis()}")
            .apply { mkdirs() }
        LocalAndroidContextFileDir provide AndroidContextFileDir(
            appSetsShareDir = shareDir.absolutePath
        )
        val probe = ServerSocket(0)
        val port = probe.localPort
        probe.close()

        val serverDevice = device("it-server")
        val clientDevice = device("it-client")
        val receivedFiles = Collections.synchronizedList(mutableListOf<File>())
        val firstLatch = CountDownLatch(1)
        val secondLatch = CountDownLatch(1)
        val progressEvents =
            Collections.synchronizedList(mutableListOf<DataProgressInfo>())
        val contentListener = object : ContentReceivedListener {
            override fun onContentReceived(content: Any) {
                if (content is DataContent.FileContent) {
                    val isFirst = receivedFiles.isEmpty()
                    receivedFiles.add(content.file)
                    if (isFirst) firstLatch.countDown() else secondLatch.countDown()
                }
            }
        }
        val progressListener = ProgressListener { progress ->
            progressEvents.add(progress.copy())
        }
        val established = CountDownLatch(1)
        val serverThread = P2pOneThread(
            serverDevice,
            null,
            port,
            progressListener,
            null,
            contentListener,
            null,
            null,
            null
        )
        val clientThread = P2pOneThread(
            clientDevice,
            "127.0.0.1",
            port,
            null,
            null,
            null,
            LogicEstablishListener { if (it) established.countDown() },
            null,
            null
        )
        val sourceFile = File(context.cacheDir, "it-source.bin").apply {
            writeBytes(ByteArray(1536 * 1024) { (it % 233).toByte() })
        }
        val resumeSource = File(context.cacheDir, "it-resume.bin").apply {
            writeBytes(ByteArray(96 * 1024) { (it % 251).toByte() })
        }

        serverThread.start()
        Thread.sleep(300)
        clientThread.start()
        try {
            assertTrue("connection not established", established.await(8, TimeUnit.SECONDS))
            val versionDeadline = System.currentTimeMillis() + 5_000
            while (clientThread.currentPeerProtocolVersion() < 2 &&
                System.currentTimeMillis() < versionDeadline
            ) {
                Thread.sleep(50)
            }
            assertEquals(2, clientThread.currentPeerProtocolVersion())

            val firstContent = DataContent.FileContent(sourceFile)
            runBlocking {
                assertTrue(
                    clientThread.writeContent(
                        context,
                        WlanP2pContent(serverDevice, firstContent)
                    )
                )
            }
            assertTrue("first file not received", firstLatch.await(5, TimeUnit.SECONDS))
            assertArrayEquals(sourceFile.readBytes(), receivedFiles[0].readBytes())

            // Seed a partial transfer on the receiver using the sender's key.
            val resumeContent = DataContent.FileContent(resumeSource)
            val resumeKey = computeResumeKey(
                context,
                clientDevice.deviceName.rawName,
                resumeContent
            )
            assertTrue("resume key missing", !resumeKey.isNullOrEmpty())
            val resumeOffset = 32L * 1024
            val partialDir = File(shareDir, ".partial").apply { mkdirs() }
            File(partialDir, "$resumeKey.part").writeBytes(
                resumeSource.readBytes().copyOfRange(0, resumeOffset.toInt())
            )
            File(partialDir, "$resumeKey.meta").writeText(
                """{"name":"it-resumed.bin","totalLength":${resumeSource.length()}}"""
            )
            progressEvents.clear()

            runBlocking {
                assertTrue(
                    clientThread.writeContent(
                        context,
                        WlanP2pContent(serverDevice, resumeContent)
                    )
                )
            }
            assertTrue("second file not received", secondLatch.await(5, TimeUnit.SECONDS))
            assertEquals(2, receivedFiles.size)
            assertArrayEquals(resumeSource.readBytes(), receivedFiles[1].readBytes())
            assertTrue(
                "transfer did not resume at $resumeOffset: $progressEvents",
                progressEvents.any {
                    it.uuid == resumeContent.id &&
                            it.total == resumeSource.length() &&
                            it.current >= resumeOffset
                }
            )
        } finally {
            clientThread.close()
            serverThread.close()
            runCatching { clientThread.join(2_000) }
            runCatching { serverThread.join(2_000) }
            sourceFile.delete()
            resumeSource.delete()
            shareDir.deleteRecursively()
        }
    }
}
