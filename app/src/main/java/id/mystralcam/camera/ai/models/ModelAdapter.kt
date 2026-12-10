package id.mystralcam.camera.ai.models

import android.graphics.Bitmap
import id.mystralcam.camera.ai.ModelDescriptor
import id.mystralcam.camera.core.performance.PerformanceProfile

/** Adapter satu model. Model baru (GFPGAN, dll.) cukup menambah satu kelas yang mengimplementasikan ini. */
interface ModelAdapter {
    val descriptor: ModelDescriptor

    /** Mengembalikan bitmap baru berukuran input x [ModelDescriptor.scale]. Harus kooperatif terhadap pembatalan. */
    suspend fun enhance(
        input: Bitmap,
        profile: PerformanceProfile,
        onProgress: (done: Int, total: Int) -> Unit,
    ): Bitmap
}
