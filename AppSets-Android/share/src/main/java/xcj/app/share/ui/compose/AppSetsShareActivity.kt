package xcj.app.share.ui.compose

import AppSetsShareMainContent
import android.content.ComponentName
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModel
import xcj.app.share.base.DataContent
import xcj.app.share.base.ShareDevice
import xcj.app.share.base.ShareMethod
import xcj.app.share.http.HttpShareMethod
import xcj.app.share.http.common.ServerBootStateInfo
import xcj.app.share.ui.compose.theme.AppSetsTheme
import xcj.app.starter.android.ui.base.platform.DesignComponentActivity
import xcj.app.starter.android.ui.model.PlatformPermissionsUsage
import xcj.app.starter.android.usecase.PlatformUseCase
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.util.ContentType

class AppSetsShareActivity : DesignComponentActivity() {
    companion object {
        private const val TAG = "AppSetsShareActivity"

        const val INTENT_ACTION = "xcj.app.share"

        const val INTENT_CATEGORY = "xcj.app.share.main"

        const val CONTENT_FORM_APP = 0
        const val CONTENT_FORM_SYSTEM_APP = 1
        const val CONTENT_FORM_OTHER_APP = 2

    }

    private val viewModel: AppSetsShareViewModel by viewModels<AppSetsShareViewModel>()
    private var startActivityForResultLauncher: ActivityResultLauncher<Intent>? = null
    private var shareMethod: ShareMethod = HttpShareMethod()

    private fun makeActivityResultLauncher() {
        val activityResultCallback = ActivityResultCallback<ActivityResult> { result ->
            if (result.resultCode != RESULT_OK) {
                return@ActivityResultCallback
            }
            val returnIntent: Intent? = result.data
            if (returnIntent == null) {
                return@ActivityResultCallback
            }
            val hasShareDeviceAddress = returnIntent.hasExtra("APPSETS_SHARE_DEVICE_ADDRESSES")
            if (hasShareDeviceAddress) {
                val shareDeviceAddresses =
                    returnIntent.getStringArrayExtra("APPSETS_SHARE_DEVICE_ADDRESSES")
                getShareMethod().onScanShareDeviceAddress(shareDeviceAddresses)
            } else {
                val clipData = returnIntent.clipData
                if (clipData != null) {
                    for (i in 0 until clipData.itemCount) {
                        val uri: Uri = clipData.getItemAt(i).uri
                        handleFileUri(uri)
                    }
                } else if (returnIntent.data != null) {
                    val uri: Uri = returnIntent.data!!
                    handleFileUri(uri)
                }
            }
        }
        startActivityForResultLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
            activityResultCallback
        )

    }

    @Suppress("UNCHECKED_CAST")
    override fun <I, C : ActivityResultContract<I, *>> getActivityResultLauncher(
        contractClass: Class<C>,
        requestPrams: Any?
    ): ActivityResultLauncher<I>? {
        if (contractClass == ActivityResultContracts.StartActivityForResult::class.java) {
            return startActivityForResultLauncher as? ActivityResultLauncher<I>
        }
        return null
    }

    @Suppress("UNCHECKED_CAST")
    override fun <V : ViewModel> requireViewModel(): V? {
        return viewModel as? V
    }

    override fun isKeepScreenOn(): Boolean {
        return true
    }

    fun getShareMethod(): ShareMethod {
        return shareMethod
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val isDarkTheme = isSystemInDarkTheme()
            LaunchedEffect(isDarkTheme) {
                applySystemBarAppearance(isDarkTheme)
            }
            AppSetsTheme {
                AppSetsShareMainContent(
                    onBackClick = ::onBackClick,
                    onDiscoveryClick = ::onDiscoveryClick,
                    onCloseEstablishCLick = ::onCloseEstablishCLick,
                    onShareDeviceClick = ::onShareDeviceClick,
                    onAddFileContentClick = ::onAddFileContentClick,
                    onAddTextContentClick = ::onAddTextContentClick,
                    onContentViewClick = ::onContentViewClick,
                    onScanClick = ::onScanClick
                )
            }
        }
        makeActivityResultLauncher()
        viewModel.updateShareMethodTypeState(HttpShareMethod::class.java)
        shareMethod.init(this, viewModel)
        handleExternalShareContentIfNeeded(intent)
    }

    override fun onResume() {
        super.onResume()
        // DesignComponentActivity re-applies edge-to-edge in onResume; make the
        // status/navigation icons follow the actual dark/light theme afterwards.
        applySystemBarAppearance(
            (resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        )
    }

    private fun applySystemBarAppearance(isDark: Boolean) {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleExternalShareContentIfNeeded(intent)
    }

    private fun onScanClick() {
        val platformCameraPermission =
            PlatformPermissionsUsage.provideCamera(this)

        if (!platformCameraPermission.granted) {
            val permissionsToRequest = mutableListOf<String>()
            permissionsToRequest.addAll(platformCameraPermission.androidDefinitionNames)
            val relatives = platformCameraPermission.relativeAndroidDefinitionNames
            if (!relatives.isNullOrEmpty()) {
                permissionsToRequest.addAll(relatives)
            }
            PlatformUseCase.requestPermission(this, permissionsToRequest)
            return
        }
        val intent = Intent()
        val componentName = ComponentName(
            "xcj.app.container",
            "xcj.app.appsets.ui.compose.camera.CameraComposeActivity"
        )
        intent.setComponent(componentName)
        runCatching {
            val activityResultLauncher = getActivityResultLauncher(
                ActivityResultContracts.StartActivityForResult::class.java,
                null
            )
            activityResultLauncher?.launch(intent)
        }.onFailure {
            it.printStackTrace()
            PurpleLogger.current.d(TAG, "onScanClick, start CameraActivity failed!, ${it.message}")
        }
    }

    private fun onContentViewClick(dataContent: DataContent) {
        when (dataContent) {
            is DataContent.FileContent -> {
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW)
                    val uri =
                        FileProvider.getUriForFile(
                            this,
                            "$packageName.provider",
                            dataContent.file
                        )
                    intent.setDataAndType(uri, "*/*")
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    startActivity(intent)
                }.onFailure {
                    PurpleLogger.current.d(
                        TAG,
                        "onContentViewClick, startActivity failed, e:${it.message}"
                    )
                }
            }

            else -> Unit
        }
    }

    private fun onCloseEstablishCLick() {
        shareMethod.close()
    }

    private fun onAddFileContentClick() {
        val platformFilePermission =
            PlatformPermissionsUsage.provideFilePermission(this)
        if (!platformFilePermission.granted) {
            PurpleLogger.current.d(TAG, "onAddFileContentClick, No Android Permissions!")
            val permissionsToRequest = mutableListOf<String>()
            permissionsToRequest.addAll(platformFilePermission.androidDefinitionNames)
            val relatives = platformFilePermission.relativeAndroidDefinitionNames
            if (!relatives.isNullOrEmpty()) {
                permissionsToRequest.addAll(relatives)
            }
            PlatformUseCase.requestPermission(this, permissionsToRequest)
            return
        }
        PlatformUseCase.openSystemFileProvider(this, multiSelect = true)
    }

    private fun onAddTextContentClick(text: String) {
        if (text.isEmpty()) {
            return
        }
        viewModel.addPendingContent(this, text, CONTENT_FORM_APP)
    }

    fun onBackClick() {
        onBackPressedDispatcher.onBackPressed()
    }

    private fun onShareDeviceClick(shareDevice: ShareDevice, clickType: Int) {
        getShareMethod().onShareDeviceClick(shareDevice, clickType)
    }

    private fun onDiscoveryClick() {
        getShareMethod().discovery()
    }

    private fun handleFileUri(uri: Uri) {
        viewModel.addPendingContent(this, uri, CONTENT_FORM_SYSTEM_APP)
    }

    fun sendAll() {
        getShareMethod().sendAll()
    }

    fun openWebInterfaceList() {
        val shareMethod = getShareMethod()
        if (shareMethod !is HttpShareMethod) {
            return
        }
        val booted = shareMethod.serverBootStateInfoState.value as? ServerBootStateInfo.Booted
            ?: return
        val ip = booted.availableDeviceIp.firstOrNull()?.ip
        if (ip.isNullOrEmpty()) {
            return
        }
        val url = "http://$ip:${booted.port}/ui/apis"
        PurpleLogger.current.d(TAG, "openWebInterfaceList, url:$url")
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            PurpleLogger.current.d(
                TAG,
                "openWebInterfaceList, startActivity failed, e:${it.message}"
            )
        }
    }

    private fun handleExternalShareContentIfNeeded(
        intent: Intent?
    ) {
        if (intent == null) {
            return
        }
        when (intent.action) {
            Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE -> {
                handleIntentExternalContent(intent)
            }
        }
    }


    private fun handleIntentExternalContent(
        intent: Intent
    ) {
        if (intent.type == ContentType.TEXT_PLAIN) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { text ->
                viewModel.addPendingContent(this, text, CONTENT_FORM_OTHER_APP)
            }
        } else {
            val isMulti = intent.action == Intent.ACTION_SEND_MULTIPLE
            if (!isMulti) {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?.let { uri ->
                        viewModel.addPendingContent(this, uri, CONTENT_FORM_OTHER_APP)
                    }
            } else {
                IntentCompat.getParcelableArrayListExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java
                )?.let { uris ->
                    viewModel.addPendingContent(this, uris, CONTENT_FORM_OTHER_APP)
                }
            }
        }
    }
}