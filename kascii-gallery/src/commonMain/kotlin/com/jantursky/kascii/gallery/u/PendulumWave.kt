package com.jantursky.kascii.gallery.u

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.jantursky.kascii.compose.AsciiPieceView
import com.jantursky.kascii.compose.AsciiRenderer
import com.jantursky.kascii.core.AsciiPiece
import com.jantursky.kascii.core.Grid
import com.jantursky.kascii.core.Motion
import com.jantursky.kascii.core.Rgb
import com.jantursky.kascii.core.asciiPiece
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

private const val LOOP = 20f
private const val COUNT = 15
private const val FIRST = 9
private const val PIVOT_Y = 12f
private const val FLOOR_Y = 99f
private const val LONGEST = 76f
private const val SWING = 0.46f
private const val LEFT = 30f
private const val RIGHT = 162f

private fun hsv(h: Float): UCol {
    val k = h - kotlin.math.floor(h)
    val p = k * 6f
    val i = p.toInt()
    val f = p - i
    return when (i) {
        0 -> UCol(1f, f, 0.1f)
        1 -> UCol(1f - f, 1f, 0.1f)
        2 -> UCol(0.1f, 1f, f)
        3 -> UCol(0.1f, 1f - f, 1f)
        4 -> UCol(f, 0.1f, 1f)
        else -> UCol(1f, 0.1f, 1f - f)
    }
}

private class Wave(
    seed: Int,
) {
    private val back = UFrame()
    private val frame = UFrame()
    private val refl = UFrame()
    private val palette: UPalette
    private val colors: List<UCol>
    private val beam = ucol("#8a96a8")
    private val lean: Float

    init {
        val rng = uRng(seed, 71)
        lean = 0.12f + rng.float() * 0.1f
        val offset = rng.float() * 0.3f
        colors = List(COUNT) { hsv(offset + it * 0.62f / COUNT + 0.02f) }
        buildBack(seed)
        palette = UPalette(buildPalette())
    }

    private fun buildBack(seed: Int) {
        val lat = ULattice(seed, 9)
        for (y in 0 until UROWS) {
            for (x in 0 until UCOLS) {
                val i = y * UCOLS + x
                val px = x + 0.5f
                val py = (y + 0.5f) * U_ROW_U
                val dx = px - 96f
                val spot = exp(-(dx * dx) / 6500f - ((py - 55f) * (py - 55f)) / 9000f)
                val grain = 0.9f + 0.2f * lat.fbm(px * 0.05f, py * 0.05f, 3)
                if (py < FLOOR_Y) {
                    val v = (0.04f + 0.3f * spot) * grain
                    back.tone(i, v * 0.8f, v * 0.9f, v * 1.2f, 0.34f)
                } else {
                    val depth = (py - FLOOR_Y) / 9f
                    val v = (0.05f + 0.1f * spot) * (1f - 0.3f * depth)
                    back.set(i, v * 0.8f, v * 0.9f, v * 1.3f, 2f)
                }
            }
        }
        // Floor boards converging toward the back.
        for (k in -10..10) {
            for (y in (FLOOR_Y / U_ROW_U).toInt() until UROWS) {
                val py = (y + 0.5f) * U_ROW_U
                val x = 96f + k * 14f * (1f + (py - FLOOR_Y) * 0.06f)
                back.put(x.toInt(), y, ucol("#2a3550"), 1.9f, '│')
            }
        }
        // The two uprights and the beam of the frame.
        for (x in 16 until 22) {
            for (y in 3 until UROWS) {
                back.set(
                    y * UCOLS + x,
                    0.28f + 0.12f * (x - 16),
                    0.3f + 0.1f * (x - 16),
                    0.36f + 0.1f * (x - 16),
                    2f,
                )
            }
        }
        for (x in 170 until 176) {
            for (y in 3 until UROWS) {
                back.set(
                    y * UCOLS + x,
                    0.28f + 0.12f * (x - 170),
                    0.3f + 0.1f * (x - 170),
                    0.36f + 0.1f * (x - 170),
                    2f,
                )
            }
        }
        for (y in 3..5) {
            for (x in 14 until 178) {
                val lit =
                    0.55f + 0.45f * (
                        if (y == 3) {
                            1f
                        } else if (y == 4) {
                            0.6f
                        } else {
                            0.2f
                        }
                    )
                back.set(y * UCOLS + x, beam.r * lit, beam.g * lit, beam.b * lit, 2f)
            }
        }
    }

    private fun buildPalette(): List<UCol> {
        val out = ArrayList<UCol>()
        for (c in colors) out += uramp(7, UCol(0.02f, 0.02f, 0.04f), c.scale(0.6f), c, c.mix(UCol(1f, 1f, 1f), 0.7f))
        out += uramp(10, ucol("#030409"), ucol("#101626"), ucol("#2a3550"), ucol("#4a5a78"))
        out += uramp(8, ucol("#06070c"), ucol("#3a4458"), ucol("#a4b0c4"), ucol("#f0f6ff"))
        out += listOf(ucol("#ffffff"), ucol("#d0d8e8"))
        return out
    }

    private class Bob(
        val k: Int,
        val x: Float,
        val y: Float,
        val z: Float,
        val scale: Float,
        val anchorX: Float,
    )

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(back)
        val bobs =
            List(COUNT) { k ->
                val n = FIRST + k
                val len = LONGEST * (FIRST.toFloat() / n) * (FIRST.toFloat() / n)
                val th = SWING * cos(UTAU * n * u)
                val z = len * sin(th)
                val px = LEFT + (RIGHT - LEFT) * k / (COUNT - 1)
                Bob(
                    k,
                    px + lean * 1.4f * z,
                    PIVOT_Y + len * cos(th) + 0.2f * z,
                    z,
                    1f + 0.006f * z,
                    px,
                )
            }
        floorLight()
        val order = bobs.sortedBy { it.z }
        reflections(order)
        for (b in order) shadow(b)
        for (b in order) {
            string(b)
            bob(b)
        }
        pivots()
        frame.output(grid, palette)
    }

    private fun floorLight() {
        val y0 = (FLOOR_Y / U_ROW_U).toInt()
        for (y in y0 until UROWS) {
            for (x in 0 until UCOLS) {
                val i = y * UCOLS + x
                val dx = (x - 96f) / 80f
                frame.light(i, ucol("#5a6a90"), 0.05f * exp(-dx * dx))
            }
        }
    }

    private fun reflections(order: List<Bob>) {
        refl.clear()
        for (b in order) {
            val ry = 2f * FLOOR_Y - b.y
            refl.sphere(b.x, ry, 5.2f * b.scale, colors[b.k], -0.4f, 0.7f, 0.6f, 0.3f, 0.2f)
        }
        val y0 = (FLOOR_Y / U_ROW_U).toInt() + 1
        for (y in y0 until UROWS) {
            for (x in 0 until UCOLS) {
                val i = y * UCOLS + x
                if (refl.cov[i] <= 0f) continue
                val fade = 0.7f * (1f - (y - y0).toFloat() / (UROWS - y0 + 2))
                frame.r[i] += (refl.r[i] * 0.8f - frame.r[i]) * fade
                frame.g[i] += (refl.g[i] * 0.8f - frame.g[i]) * fade
                frame.b[i] += (refl.b[i] * 0.8f - frame.b[i]) * fade
            }
        }
    }

    private fun shadow(b: Bob) {
        val sx = b.x
        val sy = FLOOR_Y + 1.5f + 0.2f * b.z + 2f
        val y0 = (sy / U_ROW_U).toInt()
        for (y in y0 - 1..y0 + 1) {
            if (y !in 0 until UROWS) continue
            for (x in (sx - 8f).toInt()..(sx + 8f).toInt()) {
                if (x < 0 || x >= UCOLS) continue
                val dx = (x + 0.5f - sx) / 5f
                val dy = ((y + 0.5f) * U_ROW_U - sy) / 2f
                val s = exp(-(dx * dx + dy * dy)) * 0.5f
                val i = y * UCOLS + x
                frame.r[i] *= 1f - s
                frame.g[i] *= 1f - s
                frame.b[i] *= 1f - s
            }
        }
    }

    private fun string(b: Bob) {
        val far = max(0f, 1f - (b.z + 40f) / 80f)
        val c = ucol("#a4b0c4").scale(0.6f + 0.4f * (1f - far))
        frame.capsule(b.anchorX, PIVOT_Y, b.x, b.y, 0.12f, c, 1.3f)
    }

    private fun bob(b: Bob) {
        val c = colors[b.k]
        frame.sphere(b.x, b.y, 5.2f * b.scale, c, -0.5f, -0.65f, 0.6f, 0.32f, 0.9f)
        // A bob sweeping past the centre of its swing catches a bright glint.
        val speed = abs(b.z) / (LONGEST + 1f)
        if (speed < 0.03f) frame.put(b.x.toInt(), (b.y / U_ROW_U).toInt(), UCol(1f, 1f, 1f), 2f, '*')
    }

    private fun pivots() {
        for (k in 0 until COUNT) {
            val px = LEFT + (RIGHT - LEFT) * k / (COUNT - 1)
            frame.put(px.toInt(), (PIVOT_Y / U_ROW_U).toInt(), colors[k].mix(UCol(1f, 1f, 1f), 0.5f), 2f, '●')
        }
    }
}

/**
 * Fifteen pendulums on one beam, each cut so it swings one more time per loop than the one before: the first swings
 * nine times, the last twenty-three, and lengths follow the inverse square of the swing count. They all start in
 * line, drift apart into travelling waves, then standing patterns, and fall back into a straight line exactly when
 * the loop closes. The swing is toward and away from the viewer, so bobs are sorted by depth, scale with it, mirror in
 * the glossy floor and cast shadows. The seed shifts the colours and the camera lean.
 */
public fun pendulumWavePiece(seed: Int = 0): AsciiPiece {
    val scene = Wave(seed)
    return asciiPiece(
        name = "pendulum wave",
        ground = Rgb.fromHex("#030409"),
        category = "physics",
        cols = UCOLS,
        rows = UROWS,
        fps = 24,
        still = 3f,
        loop = LOOP,
        note = "fifteen rainbow pendulums of slightly different swing counts drifting into waves and back into line",
    ) { time, grid -> scene.draw(uLoopTime(time, LOOP), grid) }
}

/**
 * A row of pendulums whose different periods draw travelling waves.
 *
 * @param seed shifts the colour wheel and the camera lean.
 */
@Composable
public fun AsciiPendulumWave(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "Fifteen coloured pendulums swinging out of step, forming moving waves",
) {
    val piece = remember(seed) { pendulumWavePiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
