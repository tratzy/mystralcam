package id.mystralcam.camera.camera

import id.mystralcam.camera.domain.model.AspectOption
import id.mystralcam.camera.domain.model.CameraCapabilities
import id.mystralcam.camera.domain.model.LensFacing
import id.mystralcam.camera.domain.model.LensInfo
import id.mystralcam.camera.domain.model.LensType
import id.mystralcam.camera.domain.model.Resolution
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CameraSizingTest {
    private fun lens(id: String, facing: LensFacing, sizes: List<Resolution>) = LensInfo(
        cameraId = id, facing = facing, type = LensType.MAIN, focalLengthsMm = emptyList(),
        equivalentFocalMm = null, sensorWidthMm = null, sensorHeightMm = null,
        isLogicalMultiCamera = false, physicalCameraIds = emptySet(), logicalParentId = null,
        hasFlash = false, zoomRatioMin = 1f, zoomRatioMax = 1f,
        jpegResolutions = sizes.sortedByDescending { it.pixels }, aeFpsRanges = emptyList(),
    )

    private val sizes = listOf(
        Resolution(4000, 3000), Resolution(3264, 2448), Resolution(1600, 1200),
        Resolution(1280, 960), Resolution(3840, 2160), Resolution(1920, 1080), Resolution(1280, 720),
    )
    private val caps = CameraCapabilities(listOf(lens("0", LensFacing.BACK, sizes)))

    @Test fun ratio43_picksLargestAsUhd_andNearTwoMegapixelAsHd() {
        val r = CameraSizing.choose(caps, LensFacing.BACK, AspectOption.R4_3)
        assertEquals(Resolution(4000, 3000), r.uhd)
        assertEquals(Resolution(1600, 1200), r.hd)
    }

    @Test fun ratio169_picksFullHdAsHd() {
        val r = CameraSizing.choose(caps, LensFacing.BACK, AspectOption.R16_9)
        assertEquals(Resolution(3840, 2160), r.uhd)
        assertEquals(Resolution(1920, 1080), r.hd)
    }

    @Test fun missingFacing_returnsNull() {
        val r = CameraSizing.choose(caps, LensFacing.FRONT, AspectOption.R4_3)
        assertNull(r.hd)
        assertNull(r.uhd)
    }
}
