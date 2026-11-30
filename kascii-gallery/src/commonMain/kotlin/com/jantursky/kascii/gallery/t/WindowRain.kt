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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 16f
private const val LIGHTS = 62
private const val DROPS = 36
private const val SPECKS = 120
private const val TRAIL = 15
private const val TRAVEL = 74f
private const val FRAME_X = 4
private const val SILL_Y = 44

private val BOKEH =
    arrayOf(
        floatArrayOf(1f, 0.62f, 0.2f),
        floatArrayOf(1f, 0.25f, 0.2f),
        floatArrayOf(0.2f, 0.8f, 1f),
        floatArrayOf(0.4f, 1f, 0.55f),
        floatArrayOf(1f, 0.85f, 0.55f),
        floatArrayOf(0.9f, 0.3f, 0.8f),
    )

private class WindowRain(
    seed: Int,
) {
    private val frame = TFrame()
    private val palette: TPalette
    private val lr = FloatArray(TCELLS)
    private val lg = FloatArray(TCELLS)
    private val lb = FloatArray(TCELLS)
    private val bgR = FloatArray(TCELLS)
    private val bgG = FloatArray(TCELLS)
    private val bgB = FloatArray(TCELLS)
    private val fog = FloatArray(TCELLS)

    private val lx = FloatArray(LIGHTS)
    private val ly = FloatArray(LIGHTS)
    private val lrad = FloatArray(LIGHTS)
    private val lcol = IntArray(LIGHTS)
    private val lpow = FloatArray(LIGHTS)
    private val lbreath = IntArray(LIGHTS)
    private val lph = FloatArray(LIGHTS)
    private val lmove = IntArray(LIGHTS)

    private val dx0 = FloatArray(DROPS)
    private val dy0 = FloatArray(DROPS)
    private val drx = FloatArray(DROPS)
    private val dry = FloatArray(DROPS)
    private val dn = IntArray(DROPS)
    private val dm = IntArray(DROPS)
    private val dph = FloatArray(DROPS)
    private val dw = FloatArray(DROPS)

    private val sx = FloatArray(SPECKS)
    private val sy = FloatArray(SPECKS)
    private val sr = FloatArray(SPECKS)

    init {
        val rng = tRng(seed, 21)
        for (k in 0 until LIGHTS) {
            lx[k] = 4f + rng.float() * 184f
            ly[k] = 8f + 40f * rng.float().let { it * (0.5f + 0.5f * it) }
            lrad[k] = 2.5f + 6.5f * rng.float() * rng.float().let { 0.4f + 0.6f * it }
            lcol[k] = rng.int(BOKEH.size)
            lpow[k] = 0.4f + 0.6f * rng.float()
            lbreath[k] = 1 + rng.int(3)
            lph[k] = rng.float() * TTAU
            lmove[k] = if (k < 4) (if (k % 2 == 0) 1 else -1) else 0
            if (k < 4) {
                ly[k] = 38f + 5f * rng.float()
                lrad[k] = 3f + 2f * rng.float()
                lpow[k] = 0.75f
                lcol[k] = if (k % 2 == 0) 4 else 1
            }
        }
        val plan = intArrayOf(1, 1, 2, 2, 3, 1, 2)
        for (k in 0 until DROPS) {
            dx0[k] = 8f + rng.float() * 176f
            dy0[k] = rng.float() * TRAVEL
            drx[k] = 2.2f + 2.4f * rng.float()
            dry[k] = 1.8f + 1.8f * rng.float()
            dn[k] = plan[rng.int(plan.size)]
            dm[k] = 2 + rng.int(3)
            dph[k] = rng.float() * TTAU
            dw[k] = rng.float() * TTAU
        }
        for (k in 0 until SPECKS) {
            sx[k] = 6f + rng.float() * 180f
            sy[k] = 3f + rng.float() * 40f
            sr[k] = 0.6f + 0.8f * rng.float()
        }
        val lat = TLattice(seed, 23)
        for (y in 0 until TROWS) {
            for (x in 0 until TCOLS) {
                fog[y * TCOLS + x] = tsmooth(0.42f, 0.8f, lat.fbm(x * 0.07f, y * 0.16f, 4)) * (0.5f + 0.5f * y / TROWS)
            }
        }
        val hues =
            BOKEH.map { c ->
                val dim = TCol(c[0] * 0.45f, c[1] * 0.45f, c[2] * 0.45f)
                tramp(8, tcol("#05060c"), dim, TCol(c[0], c[1], c[2]), TCol(1f, 1f, 1f))
            }
        palette =
            TPalette(
                tramp(10, tcol("#03040a"), tcol("#0a1020"), tcol("#1a2038"), tcol("#3a4260"), tcol("#8a94b0")) +
                    hues.flatten() +
                    tramp(7, tcol("#0a0604"), tcol("#2a1a10"), tcol("#6a4224"), tcol("#b07a42")),
            )
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        background(u)
        for (k in 0 until DROPS) trail(k, u)
        for (k in 0 until DROPS) drop(k, u)
        for (i in 0 until TCELLS) frame.tone(i, lr[i], lg[i], lb[i], 0.2f)
        for (k in 0 until SPECKS) speck(k, u)
        woodAndMug(u)
        frame.output(grid, palette)
    }

    private fun background(u: Float) {
        for (y in 0 until TROWS) {
            val g = y.toFloat() / TROWS
            for (x in 0 until TCOLS) {
                val i = y * TCOLS + x
                // The street at night: a cold sky, a warm glow low down, and mist on the glass.
                val glow = g * g
                bgR[i] = 0.012f + 0.1f * glow + 0.03f * fog[i]
                bgG[i] = 0.018f + 0.045f * glow + 0.04f * fog[i]
                bgB[i] = 0.04f + 0.07f * glow + 0.06f * fog[i]
            }
        }
        for (k in 0 until LIGHTS) {
            val cx =
                if (lmove[k] != 0) {
                    val span = TCOLS + 30f
                    -15f + tfract(lx[k] / span + lmove[k] * u) * span
                } else {
                    lx[k]
                }
            val pow = lpow[k] * (0.75f + 0.25f * sin(TTAU * lbreath[k] * u + lph[k]))
            val c = BOKEH[lcol[k]]
            val rad = lrad[k]
            val ry = rad / T_ROW_U
            for (y in max(0, (ly[k] - ry - 1f).toInt())..min(TROWS - 1, (ly[k] + ry + 1f).toInt())) {
                for (x in max(0, (cx - rad - 1f).toInt())..min(TCOLS - 1, (cx + rad + 1f).toInt())) {
                    val ddx = x + 0.5f - cx
                    val ddy = (y + 0.5f - ly[k]) * T_ROW_U
                    val r = sqrt(ddx * ddx + ddy * ddy) / rad
                    if (r > 1.15f) continue
                    // A bokeh disc: a bright edge and a softer middle.
                    val v = tsmooth(1.12f, 0.92f, r) * (0.55f + 0.45f * tsmooth(0.5f, 0.95f, r)) * pow
                    val i = y * TCOLS + x
                    bgR[i] += c[0] * v
                    bgG[i] += c[1] * v
                    bgB[i] += c[2] * v
                }
            }
        }
        bgR.copyInto(lr)
        bgG.copyInto(lg)
        bgB.copyInto(lb)
    }

    /** The row of drop [k] at loop position [u]: it slips and sticks but covers whole laps per loop. */
    private fun dropY(
        k: Int,
        u: Float,
    ): Float {
        val a = 0.85f * dn[k] / (TTAU * dm[k])
        val p = dn[k] * u + a * sin(TTAU * dm[k] * u + dph[k]) - a * sin(dph[k])
        return -9f + tfract((dy0[k] / TRAVEL) + p) * TRAVEL
    }

    private fun dropX(
        k: Int,
        u: Float,
    ): Float = dx0[k] + 1.4f * sin(TTAU * u * 2f + dw[k]) * sin(dropY(k, u) * 0.2f + dw[k])

    private fun trail(
        k: Int,
        u: Float,
    ) {
        val cy = dropY(k, u)
        val cx = dropX(k, u)
        for (j in 1..TRAIL) {
            val y = (cy - j).toInt()
            if (y < 0 || y >= TROWS) continue
            val fade = 1f - j.toFloat() / (TRAIL + 1)
            // The water left behind lets the street through a little cleaner and brighter.
            val wx = cx - 0.8f * sin(j * 0.5f + dw[k]) * 0.5f
            for (x in (wx - 1f).toInt()..(wx + 1f).toInt()) {
                if (x < 0 || x >= TCOLS) continue
                val i = y * TCOLS + x
                val w = fade * (if (abs(x + 0.5f - wx) < 0.6f) 1f else 0.4f)
                lr[i] += 0.16f * w + bgR[i] * 0.9f * w
                lg[i] += 0.19f * w + bgG[i] * 0.9f * w
                lb[i] += 0.26f * w + bgB[i] * 0.9f * w
            }
        }
    }

    private fun drop(
        k: Int,
        u: Float,
    ) {
        val cx = dropX(k, u)
        val cy = dropY(k, u)
        val rx = drx[k]
        val ry = dry[k]
        for (y in max(0, (cy - ry - 1f).toInt())..min(TROWS - 1, (cy + ry + 1f).toInt())) {
            for (x in max(0, (cx - rx - 1f).toInt())..min(TCOLS - 1, (cx + rx + 1f).toInt())) {
                val ddx = (x + 0.5f - cx) / rx
                val ddy = (y + 0.5f - cy) / ry
                val q = ddx * ddx + ddy * ddy
                if (q > 1f) continue
                // A drop is a small lens: it shows the street upside down and enlarged.
                val sx = (cx - ddx * rx * 3.2f).toInt().coerceIn(0, TCOLS - 1)
                val sy = (cy - ddy * ry * 3.4f).toInt().coerceIn(0, TROWS - 1)
                val s = sy * TCOLS + sx
                val i = y * TCOLS + x
                val rim = tsmooth(0.55f, 1f, q)
                val lower = if (ddy > 0.1f) rim * 0.3f else 0f
                val hx = ddx + 0.45f
                val hy = ddy + 0.5f
                val spec = exp(-(hx * hx * 8f + hy * hy * 10f)) * 0.8f
                val body = 1.7f * (1f - 0.55f * rim)
                lr[i] = bgR[s] * body + 0.16f + lower + spec
                lg[i] = bgG[s] * body + 0.17f + lower + spec
                lb[i] = bgB[s] * body + 0.22f + lower * 1.1f + spec
            }
        }
    }

    private fun speck(
        k: Int,
        u: Float,
    ) {
        val x = sx[k].toInt()
        val y = sy[k].toInt()
        val i = y * TCOLS + x
        val tw = 0.55f + 0.45f * sin(TTAU * (1 + k % 3) * u + k)
        val v = 0.1f + 0.22f * tw * sr[k]
        lr[i] = bgR[i] * 1.5f + v * 0.8f
        lg[i] = bgG[i] * 1.5f + v * 0.9f
        lb[i] = bgB[i] * 1.5f + v
        frame.tone(i, lr[i], lg[i], lb[i], 0.2f)
        frame.ch[i] = if (sr[k] > 1.1f) 'o' else '.'
        frame.cov[i] = 1f
    }

    private fun woodAndMug(u: Float) {
        val wood = TCol(0.1f, 0.06f, 0.045f)
        val edge = TCol(0.32f, 0.2f, 0.11f)
        for (y in 0 until TROWS) {
            for (x in 0 until TCOLS) {
                val inFrame = x < FRAME_X || x >= TCOLS - FRAME_X || y < 2 || y >= SILL_Y || (x in 94..97)
                if (!inFrame) continue
                val light = if (y >= SILL_Y) 0.7f + 0.3f * sin(x * 0.4f) else 1f
                val grain = 0.85f + 0.15f * sin(y * 1.7f + x * 0.12f)
                val isEdge = x == FRAME_X || x == TCOLS - FRAME_X - 1 || y == 2 || y == SILL_Y || x == 94 || x == 97
                val c = if (isEdge) edge else wood.scale(light * grain)
                frame.put(x, y, if (y == SILL_Y) edge.scale(1.2f) else c, 2f)
            }
        }
        // A mug on the sill, warm light on its left side, steam drifting up in front of the glass.
        val body = TCol(0.2f, 0.12f, 0.1f)
        for (y in 37 until SILL_Y) {
            for (x in 148..161) {
                val s = (x - 148) / 13f
                val sh = 1.1f - 0.9f * s
                frame.put(x, y, body.scale(sh), 2f)
            }
        }
        for (y in 39..42) {
            frame.put(162, y, body.scale(0.5f), 2f)
            if (y == 39 || y == 42) frame.put(163, y, body.scale(0.45f), 2f)
            if (y in 40..41) frame.put(163, y, body.scale(0.35f), 2f)
            if (y in 40..41) frame.put(164, y, body.scale(0.45f), 2f)
        }
        for (x in 148..161) frame.put(x, 37, TCol(0.5f, 0.32f, 0.2f), 2f)
        for (j in 0 until 9) {
            val p = tfract(u * 2f + j / 9f)
            val py = 36f - p * 16f
            val px = 154f + 3.5f * sin(p * TTAU * 1.3f + j * 0.9f) * p + (j % 3 - 1) * 1.5f
            val a = sin(PI.toFloat() * p) * 0.55f
            for (dy in -1..1) {
                for (dx in -2..2) {
                    val x = (px + dx).toInt()
                    val y = (py + dy).toInt()
                    if (x < 0 || x >= TCOLS || y < 0 || y >= TROWS) continue
                    val k = a * exp(-(dx * dx / 3f + dy * dy * 1.4f))
                    if (k > 0.05f) frame.light(y * TCOLS + x, TCol(0.75f, 0.8f, 0.9f), k)
                }
            }
        }
    }
}

/**
 * A rainy night seen through a window: a blur of street lights breathes behind the glass while a few car lights slide
 * past, drops creep down the pane in fits, each a small lens that shows the street upside down and leaves a wet
 * trail, tiny beads twinkle, and a steaming mug sits on the sill. The seed places the lights, drops and beads.
 * Every drop falls a whole number of laps per loop.
 */
public fun windowRainPiece(seed: Int = 0): AsciiPiece {
    val scene = WindowRain(seed)
    return asciiPiece(
        name = "window rain",
        ground = Rgb.fromHex("#03040a"),
        category = "effects",
        cols = TCOLS,
        rows = TROWS,
        fps = 24,
        still = 4f,
        loop = LOOP,
        note = "rain drops creeping down a night window over bokeh street lights, with a steaming mug on the sill",
    ) { time, grid -> scene.draw(tLoopTime(time, LOOP), grid) }
}

/**
 * A rainy window at night with drops running down the glass.
 *
 * @param seed places the lights, drops and beads.
 */
@Composable
public fun AsciiWindowRain(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "Raindrops running down a night window over blurred street lights",
) {
    val piece = remember(seed) { windowRainPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
