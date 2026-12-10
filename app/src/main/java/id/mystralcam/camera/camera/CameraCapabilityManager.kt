package id.mystralcam.camera.camera

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import id.mystralcam.camera.domain.model.CameraCapabilities
import id.mystralcam.camera.domain.model.FpsRange
import id.mystralcam.camera.domain.model.LensFacing
import id.mystralcam.camera.domain.model.LensInfo
import id.mystralcam.camera.domain.model.Resolution
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Membaca kemampuan kamera langsung dari Camera2 (CameraCharacteristics).
 * Tidak memerlukan izin kamera. Memanggil [detect] sebaiknya dari thread non-UI.
 */
@Singleton
class CameraCapabilityManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val manager: CameraManager
        get() = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    fun detect(): CameraCapabilities {
        val publicIds = runCatching { manager.cameraIdList.toList() }.getOrDefault(emptyList())
        val seen = mutableSetOf<String>()
        val result = mutableListOf<LensInfo>()

        for (id in publicIds) {
            val lens = runCatching { readLens(id, null, null) }.getOrNull() ?: continue
            if (seen.add(id)) result += lens
            // Kamera fisik di balik kamera logis (sering berisi ultra-wide / telephoto).
            for (physicalId in lens.physicalCameraIds) {
                if (physicalId in publicIds || !seen.add(physicalId)) continue
                runCatching { readLens(physicalId, lens.facing, id) }.getOrNull()?.let { result += it }
            }
        }
        return CameraCapabilities(result)
    }

    private fun readLens(id: String, facingFallback: LensFacing?, parentId: String?): LensInfo {
        val c = manager.getCameraCharacteristics(id)

        val facing = when (c.get(CameraCharacteristics.LENS_FACING)) {
            CameraCharacteristics.LENS_FACING_FRONT -> LensFacing.FRONT
            CameraCharacteristics.LENS_FACING_BACK -> LensFacing.BACK
            CameraCharacteristics.LENS_FACING_EXTERNAL -> LensFacing.EXTERNAL
            else -> facingFallback ?: LensFacing.EXTERNAL
        }

        val focal = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.toList().orEmpty()
        val sensor = c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val equivalent = if (sensor != null && focal.isNotEmpty()) {
            LensClassifier.equivalentFocalMm(focal.first(), sensor.width, sensor.height)
        } else null

        val isLogical = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                ?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA) == true
        val physicalIds: Set<String> =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) c.physicalCameraIds else emptySet()

        var zoomMin = 1f
        var zoomMax = c.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            c.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)?.let {
                zoomMin = it.lower
                zoomMax = it.upper
            }
        }

        val jpeg = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?.getOutputSizes(ImageFormat.JPEG)
            ?.map { Resolution(it.width, it.height) }
            ?.sortedByDescending { it.pixels }
            .orEmpty()

        val fps = c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
            ?.map { FpsRange(it.lower, it.upper) }
            .orEmpty()

        return LensInfo(
            cameraId = id,
            facing = facing,
            type = LensClassifier.classify(facing, equivalent),
            focalLengthsMm = focal,
            equivalentFocalMm = equivalent,
            sensorWidthMm = sensor?.width,
            sensorHeightMm = sensor?.height,
            isLogicalMultiCamera = isLogical,
            physicalCameraIds = physicalIds,
            logicalParentId = parentId,
            hasFlash = c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true,
            zoomRatioMin = zoomMin,
            zoomRatioMax = zoomMax,
            jpegResolutions = jpeg,
            aeFpsRanges = fps,
        )
    }
}
