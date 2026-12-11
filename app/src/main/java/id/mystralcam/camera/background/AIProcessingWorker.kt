package id.mystralcam.camera.background

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import id.mystralcam.camera.ai.EnhancementProgress
import id.mystralcam.camera.ai.FailureClassifier
import id.mystralcam.camera.ai.ProcessingTracker
import id.mystralcam.camera.core.performance.DevicePerformanceManager
import id.mystralcam.camera.data.preferences.SettingsRepository
import id.mystralcam.camera.domain.model.ProcessingMode
import id.mystralcam.camera.gallery.GalleryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Worker pemrosesan AI untuk satu foto.
 * - Mengikuti pengaturan: jeda, mode foreground (notifikasi progres), constraint charging.
 * - Sadar thermal/memori: menunda (retry berbackoff) jika perangkat terlalu panas atau memori sempit.
 * - Retry hingga [MAX_ATTEMPTS] kali untuk kegagalan sementara; kegagalan permanen langsung berhenti.
 * - Jika dibatalkan (pause/cancel/sistem menghentikan), status foto dikembalikan ke antrean oleh repository.
 */
@HiltWorker
class AIProcessingWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val repository: GalleryRepository,
    private val performance: DevicePerformanceManager,
    private val settings: SettingsRepository,
    private val tracker: ProcessingTracker,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val photoId = inputData.getLong(KEY_ID, -1L)
        if (photoId < 0) return Result.failure()

        val s = settings.processing.first()
        if (s.paused) return Result.success() // tetap QUEUED; dijadwalkan lagi saat dilanjutkan

        val lastAttempt = runAttemptCount >= MAX_ATTEMPTS - 1
        if (!lastAttempt && (performance.isThermalSevere() || !performance.hasMemoryFor(MIN_FREE_MB))) {
            repository.markDeferred(photoId, "Ditunda: perangkat panas atau memori sempit")
            return Result.retry()
        }

        val foreground = s.mode == ProcessingMode.FOREGROUND
        if (foreground) tryForeground(null)

        return coroutineScope {
            val updater = if (foreground) {
                launch {
                    tracker.progress.collect { map -> map[photoId]?.let { tryForeground(it) } }
                }
            } else null
            try {
                val result = repository.enhance(photoId, finalAttempt = lastAttempt)
                when {
                    result.isSuccess -> Result.success()
                    lastAttempt -> Result.failure()
                    FailureClassifier.isTransient(result.exceptionOrNull()?.message) -> Result.retry()
                    else -> Result.failure()
                }
            } finally {
                updater?.cancel()
            }
        }
    }

    /** Foreground bisa gagal (mis. aplikasi di latar belakang di Android 12+); pekerjaan tetap lanjut sebagai worker biasa. */
    private suspend fun tryForeground(p: EnhancementProgress?) {
        try {
            setForeground(foregroundInfo(p))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // lanjut tanpa foreground
        }
    }

    private fun foregroundInfo(p: EnhancementProgress?): ForegroundInfo {
        val ctx = applicationContext
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Pemrosesan AI", NotificationManager.IMPORTANCE_LOW),
            )
        }
        val cancelIntent = WorkManager.getInstance(ctx).createCancelPendingIntent(this.id)
        val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Sedang memproses HD...")
            .setContentText(p?.detail ?: "Menyiapkan")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(p?.total ?: 0, p?.done ?: 0, p == null || p.total == 0)
            .addAction(android.R.drawable.ic_delete, "Batalkan", cancelIntent)
            .build()
        val notificationId = NOTIFICATION_BASE_ID + (inputData.getLong(KEY_ID, 0L) % 100).toInt()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    companion object {
        const val KEY_ID = "photo_id"
        private const val MAX_ATTEMPTS = 4
        private const val MIN_FREE_MB = 500
        private const val CHANNEL_ID = "ai_processing"
        private const val NOTIFICATION_BASE_ID = 4200
    }
}
