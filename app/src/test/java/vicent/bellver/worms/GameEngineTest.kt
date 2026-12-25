package vicent.bellver.worms

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vicent.bellver.worms.game.Difficulty
import vicent.bellver.worms.game.GameEngine
import vicent.bellver.worms.game.Phase
import vicent.bellver.worms.game.ProjectileMotion
import vicent.bellver.worms.game.SimTarget
import vicent.bellver.worms.game.TEAM_AI
import vicent.bellver.worms.game.TEAM_PLAYER
import vicent.bellver.worms.game.Terrain
import vicent.bellver.worms.game.Vec2
import vicent.bellver.worms.game.Weapon
import vicent.bellver.worms.game.WORLD_HEIGHT_INT
import vicent.bellver.worms.game.advanceProjectile
import vicent.bellver.worms.game.simulateShot
import kotlin.random.Random

class GameEngineTest {

    @Test
    fun terrainGenerationIsDeterministicAndCarvesCraters() {
        val a = Terrain.generate(1000, WORLD_HEIGHT_INT, Random(42))
        val b = Terrain.generate(1000, WORLD_HEIGHT_INT, Random(42))
        assertArrayEquals(a.heights, b.heights, 0f)
        assertTrue(a.heights.all { it in 32f..176f })

        val flat = Terrain(200, 360, FloatArray(200) { 80f })
        val surfaceBefore = flat.surfaceY(100f)
        assertEquals(280f, surfaceBefore, 0.01f)

        // An explosion in mid-air does not touch the ground.
        assertFalse(flat.carve(100f, 60f, 25f))
        assertEquals(surfaceBefore, flat.surfaceY(100f), 0.01f)

        // An explosion on the surface digs a crater.
        assertTrue(flat.carve(100f, 282f, 25f))
        assertTrue(flat.surfaceY(100f) > surfaceBefore + 20f)
        assertEquals(1, flat.version)
        assertTrue(flat.surfaceY(100f) <= 360f - 14f + 0.01f)
    }

    @Test
    fun bazookaDirectHitExplodesOnTarget() {
        val terrain = Terrain(600, 360, FloatArray(600) { 80f })
        val origin = Vec2(100f, 200f)
        // No wind, horizontal launch, gravity 400: at x=250 (t=0.25 s) y = 200 + 0.5*400*0.25^2.
        val targetY = 200f + 0.5f * 400f * 0.25f * 0.25f
        val targets = listOf(SimTarget(1, TEAM_AI, 250f, targetY, 100f, true))
        val sim = simulateShot(
            weapon = Weapon.BAZOOKA,
            origin = origin,
            velocity = Vec2(600f, 0f),
            wind = 0f,
            worldWidth = 600,
            terrain = terrain,
            targets = targets,
            ownerId = 0,
        )
        assertTrue(sim.exploded)
        assertEquals(1, sim.hitWormId)
        assertEquals(250f, sim.x, 2f)
        assertEquals(targetY, sim.y, 2f)
    }

    @Test
    fun grenadeBouncesAndExplodesWhenFuseEnds() {
        val terrain = Terrain(800, 360, FloatArray(800) { 70f })
        var s = ProjectileMotion(
            x = 300f, y = 150f, vx = 250f, vy = 250f,
            fuse = Weapon.GRENADE.fuse, spin = 0f, age = 0f, ownerId = 0,
        )
        var bounces = 0
        var steps = 0
        while (s.alive && steps < 600) {
            s = advanceProjectile(s, Weapon.GRENADE, 1f / 60f, 800, terrain, emptyList(), 0f)
            if (s.bounced) bounces++
            steps++
        }
        assertTrue("Grenade should bounce at least once", bounces >= 1)
        assertTrue("Grenade should explode at the end of its fuse", s.exploded)
    }

    @Test
    fun grenadeAmmoIsConsumedWhileBazookaIsUnlimited() {
        val engine = GameEngine(worldWidth = 1100, difficulty = Difficulty.NORMAL, seed = 11L)
        assertEquals(3, engine.snapshot.playerAmmo[Weapon.GRENADE.ordinal])
        engine.selectWeapon(Weapon.GRENADE)
        assertEquals(Weapon.GRENADE, engine.snapshot.aim.weapon)
        engine.firePlayer()
        assertEquals(Phase.FLYING, engine.snapshot.phase)
        assertEquals(2, engine.snapshot.playerAmmo[Weapon.GRENADE.ordinal])

        var guard = 0
        while (guard++ < 4000 && !(engine.snapshot.phase == Phase.PLAYER_AIM && engine.snapshot.turnNumber > 1)) {
            engine.update(1f / 60f)
        }
        // The next player's turn falls back to the bazooka only if needed; it stays unlimited.
        assertEquals(-1, engine.snapshot.playerAmmo[Weapon.BAZOOKA.ordinal])
    }

    @Test
    fun aiTurnDoesNotOverwriteThePlayersAim() {
        val engine = GameEngine(worldWidth = 1100, difficulty = Difficulty.NORMAL, seed = 23L)
        engine.setAim(angle = 63f, power = 47f, facing = 1)
        engine.selectWeapon(Weapon.GRENADE)
        engine.firePlayer()

        var guard = 0
        while (guard++ < 6000 && !(engine.snapshot.phase == Phase.PLAYER_AIM && engine.snapshot.turnNumber > 1)) {
            engine.update(1f / 60f)
        }
        val snap = engine.snapshot
        assertEquals(Phase.PLAYER_AIM, snap.phase)
        assertEquals(63f, snap.aim.angle, 0.01f)
        assertEquals(47f, snap.aim.power, 0.01f)
        assertEquals(Weapon.GRENADE, snap.aim.weapon)
    }

    @Test
    fun fullMatchAgainstHardAiFinishesAndAiLandsHits() {
        val engine = GameEngine(worldWidth = 1100, difficulty = Difficulty.DIFICIL, seed = 7L)
        var guard = 0
        var aiDamage = 0f
        var hpBeforeAiTurn = -1f

        while (guard++ < 150_000 && engine.snapshot.phase != Phase.GAME_OVER) {
            val snap = engine.snapshot

            if (hpBeforeAiTurn >= 0f && (snap.phase == Phase.PLAYER_AIM || snap.phase == Phase.GAME_OVER)) {
                aiDamage += (hpBeforeAiTurn - playerHealth(snap.worms)).coerceAtLeast(0f)
                hpBeforeAiTurn = -1f
            }

            if (snap.phase == Phase.PLAYER_AIM) {
                engine.setAim(angle = 50f, power = 52f, facing = 1)
                engine.firePlayer()
                continue
            }

            if (hpBeforeAiTurn < 0f && snap.currentTeam == TEAM_AI && snap.phase != Phase.GAME_OVER) {
                hpBeforeAiTurn = playerHealth(snap.worms)
            }

            engine.update(1f / 60f)
        }

        val finalSnap = engine.snapshot
        assertEquals("Match should finish", Phase.GAME_OVER, finalSnap.phase)
        assertNotNull(finalSnap.winnerTeam)
        assertTrue("AI should have fired", finalSnap.aiShots > 0)
        assertTrue("AI should deal damage on hard difficulty (dealt $aiDamage)", aiDamage > 0f)
        assertTrue("Player should have fired", finalSnap.playerShots > 0)
        assertTrue(finalSnap.playerHits <= finalSnap.playerShots)
        assertTrue(finalSnap.aiHits <= finalSnap.aiShots)
    }

    private fun playerHealth(worms: List<vicent.bellver.worms.game.WormSnapshot>): Float =
        worms.filter { it.team == TEAM_PLAYER }.sumOf { it.health.toDouble() }.toFloat()
}
