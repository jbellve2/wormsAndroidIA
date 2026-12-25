package vicent.bellver.worms.game

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Height-map terrain. [heights] stores how many world units of solid ground
 * exist above the bottom of the world for every integer column.
 */
class Terrain(
    val width: Int,
    val height: Int,
    val heights: FloatArray,
) {
    var version: Int = 0
        private set

    /** Y coordinate (world units, origin top-left) of the terrain surface at [x]. */
    fun surfaceY(x: Float): Float {
        if (width <= 1) return height - heights[0]
        val cx = x.coerceIn(0f, (width - 1).toFloat())
        val i = cx.toInt().coerceAtMost(width - 2)
        val f = cx - i
        val h = heights[i] * (1f - f) + heights[i + 1] * f
        return height - h
    }

    /** Unit normal pointing away from the ground (upwards). */
    fun normalAt(x: Float): Vec2 {
        val xl = (x - 2.5f).coerceIn(0f, (width - 1).toFloat())
        val xr = (x + 2.5f).coerceIn(0f, (width - 1).toFloat())
        val span = (xr - xl).coerceAtLeast(0.001f)
        val slope = (surfaceY(xr) - surfaceY(xl)) / span
        val len = sqrt(slope * slope + 1f)
        return Vec2(slope / len, -1f / len)
    }

    /**
     * Removes a circular bite of terrain. Only the visible top surface is
     * modelled, so explosions that happen completely underground do nothing.
     */
    fun carve(cx: Float, cy: Float, radius: Float): Boolean {
        val x0 = max(0, floor(cx - radius).toInt())
        val x1 = min(width - 1, ceil(cx + radius).toInt())
        val maxSurface = height - MIN_TERRAIN_THICKNESS
        var changed = false
        for (x in x0..x1) {
            val dx = x - cx
            val rem = radius * radius - dx * dx
            if (rem <= 0f) continue
            val root = sqrt(rem)
            val top = cy - root
            val bottom = cy + root
            val surface = height - heights[x]
            if (bottom <= surface) continue
            // The crater has to break through the current surface. If the whole
            // circle is below it, the height map cannot represent the tunnel.
            if (top > surface + 0.35f) continue
            val newSurface = min(bottom, maxSurface)
            if (newSurface > surface + 0.05f) {
                heights[x] = height - newSurface
                changed = true
            }
        }
        if (changed) version++
        return changed
    }

    companion object {
        private const val TAU = (PI * 2.0).toFloat()

        fun generate(width: Int, height: Int, rng: Random): Terrain {
            val w = width.coerceAtLeast(320)
            val base = 68f + rng.nextFloat() * 16f
            val amp = 28f + rng.nextFloat() * 14f

            val c1 = 0.85f + rng.nextFloat() * 0.45f
            val c2 = 2.1f + rng.nextFloat() * 0.8f
            val c3 = 5.2f + rng.nextFloat() * 1.4f
            val p1 = rng.nextFloat() * TAU
            val p2 = rng.nextFloat() * TAU
            val p3 = rng.nextFloat() * TAU

            val raw = FloatArray(w) { i ->
                val t = i.toFloat() / (w - 1).coerceAtLeast(1)
                base +
                    amp * sin(t * TAU * c1 + p1) +
                    amp * 0.42f * sin(t * TAU * c2 + p2) +
                    amp * 0.17f * sin(t * TAU * c3 + p3)
            }

            // One or two raised plateaus give the battlefield some tactical variety.
            val plateauCount = if (rng.nextFloat() < 0.8f) (if (rng.nextBoolean()) 2 else 1) else 0
            repeat(plateauCount) {
                val center = w * (0.3f + rng.nextFloat() * 0.4f)
                val halfWidth = w * (0.04f + rng.nextFloat() * 0.035f)
                val shoulder = w * 0.025f
                val lift = 26f + rng.nextFloat() * 18f
                val centerIdx = center.toInt().coerceIn(0, w - 1)
                val target = raw[centerIdx] + lift
                val from = max(0, floor(center - halfWidth - shoulder).toInt())
                val to = min(w - 1, ceil(center + halfWidth + shoulder).toInt())
                for (x in from..to) {
                    val dist = kotlin.math.abs(x - center)
                    val weight = when {
                        dist <= halfWidth -> 1f
                        dist >= halfWidth + shoulder -> 0f
                        else -> {
                            val k = 1f - (dist - halfWidth) / shoulder
                            k * k * (3f - 2f * k)
                        }
                    }
                    if (weight > 0f && target > raw[x]) {
                        raw[x] += (target - raw[x]) * weight
                    }
                }
            }

            var h = raw
            repeat(3) {
                val next = FloatArray(w)
                for (x in 0 until w) {
                    val a = h[(x - 1).coerceAtLeast(0)]
                    val b = h[x]
                    val c = h[(x + 1).coerceAtMost(w - 1)]
                    next[x] = (a + b * 2f + c) * 0.25f
                }
                h = next
            }

            for (x in 0 until w) {
                h[x] = h[x].coerceIn(32f, 176f)
            }
            return Terrain(w, height, h)
        }
    }
}
