package id.mystralcam.camera.ui.camera

import id.mystralcam.camera.domain.model.AspectOption
import id.mystralcam.camera.domain.model.CameraCapabilities
import id.mystralcam.camera.domain.model.CaptureQuality
import id.mystralcam.camera.domain.model.ExposureUi
import id.mystralcam.camera.domain.model.FlashSetting
import id.mystralcam.camera.domain.model.FocusUi
import id.mystralcam.camera.domain.model.LensFacing
import id.mystralcam.camera.domain.model.Resolution
import id.mystralcam.camera.domain.model.ZoomUi

data class CameraUiState(
    val capabilities: CameraCapabilities? = null,
    val facing: LensFacing = LensFacing.BACK,
    val showInfo: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val flash: FlashSetting = FlashSetting.OFF,
    val hasFlashUnit: Boolean = false,
    val ratio: AspectOption = AspectOption.R4_3,
    val quality: CaptureQuality = CaptureQuality.UHD,
    val hdSize: Resolution? = null,
    val uhdSize: Resolution? = null,
    val zoom: ZoomUi = ZoomUi(),
    val exposure: ExposureUi = ExposureUi(),
    val focus: FocusUi? = null,
    val pendingSaves: Int = 0,
) {
    /** UHD hanya tersedia jika hardware melaporkan resolusi yang lebih besar dari HD. */
    val uhdAvailable: Boolean get() = uhdSize != null && hdSize != null && uhdSize != hdSize
    val effectiveQuality: CaptureQuality
        get() = if (quality == CaptureQuality.UHD && uhdAvailable) CaptureQuality.UHD else CaptureQuality.HD
    val activeSize: Resolution?
        get() = if (effectiveQuality == CaptureQuality.UHD) uhdSize else hdSize
}
