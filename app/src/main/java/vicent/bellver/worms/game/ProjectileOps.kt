package vicent.bellver.worms.game

import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class SimTarget(
    val id: Int,
    val team: Int,
    val x: Float,
    val y: Float,
    val health: Float,
    val alive: Boolean,
    val radius: Float = WORM_RADIUS,
)

data class ProjectileMotion(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val fuse: Float,
    val spin: Float,
    val age: Float,
    val ownerId: Int,
    val alive: Boolean = true,
    val exploded: Boolean = false,
    val bounced: Boolean = false,
    val hitWormId: Int? = null,
)

data class ShotSimulation(
    val exploded: Boolean,
    val x: Float,
    val y: Float,
    val outOfBounds: Boolean,
    val hitWormId: Int?,
)

fun aimDirection(facing: Int, angleDeg: Float): Vec2 {
    val r = Math.toRadians(angleDeg.toDouble())
    val fx = if (facing >= 0) 1f else -1f
    return Vec2(fx * cos(r).toFloat(), -sin(r).toFloat())
}

fun launchOrigin(wormX: Float, wormY: Float, facing: Int, angleDeg: Float, weapon: Weapon): Vec2 {
    val dir = aimDirection(facing, angleDeg)
    val dist = WORM_RADIUS + weapon.projectileRadius + 5f
    return Vec2(wormX + dir.x * dist, wormY - 8f + dir.y * dist)
}

fun launchVelocity(facing: Int, angleDeg: Float, powerPercent: Float, weapon: Weapon): Vec2 {
    val dir = aimDirection(facing, angleDeg)
    val speed = (powerPercent / 100f).coerceIn(0f, 1f) * weapon.maxSpeed
    return Vec2(dir.x * speed, dir.y * speed)
}

/** Fraction of the weapon's maximum damage dealt at [dist] from the blast center. */
fun damageFactor(weapon: Weapon, dist: Float): Float {
    if (dist >= weapon.radius) return 0f
    return (1f - dist / weapon.radius).coerceIn(0f, 1f)
}

/**
 * Advances one projectile. Shared by the live game and the AI simulation so
 * both always agree on physics, wind and collision behaviour.
 */
fun advanceProjectile(
    start: ProjectileMotion,
    weapon: Weapon,
    dt: Float,
    worldWidth: Int,
    terrain: Terrain,
    targets: List<SimTarget>,
    wind: Float,
): ProjectileMotion {
    if (!start.alive || start.exploded) return start

    var x = start.x
    var y = start.y
    var vx = start.vx
    var vy = start.vy
    var fuse = start.fuse
    var spin = start.spin
    var age = start.age

    val ax = wind * weapon.windFactor
    val speed = hypot(vx, vy)
    val steps = ceil((speed * dt / 3.0f).toDouble()).toInt().coerceIn(1, 24)
    val h = dt / steps
    val pr = weapon.projectileRadius
    val canBounce = weapon.bounce > 0f
    val worldH = terrain.height

    var alive = true
    var exploded = false
    var bounced = false
    var hitWormId: Int? = null

    for (i in 0 until steps) {
        vx += ax * h
        vy += weapon.gravity * h
        x += vx * h
        y += vy * h
        age += h
        if (weapon.fuse > 0f) {
            fuse -= h
            if (fuse <= 0f) {
                exploded = true
                alive = false
                break
            }
        }
        if (weapon == Weapon.GRENADE) {
            spin += vx / 44f * h
        }

        if (x < -40f || x > worldWidth + 40f || y > worldH + 60f) {
            alive = false
            break
        }

        if (!canBounce) {
            var hit: SimTarget? = null
            for (t in targets) {
                if (!t.alive) continue
                if (t.id == start.ownerId && age < 0.10f) continue
                val dx = t.x - x
                val dy = (t.y - 3f) - y
                val rr = t.radius + pr
                if (dx * dx + dy * dy <= rr * rr) {
                    hit = t
                    break
                }
            }
            if (hit != null) {
                // A direct hit detonates on the worm itself for full damage.
                x = hit.x
                y = hit.y
                exploded = true
                alive = false
                hitWormId = hit.id
                break
            }
        }

        val ground = terrain.surfaceY(x)
        if (y + pr * 0.55f >= ground) {
            if (canBounce) {
                val n = terrain.normalAt(x)
                y = ground - pr
                val vn = vx * n.x + vy * n.y
                if (vn < 0f) {
                    if (-vn > 55f) bounced = true
                    val j = -(1f + weapon.bounce) * vn
                    vx += j * n.x
                    vy += j * n.y
                }
                vx *= 0.86f
                vy *= 0.86f
                if (hypot(vx, vy) < 34f) {
                    vx = 0f
                    vy = 0f
                }
                break
            } else {
                y = ground - 1f
                exploded = true
                alive = false
                break
            }
        }
    }

    return start.copy(
        x = x,
        y = y,
        vx = vx,
        vy = vy,
        fuse = fuse,
        spin = spin,
        age = age,
        alive = alive && !exploded,
        exploded = exploded,
        bounced = bounced,
        hitWormId = hitWormId,
    )
}

fun simulateShot(
    weapon: Weapon,
    origin: Vec2,
    velocity: Vec2,
    wind: Float,
    worldWidth: Int,
    terrain: Terrain,
    targets: List<SimTarget>,
    ownerId: Int,
    maxTime: Float = MAX_FLIGHT_TIME,
): ShotSimulation {
    var s = ProjectileMotion(
        x = origin.x,
        y = origin.y,
        vx = velocity.x,
        vy = velocity.y,
        fuse = weapon.fuse,
        spin = 0f,
        age = 0f,
        ownerId = ownerId,
    )
    val dt = 1f / 60f
    var t = 0f
    while (s.alive && t < maxTime) {
        s = advanceProjectile(s, weapon, dt, worldWidth, terrain, targets, wind)
        t += dt
    }
    if (s.alive) {
        // The live engine detonates shots that stay airborne for too long.
        return ShotSimulation(true, s.x, s.y, outOfBounds = false, hitWormId = null)
    }
    return ShotSimulation(
        exploded = s.exploded,
        x = s.x,
        y = s.y,
        outOfBounds = !s.exploded,
        hitWormId = s.hitWormId,
    )
}

/** Dotted aim preview: sampled points until impact or [maxTime]. */
fun previewTrajectory(
    weapon: Weapon,
    origin: Vec2,
    velocity: Vec2,
    wind: Float,
    worldWidth: Int,
    terrain: Terrain,
    targets: List<SimTarget>,
    ownerId: Int,
    maxTime: Float = 3.4f,
): List<Vec2> {
    var s = ProjectileMotion(
        x = origin.x,
        y = origin.y,
        vx = velocity.x,
        vy = velocity.y,
        fuse = weapon.fuse,
        spin = 0f,
        age = 0f,
        ownerId = ownerId,
    )
    val points = ArrayList<Vec2>(64)
    val dt = 1f / 60f
    var t = 0f
    var nextSample = 0.12f
    while (s.alive && t < maxTime) {
        s = advanceProjectile(s, weapon, dt, worldWidth, terrain, targets, wind)
        t += dt
        if (s.alive && t >= nextSample) {
            points.add(Vec2(s.x, s.y))
            nextSample += 0.075f
            if (points.size >= 46) break
        }
    }
    return points
}
