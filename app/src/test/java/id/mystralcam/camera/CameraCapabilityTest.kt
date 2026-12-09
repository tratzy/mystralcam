package id.mystralcam.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class CameraCapabilityTest {
    @Test
    fun storesReportedCameraPropertiesWithoutInventingLenses() {
        val capability = CameraCapability(cameraId = "2", facing = "Belakang", focalLengthsMm = listOf(4.25f))

        assertEquals("2", capability.cameraId)
        assertEquals("Belakang", capability.facing)
        assertEquals(listOf(4.25f), capability.focalLengthsMm)
    }

    @Test
    fun allowsUnknownFocalLengthsWhenDeviceDoesNotReportThem() {
        val capability = CameraCapability(cameraId = "0", facing = "Depan", focalLengthsMm = emptyList())

        assertEquals(emptyList<Float>(), capability.focalLengthsMm)
    }
}
