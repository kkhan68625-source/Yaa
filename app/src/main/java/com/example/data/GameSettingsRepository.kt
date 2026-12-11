package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

data class GameSettings(
  val autoPlayEnabled: Boolean = true,
  val musicEnabled: Boolean = true,
  val sfxEnabled: Boolean = true,
  val musicVolume: Float = 0.75f,
  val fullScreenEnabled: Boolean = true,
)

interface GameSettingsStore {
  val settingsFlow: Flow<GameSettings>

  suspend fun setAutoPlayEnabled(enabled: Boolean)

  suspend fun setMusicEnabled(enabled: Boolean)

  suspend fun setSfxEnabled(enabled: Boolean)

  suspend fun setMusicVolume(volume: Float)

  suspend fun setFullScreenEnabled(enabled: Boolean)
}

private val Context.dataStore: DataStore<Preferences> by
  preferencesDataStore(name = "fun_kids_world_settings")

class DataStoreGameSettingsStore(private val context: Context) : GameSettingsStore {
  private object Keys {
    val AUTO_PLAY = booleanPreferencesKey("auto_play_enabled")
    val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
    val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
    val MUSIC_VOLUME = floatPreferencesKey("music_volume")
    val FULL_SCREEN = booleanPreferencesKey("full_screen_enabled")
  }

  override val settingsFlow: Flow<GameSettings> =
    context.dataStore.data
      .catch { exception ->
        if (exception is IOException) {
          emit(emptyPreferences())
        } else {
          throw exception
        }
      }
      .map { prefs ->
        GameSettings(
          autoPlayEnabled = prefs[Keys.AUTO_PLAY] ?: true,
          musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
          sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
          musicVolume = (prefs[Keys.MUSIC_VOLUME] ?: 0.75f).coerceIn(0f, 1f),
          fullScreenEnabled = prefs[Keys.FULL_SCREEN] ?: true,
        )
      }

  override suspend fun setAutoPlayEnabled(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.AUTO_PLAY] = enabled }
  }

  override suspend fun setMusicEnabled(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.MUSIC_ENABLED] = enabled }
  }

  override suspend fun setSfxEnabled(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.SFX_ENABLED] = enabled }
  }

  override suspend fun setMusicVolume(volume: Float) {
    context.dataStore.edit { prefs -> prefs[Keys.MUSIC_VOLUME] = volume.coerceIn(0f, 1f) }
  }

  override suspend fun setFullScreenEnabled(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.FULL_SCREEN] = enabled }
  }
}

class InMemoryGameSettingsStore(initial: GameSettings = GameSettings()) : GameSettingsStore {
  private val state = MutableStateFlow(initial)
  override val settingsFlow: Flow<GameSettings> = state

  override suspend fun setAutoPlayEnabled(enabled: Boolean) {
    state.value = state.value.copy(autoPlayEnabled = enabled)
  }

  override suspend fun setMusicEnabled(enabled: Boolean) {
    state.value = state.value.copy(musicEnabled = enabled)
  }

  override suspend fun setSfxEnabled(enabled: Boolean) {
    state.value = state.value.copy(sfxEnabled = enabled)
  }

  override suspend fun setMusicVolume(volume: Float) {
    state.value = state.value.copy(musicVolume = volume.coerceIn(0f, 1f))
  }

  override suspend fun setFullScreenEnabled(enabled: Boolean) {
    state.value = state.value.copy(fullScreenEnabled = enabled)
  }
}
