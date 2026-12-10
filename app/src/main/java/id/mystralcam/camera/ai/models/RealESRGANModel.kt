package id.mystralcam.camera.ai.models

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import id.mystralcam.camera.ai.ModelDescriptor
import id.mystralcam.camera.ai.ModelManager
import id.mystralcam.camera.ai.ModelRegistry
import id.mystralcam.camera.core.performance.PerformanceProfile
import java.nio.FloatBuffer
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Real-ESRGAN x4plus (ONNX, input NCHW float32 RGB 0..1, dimensi dinamis).
 * Diproses per tile dengan padding agar RAM terkendali; hasil tiap tile langsung ditulis ke bitmap output.
 * (Algoritma tiling sudah diverifikasi terhadap inferensi penuh: PSNR ±44 dB dengan pad 16.)
 */
@Singleton
class RealESRGANModel @Inject constructor(
    private val modelManager: ModelManager,
) : ModelAdapter {

    override val descriptor: ModelDescriptor = ModelRegistry.REAL_ESRGAN_X4PLUS

    override suspend fun enhance(
        input: Bitmap,
        profile: PerformanceProfile,
        onProgress: (done: Int, total: Int) -> Unit,
    ): Bitmap = withContext(Dispatchers.Default) {
        val session = modelManager.acquire(descriptor, profile.threads)
        val inputName = session.inputNames.first()
        val scale = descriptor.scale
        val tiles = TilePlanner.plan(input.width, input.height, profile.tileSize, TILE_PAD)

        val output = Bitmap.createBitmap(input.width * scale, input.height * scale, Bitmap.Config.ARGB_8888)
        try {
            onProgress(0, tiles.size)
            tiles.forEachIndexed { index, tile ->
                ensureActive()
                runTile(session, inputName, input, tile, output, scale)
                onProgress(index + 1, tiles.size)
            }
        } catch (t: Throwable) {
            output.recycle()
            throw t
        }
        output
    }

    private fun runTile(
        session: OrtSession,
        inputName: String,
        input: Bitmap,
        t: TileSpec,
        output: Bitmap,
        scale: Int,
    ) {
        val cw = t.cx1 - t.cx0
        val ch = t.cy1 - t.cy0
        val plane = cw * ch

        val px = IntArray(plane)
        input.getPixels(px, 0, cw, t.cx0, t.cy0, cw, ch)
        val data = FloatArray(3 * plane)
        for (i in 0 until plane) {
            val c = px[i]
            data[i] = ((c shr 16) and 0xFF) / 255f
            data[plane + i] = ((c shr 8) and 0xFF) / 255f
            data[2 * plane + i] = (c and 0xFF) / 255f
        }

        val oW = cw * scale
        val oH = ch * scale
        val oPlane = oW * oH
        val result = FloatArray(3 * oPlane)

        val shape = longArrayOf(1, 3, ch.toLong(), cw.toLong())
        OnnxTensor.createTensor(modelManager.environment, FloatBuffer.wrap(data), shape).use { tensor ->
            session.run(mapOf(inputName to tensor)).use { res ->
                val out = res[0] as OnnxTensor
                val fb = out.floatBuffer
                check(fb.remaining() == result.size) { "Bentuk output model tidak sesuai" }
                fb.get(result)
            }
        }

        // Ambil hanya area inti (buang padding), konversi ke piksel ARGB.
        val offX = (t.x0 - t.cx0) * scale
        val offY = (t.y0 - t.cy0) * scale
        val rw = (t.x1 - t.x0) * scale
        val rh = (t.y1 - t.y0) * scale
        val outPx = IntArray(rw * rh)
        for (yy in 0 until rh) {
            val rowBase = (offY + yy) * oW + offX
            for (xx in 0 until rw) {
                val idx = rowBase + xx
                val r = toByte(result[idx])
                val g = toByte(result[oPlane + idx])
                val b = toByte(result[2 * oPlane + idx])
                outPx[yy * rw + xx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        output.setPixels(outPx, 0, rw, t.x0 * scale, t.y0 * scale, rw, rh)
    }

    private fun toByte(v: Float): Int {
        check(!v.isNaN()) { "Output model berisi NaN" }
        return (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
    }

    private companion object {
        const val TILE_PAD = 16
    }
}
