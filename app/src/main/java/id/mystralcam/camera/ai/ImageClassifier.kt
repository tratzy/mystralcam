package id.mystralcam.camera.ai

import android.graphics.Bitmap
import android.media.FaceDetector
import id.mystralcam.camera.domain.model.PhotoCategory
import id.mystralcam.camera.processing.BitmapIO
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min

interface ImageClassifier {
    fun classify(bitmap: Bitmap): PhotoCategory
}

object CategoryRules {
    fun isNight(meanLuma: Float): Boolean = meanLuma < 0.18f
}

/**
 * Pengklasifikasi sederhana tanpa model AI. Hanya mengenali:
 * - NIGHT: gambar sangat gelap (rata-rata kecerahan rendah)
 * - PORTRAIT: ada wajah menurut android.media.FaceDetector
 * - selain itu GENERAL.
 * Landscape/Architecture/Object belum bisa dibedakan tanpa model klasifikasi; semuanya ditangani GENERAL.
 */
@Singleton
class HeuristicImageClassifier @Inject constructor() : ImageClassifier {
    override fun classify(bitmap: Bitmap): PhotoCategory {
        if (CategoryRules.isNight(BitmapIO.meanLuma(bitmap))) return PhotoCategory.NIGHT
        if (hasFace(bitmap)) return PhotoCategory.PORTRAIT
        return PhotoCategory.GENERAL
    }

    private fun hasFace(bitmap: Bitmap): Boolean = runCatching {
        val w = (min(320, bitmap.width) / 2) * 2
        val h = (bitmap.height.toFloat() * w / bitmap.width).toInt().coerceAtLeast(2)
        val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val rgb565 = scaled.copy(Bitmap.Config.RGB_565, false)
        if (scaled !== bitmap) scaled.recycle()
        val faces = arrayOfNulls<FaceDetector.Face>(3)
        val count = FaceDetector(rgb565.width, rgb565.height, 3).findFaces(rgb565, faces)
        rgb565.recycle()
        (0 until count).any { (faces[it]?.confidence() ?: 0f) >= 0.4f }
    }.getOrDefault(false)
}
