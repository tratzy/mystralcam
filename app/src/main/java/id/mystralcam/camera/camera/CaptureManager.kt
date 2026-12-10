package id.mystralcam.camera.camera

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Mengambil foto.
 * - [captureToMediaStore]: Immediate Save, langsung ke galeri sistem (Pictures/MystralCam).
 * - [captureToFile]: Process First, ke penyimpanan internal aplikasi (tidak terlihat di galeri sistem).
 */
@Singleton
class CaptureManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private fun stamp(): String = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())

    fun newPendingFile(): File {
        val dir = File(context.filesDir, "pending").apply { mkdirs() }
        return File(dir, "MystralCam_${stamp()}.jpg")
    }

    suspend fun captureToMediaStore(imageCapture: ImageCapture): Result<Uri> = suspendCancellableCoroutine { cont ->
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "MystralCam_${stamp()}.jpg")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/MystralCam")
            }
        }
        val options = ImageCapture.OutputFileOptions.Builder(
            context.contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values,
        ).build()

        imageCapture.takePicture(
            options,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val uri = outputFileResults.savedUri
                    cont.resume(
                        if (uri != null) Result.success(uri)
                        else Result.failure(IllegalStateException("URI hasil simpan kosong")),
                    )
                }

                override fun onError(exception: ImageCaptureException) {
                    cont.resume(Result.failure(exception))
                }
            },
        )
    }

    suspend fun captureToFile(imageCapture: ImageCapture, file: File): Result<File> =
        suspendCancellableCoroutine { cont ->
            val options = ImageCapture.OutputFileOptions.Builder(file).build()
            imageCapture.takePicture(
                options,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        cont.resume(Result.success(file))
                    }

                    override fun onError(exception: ImageCaptureException) {
                        file.delete()
                        cont.resume(Result.failure(exception))
                    }
                },
            )
        }
}
