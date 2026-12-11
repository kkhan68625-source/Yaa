package com.example.game

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedurally generates unlimited, solvable cartoon platformer levels and randomly switches
 * across Jungle, Fantasy Village, Playground, Candy, Rainbow, and Fantasy worlds.
 * Includes friendly Panda, Monkey, Elephant, Rabbit, and Lion pals for the little boy to meet.
 */
object LevelGenerator {
  const val WORLD_GROUND_Y = 78f
  const val WORLD_HEIGHT = 100f

  fun pickNextWorld(previousWorld: WorldTheme?, random: Random = Random.Default): WorldTheme {
    val candidates =
      if (previousWorld == null) WorldTheme.entries
      else WorldTheme.entries.filter { it != previousWorld }
    return candidates[random.nextInt(candidates.size)]
  }

  fun generateLevel(
    levelNumber: Int,
    previousWorld: WorldTheme? = null,
    random: Random = Random.Default,
  ): LevelData {
    val world = pickNextWorld(previousWorld, random)

    // Rotate trailing animal companions while placing all 5 animals as friendly NPCs along the course
    val animals = AnimalType.entries
    val offset = (levelNumber - 1) % animals.size
    val buddyOne = animals[offset]
    val buddyTwo = animals[(offset + 1) % animals.size]

    val platforms = mutableListOf<PlatformSegment>()
    val obstacles = mutableListOf<Obstacle>()
    val collectibles = mutableListOf<Collectible>()
    val friendNpcs = mutableListOf<AnimalFriendNpc>()
    val props = mutableListOf<SceneryProp>()

    var nextObsId = 1
    var nextColId = 1
    var nextNpcId = 1
    var npcAnimalIdx = (offset + 2) % animals.size

    // Safe starting runway with an initial friendly animal friend greeting the boy!
    val startWidth = 42f
    platforms.add(PlatformSegment(0f, WORLD_GROUND_Y, startWidth, 24f, PlatformKind.SOLID_GROUND))
    props.add(SceneryProp(8f, WORLD_GROUND_Y, 1.0f, 0))
    props.add(SceneryProp(22f, WORLD_GROUND_Y, 0.85f, 1))
    friendNpcs.add(
      AnimalFriendNpc(
        id = nextNpcId++,
        type = animals[npcAnimalIdx % animals.size],
        x = 30f,
        y = WORLD_GROUND_Y,
        hopPhase = 0.4f,
      )
    )
    npcAnimalIdx++

    // Warm-up coins
    for (i in 0 until 4) {
      collectibles.add(
        Collectible(
          id = nextColId++,
          x = 18f + i * 5f,
          y = WORLD_GROUND_Y - 5f - (i % 2) * 2f,
          kind = CollectibleKind.COIN,
          bobPhase = i * 0.7f,
        )
      )
    }

    var cursorX = startWidth
    val chunkCount = (6 + (levelNumber.coerceAtMost(8) / 2)).coerceIn(6, 10)

    for (chunk in 0 until chunkCount) {
      val pattern = random.nextInt(5)
      when (pattern) {
        0 -> {
          // Pattern 0: Playful Pit Jump with Coin Arc + welcoming animal pal after landing
          val gapWidth = (8.5f + random.nextFloat() * 3.5f).coerceAtMost(12f)
          val arcCenterX = cursorX + gapWidth * 0.5f
          for (i in -2..2) {
            val t = i / 2f
            val cx = arcCenterX + i * 2.4f
            val cy = WORLD_GROUND_Y - 12f + t * t * 4.5f
            collectibles.add(
              Collectible(
                id = nextColId++,
                x = cx,
                y = cy,
                kind = if (i == 0) CollectibleKind.STAR else CollectibleKind.COIN,
                bobPhase = i * 0.5f,
              )
            )
          }
          cursorX += gapWidth
          val landWidth = 28f + random.nextFloat() * 10f
          platforms.add(
            PlatformSegment(cursorX, WORLD_GROUND_Y, landWidth, 24f, PlatformKind.SOLID_GROUND)
          )
          props.add(SceneryProp(cursorX + landWidth * 0.55f, WORLD_GROUND_Y, 1.05f, chunk % 3))
          friendNpcs.add(
            AnimalFriendNpc(
              id = nextNpcId++,
              type = animals[npcAnimalIdx % animals.size],
              x = cursorX + landWidth * 0.65f,
              y = WORLD_GROUND_Y,
              hopPhase = chunk * 0.9f,
            )
          )
          npcAnimalIdx++
          cursorX += landWidth
        }

        1 -> {
          // Pattern 1: Bounce Spring Pad into Sky Reward Cloud / Platform
          val segWidth = 40f
          platforms.add(
            PlatformSegment(cursorX, WORLD_GROUND_Y, segWidth, 24f, PlatformKind.SOLID_GROUND)
          )
          obstacles.add(
            Obstacle(
              id = nextObsId++,
              x = cursorX + 7f,
              y = WORLD_GROUND_Y - 3.6f,
              width = 5.2f,
              height = 3.6f,
              kind = ObstacleKind.BOUNCE_SPRING,
            )
          )
          val floatX = cursorX + 14f
          val floatY = WORLD_GROUND_Y - 22f
          platforms.add(PlatformSegment(floatX, floatY, 20f, 3.8f, PlatformKind.FLOATING))
          for (i in 0 until 4) {
            collectibles.add(
              Collectible(
                id = nextColId++,
                x = floatX + 3f + i * 4.6f,
                y = floatY - 5f,
                kind = if (i == 3) CollectibleKind.GEM else CollectibleKind.COIN,
                bobPhase = i * 0.8f,
              )
            )
          }
          collectibles.add(
            Collectible(
              id = nextColId++,
              x = cursorX + 24f,
              y = WORLD_GROUND_Y - 5f,
              kind = CollectibleKind.FRUIT,
              bobPhase = 1.2f,
            )
          )
          cursorX += segWidth
        }

        2 -> {
          // Pattern 2: Hurdle Obstacles with High Reward Arcs
          val segWidth = 48f
          platforms.add(
            PlatformSegment(cursorX, WORLD_GROUND_Y, segWidth, 24f, PlatformKind.SOLID_GROUND)
          )
          val hazardKind = hazardForWorld(world, random)
          val obs1X = cursorX + 12f
          obstacles.add(
            Obstacle(
              id = nextObsId++,
              x = obs1X,
              y = WORLD_GROUND_Y - 5.2f,
              width = 5.2f,
              height = 5.2f,
              kind = hazardKind,
            )
          )
          for (i in -1..1) {
            collectibles.add(
              Collectible(
                id = nextColId++,
                x = obs1X + 2.6f + i * 3.0f,
                y = WORLD_GROUND_Y - 14f + (i * i) * 2f,
                kind = CollectibleKind.COIN,
                bobPhase = i * 0.6f,
              )
            )
          }

          val obs2X = cursorX + 32f
          obstacles.add(
            Obstacle(
              id = nextObsId++,
              x = obs2X,
              y = WORLD_GROUND_Y - 5.2f,
              width = 5.2f,
              height = 5.2f,
              kind = hazardForWorld(world, random),
            )
          )
          collectibles.add(
            Collectible(
              id = nextColId++,
              x = obs2X + 2.5f,
              y = WORLD_GROUND_Y - 15f,
              kind = CollectibleKind.STAR,
              bobPhase = 0.4f,
            )
          )
          props.add(SceneryProp(cursorX + 22f, WORLD_GROUND_Y, 0.9f, (chunk + 1) % 3))
          cursorX += segWidth
        }

        3 -> {
          // Pattern 3: Elevated Bridge + Patrol Critter
          val bridgeGap = 10f
          platforms.add(
            PlatformSegment(
              cursorX + 1f,
              WORLD_GROUND_Y - 8f,
              bridgeGap + 10f,
              3.5f,
              PlatformKind.BRIDGE,
            )
          )
          for (i in 0 until 3) {
            collectibles.add(
              Collectible(
                id = nextColId++,
                x = cursorX + 4f + i * 4.5f,
                y = WORLD_GROUND_Y - 14f - sin(i * PI.toFloat() / 2f) * 2f,
                kind = if (i == 1) CollectibleKind.FRUIT else CollectibleKind.COIN,
                bobPhase = i * 0.9f,
              )
            )
          }
          val postX = cursorX + bridgeGap + 7f
          val postWidth = 34f
          platforms.add(
            PlatformSegment(postX, WORLD_GROUND_Y, postWidth, 24f, PlatformKind.SOLID_GROUND)
          )
          obstacles.add(
            Obstacle(
              id = nextObsId++,
              x = postX + 20f,
              y = WORLD_GROUND_Y - 4.8f,
              width = 5.0f,
              height = 4.8f,
              kind = ObstacleKind.ROLLING_LOG,
              baseX = postX + 20f,
              patrolRange = 3.5f,
              patrolSpeed = 1.8f + (levelNumber % 4) * 0.2f,
            )
          )
          cursorX = postX + postWidth
        }

        else -> {
          // Pattern 4: Staircase Floating Platforms with Star Shower + animal cheerleader below
          val baseWidth = 44f
          platforms.add(
            PlatformSegment(cursorX, WORLD_GROUND_Y, baseWidth, 24f, PlatformKind.SOLID_GROUND)
          )
          val step1X = cursorX + 6f
          val step2X = cursorX + 22f
          platforms.add(
            PlatformSegment(step1X, WORLD_GROUND_Y - 11f, 12f, 3.4f, PlatformKind.FLOATING)
          )
          platforms.add(
            PlatformSegment(step2X, WORLD_GROUND_Y - 20f, 14f, 3.4f, PlatformKind.FLOATING)
          )
          collectibles.add(
            Collectible(nextColId++, step1X + 6f, WORLD_GROUND_Y - 16f, CollectibleKind.COIN, false, 0.2f)
          )
          collectibles.add(
            Collectible(nextColId++, step2X + 4f, WORLD_GROUND_Y - 25f, CollectibleKind.STAR, false, 0.6f)
          )
          collectibles.add(
            Collectible(nextColId++, step2X + 10f, WORLD_GROUND_Y - 25f, CollectibleKind.GEM, false, 1.1f)
          )
          friendNpcs.add(
            AnimalFriendNpc(
              id = nextNpcId++,
              type = animals[npcAnimalIdx % animals.size],
              x = cursorX + 34f,
              y = WORLD_GROUND_Y,
              hopPhase = chunk * 1.3f,
            )
          )
          npcAnimalIdx++
          props.add(SceneryProp(cursorX + 10f, WORLD_GROUND_Y, 1.1f, chunk % 3))
          cursorX += baseWidth
        }
      }
    }

    // Victory runway & Goal Gate with cheering animal pal
    val finishWidth = 42f
    platforms.add(
      PlatformSegment(cursorX, WORLD_GROUND_Y, finishWidth, 24f, PlatformKind.SOLID_GROUND)
    )
    props.add(SceneryProp(cursorX + 8f, WORLD_GROUND_Y, 1.0f, 0))
    friendNpcs.add(
      AnimalFriendNpc(
        id = nextNpcId++,
        type = animals[npcAnimalIdx % animals.size],
        x = cursorX + 15f,
        y = WORLD_GROUND_Y,
        hopPhase = 2.1f,
      )
    )
    val goalX = cursorX + 26f
    for (i in 0 until 3) {
      collectibles.add(
        Collectible(
          id = nextColId++,
          x = cursorX + 8f + i * 5f,
          y = WORLD_GROUND_Y - 6f,
          kind = CollectibleKind.COIN,
          bobPhase = i * 0.5f,
        )
      )
    }
    val totalLength = cursorX + finishWidth

    return LevelData(
      levelNumber = levelNumber,
      worldTheme = world,
      buddyOne = buddyOne,
      buddyTwo = buddyTwo,
      length = totalLength,
      platforms = platforms,
      obstacles = obstacles,
      collectibles = collectibles,
      friendNpcs = friendNpcs,
      sceneryProps = props,
      goalGate = GoalGate(goalX, WORLD_GROUND_Y),
    )
  }

  private fun hazardForWorld(world: WorldTheme, random: Random): ObstacleKind {
    return when (world) {
      WorldTheme.JUNGLE ->
        if (random.nextBoolean()) ObstacleKind.SPIKY_BUSH else ObstacleKind.ROLLING_LOG
      WorldTheme.VILLAGE ->
        if (random.nextBoolean()) ObstacleKind.ROLLING_LOG else ObstacleKind.SPIKY_BUSH
      WorldTheme.PLAYGROUND ->
        if (random.nextBoolean()) ObstacleKind.CANDY_BARRIER else ObstacleKind.ROLLING_LOG
      WorldTheme.CANDY -> ObstacleKind.CANDY_BARRIER
      WorldTheme.RAINBOW -> ObstacleKind.CRYSTAL_SPIRE
      WorldTheme.FANTASY ->
        if (random.nextBoolean()) ObstacleKind.CRYSTAL_SPIRE else ObstacleKind.SPIKY_BUSH
    }
  }
}
