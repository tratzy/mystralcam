package id.mystralcam.camera.gallery

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ImageDao {
    @Insert
    suspend fun insert(entity: ImageEntity): Long

    @Update
    suspend fun update(entity: ImageEntity)

    @Query("SELECT * FROM images WHERE id = :id")
    suspend fun get(id: Long): ImageEntity?

    @Query("SELECT * FROM images WHERE id = :id")
    fun observe(id: Long): Flow<ImageEntity?>

    /** Galeri hanya berisi foto yang sudah masuk lokasi publik (bukan yang masih di penyimpanan sementara). */
    @Query("SELECT * FROM images WHERE originalUri IS NOT NULL OR enhancedUri IS NOT NULL ORDER BY createdAt DESC")
    fun observeGallery(): Flow<List<ImageEntity>>

    @Query("SELECT * FROM images ORDER BY createdAt DESC LIMIT 1")
    fun observeLatest(): Flow<ImageEntity?>

    @Query("DELETE FROM images WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM images WHERE status IN ('QUEUED','PROCESSING','ENHANCING') ORDER BY createdAt ASC")
    fun observeQueue(): Flow<List<ImageEntity>>

    @Query("SELECT id FROM images WHERE status IN ('QUEUED','PROCESSING','ENHANCING')")
    suspend fun activeIds(): List<Long>
}
