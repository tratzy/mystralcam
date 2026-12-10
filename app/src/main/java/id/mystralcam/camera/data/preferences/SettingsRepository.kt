package id.mystralcam.camera.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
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
}
