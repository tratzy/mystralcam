package id.mystralcam.camera.core.performance

/**
 * @property inputBudgetPx batas piksel input sebelum di-upscale 4x (output = 16x nilai ini).
 * @property tileSize sisi tile inti dalam piksel input.
 */
enum class PerformanceProfile(
    val inputBudgetPx: Long,
    val tileSize: Int,
    val threads: Int,
    val timeoutMs: Long,
) {
    LOW(250_000L, 96, 2, 30 * 60_000L),
    BALANCED(500_000L, 128, 3, 30 * 60_000L),
    HIGH(1_000_000L, 192, 4, 30 * 60_000L);

    companion object {
        fun select(totalMemMb: Long, cores: Int, lowMemory: Boolean, thermalSevere: Boolean): PerformanceProfile {
            if (lowMemory || thermalSevere || cores <= 4) return LOW
            return when {
                totalMemMb < 3_500 -> LOW
                totalMemMb < 6_500 -> BALANCED
                else -> HIGH
            }
        }
    }
}
