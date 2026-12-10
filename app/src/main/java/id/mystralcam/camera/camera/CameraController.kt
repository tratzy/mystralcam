package id.mystralcam.camera.camera

import android.content.Context
import android.util.Size
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import dagger.hilt.android.qualifiers.ApplicationContext
import id.mystralcam.camera.domain.model.AspectOption
import id.mystralcam.camera.domain.model.FlashSetting
import id.mystralcam.camera.domain.model.LensFacing
import id.mystralcam.camera.domain.model.Resolution
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

data class BoundCamera(val camera: Camera, val imageCapture: ImageCapture)

fun FlashSetting.toCameraX(): Int = when (this) {
    FlashSetting.AUTO -> ImageCapture.FLASH_MODE_AUTO
    FlashSetting.ON -> ImageCapture.FLASH_MODE_ON
    FlashSetting.OFF -> ImageCapture.FLASH_MODE_OFF
}

/** Pembungkus CameraX: Preview + ImageCapture. */
@Singleton
class CameraController @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun provider(): ProcessCameraProvider = suspendCancellableCoroutine { cont ->
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(
            {
                try {
                    cont.resume(future.get())
                } catch (e: Exception) {
                    cont.resumeWithException(e)
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun bind(
        provider: ProcessCameraProvider,
        owner: LifecycleOwner,
        surfaceProvider: Preview.SurfaceProvider,
        facing: LensFacing,
        aspect: AspectOption,
        targetSize: Resolution?,
        flash: FlashSetting,
    ): BoundCamera {
        val selector = CameraSelector.Builder()
            .requireLensFacing(
                if (facing == LensFacing.FRONT) CameraSelector.LENS_FACING_FRONT
                else CameraSelector.LENS_FACING_BACK,
            )
            .build()

        val aspectStrategy = AspectRatioStrategy(
            if (aspect == AspectOption.R4_3) AspectRatio.RATIO_4_3 else AspectRatio.RATIO_16_9,
            AspectRatioStrategy.FALLBACK_RULE_AUTO,
        )

        val previewSelector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(aspectStrategy)
            .build()

        val captureSelectorBuilder = ResolutionSelector.Builder().setAspectRatioStrategy(aspectStrategy)
        if (targetSize != null) {
            captureSelectorBuilder.setResolutionStrategy(
                ResolutionStrategy(
                    Size(targetSize.width, targetSize.height),
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                ),
            )
        }

        val preview = Preview.Builder().setResolutionSelector(previewSelector).build()
        preview.setSurfaceProvider(surfaceProvider)

        val capture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setResolutionSelector(captureSelectorBuilder.build())
            .setFlashMode(flash.toCameraX())
            .build()

        provider.unbindAll()
        val camera = provider.bindToLifecycle(owner, selector, preview, capture)
        return BoundCamera(camera, capture)
    }
}
