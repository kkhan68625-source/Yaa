package com.example.game

import androidx.compose.ui.graphics.Color

enum class WorldTheme(
  val displayName: String,
  val skyTop: Color,
  val skyBottom: Color,
  val sunOrMoonColor: Color,
  val farHillColor: Color,
  val nearHillColor: Color,
  val groundTopColor: Color,
  val groundSoilColor: Color,
  val platformColor: Color,
  val platformRimColor: Color,
  val accentColor: Color,
) {
  JUNGLE(
    displayName = "Jungle World",
    skyTop = Color(0xFF4ADEDE),
    skyBottom = Color(0xFFD8FBE8),
    sunOrMoonColor = Color(0xFFFFD93D),
    farHillColor = Color(0xFF56C596),
    nearHillColor = Color(0xFF329D6B),
    groundTopColor = Color(0xFF38B000),
    groundSoilColor = Color(0xFF7F4F24),
    platformColor = Color(0xFFA47148),
    platformRimColor = Color(0xFF70E000),
    accentColor = Color(0xFFFF9F1C),
  ),
  VILLAGE(
    displayName = "Fantasy Village",
    skyTop = Color(0xFF56CCF2),
    skyBottom = Color(0xFFEAF8FF),
    sunOrMoonColor = Color(0xFFFFE066),
    farHillColor = Color(0xFF9BE15D),
    nearHillColor = Color(0xFF6BCB77),
    groundTopColor = Color(0xFF52B788),
    groundSoilColor = Color(0xFFA98467),
    platformColor = Color(0xFFE9C46A),
    platformRimColor = Color(0xFFE76F51),
    accentColor = Color(0xFFE63946),
  ),
  PLAYGROUND(
    displayName = "Playground World",
    skyTop = Color(0xFF38BDF8),
    skyBottom = Color(0xFFFFF7D6),
    sunOrMoonColor = Color(0xFFFFD43B),
    farHillColor = Color(0xFF86EFAC),
    nearHillColor = Color(0xFF4ADE80),
    groundTopColor = Color(0xFF22C55E),
    groundSoilColor = Color(0xFFD97706),
    platformColor = Color(0xFFFB7185),
    platformRimColor = Color(0xFFFACC15),
    accentColor = Color(0xFF3B82F6),
  ),
  CANDY(
    displayName = "Candy World",
    skyTop = Color(0xFFFF9EBB),
    skyBottom = Color(0xFFFFF0F6),
    sunOrMoonColor = Color(0xFFFFF3B0),
    farHillColor = Color(0xFFFFB5E8),
    nearHillColor = Color(0xFFFF85C1),
    groundTopColor = Color(0xFFFF5D8F),
    groundSoilColor = Color(0xFFFDE2E4),
    platformColor = Color(0xFF80ED99),
    platformRimColor = Color(0xFFFFFFFF),
    accentColor = Color(0xFF00BBF9),
  ),
  RAINBOW(
    displayName = "Rainbow World",
    skyTop = Color(0xFF4EA8DE),
    skyBottom = Color(0xFFFDF0D5),
    sunOrMoonColor = Color(0xFFFFD166),
    farHillColor = Color(0xFFBDB2FF),
    nearHillColor = Color(0xFFA0C4FF),
    groundTopColor = Color(0xFF72EFDD),
    groundSoilColor = Color(0xFF9BF6FF),
    platformColor = Color(0xFFFFFFFF),
    platformRimColor = Color(0xFFFFADAD),
    accentColor = Color(0xFFFFCA3A),
  ),
  FANTASY(
    displayName = "Fantasy World",
    skyTop = Color(0xFF5E60CE),
    skyBottom = Color(0xFFC8B6FF),
    sunOrMoonColor = Color(0xFFFFF3B0),
    farHillColor = Color(0xFF7400B8),
    nearHillColor = Color(0xFF6930C3),
    groundTopColor = Color(0xFF64DFDF),
    groundSoilColor = Color(0xFF4EA8DE),
    platformColor = Color(0xFFE0AAFF),
    platformRimColor = Color(0xFFFFD166),
    accentColor = Color(0xFFFF70A6),
  ),
}

enum class AnimalType(
  val displayName: String,
  val bodyColor: Color,
  val bellyColor: Color,
  val accentColor: Color,
) {
  PANDA("Doodle Panda", Color(0xFFFFFFFF), Color(0xFFF1F5F9), Color(0xFF1F2937)),
  MONKEY("Milo Monkey", Color(0xFF9C6644), Color(0xFFE6CCB2), Color(0xFF582F0E)),
  ELEPHANT("Ellie Elephant", Color(0xFF93C5FD), Color(0xFFDBEAFE), Color(0xFF3B82F6)),
  RABBIT("Bouncy Rabbit", Color(0xFFFFF5F7), Color(0xFFFFFFFF), Color(0xFFFF8FAB)),
  LION("Leo Lion", Color(0xFFFBBF24), Color(0xFFFEF3C7), Color(0xFFEA580C)),
}

enum class BoyExpression {
  SMILE,
  LAUGH,
  WAVE,
  SURPRISE,
  DANCE,
}

data class BoyState(
  val x: Float,
  val y: Float,
  val vx: Float,
  val vy: Float,
  val isGrounded: Boolean,
  val jumpsRemaining: Int,
  val runCycle: Float,
  val squashX: Float = 1f,
  val squashY: Float = 1f,
  val expression: BoyExpression = BoyExpression.SMILE,
  val expressionTimer: Float = 0f,
  val waveTimer: Float = 0f,
  val rescueTimer: Float = 0f,
)

data class AnimalFriendNpc(
  val id: Int,
  val type: AnimalType,
  val x: Float,
  val y: Float,
  val interacted: Boolean = false,
  val cheerTimer: Float = 0f,
  val hopPhase: Float = 0f,
)

enum class PlatformKind {
  SOLID_GROUND,
  FLOATING,
  BRIDGE,
}

data class PlatformSegment(
  val x: Float,
  val y: Float,
  val width: Float,
  val height: Float,
  val kind: PlatformKind = PlatformKind.SOLID_GROUND,
)

enum class ObstacleKind {
  SPIKY_BUSH,
  ROLLING_LOG,
  CANDY_BARRIER,
  CRYSTAL_SPIRE,
  BOUNCE_SPRING,
}

data class Obstacle(
  val id: Int,
  val x: Float,
  val y: Float,
  val width: Float,
  val height: Float,
  val kind: ObstacleKind,
  val baseX: Float = x,
  val patrolRange: Float = 0f,
  val patrolSpeed: Float = 0f,
) {
  val isHazard: Boolean
    get() = kind != ObstacleKind.BOUNCE_SPRING
}

enum class CollectibleKind {
  COIN,
  STAR,
  FRUIT,
  GEM,
}

data class Collectible(
  val id: Int,
  val x: Float,
  val y: Float,
  val kind: CollectibleKind,
  val collected: Boolean = false,
  val bobPhase: Float = 0f,
)

data class SceneryProp(
  val x: Float,
  val y: Float,
  val scale: Float,
  val variant: Int,
)

data class GoalGate(
  val x: Float,
  val y: Float,
)

data class LevelData(
  val levelNumber: Int,
  val worldTheme: WorldTheme,
  val buddyOne: AnimalType,
  val buddyTwo: AnimalType,
  val length: Float,
  val platforms: List<PlatformSegment>,
  val obstacles: List<Obstacle>,
  val collectibles: List<Collectible>,
  val friendNpcs: List<AnimalFriendNpc>,
  val sceneryProps: List<SceneryProp>,
  val goalGate: GoalGate,
)

enum class GamePhase {
  LOADING,
  PLAYING,
  LEVEL_CLEAR,
  RECOVERING,
}

enum class ParticleKind {
  SPARKLE,
  CONFETTI,
  DUST,
  HEART,
}

data class Particle(
  val x: Float,
  val y: Float,
  val vx: Float,
  val vy: Float,
  val color: Color,
  val size: Float,
  val life: Float,
  val maxLife: Float,
  val kind: ParticleKind,
)

data class FloatingPopup(
  val x: Float,
  val y: Float,
  val text: String,
  val color: Color,
  val life: Float,
)

data class AmbientCritter(
  val x: Float,
  val y: Float,
  val speed: Float,
  val phase: Float,
  val color: Color,
)

data class AnimalState(
  val type: AnimalType,
  val x: Float,
  val y: Float,
  val vx: Float,
  val vy: Float,
  val isGrounded: Boolean,
  val jumpsRemaining: Int,
  val runCycle: Float,
  val squashX: Float = 1f,
  val squashY: Float = 1f,
  val happyTimer: Float = 0f,
  val rescueTimer: Float = 0f,
)

data class TrailSample(
  val x: Float,
  val y: Float,
  val vy: Float,
  val isGrounded: Boolean,
  val runCycle: Float,
)

data class GameSnapshot(
  val phase: GamePhase = GamePhase.LOADING,
  val loadingProgress: Float = 0f,
  val levelNumber: Int = 1,
  val worldTheme: WorldTheme = WorldTheme.JUNGLE,
  val levelLength: Float = 360f,
  val cameraX: Float = 0f,
  val boy: BoyState =
    BoyState(
      x = 14f,
      y = 78f,
      vx = 0f,
      vy = 0f,
      isGrounded = true,
      jumpsRemaining = 2,
      runCycle = 0f,
    ),
  val buddyOne: AnimalState =
    AnimalState(
      type = AnimalType.PANDA,
      x = 8f,
      y = 78f,
      vx = 0f,
      vy = 0f,
      isGrounded = true,
      jumpsRemaining = 2,
      runCycle = 0f,
    ),
  val buddyTwo: AnimalState =
    AnimalState(
      type = AnimalType.RABBIT,
      x = 2.5f,
      y = 78f,
      vx = 0f,
      vy = 0f,
      isGrounded = true,
      jumpsRemaining = 2,
      runCycle = 0f,
    ),
  val platforms: List<PlatformSegment> = emptyList(),
  val obstacles: List<Obstacle> = emptyList(),
  val collectibles: List<Collectible> = emptyList(),
  val friendNpcs: List<AnimalFriendNpc> = emptyList(),
  val sceneryProps: List<SceneryProp> = emptyList(),
  val goalGate: GoalGate = GoalGate(340f, 78f),
  val particles: List<Particle> = emptyList(),
  val popups: List<FloatingPopup> = emptyList(),
  val ambientCritters: List<AmbientCritter> = emptyList(),
  val score: Int = 0,
  val coinsCollected: Int = 0,
  val animalPlayCount: Int = 0,
  val autoPlayEnabled: Boolean = true,
  val musicEnabled: Boolean = true,
  val sfxEnabled: Boolean = true,
  val musicVolume: Float = 0.75f,
  val fullScreenEnabled: Boolean = true,
  val currentTrackTitle: String = "Sunny Meadow Hop",
  val statusBanner: String? = null,
  val timeSeconds: Float = 0f,
)
