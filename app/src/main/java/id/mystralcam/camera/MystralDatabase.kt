package id.mystralcam.camera

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [PhotoEntity::class], version = 1, exportSchema = true)
abstract class MystralDatabase : RoomDatabase() {
    abstract fun photoDao(): PhotoDao

    companion object {
        @Volatile private var INSTANCE: MystralDatabase? = null

        fun get(context: Context): MystralDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                MystralDatabase::class.java,
                "mystralcam.db"
            ).build().also { INSTANCE = it }
        }
    }
}
