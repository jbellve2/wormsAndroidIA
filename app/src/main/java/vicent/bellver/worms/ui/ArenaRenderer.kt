package vicent.bellver.worms.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import vicent.bellver.worms.game.Floater
import vicent.bellver.worms.game.Particle
import vicent.bellver.worms.game.ParticleKind
import vicent.bellver.worms.game.Phase
import vicent.bellver.worms.game.ProjectileState
import vicent.bellver.worms.game.TerrainSnapshot
import vicent.bellver.worms.game.WORLD_HEIGHT
import vicent.bellver.worms.game.WORM_RADIUS
import vicent.bellver.worms.game.Weapon
import vicent.bellver.worms.game.WormSnapshot
import vicent.bellver.worms.game.aimDirection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal fun terrainSurfaceY(terrain: TerrainSnapshot, x: Float): Float {
    val n = terrain.width
    if (n <= 1) return WORLD_HEIGHT - terrain.heights[0]
    val cx = x.coerceIn(0f, (n - 1).toFloat())
    val i = cx.toInt().coerceAtMost(n - 2)
    val f = cx - i
    return WORLD_HEIGHT - (terrain.heights[i] * (1f - f) + terrain.heights[i + 1] * f)
}

// ------------------------------------------------------------------ sky & scenery

internal fun DrawScope.drawSky() {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF258BD3), Color(0xFF59BEEB), Color(0xFF9FE0F7), Color(0xFFD8F5FF)),
            startY = 0f,
            endY = size.height,
        ),
        topLeft = Offset.Zero,
        size = size,
    )
}

private data class CloudSpec(val xFrac: Float, val y: Float, val scale: Float, val speed: Float, val alpha: Float)

private val clouds = listOf(
    CloudSpec(0.08f, 78f, 1.0f, 5.0f, 0.72f),
    CloudSpec(0.36f, 124f, 0.66f, 3.4f, 0.55f),
    CloudSpec(0.62f, 58f, 0.82f, 4.3f, 0.68f),
    CloudSpec(0.88f, 132f, 0.58f, 2.8f, 0.5f),
)

internal fun DrawScope.drawSun(worldWidth: Float) {
    val sunX = worldWidth * 0.81f
    val sunY = 60f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF2B0).copy(alpha = 0.62f),
                Color(0xFFFFE38A).copy(alpha = 0.2f),
                Color.Transparent,
            ),
            center = Offset(sunX, sunY),
            radius = 118f,
        ),
        radius = 118f,
        center = Offset(sunX, sunY),
    )
    drawCircle(Color(0xFFFFF4C4), radius = 27f, center = Offset(sunX, sunY))
    drawCircle(Color(0xFFFFE48F), radius = 20f, center = Offset(sunX, sunY))
}

internal fun DrawScope.drawClouds(worldWidth: Float, time: Float) {
    val span = worldWidth + 320f
    for (c in clouds) {
        val x = ((c.xFrac * span + time * c.speed) % span + span) % span - 160f
        drawCloud(x, c.y, c.scale, c.alpha)
    }
}

private fun DrawScope.drawCloud(x: Float, y: Float, scale: Float, alpha: Float) {
    val color = Color.White.copy(alpha = alpha)
    drawRoundRect(
        color = color,
        topLeft = Offset(x - 62f * scale, y - 6f * scale),
        size = Size(124f * scale, 26f * scale),
        cornerRadius = CornerRadius(13f * scale, 13f * scale),
    )
    drawCircle(color, radius = 24f * scale, center = Offset(x - 30f * scale, y - 2f * scale))
    drawCircle(color, radius = 31f * scale, center = Offset(x + 2f * scale, y - 14f * scale))
    drawCircle(color, radius = 21f * scale, center = Offset(x + 34f * scale, y - 2f * scale))
    drawCircle(Color.White.copy(alpha = alpha * 0.55f), radius = 18f * scale, center = Offset(x - 6f * scale, y - 22f * scale))
}

internal fun DrawScope.drawHills(worldWidth: Float) {
    val w = max(worldWidth + 30f, size.width / (size.height / WORLD_HEIGHT) + 30f)

    val far = Path()
    far.moveTo(0f, WORLD_HEIGHT)
    var x = 0f
    while (x <= w) {
        val y = 258f - 40f * sin(x / (worldWidth * 0.19f) + 0.4f) - 16f * sin(x / (worldWidth * 0.071f) + 1.9f)
        far.lineTo(x, y)
        x += 16f
    }
    far.lineTo(x, WORLD_HEIGHT)
    far.close()
    drawPath(
        path = far,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF93D9CC), Color(0xFF67B9AA)),
            startY = 170f,
            endY = WORLD_HEIGHT,
        ),
    )

    val near = Path()
    near.moveTo(0f, WORLD_HEIGHT)
    x = 0f
    while (x <= w) {
        val y = 281f - 34f * sin(x / (worldWidth * 0.13f) + 2.2f) - 13f * sin(x / (worldWidth * 0.05f) + 0.3f)
        near.lineTo(x, y)
        x += 16f
    }
    near.lineTo(x, WORLD_HEIGHT)
    near.close()
    drawPath(
        path = near,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF56B195), Color(0xFF3D927B)),
            startY = 200f,
            endY = WORLD_HEIGHT,
        ),
    )
}

// ------------------------------------------------------------------ terrain

private fun terrainPath(terrain: TerrainSnapshot, rightEdge: Float): Path {
    val n = terrain.width
    val path = Path()
    path.moveTo(0f, WORLD_HEIGHT - terrain.heights[0])
    for (i in 1 until n) {
        path.lineTo(i.toFloat(), WORLD_HEIGHT - terrain.heights[i])
    }
    val edge = max(n.toFloat(), rightEdge)
    val lastY = WORLD_HEIGHT - terrain.heights[n - 1]
    path.lineTo(edge, lastY)
    path.lineTo(edge, WORLD_HEIGHT)
    path.lineTo(0f, WORLD_HEIGHT)
    path.close()
    return path
}

private fun hash2(i: Int, j: Int): Float {
    var h = i * 374761393 + j * 668265263
    h = (h xor (h shr 13)) * 1274126177
    h = h xor (h shr 16)
    return (h and 0x7FFFFFFF) / 2147483647f
}

internal fun DrawScope.drawTerrain(terrain: TerrainSnapshot, rightEdge: Float) {
    val body = terrainPath(terrain, rightEdge)
    val n = terrain.width
    val span = max(rightEdge, n.toFloat())

    drawPath(
        path = body,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF9A6234), Color(0xFF7B4A25), Color(0xFF573218), Color(0xFF3B2110)),
            startY = 170f,
            endY = WORLD_HEIGHT,
        ),
    )

    clipPath(body) {
        // Wavy geological strata.
        val strataY = floatArrayOf(246f, 278f, 308f, 334f, 354f)
        for ((index, baseY) in strataY.withIndex()) {
            val path = Path()
            var x = -10f
            var first = true
            while (x <= span + 20f) {
                val y = baseY + 6f * sin(x * 0.021f + index * 1.7f) + 3f * sin(x * 0.052f + index * 0.9f)
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
                x += 16f
            }
            drawPath(
                path = path,
                color = if (index % 2 == 0) Color(0xFF2C180A).copy(alpha = 0.22f) else Color(0xFFFFD08F).copy(alpha = 0.12f),
                style = Stroke(width = 6f + index, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        // Small buried pebbles, only where they are below the surface.
        var gx = 18
        var row = 0
        while (gx < span.toInt()) {
            var gy = 220
            var col = 0
            while (gy < WORLD_HEIGHT - 8) {
                val h1 = hash2(gx, gy)
                val h2 = hash2(gy + 7, gx + 3)
                val px = gx + h1 * 26f
                val py = gy + h2 * 22f
                val surf = terrainSurfaceY(terrain, px)
                if (py > surf + 12f && py < WORLD_HEIGHT - 8f) {
                    val r = 1.6f + h1 * 2.8f
                    val color = if (h2 > 0.5f) Color(0xFFD5A36C).copy(alpha = 0.32f) else Color(0xFF2A1609).copy(alpha = 0.3f)
                    drawOval(
                        color = color,
                        topLeft = Offset(px - r * 1.4f, py - r * 0.8f),
                        size = Size(r * 2.8f, r * 1.6f),
                    )
                }
                gy += 34
                col++
            }
            gx += 42
            row++
        }

        // Lush grass edge, painted inside the terrain clip.
        val grassLine = Path()
        grassLine.moveTo(0f, WORLD_HEIGHT - terrain.heights[0] + 2f)
        for (i in 1 until n) {
            grassLine.lineTo(i.toFloat(), WORLD_HEIGHT - terrain.heights[i] + 2f)
        }
        val edge = max(n.toFloat(), rightEdge)
        grassLine.lineTo(edge, WORLD_HEIGHT - terrain.heights[n - 1] + 2f)

        drawPath(grassLine, color = Color(0xFF2E7B32), style = Stroke(width = 12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(grassLine, color = Color(0xFF63CB48), style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(grassLine, color = Color(0xFFA9ED6F), style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

internal fun DrawScope.drawGraves(graves: List<vicent.bellver.worms.game.Grave>, terrain: TerrainSnapshot) {
    for (g in graves) {
        val x = g.x
        val ground = terrainSurfaceY(terrain, x)
        val teamColor = if (g.team == 0) GamePalette.Player else GamePalette.Ai
        drawOval(Color(0x33000000), topLeft = Offset(x - 17f, ground - 5f), size = Size(34f, 9f))
        drawRoundRect(
            color = Color(0xFFB4BEC8),
            topLeft = Offset(x - 10.5f, ground - 29f),
            size = Size(21f, 30f),
            cornerRadius = CornerRadius(10f, 10f),
        )
        drawRoundRect(
            color = Color(0xFF7C8894),
            topLeft = Offset(x - 10.5f, ground - 29f),
            size = Size(21f, 30f),
            cornerRadius = CornerRadius(10f, 10f),
            style = Stroke(width = 1.8f),
        )
        drawRoundRect(
            color = Color(0xFF8E99A5),
            topLeft = Offset(x - 14f, ground - 7f),
            size = Size(28f, 7f),
            cornerRadius = CornerRadius(2f, 2f),
        )
        drawRoundRect(
            color = teamColor.copy(alpha = 0.9f),
            topLeft = Offset(x - 5.5f, ground - 22.5f),
            size = Size(11f, 4.5f),
            cornerRadius = CornerRadius(2.2f, 2.2f),
        )
        drawLine(
            color = Color(0xFFE9EEF2).copy(alpha = 0.85f),
            start = Offset(x, ground - 16f),
            end = Offset(x, ground - 10f),
            strokeWidth = 1.8f,
            cap = StrokeCap.Round,
        )
    }
}

// ------------------------------------------------------------------ worms

private data class WormLook(
    val main: Color,
    val light: Color,
    val dark: Color,
    val accent: Color,
    val helmet: Color,
)

private val playerLook = WormLook(
    main = GamePalette.Player,
    light = GamePalette.PlayerLight,
    dark = GamePalette.PlayerDark,
    accent = GamePalette.Gold,
    helmet = Color(0xFF1E6FB5),
)

private val aiLook = WormLook(
    main = GamePalette.Ai,
    light = GamePalette.AiLight,
    dark = GamePalette.AiDark,
    accent = Color(0xFF2C323B),
    helmet = Color(0xFF3A4552),
)

internal fun DrawScope.drawWorm(
    worm: WormSnapshot,
    isActive: Boolean,
    time: Float,
    phase: Phase,
    aiming: Boolean,
    aimFacing: Int,
    aimAngle: Float,
) {
    val look = if (worm.team == 0) playerLook else aiLook
    val x = worm.x
    val y = worm.y
    val outline = Color(0xE60A1E2E)

    // Soft shadow on the ground under the worm.
    drawOval(
        color = Color(0x3D000000),
        topLeft = Offset(x - 19f, y + WORM_RADIUS - 4f),
        size = Size(38f, 9f),
    )

    // Tail and body segments (drawn back to front).
    drawCircle(look.main, radius = 11f, center = Offset(x, y + 10f))
    drawCircle(outline, radius = 11f, center = Offset(x, y + 10f), style = Stroke(2.5f))
    drawCircle(look.main, radius = 12.2f, center = Offset(x - 1f, y + 1f))
    drawCircle(outline, radius = 12.2f, center = Offset(x - 1f, y + 1f), style = Stroke(2.5f))
    drawCircle(look.main, radius = 12f, center = Offset(x, y - 8f))
    drawCircle(outline, radius = 12f, center = Offset(x, y - 8f), style = Stroke(2.5f))

    // Light belly spots.
    drawCircle(look.light.copy(alpha = 0.38f), radius = 4.2f, center = Offset(x - 4.5f, y + 10f))
    drawCircle(look.light.copy(alpha = 0.32f), radius = 4.8f, center = Offset(x - 5.5f, y + 1f))
    drawCircle(look.light.copy(alpha = 0.28f), radius = 4.4f, center = Offset(x - 4.6f, y - 8f))

    // Belt.
    drawRoundRect(
        color = look.accent,
        topLeft = Offset(x - 11.4f, y - 4f),
        size = Size(22.8f, 5.8f),
        cornerRadius = CornerRadius(2.9f, 2.9f),
    )
    drawRoundRect(
        color = outline.copy(alpha = 0.55f),
        topLeft = Offset(x - 11.4f, y - 4f),
        size = Size(22.8f, 5.8f),
        cornerRadius = CornerRadius(2.9f, 2.9f),
        style = Stroke(1.2f),
    )

    // Head.
    drawCircle(look.main, radius = 13.2f, center = Offset(x, y - 18f))
    drawCircle(outline, radius = 13.2f, center = Offset(x, y - 18f), style = Stroke(2.5f))
    drawOval(
        color = look.light.copy(alpha = 0.32f),
        topLeft = Offset(x - 8.5f, y - 14f),
        size = Size(10f, 5f),
    )

    // Helmet dome, rim and emblem.
    drawArc(
        color = look.helmet,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(x - 14.8f, y - 34f),
        size = Size(29.6f, 25f),
    )
    drawArc(
        color = outline,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(x - 14.8f, y - 34f),
        size = Size(29.6f, 25f),
        style = Stroke(2.3f),
    )
    drawRoundRect(
        color = look.accent,
        topLeft = Offset(x - 16f, y - 24f),
        size = Size(32f, 5.8f),
        cornerRadius = CornerRadius(2.9f, 2.9f),
    )
    drawRoundRect(
        color = outline,
        topLeft = Offset(x - 16f, y - 24f),
        size = Size(32f, 5.8f),
        cornerRadius = CornerRadius(2.9f, 2.9f),
        style = Stroke(1.8f),
    )
    drawCircle(look.accent, radius = 2.4f, center = Offset(x, y - 29.5f))

    // Eyes, pupils and smile follow the facing direction.
    val dir = if (worm.facing >= 0) 1f else -1f
    val eyeY = y - 19.8f
    for (side in floatArrayOf(-4.9f, 4.9f)) {
        val ex = x + dir * 2.6f + side
        drawCircle(Color.White, radius = 4.9f, center = Offset(ex, eyeY))
        drawCircle(look.dark.copy(alpha = 0.6f), radius = 4.9f, center = Offset(ex, eyeY), style = Stroke(1.2f))
        drawCircle(Color(0xFF0B1F2E), radius = 2.35f, center = Offset(ex + dir * 1.7f, eyeY + 0.4f))
        drawCircle(Color.White.copy(alpha = 0.92f), radius = 0.85f, center = Offset(ex + dir * 1.7f - 0.6f, eyeY - 0.5f))
    }
    drawArc(
        color = outline,
        startAngle = 25f,
        sweepAngle = 130f,
        useCenter = false,
        topLeft = Offset(x + dir * 2.6f - 4.6f, y - 17.2f),
        size = Size(9.2f, 5.4f),
        style = Stroke(1.7f, cap = StrokeCap.Round),
    )

    // Launcher held by the active worm while aiming.
    if (isActive && aiming && (phase == Phase.PLAYER_AIM || phase == Phase.AI_THINKING || phase == Phase.AI_AIMING)) {
        val d = aimDirection(aimFacing, aimAngle)
        val sx = x + d.x * 7f
        val sy = y - 16f + d.y * 7f
        val ex = x + d.x * 31f
        val ey = y - 16f + d.y * 31f
        drawLine(color = outline, start = Offset(sx, sy), end = Offset(ex, ey), strokeWidth = 7.2f, cap = StrokeCap.Round)
        drawLine(color = Color(0xFF5D6D7E), start = Offset(sx, sy), end = Offset(ex, ey), strokeWidth = 4.4f, cap = StrokeCap.Round)
        drawLine(
            color = look.light.copy(alpha = 0.75f),
            start = Offset(sx, sy - 1f),
            end = Offset(ex, ey - 1f),
            strokeWidth = 1.3f,
            cap = StrokeCap.Round,
        )
        drawCircle(look.accent, radius = 3.6f, center = Offset(ex, ey))
        drawCircle(outline, radius = 3.6f, center = Offset(ex, ey), style = Stroke(1.4f))
    }

    // White flash when damaged.
    if (worm.hitFlash > 0f) {
        val a = worm.hitFlash.coerceIn(0f, 1f) * 0.65f
        drawCircle(Color.White.copy(alpha = a), radius = 12.4f, center = Offset(x, y - 8f))
        drawCircle(Color.White.copy(alpha = a), radius = 12.4f, center = Offset(x, y + 1f))
        drawCircle(Color.White.copy(alpha = a), radius = 13.4f, center = Offset(x, y - 18f))
    }

    // Health bar.
    val barW = 38f
    val barH = 6.4f
    val barX = x - barW / 2f
    val barY = y - 48f
    drawRoundRect(
        color = Color(0xCC0A1724),
        topLeft = Offset(barX - 1.2f, barY - 1.2f),
        size = Size(barW + 2.4f, barH + 2.4f),
        cornerRadius = CornerRadius(4.2f, 4.2f),
    )
    val frac = (worm.health / worm.maxHealth).coerceIn(0f, 1f)
    val hpColor = when {
        frac > 0.5f -> GamePalette.Green
        frac > 0.25f -> GamePalette.Gold
        else -> GamePalette.Red
    }
    if (frac > 0f) {
        drawRoundRect(
            color = hpColor,
            topLeft = Offset(barX, barY),
            size = Size((barW * frac).coerceAtLeast(3f), barH),
            cornerRadius = CornerRadius(3.2f, 3.2f),
        )
    }
    if (isActive) {
        drawRoundRect(
            color = GamePalette.Gold,
            topLeft = Offset(barX - 2f, barY - 2f),
            size = Size(barW + 4f, barH + 4f),
            cornerRadius = CornerRadius(5f, 5f),
            style = Stroke(1.3f),
        )
        val bob = sin(time * 5.5f) * 2.6f
        val tipY = barY - 9f + bob
        val arrow = Path().apply {
            moveTo(x, tipY + 8f)
            lineTo(x - 7.5f, tipY - 1.5f)
            lineTo(x + 7.5f, tipY - 1.5f)
            close()
        }
        drawPath(arrow, color = GamePalette.Gold)
        drawPath(
            arrow,
            color = Color(0xCC3A2400),
            style = Stroke(1.8f, join = StrokeJoin.Round, cap = StrokeCap.Round),
        )
    }
}

// ------------------------------------------------------------------ aim dots, projectile, FX

internal fun DrawScope.drawTrajectory(points: List<vicent.bellver.worms.game.Vec2>, team: Int, time: Float) {
    if (points.isEmpty()) return
    val base = if (team == 0) Color(0xFFFFF176) else Color(0xFFFF8A65)
    val count = points.size
    for (i in 0 until count) {
        val p = points[i]
        val t = i.toFloat() / count
        val pulse = 0.86f + 0.14f * sin(time * 7f - i * 0.55f)
        val alpha = ((1f - t) * 0.82f + 0.22f).coerceAtMost(0.98f) * pulse
        val radius = 3.5f - 1.6f * t
        drawCircle(Color(0x8C081524), radius = radius + 1.15f, center = Offset(p.x + 0.65f, p.y + 1.1f))
        drawCircle(base.copy(alpha = alpha), radius = radius, center = Offset(p.x, p.y))
        drawCircle(Color.White.copy(alpha = alpha * 0.72f), radius = radius * 0.44f, center = Offset(p.x, p.y))
    }
}

internal fun DrawScope.drawProjectile(p: ProjectileState, time: Float) {
    val angleDeg = Math.toDegrees(atan2(p.vy.toDouble(), p.vx.toDouble())).toFloat()
    when (p.weapon) {
        Weapon.GRENADE -> {
            rotate(degrees = Math.toDegrees(p.spin.toDouble()).toFloat(), pivot = Offset(p.x, p.y)) {
                drawGrenadeBody(p.x, p.y, time, p.fuse)
            }
        }
        Weapon.BAZOOKA -> rotate(degrees = angleDeg, pivot = Offset(p.x, p.y)) {
            drawRocket(p.x, p.y, time, scale = 1f, body = Color(0xFF5F7F3C), nose = Color(0xFFE6402F))
        }
        Weapon.MISSILE -> rotate(degrees = angleDeg, pivot = Offset(p.x, p.y)) {
            drawRocket(p.x, p.y, time, scale = 1.36f, body = Color(0xFFE25A2B), nose = Color(0xFFFFD34E))
        }
    }
}

private fun DrawScope.drawRocket(x: Float, y: Float, time: Float, scale: Float, body: Color, nose: Color) {
    val flick = sin(time * 47f) * 1.8f
    // Exhaust flame.
    val flame = Path().apply {
        moveTo(x - 8f * scale, y - 3.4f * scale)
        lineTo(x - (18f + flick) * scale, y)
        lineTo(x - 8f * scale, y + 3.4f * scale)
        close()
    }
    drawPath(flame, color = Color(0xFFFF7A1A))
    val flameInner = Path().apply {
        moveTo(x - 8f * scale, y - 1.8f * scale)
        lineTo(x - (13f + flick * 0.5f) * scale, y)
        lineTo(x - 8f * scale, y + 1.8f * scale)
        close()
    }
    drawPath(flameInner, color = Color(0xFFFFE36B))
    // Fins.
    val finTop = Path().apply {
        moveTo(x - 4f * scale, y - 3f * scale)
        lineTo(x - 11f * scale, y - 8f * scale)
        lineTo(x - 8.5f * scale, y - 2.5f * scale)
        close()
    }
    drawPath(finTop, color = Color(0xFF32404D))
    val finBottom = Path().apply {
        moveTo(x - 4f * scale, y + 3f * scale)
        lineTo(x - 11f * scale, y + 8f * scale)
        lineTo(x - 8.5f * scale, y + 2.5f * scale)
        close()
    }
    drawPath(finBottom, color = Color(0xFF32404D))
    // Body.
    drawRoundRect(
        color = body,
        topLeft = Offset(x - 10f * scale, y - 3.8f * scale),
        size = Size(19f * scale, 7.6f * scale),
        cornerRadius = CornerRadius(3f * scale, 3f * scale),
    )
    drawRoundRect(
        color = Color(0xFF13212E),
        topLeft = Offset(x - 10f * scale, y - 3.8f * scale),
        size = Size(19f * scale, 7.6f * scale),
        cornerRadius = CornerRadius(3f * scale, 3f * scale),
        style = Stroke(1.3f * scale),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.35f),
        start = Offset(x - 6f * scale, y - 1.8f * scale),
        end = Offset(x + 5f * scale, y - 1.8f * scale),
        strokeWidth = 1.3f * scale,
        cap = StrokeCap.Round,
    )
    // Nose cone.
    val cone = Path().apply {
        moveTo(x + 8f * scale, y - 3.8f * scale)
        lineTo(x + 17f * scale, y)
        lineTo(x + 8f * scale, y + 3.8f * scale)
        close()
    }
    drawPath(cone, color = nose)
    drawPath(
        cone,
        color = Color(0xFF13212E),
        style = Stroke(1.3f * scale, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawGrenadeBody(x: Float, y: Float, time: Float, fuse: Float) {
    drawCircle(Color(0xFF3D5C33), radius = 6.2f, center = Offset(x, y))
    drawCircle(Color(0xFF152510), radius = 6.2f, center = Offset(x, y), style = Stroke(1.5f))
    drawLine(Color(0xFF152510).copy(alpha = 0.65f), Offset(x - 4.4f, y), Offset(x + 4.4f, y), strokeWidth = 1.1f)
    drawLine(Color(0xFF152510).copy(alpha = 0.65f), Offset(x, y - 4.4f), Offset(x, y + 4.4f), strokeWidth = 1.1f)
    drawCircle(Color.White.copy(alpha = 0.28f), radius = 1.7f, center = Offset(x - 2.4f, y - 2.6f))
    drawRoundRect(
        color = Color(0xFFAAB4BE),
        topLeft = Offset(x - 2.8f, y - 8.8f),
        size = Size(5.6f, 3.6f),
        cornerRadius = CornerRadius(1.2f, 1.2f),
    )
    drawRoundRect(
        color = Color(0xFF152510),
        topLeft = Offset(x - 2.8f, y - 8.8f),
        size = Size(5.6f, 3.6f),
        cornerRadius = CornerRadius(1.2f, 1.2f),
        style = Stroke(1.1f),
    )
    val rate = if (fuse in 0f..0.8f) 28f else 11f
    val spark = 1.9f + 0.9f * sin(time * rate)
    val sparkColor = if (fuse in 0f..0.8f) Color(0xFFFF5A2B) else Color(0xFFFFD34E)
    drawCircle(sparkColor.copy(alpha = 0.45f), radius = spark + 2f, center = Offset(x, y - 10.6f))
    drawCircle(sparkColor, radius = spark, center = Offset(x, y - 10.6f))
}

internal fun DrawScope.drawTrajectoryAndExplosions(
    explosions: List<vicent.bellver.worms.game.ExplosionFx>,
) {
    for (e in explosions) {
        val t = (e.age / e.maxAge).coerceIn(0f, 1f)
        val fade = 1f - t
        val radius = e.radius * (0.55f + 0.65f * t)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.95f * fade),
                    Color(0xFFFFE066).copy(alpha = 0.85f * fade),
                    Color(0xFFFF8A1F).copy(alpha = 0.55f * fade),
                    Color(0xFFFF5A1F).copy(alpha = 0f),
                ),
                center = Offset(e.x, e.y),
                radius = radius,
            ),
            radius = radius,
            center = Offset(e.x, e.y),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.8f * fade),
            radius = e.radius * (0.3f + 0.85f * t),
            center = Offset(e.x, e.y),
            style = Stroke(width = 0.8f + 3.2f * fade),
        )
    }
}

internal fun DrawScope.drawParticles(particles: List<Particle>) {
    for (p in particles) {
        val ratio = (p.life / p.maxLife).coerceIn(0f, 1f)
        val color = Color(p.color)
        when (p.kind) {
            ParticleKind.SMOKE -> {
                val r = p.size * (1.2f + 0.55f * (1f - ratio))
                drawCircle(color.copy(alpha = 0.55f * ratio), radius = r, center = Offset(p.x, p.y))
                drawCircle(Color.White.copy(alpha = 0.2f * ratio), radius = r * 0.55f, center = Offset(p.x - r * 0.2f, p.y - r * 0.25f))
            }
            ParticleKind.FIRE -> {
                val r = p.size * (0.45f + 0.6f * ratio)
                drawCircle(color.copy(alpha = ratio.coerceAtMost(1f)), radius = r, center = Offset(p.x, p.y))
            }
            ParticleKind.SPARK -> {
                val tailX = p.x - p.vx * 0.022f
                val tailY = p.y - p.vy * 0.022f
                drawLine(
                    color = color.copy(alpha = ratio.coerceAtMost(1f)),
                    start = Offset(p.x, p.y),
                    end = Offset(tailX, tailY),
                    strokeWidth = p.size,
                    cap = StrokeCap.Round,
                )
            }
            ParticleKind.DIRT, ParticleKind.GRASS -> {
                rotate(degrees = Math.toDegrees(p.rotation.toDouble()).toFloat(), pivot = Offset(p.x, p.y)) {
                    drawRoundRect(
                        color = color.copy(alpha = min(1f, ratio * 2.2f)),
                        topLeft = Offset(p.x - p.size, p.y - p.size * 0.62f),
                        size = Size(p.size * 2f, p.size * 1.24f),
                        cornerRadius = CornerRadius(p.size * 0.32f, p.size * 0.32f),
                    )
                }
            }
            ParticleKind.PUFF -> {
                drawCircle(color.copy(alpha = ratio.coerceAtMost(1f) * 0.9f), radius = p.size * (0.7f + 0.4f * ratio), center = Offset(p.x, p.y))
            }
        }
    }
}

private val outlineDirections = listOf(
    Offset(1f, 0f),
    Offset(-1f, 0f),
    Offset(0f, 1f),
    Offset(0f, -1f),
    Offset(0.7f, 0.7f),
    Offset(-0.7f, 0.7f),
    Offset(0.7f, -0.7f),
    Offset(-0.7f, -0.7f),
)

internal fun DrawScope.drawFloaters(
    floaters: List<Floater>,
    textMeasurer: TextMeasurer,
    scale: Float,
    shakePxX: Float,
    shakePxY: Float,
) {
    for (f in floaters) {
        val ratio = (f.age / f.maxAge).coerceIn(0f, 1f)
        val alpha = if (ratio < 0.7f) 1f else (1f - (ratio - 0.7f) / 0.3f).coerceIn(0f, 1f)
        val fontSize = (15f * f.scale).sp
        val mainStyle = TextStyle(
            color = Color(f.color),
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.3.sp,
        )
        // A hand-drawn dark outline keeps the number readable over any sky,
        // terrain or smoke, and avoids expensive blurred text shadows.
        val outlineStyle = mainStyle.copy(color = Color(0xF507121D))
        val layout = textMeasurer.measure(f.text, mainStyle)
        val outline = textMeasurer.measure(f.text, outlineStyle)
        val cx = (f.x + shakePxX) * scale
        val cy = (f.y + shakePxY) * scale
        val topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height / 2f)
        val radius = (1.7f * scale).coerceAtLeast(2f)
        val drop = (2.4f * scale).coerceAtLeast(2.5f)
        drawText(outline, topLeft = topLeft + Offset(0f, drop), alpha = alpha)
        for ((ox, oy) in outlineDirections) {
            drawText(outline, topLeft = topLeft + Offset(ox * radius, oy * radius), alpha = alpha)
        }
        drawText(layout, topLeft = topLeft, alpha = alpha)
    }
}
