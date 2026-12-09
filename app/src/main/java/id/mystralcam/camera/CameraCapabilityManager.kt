package id.mystralcam.camera

import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import android.hardware.camera2.CameraCharacteristics

/** Reads capabilities exposed by CameraX/Camera2; values are device-reported, not assumed. */
class CameraCapabilityManager {
    fun inspect(provider: ProcessCameraProvider): List<CameraCapability> =
        provider.availableCameraInfos.mapNotNull { info -> inspect(info) }

    private fun inspect(info: CameraInfo): CameraCapability? = runCatching {
        val camera2 = Camera2CameraInfo.from(info)
        val characteristics = camera2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
        val facing = when (info.lensFacing) {
            CameraSelector.LENS_FACING_BACK -> "Belakang"
            CameraSelector.LENS_FACING_FRONT -> "Depan"
            else -> "Tidak diketahui"
        }
        CameraCapability(
            cameraId = camera2.cameraId,
            facing = facing,
            focalLengthsMm = characteristics?.toList().orEmpty()
        )
    }.getOrNull()
}

data class CameraCapability(
    val cameraId: String,
    val facing: String,
    val focalLengthsMm: List<Float>
)
