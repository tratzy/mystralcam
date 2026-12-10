package id.mystralcam.camera.camera

import id.mystralcam.camera.domain.model.LensFacing
import id.mystralcam.camera.domain.model.LensType
import kotlin.math.sqrt

/**
 * Klasifikasi lensa berdasarkan panjang fokus ekuivalen 35 mm.
 * Ini heuristik: Android tidak mengekspos "jenis lensa" secara resmi.
 */
object LensClassifier {
    private const val FULL_FRAME_DIAGONAL_MM = 43.27f
    private const val ULTRA_WIDE_MAX_EQ_MM = 21f
    private const val MAIN_MAX_EQ_MM = 40f

    fun equivalentFocalMm(focalMm: Float, sensorWidthMm: Float, sensorHeightMm: Float): Float? {
        val diagonal = sqrt(sensorWidthMm * sensorWidthMm + sensorHeightMm * sensorHeightMm)
        if (focalMm <= 0f || diagonal <= 0f) return null
        return focalMm * FULL_FRAME_DIAGONAL_MM / diagonal
    }

    fun classify(facing: LensFacing, equivalentMm: Float?): LensType = when {
        facing == LensFacing.FRONT -> LensType.FRONT
        equivalentMm == null || equivalentMm.isNaN() -> LensType.UNKNOWN
        equivalentMm < ULTRA_WIDE_MAX_EQ_MM -> LensType.ULTRA_WIDE
        equivalentMm < MAIN_MAX_EQ_MM -> LensType.MAIN
        else -> LensType.TELEPHOTO
    }
}
