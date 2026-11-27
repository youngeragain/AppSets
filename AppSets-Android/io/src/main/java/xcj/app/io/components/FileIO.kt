package xcj.app.io.components

import android.content.Context
import android.net.Uri
import xcj.app.io.compress.ICompressor
import java.io.File

interface ObjectUploadOptions {
    fun getInfixPath(): String
    fun compressOptions(): ICompressor.CompressOptions
}

interface FileIO {

    interface ProgressObserver {
        fun id(): String
        fun removeSelfWhenDone(): Boolean = true
        fun onProgress(id: String, total: Long, current: Long)
    }

    /**
     * Progress observers are keyed by upload endpoint. Several uploads can run at the
     * same time (e.g. sending multiple attachments), so a single observer slot lost
     * every progress update except the last registered one.
     */
    fun registerProgressObserver(observer: ProgressObserver) {}

    fun unregisterProgressObserver(id: String) {}

    interface UploadResultObserver {
        fun id(): String
        fun removeOnDone(): Boolean = true
        fun onResult(
            id: String,
            isDone: Boolean,
            clientException: Exception?,
            serverException: Exception?
        )
    }

    suspend fun uploadWithFile(
        context: Context,
        file: File,
        urlEndpoint: String,
        uploadOptions: ObjectUploadOptions? = null
    )

    suspend fun uploadWithUri(
        context: Context,
        uri: Uri,
        urlEndpoint: String,
        uploadOptions: ObjectUploadOptions? = null
    )

    suspend fun uploadWithMultiFile(
        context: Context,
        files: List<File>,
        urlEndpoints: List<String>,
        uploadOptions: ObjectUploadOptions? = null
    )

    suspend fun uploadWithMultiUri(
        context: Context,
        uris: List<Uri>,
        urlEndpoints: List<String>,
        uploadOptions: ObjectUploadOptions? = null
    )

    suspend fun getFile(path: String): File?
}