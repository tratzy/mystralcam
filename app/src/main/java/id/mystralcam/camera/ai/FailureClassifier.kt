package id.mystralcam.camera.ai

/** Membedakan kegagalan sementara (layak dicoba lagi) dari kegagalan permanen. */
object FailureClassifier {
    private val transientHints = listOf("memori", "ram tidak cukup", "batas waktu", "panas", "habis")

    fun isTransient(message: String?): Boolean {
        val m = message?.lowercase() ?: return false
        return transientHints.any { it in m }
    }
}
