package id.mystralcam.camera.ui.viewer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.mystralcam.camera.gallery.GalleryRepository
import id.mystralcam.camera.gallery.ImageEntity
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ViewerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: GalleryRepository,
) : ViewModel() {

    val startId: Long = savedStateHandle.get<Long>("id") ?: -1L
    val aiAvailable: Boolean get() = repository.pipelineAvailable

    /** Daftar untuk pager. Foto yang belum masuk galeri (masih diproses / gagal) ditambahkan di depan. */
    val items: StateFlow<List<ImageEntity>?> =
        combine(repository.observeGallery(), repository.observe(startId)) { gallery, start ->
            if (start != null && gallery.none { it.id == start.id }) listOf(start) + gallery else gallery
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    private fun say(text: String) {
        _message.value = text
        viewModelScope.launch {
            delay(3000)
            if (_message.value == text) _message.value = null
        }
    }

    fun toggleFavorite(id: Long) {
        viewModelScope.launch { repository.toggleFavorite(id) }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            if (!repository.delete(id)) say("Tidak bisa menghapus file. Hapus lewat galeri sistem.")
        }
    }

    /** Masuk antrean pemrosesan (WorkManager); hasilnya muncul sendiri saat selesai. */
    fun retry(id: Long) {
        viewModelScope.launch {
            repository.requestEnhance(id).fold(
                onSuccess = { say(it) },
                onFailure = { say("Gagal: ${it.message ?: it.javaClass.simpleName}") },
            )
        }
    }

    fun cancel(id: Long) {
        viewModelScope.launch {
            repository.cancelProcessing(id)
            say("Pemrosesan dibatalkan")
        }
    }

    fun saveOriginal(id: Long) {
        viewModelScope.launch {
            repository.saveOriginalToGallery(id).fold(
                onSuccess = { say("Original disimpan ke galeri") },
                onFailure = { say("Gagal menyimpan: ${it.message ?: it.javaClass.simpleName}") },
            )
        }
    }
}
