package id.mystralcam.camera.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FailureClassifierTest {
    @Test fun transientFailures() {
        assertTrue(FailureClassifier.isTransient("Real-ESRGAN x4plus: memori habis"))
        assertTrue(FailureClassifier.isTransient("Real-ESRGAN x4plus: RAM tidak cukup"))
        assertTrue(FailureClassifier.isTransient("Real-ESRGAN x4plus: melebihi batas waktu"))
    }

    @Test fun permanentFailures() {
        assertFalse(FailureClassifier.isTransient("Belum ada engine AI terpasang"))
        assertFalse(FailureClassifier.isTransient("Gagal membaca foto: file rusak"))
        assertFalse(FailureClassifier.isTransient(null))
    }
}
