package id.mystralcam.camera.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.mystralcam.camera.core.performance.DevicePerformanceManager
import id.mystralcam.camera.core.performance.PerformanceProfile
import id.mystralcam.camera.data.preferences.SettingsRepository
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
    gallery: GalleryRepository,
    performance: DevicePerformanceManager,
) : ViewModel() {
    val profile: PerformanceProfile = performance.profile()
    val saveMode: StateFlow<SaveMode> =
        settings.saveMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SaveMode.IMMEDIATE)

    val aiAvailable: Boolean = gallery.pipelineAvailable

    fun setSaveMode(mode: SaveMode) {
        viewModelScope.launch { settings.setSaveMode(mode) }
    }
}
