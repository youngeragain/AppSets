package xcj.app.io.components

import android.content.Context
import android.net.Uri
import com.tencent.cos.xml.CosXmlServiceConfig
import com.tencent.cos.xml.CosXmlSimpleService
import com.tencent.cos.xml.exception.CosXmlClientException
import com.tencent.cos.xml.exception.CosXmlServiceException
import com.tencent.cos.xml.listener.CosXmlProgressListener
import com.tencent.cos.xml.listener.CosXmlResultListener
import com.tencent.cos.xml.model.CosXmlRequest
import com.tencent.cos.xml.model.CosXmlResult
import com.tencent.cos.xml.model.PresignedUrlRequest
import com.tencent.cos.xml.model.`object`.GetObjectRequest
import com.tencent.cos.xml.transfer.TransferConfig
import com.tencent.cos.xml.transfer.TransferManager
import com.tencent.qcloud.core.auth.QCloudCredentialProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import xcj.app.io.components.FileIO.ProgressObserver
import xcj.app.io.components.FileIO.UploadResultObserver
import xcj.app.io.compress.CompressorHelper
import xcj.app.io.tencent.STSCredentialProvider
import xcj.app.io.tencent.TencentCosInfoProvider
import xcj.app.io.tencent.TencentCosRegionBucket
import xcj.app.starter.android.ktx.startWithHttpSchema
import xcj.app.starter.android.util.FileUtil
import xcj.app.starter.android.util.LocalMessenger
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.foundation.lazyStaticProvider
import xcj.app.starter.test.LocalAndroidContextFileDir
import xcj.app.starter.test.LocalApplication
import java.io.File

class SimpleFileIO : FileIO {
    companion object {
        private const val GET = "GET"
        private const val HOST = "Host"

        private const val TAG = "SimpleFileIO"

        const val MESSAGE_KEY_ON_COMPONENTS_INITIALED = "on_components_initialed"

        private const val PRESIGNED_URL_CACHE_TTL_MS = 6 * 60 * 60 * 1000L
        private const val PRESIGN_ERROR_COOLDOWN_MS = 1_000L
    }

    private data class CachedPresignedUrl(
        val url: String,
        val expiresAtMills: Long,
    )

    var shouldActive: Boolean = true

    var uploadResultObserver: UploadResultObserver? = null

    private val progressObservers =
        java.util.concurrent.ConcurrentHashMap<String, ProgressObserver>()

    override fun registerProgressObserver(observer: ProgressObserver) {
        progressObservers[observer.id()] = observer
    }

    override fun unregisterProgressObserver(id: String) {
        progressObservers.remove(id)
    }

    private var cosXmlService: CosXmlSimpleService? = null
    private var transferManager: TransferManager? = null

    private var tencentCosInfoProvider: TencentCosInfoProvider? = null

    private var lastExceptionTimeMills = 0L

    private val initMutex = Mutex()

    /**
     * The same object key used to produce a different signed URL on every mapping,
     * which defeats Coil's memory/disk cache. Keep a signed URL for a while so
     * repeated list refreshes reuse the exact same URL.
     */
    private val presignedUrlCache =
        java.util.concurrent.ConcurrentHashMap<String, CachedPresignedUrl>()

    fun isThirdComponentsInit(): Boolean {
        return tencentCosInfoProvider != null
    }

    fun initThirdComponents(tencentCosInfoProvider: TencentCosInfoProvider) {
        if (!shouldActive) {
            return
        }
        PurpleLogger.current.d(TAG, "initThirdComponents")
        if (this.tencentCosInfoProvider !== tencentCosInfoProvider) {
            cosXmlService = null
            transferManager = null
        }
        this.tencentCosInfoProvider = tencentCosInfoProvider
        LocalMessenger.post(MESSAGE_KEY_ON_COMPONENTS_INITIALED, true)
    }

    private suspend fun ensureCosXmlServiceIfNeeded(): Boolean {
        cosXmlService?.let { return true }
        return initMutex.withLock {
            cosXmlService?.let { return@withLock true }
            val infoProvider = tencentCosInfoProvider ?: return@withLock false
            try {
                val tencentCosRegionBucket = infoProvider.getTencentCosRegionBucket()
                    ?: return@withLock false
                val myCredentialProvider: QCloudCredentialProvider =
                    STSCredentialProvider(
                        infoProvider
                    )
                val serviceConfig = CosXmlServiceConfig.Builder()
                    .setRegion(tencentCosRegionBucket.region)
                    .isHttps(true)
                    .builder()
                val service =
                    CosXmlSimpleService(
                        LocalApplication.current,
                        serviceConfig,
                        myCredentialProvider
                    )
                val transferConfig = TransferConfig.Builder().build()
                cosXmlService = service
                transferManager = TransferManager(service, transferConfig)
                true
            } catch (cancellationException: CancellationException) {
                throw cancellationException
            } catch (exception: Exception) {
                PurpleLogger.current.d(
                    TAG,
                    "ensureCosXmlServiceIfNeeded failed:${exception.message}"
                )
                false
            }
        }
    }

    fun destroy() {
        tencentCosInfoProvider = null
        transferManager = null
        cosXmlService = null
        presignedUrlCache.clear()
    }

    private fun getUpdateResultListener(urlEndpoint: String): CosXmlResultListener {
        return object : CosXmlResultListener {
            override fun onSuccess(request: CosXmlRequest, result: CosXmlResult) {
                //val uploadResult = result as COSXMLUploadTaskResult
                PurpleLogger.current.d(TAG, "UpdateResultListener, onSuccess")
                val resultObserver = uploadResultObserver
                if (resultObserver != null && resultObserver.id() == urlEndpoint) {
                    resultObserver.onResult(urlEndpoint, true, null, null)
                    if (resultObserver.removeOnDone()) {
                        uploadResultObserver = null
                    }
                }
            }

            override fun onFail(
                request: CosXmlRequest,
                clientException: CosXmlClientException?,
                serviceException: CosXmlServiceException?,
            ) {
                val resultObserver = uploadResultObserver
                if (resultObserver != null && resultObserver.id() == urlEndpoint) {
                    resultObserver.onResult(urlEndpoint, false, clientException, serviceException)
                    if (resultObserver.removeOnDone()) {
                        uploadResultObserver = null
                    }
                }
                PurpleLogger.current.d(
                    TAG,
                    "UpdateResultListener, onFail, clientException:${clientException?.message} " +
                            "serviceException:${serviceException?.message}"
                )
            }
        }
    }

    private fun getUploadProgressListener(urlEndpoint: String): CosXmlProgressListener {
        return CosXmlProgressListener { complete, target ->
            val progressObserver = progressObservers[urlEndpoint] ?: return@CosXmlProgressListener
            progressObserver.onProgress(urlEndpoint, target, complete)
            if (target == complete && progressObserver.removeSelfWhenDone()) {
                progressObservers.remove(urlEndpoint)
            }
        }
    }

    override suspend fun uploadWithFile(
        context: Context,
        file: File,
        urlEndpoint: String,
        uploadOptions: ObjectUploadOptions?,
    ) {
        finalUploadPreCheck(context, file, urlEndpoint, uploadOptions)
    }


    private suspend fun finalUploadPreCheck(
        context: Context,
        file: File,
        urlEndpoint: String,
        uploadOptions: ObjectUploadOptions?,
    ) {
        if (!shouldActive) {
            return
        }
        PurpleLogger.current.d(TAG, "finalUploadPreCheck")
        ensureCosXmlServiceIfNeeded()
        val cosInfoProvider = tencentCosInfoProvider
        if (cosInfoProvider == null) {
            PurpleLogger.current.d(
                TAG,
                "finalUploadPreCheck, tencentCosInfoProvider is not init! return"
            )
            return
        }
        val transferManager = transferManager
        if (transferManager == null) {
            PurpleLogger.current.d(TAG, "finalUploadPreCheck, transferManager is null! return")
            return
        }

        val tencentCosRegionBucket = tencentCosInfoProvider?.getTencentCosRegionBucket()
        if (tencentCosRegionBucket == null) {
            PurpleLogger.current.d(
                TAG,
                "finalUploadPreCheck, tencentCosRegionBucket is null, return"
            )
            return
        }
        if (!file.exists() || !file.isFile || !file.canRead()) {
            PurpleLogger.current.d(TAG, "finalUploadPreCheck, file not valid! return")
            return
        }
        withContext(Dispatchers.IO) {
            val fileToUpload = compressedFileIfNeeded(context, file, uploadOptions)
            finalUpload(
                tencentCosRegionBucket,
                transferManager,
                fileToUpload,
                urlEndpoint,
                uploadOptions
            )
        }
    }

    private suspend fun compressedFileIfNeeded(
        context: Context,
        file: File,
        uploadOptions: ObjectUploadOptions?,
    ): File {
        return CompressorHelper().compress(context, file, uploadOptions?.compressOptions())
    }

    private fun finalUpload(
        tencentCosRegionBucket: TencentCosRegionBucket,
        transferManager: TransferManager,
        file: File,
        urlEndpoint: String,
        uploadOptions: ObjectUploadOptions?,
    ) {
        PurpleLogger.current.d(TAG, "finalUpload")
        val bucket = tencentCosRegionBucket.bucketName
        val infixPath = uploadOptions?.getInfixPath()
        val cosPath = if (infixPath != null) {
            "${tencentCosRegionBucket.filePathPrefix}${infixPath}${urlEndpoint}"
        } else {
            "${tencentCosRegionBucket.filePathPrefix}${urlEndpoint}"
        }
        val srcPath = file.toString()
        val uploadId: String? = null
        val cosxmlUploadTask = transferManager.upload(bucket, cosPath, srcPath, uploadId)
        cosxmlUploadTask.setCosXmlProgressListener(getUploadProgressListener(urlEndpoint))
        cosxmlUploadTask.setCosXmlResultListener(getUpdateResultListener(urlEndpoint))
    }

    override suspend fun uploadWithUri(
        context: Context,
        uri: Uri,
        urlEndpoint: String,
        uploadOptions: ObjectUploadOptions?,
    ) {
        val file = FileUtil.parseUriToAndroidUriFile(context, uri)?.file
        if (file == null) {
            PurpleLogger.current.d(TAG, "uploadWithUri, file is null, return")
            return
        }
        PurpleLogger.current.d(
            TAG,
            "uploadWithUri uri content file: $file"
        )
        finalUploadPreCheck(context, file, urlEndpoint, uploadOptions)
    }

    override suspend fun uploadWithMultiFile(
        context: Context,
        files: List<File>,
        urlEndpoints: List<String>,
        uploadOptions: ObjectUploadOptions?,
    ) {

    }

    override suspend fun uploadWithMultiUri(
        context: Context,
        uris: List<Uri>,
        urlEndpoints: List<String>,
        uploadOptions: ObjectUploadOptions?,
    ) {
        PurpleLogger.current.d(TAG, "uploadWithMultiUri")
        uris.forEachIndexed { index, uri ->
            uploadWithUri(context, uri, urlEndpoints[index], uploadOptions)
        }
    }

    suspend fun generatePreSign(
        urlEndpoint: String?,
        objectPathOptions: ObjectUploadOptions? = null,
    ): String? = withContext(Dispatchers.IO) {
        if (!shouldActive) {
            return@withContext "http://localhost/"
        }
        if (urlEndpoint.isNullOrEmpty()) {
            return@withContext null
        }
        if (urlEndpoint.startWithHttpSchema()) {
            return@withContext urlEndpoint
        }

        val now = System.currentTimeMillis()
        if (now - lastExceptionTimeMills < PRESIGN_ERROR_COOLDOWN_MS) {
            return@withContext null
        }

        val infixPath = objectPathOptions?.getInfixPath()
        val cacheKey = "${infixPath.orEmpty()}|$urlEndpoint"
        presignedUrlCache[cacheKey]?.let { cached ->
            if (cached.expiresAtMills > now) {
                return@withContext cached.url
            }
            presignedUrlCache.remove(cacheKey)
        }

        if (!ensureCosXmlServiceIfNeeded()) {
            // The COS metadata request can fail transiently (especially on the
            // first image of a list). Give it one quick retry before giving up.
            delay(300)
            if (!ensureCosXmlServiceIfNeeded()) {
                return@withContext null
            }
        }
        val xmlService = cosXmlService ?: return@withContext null

        val cosInfoProvider = tencentCosInfoProvider
        if (cosInfoProvider == null) {
            return@withContext null
        }

        val tencentCosRegionBucket = cosInfoProvider.getTencentCosRegionBucket()
        if (tencentCosRegionBucket == null) {
            return@withContext null
        }
        val bucket = tencentCosRegionBucket.bucketName

        val cosPath = if (!infixPath.isNullOrEmpty()) {
            "${tencentCosRegionBucket.filePathPrefix}${infixPath}${urlEndpoint}"
        } else {
            "${tencentCosRegionBucket.filePathPrefix}${urlEndpoint}"
        }

        val method = GET
        val preSignedUrlRequest = PresignedUrlRequest(
            bucket, cosPath
        )
        preSignedUrlRequest.setRequestMethod(method)

        preSignedUrlRequest.setSignKeyTime(43200)

        preSignedUrlRequest.addNoSignHeader(HOST)
        try {
            val preSignedURL = xmlService.getPresignedURL(preSignedUrlRequest)
            lastExceptionTimeMills = 0
            presignedUrlCache[cacheKey] = CachedPresignedUrl(
                url = preSignedURL,
                expiresAtMills = now + PRESIGNED_URL_CACHE_TTL_MS
            )
            return@withContext preSignedURL
        } catch (cancellationException: CancellationException) {
            throw cancellationException
        } catch (e: CosXmlClientException) {
            lastExceptionTimeMills = System.currentTimeMillis()
            // Force a fresh service/credential provider on the next attempt.
            cosXmlService = null
            PurpleLogger.current.w(
                TAG,
                "generatePreSign, exception, ${e.message}"
            )
        } catch (e: Exception) {
            lastExceptionTimeMills = System.currentTimeMillis()
            cosXmlService = null
            PurpleLogger.current.w(
                TAG,
                "generatePreSign, exception, ${e.message}"
            )
        }
        return@withContext null
    }

    override suspend fun getFile(path: String): File? {
        if (!shouldActive) {
            return null
        }
        val cosXmlService = cosXmlService ?: return null
        val tencentCosRegionBucket =
            tencentCosInfoProvider?.getTencentCosRegionBucket() ?: return null
        val tempFilesCacheDir = LocalAndroidContextFileDir.current.tempFilesCacheDir
        val objectRequest = GetObjectRequest(
            tencentCosRegionBucket.bucketName,
            path,
            tempFilesCacheDir.toString()
        )
        objectRequest.progressListener = CosXmlProgressListener { complete, target -> }

        runCatching {
            val getObjectResult = cosXmlService.getObject(objectRequest)
            return File(tempFilesCacheDir + path.substringAfterLast(File.separator)).run {
                if (exists()) {
                    this
                } else {
                    null
                }
            }
        }
        return null
    }
}

@JvmField
val LocalFileIO = lazyStaticProvider<SimpleFileIO>().apply {
    provide {
        val simpleFileIO = SimpleFileIO()
        simpleFileIO
    }
}
