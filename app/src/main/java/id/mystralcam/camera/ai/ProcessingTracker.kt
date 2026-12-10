package id.mystralcam.camera.ai

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** Progres pemrosesan per ID foto, hanya di memori (tidak dipersistenkan). */
@Singleton
class ProcessingTracker @Inject constructor() {
    private val _progress = MutableStateFlow<Map<Long, EnhancementProgress>>(emptyMap())
    val progress: StateFlow<Map<Long, EnhancementProgress>> = _progress

    fun update(id: Long, p: EnhancementProgress) = _progress.update { it + (id to p) }
    fun clear(id: Long) = _progress.update { it - id }
}
