package id.mystralcam.camera.domain.model

enum class SaveMode { IMMEDIATE, PROCESS_FIRST }

/** BACKGROUND: worker biasa. FOREGROUND: worker dengan notifikasi progres yang terlihat. */
enum class ProcessingMode { BACKGROUND, FOREGROUND }

data class ProcessingSettings(
    val mode: ProcessingMode = ProcessingMode.FOREGROUND,
    val processAfterCapture: Boolean = true,
    val processWhenCharging: Boolean = false,
    val paused: Boolean = false,
)

enum class PhotoStatus(val label: String) {
    /** Original tersimpan di galeri sistem, belum ada versi AI. */
    SAVED_ORIGINAL("Original"),
    /** Menunggu giliran di antrean pemrosesan (WorkManager). */
    QUEUED("Menunggu pemrosesan"),
    /** Immediate Save: original sudah tersimpan, versi AI sedang dibuat. */
    ENHANCING("Sedang memproses HD..."),
    ENHANCED("AI Enhanced"),
    ENHANCE_FAILED("Peningkatan gagal"),
    /** Process First: foto masih di penyimpanan internal, belum masuk galeri. */
    PROCESSING("Sedang memproses HD..."),
    PROCESS_FAILED("Pemrosesan gagal");

    val isBusy: Boolean get() = this == ENHANCING || this == PROCESSING
    val isFailed: Boolean get() = this == ENHANCE_FAILED || this == PROCESS_FAILED
}
