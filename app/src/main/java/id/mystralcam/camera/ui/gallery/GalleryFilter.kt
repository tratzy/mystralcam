package id.mystralcam.camera.ui.gallery

import id.mystralcam.camera.gallery.ImageEntity

enum class GalleryFilter(val label: String) {
    ALL("Semua"),
    ENHANCED("AI Enhanced"),
    ORIGINAL("Original"),
    FAVORITES("Favorit"),
}

fun GalleryFilter.matches(e: ImageEntity): Boolean = when (this) {
    GalleryFilter.ALL -> true
    GalleryFilter.ENHANCED -> e.enhancedUri != null
    GalleryFilter.ORIGINAL -> e.enhancedUri == null
    GalleryFilter.FAVORITES -> e.isFavorite
}
