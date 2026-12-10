package id.mystralcam.camera.domain.model

enum class LensFacing { BACK, FRONT, EXTERNAL }

/** Tipe lensa hasil heuristik panjang fokus ekuivalen 35 mm. Bukan data resmi dari vendor. */
enum class LensType { ULTRA_WIDE, MAIN, TELEPHOTO, FRONT, UNKNOWN }

data class Resolution(val width: Int, val height: Int) {
    val pixels: Long get() = width.toLong() * height
}

data class FpsRange(val low: Int, val high: Int)

data class LensInfo(
    val cameraId: String,
    val facing: LensFacing,
    val type: LensType,
    val focalLengthsMm: List<Float>,
    val equivalentFocalMm: Float?,
    val sensorWidthMm: Float?,
    val sensorHeightMm: Float?,
    val isLogicalMultiCamera: Boolean,
    val physicalCameraIds: Set<String>,
    /** Diisi jika lensa ini adalah kamera fisik di dalam kamera logis (bukan ID publik biasa). */
    val logicalParentId: String?,
    val hasFlash: Boolean,
    val zoomRatioMin: Float,
    val zoomRatioMax: Float,
    val jpegResolutions: List<Resolution>,
    val aeFpsRanges: List<FpsRange>,
) {
    val maxJpegResolution: Resolution? get() = jpegResolutions.firstOrNull()
}

data class CameraCapabilities(val lenses: List<LensInfo>) {
    val backLenses: List<LensInfo> get() = lenses.filter { it.facing == LensFacing.BACK }
    val hasBack: Boolean get() = backLenses.isNotEmpty()
    val hasFront: Boolean get() = lenses.any { it.facing == LensFacing.FRONT }
    val hasAnyCamera: Boolean get() = hasBack || hasFront
    val hasBackUltraWide: Boolean get() = backLenses.any { it.type == LensType.ULTRA_WIDE }
    val hasBackTelephoto: Boolean get() = backLenses.any { it.type == LensType.TELEPHOTO }
}
