package id.mystralcam.camera

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private enum class PhotoResolution(val label: String, val width: Int, val height: Int) {
    HD("HD", 1920, 1080), UHD("UHD", 3840, 2160)
}

private enum class FlashSetting(val label: String, val mode: Int) {
    OFF("Flash mati", ImageCapture.FLASH_MODE_OFF),
    AUTO("Flash auto", ImageCapture.FLASH_MODE_AUTO),
    ON("Flash nyala", ImageCapture.FLASH_MODE_ON)
}

@Composable
fun CameraScreen(onOpenGallery: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var useFrontCamera by remember { mutableStateOf(false) }
    var resolution by remember { mutableStateOf(PhotoResolution.HD) }
    var flashSetting by remember { mutableStateOf(FlashSetting.OFF) }
    var status by remember { mutableStateOf("Menyiapkan kamera…") }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var zoomRange by remember { mutableStateOf(1f..1f) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var exposureRange by remember { mutableStateOf(0..0) }
    var exposureIndex by remember { mutableIntStateOf(0) }
    var hasFlash by remember { mutableStateOf(false) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var captureInProgress by remember { mutableStateOf(false) }
    val galleryRepository = remember(context) { GalleryRepository(context) }
    val photos by galleryRepository.observePhotos().collectAsStateWithLifecycle(initialValue = emptyList())
    val coroutineScope = rememberCoroutineScope()
    val previewView = remember {
        PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
    }
    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(1_200)
            focusPoint = null
        }
    }
    LaunchedEffect(galleryRepository) { galleryRepository.synchronizeOwnAlbum() }
    val writePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) takePhoto(
            context, imageCapture, captureInProgress,
            onState = { captureInProgress = it },
            onComplete = { uri -> registerCapture(uri, galleryRepository, coroutineScope) { status = it } }
        )
        else status = "Izin penyimpanan diperlukan untuk menyimpan foto pada Android 8–9"
    }

    DisposableEffect(lifecycleOwner, useFrontCamera, resolution, flashSetting) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var boundCamera: Camera? = null
        future.addListener({
            try {
                provider = future.get()
                val cameraProvider = provider ?: return@addListener
                val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                if (!cameraProvider.hasCamera(selector)) {
                    status = if (useFrontCamera) "Kamera depan tidak tersedia" else "Kamera belakang tidak tersedia"
                    return@addListener
                }
                val targetSize = android.util.Size(resolution.width, resolution.height)
                val selectorForResolution = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(targetSize, ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
                    ).build()
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setResolutionSelector(selectorForResolution)
                    .setFlashMode(ImageCapture.FLASH_MODE_OFF)
                    .build()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                cameraProvider.unbindAll()
                boundCamera = cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                camera = boundCamera
                imageCapture = capture
                hasFlash = boundCamera!!.cameraInfo.hasFlashUnit()
                capture.flashMode = if (hasFlash) flashSetting.mode else ImageCapture.FLASH_MODE_OFF
                val zoomState = boundCamera!!.cameraInfo.zoomState.value
                if (zoomState != null) {
                    zoomRange = zoomState.minZoomRatio..zoomState.maxZoomRatio
                    zoomRatio = zoomState.zoomRatio.coerceIn(zoomState.minZoomRatio, zoomState.maxZoomRatio)
                }
                val range = boundCamera!!.cameraInfo.exposureState.exposureCompensationRange
                exposureRange = range.lower..range.upper
                exposureIndex = boundCamera!!.cameraInfo.exposureState.exposureCompensationIndex
                val actual = capture.resolutionInfo?.resolution
                status = if (actual != null) "${actual.width}×${actual.height} · ${if (hasFlash) "flash tersedia" else "tanpa flash"}"
                    else "Memilih resolusi ${resolution.label} · ${if (hasFlash) "flash tersedia" else "tanpa flash"}"
            } catch (error: Exception) {
                status = "Kamera tidak dapat dimulai: ${error.localizedMessage ?: "kesalahan tidak diketahui"}"
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            provider?.unbindAll()
            if (camera === boundCamera) camera = null
            imageCapture = null
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black).pointerInput(camera) {
            detectTapGestures { point ->
                if (point.y < size.height - with(density) { 230.dp.toPx() }) {
                    focusPoint = point
                    val meteringPoint = previewView.meteringPointFactory.createPoint(point.x, point.y)
                    camera?.cameraControl?.startFocusAndMetering(
                        FocusMeteringAction.Builder(meteringPoint, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
                            .setAutoCancelDuration(4, TimeUnit.SECONDS).build()
                    )?.addListener({ status = "Fokus dan exposure diperbarui" }, ContextCompat.getMainExecutor(context))
                }
            }
        }
    ) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        focusPoint?.let { point ->
            val focusDp = with(LocalDensity.current) { 54.dp.toPx() }
            Box(
                Modifier.offset { IntOffset((point.x - focusDp / 2).roundToInt(), (point.y - focusDp / 2).roundToInt()) }
                    .size(54.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(Modifier.fillMaxSize(), shape = CircleShape, color = Color.Transparent, border = BorderStroke(1.5.dp, Color(0xFFFFD66B))) {}
            }
        }
        Row(
            Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            Text("MYSTRALCAM", color = Color.White, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ControlPill(text = resolution.label, onClick = {
                    resolution = if (resolution == PhotoResolution.HD) PhotoResolution.UHD else PhotoResolution.HD
                })
                ControlPill(text = if (!hasFlash) "FLASH —" else flashSetting.label, onClick = {
                    if (hasFlash) flashSetting = FlashSetting.entries[(flashSetting.ordinal + 1) % FlashSetting.entries.size]
                }, enabled = hasFlash)
            }
        }
        Column(Modifier.align(Alignment.CenterEnd).padding(end = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            listOf(0.5f, 1f, 2f, 3f, 5f).filter { it >= zoomRange.start && it <= zoomRange.endInclusive }
                .forEach { factor ->
                    Spacer(Modifier.height(4.dp))
                    Surface(onClick = { setZoom(camera, factor) }, shape = CircleShape,
                        color = if (kotlin.math.abs(zoomRatio - factor) < .08f) Color(0xCCF2C66D) else Color(0x990B1018)) {
                        Text("${factor}×", color = Color.White, modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(4.dp))
                }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0x99080A0D)).padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(status, color = Color.White.copy(alpha = .88f), style = MaterialTheme.typography.labelSmall)
            if (exposureRange.first < exposureRange.last) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("EV", color = Color.White, style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = exposureIndex.toFloat(),
                        onValueChange = { value ->
                            exposureIndex = value.roundToInt()
                            camera?.cameraControl?.setExposureCompensationIndex(exposureIndex)
                        },
                        valueRange = exposureRange.first.toFloat()..exposureRange.last.toFloat(),
                        modifier = Modifier.weight(1f).height(36.dp)
                    )
                    Text("$exposureIndex", color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(30.dp)) {
                Surface(onClick = onOpenGallery, modifier = Modifier.size(52.dp), shape = CircleShape, color = Color(0xAA20242B)) {
                    val latestPhoto = photos.firstOrNull()
                    if (latestPhoto != null) GalleryThumbnail(latestPhoto, Modifier.fillMaxSize(), Size(180, 180))
                    else Box(contentAlignment = Alignment.Center) {
                        Text("Galeri", color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Surface(
                    onClick = {
                        if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                            writePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        } else takePhoto(
                            context, imageCapture, captureInProgress,
                            onState = { captureInProgress = it },
                            onComplete = { uri -> registerCapture(uri, galleryRepository, coroutineScope) { status = it } }
                        )
                    },
                    modifier = Modifier.size(76.dp), shape = CircleShape, color = if (captureInProgress) Color.LightGray else Color.White,
                    border = BorderStroke(4.dp, Color.White.copy(alpha = .45f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (captureInProgress) CircularProgressIndicator(Modifier.size(30.dp), color = Color.DarkGray, strokeWidth = 2.dp)
                    }
                }
                Surface(onClick = { useFrontCamera = !useFrontCamera }, shape = CircleShape, color = Color(0xAA20242B)) {
                    Text("Balik", color = Color.White, modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("FOTO · Ketuk preview untuk fokus · Zoom ${"%.1f".format(zoomRatio)}×", color = Color.White.copy(alpha = .7f), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ControlPill(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Surface(onClick = onClick, enabled = enabled, shape = CircleShape, color = Color(0xAA121820)) {
        Text(text, color = if (enabled) Color.White else Color.LightGray, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp), style = MaterialTheme.typography.labelSmall)
    }
}

private fun setZoom(camera: Camera?, ratio: Float) {
    val state = camera?.cameraInfo?.zoomState?.value ?: return
    camera.cameraControl.setZoomRatio(ratio.coerceIn(state.minZoomRatio, state.maxZoomRatio))
}

private fun takePhoto(
    context: android.content.Context,
    imageCapture: ImageCapture?,
    inProgress: Boolean,
    onState: (Boolean) -> Unit,
    onComplete: (Uri?) -> Unit
) {
    if (inProgress) return
    val capture = imageCapture ?: run {
        Toast.makeText(context, "Kamera belum siap", Toast.LENGTH_SHORT).show()
        return
    }
    val output = try { CaptureManager(context).createOutputOptions() } catch (error: Exception) {
        Toast.makeText(context, "Tidak dapat menyiapkan penyimpanan: ${error.localizedMessage}", Toast.LENGTH_LONG).show()
        onComplete(null)
        return
    }
    onState(true)
    capture.takePicture(output, ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
        override fun onImageSaved(result: ImageCapture.OutputFileResults) {
            result.savedUri?.let { uri -> runCatching { CaptureManager(context).markReady(uri) } }
            onState(false)
            onComplete(result.savedUri)
            Toast.makeText(context, "Foto disimpan di Pictures/MystralCam", Toast.LENGTH_SHORT).show()
        }
        override fun onError(exception: ImageCaptureException) {
            onState(false)
            onComplete(null)
            Toast.makeText(context, "Gagal mengambil foto: ${exception.message}", Toast.LENGTH_LONG).show()
        }
    })
}

private fun registerCapture(
    uri: Uri?,
    repository: GalleryRepository,
    scope: kotlinx.coroutines.CoroutineScope,
    updateStatus: (String) -> Unit
) {
    if (uri == null) {
        updateStatus("Capture gagal atau URI MediaStore tidak tersedia")
        return
    }
    updateStatus("Foto tersimpan di Pictures/MystralCam")
    scope.launch {
        runCatching { repository.recordCapture(uri.toString()) }
            .onFailure { updateStatus("Foto tersimpan; index galeri diperbarui saat galeri dibuka") }
    }
}
