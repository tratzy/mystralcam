package id.mystralcam.camera

import androidx.room.Entity
import androidx.room.PrimaryKey

/** One gallery record per original MediaStore asset; enhancedUri remains null until real AI output exists. */
@Entity(tableName = "photo_records")
data class PhotoEntity(
    @PrimaryKey val originalUri: String,
    val displayName: String,
    val dateTakenMillis: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val enhancedUri: String? = null,
    val aiEngine: String? = null
)
