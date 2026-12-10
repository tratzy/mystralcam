package id.mystralcam.camera.ai

import id.mystralcam.camera.domain.model.PhotoCategory
import javax.inject.Inject
import javax.inject.Singleton

data class ModelDescriptor(
    val id: String,
    val displayName: String,
    val assetDir: String,
    val fileName: String,
    val expectedSizeBytes: Long,
    val version: String,
    val scale: Int,
    val categories: Set<PhotoCategory>,
    val estimatedRamMb: Int,
    /** Angka kecil = prioritas lebih tinggi. */
    val priority: Int,
)

/**
 * Daftar model yang benar-benar ada. Model lain (GFPGAN, CodeFormer, SwinIR, Zero-DCE) belum terdaftar
 * karena file ONNX-nya belum tersedia; menambahkannya cukup dengan satu [ModelDescriptor] + satu adapter.
 */
@Singleton
class ModelRegistry @Inject constructor() {
    companion object {
        val REAL_ESRGAN_X4PLUS = ModelDescriptor(
            id = "realesrgan_x4plus",
            displayName = "Real-ESRGAN x4plus",
            assetDir = "models",
            fileName = "RealESRGAN_x4plus.onnx",
            expectedSizeBytes = 67_051_642L,
            version = "1",
            scale = 4,
            categories = setOf(
                PhotoCategory.LANDSCAPE,
                PhotoCategory.ARCHITECTURE,
                PhotoCategory.OBJECT,
                PhotoCategory.GENERAL,
            ),
            estimatedRamMb = 600,
            priority = 10,
        )
    }

    val all: List<ModelDescriptor> = listOf(REAL_ESRGAN_X4PLUS)

    fun find(id: String): ModelDescriptor? = all.firstOrNull { it.id == id }

    /** Model untuk kategori, urut prioritas. Jika tidak ada yang khusus, pakai model GENERAL (fallback). */
    fun forCategory(category: PhotoCategory): List<ModelDescriptor> {
        val exact = all.filter { category in it.categories }.sortedBy { it.priority }
        if (exact.isNotEmpty()) return exact
        return all.filter { PhotoCategory.GENERAL in it.categories }.sortedBy { it.priority }
    }
}
