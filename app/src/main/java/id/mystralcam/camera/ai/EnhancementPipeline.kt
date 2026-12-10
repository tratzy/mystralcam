package id.mystralcam.camera.ai

import java.io.File
import javax.inject.Inject

data class EnhancementResult(val engineName: String)

enum class EnhancementStage { ANALYZING, PROCESSING, SAVING }

/** Progres nyata. [done]/[total] hanya diisi jika benar-benar diketahui (jumlah bagian/tile yang selesai). */
data class EnhancementProgress(
    val stage: EnhancementStage,
    val done: Int = 0,
    val total: Int = 0,
    val engine: String? = null,
) {
    val detail: String
        get() = when (stage) {
            EnhancementStage.ANALYZING -> "Menganalisis foto"
            EnhancementStage.PROCESSING -> if (total > 0) "Meningkatkan detail, bagian $done/$total" else "Memproses HD"
            EnhancementStage.SAVING -> "Menyimpan hasil"
        }
}

/**
 * Antarmuka pemrosesan AI. [isAvailable] false jika tidak ada model yang benar-benar terpasang.
 */
interface EnhancementPipeline {
    val isAvailable: Boolean
    suspend fun enhance(
        input: File,
        output: File,
        onProgress: (EnhancementProgress) -> Unit,
    ): Result<EnhancementResult>
}

/** Dipakai bila tidak ada engine sama sekali. Tidak pernah menghasilkan gambar. */
class NoEngineEnhancementPipeline @Inject constructor() : EnhancementPipeline {
    override val isAvailable: Boolean = false
    override suspend fun enhance(
        input: File,
        output: File,
        onProgress: (EnhancementProgress) -> Unit,
    ): Result<EnhancementResult> = Result.failure(IllegalStateException("Belum ada engine AI terpasang"))
}
