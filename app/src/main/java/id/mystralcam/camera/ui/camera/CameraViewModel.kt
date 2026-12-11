package id.mystralcam.camera.ui.camera

import androidx.camera.core.Camera
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.MeteringPoint
import androidx.camera.core.Preview
import androidx.camera.core.ZoomState
import androidx.concurrent.futures.await
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.mystralcam.camera.ai.EnhancementProgress
import id.mystralcam.camera.ai.ProcessingTracker
import id.mystralcam.camera.camera.CameraCapabilityManager
import id.mystralcam.camera.camera.CameraController
import id.mystralcam.camera.camera.CameraSizing
import id.mystralcam.camera.camera.CaptureManager
import id.mystralcam.camera.camera.toCameraX
import id.mystralcam.camera.data.preferences.SettingsRepository
import id.mystralcam.camera.domain.model.SaveMode
import id.mystralcam.camera.gallery.GalleryRepository
import id.mystralcam.camera.gallery.ImageEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import id.mystralcam.camera.domain.model.AspectOption
import id.mystralcam.camera.domain.model.CaptureQuality
import id.mystralcam.camera.domain.model.ExposureUi
import id.mystralcam.camera.domain.model.FlashSetting
import id.mystralcam.camera.domain.model.FocusPhase
import id.mystralcam.camera.domain.model.FocusUi
import id.mystralcam.camera.domain.model.LensFacing
import id.mystralcam.camera.domain.model.ZoomUi
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlin.math.pow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class CameraViewModel @Inject constructor(
    private val capabilityManager: CameraCapabilityManager,
    private val controller: CameraController,
    private val captureManager: CaptureManager,
    private val gallery: GalleryRepository,
    private val settings: SettingsRepository,
    tracker: ProcessingTracker,
) : ViewModel() {

    /** Jumlah foto yang menunggu/sedang diproses. */
    val queueCount: StateFlow<Int> =
        gallery.observeQueue().map { it.size }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** Progres nyata pemrosesan AI per ID foto. */
    val progress: StateFlow<Map<Long, EnhancementProgress>> = tracker.progress

    /** Foto terakhir (termasuk yang masih diproses), untuk thumbnail di samping shutter. */
    val latestPhoto: StateFlow<ImageEntity?> =
        gallery.observeLatest().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _state = MutableStateFlow(CameraUiState())
    val state: StateFlow<CameraUiState> = _state.asStateFlow()

    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var zoomLive: LiveData<ZoomState>? = null
    private var zoomObserver: Observer<ZoomState>? = null
    private var zoomJob: Job? = null
    private var focusJob: Job? = null
    private var focusCounter = 0L

    init {
        viewModelScope.launch {
            val caps = withContext(Dispatchers.Default) { capabilityManager.detect() }
            _state.update {
                it.copy(
                    capabilities = caps,
                    facing = if (caps.hasBack || !caps.hasFront) LensFacing.BACK else LensFacing.FRONT,
                ).withSizes()
            }
        }
    }

    private fun CameraUiState.withSizes(): CameraUiState {
        val caps = capabilities ?: return this
        val sizes = CameraSizing.choose(caps, facing, ratio)
        return copy(hdSize = sizes.hd, uhdSize = sizes.uhd)
    }

    // ---------- pengaturan ----------

    fun switchCamera() {
        val caps = _state.value.capabilities ?: return
        if (!(caps.hasBack && caps.hasFront)) return
        _state.update {
            it.copy(
                facing = if (it.facing == LensFacing.BACK) LensFacing.FRONT else LensFacing.BACK,
                focus = null,
            ).withSizes()
        }
    }

    fun toggleInfo() = _state.update { it.copy(showInfo = !it.showInfo) }

    fun cycleFlash() {
        val s = _state.value
        if (!s.hasFlashUnit) return
        val next = when (s.flash) {
            FlashSetting.OFF -> FlashSetting.AUTO
            FlashSetting.AUTO -> FlashSetting.ON
            FlashSetting.ON -> FlashSetting.OFF
        }
        imageCapture?.flashMode = next.toCameraX()
        _state.update { it.copy(flash = next) }
    }

    fun toggleRatio() = _state.update {
        it.copy(ratio = if (it.ratio == AspectOption.R4_3) AspectOption.R16_9 else AspectOption.R4_3).withSizes()
    }

    fun toggleQuality() {
        if (!_state.value.uhdAvailable) return
        _state.update {
            it.copy(quality = if (it.effectiveQuality == CaptureQuality.UHD) CaptureQuality.HD else CaptureQuality.UHD)
        }
    }

    fun setRotation(rotation: Int) {
        imageCapture?.targetRotation = rotation
    }

    // ---------- binding ----------

    suspend fun bind(owner: LifecycleOwner, surfaceProvider: Preview.SurfaceProvider) {
        val s = _state.value
        try {
            val provider = controller.provider()
            val bound = controller.bind(provider, owner, surfaceProvider, s.facing, s.ratio, s.activeSize, s.flash)
            camera = bound.camera
            imageCapture = bound.imageCapture
            observeZoom(owner, bound.camera)

            val info = bound.camera.cameraInfo
            val es = info.exposureState
            _state.update {
                it.copy(
                    error = null,
                    hasFlashUnit = info.hasFlashUnit(),
                    exposure = ExposureUi(
                        supported = es.isExposureCompensationSupported,
                        index = es.exposureCompensationIndex,
                        minIndex = es.exposureCompensationRange.lower,
                        maxIndex = es.exposureCompensationRange.upper,
                        step = es.exposureCompensationStep.toFloat(),
                    ),
                    focus = null,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(error = e.message ?: e.javaClass.simpleName) }
        }
    }

    private fun observeZoom(owner: LifecycleOwner, cam: Camera) {
        val oldLive = zoomLive
        val oldObserver = zoomObserver
        if (oldLive != null && oldObserver != null) oldLive.removeObserver(oldObserver)

        val live = cam.cameraInfo.zoomState
        val observer = Observer<ZoomState> { z ->
            _state.update { it.copy(zoom = ZoomUi(z.minZoomRatio, z.maxZoomRatio, z.zoomRatio)) }
        }
        live.observe(owner, observer)
        zoomLive = live
        zoomObserver = observer
    }

    // ---------- zoom ----------

    private fun applyZoom(target: Float) {
        val z = _state.value.zoom
        camera?.cameraControl?.setZoomRatio(target.coerceIn(z.min, z.max))
    }

    fun zoomBy(factor: Float) {
        zoomJob?.cancel()
        applyZoom(_state.value.zoom.current * factor)
    }

    fun zoomToPreset(target: Float) {
        zoomJob?.cancel()
        val z = _state.value.zoom
        val from = z.current
        val to = target.coerceIn(z.min, z.max)
        zoomJob = viewModelScope.launch {
            val steps = 10
            for (i in 1..steps) {
                val t = i / steps.toFloat()
                applyZoom(from * (to / from).pow(t))
                delay(16)
            }
        }
    }

    // ---------- exposure ----------

    fun stepExposure(delta: Int) {
        val e = _state.value.exposure
        if (!e.supported) return
        val idx = (e.index + delta).coerceIn(e.minIndex, e.maxIndex)
        camera?.cameraControl?.setExposureCompensationIndex(idx)
        _state.update { it.copy(exposure = it.exposure.copy(index = idx)) }
    }

    // ---------- fokus ----------

    private fun updateFocus(id: Long, transform: (FocusUi) -> FocusUi?) {
        _state.update { s ->
            val f = s.focus
            if (f != null && f.id == id) s.copy(focus = transform(f)) else s
        }
    }

    fun focusAt(point: MeteringPoint, x: Float, y: Float, lock: Boolean) {
        val cam = camera ?: return
        focusJob?.cancel()
        val id = ++focusCounter
        _state.update { it.copy(focus = FocusUi(id, x, y, FocusPhase.FOCUSING)) }
        focusJob = viewModelScope.launch {
            try {
                val builder = FocusMeteringAction.Builder(
                    point,
                    FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
                )
                if (lock) builder.disableAutoCancel() else builder.setAutoCancelDuration(3, TimeUnit.SECONDS)
                val result = cam.cameraControl.startFocusAndMetering(builder.build()).await()
                val phase = when {
                    !result.isFocusSuccessful -> FocusPhase.FAILED
                    lock -> FocusPhase.LOCKED
                    else -> FocusPhase.SUCCESS
                }
                updateFocus(id) { it.copy(phase = phase) }
                if (phase != FocusPhase.LOCKED) {
                    delay(1200)
                    updateFocus(id) { null }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateFocus(id) { null }
            }
        }
    }

    // ---------- capture ----------

    fun capture() {
        val ic = imageCapture ?: return
        _state.update { it.copy(pendingSaves = it.pendingSaves + 1) }
        viewModelScope.launch {
            val text: String = when (settings.saveMode.first()) {
                SaveMode.IMMEDIATE -> captureManager.captureToMediaStore(ic).fold(
                    onSuccess = { uri ->
                        gallery.registerImmediate(uri).fold(
                            onSuccess = { "Tersimpan di galeri" },
                            onFailure = { err -> "Foto tersimpan, tetapi gagal dicatat: ${err.message}" },
                        )
                    },
                    onFailure = { err -> "Gagal mengambil foto: ${err.message ?: err.javaClass.simpleName}" },
                )
                SaveMode.PROCESS_FIRST -> {
                    val file = captureManager.newPendingFile()
                    captureManager.captureToFile(ic, file).fold(
                        onSuccess = { f ->
                            gallery.registerProcessFirst(f).fold(
                                onSuccess = { "Foto diambil, sedang diproses" },
                                onFailure = { err ->
                                    f.delete()
                                    "Gagal memproses: ${err.message}"
                                },
                            )
                        },
                        onFailure = { err -> "Gagal mengambil foto: ${err.message ?: err.javaClass.simpleName}" },
                    )
                }
            }
            _state.update { it.copy(pendingSaves = (it.pendingSaves - 1).coerceAtLeast(0), message = text) }
            delay(2500)
            _state.update { if (it.message == text) it.copy(message = null) else it }
        }
    }
}
