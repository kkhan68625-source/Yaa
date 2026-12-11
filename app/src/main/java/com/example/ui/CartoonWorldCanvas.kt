package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.game.AmbientCritter
import com.example.game.AnimalFriendNpc
import com.example.game.AnimalState
import com.example.game.AnimalType
import com.example.game.BoyExpression
import com.example.game.BoyState
import com.example.game.Collectible
import com.example.game.CollectibleKind
import com.example.game.FloatingPopup
import com.example.game.GameSnapshot
import com.example.game.GoalGate
import com.example.game.LevelGenerator
import com.example.game.Obstacle
import com.example.game.ObstacleKind
import com.example.game.Particle
import com.example.game.PlatformKind
import com.example.game.PlatformSegment
import com.example.game.SceneryProp
import com.example.game.WorldTheme
import com.example.ui.theme.FredokaFontFamily
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CartoonWorldCanvas(
  snapshot: GameSnapshot,
  onTapCanvas: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val textMeasurer = rememberTextMeasurer()

  Canvas(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("game_canvas")
        .pointerInput(Unit) { detectTapGestures(onTap = { onTapCanvas() }) }
  ) {
    val unitScale = size.height / LevelGenerator.WORLD_HEIGHT
    val visibleWorldWidth = size.width / unitScale
    val camX = snapshot.cameraX
    val theme = snapshot.worldTheme
    val t = snapshot.timeSeconds

    // 1. Sky gradient
    drawRect(
      brush = Brush.verticalGradient(listOf(theme.skyTop, theme.skyBottom)),
      size = size,
    )

    // 2. World-specific sky magic
    drawSkyDecor(theme, t, unitScale, visibleWorldWidth)

    // 3. Fluffy drifting clouds
    drawClouds(camX, t, unitScale, visibleWorldWidth)

    // 4. Parallax rolling hills
    drawHills(theme.farHillColor, camX * 0.20f, 66f, 11f, 38f, unitScale, visibleWorldWidth)
    drawHills(theme.nearHillColor, camX * 0.42f, 74f, 8f, 28f, unitScale, visibleWorldWidth)

    // 5. Scenery props (jungles, fantasy villages, playgrounds, candy, rainbow, fantasy)
    for (prop in snapshot.sceneryProps) {
      if (prop.x < camX - 25f || prop.x > camX + visibleWorldWidth + 25f) continue
      drawSceneryProp(theme, prop, camX, unitScale, t)
    }

    // 6. Ambient fluttering butterflies / birds
    for (critter in snapshot.ambientCritters) {
      if (critter.x < camX - 10f || critter.x > camX + visibleWorldWidth + 10f) continue
      drawAmbientCritter(critter, camX, unitScale, t)
    }

    // 7. Platforms & bridges
    for (plat in snapshot.platforms) {
      if (plat.x + plat.width < camX - 5f || plat.x > camX + visibleWorldWidth + 5f) continue
      drawPlatform(theme, plat, camX, unitScale)
    }

    // 8. Goal gate
    drawGoalGate(snapshot.goalGate, camX, unitScale, t)

    // 9. Obstacles & bounce springs
    for (obs in snapshot.obstacles) {
      if (obs.x + obs.width < camX - 5f || obs.x > camX + visibleWorldWidth + 5f) continue
      drawObstacle(obs, camX, unitScale, t)
    }

    // 10. Collectibles
    for (col in snapshot.collectibles) {
      if (col.collected) continue
      if (col.x < camX - 5f || col.x > camX + visibleWorldWidth + 5f) continue
      drawCollectible(col, camX, unitScale, t)
    }

    // 11. Interactive animal friends waiting along the adventure path
    for (npc in snapshot.friendNpcs) {
      if (npc.x < camX - 10f || npc.x > camX + visibleWorldWidth + 10f) continue
      val hopOffset =
        if (npc.cheerTimer > 0f) abs(sin(t * 14f)) * 3.8f
        else abs(sin(t * 4.5f + npc.hopPhase)) * 1.1f
      drawCartoonAnimal(
        animal =
          AnimalState(
            type = npc.type,
            x = npc.x,
            y = npc.y - hopOffset,
            vx = 0f,
            vy = 0f,
            isGrounded = hopOffset < 0.3f,
            jumpsRemaining = 1,
            runCycle = t * 6f + npc.hopPhase,
            happyTimer = npc.cheerTimer,
          ),
        camX = camX,
        unitScale = unitScale,
        t = t,
        scaleFactor = 1.05f,
      )
    }

    // 12. Trailing animal buddies + Cute Little Boy hero!
    drawCartoonAnimal(snapshot.buddyTwo, camX, unitScale, t, scaleFactor = 0.80f)
    drawCartoonAnimal(snapshot.buddyOne, camX, unitScale, t, scaleFactor = 0.88f)
    drawCartoonBoy(snapshot.boy, camX, unitScale, t)

    // 13. Particles & floating popups
    for (p in snapshot.particles) {
      drawParticle(p, camX, unitScale)
    }
    for (pop in snapshot.popups) {
      drawFloatingPopup(pop, camX, unitScale, textMeasurer)
    }
  }
}

/**
 * Draws the original 2D animated ~6-year-old cartoon boy:
 * - Big expressive blinking/laughing/surprised eyes & cheerful smile
 * - Tousled brown hair
 * - Blue T-shirt, Red shorts, and Yellow shoes in every scene
 * - Animated running legs, waving arms, and joyful dance motion
 */
private fun DrawScope.drawCartoonBoy(
  boy: BoyState,
  camX: Float,
  unitScale: Float,
  t: Float,
) {
  val bx = (boy.x - camX) * unitScale
  val by = boy.y * unitScale
  val s = unitScale * 1.08f

  // Soft shadow on ground when near ground
  if (boy.isGrounded) {
    drawOval(
      color = Color.Black.copy(alpha = 0.16f),
      topLeft = Offset(bx - 2.3f * s, by - 0.6f * s),
      size = Size(4.6f * s, 1.1f * s),
    )
  }

  // Rescue aura
  if (boy.rescueTimer > 0f) {
    drawCircle(
      color = Color(0xFF38BDF8).copy(alpha = 0.35f),
      radius = 5.5f * s,
      center = Offset(bx, by - 4.0f * s),
    )
  }

  val danceSwayDeg =
    if (boy.expression == BoyExpression.DANCE) sin(t * 14f) * 8f else 0f

  rotate(degrees = danceSwayDeg, pivot = Offset(bx, by)) {
    scale(
      scaleX = boy.squashX,
      scaleY = boy.squashY,
      pivot = Offset(bx, by),
    ) {
      val legSwing =
        when {
          boy.expression == BoyExpression.DANCE -> sin(t * 14f) * 0.9f * s
          boy.isGrounded -> sin(boy.runCycle) * 1.45f * s
          else -> 1.15f * s
        }

      val skinColor = Color(0xFFFFD6B8)
      val hairColor = Color(0xFF6B3E26)
      val shirtBlue = Color(0xFF2563EB)
      val shortsRed = Color(0xFFEF4444)
      val shoeYellow = Color(0xFFFACC15)

      // Back arm
      val backArmAngle =
        if (boy.expression == BoyExpression.DANCE) -130f + sin(t * 16f) * 28f
        else if (boy.isGrounded) -sin(boy.runCycle) * 38f
        else -45f
      rotate(degrees = backArmAngle, pivot = Offset(bx - 1.2f * s, by - 5.2f * s)) {
        drawRoundRect(
          color = shirtBlue,
          topLeft = Offset(bx - 1.9f * s, by - 5.5f * s),
          size = Size(1.3f * s, 1.7f * s),
          cornerRadius = CornerRadius(0.6f * s, 0.6f * s),
        )
        drawRoundRect(
          color = skinColor,
          topLeft = Offset(bx - 1.8f * s, by - 4.0f * s),
          size = Size(1.0f * s, 1.8f * s),
          cornerRadius = CornerRadius(0.5f * s, 0.5f * s),
        )
      }

      // Legs + Red shorts cuffs + Yellow shoes with white soles
      // Back leg
      drawRoundRect(
        color = skinColor,
        topLeft = Offset(bx - 1.4f * s + legSwing, by - 2.6f * s),
        size = Size(1.1f * s, 1.9f * s),
        cornerRadius = CornerRadius(0.5f * s, 0.5f * s),
      )
      drawRoundRect(
        color = shoeYellow,
        topLeft = Offset(bx - 1.5f * s + legSwing, by - 1.2f * s),
        size = Size(1.9f * s, 1.1f * s),
        cornerRadius = CornerRadius(0.5f * s, 0.5f * s),
      )
      drawRect(
        color = Color.White,
        topLeft = Offset(bx - 1.4f * s + legSwing, by - 0.35f * s),
        size = Size(1.7f * s, 0.32f * s),
      )

      // Front leg
      drawRoundRect(
        color = skinColor,
        topLeft = Offset(bx + 0.1f * s - legSwing, by - 2.6f * s),
        size = Size(1.1f * s, 1.9f * s),
        cornerRadius = CornerRadius(0.5f * s, 0.5f * s),
      )
      drawRoundRect(
        color = shoeYellow,
        topLeft = Offset(bx - legSwing, by - 1.2f * s),
        size = Size(1.9f * s, 1.1f * s),
        cornerRadius = CornerRadius(0.5f * s, 0.5f * s),
      )
      drawRect(
        color = Color.White,
        topLeft = Offset(bx + 0.1f * s - legSwing, by - 0.35f * s),
        size = Size(1.7f * s, 0.32f * s),
      )

      // Red shorts
      drawRoundRect(
        color = shortsRed,
        topLeft = Offset(bx - 1.8f * s, by - 3.6f * s),
        size = Size(3.6f * s, 1.7f * s),
        cornerRadius = CornerRadius(0.6f * s, 0.6f * s),
      )

      // Blue T-shirt torso
      drawRoundRect(
        color = shirtBlue,
        topLeft = Offset(bx - 1.9f * s, by - 6.2f * s),
        size = Size(3.8f * s, 2.9f * s),
        cornerRadius = CornerRadius(1.0f * s, 1.0f * s),
      )
      // Playful yellow star emblem on blue T-shirt
      drawStar(
        center = Offset(bx + 0.25f * s, by - 4.7f * s),
        outerR = 0.72f * s,
        innerR = 0.34f * s,
        color = shoeYellow,
      )

      // Front waving / running arm
      val frontArmAngle =
        when {
          boy.waveTimer > 0f || boy.expression == BoyExpression.WAVE || boy.expression == BoyExpression.DANCE ->
            -135f + sin(t * 18f) * 26f
          !boy.isGrounded -> -110f
          else -> sin(boy.runCycle) * 42f
        }
      rotate(degrees = frontArmAngle, pivot = Offset(bx + 1.1f * s, by - 5.3f * s)) {
        drawRoundRect(
          color = shirtBlue,
          topLeft = Offset(bx + 0.6f * s, by - 5.6f * s),
          size = Size(1.3f * s, 1.6f * s),
          cornerRadius = CornerRadius(0.6f * s, 0.6f * s),
        )
        drawRoundRect(
          color = skinColor,
          topLeft = Offset(bx + 0.7f * s, by - 4.2f * s),
          size = Size(1.0f * s, 1.8f * s),
          cornerRadius = CornerRadius(0.5f * s, 0.5f * s),
        )
        drawCircle(
          color = skinColor,
          radius = 0.55f * s,
          center = Offset(bx + 1.2f * s, by - 2.3f * s),
        )
      }

      // Cute ~6-year-old boy head (big expressive proportions)
      val headCenter = Offset(bx + 0.2f * s, by - 8.2f * s)
      // Ear
      drawCircle(color = skinColor, radius = 0.65f * s, center = Offset(bx - 2.0f * s, by - 8.1f * s))
      // Face
      drawCircle(color = skinColor, radius = 2.45f * s, center = headCenter)

      // Tousled chestnut-brown hair cap + cute front curl
      drawArc(
        color = hairColor,
        startAngle = 175f,
        sweepAngle = 195f,
        useCenter = true,
        topLeft = Offset(bx - 2.35f * s, by - 10.9f * s),
        size = Size(5.1f * s, 3.8f * s),
      )
      drawOval(
        color = hairColor,
        topLeft = Offset(bx - 1.6f * s, by - 11.2f * s),
        size = Size(2.4f * s, 1.4f * s),
      )
      drawOval(
        color = hairColor,
        topLeft = Offset(bx + 0.4f * s, by - 11.0f * s),
        size = Size(2.0f * s, 1.2f * s),
      )

      // Big expressive cartoon eyes
      val isBlinking = (t % 3.2f) > 3.04f
      val leftEyeX = bx - 0.15f * s
      val rightEyeX = bx + 1.35f * s
      val eyeY = by - 8.3f * s

      when {
        boy.expression == BoyExpression.LAUGH || boy.expression == BoyExpression.DANCE -> {
          // Happy upside-down laughing arcs ^^
          drawArc(
            color = Color(0xFF1F2937),
            startAngle = 185f,
            sweepAngle = 170f,
            useCenter = false,
            topLeft = Offset(leftEyeX - 0.55f * s, eyeY - 0.45f * s),
            size = Size(1.1f * s, 0.9f * s),
            style = Stroke(width = 0.42f * s, cap = StrokeCap.Round),
          )
          drawArc(
            color = Color(0xFF1F2937),
            startAngle = 185f,
            sweepAngle = 170f,
            useCenter = false,
            topLeft = Offset(rightEyeX - 0.55f * s, eyeY - 0.45f * s),
            size = Size(1.1f * s, 0.9f * s),
            style = Stroke(width = 0.42f * s, cap = StrokeCap.Round),
          )
        }
        isBlinking -> {
          drawLine(
            color = Color(0xFF1F2937),
            start = Offset(leftEyeX - 0.5f * s, eyeY),
            end = Offset(leftEyeX + 0.5f * s, eyeY),
            strokeWidth = 0.35f * s,
            cap = StrokeCap.Round,
          )
          drawLine(
            color = Color(0xFF1F2937),
            start = Offset(rightEyeX - 0.5f * s, eyeY),
            end = Offset(rightEyeX + 0.5f * s, eyeY),
            strokeWidth = 0.35f * s,
            cap = StrokeCap.Round,
          )
        }
        else -> {
          val eyeRadius = if (boy.expression == BoyExpression.SURPRISE) 0.72f * s else 0.62f * s
          drawCircle(Color.White, radius = eyeRadius, center = Offset(leftEyeX, eyeY))
          drawCircle(Color.White, radius = eyeRadius, center = Offset(rightEyeX, eyeY))
          drawCircle(Color(0xFF1E293B), radius = eyeRadius * 0.66f, center = Offset(leftEyeX + 0.12f * s, eyeY))
          drawCircle(Color(0xFF1E293B), radius = eyeRadius * 0.66f, center = Offset(rightEyeX + 0.12f * s, eyeY))
          drawCircle(Color.White, radius = 0.18f * s, center = Offset(leftEyeX + 0.25f * s, eyeY - 0.18f * s))
          drawCircle(Color.White, radius = 0.18f * s, center = Offset(rightEyeX + 0.25f * s, eyeY - 0.18f * s))
        }
      }

      // Rosy cheeks
      drawCircle(Color(0xFFFF8FAB).copy(alpha = 0.55f), radius = 0.48f * s, center = Offset(bx - 0.8f * s, by - 7.45f * s))
      drawCircle(Color(0xFFFF8FAB).copy(alpha = 0.55f), radius = 0.48f * s, center = Offset(bx + 1.85f * s, by - 7.45f * s))

      // Mouth expression
      when (boy.expression) {
        BoyExpression.LAUGH, BoyExpression.DANCE -> {
          drawArc(
            color = Color(0xFF991B1B),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(bx - 0.2f * s, by - 7.5f * s),
            size = Size(1.7f * s, 1.35f * s),
          )
          drawArc(
            color = Color(0xFFFF8FAB),
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = true,
            topLeft = Offset(bx + 0.1f * s, by - 7.0f * s),
            size = Size(1.1f * s, 0.7f * s),
          )
        }
        BoyExpression.SURPRISE -> {
          drawCircle(
            color = Color(0xFF991B1B),
            radius = 0.48f * s,
            center = Offset(bx + 0.65f * s, by - 7.0f * s),
          )
        }
        else -> {
          drawArc(
            color = Color(0xFF7C2D12),
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(bx - 0.2f * s, by - 7.65f * s),
            size = Size(1.7f * s, 1.1f * s),
            style = Stroke(width = 0.38f * s, cap = StrokeCap.Round),
          )
        }
      }
    }
  }
}

private fun DrawScope.drawSkyDecor(
  theme: WorldTheme,
  t: Float,
  unitScale: Float,
  visibleWorldWidth: Float,
) {
  val sunX = (visibleWorldWidth * 0.82f) * unitScale
  val sunY = 16f * unitScale
  val sunRadius = 6.5f * unitScale

  if (theme == WorldTheme.RAINBOW || theme == WorldTheme.PLAYGROUND) {
    val rainbowColors =
      listOf(
        Color(0xFFFF595E),
        Color(0xFFFF924C),
        Color(0xFFFFCA3A),
        Color(0xFF8AC926),
        Color(0xFF1982C4),
        Color(0xFF6A4C93),
      )
    val arcCenter = Offset(size.width * 0.5f, size.height * 0.72f)
    val alpha = if (theme == WorldTheme.RAINBOW) 0.58f else 0.30f
    rainbowColors.forEachIndexed { idx, color ->
      val r = size.height * (0.58f - idx * 0.032f)
      drawArc(
        color = color.copy(alpha = alpha),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(arcCenter.x - r, arcCenter.y - r),
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = 3.2f * unitScale),
      )
    }
  }

  if (theme == WorldTheme.FANTASY) {
    for (i in 0 until 14) {
      val sx = ((i * 19.7f) % visibleWorldWidth) * unitScale
      val sy = (7f + (i * 11) % 30) * unitScale
      val pulse = (0.5f + 0.5f * sin(t * 3f + i)) * 1.1f * unitScale
      drawCircle(Color(0xFFFFF3B0).copy(alpha = 0.8f), radius = pulse, center = Offset(sx, sy))
    }
  }

  rotate(degrees = t * 14f, pivot = Offset(sunX, sunY)) {
    for (i in 0 until 8) {
      val angle = (i * 45f) * (PI / 180.0)
      val x1 = sunX + cos(angle).toFloat() * sunRadius * 1.2f
      val y1 = sunY + sin(angle).toFloat() * sunRadius * 1.2f
      val x2 = sunX + cos(angle).toFloat() * sunRadius * 1.65f
      val y2 = sunY + sin(angle).toFloat() * sunRadius * 1.65f
      drawLine(
        color = theme.sunOrMoonColor.copy(alpha = 0.65f),
        start = Offset(x1, y1),
        end = Offset(x2, y2),
        strokeWidth = 1.2f * unitScale,
        cap = StrokeCap.Round,
      )
    }
  }
  drawCircle(color = theme.sunOrMoonColor, radius = sunRadius, center = Offset(sunX, sunY))
  drawCircle(Color(0xFF4B3832), radius = 0.6f * unitScale, center = Offset(sunX - 1.8f * unitScale, sunY - 0.8f * unitScale))
  drawCircle(Color(0xFF4B3832), radius = 0.6f * unitScale, center = Offset(sunX + 1.8f * unitScale, sunY - 0.8f * unitScale))
  drawArc(
    color = Color(0xFF4B3832),
    startAngle = 15f,
    sweepAngle = 150f,
    useCenter = false,
    topLeft = Offset(sunX - 1.8f * unitScale, sunY - 0.2f * unitScale),
    size = Size(3.6f * unitScale, 2.2f * unitScale),
    style = Stroke(width = 0.55f * unitScale, cap = StrokeCap.Round),
  )
}

private fun DrawScope.drawClouds(
  camX: Float,
  t: Float,
  unitScale: Float,
  visibleWorldWidth: Float,
) {
  val span = visibleWorldWidth + 45f
  for (i in 0 until 6) {
    val worldCloudX = ((i * 29f - camX * 0.14f - t * 1.6f) % span + span) % span - 20f
    val cx = worldCloudX * unitScale
    val cy = (12f + (i % 3) * 8.5f) * unitScale
    val r = (3.6f + (i % 2) * 1.1f) * unitScale
    val cColor = Color.White.copy(alpha = 0.88f)
    drawCircle(cColor, r, Offset(cx, cy))
    drawCircle(cColor, r * 0.8f, Offset(cx - r * 0.85f, cy + r * 0.25f))
    drawCircle(cColor, r * 0.82f, Offset(cx + r * 0.85f, cy + r * 0.22f))
  }
}

private fun DrawScope.drawHills(
  color: Color,
  parallaxX: Float,
  baseY: Float,
  amp: Float,
  period: Float,
  unitScale: Float,
  visibleWorldWidth: Float,
) {
  val path = Path()
  path.moveTo(0f, size.height)
  var wx = -4f
  while (wx <= visibleWorldWidth + 6f) {
    val wy = baseY - abs(sin((wx + parallaxX) / period * PI.toFloat())) * amp
    path.lineTo(wx * unitScale, wy * unitScale)
    wx += 4f
  }
  path.lineTo(size.width + 10f, size.height)
  path.close()
  drawPath(path, color = color)
}

private fun DrawScope.drawSceneryProp(
  theme: WorldTheme,
  prop: SceneryProp,
  camX: Float,
  unitScale: Float,
  t: Float,
) {
  val px = (prop.x - camX) * unitScale
  val py = prop.y * unitScale
  val s = prop.scale * unitScale

  when (theme) {
    WorldTheme.JUNGLE -> {
      drawLine(
        color = Color(0xFF7F4F24),
        start = Offset(px, py),
        end = Offset(px + 1.5f * s, py - 14f * s),
        strokeWidth = 2.2f * s,
        cap = StrokeCap.Round,
      )
      val sway = sin(t * 2.2f + prop.x) * 1.0f * s
      for (a in -2..2) {
        drawOval(
          color = Color(0xFF2DC653),
          topLeft = Offset(px + 1.5f * s + a * 2.4f * s - 3f * s + sway, py - 17f * s),
          size = Size(6f * s, 2.8f * s),
        )
      }
    }
    WorldTheme.VILLAGE -> {
      drawRect(
        color = Color(0xFFFFF1E6),
        topLeft = Offset(px - 6f * s, py - 10f * s),
        size = Size(12f * s, 10f * s),
      )
      val roof =
        Path().apply {
          moveTo(px - 7.5f * s, py - 10f * s)
          lineTo(px, py - 16.5f * s)
          lineTo(px + 7.5f * s, py - 10f * s)
          close()
        }
      drawPath(roof, color = Color(0xFFE76F51))
      drawRoundRect(
        color = Color(0xFF8D5524),
        topLeft = Offset(px - 1.5f * s, py - 5f * s),
        size = Size(3f * s, 5f * s),
        cornerRadius = CornerRadius(1.2f * s, 1.2f * s),
      )
    }
    WorldTheme.PLAYGROUND -> {
      if (prop.variant % 2 == 0) {
        // Colorful playground slide
        drawLine(
          color = Color(0xFF3B82F6),
          start = Offset(px - 4f * s, py),
          end = Offset(px - 4f * s, py - 11f * s),
          strokeWidth = 1.4f * s,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = Color(0xFFEF4444),
          start = Offset(px - 4f * s, py - 10f * s),
          end = Offset(px + 6f * s, py - 1f * s),
          strokeWidth = 2.0f * s,
          cap = StrokeCap.Round,
        )
      } else {
        // Spinning colorful pinwheel!
        drawLine(
          color = Color(0xFF64748B),
          start = Offset(px, py),
          end = Offset(px, py - 12f * s),
          strokeWidth = 1.2f * s,
        )
        val wheelCenter = Offset(px, py - 12f * s)
        rotate(degrees = t * 90f, pivot = wheelCenter) {
          val bladeColors = listOf(Color(0xFFFF595E), Color(0xFFFFCA3A), Color(0xFF2ED573), Color(0xFF3B82F6))
          for (b in 0 until 4) {
            rotate(degrees = b * 90f, pivot = wheelCenter) {
              drawOval(
                color = bladeColors[b],
                topLeft = Offset(wheelCenter.x, wheelCenter.y - 1.4f * s),
                size = Size(4.2f * s, 2.8f * s),
              )
            }
          }
        }
        drawCircle(Color.White, radius = 1.1f * s, center = wheelCenter)
      }
    }
    WorldTheme.CANDY -> {
      drawLine(
        color = Color(0xFFFFFFFF),
        start = Offset(px, py),
        end = Offset(px, py - 11f * s),
        strokeWidth = 1.6f * s,
      )
      val candyColor = if (prop.variant % 2 == 0) Color(0xFFFF5D8F) else Color(0xFF00BBF9)
      drawCircle(candyColor, radius = 5.2f * s, center = Offset(px, py - 14f * s))
      drawCircle(Color.White.copy(alpha = 0.6f), radius = 3.0f * s, center = Offset(px, py - 14f * s), style = Stroke(0.9f * s))
    }
    WorldTheme.RAINBOW -> {
      val bob = sin(t * 2.5f + prop.x) * 1.5f * s
      drawLine(
        color = Color.White,
        start = Offset(px, py),
        end = Offset(px, py - 13f * s + bob),
        strokeWidth = 0.7f * s,
      )
      drawOval(
        color = Color(0xFFFFCA3A),
        topLeft = Offset(px - 3.6f * s, py - 20f * s + bob),
        size = Size(7.2f * s, 8.8f * s),
      )
    }
    WorldTheme.FANTASY -> {
      drawRoundRect(
        color = Color(0xFFF3E8FF),
        topLeft = Offset(px - 2.4f * s, py - 9f * s),
        size = Size(4.8f * s, 9f * s),
        cornerRadius = CornerRadius(2f * s, 2f * s),
      )
      drawArc(
        color = Color(0xFFFF70A6),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(px - 6.5f * s, py - 14f * s),
        size = Size(13f * s, 10f * s),
      )
      drawCircle(Color(0xFFFFF3B0), radius = 1.0f * s, center = Offset(px - 2f * s, py - 11.5f * s))
      drawCircle(Color(0xFFFFF3B0), radius = 0.8f * s, center = Offset(px + 2.5f * s, py - 10.5f * s))
    }
  }
}

private fun DrawScope.drawAmbientCritter(
  critter: AmbientCritter,
  camX: Float,
  unitScale: Float,
  t: Float,
) {
  val cx = (critter.x - camX) * unitScale
  val cy = (critter.y + sin(t * 3.5f + critter.phase) * 2.8f) * unitScale
  val flap = abs(sin(t * 14f + critter.phase)) * 1.4f * unitScale
  drawOval(
    color = critter.color,
    topLeft = Offset(cx - 1.5f * unitScale, cy - flap),
    size = Size(1.6f * unitScale, 1.1f * unitScale + flap),
  )
  drawOval(
    color = critter.color,
    topLeft = Offset(cx, cy - flap),
    size = Size(1.6f * unitScale, 1.1f * unitScale + flap),
  )
}

private fun DrawScope.drawPlatform(
  theme: WorldTheme,
  plat: PlatformSegment,
  camX: Float,
  unitScale: Float,
) {
  val left = (plat.x - camX) * unitScale
  val top = plat.y * unitScale
  val w = plat.width * unitScale
  val h = plat.height * unitScale

  when (plat.kind) {
    PlatformKind.SOLID_GROUND -> {
      drawRect(color = theme.groundSoilColor, topLeft = Offset(left, top), size = Size(w, h))
      drawRoundRect(
        color = theme.groundTopColor,
        topLeft = Offset(left, top),
        size = Size(w, 3.8f * unitScale),
        cornerRadius = CornerRadius(1.5f * unitScale, 1.5f * unitScale),
      )
    }
    PlatformKind.FLOATING, PlatformKind.BRIDGE -> {
      drawRoundRect(
        color = theme.platformColor,
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(2f * unitScale, 2f * unitScale),
      )
      drawRoundRect(
        color = theme.platformRimColor,
        topLeft = Offset(left, top),
        size = Size(w, 1.3f * unitScale),
        cornerRadius = CornerRadius(1.2f * unitScale, 1.2f * unitScale),
      )
    }
  }
}

private fun DrawScope.drawObstacle(
  obs: Obstacle,
  camX: Float,
  unitScale: Float,
  t: Float,
) {
  val left = (obs.x - camX) * unitScale
  val top = obs.y * unitScale
  val w = obs.width * unitScale
  val h = obs.height * unitScale

  if (obs.kind == ObstacleKind.BOUNCE_SPRING) {
    val squash = abs(sin(t * 6f)) * 0.4f * unitScale
    drawRoundRect(
      color = Color(0xFF475569),
      topLeft = Offset(left + w * 0.15f, top + h * 0.55f),
      size = Size(w * 0.7f, h * 0.45f),
      cornerRadius = CornerRadius(1f * unitScale, 1f * unitScale),
    )
    drawRoundRect(
      color = Color(0xFFFF595E),
      topLeft = Offset(left, top + squash),
      size = Size(w, h * 0.55f),
      cornerRadius = CornerRadius(1.6f * unitScale, 1.6f * unitScale),
    )
    drawRoundRect(
      color = Color(0xFFFFCA3A),
      topLeft = Offset(left + w * 0.15f, top + squash + 0.4f * unitScale),
      size = Size(w * 0.7f, 0.8f * unitScale),
      cornerRadius = CornerRadius(0.5f * unitScale, 0.5f * unitScale),
    )
    return
  }

  when (obs.kind) {
    ObstacleKind.ROLLING_LOG -> {
      val r = w * 0.5f
      val center = Offset(left + r, top + h - r)
      rotate(degrees = t * 180f, pivot = center) {
        drawCircle(Color(0xFF8D5524), radius = r, center = center)
        drawCircle(Color(0xFFC68642), radius = r * 0.65f, center = center)
        drawCircle(Color(0xFF5C3A21), radius = r * 0.25f, center = center)
      }
    }
    ObstacleKind.CANDY_BARRIER -> {
      drawRoundRect(
        color = Color(0xFFFF4D6D),
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(2.2f * unitScale, 2.2f * unitScale),
      )
      drawLine(
        color = Color.White,
        start = Offset(left + w * 0.2f, top + 0.8f * unitScale),
        end = Offset(left + w * 0.8f, top + h - 0.8f * unitScale),
        strokeWidth = 1.2f * unitScale,
        cap = StrokeCap.Round,
      )
    }
    ObstacleKind.CRYSTAL_SPIRE -> {
      val path =
        Path().apply {
          moveTo(left + w * 0.5f, top)
          lineTo(left + w, top + h)
          lineTo(left, top + h)
          close()
        }
      drawPath(path, color = Color(0xFF9D4EDD))
      drawPath(path, color = Color(0xFFE0AAFF), style = Stroke(width = 0.6f * unitScale))
    }
    else -> {
      drawOval(Color(0xFFE63946), topLeft = Offset(left, top + h * 0.2f), size = Size(w, h * 0.8f))
      drawCircle(Color(0xFFFF6B6B), radius = w * 0.3f, center = Offset(left + w * 0.5f, top + h * 0.28f))
    }
  }

  val eyeY = top + h * 0.45f
  drawCircle(Color.White, radius = 0.75f * unitScale, center = Offset(left + w * 0.35f, eyeY))
  drawCircle(Color.White, radius = 0.75f * unitScale, center = Offset(left + w * 0.65f, eyeY))
  drawCircle(Color(0xFF1F2937), radius = 0.38f * unitScale, center = Offset(left + w * 0.35f, eyeY))
  drawCircle(Color(0xFF1F2937), radius = 0.38f * unitScale, center = Offset(left + w * 0.65f, eyeY))
}

private fun DrawScope.drawCollectible(
  col: Collectible,
  camX: Float,
  unitScale: Float,
  t: Float,
) {
  val cx = (col.x - camX) * unitScale
  val bobY = (col.y + sin(t * 4.2f + col.bobPhase) * 1.0f) * unitScale

  when (col.kind) {
    CollectibleKind.COIN -> {
      val spinWidth = (0.35f + 0.65f * abs(cos(t * 4.5f + col.bobPhase))) * 3.2f * unitScale
      val h = 3.2f * unitScale
      drawOval(
        color = Color(0xFFFFD43B),
        topLeft = Offset(cx - spinWidth * 0.5f, bobY - h * 0.5f),
        size = Size(spinWidth, h),
      )
      drawOval(
        color = Color(0xFFFF922B),
        topLeft = Offset(cx - spinWidth * 0.5f, bobY - h * 0.5f),
        size = Size(spinWidth, h),
        style = Stroke(width = 0.45f * unitScale),
      )
    }
    CollectibleKind.STAR -> {
      drawStar(Offset(cx, bobY), outerR = 2.2f * unitScale, innerR = 1.0f * unitScale, Color(0xFFFFD43B))
    }
    CollectibleKind.FRUIT -> {
      drawCircle(Color(0xFFFF4D6D), radius = 1.6f * unitScale, center = Offset(cx, bobY))
      drawOval(
        color = Color(0xFF2ED573),
        topLeft = Offset(cx - 0.3f * unitScale, bobY - 2.5f * unitScale),
        size = Size(1.4f * unitScale, 0.9f * unitScale),
      )
    }
    CollectibleKind.GEM -> {
      val r = 1.8f * unitScale
      val diamond =
        Path().apply {
          moveTo(cx, bobY - r)
          lineTo(cx + r, bobY)
          lineTo(cx, bobY + r)
          lineTo(cx - r, bobY)
          close()
        }
      drawPath(diamond, color = Color(0xFF00BBF9))
      drawPath(diamond, color = Color.White, style = Stroke(width = 0.45f * unitScale))
    }
  }
}

private fun DrawScope.drawStar(center: Offset, outerR: Float, innerR: Float, color: Color) {
  val path = Path()
  for (i in 0 until 10) {
    val r = if (i % 2 == 0) outerR else innerR
    val angle = (i * 36.0 - 90.0) * (PI / 180.0)
    val x = center.x + cos(angle).toFloat() * r
    val y = center.y + sin(angle).toFloat() * r
    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
  }
  path.close()
  drawPath(path, color = color)
}

private fun DrawScope.drawGoalGate(
  gate: GoalGate,
  camX: Float,
  unitScale: Float,
  t: Float,
) {
  val gx = (gate.x - camX) * unitScale
  val gy = gate.y * unitScale

  drawRoundRect(
    color = Color(0xFFFFD43B),
    topLeft = Offset(gx - 5.5f * unitScale, gy - 17f * unitScale),
    size = Size(2.0f * unitScale, 17f * unitScale),
    cornerRadius = CornerRadius(1f * unitScale, 1f * unitScale),
  )
  drawRoundRect(
    color = Color(0xFFFFD43B),
    topLeft = Offset(gx + 3.5f * unitScale, gy - 17f * unitScale),
    size = Size(2.0f * unitScale, 17f * unitScale),
    cornerRadius = CornerRadius(1f * unitScale, 1f * unitScale),
  )
  drawArc(
    color = Color(0xFFFF5D8F),
    startAngle = 180f,
    sweepAngle = 180f,
    useCenter = false,
    topLeft = Offset(gx - 5.5f * unitScale, gy - 22f * unitScale),
    size = Size(11f * unitScale, 10f * unitScale),
    style = Stroke(width = 2.2f * unitScale, cap = StrokeCap.Round),
  )
  val wave = sin(t * 7f) * 1.0f * unitScale
  drawStar(Offset(gx, gy - 24f * unitScale + wave * 0.4f), 2.2f * unitScale, 1.0f * unitScale, Color(0xFFFFD43B))
}

/**
 * Draws the 5 cute animal pals: Panda, Monkey, Elephant, Rabbit, and Lion!
 */
private fun DrawScope.drawCartoonAnimal(
  animal: AnimalState,
  camX: Float,
  unitScale: Float,
  t: Float,
  scaleFactor: Float,
) {
  val ax = (animal.x - camX) * unitScale
  val ay = animal.y * unitScale
  val s = unitScale * scaleFactor

  scale(
    scaleX = animal.squashX,
    scaleY = animal.squashY,
    pivot = Offset(ax, ay),
  ) {
    val legSwing = if (animal.isGrounded) sin(animal.runCycle) * 1.35f * s else 1.15f * s

    // Back & front legs
    drawOval(
      color = animal.type.accentColor,
      topLeft = Offset(ax - 1.9f * s + legSwing, ay - 1.7f * s),
      size = Size(1.6f * s, 1.7f * s),
    )
    drawOval(
      color = animal.type.accentColor,
      topLeft = Offset(ax + 0.3f * s - legSwing, ay - 1.7f * s),
      size = Size(1.6f * s, 1.7f * s),
    )

    // Tail by species
    when (animal.type) {
      AnimalType.MONKEY -> {
        val curl = sin(t * 7f + animal.x) * 0.8f * s
        drawArc(
          color = animal.type.bodyColor,
          startAngle = 90f,
          sweepAngle = 210f,
          useCenter = false,
          topLeft = Offset(ax - 5.2f * s, ay - 5.6f * s + curl),
          size = Size(3.2f * s, 3.2f * s),
          style = Stroke(width = 0.7f * s, cap = StrokeCap.Round),
        )
      }
      AnimalType.LION -> {
        drawLine(
          color = animal.type.bodyColor,
          start = Offset(ax - 2.3f * s, ay - 2.8f * s),
          end = Offset(ax - 4.2f * s, ay - 4.4f * s),
          strokeWidth = 0.65f * s,
          cap = StrokeCap.Round,
        )
        drawCircle(animal.type.accentColor, radius = 0.8f * s, center = Offset(ax - 4.4f * s, ay - 4.6f * s))
      }
      else -> {
        drawCircle(
          color = animal.type.bellyColor,
          radius = 1.2f * s,
          center = Offset(ax - 2.6f * s, ay - 2.8f * s),
        )
      }
    }

    // Chubby body
    drawOval(
      color = animal.type.bodyColor,
      topLeft = Offset(ax - 2.5f * s, ay - 4.7f * s),
      size = Size(5.0f * s, 3.8f * s),
    )
    drawOval(
      color = animal.type.bellyColor,
      topLeft = Offset(ax - 1.3f * s, ay - 4.0f * s),
      size = Size(3.0f * s, 2.5f * s),
    )

    // Lion fluffy orange mane behind head
    if (animal.type == AnimalType.LION) {
      for (m in 0 until 8) {
        val ang = m * 45.0 * (PI / 180.0)
        val mx = ax + 0.4f * s + cos(ang).toFloat() * 2.3f * s
        val my = ay - 5.2f * s + sin(ang).toFloat() * 2.3f * s
        drawCircle(animal.type.accentColor, radius = 1.15f * s, center = Offset(mx, my))
      }
    }

    // Ears by animal type
    when (animal.type) {
      AnimalType.RABBIT -> {
        drawOval(animal.type.bodyColor, Offset(ax - 1.4f * s, ay - 9.4f * s), Size(1.3f * s, 3.5f * s))
        drawOval(animal.type.accentColor, Offset(ax - 1.1f * s, ay - 8.9f * s), Size(0.7f * s, 2.4f * s))
        drawOval(animal.type.bodyColor, Offset(ax + 0.3f * s, ay - 9.4f * s), Size(1.3f * s, 3.5f * s))
        drawOval(animal.type.accentColor, Offset(ax + 0.6f * s, ay - 8.9f * s), Size(0.7f * s, 2.4f * s))
      }
      AnimalType.ELEPHANT -> {
        // Big floppy elephant ears
        drawOval(
          color = animal.type.accentColor,
          topLeft = Offset(ax - 2.9f * s, ay - 7.1f * s),
          size = Size(2.5f * s, 3.3f * s),
        )
        drawOval(
          color = Color(0xFFFBCFE8),
          topLeft = Offset(ax - 2.3f * s, ay - 6.5f * s),
          size = Size(1.5f * s, 2.1f * s),
        )
      }
      AnimalType.MONKEY -> {
        drawCircle(animal.type.bodyColor, radius = 1.15f * s, center = Offset(ax - 1.6f * s, ay - 6.0f * s))
        drawCircle(animal.type.bellyColor, radius = 0.7f * s, center = Offset(ax - 1.6f * s, ay - 6.0f * s))
        drawCircle(animal.type.bodyColor, radius = 1.15f * s, center = Offset(ax + 2.0f * s, ay - 6.0f * s))
        drawCircle(animal.type.bellyColor, radius = 0.7f * s, center = Offset(ax + 2.0f * s, ay - 6.0f * s))
      }
      AnimalType.PANDA -> {
        drawCircle(animal.type.accentColor, radius = 1.1f * s, center = Offset(ax - 1.5f * s, ay - 6.8f * s))
        drawCircle(animal.type.accentColor, radius = 1.1f * s, center = Offset(ax + 1.6f * s, ay - 6.8f * s))
      }
      AnimalType.LION -> {
        drawCircle(animal.type.bodyColor, radius = 0.9f * s, center = Offset(ax - 1.4f * s, ay - 7.0f * s))
        drawCircle(animal.type.bodyColor, radius = 0.9f * s, center = Offset(ax + 1.7f * s, ay - 7.0f * s))
      }
    }

    // Head
    drawCircle(
      color = animal.type.bodyColor,
      radius = 2.4f * s,
      center = Offset(ax + 0.4f * s, ay - 5.2f * s),
    )

    // Monkey tan face mask
    if (animal.type == AnimalType.MONKEY) {
      drawCircle(
        color = animal.type.bellyColor,
        radius = 1.6f * s,
        center = Offset(ax + 0.9f * s, ay - 5.0f * s),
      )
    }

    // Panda eye patch
    if (animal.type == AnimalType.PANDA) {
      drawCircle(Color(0xFF1F2937), radius = 0.8f * s, center = Offset(ax + 1.2f * s, ay - 5.4f * s))
    }

    // Blinking expressive eye
    val isBlinking = ((t + animal.type.ordinal * 0.7f) % 3.4f) > 3.22f
    if (isBlinking || animal.happyTimer > 0f) {
      drawArc(
        color = Color(0xFF1F2937),
        startAngle = 190f,
        sweepAngle = 160f,
        useCenter = false,
        topLeft = Offset(ax + 0.7f * s, ay - 5.8f * s),
        size = Size(1.1f * s, 0.9f * s),
        style = Stroke(width = 0.4f * s, cap = StrokeCap.Round),
      )
    } else {
      drawCircle(Color(0xFF1F2937), radius = 0.48f * s, center = Offset(ax + 1.3f * s, ay - 5.5f * s))
      drawCircle(Color.White, radius = 0.18f * s, center = Offset(ax + 1.45f * s, ay - 5.65f * s))
    }

    // Elephant trunk OR cute nose + rosy cheek
    if (animal.type == AnimalType.ELEPHANT) {
      val trunkWiggle = sin(t * 7f + animal.x) * 0.5f * s
      drawArc(
        color = animal.type.bodyColor,
        startAngle = 270f,
        sweepAngle = 155f,
        useCenter = false,
        topLeft = Offset(ax + 1.8f * s, ay - 5.6f * s + trunkWiggle * 0.4f),
        size = Size(2.4f * s, 2.6f * s),
        style = Stroke(width = 0.95f * s, cap = StrokeCap.Round),
      )
    } else {
      drawCircle(Color(0xFFFF8FAB).copy(alpha = 0.7f), radius = 0.55f * s, center = Offset(ax + 0.5f * s, ay - 4.6f * s))
      val noseColor = if (animal.type == AnimalType.LION) Color(0xFF9A3412) else Color(0xFFFB7185)
      drawCircle(noseColor, radius = 0.42f * s, center = Offset(ax + 2.3f * s, ay - 4.9f * s))
    }
  }
}

private fun DrawScope.drawParticle(p: Particle, camX: Float, unitScale: Float) {
  val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
  val px = (p.x - camX) * unitScale
  val py = p.y * unitScale
  drawCircle(
    color = p.color.copy(alpha = alpha),
    radius = p.size * unitScale,
    center = Offset(px, py),
  )
}

private fun DrawScope.drawFloatingPopup(
  pop: FloatingPopup,
  camX: Float,
  unitScale: Float,
  textMeasurer: TextMeasurer,
) {
  val px = (pop.x - camX) * unitScale
  val py = pop.y * unitScale
  val style =
    TextStyle(
      fontFamily = FredokaFontFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 15.sp,
      color = pop.color,
    )
  val layout = textMeasurer.measure(pop.text, style = style)
  drawText(
    textLayoutResult = layout,
    topLeft = Offset(px - layout.size.width / 2f, py - layout.size.height / 2f),
  )
}
