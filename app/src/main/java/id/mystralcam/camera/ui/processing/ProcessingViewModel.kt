package id.mystralcam.camera.ui.processing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.mystralcam.camera.ai.EnhancementProgress
import id.mystralcam.camera.ai.ProcessingTracker
import id.mystralcam.camera.data.preferences.SettingsRepository
import id.mystralcam.camera.gallery.GalleryRepository
import id.mystralcam.camera.gallery.ImageEntity
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ProcessingViewModel @Inject constructor(
    private val repository: GalleryRepository,
    settings: SettingsRepository,
    tracker: ProcessingTracker,
) : ViewModel() {

    val items: StateFlow<List<ImageEntity>> =
        repository.observeQueue().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val progress: StateFlow<Map<Long, EnhancementProgress>> = tracker.progress

    val paused: StateFlow<Boolean> =
        settings.processing.map { it.paused }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun togglePause() {
        viewModelScope.launch {
            if (paused.value) repository.resumeProcessing() else repository.pauseProcessing()
        }
    }

    fun cancel(id: Long) {
        viewModelScope.launch { repository.cancelProcessing(id) }
    }
}
