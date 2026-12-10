package id.mystralcam.camera.ai

import id.mystralcam.camera.core.performance.PerformanceProfile
import id.mystralcam.camera.domain.model.PhotoCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelRegistryTest {
    private val registry = ModelRegistry()

    @Test fun landscapeUsesRealEsrgan() {
        assertEquals("realesrgan_x4plus", registry.forCategory(PhotoCategory.LANDSCAPE).first().id)
    }

    @Test fun portraitAndNight_fallBackToGeneralModel() {
        assertEquals("realesrgan_x4plus", registry.forCategory(PhotoCategory.PORTRAIT).first().id)
        assertEquals("realesrgan_x4plus", registry.forCategory(PhotoCategory.NIGHT).first().id)
    }

    @Test fun night_ruleOnlyForDarkImages() {
        assertTrue(CategoryRules.isNight(0.05f))
        assertFalse(CategoryRules.isNight(0.45f))
    }

    @Test fun profileSelection() {
        assertEquals(PerformanceProfile.LOW, PerformanceProfile.select(3000, 8, false, false))
        assertEquals(PerformanceProfile.BALANCED, PerformanceProfile.select(5500, 8, false, false))
        assertEquals(PerformanceProfile.HIGH, PerformanceProfile.select(7500, 8, false, false))
        assertEquals(PerformanceProfile.LOW, PerformanceProfile.select(7500, 8, true, false))
        assertEquals(PerformanceProfile.LOW, PerformanceProfile.select(7500, 8, false, true))
        assertEquals(PerformanceProfile.LOW, PerformanceProfile.select(7500, 4, false, false))
    }
}
