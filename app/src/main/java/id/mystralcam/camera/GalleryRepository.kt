package id.mystralcam.camera

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class GalleryRepository(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val dao = MystralDatabase.get(appContext).photoDao()

    fun observePhotos(): Flow<List<PhotoEntity>> = dao.observeAll()

    suspend fun recordCapture(uri: String) = withContext(Dispatchers.IO) {
        queryPhoto(uri)?.let { dao.upsert(it) }
    }

    /** Re-index only the app's own Pictures/MystralCam folder, not the user's entire photo library. */
    suspend fun synchronizeOwnAlbum() = withContext(Dispatchers.IO) {
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.SIZE
        )
        val selection: String
        val selectionArgs: Array<String>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
            selectionArgs = arrayOf("${Environment.DIRECTORY_PICTURES}/MystralCam/")
        } else {
            @Suppress("DEPRECATION")
            val folder = java.io.File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "MystralCam"
            )
            @Suppress("DEPRECATION")
            val dataColumn = MediaStore.Images.Media.DATA
            selection = "$dataColumn LIKE ?"
            selectionArgs = arrayOf("${folder.absolutePath}/%")
        }
        val found = mutableListOf<PhotoEntity>()
        try {
            resolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Images.Media.DATE_TAKEN} DESC"
            )?.use { cursor ->
                val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dateIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
                val widthIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val heightIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                val sizeIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIndex)
                    found += PhotoEntity(
                        originalUri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id).toString(),
                        displayName = cursor.getString(nameIndex) ?: "Foto MystralCam",
                        dateTakenMillis = cursor.getLong(dateIndex).takeIf { it > 0 } ?: System.currentTimeMillis(),
                        width = cursor.getInt(widthIndex),
                        height = cursor.getInt(heightIndex),
                        sizeBytes = cursor.getLong(sizeIndex)
                    )
                }
            }
            dao.upsertAll(found)
        } catch (_: SecurityException) {
            // Existing app-created records remain visible when legacy external-storage access is unavailable.
        }
    }

    private fun queryPhoto(uriString: String): PhotoEntity? {
        val uri = android.net.Uri.parse(uriString)
        val projection = arrayOf(
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.SIZE
        )
        return resolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            PhotoEntity(
                originalUri = uriString,
                displayName = cursor.getString(0) ?: "Foto MystralCam",
                dateTakenMillis = cursor.getLong(1).takeIf { it > 0 } ?: System.currentTimeMillis(),
                width = cursor.getInt(2),
                height = cursor.getInt(3),
                sizeBytes = cursor.getLong(4)
            )
        }
    }
}
