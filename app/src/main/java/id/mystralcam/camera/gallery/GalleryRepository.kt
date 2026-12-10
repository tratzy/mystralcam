package id.mystralcam.camera.gallery

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import id.mystralcam.camera.ai.EnhancementPipeline
import id.mystralcam.camera.ai.EnhancementProgress
import id.mystralcam.camera.ai.EnhancementStage
import id.mystralcam.camera.ai.ProcessingTracker
import id.mystralcam.camera.core.di.ApplicationScope
import id.mystralcam.camera.domain.model.PhotoStatus
import id.mystralcam.camera.processing.ImageValidator
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pusat data foto: Room + MediaStore + pipeline AI.
 * Aturan: original tidak pernah dihapus otomatis; file sementara hanya dihapus setelah hasil final tervalidasi.
 */
@Singleton
class GalleryRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: ImageDao,
    private val mediaStore: MediaStoreManager,
    private val validator: ImageValidator,
    private val pipeline: EnhancementPipeline,
    private val tracker: ProcessingTracker,
    @ApplicationScope private val scope: CoroutineScope,
) {
    val pipelineAvailable: Boolean get() = pipeline.isAvailable

    init {
        scope.launch {
            dao.markStuckProcessing()
            dao.markStuckEnhancing()
        }
    }

    fun observeGallery(): Flow<List<ImageEntity>> = dao.observeGallery()
    fun observeLatest(): Flow<ImageEntity?> = dao.observeLatest()
    fun observe(id: Long): Flow<ImageEntity?> = dao.observe(id)

    // ------------------------------------------------------------ pendaftaran foto baru

    /** Immediate Save: file sudah ada di MediaStore, catat di database. */
    suspend fun registerImmediate(uri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val info = validator.inspectUri(uri) ?: error("Foto hasil simpan tidak valid")
            val now = System.currentTimeMillis()
            val id = dao.insert(
                ImageEntity(
                    displayName = "MystralCam_$now",
                    originalUri = uri.toString(),
                    status = PhotoStatus.SAVED_ORIGINAL.name,
                    createdAt = now,
                    width = info.width,
                    height = info.height,
                    originalSize = info.sizeBytes,
                ),
            )
            // Jika engine tersedia, versi AI ditambahkan di latar belakang. Original tetap ada.
            if (pipeline.isAvailable) scope.launch { enhance(id) }
            id
        }
    }

    /** Process First: file masih di penyimpanan internal. Belum masuk galeri sampai lolos validasi. */
    suspend fun registerProcessFirst(file: File): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val info = validator.inspectFile(file) ?: error("Foto sementara tidak valid")
            val now = System.currentTimeMillis()
            val id = dao.insert(
                ImageEntity(
                    displayName = "MystralCam_$now",
                    tempPath = file.absolutePath,
                    status = PhotoStatus.PROCESSING.name,
                    createdAt = now,
                    width = info.width,
                    height = info.height,
                    originalSize = info.sizeBytes,
                ),
            )
            scope.launch { enhance(id) }
            id
        }
    }

    // ------------------------------------------------------------ enhancement

    /** Menjalankan pipeline untuk satu foto. Mengembalikan pesan hasil, atau error yang bisa ditampilkan. */
    suspend fun enhance(id: Long): Result<String> = withContext(Dispatchers.IO) {
        val entity = dao.get(id) ?: return@withContext Result.failure(IllegalStateException("Foto tidak ditemukan"))
        val processFirst = entity.tempPath != null && entity.originalUri == null

        if (!pipeline.isAvailable) {
            val msg = "Belum ada engine AI terpasang"
            if (processFirst) dao.update(entity.copy(status = PhotoStatus.PROCESS_FAILED.name, errorMessage = msg))
            return@withContext Result.failure(IllegalStateException(msg))
        }

        dao.update(
            entity.copy(
                status = (if (processFirst) PhotoStatus.PROCESSING else PhotoStatus.ENHANCING).name,
                errorMessage = null,
            ),
        )

        var cacheInput: File? = null
        val output = File(context.cacheDir, "enh_${id}_${System.currentTimeMillis()}.jpg")
        try {
            val input: File = when {
                entity.tempPath != null -> File(entity.tempPath)
                entity.originalUri != null -> copyUriToCache(Uri.parse(entity.originalUri), id).also { cacheInput = it }
                else -> error("Foto tidak punya sumber")
            }
            val result = pipeline.enhance(input, output) { p -> tracker.update(id, p) }.getOrThrow()
            val info = validator.inspectFile(output) ?: error("Hasil AI tidak valid, tidak disimpan")
            tracker.update(id, EnhancementProgress(EnhancementStage.SAVING))
            val uri = mediaStore.saveFile(output, "${entity.displayName}_HD.jpg").getOrThrow()
            if (validator.inspectUri(uri) == null) {
                mediaStore.delete(uri)
                error("Hasil tersimpan tetapi tidak valid")
            }
            val fresh = dao.get(id) ?: return@withContext Result.failure(IllegalStateException("Foto dihapus"))
            dao.update(
                fresh.copy(
                    enhancedUri = uri.toString(),
                    enhancedSize = info.sizeBytes,
                    engine = result.engineName,
                    status = PhotoStatus.ENHANCED.name,
                    errorMessage = null,
                ),
            )
            Result.success("Selesai (${result.engineName})")
        } catch (e: Exception) {
            val fresh = dao.get(id)
            if (fresh != null) {
                dao.update(
                    fresh.copy(
                        status = (if (processFirst) PhotoStatus.PROCESS_FAILED else PhotoStatus.ENHANCE_FAILED).name,
                        errorMessage = e.message ?: e.javaClass.simpleName,
                    ),
                )
            }
            Result.failure(e)
        } finally {
            tracker.clear(id)
            output.delete()
            cacheInput?.delete()
        }
    }

    /** Process First yang gagal: pengguna memilih menyimpan original ke galeri. Temp dihapus setelah tervalidasi. */
    suspend fun saveOriginalToGallery(id: Long): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val entity = dao.get(id) ?: error("Foto tidak ditemukan")
            val temp = entity.tempPath?.let { File(it) } ?: error("Tidak ada file sementara")
            validator.inspectFile(temp) ?: error("File sementara tidak valid")
            val uri = mediaStore.saveFile(temp, "${entity.displayName}.jpg").getOrThrow()
            if (validator.inspectUri(uri) == null) {
                mediaStore.delete(uri)
                error("Hasil simpan tidak valid, file sementara dipertahankan")
            }
            dao.update(
                entity.copy(
                    originalUri = uri.toString(),
                    tempPath = null,
                    status = PhotoStatus.SAVED_ORIGINAL.name,
                    errorMessage = null,
                ),
            )
            temp.delete()
        }
    }

    // ------------------------------------------------------------ aksi galeri

    suspend fun toggleFavorite(id: Long) {
        dao.get(id)?.let { dao.update(it.copy(isFavorite = !it.isFavorite)) }
    }

    /** Menghapus foto beserta file terkait. Hanya dipanggil atas permintaan pengguna. */
    suspend fun delete(id: Long): Boolean = withContext(Dispatchers.IO) {
        val e = dao.get(id) ?: return@withContext true
        var ok = true
        e.enhancedUri?.let { ok = mediaStore.delete(Uri.parse(it)) && ok }
        e.originalUri?.let { ok = mediaStore.delete(Uri.parse(it)) && ok }
        e.tempPath?.let { File(it).delete() }
        if (ok) dao.delete(id)
        ok
    }

    private fun copyUriToCache(uri: Uri, id: Long): File {
        val file = File(context.cacheDir, "src_${id}_${System.currentTimeMillis()}.jpg")
        val input = context.contentResolver.openInputStream(uri) ?: error("Tidak bisa membuka original")
        input.use { i -> file.outputStream().use { o -> i.copyTo(o) } }
        return file
    }
}
