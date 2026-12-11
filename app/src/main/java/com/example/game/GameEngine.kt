package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.audio.SoundEffect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure simulation engine for Fun Kids World.
 * Steers the 2D animated little boy and his animal friends (Panda, Monkey, Elephant, Rabbit, Lion)
 * across endless worlds with automatic play, funny animal interactions, dancing, and auto-recovery.
 */
class GameEngine(
  private val random: Random = Random.Default,
  private val onSoundEffect: (SoundEffect) -> Unit = {},
  private val onWorldChanged: (WorldTheme) -> Unit = {},
) {
  companion object {
    const val GRAVITY = 115f
    const val BASE_RUN_SPEED = 24.5f
    const val JUMP_VY = -47.5f
    const val DOUBLE_JUMP_VY = -43.5f
    const val SPRING_VY = -73f
    const val HERO_HALF_WIDTH = 2.4f
    const val HERO_HEIGHT = 5.6f
    const val LOADING_DURATION_SEC = 1.25f
    const val LEVEL_CLEAR_DURATION_SEC = 1.85f
    const val RECOVERY_DURATION_SEC = 0.85f
    const val STUCK_TIMEOUT_SEC = 1.1f
  }

  private var currentLevel: LevelData = LevelGenerator.generateLevel(1, null, random)
  private var snapshot = createInitialSnapshot(currentLevel)

  private var phaseTimer = 0f
  private var progressAnchorX = 0f
  private var stuckTimer = 0f
  private var cheerIntervalTimer = 0f
  private var manualJumpQueued = false
  private val trailHistory = ArrayDeque<TrailSample>(96)

  init {
    onWorldChanged(currentLevel.worldTheme)
  }

  fun getSnapshot(): GameSnapshot = snapshot

  fun setSettings(
    autoPlay: Boolean,
    musicEnabled: Boolean,
    sfxEnabled: Boolean,
    musicVolume: Float,
    fullScreen: Boolean,
    trackTitle: String = snapshot.currentTrackTitle,
  ) {
    snapshot =
      snapshot.copy(
        autoPlayEnabled = autoPlay,
        musicEnabled = musicEnabled,
        sfxEnabled = sfxEnabled,
        musicVolume = musicVolume.coerceIn(0f, 1f),
        fullScreenEnabled = fullScreen,
        currentTrackTitle = trackTitle,
      )
  }

  fun queueManualJump() {
    manualJumpQueued = true
  }

  fun step(rawDt: Float): GameSnapshot {
    val dt = rawDt.coerceIn(0.001f, 0.05f)
    val nextTime = snapshot.timeSeconds + dt

    return try {
      when (snapshot.phase) {
        GamePhase.LOADING -> stepLoading(dt, nextTime)
        GamePhase.PLAYING -> stepPlaying(dt, nextTime)
        GamePhase.LEVEL_CLEAR -> stepLevelClear(dt, nextTime)
        GamePhase.RECOVERING -> stepRecovering(dt, nextTime)
      }
    } catch (_: Throwable) {
      restartCurrentLevel(nextTime, banner = "BACK ON TRACK!")
      snapshot
    }
  }

  private fun stepLoading(dt: Float, nextTime: Float): GameSnapshot {
    phaseTimer += dt
    val progress = (phaseTimer / LOADING_DURATION_SEC).coerceIn(0f, 1f)
    if (progress >= 1f) {
      phaseTimer = 0f
      snapshot =
        snapshot.copy(
          phase = GamePhase.PLAYING,
          loadingProgress = 1f,
          timeSeconds = nextTime,
          boy = snapshot.boy.copy(expression = BoyExpression.WAVE, waveTimer = 1.1f, expressionTimer = 1.1f),
          statusBanner = "${currentLevel.worldTheme.displayName.uppercase()} • LEVEL ${currentLevel.levelNumber}",
        )
    } else {
      snapshot = snapshot.copy(loadingProgress = progress, timeSeconds = nextTime)
    }
    return snapshot
  }

  private fun stepLevelClear(dt: Float, nextTime: Float): GameSnapshot {
    phaseTimer += dt
    val updatedParticles = updateParticles(snapshot.particles, dt)
    val updatedPopups = updatePopups(snapshot.popups, dt)

    // Celebratory jumping & waving dance for the boy and his animal buddies!
    val boyDanceOffset = abs(sin(nextTime * 11f)) * 4.8f
    val boy =
      snapshot.boy.copy(
        y = currentLevel.goalGate.y - boyDanceOffset,
        runCycle = snapshot.boy.runCycle + dt * 16f,
        expression = BoyExpression.DANCE,
        expressionTimer = 0.5f,
        waveTimer = 0.5f,
      )
    val buddy1 =
      snapshot.buddyOne.copy(
        y = currentLevel.goalGate.y - abs(sin(nextTime * 11f + 1.1f)) * 4f,
        runCycle = snapshot.buddyOne.runCycle + dt * 16f,
        happyTimer = 1f,
      )
    val buddy2 =
      snapshot.buddyTwo.copy(
        y = currentLevel.goalGate.y - abs(sin(nextTime * 11f + 2.2f)) * 4f,
        runCycle = snapshot.buddyTwo.runCycle + dt * 16f,
        happyTimer = 1f,
      )

    if (phaseTimer >= LEVEL_CLEAR_DURATION_SEC) {
      val nextNum = currentLevel.levelNumber + 1
      currentLevel = LevelGenerator.generateLevel(nextNum, currentLevel.worldTheme, random)
      onWorldChanged(currentLevel.worldTheme)
      onSoundEffect(SoundEffect.WORLD_CHANGE)
      phaseTimer = 0f
      progressAnchorX = 14f
      stuckTimer = 0f
      cheerIntervalTimer = 0f
      trailHistory.clear()
      snapshot =
        createInitialSnapshot(currentLevel).copy(
          phase = GamePhase.PLAYING,
          loadingProgress = 1f,
          score = snapshot.score,
          coinsCollected = snapshot.coinsCollected,
          animalPlayCount = snapshot.animalPlayCount,
          autoPlayEnabled = snapshot.autoPlayEnabled,
          musicEnabled = snapshot.musicEnabled,
          sfxEnabled = snapshot.sfxEnabled,
          musicVolume = snapshot.musicVolume,
          fullScreenEnabled = snapshot.fullScreenEnabled,
          currentTrackTitle = snapshot.currentTrackTitle,
          statusBanner = "${currentLevel.worldTheme.displayName.uppercase()} • LEVEL $nextNum",
          timeSeconds = nextTime,
        )
    } else {
      snapshot =
        snapshot.copy(
          boy = boy,
          buddyOne = buddy1,
          buddyTwo = buddy2,
          particles = updatedParticles,
          popups = updatedPopups,
          timeSeconds = nextTime,
        )
    }
    return snapshot
  }

  private fun stepRecovering(dt: Float, nextTime: Float): GameSnapshot {
    phaseTimer += dt
    val updatedParticles = updateParticles(snapshot.particles, dt)
    val updatedPopups = updatePopups(snapshot.popups, dt)

    val floatBoy =
      snapshot.boy.copy(
        y = (snapshot.boy.y - dt * 18f).coerceAtLeast(35f),
        squashX = 1.05f,
        squashY = 0.95f,
        expression = BoyExpression.SURPRISE,
        expressionTimer = 0.5f,
      )

    if (phaseTimer >= RECOVERY_DURATION_SEC) {
      restartCurrentLevel(nextTime, banner = "BOING! TRYING AGAIN!")
    } else {
      snapshot =
        snapshot.copy(
          boy = floatBoy,
          particles = updatedParticles,
          popups = updatedPopups,
          timeSeconds = nextTime,
        )
    }
    return snapshot
  }

  private fun stepPlaying(dt: Float, nextTime: Float): GameSnapshot {
    var boy = snapshot.boy
    val particles = updateParticles(snapshot.particles, dt).toMutableList()
    val popups = updatePopups(snapshot.popups, dt).toMutableList()

    // Update patrolling obstacles (e.g., rolling logs)
    val obstacles =
      snapshot.obstacles.map { obs ->
        if (obs.patrolRange > 0f) {
          val offset = sin(nextTime * obs.patrolSpeed) * obs.patrolRange
          obs.copy(x = obs.baseX + offset)
        } else {
          obs
        }
      }

    // Decide jump/speed via AI or manual input
    var desiredSpeedMult = 1.0f
    var wantsJump = false
    var airFlutter = false

    if (snapshot.autoPlayEnabled) {
      val decision = AutoPlayAi.decide(boy, snapshot.platforms, obstacles, snapshot.collectibles)
      wantsJump = decision.shouldJump
      desiredSpeedMult = decision.speedMultiplier
      airFlutter = decision.airFlutter
    } else {
      desiredSpeedMult = 0.92f
    }

    if (manualJumpQueued) {
      wantsJump = true
      manualJumpQueued = false
    }

    // Apply jump if requested
    if (wantsJump) {
      if (boy.isGrounded) {
        boy =
          boy.copy(
            vy = JUMP_VY,
            isGrounded = false,
            jumpsRemaining = 1,
            squashX = 0.80f,
            squashY = 1.24f,
            expression = BoyExpression.LAUGH,
            expressionTimer = 0.5f,
          )
        onSoundEffect(SoundEffect.JUMP)
        spawnDust(particles, boy.x, boy.y, Color(0xFFFFFFFF))
      } else if (boy.jumpsRemaining > 0) {
        boy =
          boy.copy(
            vy = DOUBLE_JUMP_VY,
            jumpsRemaining = 0,
            squashX = 0.84f,
            squashY = 1.20f,
            expression = BoyExpression.WAVE,
            expressionTimer = 0.5f,
            waveTimer = 0.5f,
          )
        onSoundEffect(SoundEffect.DOUBLE_JUMP)
        spawnSparkles(particles, boy.x, boy.y - 2f, Color(0xFFFFE066), 5)
      }
    }

    // Integrate physics
    val prevY = boy.y
    val vx = BASE_RUN_SPEED * desiredSpeedMult
    val gravityScale = if (airFlutter && boy.vy > 0f) 0.25f else 1.0f
    var vy = (boy.vy + GRAVITY * gravityScale * dt).let {
      if (airFlutter && it > 12f) 12f else it
    }
    val nextX = (boy.x + vx * dt).coerceAtLeast(2f)
    var nextY = boy.y + vy * dt
    var grounded = false
    var jumpsLeft = boy.jumpsRemaining

    for (plat in snapshot.platforms) {
      val withinX =
        nextX + HERO_HALF_WIDTH * 0.6f >= plat.x &&
          nextX - HERO_HALF_WIDTH * 0.6f <= plat.x + plat.width
      if (withinX && vy >= 0f && prevY <= plat.y + 2.2f && nextY >= plat.y) {
        if (!boy.isGrounded && vy > 18f) {
          boy = boy.copy(squashX = 1.22f, squashY = 0.80f)
          spawnDust(particles, nextX, plat.y, Color(0xFFFFFFFF))
        }
        nextY = plat.y
        vy = 0f
        grounded = true
        jumpsLeft = 2
        break
      }
    }

    val relaxSquashX = boy.squashX + (1f - boy.squashX) * (dt * 12f).coerceAtMost(1f)
    val relaxSquashY = boy.squashY + (1f - boy.squashY) * (dt * 12f).coerceAtMost(1f)

    val prevStepBeat = (boy.runCycle / PI.toFloat()).toInt()
    val nextRunCycle = boy.runCycle + dt * (if (grounded) 14f else 6f)
    val nextStepBeat = (nextRunCycle / PI.toFloat()).toInt()
    if (grounded && nextStepBeat > prevStepBeat) {
      onSoundEffect(SoundEffect.STEP)
    }

    // Periodic cheerful wave/laugh while adventuring with animal pals
    cheerIntervalTimer += dt
    var nextExprTimer = (boy.expressionTimer - dt).coerceAtLeast(0f)
    var nextWaveTimer = (boy.waveTimer - dt).coerceAtLeast(0f)
    var nextExpr = if (nextExprTimer <= 0f) BoyExpression.SMILE else boy.expression
    if (cheerIntervalTimer >= 4.5f && grounded) {
      cheerIntervalTimer = 0f
      nextExpr = if (random.nextBoolean()) BoyExpression.WAVE else BoyExpression.LAUGH
      nextExprTimer = 0.9f
      nextWaveTimer = 0.9f
      popups.add(FloatingPopup(nextX, nextY - 9.5f, "WHEEE!", Color(0xFF2563EB), 0.7f))
    }

    boy =
      boy.copy(
        x = nextX,
        y = nextY,
        vx = vx,
        vy = vy,
        isGrounded = grounded,
        jumpsRemaining = jumpsLeft,
        runCycle = nextRunCycle,
        squashX = relaxSquashX,
        squashY = relaxSquashY,
        expression = nextExpr,
        expressionTimer = nextExprTimer,
        waveTimer = nextWaveTimer,
        rescueTimer = (boy.rescueTimer - dt).coerceAtLeast(0f),
      )

    // Obstacle interactions (bounce springs vs hazards)
    var hitHazard = false
    for (obs in obstacles) {
      val overlapX =
        boy.x + HERO_HALF_WIDTH * 0.58f > obs.x + 0.3f &&
          boy.x - HERO_HALF_WIDTH * 0.58f < obs.x + obs.width - 0.3f
      val overlapY = boy.y > obs.y + 0.8f && (boy.y - HERO_HEIGHT) < obs.y + obs.height

      if (overlapX && overlapY) {
        if (obs.kind == ObstacleKind.BOUNCE_SPRING) {
          boy =
            boy.copy(
              y = obs.y,
              vy = SPRING_VY,
              isGrounded = false,
              jumpsRemaining = 1,
              squashX = 0.75f,
              squashY = 1.32f,
              expression = BoyExpression.LAUGH,
              expressionTimer = 0.85f,
            )
          onSoundEffect(SoundEffect.SPRING)
          spawnSparkles(particles, obs.x + obs.width * 0.5f, obs.y, Color(0xFFFFD43B), 8)
          popups.add(FloatingPopup(boy.x, boy.y - 8f, "BOING! HAHA!", Color(0xFFFF922B), 0.75f))
        } else {
          hitHazard = true
          break
        }
      }
    }

    // Pitfall or hazard auto-recovery
    if (hitHazard || boy.y > LevelGenerator.WORLD_HEIGHT + 6f) {
      onSoundEffect(SoundEffect.OOPS)
      spawnSparkles(particles, boy.x, boy.y.coerceAtMost(90f), Color(0xFFFF6B6B), 10)
      popups.add(
        FloatingPopup(
          boy.x,
          boy.y.coerceAtMost(80f) - 7f,
          "WHOOPS! RESCUE!",
          Color(0xFFFF5D8F),
          0.85f,
        )
      )
      phaseTimer = 0f
      snapshot =
        snapshot.copy(
          phase = GamePhase.RECOVERING,
          boy = boy.copy(expression = BoyExpression.SURPRISE, expressionTimer = 0.85f),
          obstacles = obstacles,
          particles = particles,
          popups = popups,
          statusBanner = "AUTO RECOVERY • RESTARTING…",
          timeSeconds = nextTime,
        )
      return snapshot
    }

    // Stuck detection & Rocket Rescue auto-recovery
    if (boy.x > progressAnchorX + 1.5f) {
      progressAnchorX = boy.x
      stuckTimer = 0f
    } else {
      stuckTimer += dt
      if (stuckTimer >= STUCK_TIMEOUT_SEC) {
        stuckTimer = 0f
        progressAnchorX = boy.x
        boy =
          boy.copy(
            x = boy.x + 5.5f,
            vy = -54f,
            isGrounded = false,
            jumpsRemaining = 1,
            rescueTimer = 0.9f,
            expression = BoyExpression.WAVE,
            expressionTimer = 0.9f,
            waveTimer = 0.9f,
          )
        onSoundEffect(SoundEffect.RESCUE)
        spawnSparkles(particles, boy.x, boy.y - 2f, Color(0xFF38BDF8), 12)
        popups.add(FloatingPopup(boy.x, boy.y - 8f, "ROCKET RESCUE!", Color(0xFF0EA5E9), 0.9f))
      }
    }

    // Funny interactions with friendly Panda, Monkey, Elephant, Rabbit, and Lion NPCs
    var addedPlayInteractions = 0
    var interactionScore = 0
    val updatedNpcs =
      snapshot.friendNpcs.map { npc ->
        val nextCheer = (npc.cheerTimer - dt).coerceAtLeast(0f)
        if (!npc.interacted && abs(boy.x - npc.x) < 6.2f && abs(boy.y - npc.y) < 10f) {
          addedPlayInteractions += 1
          interactionScore += 40
          onSoundEffect(SoundEffect.REWARD)
          val (msg, burstColor, kind) =
            when (npc.type) {
              AnimalType.PANDA -> Triple("HI PANDA! 😄", Color(0xFF2ED573), ParticleKind.HEART)
              AnimalType.MONKEY -> Triple("HAHA! MONKEY!", Color(0xFFFF922B), ParticleKind.SPARKLE)
              AnimalType.ELEPHANT -> Triple("SPLASH! 💦", Color(0xFF38BDF8), ParticleKind.SPARKLE)
              AnimalType.RABBIT -> Triple("BOING RABBIT!", Color(0xFFFF5D8F), ParticleKind.HEART)
              AnimalType.LION -> Triple("ROAR! 😂", Color(0xFFFBBF24), ParticleKind.SPARKLE)
            }
          spawnInteractionBurst(particles, npc.x, npc.y - 5f, burstColor, kind)
          popups.add(FloatingPopup(npc.x, npc.y - 10f, msg, burstColor, 0.95f))
          boy =
            boy.copy(
              expression = if (addedPlayInteractions % 2 == 0) BoyExpression.WAVE else BoyExpression.LAUGH,
              expressionTimer = 1.0f,
              waveTimer = 1.0f,
            )
          npc.copy(interacted = true, cheerTimer = 1.5f)
        } else {
          npc.copy(cheerTimer = nextCheer)
        }
      }

    // Collect coins, stars, fruits, and gems
    var addedScore = interactionScore
    var addedCoins = 0
    val updatedCollectibles =
      snapshot.collectibles.map { col ->
        if (!col.collected) {
          val dx = abs(boy.x - col.x)
          val dy = abs((boy.y - HERO_HEIGHT * 0.5f) - col.y)
          if (dx < 3.6f && dy < 4.2f) {
            addedCoins += 1
            val pts =
              when (col.kind) {
                CollectibleKind.COIN -> 10
                CollectibleKind.FRUIT -> 25
                CollectibleKind.STAR -> 50
                CollectibleKind.GEM -> 100
              }
            addedScore += pts
            onSoundEffect(
              if (col.kind == CollectibleKind.COIN) SoundEffect.COIN else SoundEffect.REWARD
            )
            val popColor =
              when (col.kind) {
                CollectibleKind.COIN -> Color(0xFFFFD43B)
                CollectibleKind.FRUIT -> Color(0xFF2ED573)
                CollectibleKind.STAR -> Color(0xFFFF922B)
                CollectibleKind.GEM -> Color(0xFF00BBF9)
              }
            spawnSparkles(particles, col.x, col.y, popColor, 6)
            popups.add(FloatingPopup(col.x, col.y - 3f, "+$pts", popColor, 0.7f))
            boy = boy.copy(expression = BoyExpression.LAUGH, expressionTimer = 0.45f)
            col.copy(collected = true)
          } else {
            col
          }
        } else {
          col
        }
      }

    // Record boy trail for adorable trailing animal buddies
    trailHistory.addLast(
      TrailSample(
        x = boy.x,
        y = boy.y,
        vy = boy.vy,
        isGrounded = boy.isGrounded,
        runCycle = boy.runCycle,
      )
    )
    while (trailHistory.size > 60) {
      trailHistory.removeFirst()
    }

    val buddyOneSample =
      trailHistory.elementAtOrNull((trailHistory.size - 14).coerceAtLeast(0))
        ?: TrailSample(boy.x - 6.0f, boy.y, 0f, true, boy.runCycle)
    val buddyTwoSample =
      trailHistory.elementAtOrNull((trailHistory.size - 28).coerceAtLeast(0))
        ?: TrailSample(boy.x - 12.0f, boy.y, 0f, true, boy.runCycle)

    val buddy1 =
      snapshot.buddyOne.copy(
        x = (boy.x - 6.8f).coerceAtLeast(2f),
        y = buddyOneSample.y,
        vy = buddyOneSample.vy,
        isGrounded = buddyOneSample.isGrounded,
        runCycle = buddyOneSample.runCycle + 0.8f,
        happyTimer = if (boy.expressionTimer > 0f) 0.5f else 0f,
      )
    val buddy2 =
      snapshot.buddyTwo.copy(
        x = (boy.x - 13.0f).coerceAtLeast(1f),
        y = buddyTwoSample.y,
        vy = buddyTwoSample.vy,
        isGrounded = buddyTwoSample.isGrounded,
        runCycle = buddyTwoSample.runCycle + 1.6f,
        happyTimer = if (boy.expressionTimer > 0f) 0.5f else 0f,
      )

    val critters =
      snapshot.ambientCritters.map { c ->
        val nx = (c.x + c.speed * dt)
        val wrappedX = if (nx > currentLevel.length) 0f else nx
        c.copy(x = wrappedX)
      }

    val targetCameraX = (boy.x - 30f).coerceIn(0f, (currentLevel.length - 90f).coerceAtLeast(0f))
    val smoothCameraX = snapshot.cameraX + (targetCameraX - snapshot.cameraX) * (dt * 8f).coerceAtMost(1f)

    // Check Goal Gate completion!
    if (boy.x >= currentLevel.goalGate.x) {
      onSoundEffect(SoundEffect.LEVEL_CLEAR)
      spawnConfetti(particles, currentLevel.goalGate.x, currentLevel.goalGate.y - 12f, 28)
      popups.add(
        FloatingPopup(
          currentLevel.goalGate.x,
          currentLevel.goalGate.y - 16f,
          "YAY! DANCE PARTY!",
          Color(0xFFFFD43B),
          1.5f,
        )
      )
      phaseTimer = 0f
      snapshot =
        snapshot.copy(
          phase = GamePhase.LEVEL_CLEAR,
          boy = boy.copy(expression = BoyExpression.DANCE, expressionTimer = 1.8f, waveTimer = 1.8f),
          buddyOne = buddy1,
          buddyTwo = buddy2,
          obstacles = obstacles,
          collectibles = updatedCollectibles,
          friendNpcs = updatedNpcs,
          particles = particles,
          popups = popups,
          ambientCritters = critters,
          cameraX = smoothCameraX,
          score = snapshot.score + addedScore + 250,
          coinsCollected = snapshot.coinsCollected + addedCoins,
          animalPlayCount = snapshot.animalPlayCount + addedPlayInteractions,
          statusBanner = "LEVEL ${currentLevel.levelNumber} COMPLETE!",
          timeSeconds = nextTime,
        )
      return snapshot
    }

    val activeBanner =
      if (boy.x > 75f && snapshot.statusBanner?.startsWith(currentLevel.worldTheme.displayName.uppercase()) == true) {
        null
      } else {
        snapshot.statusBanner
      }

    snapshot =
      snapshot.copy(
        boy = boy,
        buddyOne = buddy1,
        buddyTwo = buddy2,
        obstacles = obstacles,
        collectibles = updatedCollectibles,
        friendNpcs = updatedNpcs,
        particles = particles,
        popups = popups,
        ambientCritters = critters,
        cameraX = smoothCameraX,
        score = snapshot.score + addedScore,
        coinsCollected = snapshot.coinsCollected + addedCoins,
        animalPlayCount = snapshot.animalPlayCount + addedPlayInteractions,
        statusBanner = activeBanner,
        timeSeconds = nextTime,
      )
    return snapshot
  }

  private fun restartCurrentLevel(nextTime: Float, banner: String) {
    phaseTimer = 0f
    progressAnchorX = 14f
    stuckTimer = 0f
    cheerIntervalTimer = 0f
    trailHistory.clear()
    val fresh =
      createInitialSnapshot(currentLevel).copy(
        phase = GamePhase.PLAYING,
        loadingProgress = 1f,
        score = snapshot.score,
        coinsCollected = snapshot.coinsCollected,
        animalPlayCount = snapshot.animalPlayCount,
        autoPlayEnabled = snapshot.autoPlayEnabled,
        musicEnabled = snapshot.musicEnabled,
        sfxEnabled = snapshot.sfxEnabled,
        musicVolume = snapshot.musicVolume,
        fullScreenEnabled = snapshot.fullScreenEnabled,
        currentTrackTitle = snapshot.currentTrackTitle,
        statusBanner = banner,
        timeSeconds = nextTime,
      )
    snapshot = fresh
  }

  private fun createInitialSnapshot(level: LevelData): GameSnapshot {
    val startY = LevelGenerator.WORLD_GROUND_Y
    val critters =
      List(8) { idx ->
        AmbientCritter(
          x = 15f + idx * (level.length / 8f),
          y = 22f + (idx % 4) * 9f,
          speed = 4f + (idx % 3) * 1.5f,
          phase = idx * 1.1f,
          color =
            when (idx % 4) {
              0 -> Color(0xFFFFD43B)
              1 -> Color(0xFFFF5D8F)
              2 -> Color(0xFF72EFDD)
              else -> Color(0xFFFFFFFF)
            },
        )
      }
    return GameSnapshot(
      phase = GamePhase.LOADING,
      loadingProgress = 0f,
      levelNumber = level.levelNumber,
      worldTheme = level.worldTheme,
      levelLength = level.length,
      cameraX = 0f,
      boy = BoyState(14f, startY, BASE_RUN_SPEED, 0f, true, 2, 0f),
      buddyOne = AnimalState(level.buddyOne, 7.5f, startY, BASE_RUN_SPEED, 0f, true, 2, 0.8f),
      buddyTwo = AnimalState(level.buddyTwo, 2f, startY, BASE_RUN_SPEED, 0f, true, 2, 1.6f),
      platforms = level.platforms,
      obstacles = level.obstacles,
      collectibles = level.collectibles,
      friendNpcs = level.friendNpcs,
      sceneryProps = level.sceneryProps,
      goalGate = level.goalGate,
      ambientCritters = critters,
    )
  }

  private fun updateParticles(list: List<Particle>, dt: Float): List<Particle> {
    if (list.isEmpty()) return emptyList()
    return list.mapNotNull { p ->
      val nextLife = p.life - dt
      if (nextLife <= 0f) {
        null
      } else {
        val gravity = if (p.kind == ParticleKind.CONFETTI) 42f else 24f
        p.copy(
          x = p.x + p.vx * dt,
          y = p.y + p.vy * dt,
          vy = p.vy + gravity * dt,
          life = nextLife,
        )
      }
    }
  }

  private fun updatePopups(list: List<FloatingPopup>, dt: Float): List<FloatingPopup> {
    if (list.isEmpty()) return emptyList()
    return list.mapNotNull { pop ->
      val nextLife = pop.life - dt
      if (nextLife <= 0f) null else pop.copy(y = pop.y - dt * 8f, life = nextLife)
    }
  }

  private fun spawnDust(target: MutableList<Particle>, x: Float, y: Float, color: Color) {
    if (target.size > 90) return
    for (i in 0 until 4) {
      target.add(
        Particle(
          x = x + (random.nextFloat() - 0.5f) * 2.5f,
          y = y - 0.5f,
          vx = (random.nextFloat() - 0.5f) * 10f,
          vy = -3f - random.nextFloat() * 6f,
          color = color.copy(alpha = 0.75f),
          size = 1.2f + random.nextFloat() * 0.8f,
          life = 0.35f,
          maxLife = 0.35f,
          kind = ParticleKind.DUST,
        )
      )
    }
  }

  private fun spawnSparkles(
    target: MutableList<Particle>,
    x: Float,
    y: Float,
    color: Color,
    count: Int,
  ) {
    if (target.size > 110) return
    for (i in 0 until count) {
      val angle = (i.toFloat() / count) * 2f * PI.toFloat()
      val speed = 8f + random.nextFloat() * 10f
      target.add(
        Particle(
          x = x,
          y = y,
          vx = cos(angle) * speed,
          vy = sin(angle) * speed - 6f,
          color = color,
          size = 1.3f + random.nextFloat() * 0.9f,
          life = 0.55f,
          maxLife = 0.55f,
          kind = ParticleKind.SPARKLE,
        )
      )
    }
  }

  private fun spawnInteractionBurst(
    target: MutableList<Particle>,
    x: Float,
    y: Float,
    color: Color,
    kind: ParticleKind,
  ) {
    if (target.size > 110) return
    for (i in 0 until 10) {
      val angle = (i.toFloat() / 10f) * 2f * PI.toFloat()
      val speed = 10f + random.nextFloat() * 10f
      target.add(
        Particle(
          x = x,
          y = y,
          vx = cos(angle) * speed,
          vy = sin(angle) * speed - 10f,
          color = color,
          size = 1.5f + random.nextFloat() * 0.8f,
          life = 0.75f,
          maxLife = 0.75f,
          kind = kind,
        )
      )
    }
  }

  private fun spawnConfetti(target: MutableList<Particle>, x: Float, y: Float, count: Int) {
    val confettiColors =
      listOf(
        Color(0xFFFF5D8F),
        Color(0xFFFFD43B),
        Color(0xFF2ED573),
        Color(0xFF17C5FF),
        Color(0xFFA855F7),
      )
    for (i in 0 until count) {
      target.add(
        Particle(
          x = x + (random.nextFloat() - 0.5f) * 6f,
          y = y + (random.nextFloat() - 0.5f) * 4f,
          vx = (random.nextFloat() - 0.5f) * 26f,
          vy = -15f - random.nextFloat() * 22f,
          color = confettiColors[i % confettiColors.size],
          size = 1.6f + random.nextFloat() * 1.1f,
          life = 1.5f,
          maxLife = 1.5f,
          kind = ParticleKind.CONFETTI,
        )
      )
    }
  }
}
