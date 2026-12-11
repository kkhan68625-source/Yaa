package com.example.game

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.CartoonSoundEngine
import com.example.data.DataStoreGameSettingsStore
import com.example.data.GameSettingsStore
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GameViewModel(
  application: Application,
  private val settingsStore: GameSettingsStore = DataStoreGameSettingsStore(application),
  private val soundEngine: CartoonSoundEngine = CartoonSoundEngine(application),
) : AndroidViewModel(application) {

  companion object {
    private const val TAG = "GameViewModel"
    private const val FRAME_INTERVAL_MS = 16L

    fun factory(application: Application): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
          return GameViewModel(application) as T
        }
      }
  }

  private val engine =
    GameEngine(
      onSoundEffect = { effect -> soundEngine.playEffect(effect) },
      onWorldChanged = { world -> soundEngine.setWorldTheme(world) },
    )

  private val _uiState = MutableStateFlow(engine.getSnapshot())
  val uiState: StateFlow<GameSnapshot> = _uiState.asStateFlow()

  private val errorHandler = CoroutineExceptionHandler { _, throwable ->
    Log.w(TAG, "Recovered from coroutine error in 24/7 loop: ${throwable.message}")
    startLoop()
  }

  private var loopJob: Job? = null

  init {
    soundEngine.startMusic()
    observeSettingsAndTrack()
    startLoop()
  }

  private fun observeSettingsAndTrack() {
    viewModelScope.launch(errorHandler) {
      combine(settingsStore.settingsFlow, soundEngine.currentTrackTitle) { settings, trackTitle ->
        settings to trackTitle
      }.collect { (settings, trackTitle) ->
        engine.setSettings(
          autoPlay = settings.autoPlayEnabled,
          musicEnabled = settings.musicEnabled,
          sfxEnabled = settings.sfxEnabled,
          musicVolume = settings.musicVolume,
          fullScreen = settings.fullScreenEnabled,
          trackTitle = trackTitle,
        )
        soundEngine.setMusicEnabled(settings.musicEnabled)
        soundEngine.setSfxEnabled(settings.sfxEnabled)
        soundEngine.setMusicVolume(settings.musicVolume)
        _uiState.value = engine.getSnapshot()
      }
    }
  }

  private fun startLoop() {
    if (loopJob?.isActive == true) return
    loopJob =
      viewModelScope.launch(errorHandler) {
        var lastTimeNs = System.nanoTime()
        while (isActive) {
          try {
            val nowNs = System.nanoTime()
            val dt = ((nowNs - lastTimeNs) / 1_000_000_000f).coerceIn(0.008f, 0.04f)
            lastTimeNs = nowNs
            _uiState.value = engine.step(dt)
          } catch (t: Throwable) {
            Log.w(TAG, "Frame error auto-recovered: ${t.message}")
          }
          delay(FRAME_INTERVAL_MS)
        }
      }
  }

  fun toggleAutoPlay() {
    val next = !_uiState.value.autoPlayEnabled
    viewModelScope.launch(errorHandler) { settingsStore.setAutoPlayEnabled(next) }
  }

  fun toggleMusic() {
    val next = !_uiState.value.musicEnabled
    soundEngine.setMusicEnabled(next)
    viewModelScope.launch(errorHandler) { settingsStore.setMusicEnabled(next) }
  }

  fun toggleSfx() {
    val next = !_uiState.value.sfxEnabled
    soundEngine.setSfxEnabled(next)
    viewModelScope.launch(errorHandler) { settingsStore.setSfxEnabled(next) }
  }

  fun setMusicVolume(volume: Float) {
    val clamped = volume.coerceIn(0f, 1f)
    soundEngine.setMusicVolume(clamped)
    viewModelScope.launch(errorHandler) { settingsStore.setMusicVolume(clamped) }
  }

  fun toggleFullScreen() {
    val next = !_uiState.value.fullScreenEnabled
    viewModelScope.launch(errorHandler) { settingsStore.setFullScreenEnabled(next) }
  }

  fun onCanvasTap() {
    if (!_uiState.value.autoPlayEnabled && _uiState.value.phase == GamePhase.PLAYING) {
      engine.queueManualJump()
    }
  }

  fun setForegroundActive(active: Boolean) {
    soundEngine.setForegroundActive(active)
  }

  override fun onCleared() {
    super.onCleared()
    loopJob?.cancel()
    soundEngine.release()
  }
}
