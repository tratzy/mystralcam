package id.mystralcam.camera.ui.camera

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.OrientationEventListener
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.mystralcam.camera.R
import androidx.compose.material.icons.filled.Settings
import id.mystralcam.camera.domain.model.PhotoStatus
import id.mystralcam.camera.gallery.photoStatus
import id.mystralcam.camera.ui.components.PhotoThumbnail
import id.mystralcam.camera.domain.model.CameraCapabilities
import id.mystralcam.camera.domain.model.CaptureQuality
import id.mystralcam.camera.domain.model.FlashSetting
import id.mystralcam.camera.domain.model.LensFacing
import id.mystralcam.camera.domain.model.LensInfo
import id.mystralcam.camera.domain.model.LensType
import id.mystralcam.camera.ui.components.GlassChip
import id.mystralcam.camera.ui.components.GlassIconButton
import id.mystralcam.camera.ui.components.glass
import java.util.Locale

private fun requiredPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
        arrayOf(Manifest.permission.CAMERA, Manifest.permission.WRITE_EXTERNAL_STORAGE)
    } else {
        arrayOf(Manifest.permission.CAMERA)
    }

private fun hasAllPermissions(context: Context) = requiredPermissions().all {
    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
}

@Composable
fun CameraScreen(
    onOpenGallery: () -> Unit,
    onOpenViewer: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: CameraViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(hasAllPermissions(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasAllPermissions(context)
    }

    // Cek ulang saat kembali dari pengaturan sistem.
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = hasAllPermissions(context)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    if (granted) {
        CameraContent(viewModel, onOpenGallery, onOpenViewer, onOpenSettings)
    } else {
        PermissionScreen(
            onRequest = { launcher.launch(requiredPermissions()) },
            onOpenSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                )
            },
        )
    }
}

@Composable
private fun PermissionScreen(onRequest: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.permission_title), style = MaterialTheme.typography.titleLarge, color = Color.White)
        Text(
            stringResource(R.string.permission_body),
            modifier = Modifier.padding(vertical = 16.dp),
            textAlign = TextAlign.Center,
            color = Color.White.copy(alpha = 0.8f),
        )
        Button(onClick = onRequest, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.permission_allow))
        }
        OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(stringResource(R.string.permission_settings))
        }
    }
}

@Composable
private fun CameraContent(
    viewModel: CameraViewModel,
    onOpenGallery: () -> Unit,
    onOpenViewer: (Long) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val latest by viewModel.latestPhoto.collectAsStateWithLifecycle()
    val progressMap by viewModel.progress.collectAsStateWithLifecycle()
    val queueCount by viewModel.queueCount.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FIT_CENTER }
    }
    val caps = state.capabilities

    LaunchedEffect(caps, state.facing, state.ratio, state.activeSize) {
        if (caps != null && caps.hasAnyCamera) {
            viewModel.bind(owner, previewView.surfaceProvider)
        }
    }

    // Rotasi hasil foto mengikuti orientasi fisik perangkat (layar dikunci portrait).
    DisposableEffect(context) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val rotation = when (orientation) {
                    in 45..134 -> Surface.ROTATION_270
                    in 135..224 -> Surface.ROTATION_180
                    in 225..314 -> Surface.ROTATION_90
                    else -> Surface.ROTATION_0
                }
                viewModel.setRotation(rotation)
            }
        }
        listener.enable()
        onDispose { listener.disable() }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        // Lapisan sentuh: ketuk = fokus + ukur exposure, tekan lama = kunci AE/AF.
        Box(
            Modifier.fillMaxSize().pointerInput(previewView) {
                detectTapGestures(
                    onTap = { o ->
                        viewModel.focusAt(previewView.meteringPointFactory.createPoint(o.x, o.y), o.x, o.y, false)
                    },
                    onLongPress = { o ->
                        viewModel.focusAt(previewView.meteringPointFactory.createPoint(o.x, o.y), o.x, o.y, true)
                    },
                )
            },
        )

        state.focus?.let { FocusIndicator(it) }

        // ---------- atas ----------
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassIconButton(
                    icon = Icons.Default.Settings,
                    contentDescription = "Pengaturan",
                    onClick = onOpenSettings,
                )
                GlassIconButton(
                    icon = Icons.Default.Info,
                    contentDescription = stringResource(R.string.camera_info),
                    onClick = viewModel::toggleInfo,
                    enabled = caps != null,
                )
                if (state.hasFlashUnit) {
                    GlassIconButton(
                        icon = when (state.flash) {
                            FlashSetting.AUTO -> Icons.Default.FlashAuto
                            FlashSetting.ON -> Icons.Default.FlashOn
                            FlashSetting.OFF -> Icons.Default.FlashOff
                        },
                        contentDescription = "Flash: ${state.flash.name}",
                        onClick = viewModel::cycleFlash,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassChip(text = state.ratio.label, onClick = viewModel::toggleRatio)
                val sizeText = state.activeSize?.let { " ${it.width}×${it.height}" }.orEmpty()
                GlassChip(
                    text = state.effectiveQuality.name + sizeText,
                    onClick = viewModel::toggleQuality,
                    enabled = state.uhdAvailable,
                )
            }
            if (state.exposure.supported) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassChip(
                        text = "−",
                        onClick = { viewModel.stepExposure(-1) },
                        enabled = state.exposure.index > state.exposure.minIndex,
                    )
                    Text(
                        "EV " + String.format(Locale.US, "%+.1f", state.exposure.evValue),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    GlassChip(
                        text = "+",
                        onClick = { viewModel.stepExposure(1) },
                        enabled = state.exposure.index < state.exposure.maxIndex,
                    )
                }
            }
        }

        // ---------- pesan ----------
        val message = when {
            caps != null && !caps.hasAnyCamera -> stringResource(R.string.no_camera)
            state.error != null -> stringResource(R.string.bind_error, state.error.orEmpty())
            else -> null
        }
        if (message != null) {
            Text(
                message,
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
                color = Color.White,
                textAlign = TextAlign.Center,
            )
        }

        // ---------- bawah ----------
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val statusLine = state.message ?: latest?.let { photo ->
                when (photo.photoStatus) {
                    PhotoStatus.PROCESSING, PhotoStatus.ENHANCING ->
                        "Sedang memproses HD..." + (progressMap[photo.id]?.let { p -> " · " + p.detail + (p.engine?.let { e -> " ($e)" } ?: "") } ?: "")
                    PhotoStatus.QUEUED -> "Menunggu pemrosesan" + (if (queueCount > 1) " · antrean $queueCount" else "")
                    PhotoStatus.PROCESS_FAILED -> "Pemrosesan gagal. Ketuk thumbnail."
                    else -> null
                }
            }
            statusLine?.let { Text(it, color = Color.White, style = MaterialTheme.typography.labelLarge) }

            ZoomDial(
                zoom = state.zoom,
                note = zoomNote(state.facing, caps, state.zoom.min),
                onPreset = viewModel::zoomToPreset,
                onDragFactor = viewModel::zoomBy,
            )

            ModeSelector()

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PhotoThumbnail(
                    photo = latest,
                    onClick = { latest?.let { onOpenViewer(it.id) } ?: onOpenGallery() },
                )
                ShutterButton(onClick = viewModel::capture)
                GlassIconButton(
                    icon = Icons.Default.Cameraswitch,
                    contentDescription = stringResource(R.string.switch_camera),
                    onClick = viewModel::switchCamera,
                    enabled = caps != null && caps.hasBack && caps.hasFront,
                )
            }
        }
    }

    if (state.showInfo && caps != null) {
        LensInfoSheet(caps, onDismiss = viewModel::toggleInfo)
    }
}

private fun zoomNote(facing: LensFacing, caps: CameraCapabilities?, minZoom: Float): String {
    val parts = mutableListOf<String>()
    if (facing == LensFacing.FRONT) {
        parts += "Zoom kamera depan bersifat digital."
    } else if (caps != null && caps.hasBackTelephoto) {
        parts += "Lensa tele terdeteksi; perpindahan lensa diatur perangkat."
    } else {
        parts += "Di atas 1x memakai zoom digital (tidak ada lensa tele terdeteksi)."
    }
    if (facing == LensFacing.BACK && minZoom < 0.99f) {
        parts += "0.5x memakai ultra-wide lewat kamera logis."
    }
    return parts.joinToString(" ")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LensInfoSheet(caps: CameraCapabilities, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            stringResource(R.string.lens_sheet_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        LazyColumn(contentPadding = PaddingValues(24.dp)) {
            items(caps.lenses, key = { it.cameraId }) { lens ->
                Text(describe(lens), modifier = Modifier.padding(bottom = 12.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun f1(v: Float) = String.format(Locale.US, "%.1f", v)

private fun describe(l: LensInfo): String {
    val facing = when (l.facing) {
        LensFacing.BACK -> "Belakang"
        LensFacing.FRONT -> "Depan"
        LensFacing.EXTERNAL -> "Eksternal"
    }
    val type = when (l.type) {
        LensType.ULTRA_WIDE -> "ultra-wide"
        LensType.MAIN -> "utama"
        LensType.TELEPHOTO -> "telephoto"
        LensType.FRONT -> "selfie"
        LensType.UNKNOWN -> "tidak diketahui"
    }
    val parts = buildList {
        add("ID ${l.cameraId} · $facing · $type (perkiraan)")
        l.equivalentFocalMm?.let { add("fokus ≈ ${f1(it)} mm ekuivalen 35 mm") }
        add("zoom ${f1(l.zoomRatioMin)}x–${f1(l.zoomRatioMax)}x")
        l.maxJpegResolution?.let { add("JPEG maks ${it.width}×${it.height}") }
        add(if (l.hasFlash) "flash tersedia" else "tanpa flash")
        if (l.isLogicalMultiCamera) add("kamera logis: ${l.physicalCameraIds.joinToString()}")
        l.logicalParentId?.let { add("kamera fisik dari ID $it") }
    }
    return parts.joinToString("\n")
}
