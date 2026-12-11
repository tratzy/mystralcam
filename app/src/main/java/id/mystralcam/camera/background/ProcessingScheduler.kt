package id.mystralcam.camera.background

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import id.mystralcam.camera.data.preferences.SettingsRepository
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Menjadwalkan satu pekerjaan unik per foto ("enhance_<id>"). Pekerjaan dipersistenkan oleh WorkManager,
 * sehingga tetap ada setelah aplikasi ditutup atau perangkat restart.
 */
@Singleton
class ProcessingScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    private val workManager: WorkManager get() = WorkManager.getInstance(context)

    /** Tidak melakukan apa pun saat pemrosesan dijeda; baris database tetap QUEUED dan dijadwalkan lagi saat dilanjutkan. */
    suspend fun enqueue(photoId: Long, replace: Boolean = false) {
        val s = settings.processing.first()
        if (s.paused) return
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .setRequiresCharging(s.processWhenCharging)
            .build()
        val request = OneTimeWorkRequestBuilder<AIProcessingWorker>()
            .setInputData(workDataOf(AIProcessingWorker.KEY_ID to photoId))
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .addTag(TAG)
            .build()
        workManager.enqueueUniqueWork(
            uniqueName(photoId),
            if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request,
        )
    }

    fun cancel(photoId: Long) {
        workManager.cancelUniqueWork(uniqueName(photoId))
    }

    fun cancelAll() {
        workManager.cancelAllWorkByTag(TAG)
    }

    private fun uniqueName(photoId: Long) = "enhance_$photoId"

    companion object {
        const val TAG = "ai_enhance"
    }
}
