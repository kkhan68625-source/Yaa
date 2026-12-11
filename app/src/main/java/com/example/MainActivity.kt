package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.GameViewModel
import com.example.ui.FunKidsWorldScreen
import com.example.ui.theme.FunKidsWorldTheme

class MainActivity : ComponentActivity() {
  private val viewModel: GameViewModel by viewModels { GameViewModel.factory(application) }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    // Keep the screen awake for 24/7 continuous long-running cartoon playback
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

    setContent {
      val snapshot by viewModel.uiState.collectAsStateWithLifecycle()

      LaunchedEffect(snapshot.fullScreenEnabled) {
        applyFullScreenMode(snapshot.fullScreenEnabled)
      }

      FunKidsWorldTheme {
        FunKidsWorldScreen(
          snapshot = snapshot,
          onToggleAutoPlay = viewModel::toggleAutoPlay,
          onToggleMusic = viewModel::toggleMusic,
          onToggleSfx = viewModel::toggleSfx,
          onMusicVolumeChange = viewModel::setMusicVolume,
          onToggleFullScreen = viewModel::toggleFullScreen,
          onCanvasTap = viewModel::onCanvasTap,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }

  override fun onStart() {
    super.onStart()
    viewModel.setForegroundActive(true)
  }

  override fun onStop() {
    super.onStop()
    viewModel.setForegroundActive(false)
  }

  private fun applyFullScreenMode(fullScreen: Boolean) {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    val controller = WindowInsetsControllerCompat(window, window.decorView)
    if (fullScreen) {
      controller.hide(WindowInsetsCompat.Type.systemBars())
      controller.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    } else {
      controller.show(WindowInsetsCompat.Type.systemBars())
    }
  }
}
