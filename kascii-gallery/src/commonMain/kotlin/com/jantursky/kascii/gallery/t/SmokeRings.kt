package com.jantursky.kascii.gallery.t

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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 16f
private const val RINGS = 4
private const val MOTES = 46
private const val NOZZLE_Y = 33
private const val TABLE_Y = 42

private class SmokeRings(
    seed: Int,
) {
    private val frame = TFrame()
    private val palette: TPalette
    private val lat = TLattice(seed, 31)
    private val beam = FloatArray(TCELLS)
    private val smoke = FloatArray(TCELLS)
    private val lit = FloatArray(TCELLS)
    private val mx = FloatArray(MOTES)
    private val my = FloatArray(MOTES)
    private val mn = IntArray(MOTES)
    private val mph = FloatArray(MOTES)
    private val ringSeed = FloatArray(RINGS)
    private val tilt = FloatArray(RINGS)

    init {
        val rng = tRng(seed, 33)
        for (k in 0 until MOTES) {
            mx[k] = 30f + rng.float() * 130f
            my[k] = rng.float()
            mn[k] = 1 + rng.int(2)
            mph[k] = rng.float() * TTAU
        }
        for (k in 0 until RINGS) {
            ringSeed[k] = rng.float() * 40f
            tilt[k] = -0.25f + 0.5f * rng.float()
        }
        // A spotlight from the upper left: bright along its axis, fading with distance and off the axis.
        val ax = 140f
        val ay = (NOZZLE_Y - 5) * T_ROW_U
        val len = sqrt(ax * ax + ay * ay)
        for (y in 0 until TROWS) {
            for (x in 0 until TCOLS) {
                val px = x + 0.5f + 6f
                val py = (y + 0.5f) * T_ROW_U + 20f
                val along = (px * ax + py * ay) / (len * len)
                val side = (px * ay - py * ax) / len
                val width = 14f + 70f * max(0f, along)
                beam[y * TCOLS + x] =
                    exp(-(side / width) * (side / width) * 2.2f) * (1.1f - 0.65f * tclamp01(along * 0.9f)) *
                    tsmooth(-0.05f, 0.12f, along)
            }
        }
        palette =
            TPalette(
                tramp(
                    12,
                    tcol("#020407"),
                    tcol("#08121a"),
                    tcol("#1a2a30"),
                    tcol("#4a5a5c"),
                    tcol("#9a9a92"),
                    tcol("#fff2d0"),
                ) +
                    tramp(8, tcol("#0a0604"), tcol("#2a1a0e"), tcol("#5a3a1c"), tcol("#a07034")) +
                    tramp(8, tcol("#1a0804"), tcol("#a03a10"), tcol("#ff9030"), tcol("#fff0b0")) +
                    tramp(6, tcol("#06080c"), tcol("#202a34"), tcol("#58687a")),
            )
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        smoke.fill(0f)
        lit.fill(0f)
        wisp(u)
        for (k in 0 until RINGS) ring(k, tfract(u + k.toFloat() / RINGS), u)
        compose(u)
        frame.output(grid, palette)
    }

    private fun wisp(u: Float) {
        // A thin curl rising from the nozzle between rings.
        for (j in 0..28) {
            val s = j / 28f
            val cx = 17f + s * 12f + (4f + 10f * s) * sin(TTAU * u * 2f + s * 5.5f) * s
            val cy = (NOZZLE_Y - 1) * T_ROW_U - s * 30f * T_ROW_U * 0.9f
            val rad = 1.8f + 7f * s
            val str = 0.32f * (1f - s) * (1f - s)
            blob(cx, cy, rad, str)
        }
    }

    private fun blob(
        cx: Float,
        cy: Float,
        rad: Float,
        str: Float,
    ) {
        for (y in max(0, ((cy - rad * 3f) / T_ROW_U).toInt())..min(TROWS - 1, ((cy + rad * 3f) / T_ROW_U).toInt())) {
            for (x in max(0, (cx - rad * 3f).toInt())..min(TCOLS - 1, (cx + rad * 3f).toInt())) {
                val dx = x + 0.5f - cx
                val dy = (y + 0.5f) * T_ROW_U - cy
                val d = (dx * dx + dy * dy) / (rad * rad)
                val n = 0.6f + 0.8f * lat.fbm(x * 0.17f + cy * 0.01f, y * 0.35f, 3)
                val i = y * TCOLS + x
                smoke[i] += exp(-d) * str * n
                lit[i] += exp(-d) * str * n * 0.7f
            }
        }
    }

    private fun ring(
        k: Int,
        age: Float,
        u: Float,
    ) {
        // The ring travels away from the nozzle, slows, swells and thins as it goes; it is invisible when it wraps.
        val travel = 1f - (1f - age).pow(1.7f)
        val cx = 27f + 150f * travel
        val cy = (NOZZLE_Y - 2.5f) * T_ROW_U - 20f * age + 3f * sin(TTAU * u * 2f + k * 1.7f) * age
        val big = 3.5f + 23f * sqrt(age)
        val tube = 1.6f + 3.4f * age
        val squash = 0.32f + 0.22f * age
        val fade = tsmooth(0f, 0.05f, age) * tsmooth(1f, 0.55f, age)
        val th = tilt[k] * 0.4f + 0.12f * sin(TTAU * u * 3f + k)
        val ct = cos(th)
        val st = sin(th)
        val reachX = big * squash + tube * 2.6f + 2f
        val reachY = big + tube * 2.6f
        val sx = big * squash
        for (y in max(
            0,
            ((cy - reachY - 2f) / T_ROW_U).toInt(),
        )..min(TROWS - 1, ((cy + reachY + 2f) / T_ROW_U).toInt())) {
            for (x in max(0, (cx - reachX * 1.4f).toInt())..min(TCOLS - 1, (cx + reachX * 1.4f).toInt())) {
                val dx = x + 0.5f - cx
                val dy = (y + 0.5f) * T_ROW_U - cy
                val px = dx * ct + dy * st
                val py = -dx * st + dy * ct
                val e = sqrt((px / sx) * (px / sx) + (py / big) * (py / big)) + 1e-4f
                val gx = px / (sx * sx)
                val gy = py / (big * big)
                val gl = sqrt(gx * gx + gy * gy) / e + 1e-4f
                val d = (e - 1f) / gl
                val q = d / tube
                if (q > 3f || q < -3f) continue
                val phi = atan2(py / big, px / sx)
                val nz = lat.fbm(phi * 2.1f + ringSeed[k] + age * 4f, q * 1.4f + ringSeed[k] * 0.3f + age * 2f, 4)
                val body = exp(-q * q) * (0.45f + 1.1f * nz)
                val film = 0.05f * tsmooth(1.05f, 0.4f, e) * nz
                val dens = (tsmooth(0.12f, 0.8f, body) + film) * fade
                if (dens < 0.01f) continue
                // The tube's surface faces away from the ring's middle; light comes from the upper left.
                val nx = gx / (gl * e)
                val ny = gy / (gl * e)
                val facing = (-0.62f * nx - 0.78f * ny) * (if (q < 0f) -1f else 1f)
                val shade = 0.3f + 0.7f * tsmooth(-0.5f, 0.9f, facing)
                val nearer = 0.8f + 0.2f * px / sx
                val i = y * TCOLS + x
                smoke[i] += dens
                lit[i] += dens * shade * nearer
            }
        }
    }

    private fun compose(u: Float) {
        val ember = 0.7f + 0.3f * sin(TTAU * 4f * u)
        for (y in 0 until TROWS) {
            for (x in 0 until TCOLS) {
                val i = y * TCOLS + x
                val b = beam[i]
                val g = y.toFloat() / TROWS
                // Room: a dark cold dusk, the beam as a faint haze, a pool of light on the table.
                var lr = 0.012f + 0.02f * g + b * 0.1f
                var lg = 0.02f + 0.025f * g + b * 0.09f
                var lb = 0.03f + 0.03f * g + b * 0.08f
                val s = min(1.4f, smoke[i])
                val l = lit[i] * (0.22f + 0.95f * b)
                lr += l * 0.95f + s * 0.02f
                lg += l * 0.88f + s * 0.025f
                lb += l * 0.78f + s * 0.035f
                frame.tone(i, lr, lg, lb, 0.17f)
            }
        }
        // The table, with the beam's pool of light and a soft reflection of the passing smoke.
        for (y in TABLE_Y until TROWS) {
            for (x in 0 until TCOLS) {
                val i = y * TCOLS + x
                val grain = 0.8f + 0.2f * sin(x * 0.15f + y * 2.3f + 3f * lat.at(x * 0.05f, y * 0.9f))
                val pool = beam[i] * 0.22f + 0.015f + min(0.12f, smoke[(TABLE_Y - 1) * TCOLS + x] * 0.05f)
                frame.tone(i, pool * 1.1f * grain, pool * 0.8f * grain, pool * 0.5f * grain, 0.2f)
                frame.cov[i] = 1.9f
                if (y == TABLE_Y) frame.set(i, 0.34f, 0.22f, 0.12f, 2f)
            }
        }
        // The nozzle: a brass tube with a dull ember at its mouth.
        for (y in NOZZLE_Y - 3..NOZZLE_Y + 3) {
            val cyl = 1f - ((y - NOZZLE_Y) / 3.6f) * ((y - NOZZLE_Y) / 3.6f)
            for (x in 0..14) {
                val brass = (0.18f + 0.4f * cyl) * (0.9f + 0.1f * sin(x * 1.3f))
                frame.put(x, y, TCol(brass, brass * 0.7f, brass * 0.32f), 2f)
            }
            frame.put(15, y, TCol(0.9f * ember, 0.35f * ember, 0.06f), 2f)
        }
        for (y in NOZZLE_Y + 4 until TABLE_Y) {
            for (x in 2..9) frame.put(x, y, TCol(0.1f, 0.08f, 0.07f).scale(0.6f + 0.4f * (x - 2) / 7f), 2f)
        }
        // Dust in the beam: motes wander and drift upward, a whole lap per loop.
        for (k in 0 until MOTES) {
            val py = 3f + tfract(my[k] - mn[k] * u * 0.5f + 0.0f) * 38f
            val px = mx[k] + 4f * sin(TTAU * mn[k] * u + mph[k])
            val x = px.toInt()
            val y = py.toInt()
            if (x < 0 || x >= TCOLS || y < 0 || y >= TROWS) continue
            val i = y * TCOLS + x
            val b = beam[i]
            if (b < 0.12f) continue
            val tw = 0.5f + 0.5f * sin(TTAU * (2 + k % 3) * u + k)
            frame.put(
                x,
                y,
                TCol(0.95f, 0.88f, 0.7f).scale(min(1f, b * (0.5f + 0.7f * tw))),
                1f,
                if (k % 4 ==
                    0
                ) {
                    '*'
                } else {
                    '.'
                },
            )
        }
    }
}

/**
 * Smoke rings drifting through a spotlight: four vortex rings leave a brass nozzle one after another, travel across
 * the room, slow down, swell and thin out. Each is a tilted tube of billowing smoke, lit from the upper left, with a
 * film inside and wisps at its edge, while a thin curl rises from the nozzle and dust glints in the beam. The seed
 * shapes the turbulence and the tilt of each ring. Rings are born and fade within a loop and repeat in turn.
 */
public fun smokeRingsPiece(seed: Int = 0): AsciiPiece {
    val scene = SmokeRings(seed)
    return asciiPiece(
        name = "smoke rings",
        ground = Rgb.fromHex("#020407"),
        category = "effects",
        cols = TCOLS,
        rows = TROWS,
        fps = 24,
        still = 6f,
        loop = LOOP,
        note = "vortex smoke rings leaving a nozzle, swelling and thinning in a spotlight beam with drifting dust",
    ) { time, grid -> scene.draw(tLoopTime(time, LOOP), grid) }
}

/**
 * Smoke rings drifting through a spotlight beam.
 *
 * @param seed shapes the smoke's turbulence and each ring's tilt.
 */
@Composable
public fun AsciiSmokeRings(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "Rings of smoke leaving a brass nozzle and drifting through a spotlight beam",
) {
    val piece = remember(seed) { smokeRingsPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
