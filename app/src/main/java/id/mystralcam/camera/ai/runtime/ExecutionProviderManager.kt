package id.mystralcam.camera.ai.runtime

import ai.onnxruntime.OrtSession
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Memilih execution provider. Saat ini hanya CPU.
 * NNAPI sengaja tidak diaktifkan: model ini berbentuk dinamis dan perilaku NNAPI sangat bervariasi antar vendor,
 * sehingga bisa gagal atau lebih lambat. Bisa dicoba nanti sebagai opsi eksperimen.
 */
@Singleton
class ExecutionProviderManager @Inject constructor() {
    val activeProvider: String = "CPU"

    fun configure(options: OrtSession.SessionOptions, threads: Int) {
        options.setIntraOpNumThreads(threads)
        options.setInterOpNumThreads(1)
        options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        // Ukuran input berubah-ubah antar tile; pola memori tetap hanya memboroskan RAM.
        options.setMemoryPatternOptimization(false)
    }
}
