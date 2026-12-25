package vicent.bellver.worms.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import vicent.bellver.worms.game.GameSnapshot
import vicent.bellver.worms.game.Phase
import vicent.bellver.worms.game.TEAM_PLAYER
import vicent.bellver.worms.game.WORLD_HEIGHT
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Renders [block] into an off-screen bitmap of the given pixel size. Static scenery
 * (sky, sun, hills, terrain, graves) is cached this way and only rebuilt when the
 * terrain changes, so each frame only blits two bitmaps and draws the actors and FX.
 */
private fun buildLayer(width: Int, height: Int, block: DrawScope.() -> Unit): ImageBitmap {
    val bitmap = ImageBitmap(width, height, ImageBitmapConfig.Argb8888)
    val canvas = GraphicsCanvas(bitmap)
    CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = canvas,
        size = Size(width.toFloat(), height.toFloat()),
        block = block,
    )
    return bitmap
}

/**
 * Draws the whole battlefield for the current [snapshot]. When [interactive]
 * is true, dragging on the field sets the player's angle, power and facing.
 */
@Composable
fun ArenaCanvas(
    snapshot: GameSnapshot,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    onAimDrag: (dxDp: Float, dyDp: Float, currentFacing: Int) -> Unit = { _, _, _ -> },
) {
    val textMeasurer = rememberTextMeasurer()
    val dragCallback by rememberUpdatedState(onAimDrag)
    val activeWorm = snapshot.worms.firstOrNull { it.id == snapshot.activeWormId && it.alive }
    var layerSize by remember { mutableStateOf(IntSize.Zero) }

    val scale = if (layerSize.height > 0) layerSize.height.toFloat() / WORLD_HEIGHT else 1f
    val worldWidth = snapshot.terrain.width.toFloat()
    val terrainVersion = snapshot.terrain.version
    val graves = snapshot.graves

    // Sky, sun and far hills never change during a frame.
    val backgroundLayer = remember(layerSize, worldWidth) {
        if (layerSize.width > 0 && layerSize.height > 0) {
            buildLayer(layerSize.width, layerSize.height) {
                val s = size.height / WORLD_HEIGHT
                drawSky()
                scale(s, s, pivot = Offset.Zero) {
                    drawSun(worldWidth)
                    drawHills(worldWidth)
                }
            }
        } else {
            null
        }
    }

    // Dirt, grass and graves only change when an explosion carves the terrain.
    val worldLayer = remember(layerSize, worldWidth, terrainVersion, graves) {
        if (layerSize.width > 0 && layerSize.height > 0) {
            val terrain = snapshot.terrain
            buildLayer(layerSize.width, layerSize.height) {
                val s = size.height / WORLD_HEIGHT
                scale(s, s, pivot = Offset.Zero) {
                    drawTerrain(terrain, size.width / s)
                    drawGraves(graves, terrain)
                }
            }
        } else {
            null
        }
    }

    Canvas(
        modifier = modifier
            // Trajectory dots, particles and clouds can leave the world bounds;
            // keep them from drawing over the HUD and the controls.
            .clipToBounds()
            .onSizeChanged { layerSize = it }
            .pointerInput(
                interactive,
                snapshot.phase,
                snapshot.currentTeam,
                snapshot.activeWormId,
            ) {
                if (!interactive || snapshot.phase != Phase.PLAYER_AIM || snapshot.currentTeam != TEAM_PLAYER) {
                    return@pointerInput
                }
                val target = activeWorm ?: return@pointerInput
                val pxPerDp = 1.dp.toPx()
                fun update(position: Offset) {
                    val s = size.height.toFloat() / WORLD_HEIGHT
                    if (s <= 0f) return
                    val dxDp = (position.x / s - target.x) * s / pxPerDp
                    val dyDp = (position.y / s - target.y) * s / pxPerDp
                    if (hypot(dxDp, dyDp) < 7f) return
                    dragCallback(dxDp, dyDp, snapshot.aim.facing)
                }
                detectDragGestures(
                    onDragStart = { start -> update(start) },
                    onDrag = { change, _ ->
                        change.consume()
                        update(change.position)
                    },
                )
            }
    ) {
        // Shake offset in world units.
        val shakeWX = sin(snapshot.time * 83f) * snapshot.shake * 0.52f
        val shakeWY = cos(snapshot.time * 67f) * snapshot.shake * 0.38f

        // Cached sky / sun / hills in device pixels: no shake.
        backgroundLayer?.let { drawImage(it) }

        // Drifting clouds, drawn in world units.
        withTransform({ scale(scale, scale, pivot = Offset.Zero) }) {
            drawClouds(worldWidth, snapshot.time)
        }

        // Cached terrain + graves, shifted by the explosion shake.
        worldLayer?.let {
            drawImage(image = it, topLeft = Offset(shakeWX * scale, shakeWY * scale))
        }

        // Everything that moves lives in world units and shakes with the terrain.
        withTransform({
            scale(scale, scale, pivot = Offset.Zero)
            translate(shakeWX, shakeWY)
        }) {
            // Trajectory dots behind worms and projectile.
            if (snapshot.trajectory.isNotEmpty()) {
                drawTrajectory(snapshot.trajectory, snapshot.currentTeam, snapshot.time)
            }

            // Living worms: active one on top.
            val ordered = snapshot.worms.filter { it.alive }.sortedBy { if (it.id == snapshot.activeWormId) 1 else 0 }
            for (w in ordered) {
                drawWorm(
                    worm = w,
                    isActive = w.id == snapshot.activeWormId,
                    time = snapshot.time,
                    phase = snapshot.phase,
                    aiming = true,
                    aimFacing = snapshot.aim.facing,
                    aimAngle = snapshot.aim.angle,
                )
            }

            // Explosion glow, then particles, then the projectile on top.
            drawTrajectoryAndExplosions(snapshot.explosions)
            drawParticles(snapshot.particles)
            snapshot.projectile?.let { drawProjectile(it, snapshot.time) }
        }

        // Floating damage numbers in screen pixels.
        drawFloaters(
            floaters = snapshot.floaters,
            textMeasurer = textMeasurer,
            scale = scale,
            shakePxX = shakeWX,
            shakePxY = shakeWY,
        )
    }
}
