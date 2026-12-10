package id.mystralcam.camera.core.di

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import id.mystralcam.camera.ai.EnhancementPipeline
import id.mystralcam.camera.ai.AIEngineManager
import id.mystralcam.camera.gallery.ImageDao
import id.mystralcam.camera.gallery.ImageDatabase
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ImageDatabase =
        Room.databaseBuilder(context, ImageDatabase::class.java, "mystralcam.db").build()

    @Provides
    fun provideImageDao(db: ImageDatabase): ImageDao = db.imageDao()

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AiModule {
    /** Pipeline AI lokal (ONNX Runtime). */
    @Binds
    @Singleton
    abstract fun bindPipeline(impl: AIEngineManager): EnhancementPipeline
}
