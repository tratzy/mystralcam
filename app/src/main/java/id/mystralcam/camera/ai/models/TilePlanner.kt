package id.mystralcam.camera.ai.models

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Area inti (x0..x1, y0..y1) dan area crop dengan padding (cx0..cx1, cy0..cy1), semua dalam piksel input. */
data class TileSpec(
    val x0: Int, val y0: Int, val x1: Int, val y1: Int,
    val cx0: Int, val cy0: Int, val cx1: Int, val cy1: Int,
)

object TilePlanner {
    fun plan(width: Int, height: Int, tile: Int, pad: Int): List<TileSpec> {
        require(width > 0 && height > 0 && tile > 0 && pad >= 0)
        val tiles = ArrayList<TileSpec>()
        var y0 = 0
        while (y0 < height) {
            val y1 = min(height, y0 + tile)
            var x0 = 0
            while (x0 < width) {
                val x1 = min(width, x0 + tile)
                tiles += TileSpec(
                    x0, y0, x1, y1,
                    max(0, x0 - pad), max(0, y0 - pad), min(width, x1 + pad), min(height, y1 + pad),
                )
                x0 = x1
            }
            y0 = y1
        }
        return tiles
    }
}

object ImageScalePlan {
    /** Ukuran input setelah dikecilkan agar tidak melebihi [budgetPx]. Tidak pernah memperbesar. */
    fun target(width: Int, height: Int, budgetPx: Long): Pair<Int, Int> {
        val pixels = width.toLong() * height
        if (pixels <= budgetPx) return width to height
        val scale = sqrt(budgetPx.toDouble() / pixels.toDouble())
        return max(1, (width * scale).toInt()) to max(1, (height * scale).toInt())
    }
}

object OutputSanity {
    /** Hasil AI wajar jika rata-rata kecerahannya tidak melenceng jauh dari input. */
    fun lumaPlausible(meanIn: Float, meanOut: Float, tolerance: Float = 0.15f): Boolean =
        !meanIn.isNaN() && !meanOut.isNaN() && kotlin.math.abs(meanIn - meanOut) <= tolerance
}
