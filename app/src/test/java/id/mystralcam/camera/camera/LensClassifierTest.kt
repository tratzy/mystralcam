package id.mystralcam.camera.camera

import id.mystralcam.camera.domain.model.LensFacing
import id.mystralcam.camera.domain.model.LensType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LensClassifierTest {
    @Test fun equivalentFocal_typicalSensor() {
        // 5.6 mm pada sensor 7.6 x 5.7 mm ≈ 25.5 mm ekuivalen
        assertEquals(25.5f, LensClassifier.equivalentFocalMm(5.6f, 7.6f, 5.7f)!!, 0.5f)
    }

    @Test fun equivalentFocal_invalidInputReturnsNull() {
        assertNull(LensClassifier.equivalentFocalMm(0f, 7.6f, 5.7f))
        assertNull(LensClassifier.equivalentFocalMm(5.6f, 0f, 0f))
    }

    @Test fun classify_backLenses() {
        assertEquals(LensType.ULTRA_WIDE, LensClassifier.classify(LensFacing.BACK, 14f))
        assertEquals(LensType.MAIN, LensClassifier.classify(LensFacing.BACK, 26f))
        assertEquals(LensType.TELEPHOTO, LensClassifier.classify(LensFacing.BACK, 77f))
    }

    @Test fun classify_frontAndUnknown() {
        assertEquals(LensType.FRONT, LensClassifier.classify(LensFacing.FRONT, 14f))
        assertEquals(LensType.UNKNOWN, LensClassifier.classify(LensFacing.BACK, null))
        assertEquals(LensType.UNKNOWN, LensClassifier.classify(LensFacing.BACK, Float.NaN))
    }
}
