package id.mystralcam.camera.ai

import id.mystralcam.camera.ai.models.ImageScalePlan
import id.mystralcam.camera.ai.models.OutputSanity
import id.mystralcam.camera.ai.models.TilePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TilePlannerTest {
    @Test fun tilesCoverImageExactlyOnce() {
        val w = 1155; val h = 866
        val tiles = TilePlanner.plan(w, h, 128, 16)
        assertEquals(w.toLong() * h, tiles.sumOf { (it.x1 - it.x0).toLong() * (it.y1 - it.y0) })
    }

    @Test fun cropsStayInsideImageAndContainCore() {
        val w = 300; val h = 200
        TilePlanner.plan(w, h, 96, 16).forEach {
            assertTrue(it.cx0 >= 0 && it.cy0 >= 0 && it.cx1 <= w && it.cy1 <= h)
            assertTrue(it.cx0 <= it.x0 && it.cy0 <= it.y0 && it.cx1 >= it.x1 && it.cy1 >= it.y1)
            assertTrue(it.x1 - it.x0 <= 96 && it.y1 - it.y0 <= 96)
        }
    }

    @Test fun smallImageIsSingleTile() {
        val tiles = TilePlanner.plan(50, 40, 128, 16)
        assertEquals(1, tiles.size)
        assertEquals(0, tiles[0].cx0)
        assertEquals(50, tiles[0].cx1)
    }

    @Test fun scalePlan_neverUpscales_andRespectsBudget() {
        assertEquals(640 to 480, ImageScalePlan.target(640, 480, 500_000))
        val (w, h) = ImageScalePlan.target(4000, 3000, 500_000)
        assertTrue(w.toLong() * h <= 500_000)
        assertEquals(4f / 3f, w.toFloat() / h, 0.01f)
    }

    @Test fun sanity_acceptsSimilarBrightnessOnly() {
        assertTrue(OutputSanity.lumaPlausible(0.40f, 0.45f))
        assertFalse(OutputSanity.lumaPlausible(0.40f, 0.02f))
        assertFalse(OutputSanity.lumaPlausible(0.40f, Float.NaN))
    }
}
