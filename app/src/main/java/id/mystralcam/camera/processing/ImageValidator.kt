package id.mystralcam.camera.processing

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class ImageInfo(val width: Int, val height: Int, val sizeBytes: Long)

/** Validasi ringan: file ada, tidak kosong, dan header gambar bisa dibaca (dimensi > 0). */
@Singleton
class ImageValidator @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun inspectFile(file: File): ImageInfo? {
        if (!file.exists() || file.length() == 0L) return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        return ImageInfo(opts.outWidth, opts.outHeight, file.length())
    }

    fun inspectUri(uri: Uri): ImageInfo? = runCatching {
        val resolver = context.contentResolver
        var size = 0L
        resolver.query(uri, arrayOf(MediaStore.MediaColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) size = c.getLong(0)
        }
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        if (opts.outWidth <= 0 || opts.outHeight <= 0 || size <= 0L) null
        else ImageInfo(opts.outWidth, opts.outHeight, size)
    }.getOrNull()
}
