package id.mystralcam.camera.gallery

import android.net.Uri
import androidx.room.Entity
import androidx.room.PrimaryKey
import id.mystralcam.camera.domain.model.PhotoStatus
import java.io.File

/**
 * Satu baris = satu foto. Original dan versi AI terhubung lewat [id] yang sama.
 * - Immediate Save: [originalUri] terisi (MediaStore), [tempPath] kosong.
 * - Process First: [tempPath] terisi (internal app) sampai hasil lolos validasi / pengguna menyimpan original.
 */
@Entity(tableName = "images")
data class ImageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val originalUri: String? = null,
    val enhancedUri: String? = null,
    val tempPath: String? = null,
    val status: String = PhotoStatus.SAVED_ORIGINAL.name,
    val engine: String? = null,
    val createdAt: Long,
    val width: Int = 0,
    val height: Int = 0,
    val originalSize: Long = 0,
    val enhancedSize: Long? = null,
    val isFavorite: Boolean = false,
    val errorMessage: String? = null,
)

val ImageEntity.photoStatus: PhotoStatus
    get() = runCatching { PhotoStatus.valueOf(status) }.getOrDefault(PhotoStatus.SAVED_ORIGINAL)

fun ImageEntity.originalModel(): Any? =
    originalUri?.let { Uri.parse(it) } ?: tempPath?.let { File(it) }

fun ImageEntity.enhancedModel(): Any? = enhancedUri?.let { Uri.parse(it) }

/** Yang ditampilkan sebagai gambar utama: versi AI jika ada, kalau tidak original. */
fun ImageEntity.displayModel(): Any? = enhancedModel() ?: originalModel()

/** Uri publik (MediaStore) yang boleh dibagikan. */
fun ImageEntity.shareUri(): Uri? = (enhancedUri ?: originalUri)?.let { Uri.parse(it) }
