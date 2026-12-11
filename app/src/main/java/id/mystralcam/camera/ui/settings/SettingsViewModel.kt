package id.mystralcam.camera.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.mystralcam.camera.core.performance.DevicePerformanceManager
import id.mystralcam.camera.core.performance.PerformanceProfile
import id.mystralcam.camera.data.preferences.SettingsRepository
import id.mystralcam.camera.domain.model.ProcessingMode
import id.mystralcam.camera.domain.model.ProcessingSettings
import id.mystralcam.camera.domain.model.SaveMode
import id.mystralcam.camera.gallery.GalleryRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val gallery: GalleryRepository,
    performance: DevicePerformanceManager,
) : ViewModel() {
    val saveMode: StateFlow<SaveMode> =
        settings.saveMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SaveMode.IMMEDIATE)

    val processing: StateFlow<ProcessingSettings> =
        settings.processing.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProcessingSettings())

    val aiAvailable: Boolean = gallery.pipelineAvailable
    val profile: PerformanceProfile = performance.profile()

    fun setSaveMode(mode: SaveMode) {
        viewModelScope.launch { settings.setSaveMode(mode) }
    }

    fun setProcessingMode(mode: ProcessingMode) {
        viewModelScope.launch { settings.setProcessingMode(mode) }
    }

    fun setProcessAfterCapture(value: Boolean) {
        viewModelScope.launch { settings.setProcessAfterCapture(value) }
    }

    /** Constraint charging berubah: jadwalkan ulang pekerjaan yang masih menunggu. */
    fun setProcessWhenCharging(value: Boolean) {
        viewModelScope.launch {
            settings.setProcessWhenCharging(value)
            gallery.rescheduleQueued(replace = true)
        }
    }

    fun setPaused(value: Boolean) {
        viewModelScope.launch {
            if (value) gallery.pauseProcessing() else gallery.resumeProcessing()
        }
    }
}
