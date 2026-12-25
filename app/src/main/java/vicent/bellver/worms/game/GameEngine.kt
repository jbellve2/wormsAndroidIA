package vicent.bellver.worms.game

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure Kotlin game rules: turns, physics, destructible terrain, damage and the
 * CPU opponent. The UI only calls the small public API and renders [snapshot].
 */
class GameEngine(
    val worldWidth: Int,
    val difficulty: Difficulty = Difficulty.NORMAL,
    seed: Long = System.nanoTime(),
) {
    private data class Worm(
        val id: Int,
        val team: Int,
        val name: String,
        var x: Float,
        var y: Float,
        var vx: Float = 0f,
        var vy: Float = 0f,
        var health: Float = MAX_HEALTH,
        var alive: Boolean = true,
        var facing: Int = 1,
        var grounded: Boolean = true,
        var hitFlash: Float = 0f,
    )

    private val rng = Random(seed)
    private val fxRng = Random(seed * 31L + 0x9E3779B9L)

    val terrain: Terrain = Terrain.generate(worldWidth, WORLD_HEIGHT_INT, rng)

    private val worms = ArrayList<Worm>(WORMS_PER_TEAM * 2)
    private val graves = ArrayList<Grave>()
    private val particles = ArrayList<Particle>(160)
    private val explosions = ArrayList<ExplosionFx>(4)
    private val floaters = ArrayList<Floater>(8)

    private val ammo = Array(2) { IntArray(Weapon.entries.size) { Weapon.entries[it].maxAmmo } }
    private val activeIdx = intArrayOf(-1, -1)

    private var terrainSnapshot = TerrainSnapshot(terrain.width, terrain.heights.copyOf(), terrain.version)
    private var phase = Phase.PLAYER_AIM
    private var currentTeam = TEAM_PLAYER
    private var activeWormId = 0
    private var wind = 0f
    private var aim = AimState(45f, 65f, 1, Weapon.BAZOOKA)

    // The player's own aim is kept separate from the CPU's animated aim so the
    // machine's turn never overwrites the player's angle, power or weapon.
    private var playerAngle = 45f
    private var playerPower = 65f
    private var playerWeapon = Weapon.BAZOOKA

    private var motion: ProjectileMotion? = null
    private var projectileWeapon = Weapon.BAZOOKA
    private var projectileSnapshot: ProjectileState? = null
    private var flightTime = 0f
    private var trailTimer = 0f

    private var banner: Banner? = null
    private var shake = 0f
    private var settleTimer = 0f
    private var turnNumber = 0
    private var winnerTeam: Int? = null

    private var playerShots = 0
    private var playerHits = 0
    private var aiShots = 0
    private var aiHits = 0

    private var aiPlan: AiPlan? = null
    private var aiTimer = 0f
    private var aiAimTimer = 0f
    private var aiAimStartAngle = 45f
    private var aiAimDuration = 0.78f

    private var time = 0f

    lateinit var snapshot: GameSnapshot
        private set

    init {
        createWorms()
        startTurn(TEAM_PLAYER)
        publish()
    }

    // ---------------------------------------------------------------- public API

    fun setAim(angle: Float? = null, power: Float? = null, facing: Int? = null) {
        if (phase != Phase.PLAYER_AIM) return
        applyAim(angle, power, facing)
        publish()
    }

    fun setAimFromDrag(dxDp: Float, dyDp: Float, currentFacing: Int) {
        if (phase != Phase.PLAYER_AIM) return
        val angle = Math.toDegrees(kotlin.math.atan2((-dyDp).toDouble(), abs(dxDp).toDouble())).toFloat()
        val facing = if (abs(dxDp) >= 7f) {
            if (dxDp >= 0f) 1 else -1
        } else {
            currentFacing
        }
        val len = hypot(dxDp, dyDp)
        val power = MIN_POWER + ((len - 18f) / (235f - 18f)).coerceIn(0f, 1f) * (MAX_POWER - MIN_POWER)
        applyAim(angle, power, facing)
        publish()
    }

    fun flipFacing() {
        if (phase != Phase.PLAYER_AIM) return
        applyAim(facing = -aim.facing)
        publish()
    }

    fun nudgeAngle(delta: Float) {
        if (phase != Phase.PLAYER_AIM) return
        applyAim(angle = aim.angle + delta)
        publish()
    }

    fun nudgePower(delta: Float) {
        if (phase != Phase.PLAYER_AIM) return
        applyAim(power = aim.power + delta)
        publish()
    }

    fun selectWeapon(weapon: Weapon) {
        if (phase != Phase.PLAYER_AIM) return
        if (!hasAmmo(currentTeam, weapon)) return
        playerWeapon = weapon
        aim = aim.copy(weapon = weapon)
        publish()
    }

    fun firePlayer() {
        if (phase != Phase.PLAYER_AIM) return
        fireShot()
        publish()
    }

    fun update(dt: Float) {
        val delta = dt.coerceIn(0f, 0.05f)
        if (delta <= 0f) return
        time += delta
        decayWormFx(delta)
        updateEffects(delta)
        when (phase) {
            Phase.PLAYER_AIM -> Unit
            Phase.AI_THINKING -> {
                aiTimer -= delta
                if (aiTimer <= 0f) startAiAiming()
            }
            Phase.AI_AIMING -> updateAiAiming(delta)
            Phase.FLYING -> updateFlight(delta)
            Phase.SETTLING -> {
                updateWorms(delta)
                settleTimer -= delta
                if (settleTimer <= 0f && allWormsGrounded()) finishTurn()
            }
            Phase.GAME_OVER -> Unit
        }
        publish()
    }

    /** Convenience helper for tests and deterministic fast-forwarding. */
    fun advance(seconds: Float) {
        var left = seconds
        val step = 1f / 60f
        while (left > 0f) {
            update(min(step, left))
            left -= step
        }
    }

    // ---------------------------------------------------------------- setup & turns

    private fun createWorms() {
        val fractions = arrayOf(
            floatArrayOf(0.08f, 0.175f, 0.275f),
            floatArrayOf(0.725f, 0.825f, 0.92f),
        )
        val names = arrayOf(
            listOf("Bru", "Nela", "Pep"),
            listOf("Rex", "Fúria", "Ombra"),
        )
        for (team in 0..1) {
            for (i in 0 until WORMS_PER_TEAM) {
                val jitter = (rng.nextFloat() - 0.5f) * worldWidth * 0.018f
                val minX = WORM_RADIUS + 8f
                val maxX = worldWidth - WORM_RADIUS - 8f
                val x = (fractions[team][i] * worldWidth + jitter).coerceIn(minX, maxX)
                val y = terrain.surfaceY(x) - WORM_RADIUS
                worms.add(
                    Worm(
                        id = team * WORMS_PER_TEAM + i,
                        team = team,
                        name = names[team][i],
                        x = x,
                        y = y,
                        facing = if (team == TEAM_PLAYER) 1 else -1,
                    )
                )
            }
        }
    }

    private fun hasAmmo(team: Int, weapon: Weapon): Boolean = ammo[team][weapon.ordinal] != 0

    private fun activeWormOrNull(): Worm? = worms.firstOrNull { it.id == activeWormId }

    private fun selectNextWorm(team: Int): Worm {
        val teamWorms = worms.filter { it.team == team }
        var idx = activeIdx[team]
        for (step in 1..teamWorms.size) {
            val candidate = (idx + step).mod(teamWorms.size)
            if (teamWorms[candidate].alive) {
                activeIdx[team] = candidate
                activeWormId = teamWorms[candidate].id
                return teamWorms[candidate]
            }
        }
        activeIdx[team] = 0
        activeWormId = teamWorms.first().id
        return teamWorms.first()
    }

    private fun startTurn(team: Int) {
        currentTeam = team
        turnNumber++
        val worm = selectNextWorm(team)
        wind = rollWind()
        settleTimer = 0f
        motion = null
        projectileSnapshot = null
        trajectoryCache = emptyList()

        val enemy = worms.filter { it.alive && it.team != team }.minByOrNull { abs(it.x - worm.x) }
        val defaultFacing = if (enemy != null && enemy.x < worm.x) -1 else 1

        banner = Banner(
            title = if (team == TEAM_PLAYER) "TORN DELS BLAUS" else "TORN DE LA MÀQUINA",
            subtitle = "Cuc actiu: ${worm.name}",
            team = team,
            age = 0f,
            duration = 1.55f,
        )

        if (team == TEAM_PLAYER) {
            aiPlan = null
            if (!hasAmmo(team, playerWeapon)) playerWeapon = Weapon.BAZOOKA
            if (playerAngle !in MIN_ANGLE..MAX_ANGLE) playerAngle = 45f
            if (playerPower !in MIN_POWER..MAX_POWER) playerPower = 65f
            aim = AimState(playerAngle, playerPower, defaultFacing, playerWeapon)
            worm.facing = defaultFacing
            phase = Phase.PLAYER_AIM
        } else {
            val plan = planAiShot(worm)
            aiPlan = plan
            aim = aim.copy(weapon = plan.weapon, facing = plan.facing, angle = 52f, power = 42f)
            worm.facing = plan.facing
            aiTimer = difficulty.thinkTime + rng.nextFloat() * 0.25f
            phase = Phase.AI_THINKING
        }
    }

    private fun rollWind(): Float {
        var w = rng.nextFloat() * 2f - 1f
        if (abs(w) < 0.14f) {
            w = (if (w < 0f) -1f else 1f) * (0.14f + rng.nextFloat() * 0.2f)
        }
        return w
    }

    private fun applyAim(angle: Float? = null, power: Float? = null, facing: Int? = null) {
        val newAngle = angle?.coerceIn(MIN_ANGLE, MAX_ANGLE) ?: aim.angle
        val newPower = power?.coerceIn(MIN_POWER, MAX_POWER) ?: aim.power
        val newFacing = when {
            facing == null -> aim.facing
            facing >= 0 -> 1
            else -> -1
        }
        playerAngle = newAngle
        playerPower = newPower
        aim = aim.copy(angle = newAngle, power = newPower, facing = newFacing)
        if (newFacing != activeWormOrNull()?.facing) {
            activeWormOrNull()?.facing = newFacing
        }
    }

    // ---------------------------------------------------------------- shooting

    private fun currentTargets(): List<SimTarget> = worms.map {
        SimTarget(it.id, it.team, it.x, it.y, it.health, it.alive, WORM_RADIUS)
    }

    private fun fireShot() {
        val worm = activeWormOrNull() ?: return
        if (!worm.alive) return
        var weapon = aim.weapon
        if (!hasAmmo(currentTeam, weapon)) weapon = Weapon.BAZOOKA
        aim = aim.copy(
            weapon = weapon,
            angle = aim.angle.coerceIn(MIN_ANGLE, MAX_ANGLE),
            power = aim.power.coerceIn(MIN_POWER, MAX_POWER),
        )
        if (currentTeam == TEAM_PLAYER) {
            playerWeapon = weapon
            playerAngle = aim.angle
            playerPower = aim.power
        }
        worm.facing = aim.facing

        val remaining = ammo[currentTeam][weapon.ordinal]
        if (remaining > 0) ammo[currentTeam][weapon.ordinal] = remaining - 1
        if (currentTeam == TEAM_PLAYER) playerShots++ else aiShots++

        val origin = launchOrigin(worm.x, worm.y, aim.facing, aim.angle, weapon)
        val velocity = launchVelocity(aim.facing, aim.angle, aim.power, weapon)
        val dir = aimDirection(aim.facing, aim.angle)

        motion = ProjectileMotion(
            x = origin.x,
            y = origin.y,
            vx = velocity.x,
            vy = velocity.y,
            fuse = weapon.fuse,
            spin = 0f,
            age = 0f,
            ownerId = worm.id,
        )
        projectileWeapon = weapon
        projectileSnapshot = ProjectileState(weapon, origin.x, origin.y, velocity.x, velocity.y, weapon.fuse, 0f)
        flightTime = 0f
        trailTimer = 0f
        aiPlan = null
        phase = Phase.FLYING
        banner = null
        trajectoryCache = emptyList()

        spawnMuzzleFx(origin.x, origin.y, dir.x, dir.y)
        triggerShake(2.2f)
    }

    private fun updateFlight(dt: Float) {
        val current = motion
        if (current == null) {
            phase = Phase.SETTLING
            settleTimer = 0.6f
            return
        }
        val weapon = projectileWeapon
        flightTime += dt
        val previousX = current.x
        val previousY = current.y

        val result = advanceProjectile(current, weapon, dt, worldWidth, terrain, currentTargets(), wind)
        trailTimer += dt

        if (result.alive) {
            motion = result
            projectileSnapshot = ProjectileState(
                weapon, result.x, result.y, result.vx, result.vy, result.fuse, result.spin,
            )
            if (trailTimer >= trailInterval(weapon)) {
                trailTimer = 0f
                spawnTrail(weapon, previousX, previousY, result.vx, result.vy)
            }
            if (result.bounced) {
                spawnBounceFx(result.x, result.y + weapon.projectileRadius)
            }
            if (flightTime >= MAX_FLIGHT_TIME) {
                motion = null
                projectileSnapshot = null
                detonate(result.x, result.y, weapon)
                beginSettling()
            }
        } else if (result.exploded) {
            motion = null
            projectileSnapshot = null
            detonate(result.x, result.y, weapon)
            beginSettling()
        } else {
            motion = null
            projectileSnapshot = null
            floaters.add(
                Floater(worldWidth * 0.5f, 96f, "FORA!", 0xFFF1F6FB.toInt(), 0f, 1.25f, 1.15f)
            )
            beginSettling(0.65f)
        }
    }

    private fun beginSettling(delay: Float = 1.25f) {
        phase = Phase.SETTLING
        settleTimer = delay
        trajectoryCache = emptyList()
        aiPlan = null
    }

    private fun detonate(x: Float, y: Float, weapon: Weapon) {
        val radius = weapon.radius
        if (terrain.carve(x, y, radius)) {
            terrainSnapshot = TerrainSnapshot(terrain.width, terrain.heights.copyOf(), terrain.version)
        }
        spawnExplosionFx(x, y, weapon)
        explosions.add(ExplosionFx(x, y, radius, 0f, 0.48f))
        triggerShake(min(15f, radius * 0.2f))

        var hitEnemy = false
        for (w in worms) {
            if (!w.alive) continue
            val dx = w.x - x
            val dy = w.y - y
            val dist = hypot(dx, dy)
            val factor = damageFactor(weapon, dist)
            if (factor <= 0f) continue
            val dmg = (weapon.maxDamage * factor).roundToInt()
            if (dmg <= 0) continue

            w.health = (w.health - dmg).coerceAtLeast(0f)
            w.hitFlash = 1f
            if (w.team != currentTeam) hitEnemy = true
            floaters.add(
                Floater(
                    x = w.x,
                    y = w.y - 34f,
                    text = "-$dmg",
                    color = if (w.team == TEAM_PLAYER) 0xFFFF7A7A.toInt() else 0xFFFFE066.toInt(),
                    age = 0f,
                    maxAge = 1.25f,
                    scale = 1.05f,
                )
            )
            if (w.health <= 0f) {
                killWorm(w)
            } else {
                val inv = if (dist > 0.001f) 1f / dist else 0f
                val nx = if (dist > 0.001f) dx * inv else 0f
                val ny = if (dist > 0.001f) dy * inv else -1f
                val power = 140f + 260f * factor
                w.vx += nx * power
                w.vy += ny * power - 110f * factor - 60f
                w.grounded = false
            }
        }

        if (hitEnemy) {
            if (currentTeam == TEAM_PLAYER) playerHits++ else aiHits++
        }
    }

    private fun killWorm(w: Worm) {
        if (!w.alive) return
        w.alive = false
        w.health = 0f
        w.hitFlash = 0f
        w.vx = 0f
        w.vy = 0f
        w.grounded = true
        graves.add(Grave(w.x.coerceIn(14f, worldWidth - 14f), w.team))
        floaters.add(
            Floater(w.x, w.y - 46f, "ELIMINAT!", 0xFFFFD34E.toInt(), 0f, 1.55f, 1.15f)
        )
        val teamColors = if (w.team == TEAM_PLAYER) {
            intArrayOf(0xFF35A7FF.toInt(), 0xFF8FD6FF.toInt(), 0xFFFFFFFF.toInt())
        } else {
            intArrayOf(0xFFFF5A4E.toInt(), 0xFFFFA69E.toInt(), 0xFFFFFFFF.toInt())
        }
        repeat(22) {
            val ang = fxRng.nextFloat() * 6.2831855f
            val sp = 80f + fxRng.nextFloat() * 190f
            val l = rnd(0.45f, 0.95f)
            addParticle(
                Particle(
                    x = w.x + rnd(-6f, 6f),
                    y = w.y + rnd(-12f, 8f),
                    vx = kotlin.math.cos(ang) * sp,
                    vy = kotlin.math.sin(ang) * sp - 90f,
                    life = l,
                    maxLife = l,
                    size = rnd(3f, 7f),
                    kind = ParticleKind.PUFF,
                    color = teamColors[fxRng.nextInt(teamColors.size)],
                    gravity = 260f,
                    drag = 0.97f,
                )
            )
        }
        repeat(6) {
            val l = rnd(0.5f, 0.9f)
            addParticle(
                Particle(
                    x = w.x + rnd(-8f, 8f),
                    y = w.y + rnd(-10f, 6f),
                    vx = rnd(-50f, 50f),
                    vy = rnd(-70f, -15f),
                    life = l,
                    maxLife = l,
                    size = rnd(7f, 13f),
                    kind = ParticleKind.SMOKE,
                    color = smokeColors[fxRng.nextInt(smokeColors.size)],
                    gravity = -25f,
                    drag = 0.94f,
                )
            )
        }
    }

    private fun allWormsGrounded(): Boolean = worms.all { !it.alive || it.grounded }

    private fun finishTurn() {
        val playerAlive = worms.any { it.team == TEAM_PLAYER && it.alive }
        val aiAlive = worms.any { it.team == TEAM_AI && it.alive }
        if (!playerAlive || !aiAlive) {
            phase = Phase.GAME_OVER
            winnerTeam = when {
                playerAlive && !aiAlive -> TEAM_PLAYER
                aiAlive && !playerAlive -> TEAM_AI
                else -> -1
            }
            banner = null
            aiPlan = null
            projectileSnapshot = null
            motion = null
            trajectoryCache = emptyList()
            return
        }
        startTurn(1 - currentTeam)
    }

    // ---------------------------------------------------------------- worm physics

    private fun decayWormFx(dt: Float) {
        for (w in worms) {
            if (w.alive && w.hitFlash > 0f) {
                w.hitFlash = (w.hitFlash - dt * 3.5f).coerceAtLeast(0f)
            }
        }
    }

    private fun updateWorms(dt: Float) {
        for (w in worms) {
            if (!w.alive) continue
            if (w.grounded) {
                val targetY = terrain.surfaceY(w.x) - WORM_RADIUS
                if (targetY > w.y + 1.2f) {
                    w.grounded = false
                    w.vx = 0f
                    w.vy = 0f
                } else {
                    w.y = targetY
                }
                continue
            }

            w.vy += 720f * dt
            w.x += w.vx * dt
            w.y += w.vy * dt
            if (w.x < WORM_RADIUS + 3f) {
                w.x = WORM_RADIUS + 3f
                w.vx = 0f
            }
            if (w.x > worldWidth - WORM_RADIUS - 3f) {
                w.x = worldWidth - WORM_RADIUS - 3f
                w.vx = 0f
            }
            val ground = terrain.surfaceY(w.x)
            val floorY = ground - WORM_RADIUS
            if (w.y >= floorY) {
                val impact = w.vy
                w.y = floorY
                w.vy = 0f
                w.vx = 0f
                w.grounded = true
                if (impact > 430f) {
                    val dmg = ((impact - 430f) / 28f).roundToInt().coerceIn(1, 25)
                    w.health = (w.health - dmg).coerceAtLeast(0f)
                    floaters.add(Floater(w.x, w.y - 34f, "-$dmg", 0xFFFFB86B.toInt(), 0f, 1.1f))
                    if (w.health <= 0f) {
                        killWorm(w)
                        continue
                    }
                }
                if (impact > 160f) spawnDust(w.x, floorY + WORM_RADIUS)
            }
        }
    }

    // ---------------------------------------------------------------- AI

    private fun planAiShot(shooter: Worm): AiPlan {
        val targets = currentTargets()
        val enemies = targets.filter { it.alive && it.team != TEAM_AI }
        val toward = if (enemies.isEmpty()) -1 else {
            val nearest = enemies.minByOrNull { abs(it.x - shooter.x) }!!
            if (nearest.x >= shooter.x) 1 else -1
        }
        val bothSides = enemies.any { it.x < shooter.x } && enemies.any { it.x > shooter.x }
        val facings = if (bothSides) intArrayOf(1, -1) else intArrayOf(toward)

        val angles = floatArrayOf(
            8f, 12f, 16f, 20f, 24f, 28f, 32f, 36f, 40f, 44f, 48f,
            52f, 56f, 60f, 64f, 68f, 72f, 76f, 80f, 84f, 88f,
        )
        val powers = floatArrayOf(30f, 36f, 42f, 48f, 54f, 60f, 66f, 72f, 78f, 84f, 90f, 95f, 100f)

        var best: AiPlan? = null
        var bestScore = Float.NEGATIVE_INFINITY
        for (weapon in Weapon.entries) {
            if (!hasAmmo(TEAM_AI, weapon)) continue
            for (facing in facings) {
                for (angle in angles) {
                    val origin = launchOrigin(shooter.x, shooter.y, facing, angle, weapon)
                    for (power in powers) {
                        val velocity = launchVelocity(facing, angle, power, weapon)
                        val sim = simulateShot(
                            weapon, origin, velocity, wind, worldWidth, terrain, targets, shooter.id,
                        )
                        val score = scoreShot(sim, weapon, targets, shooter.id)
                        if (score > bestScore) {
                            bestScore = score
                            best = AiPlan(weapon, angle, power, facing)
                        }
                    }
                }
            }
        }

        val fallback = best ?: AiPlan(Weapon.BAZOOKA, 55f, 75f, toward)
        val angleError = (rng.nextFloat() * 2f - 1f) * difficulty.angleError
        val powerError = (rng.nextFloat() * 2f - 1f) * difficulty.powerError
        return fallback.copy(
            angle = (fallback.angle + angleError).coerceIn(8f, 88f),
            power = (fallback.power + powerError).coerceIn(MIN_POWER, MAX_POWER),
        )
    }

    private fun scoreShot(sim: ShotSimulation, weapon: Weapon, targets: List<SimTarget>, shooterId: Int): Float {
        if (!sim.exploded) return -60_000f - (if (sim.outOfBounds) 2_000f else 0f)
        var score = 0f
        var nearest = Float.MAX_VALUE
        for (t in targets) {
            if (!t.alive) continue
            val dist = hypot(t.x - sim.x, t.y - sim.y)
            val factor = damageFactor(weapon, dist)
            val rawDamage = weapon.maxDamage * factor
            if (t.team != TEAM_AI) {
                if (dist < nearest) nearest = dist
                if (rawDamage > 0f) {
                    score += rawDamage * 12f
                    if (rawDamage >= t.health) score += 220f
                }
            } else if (rawDamage > 0f) {
                score -= rawDamage * 26f
                if (rawDamage >= t.health) score -= 7_000f
                if (t.id == shooterId) score -= rawDamage * 14f
            }
        }
        if (nearest == Float.MAX_VALUE) nearest = 0f
        score -= (nearest - weapon.radius).coerceAtLeast(0f) * 0.3f
        score -= when (weapon) {
            Weapon.GRENADE -> 45f
            Weapon.MISSILE -> 25f
            else -> 0f
        }
        return score
    }

    private fun startAiAiming() {
        val plan = aiPlan ?: AiPlan(Weapon.BAZOOKA, 55f, 75f, 1)
        phase = Phase.AI_AIMING
        aiAimStartAngle = aim.angle
        aiAimTimer = 0f
        aiAimDuration = 0.78f
        aim = aim.copy(weapon = plan.weapon, facing = plan.facing)
        activeWormOrNull()?.facing = plan.facing
    }

    private fun updateAiAiming(dt: Float) {
        val plan = aiPlan
        aiAimTimer += dt
        val raw = (aiAimTimer / aiAimDuration).coerceIn(0f, 1f)
        val t = raw * raw * (3f - 2f * raw)
        if (plan == null) {
            fireShot()
            return
        }
        aim = aim.copy(
            angle = aiAimStartAngle + (plan.angle - aiAimStartAngle) * t,
            power = MIN_POWER + (plan.power - MIN_POWER) * t,
        )
        if (raw >= 1f) {
            aim = aim.copy(angle = plan.angle, power = plan.power, facing = plan.facing, weapon = plan.weapon)
            fireShot()
        }
    }

    // ---------------------------------------------------------------- effects

    private fun rnd(min: Float, max: Float): Float = min + fxRng.nextFloat() * (max - min)

    private fun addParticle(p: Particle) {
        if (particles.size >= 420) particles.removeAt(0)
        particles.add(p)
    }

    private fun triggerShake(amount: Float) {
        shake = max(shake, amount)
    }

    private fun trailInterval(weapon: Weapon): Float = when (weapon) {
        Weapon.BAZOOKA -> 0.035f
        Weapon.GRENADE -> 0.06f
        Weapon.MISSILE -> 0.02f
    }

    private fun spawnMuzzleFx(x: Float, y: Float, dirX: Float, dirY: Float) {
        repeat(5) {
            val speed = rnd(40f, 150f)
            val ang = Math.toDegrees(kotlin.math.atan2(dirY.toDouble(), dirX.toDouble())).toFloat() +
                rnd(-28f, 28f)
            val r = Math.toRadians(ang.toDouble())
            val l = rnd(0.16f, 0.32f)
            addParticle(
                Particle(
                    x = x, y = y,
                    vx = kotlin.math.cos(r).toFloat() * speed,
                    vy = kotlin.math.sin(r).toFloat() * speed,
                    life = l, maxLife = l,
                    size = rnd(3f, 6f),
                    kind = ParticleKind.FIRE,
                    color = fireColors[fxRng.nextInt(fireColors.size)],
                    gravity = -40f, drag = 0.93f,
                )
            )
        }
        repeat(4) {
            val l = rnd(0.35f, 0.6f)
            addParticle(
                Particle(
                    x = x, y = y,
                    vx = dirX * rnd(15f, 55f) + rnd(-15f, 15f),
                    vy = dirY * rnd(15f, 55f) + rnd(-15f, 15f),
                    life = l, maxLife = l,
                    size = rnd(3.5f, 6f),
                    kind = ParticleKind.SMOKE,
                    color = smokeColors[fxRng.nextInt(smokeColors.size)],
                    gravity = -18f, drag = 0.93f,
                )
            )
        }
    }

    private fun spawnTrail(weapon: Weapon, x: Float, y: Float, vx: Float, vy: Float) {
        val speed = hypot(vx, vy).coerceAtLeast(0.001f)
        val bx = x - vx / speed * 10f
        val by = y - vy / speed * 10f
        when (weapon) {
            Weapon.BAZOOKA -> {
                val l = rnd(0.28f, 0.5f)
                addParticle(
                    Particle(
                        x = bx + rnd(-2f, 2f), y = by + rnd(-2f, 2f),
                        vx = rnd(-16f, 16f) - vx / speed * 22f,
                        vy = rnd(-16f, 16f) - vy / speed * 22f,
                        life = l, maxLife = l,
                        size = rnd(3.2f, 5.6f),
                        kind = ParticleKind.SMOKE,
                        color = smokeColors[fxRng.nextInt(2)],
                        gravity = -14f, drag = 0.94f,
                    )
                )
            }
            Weapon.MISSILE -> {
                val lf = rnd(0.18f, 0.32f)
                addParticle(
                    Particle(
                        x = bx + rnd(-2f, 2f), y = by + rnd(-2f, 2f),
                        vx = -vx / speed * rnd(30f, 70f) + rnd(-20f, 20f),
                        vy = -vy / speed * rnd(30f, 70f) + rnd(-20f, 20f),
                        life = lf, maxLife = lf,
                        size = rnd(4.5f, 7.5f),
                        kind = ParticleKind.FIRE,
                        color = fireColors[fxRng.nextInt(fireColors.size)],
                        gravity = -50f, drag = 0.92f,
                    )
                )
                val ls = rnd(0.55f, 0.95f)
                addParticle(
                    Particle(
                        x = bx + rnd(-3f, 3f), y = by + rnd(-3f, 3f),
                        vx = -vx / speed * rnd(12f, 30f) + rnd(-14f, 14f),
                        vy = -vy / speed * rnd(12f, 30f) + rnd(-18f, 8f),
                        life = ls, maxLife = ls,
                        size = rnd(6f, 11f),
                        kind = ParticleKind.SMOKE,
                        color = smokeColors[3],
                        gravity = -20f, drag = 0.93f,
                    )
                )
            }
            Weapon.GRENADE -> {
                if (fxRng.nextFloat() < 0.65f) {
                    val l = rnd(0.2f, 0.35f)
                    addParticle(
                        Particle(
                            x = bx + rnd(-2f, 2f), y = by + rnd(-2f, 2f),
                            vx = rnd(-12f, 12f), vy = rnd(-14f, 6f),
                            life = l, maxLife = l,
                            size = rnd(2f, 3.4f),
                            kind = ParticleKind.SMOKE,
                            color = smokeColors[1],
                            gravity = -10f, drag = 0.94f,
                        )
                    )
                }
            }
        }
    }

    private fun spawnBounceFx(x: Float, y: Float) {
        repeat(5) {
            val l = rnd(0.25f, 0.45f)
            addParticle(
                Particle(
                    x = x + rnd(-3f, 3f), y = y + rnd(-2f, 1f),
                    vx = rnd(-45f, 45f), vy = rnd(-55f, -12f),
                    life = l, maxLife = l,
                    size = rnd(3f, 5.5f),
                    kind = ParticleKind.PUFF,
                    color = dirtColors[fxRng.nextInt(dirtColors.size)],
                    gravity = 120f, drag = 0.95f,
                )
            )
        }
    }

    private fun spawnDust(x: Float, y: Float) {
        repeat(6) {
            val l = rnd(0.3f, 0.55f)
            addParticle(
                Particle(
                    x = x + rnd(-10f, 10f), y = y - 2f,
                    vx = rnd(-55f, 55f), vy = rnd(-45f, -8f),
                    life = l, maxLife = l,
                    size = rnd(4f, 7f),
                    kind = ParticleKind.PUFF,
                    color = if (fxRng.nextBoolean()) 0xFFC9B28F.toInt() else 0xFF9C8668.toInt(),
                    gravity = 40f, drag = 0.94f,
                )
            )
        }
    }

    private fun spawnExplosionFx(x: Float, y: Float, weapon: Weapon) {
        val radius = weapon.radius
        val k = radius / 64f

        repeat(16) {
            val l = rnd(0.7f, 1.4f)
            addParticle(
                Particle(
                    x = x + rnd(-14f, 14f) * k, y = y + rnd(-14f, 14f) * k,
                    vx = rnd(-95f, 95f) * k, vy = rnd(-120f, 35f) * k,
                    life = l, maxLife = l,
                    size = rnd(9f, 19f) * k,
                    kind = ParticleKind.SMOKE,
                    color = smokeColors[fxRng.nextInt(smokeColors.size)],
                    gravity = -32f, drag = 0.93f,
                )
            )
        }
        repeat(15) {
            val ang = fxRng.nextFloat() * 6.2831855f
            val sp = rnd(35f, 150f) * k
            val l = rnd(0.25f, 0.55f)
            addParticle(
                Particle(
                    x = x + rnd(-5f, 5f), y = y + rnd(-5f, 5f),
                    vx = kotlin.math.cos(ang) * sp, vy = kotlin.math.sin(ang) * sp - 35f,
                    life = l, maxLife = l,
                    size = rnd(6f, 13f) * k,
                    kind = ParticleKind.FIRE,
                    color = fireColors[fxRng.nextInt(fireColors.size)],
                    gravity = -70f, drag = 0.93f,
                )
            )
        }
        repeat(28) {
            val ang = fxRng.nextFloat() * 6.2831855f
            val sp = rnd(160f, 520f) * k
            val l = rnd(0.3f, 0.72f)
            addParticle(
                Particle(
                    x = x + rnd(-3f, 3f), y = y + rnd(-3f, 3f),
                    vx = kotlin.math.cos(ang) * sp, vy = kotlin.math.sin(ang) * sp - 50f,
                    life = l, maxLife = l,
                    size = rnd(1.6f, 3.2f),
                    kind = ParticleKind.SPARK,
                    color = sparkColors[fxRng.nextInt(sparkColors.size)],
                    gravity = 430f, drag = 0.985f,
                )
            )
        }
        repeat(22) {
            val ang = rnd(-165f, -15f)
            val r = Math.toRadians(ang.toDouble())
            val sp = rnd(95f, 430f) * k
            val l = rnd(0.7f, 1.35f)
            addParticle(
                Particle(
                    x = x + rnd(-10f, 10f) * k, y = y + rnd(-6f, 6f) * k,
                    vx = kotlin.math.cos(r).toFloat() * sp,
                    vy = kotlin.math.sin(r).toFloat() * sp,
                    life = l, maxLife = l,
                    size = rnd(3f, 7f),
                    kind = ParticleKind.DIRT,
                    color = dirtColors[fxRng.nextInt(dirtColors.size)],
                    gravity = 620f, drag = 0.995f,
                    rotation = fxRng.nextFloat() * 6.28f,
                    spin = rnd(-10f, 10f),
                )
            )
        }
        repeat(12) {
            val ang = rnd(-160f, -20f)
            val r = Math.toRadians(ang.toDouble())
            val sp = rnd(80f, 360f) * k
            val l = rnd(0.65f, 1.2f)
            addParticle(
                Particle(
                    x = x + rnd(-12f, 12f) * k, y = y + rnd(-4f, 4f) * k,
                    vx = kotlin.math.cos(r).toFloat() * sp,
                    vy = kotlin.math.sin(r).toFloat() * sp,
                    life = l, maxLife = l,
                    size = rnd(3f, 6.5f),
                    kind = ParticleKind.GRASS,
                    color = grassColors[fxRng.nextInt(grassColors.size)],
                    gravity = 560f, drag = 0.995f,
                    rotation = fxRng.nextFloat() * 6.28f,
                    spin = rnd(-11f, 11f),
                )
            )
        }
    }

    private fun updateEffects(dt: Float) {
        var i = 0
        while (i < particles.size) {
            val p = particles[i]
            val life = p.life - dt
            if (life <= 0f) {
                particles.removeAt(i)
                continue
            }
            val drag = p.drag
            particles[i] = p.copy(
                x = p.x + p.vx * dt,
                y = p.y + p.vy * dt,
                vx = p.vx * drag,
                vy = (p.vy + p.gravity * dt) * drag,
                life = life,
                rotation = p.rotation + p.spin * dt,
            )
            i++
        }

        i = 0
        while (i < explosions.size) {
            val e = explosions[i]
            val age = e.age + dt
            if (age >= e.maxAge) explosions.removeAt(i) else {
                explosions[i] = e.copy(age = age)
                i++
            }
        }

        i = 0
        while (i < floaters.size) {
            val f = floaters[i]
            val age = f.age + dt
            if (age >= f.maxAge) floaters.removeAt(i) else {
                floaters[i] = f.copy(age = age, y = f.y - 24f * dt)
                i++
            }
        }

        val currentBanner = banner
        if (currentBanner != null) {
            val age = currentBanner.age + dt
            banner = if (age >= currentBanner.duration) null else currentBanner.copy(age = age)
        }

        shake = (shake - dt * 26f).coerceAtLeast(0f)
    }

    // ---------------------------------------------------------------- snapshot

    private var trajectoryCache: List<Vec2> = emptyList()

    private fun computeTrajectory(worm: Worm): List<Vec2> {
        val weapon = aim.weapon
        if (!hasAmmo(currentTeam, weapon)) return emptyList()
        val origin = launchOrigin(worm.x, worm.y, aim.facing, aim.angle, weapon)
        val velocity = launchVelocity(aim.facing, aim.angle, aim.power, weapon)
        return previewTrajectory(
            weapon, origin, velocity, wind, worldWidth, terrain, currentTargets(), worm.id,
        )
    }

    private fun publish() {
        val active = activeWormOrNull()
        val showTrajectory =
            (phase == Phase.PLAYER_AIM || phase == Phase.AI_AIMING) && active != null && active.alive
        trajectoryCache = if (showTrajectory) computeTrajectory(active!!) else emptyList()

        snapshot = GameSnapshot(
            phase = phase,
            currentTeam = currentTeam,
            activeWormId = activeWormId,
            activeWormName = active?.name ?: "",
            worms = worms.map {
                WormSnapshot(
                    id = it.id,
                    team = it.team,
                    name = it.name,
                    x = it.x,
                    y = it.y,
                    health = it.health,
                    maxHealth = MAX_HEALTH,
                    alive = it.alive,
                    facing = it.facing,
                    hitFlash = it.hitFlash,
                )
            },
            terrain = terrainSnapshot,
            graves = graves.toList(),
            wind = wind,
            aim = aim,
            projectile = projectileSnapshot,
            trajectory = trajectoryCache,
            particles = particles.toList(),
            explosions = explosions.toList(),
            floaters = floaters.toList(),
            banner = banner,
            shake = shake,
            playerAmmo = ammo[TEAM_PLAYER].toList(),
            aiAmmo = ammo[TEAM_AI].toList(),
            turnNumber = turnNumber,
            winnerTeam = winnerTeam,
            playerShots = playerShots,
            playerHits = playerHits,
            aiShots = aiShots,
            aiHits = aiHits,
            time = time,
            aiPlan = aiPlan,
        )
    }

    // ---------------------------------------------------------------- colours for FX

    private val smokeColors = intArrayOf(
        0xFFE9EEF2.toInt(),
        0xFFCBD5DF.toInt(),
        0xFF9AA7B4.toInt(),
        0xFF7B8794.toInt(),
    )
    private val fireColors = intArrayOf(
        0xFFFFF3B0.toInt(),
        0xFFFFD166.toInt(),
        0xFFFF9F1C.toInt(),
        0xFFFF6B2C.toInt(),
    )
    private val dirtColors = intArrayOf(
        0xFF8B5A2B.toInt(),
        0xFF6E4520.toInt(),
        0xFFA9713A.toInt(),
        0xFF5A3718.toInt(),
    )
    private val grassColors = intArrayOf(
        0xFF7ED957.toInt(),
        0xFF52B13A.toInt(),
        0xFFA7E86B.toInt(),
    )
    private val sparkColors = intArrayOf(
        0xFFFFF6C2.toInt(),
        0xFFFFD23F.toInt(),
        0xFFFFA02F.toInt(),
    )
}
