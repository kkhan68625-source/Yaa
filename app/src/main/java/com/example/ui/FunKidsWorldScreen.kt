package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.GamePhase
import com.example.game.GameSnapshot
import kotlin.math.roundToInt

@Composable
fun FunKidsWorldScreen(
  snapshot: GameSnapshot,
  onToggleAutoPlay: () -> Unit,
  onToggleMusic: () -> Unit,
  onToggleSfx: () -> Unit,
  onMusicVolumeChange: (Float) -> Unit,
  onToggleFullScreen: () -> Unit,
  onCanvasTap: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier.fillMaxSize()) {
    // 1. Live 60fps Cartoon Game World
    CartoonWorldCanvas(snapshot = snapshot, onTapCanvas = onCanvasTap)

    // 2. Top minimal HUD & Status Pill
    if (snapshot.phase != GamePhase.LOADING) {
      val hudInsetModifier =
        if (snapshot.fullScreenEnabled) {
          Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        } else {
          Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp)
        }

      Row(
        modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).then(hudInsetModifier),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // World + Level badge
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = Color.White.copy(alpha = 0.88f),
          shadowElevation = 4.dp,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text =
                "${snapshot.worldTheme.displayName} • ${stringResource(R.string.level_label, snapshot.levelNumber)}",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("hud_world_level"),
            )
          }
        }

        // Coin counter pill
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = Color.White.copy(alpha = 0.88f),
          shadowElevation = 4.dp,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.MonetizationOn,
              contentDescription = null,
              tint = Color(0xFFFFB703),
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.coins_label, snapshot.coinsCollected),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.testTag("hud_coins"),
            )
          }
        }
      }

      // Celebratory / Auto-Recovery Banner
      AnimatedVisibility(
        visible = snapshot.statusBanner != null,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut(),
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 68.dp),
      ) {
        snapshot.statusBanner?.let { banner ->
          Surface(
            shape = RoundedCornerShape(28.dp),
            color =
              when (snapshot.phase) {
                GamePhase.LEVEL_CLEAR -> Color(0xFFFFD43B)
                GamePhase.RECOVERING -> Color(0xFFFF5D8F)
                else -> Color(0xFF17C5FF)
              },
            shadowElevation = 6.dp,
          ) {
            Text(
              text = banner,
              style = MaterialTheme.typography.titleMedium,
              color = if (snapshot.phase == GamePhase.LEVEL_CLEAR) Color(0xFF1F2937) else Color.White,
              modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).testTag("status_banner"),
            )
          }
        }
      }

      // Optional manual hint ONLY when Auto Play is turned OFF
      if (!snapshot.autoPlayEnabled && snapshot.phase == GamePhase.PLAYING) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = Color.Black.copy(alpha = 0.45f),
          modifier = Modifier.align(Alignment.Center).padding(top = 120.dp),
        ) {
          Text(
            text = stringResource(R.string.manual_tap_hint),
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
          )
        }
      }

      // 3. Bottom Control Dock (AUTO PLAY, MUSIC ON/OFF, SFX ON/OFF, FULL SCREEN + MUSIC VOLUME SLIDER)
      val bottomControlsModifier =
        if (snapshot.fullScreenEnabled) {
          Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
        } else {
          Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 8.dp, vertical = 10.dp)
        }

      val sliderDescription = stringResource(R.string.cd_music_volume)

      Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.White.copy(alpha = 0.92f),
        shadowElevation = 8.dp,
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .then(bottomControlsModifier)
            .widthIn(max = 620.dp),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          // Music Volume Slider + Now-Playing Track Badge
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = if (snapshot.musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
              contentDescription = null,
              tint = if (snapshot.musicEnabled) Color(0xFFFF5D8F) else Color(0xFF9CA3AF),
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = snapshot.currentTrackTitle,
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFF374151),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.widthIn(max = 130.dp).testTag("hud_track_title"),
            )
            Slider(
              value = snapshot.musicVolume,
              onValueChange = onMusicVolumeChange,
              valueRange = 0f..1f,
              enabled = snapshot.musicEnabled,
              colors =
                SliderDefaults.colors(
                  thumbColor = Color(0xFFFF5D8F),
                  activeTrackColor = Color(0xFFFF5D8F),
                  inactiveTrackColor = Color(0xFFE5E7EB),
                ),
              modifier =
                Modifier.weight(1f)
                  .height(32.dp)
                  .semantics { contentDescription = sliderDescription }
                  .testTag("slider_music_volume"),
            )
            Text(
              text = stringResource(R.string.music_volume_label, (snapshot.musicVolume * 100f).roundToInt()),
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFF1F2937),
              modifier = Modifier.testTag("hud_music_volume_pct"),
            )
          }

          // Toggle Pill Buttons Row
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            ControlPillButton(
              label =
                if (snapshot.autoPlayEnabled) stringResource(R.string.control_auto_play_on)
                else stringResource(R.string.control_auto_play_off),
              isActive = snapshot.autoPlayEnabled,
              activeContainer = Color(0xFF2ED573),
              activeContent = Color(0xFF0F291A),
              icon =
                if (snapshot.autoPlayEnabled) Icons.Rounded.PlayCircle
                else Icons.Rounded.PauseCircle,
              contentDescription = stringResource(R.string.cd_toggle_auto_play),
              testTag = "btn_auto_play",
              modifier = Modifier.weight(1f),
              onClick = onToggleAutoPlay,
            )

            ControlPillButton(
              label =
                if (snapshot.musicEnabled) stringResource(R.string.control_music_on)
                else stringResource(R.string.control_music_off),
              isActive = snapshot.musicEnabled,
              activeContainer = Color(0xFFFF8FAB),
              activeContent = Color(0xFF3B0A1A),
              icon = if (snapshot.musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
              contentDescription = stringResource(R.string.cd_toggle_music),
              testTag = "btn_music",
              modifier = Modifier.weight(1f),
              onClick = onToggleMusic,
            )

            ControlPillButton(
              label =
                if (snapshot.sfxEnabled) stringResource(R.string.control_sfx_on)
                else stringResource(R.string.control_sfx_off),
              isActive = snapshot.sfxEnabled,
              activeContainer = Color(0xFF17C5FF),
              activeContent = Color(0xFF06283D),
              icon =
                if (snapshot.sfxEnabled) Icons.AutoMirrored.Rounded.VolumeUp
                else Icons.AutoMirrored.Rounded.VolumeOff,
              contentDescription = stringResource(R.string.cd_toggle_sfx),
              testTag = "btn_sfx",
              modifier = Modifier.weight(1f),
              onClick = onToggleSfx,
            )

            ControlPillButton(
              label =
                if (snapshot.fullScreenEnabled) stringResource(R.string.control_fullscreen_exit)
                else stringResource(R.string.control_fullscreen_enter),
              isActive = snapshot.fullScreenEnabled,
              activeContainer = Color(0xFFFFD43B),
              activeContent = Color(0xFF2B2100),
              icon =
                if (snapshot.fullScreenEnabled) Icons.Rounded.FullscreenExit
                else Icons.Rounded.Fullscreen,
              contentDescription = stringResource(R.string.cd_toggle_fullscreen),
              testTag = "btn_full_screen",
              modifier = Modifier.weight(0.9f),
              onClick = onToggleFullScreen,
            )
          }
        }
      }
    }

    // 4. Short Automatic Loading Splash (No Start Button — Auto-Starts!)
    AnimatedVisibility(
      visible = snapshot.phase == GamePhase.LOADING,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      LoadingSplashOverlay(progress = snapshot.loadingProgress)
    }
  }
}

@Composable
private fun ControlPillButton(
  label: String,
  isActive: Boolean,
  activeContainer: Color,
  activeContent: Color,
  icon: ImageVector,
  contentDescription: String,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  FilledTonalButton(
    onClick = onClick,
    shape = RoundedCornerShape(24.dp),
    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
    colors =
      ButtonDefaults.filledTonalButtonColors(
        containerColor = if (isActive) activeContainer else Color(0xFFE5E7EB),
        contentColor = if (isActive) activeContent else Color(0xFF374151),
      ),
    modifier = modifier.height(48.dp).testTag(testTag),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      modifier = Modifier.size(16.dp),
    )
    Spacer(modifier = Modifier.width(3.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun LoadingSplashOverlay(progress: Float) {
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(listOf(Color(0xFF17C5FF), Color(0xFF8BE9FD), Color(0xFFFFF5D6)))
        )
        .testTag("loading_overlay"),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_loading_world),
      contentDescription = stringResource(R.string.cd_loading_art),
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(
                Color.Black.copy(alpha = 0.15f),
                Color.Black.copy(alpha = 0.35f),
                Color.Black.copy(alpha = 0.60f),
              )
            )
          )
    )
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(24.dp).widthIn(max = 420.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.White.copy(alpha = 0.94f),
        shadowElevation = 10.dp,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
        ) {
          Text(
            text = stringResource(R.string.loading_title),
            style = MaterialTheme.typography.displaySmall,
            color = Color(0xFF0B6FA4),
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = stringResource(R.string.loading_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = Color(0xFF4B5563),
          )
          Spacer(modifier = Modifier.height(16.dp))
          LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(12.dp).clip(CircleShape),
            color = Color(0xFF2ED573),
            trackColor = Color(0xFFE5E7EB),
          )
        }
      }
    }
  }
}
