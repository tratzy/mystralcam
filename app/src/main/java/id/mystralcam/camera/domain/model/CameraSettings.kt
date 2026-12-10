package id.mystralcam.camera.domain.model

enum class FlashSetting { AUTO, ON, OFF }

enum class CaptureQuality { HD, UHD }

enum class AspectOption(val ratio: Float, val label: String) {
    R4_3(4f / 3f, "4:3"),
    R16_9(16f / 9f, "16:9"),
}

data class ZoomUi(val min: Float = 1f, val max: Float = 1f, val current: Float = 1f) {
    val isAdjustable: Boolean get() = max > min + 0.01f
}

data class ExposureUi(
    val supported: Boolean = false,
    val index: Int = 0,
    val minIndex: Int = 0,
    val maxIndex: Int = 0,
    val step: Float = 0f,
) {
    val evValue: Float get() = index * step
}

enum class FocusPhase { FOCUSING, SUCCESS, FAILED, LOCKED }

data class FocusUi(val id: Long, val x: Float, val y: Float, val phase: FocusPhase)
