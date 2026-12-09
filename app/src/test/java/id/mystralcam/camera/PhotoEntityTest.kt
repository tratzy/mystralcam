package id.mystralcam.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhotoEntityTest {
    @Test
    fun originalIsPrimaryAssetAndEnhancedRemainsUnsetUntilProduced() {
        val photo = PhotoEntity(
            originalUri = "content://media/external/images/media/42",
            displayName = "MystralCam_test.jpg",
            dateTakenMillis = 1_800_000_000_000,
            width = 1920,
            height = 1080,
            sizeBytes = 512_000
        )

        assertEquals("content://media/external/images/media/42", photo.originalUri)
        assertNull(photo.enhancedUri)
        assertNull(photo.aiEngine)
    }
}
