package id.mystralcam.camera.ai

import android.graphics.Bitmap
import id.mystralcam.camera.ai.models.ModelAdapter
import id.mystralcam.camera.ai.models.OutputSanity
import id.mystralcam.camera.ai.models.RealESRGANModel
import id.mystralcam.camera.core.performance.DevicePerformanceManager
import id.mystralcam.camera.core.performance.PerformanceProfile
import id.mystralcam.camera.processing.BitmapIO
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Orkestrasi AI lokal (offline):
 * decode -> klasifikasi -> pilih model (registry + fallback) -> inferensi per tile -> validasi -> simpan JPEG.
 * Hanya SATU foto diproses pada satu waktu (antrean via Mutex) dan hanya satu model dimuat.
 * Hasil yang gagal validasi tidak pernah ditulis sebagai hasil akhir.
 */
@Singleton
class AIEngineManager @Inject constructor(
    private val registry: ModelRegistry,
    private val modelManager: ModelManager,
    private val classifier: HeuristicImageClassifier,
    private val performance: DevicePerformanceManager,
    realEsrgan: RealESRGANModel,
) : EnhancementPipeline {

    private val adapters: Map<String, ModelAdapter> = listOf<ModelAdapter>(realEsrgan).associateBy { it.descriptor.id }
    private val queue = Mutex()

    override val isAvailable: Boolean
        get() = registry.all.any { adapters.containsKey(it.id) && modelManager.isAvailable(it) }

    override suspend fun enhance(
        input: File,
        output: File,
        onProgress: (EnhancementProgress) -> Unit,
    ): Result<EnhancementResult> = queue.withLock { process(input, output, onProgress) }

    private suspend fun process(
        input: File,
        output: File,
        onProgress: (EnhancementProgress) -> Unit,
    ): Result<EnhancementResult> {
        val profile = performance.profile()
        onProgress(EnhancementProgress(EnhancementStage.ANALYZING))

        val bitmap: Bitmap = try {
            withContext(Dispatchers.IO) { BitmapIO.decodeForBudget(input, profile.inputBudgetPx) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            return Result.failure(IllegalStateException("Gagal membaca foto: ${e.message}"))
        }

        try {
            val category = classifier.classify(bitmap)
            val candidates = registry.forCategory(category)
                .filter { adapters.containsKey(it.id) && modelManager.isAvailable(it) }
            if (candidates.isEmpty()) {
                return Result.failure(IllegalStateException("Tidak ada model tersedia untuk kategori $category"))
            }

            val errors = mutableListOf<String>()
            for (model in candidates) {
                if (!performance.hasMemoryFor(model.estimatedRamMb)) {
                    errors += "${model.displayName}: RAM tidak cukup"
                    continue
                }
                val adapter = adapters.getValue(model.id)
                var result: Bitmap? = null
                try {
                    result = withTimeout(profile.timeoutMs) {
                        runWithMemoryRetry(adapter, bitmap, profile) { done, total ->
                            onProgress(EnhancementProgress(EnhancementStage.PROCESSING, done, total, model.displayName))
                        }
                    }
                    val plausible = result.width == bitmap.width * model.scale &&
                        result.height == bitmap.height * model.scale &&
                        OutputSanity.lumaPlausible(BitmapIO.meanLuma(bitmap), BitmapIO.meanLuma(result))
                    if (!plausible) {
                        errors += "${model.displayName}: hasil tidak lolos validasi"
                        continue
                    }
                    onProgress(EnhancementProgress(EnhancementStage.SAVING, engine = model.displayName))
                    withContext(Dispatchers.IO) { BitmapIO.saveJpeg(result, output) }
                    return Result.success(EnhancementResult("${model.displayName} ×${model.scale}"))
                } catch (e: TimeoutCancellationException) {
                    output.delete()
                    errors += "${model.displayName}: melebihi batas waktu"
                } catch (e: CancellationException) {
                    output.delete()
                    throw e
                } catch (e: OutOfMemoryError) {
                    output.delete()
                    errors += "${model.displayName}: memori habis"
                } catch (e: Exception) {
                    output.delete()
                    errors += "${model.displayName}: ${e.message ?: e.javaClass.simpleName}"
                } finally {
                    result?.recycle()
                }
                modelManager.unload() // lepas model sebelum mencoba alternatif
            }
            return Result.failure(IllegalStateException(errors.joinToString("; ")))
        } finally {
            bitmap.recycle()
        }
    }

    /** Jika memori habis, lepas model lalu coba sekali lagi dengan profil terkecil. */
    private suspend fun runWithMemoryRetry(
        adapter: ModelAdapter,
        bitmap: Bitmap,
        profile: PerformanceProfile,
        onProgress: (Int, Int) -> Unit,
    ): Bitmap = try {
        adapter.enhance(bitmap, profile, onProgress)
    } catch (e: OutOfMemoryError) {
        modelManager.unload()
        System.gc()
        adapter.enhance(bitmap, PerformanceProfile.LOW, onProgress)
    }
}
