package id.mystralcam.camera.ai

import ai.onnxruntime.OrtSession
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import id.mystralcam.camera.ai.runtime.ONNXRuntimeManager
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Ketersediaan, pemuatan, dan pelepasan model. Paling banyak SATU model dimuat pada satu waktu.
 * Model disalin dari assets ke penyimpanan internal sekali saja (ONNX Runtime membaca dari path file).
 */
@Singleton
class ModelManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val runtime: ONNXRuntimeManager,
) {
    private val lock = Mutex()
    private var loadedId: String? = null
    private var loadedThreads: Int = 0
    private var session: OrtSession? = null

    val environment get() = runtime.environment

    private fun localFile(d: ModelDescriptor): File =
        File(File(context.filesDir, "models").apply { mkdirs() }, "v${d.version}_${d.fileName}")

    private fun assetExists(d: ModelDescriptor): Boolean =
        runCatching { context.assets.list(d.assetDir)?.contains(d.fileName) == true }.getOrDefault(false)

    fun isAvailable(d: ModelDescriptor): Boolean {
        val local = localFile(d)
        return (local.exists() && local.length() == d.expectedSizeBytes) || assetExists(d)
    }

    private fun ensureLocal(d: ModelDescriptor): File {
        val target = localFile(d)
        if (target.exists() && target.length() == d.expectedSizeBytes) return target
        val part = File(target.parentFile, target.name + ".part")
        context.assets.open("${d.assetDir}/${d.fileName}").use { input ->
            part.outputStream().use { out -> input.copyTo(out) }
        }
        check(part.length() == d.expectedSizeBytes) { "Ukuran model tidak sesuai (file rusak?)" }
        target.delete()
        check(part.renameTo(target)) { "Gagal memindahkan model ke penyimpanan internal" }
        return target
    }

    suspend fun acquire(d: ModelDescriptor, threads: Int): OrtSession = lock.withLock {
        withContext(Dispatchers.IO) {
            val current = session
            if (current != null && loadedId == d.id && loadedThreads == threads) {
                current
            } else {
                closeLocked()
                val created = runtime.createSession(ensureLocal(d), threads)
                session = created
                loadedId = d.id
                loadedThreads = threads
                created
            }
        }
    }

    suspend fun unload() = lock.withLock { closeLocked() }

    private fun closeLocked() {
        runCatching { session?.close() }
        session = null
        loadedId = null
    }
}
