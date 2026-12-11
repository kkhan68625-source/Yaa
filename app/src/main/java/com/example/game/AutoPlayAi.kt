package com.example.game

data class AiDecision(
  val shouldJump: Boolean = false,
  val speedMultiplier: Float = 1.0f,
  val airFlutter: Boolean = false,
)

/**
 * Real-time platformer AI that steers cartoon animals automatically:
 * - Avoids pits and jumps/double-jumps/flutters cleanly over static and moving hazards
 * - Steers onto bounce springs and jumps to collect elevated coins/stars/gems when landing is safe
 */
object AutoPlayAi {
  fun decide(
    hero: BoyState,
    platforms: List<PlatformSegment>,
    obstacles: List<Obstacle>,
    collectibles: List<Collectible>,
  ): AiDecision {
    val hx = hero.x
    val hy = hero.y

    // 1. Check if a bounce spring is right ahead — stay grounded to hit the spring pad!
    val springAhead =
      obstacles.any { obs ->
        obs.kind == ObstacleKind.BOUNCE_SPRING &&
          obs.x + obs.width > hx &&
          obs.x - hx < 9.0f &&
          kotlin.math.abs(hy - (obs.y + obs.height)) < 4.5f
      }

    // 2. Hazard look-ahead (accounting for moving obstacles like rolling logs)
    val nearestHazard =
      obstacles
        .asSequence()
        .filter { it.isHazard }
        .filter { obs -> obs.x + obs.width > hx - 0.8f && obs.x - hx < 13.0f }
        .minByOrNull { it.x }

    if (nearestHazard != null) {
      val dist = nearestHazard.x - hx
      val lookTrigger = if (nearestHazard.patrolRange > 0f) 10.5f else 9.0f
      val hazardTop = nearestHazard.y
      if (hero.isGrounded && dist in -0.4f..lookTrigger && hy > hazardTop - 1.5f) {
        return AiDecision(shouldJump = true, speedMultiplier = 1.06f)
      }
      if (!hero.isGrounded && hero.vy > 6f) {
        if (hero.jumpsRemaining > 0 && dist in 0.5f..8.2f && hy >= hazardTop - 3.2f) {
          return AiDecision(shouldJump = true, speedMultiplier = 1.08f)
        }
        // Only flutter-glide when already passing directly above the obstacle top
        if (dist in -1.5f..2.5f && hy <= hazardTop + 0.2f) {
          return AiDecision(shouldJump = false, speedMultiplier = 1.18f, airFlutter = true)
        }
      }
    }

    // 3. Pitfall / gap look-ahead
    if (hero.isGrounded) {
      val standingPlat = findSupportingPlatform(hx, hy, platforms)
      if (standingPlat != null) {
        val distToEdge = (standingPlat.x + standingPlat.width) - hx
        if (distToEdge in 0.2f..4.5f) {
          val continues =
            platforms.any { other ->
              other !== standingPlat &&
                other.x <= standingPlat.x + standingPlat.width + 1.8f &&
                other.x + other.width >= standingPlat.x + standingPlat.width + 1.0f &&
                kotlin.math.abs(other.y - standingPlat.y) < 3.5f
            }
          if (!continues) {
            return AiDecision(shouldJump = true, speedMultiplier = 1.05f)
          }
        }
      }
    } else if (hero.jumpsRemaining > 0 && hero.vy > 6f) {
      val hasLandingBelow =
        platforms.any { plat ->
          hx + 2.5f >= plat.x && hx - 1.5f <= plat.x + plat.width && plat.y >= hy - 2f
        }
      if (!hasLandingBelow) {
        return AiDecision(shouldJump = true, speedMultiplier = 1.1f)
      }
    }

    // 4. Seek elevated collectibles or higher platforms ONLY when landing zone is clear of hazards
    if (hero.isGrounded && !springAhead) {
      val hazardInLandingZone =
        obstacles.any { obs ->
          obs.isHazard && obs.x > hx + 2f && obs.x < hx + 26f
        }
      if (!hazardInLandingZone) {
        val temptingReward =
          collectibles.any { col ->
            !col.collected &&
              col.x in (hx + 2.5f)..(hx + 10.5f) &&
              col.y in (hy - 12.5f)..(hy - 4.0f)
          }
        val higherPlatform =
          platforms.any { plat ->
            plat.kind != PlatformKind.SOLID_GROUND &&
              plat.x in (hx + 1.5f)..(hx + 10.0f) &&
              plat.y in (hy - 12.5f)..(hy - 4.5f)
          }
        if (temptingReward || higherPlatform) {
          return AiDecision(shouldJump = true, speedMultiplier = 1.0f)
        }
      }
    }

    return AiDecision(shouldJump = false, speedMultiplier = 1.0f)
  }

  private fun findSupportingPlatform(
    x: Float,
    y: Float,
    platforms: List<PlatformSegment>,
  ): PlatformSegment? {
    return platforms.firstOrNull { plat ->
      x >= plat.x - 1.5f &&
        x <= plat.x + plat.width + 1.5f &&
        kotlin.math.abs(y - plat.y) <= 1.8f
    }
  }
}
