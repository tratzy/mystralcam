package id.mystralcam.camera.ui.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.mystralcam.camera.gallery.GalleryRepository
import id.mystralcam.camera.gallery.ImageEntity
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class GalleryViewModel @Inject constructor(
    repository: GalleryRepository,
) : ViewModel() {
    private val _filter = MutableStateFlow(GalleryFilter.ALL)
    val filter: StateFlow<GalleryFilter> = _filter

    /** null = belum dimuat. */
    val items: StateFlow<List<ImageEntity>?> =
        combine(repository.observeGallery(), _filter) { list, f -> list.filter { f.matches(it) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun setFilter(f: GalleryFilter) {
        _filter.value = f
    }
}
