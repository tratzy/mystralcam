package id.mystralcam.camera.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import id.mystralcam.camera.domain.model.ProcessingMode
import id.mystralcam.camera.domain.model.ProcessingSettings
import id.mystralcam.camera.domain.model.SaveMode
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val saveModeKey = stringPreferencesKey("save_mode")

    val saveMode: Flow<SaveMode> = context.settingsDataStore.data.map { prefs ->
        prefs[saveModeKey]?.let { runCatching { SaveMode.valueOf(it) }.getOrNull() } ?: SaveMode.IMMEDIATE
    }

    suspend fun setSaveMode(mode: SaveMode) {
        context.settingsDataStore.edit { it[saveModeKey] = mode.name }
    }

    private val modeKey = stringPreferencesKey("processing_mode")
    private val afterCaptureKey = booleanPreferencesKey("process_after_capture")
    private val chargingKey = booleanPreferencesKey("process_when_charging")
    private val pausedKey = booleanPreferencesKey("processing_paused")

    val processing: Flow<ProcessingSettings> = context.settingsDataStore.data.map { p ->
        ProcessingSettings(
            mode = p[modeKey]?.let { runCatching { ProcessingMode.valueOf(it) }.getOrNull() } ?: ProcessingMode.FOREGROUND,
            processAfterCapture = p[afterCaptureKey] ?: true,
            processWhenCharging = p[chargingKey] ?: false,
            paused = p[pausedKey] ?: false,
        )
    }

    suspend fun setProcessingMode(mode: ProcessingMode) {
        context.settingsDataStore.edit { it[modeKey] = mode.name }
    }

    suspend fun setProcessAfterCapture(value: Boolean) {
        context.settingsDataStore.edit { it[afterCaptureKey] = value }
    }

    suspend fun setProcessWhenCharging(value: Boolean) {
        context.settingsDataStore.edit { it[chargingKey] = value }
    }

    suspend fun setPaused(value: Boolean) {
        context.settingsDataStore.edit { it[pausedKey] = value }
    }
}
