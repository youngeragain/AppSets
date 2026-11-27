package xcj.app.appsets.ui.compose.camera

import android.app.Activity
import xcj.app.appsets.server.repository.QRCodeRepository
import xcj.app.appsets.server.repository.UserRepository
import xcj.app.appsets.usecase.QRCodeUseCase
import xcj.app.compose_share.ui.viewmodel.VisibilityComposeStateViewModel
import xcj.app.starter.android.util.PurpleLogger

class DesignCameraViewModel : VisibilityComposeStateViewModel() {

    companion object {
        private const val TAG = "CameraComposeViewModel"
    }

    init {
        PurpleLogger.current.d(TAG, "init")
    }

    val qrCodeUseCase: QRCodeUseCase = QRCodeUseCase(
        QRCodeRepository.getInstance(),
        UserRepository.getInstance()
    )

    fun updateCode(activity: Activity, rawValue: String) {
        qrCodeUseCase.onScannedBarcode(activity, rawValue)
    }
}