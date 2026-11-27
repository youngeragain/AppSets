package xcj.app.web.webserver.base

import io.netty.handler.codec.http.HttpContent
import io.netty.handler.codec.http.multipart.FileUpload
import io.netty.handler.codec.http.multipart.HttpPostRequestDecoder
import io.netty.handler.codec.http.multipart.InterfaceHttpData
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.web.webserver.interfaces.ComponentsProvider
import xcj.app.web.webserver.interfaces.ListenersProvider
import java.io.Closeable
import java.io.File
import java.util.UUID

class ContentUploadN(
    val id: String = UUID.randomUUID().toString()
) : Closeable {
    companion object {
        private const val TAG = "FileUploadN"
    }

    var current: Long = 0L
    var total: Long = 0L
    var contentId: String? = null

    private val progressThrottle = ProgressThrottle()

    private val files: MutableSet<File> =
        java.util.Collections.synchronizedSet(mutableSetOf())

    fun addHttpContent(
        httpContent: HttpContent,
        httpPostRequestDecoder: HttpPostRequestDecoder,
        componentsProvider: ComponentsProvider?,
        listenersProvider: ListenersProvider?
    ) {
        val currentPartialHttpData = httpPostRequestDecoder.currentPartialHttpData()

        if (currentPartialHttpData is FileUpload) {
            val currentFileUpload = currentPartialHttpData
            current = currentFileUpload.length()
            val receiveProgressListener = listenersProvider?.provideReceiveProgressListener()
            if (receiveProgressListener != null &&
                progressThrottle.shouldReport(current, total)
            ) {
                val dataProgressInfo = DataProgressInfoPool.obtainById(id)
                dataProgressInfo.name = currentFileUpload.filename
                dataProgressInfo.total = total
                dataProgressInfo.current = current
                receiveProgressListener.onProgress(dataProgressInfo)
            }
        }
        try {
            while (httpPostRequestDecoder.hasNext()) {
                val interfaceHttpData = httpPostRequestDecoder.next()
                if (interfaceHttpData.httpDataType != InterfaceHttpData.HttpDataType.FileUpload) {
                    continue
                }
                if (interfaceHttpData !is FileUpload) {
                    continue
                }
                val fileUpload = interfaceHttpData
                if (interfaceHttpData.isCompleted) {
                    if (RecentRequestIds.contains(contentId)) {
                        // Retried upload: the first request already saved it.
                        PurpleLogger.current.d(
                            TAG,
                            "addHttpContent, duplicate contentId:$contentId, drop upload"
                        )
                        fileUpload.release()
                        continue
                    }
                    val fileCreator = componentsProvider?.provideFileCreator()
                    if (fileCreator != null) {
                        val fileToSave =
                            fileCreator.makeFileIfNeeded(fileUpload.filename, createFile = false)
                        if (fileToSave != null) {
                            val renamed = fileUpload.renameTo(fileToSave)
                            if (renamed) {
                                files.add(fileToSave)
                            } else {
                                PurpleLogger.current.d(
                                    TAG,
                                    "addHttpContent, renameTo failed, save as:$fileToSave"
                                )
                                // Releasing a successfully renamed upload would
                                // delete the saved file, so only drop the
                                // temporary file when the rename failed.
                                fileUpload.release()
                            }
                        } else {
                            fileUpload.release()
                        }
                    } else {
                        fileUpload.release()
                    }
                    PurpleLogger.current.d(TAG, "addHttpContent, handle fileUpload done")
                }

            }
        } catch (e: Exception) {
            e.printStackTrace()
            PurpleLogger.current.d(TAG, "addHttpContent, failed, ${e.message}")
        } finally {
            //httpContent.release()
        }
    }

    override fun close() {
        files.clear()
    }

    fun getContents(): Set<File> {
        return files
    }
}
