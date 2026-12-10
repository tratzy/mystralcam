package id.mystralcam.camera.processing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import id.mystralcam.camera.ai.models.ImageScalePlan
import java.io.File

object BitmapIO {
    /**
     * Membaca JPEG, menerapkan rotasi EXIF (hasil upright), dan mengecilkan jika melebihi [budgetPx].
     * Hasil enhanced disimpan tanpa EXIF karena pikselnya sudah upright.
     */
    fun decodeForBudget(file: File, budgetPx: Long): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Gambar tidak bisa dibaca" }

        var sample = 1
        while ((bounds.outWidth / (sample * 2)).toLong() * (bounds.outHeight / (sample * 2)) >= budgetPx) sample *= 2

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.path, opts) ?: error("Gagal mendekode gambar")

        val (tw, th) = ImageScalePlan.target(decoded.width, decoded.height, budgetPx)
        val scaled = if (tw != decoded.width || th != decoded.height) {
            Bitmap.createScaledBitmap(decoded, tw, th, true).also { if (it !== decoded) decoded.recycle() }
        } else decoded

        val orientation = runCatching {
            ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> { matrix.setRotate(180f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return scaled
        }
        val rotated = Bitmap.createBitmap(scaled, 0, 0, scaled.width, scaled.height, matrix, true)
        if (rotated !== scaled) scaled.recycle()
        return rotated
    }

    fun saveJpeg(bitmap: Bitmap, file: File, quality: Int = 95) {
        file.outputStream().use { out ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) { "Gagal menyimpan JPEG" }
        }
    }

    /** Rata-rata kecerahan (0..1) dari sampel grid piksel. */
    fun meanLuma(bitmap: Bitmap, samplesPerAxis: Int = 48): Float {
        var sum = 0.0
        var n = 0
        for (iy in 0 until samplesPerAxis) {
            val y = ((iy + 0.5f) / samplesPerAxis * bitmap.height).toInt().coerceIn(0, bitmap.height - 1)
            for (ix in 0 until samplesPerAxis) {
                val x = ((ix + 0.5f) / samplesPerAxis * bitmap.width).toInt().coerceIn(0, bitmap.width - 1)
                val c = bitmap.getPixel(x, y)
                sum += (0.299 * ((c shr 16) and 0xFF) + 0.587 * ((c shr 8) and 0xFF) + 0.114 * (c and 0xFF)) / 255.0
                n++
            }
        }
        return (sum / n).toFloat()
    }
}
