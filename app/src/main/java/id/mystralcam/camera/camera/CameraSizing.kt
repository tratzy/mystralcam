package id.mystralcam.camera.camera

import id.mystralcam.camera.domain.model.AspectOption
import id.mystralcam.camera.domain.model.CameraCapabilities
import id.mystralcam.camera.domain.model.LensFacing
import id.mystralcam.camera.domain.model.LensInfo
import id.mystralcam.camera.domain.model.LensType
import id.mystralcam.camera.domain.model.Resolution
import kotlin.math.abs

/**
 * Memilih resolusi HD dan UHD dari resolusi JPEG yang benar-benar dilaporkan hardware.
 * UHD = resolusi terbesar untuk rasio itu. HD = yang paling dekat dengan ±2 MP (mis. 1920×1080 pada 16:9).
 * Tidak ada resolusi yang dikarang.
 */
object CameraSizing {
    private const val HD_TARGET_PIXELS = 2_073_600L
    private const val RATIO_TOLERANCE = 0.02f

    data class SizePair(val hd: Resolution?, val uhd: Resolution?)

    fun referenceLens(caps: CameraCapabilities, facing: LensFacing): LensInfo? {
        val candidates = caps.lenses.filter { it.facing == facing && it.logicalParentId == null }
        return candidates.firstOrNull { it.type == LensType.MAIN } ?: candidates.firstOrNull()
    }

    fun choose(caps: CameraCapabilities, facing: LensFacing, aspect: AspectOption): SizePair {
        val sizes = referenceLens(caps, facing)?.jpegResolutions.orEmpty().filter { matches(it, aspect) }
        if (sizes.isEmpty()) return SizePair(null, null)
        val uhd = sizes.maxBy { it.pixels }
        val hd = sizes.minBy { abs(it.pixels - HD_TARGET_PIXELS) }
        return SizePair(hd, uhd)
    }

    private fun matches(r: Resolution, aspect: AspectOption): Boolean {
        val w = maxOf(r.width, r.height).toFloat()
        val h = minOf(r.width, r.height).toFloat()
        return abs(w / h - aspect.ratio) < RATIO_TOLERANCE
    }
}
