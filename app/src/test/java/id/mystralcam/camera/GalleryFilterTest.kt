package id.mystralcam.camera

import id.mystralcam.camera.gallery.ImageEntity
import id.mystralcam.camera.ui.gallery.GalleryFilter
import id.mystralcam.camera.ui.gallery.matches
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryFilterTest {
    private fun photo(enhanced: Boolean, fav: Boolean) = ImageEntity(
        id = 1, displayName = "x", originalUri = "content://o",
        enhancedUri = if (enhanced) "content://e" else null,
        createdAt = 0L, isFavorite = fav,
    )

    @Test fun all_matchesEverything() {
        assertTrue(GalleryFilter.ALL.matches(photo(false, false)))
    }

    @Test fun enhanced_requiresEnhancedUri() {
        assertTrue(GalleryFilter.ENHANCED.matches(photo(true, false)))
        assertFalse(GalleryFilter.ENHANCED.matches(photo(false, false)))
    }

    @Test fun original_excludesEnhanced() {
        assertTrue(GalleryFilter.ORIGINAL.matches(photo(false, false)))
        assertFalse(GalleryFilter.ORIGINAL.matches(photo(true, false)))
    }

    @Test fun favorites_requiresFlag() {
        assertTrue(GalleryFilter.FAVORITES.matches(photo(false, true)))
        assertFalse(GalleryFilter.FAVORITES.matches(photo(false, false)))
    }
}
