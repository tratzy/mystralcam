package id.mystralcam.camera.ai.runtime

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ONNXRuntimeManager @Inject constructor(
    private val providers: ExecutionProviderManager,
) {
    val environment: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }

    fun createSession(modelFile: File, threads: Int): OrtSession {
        val options = OrtSession.SessionOptions()
        return options.use {
            providers.configure(it, threads)
            environment.createSession(modelFile.absolutePath, it)
        }
    }
}
