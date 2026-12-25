package vicent.bellver.worms.game

const val WORLD_HEIGHT = 360f
const val WORLD_HEIGHT_INT = 360
const val WORM_RADIUS = 18f
const val MAX_HEALTH = 100f
const val WORMS_PER_TEAM = 3
const val TEAM_PLAYER = 0
const val TEAM_AI = 1
const val MIN_ANGLE = 0f
const val MAX_ANGLE = 90f
const val MIN_POWER = 20f
const val MAX_POWER = 100f
const val MAX_FLIGHT_TIME = 8f
const val MIN_TERRAIN_THICKNESS = 14f

enum class Difficulty(
    val label: String,
    val blurb: String,
    val angleError: Float,
    val powerError: Float,
    val thinkTime: Float,
) {
    FACIL("Fàcil", "La màquina falla més", 7.5f, 11f, 0.6f),
    NORMAL("Normal", "Un duel equilibrat", 2.8f, 5.0f, 0.8f),
    DIFICIL("Difícil", "Tirs gairebé perfectes", 0.7f, 1.4f, 0.95f),
}

enum class Weapon(
    val displayName: String,
    val shortName: String,
    val maxDamage: Float,
    val radius: Float,
    val maxSpeed: Float,
    val gravity: Float,
    val windFactor: Float,
    val maxAmmo: Int,
    val bounce: Float,
    val fuse: Float,
    val projectileRadius: Float,
) {
    BAZOOKA("Bazuca", "BAZUCA", 48f, 54f, 760f, 400f, 110f, -1, 0f, 0f, 4.5f),
    GRENADE("Granada", "GRENADA", 64f, 64f, 660f, 400f, 85f, 3, 0.42f, 2.2f, 5.5f),
    MISSILE("Supercoet", "COET", 82f, 78f, 840f, 340f, 60f, 1, 0f, 0f, 6.5f);

    val isInfinite: Boolean get() = maxAmmo < 0
}

enum class Phase {
    PLAYER_AIM,
    AI_THINKING,
    AI_AIMING,
    FLYING,
    SETTLING,
    GAME_OVER,
}

enum class ParticleKind {
    SMOKE,
    FIRE,
    SPARK,
    DIRT,
    GRASS,
    PUFF,
}

data class Vec2(val x: Float, val y: Float)

data class AimState(
    val angle: Float,
    val power: Float,
    val facing: Int,
    val weapon: Weapon,
)

data class WormSnapshot(
    val id: Int,
    val team: Int,
    val name: String,
    val x: Float,
    val y: Float,
    val health: Float,
    val maxHealth: Float,
    val alive: Boolean,
    val facing: Int,
    val hitFlash: Float,
)

data class ProjectileState(
    val weapon: Weapon,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val fuse: Float,
    val spin: Float,
)

data class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val life: Float,
    val maxLife: Float,
    val size: Float,
    val kind: ParticleKind,
    val color: Int,
    val gravity: Float,
    val drag: Float,
    val rotation: Float = 0f,
    val spin: Float = 0f,
)

data class ExplosionFx(
    val x: Float,
    val y: Float,
    val radius: Float,
    val age: Float,
    val maxAge: Float,
)

data class Floater(
    val x: Float,
    val y: Float,
    val text: String,
    val color: Int,
    val age: Float,
    val maxAge: Float,
    val scale: Float = 1f,
)

data class Banner(
    val title: String,
    val subtitle: String,
    val team: Int,
    val age: Float,
    val duration: Float,
)

data class Grave(val x: Float, val team: Int)

data class TerrainSnapshot(
    val width: Int,
    val heights: FloatArray,
    val version: Int,
)

data class AiPlan(
    val weapon: Weapon,
    val angle: Float,
    val power: Float,
    val facing: Int,
)

data class GameSnapshot(
    val phase: Phase,
    val currentTeam: Int,
    val activeWormId: Int,
    val activeWormName: String,
    val worms: List<WormSnapshot>,
    val terrain: TerrainSnapshot,
    val graves: List<Grave>,
    val wind: Float,
    val aim: AimState,
    val projectile: ProjectileState?,
    val trajectory: List<Vec2>,
    val particles: List<Particle>,
    val explosions: List<ExplosionFx>,
    val floaters: List<Floater>,
    val banner: Banner?,
    val shake: Float,
    val playerAmmo: List<Int>,
    val aiAmmo: List<Int>,
    val turnNumber: Int,
    val winnerTeam: Int?,
    val playerShots: Int,
    val playerHits: Int,
    val aiShots: Int,
    val aiHits: Int,
    val time: Float,
    val aiPlan: AiPlan?,
)
