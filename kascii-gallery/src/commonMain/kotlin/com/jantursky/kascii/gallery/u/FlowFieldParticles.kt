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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 16f
private const val PARTICLES = 700
private const val STEPS = 84
private const val TRAIL = 34
private const val STEP_LEN = 1.25f
private const val CYCLES = 2
private const val H = 105.6f

private class Flow(
    seed: Int,
) {
    private val frame = UFrame()
    private val back = UFrame()
    private val palette: UPalette
    private val noiseA = ULattice(seed, 31)
    private val noiseB = ULattice(seed, 32)
    private val lr = FloatArray(UCELLS)
    private val lg = FloatArray(UCELLS)
    private val lb = FloatArray(UCELLS)
    private val px = FloatArray(PARTICLES)
    private val py = FloatArray(PARTICLES)
    private val phase = FloatArray(PARTICLES)
    private val trailX = FloatArray(STEPS + 1)
    private val trailY = FloatArray(STEPS + 1)
    private val trailA = FloatArray(STEPS + 1)
    private val hues =
        listOf(
            ucol("#22e6d2"),
            ucol("#2fb8ff"),
            ucol("#5a74ff"),
            ucol("#9a5cff"),
            ucol("#f052d4"),
            ucol("#ff5c84"),
            ucol("#ff9440"),
            ucol("#ffd264"),
        )

    init {
        val rng = uRng(seed, 41)
        for (k in 0 until PARTICLES) {
            px[k] = rng.float() * UCOLS
            py[k] = rng.float() * H
            phase[k] = rng.float()
        }
        for (y in 0 until UROWS) {
            for (x in 0 until UCOLS) {
                val dx = (x + 0.5f - 96f) / 96f
                val dy = ((y + 0.5f) * U_ROW_U - H / 2f) / (H / 2f)
                val v = 0.03f + 0.03f * (1f - (dx * dx + dy * dy) * 0.5f)
                back.set(y * UCOLS + x, v * 0.6f, v * 0.8f, v * 1.3f, 0f)
            }
        }
        palette = UPalette(buildPalette())
    }

    private fun buildPalette(): List<UCol> {
        val out = ArrayList<UCol>()
        for (h in hues) out += uramp(8, UCol(0.02f, 0.03f, 0.06f), h.scale(0.5f), h, h.mix(UCol(1f, 1f, 1f), 0.75f))
        out += uramp(6, ucol("#02030a"), ucol("#0a1224"), ucol("#1a2c4a"))
        out += listOf(ucol("#ffffff"), ucol("#e0f4ff"))
        return out
    }

    /** The flow at [x], [y] in width units at loop phase [u]: a blend of two noise fields plus two orbiting whirls. */
    private fun field(
        x: Float,
        y: Float,
        u: Float,
        out: FloatArray,
    ) {
        val phi = UTAU * u
        val a = noiseA.fbm(x * 0.012f, y * 0.012f, 2)
        val b = noiseB.fbm(x * 0.012f, y * 0.012f, 2)
        val ang = UTAU * 2.2f * (a * cos(phi) + b * sin(phi))
        var vx = cos(ang)
        var vy = sin(ang)
        for (w in 0 until 2) {
            val wx = if (w == 0) 58f + 22f * cos(phi) else 140f + 20f * cos(phi + 2.2f)
            val wy = if (w == 0) 52f + 18f * sin(phi) else 56f + 16f * sin(phi + 2.2f)
            val dx = x - wx
            val dy = y - wy
            val d2 = dx * dx + dy * dy
            val s = (if (w == 0) 1f else -1f) * 320f / (d2 + 260f)
            vx += -dy * s * 0.14f
            vy += dx * s * 0.14f
        }
        out[0] = vx
        out[1] = vy
    }

    private val tmp = FloatArray(2)

    private fun splat(
        x: Float,
        y: Float,
        c: UCol,
        k: Float,
    ) {
        val ix = floor(x).toInt()
        val iy = floor(y / U_ROW_U).toInt()
        for (dy in -1..1) {
            for (dx in -1..1) {
                val cx = ix + dx
                val cy = iy + dy
                if (cx < 0 || cx >= UCOLS || cy < 0 || cy >= UROWS) continue
                val ex = cx + 0.5f - x
                val ey = ((cy + 0.5f) * U_ROW_U - y) / 1.8f
                val w = k * exp(-(ex * ex) / 0.8f - ey * ey / 1.1f)
                val i = cy * UCOLS + cx
                lr[i] += c.r * w
                lg[i] += c.g * w
                lb[i] += c.b * w
            }
        }
    }

    private fun hueAt(angle: Float): UCol {
        var t = angle / UTAU
        t -= floor(t)
        val p = t * hues.size
        val i = floor(p).toInt() % hues.size
        return hues[i].mix(hues[(i + 1) % hues.size], p - floor(p))
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(back)
        for (i in 0 until UCELLS) {
            lr[i] = back.r[i]
            lg[i] = back.g[i]
            lb[i] = back.b[i]
        }
        for (k in 0 until PARTICLES) {
            val age = u * CYCLES + phase[k]
            val a = age - floor(age)
            val n = (a * STEPS).toInt()
            var x = px[k]
            var y = py[k]
            for (j in 0..n) {
                val uj = u - (a - j.toFloat() / STEPS) / CYCLES
                field(x, y, uj, tmp)
                val ang = atan2(tmp[1], tmp[0])
                trailX[j] = x
                trailY[j] = y
                trailA[j] = ang
                val sp = sqrt(tmp[0] * tmp[0] + tmp[1] * tmp[1])
                x += tmp[0] / sp.coerceAtLeast(0.2f) * STEP_LEN * (0.7f + 0.5f * sp)
                y += tmp[1] / sp.coerceAtLeast(0.2f) * STEP_LEN * (0.7f + 0.5f * sp)
            }
            val env = sin(3.1415927f * a).let { it * it.coerceAtLeast(0f) }.let { sqrt(it) }
            val from = (n - TRAIL).coerceAtLeast(0)
            for (j in from..n) {
                val fade = exp(-(n - j) * 0.1f)
                val c = hueAt(trailA[j] + u * 0.0f)
                splat(trailX[j], trailY[j], c, 0.4f * fade * env)
            }
            if (k % 3 == 0 && env > 0.35f) {
                val hx = trailX[n]
                val hy = trailY[n]
                splat(hx, hy, UCol(1f, 1f, 1f), 0.4f * env)
            }
        }
        for (i in 0 until UCELLS) frame.tone(i, lr[i], lg[i], lb[i], 0.3f)
        cores(u)
        frame.output(grid, palette)
    }

    /** The two whirl centres: a glow and a ring of dots turning with the whirl. */
    private fun cores(u: Float) {
        val phi = UTAU * u
        for (w in 0 until 2) {
            val wx = if (w == 0) 58f + 22f * cos(phi) else 140f + 20f * cos(phi + 2.2f)
            val wy = if (w == 0) 52f + 18f * sin(phi) else 56f + 16f * sin(phi + 2.2f)
            val c = if (w == 0) ucol("#ff9440") else ucol("#2fb8ff")
            frame.glow(wx, wy, 14f, c, 1.1f)
            for (d in 0 until 10) {
                val th = UTAU * d / 10f + (if (w == 0) 1f else -1f) * phi * 2f
                val x = (wx + 5.5f * cos(th)).toInt()
                val y = ((wy + 5.5f * sin(th)) / U_ROW_U).toInt()
                frame.put(x, y, c.mix(UCol(1f, 1f, 1f), 0.5f), 1.9f, if (d % 5 == 0) '*' else '·')
            }
            frame.put(wx.toInt(), (wy / U_ROW_U).toInt(), UCol(1f, 1f, 1f), 2f, '●')
        }
    }
}

/**
 * About five hundred particles ride a flow field that is the blend of two noise fields, turned through a full
 * cycle of the blend once per loop, with two whirls orbiting each other on top. Each particle's position is found by
 * integrating from its own start through the field as it was while the particle lived, so any frame can be drawn
 * alone and the loop closes. Trails are coloured by the direction of the flow, fade toward their tails, and add up
 * where streams cross.
 */
public fun flowFieldParticlesPiece(seed: Int = 0): AsciiPiece {
    val scene = Flow(seed)
    return asciiPiece(
        name = "flow field particles",
        ground = Rgb.fromHex("#02030a"),
        category = "generative",
        cols = UCOLS,
        rows = UROWS,
        fps = 24,
        still = 6f,
        loop = LOOP,
        note = "glowing particle trails riding a breathing noise flow field with two orbiting whirls",
    ) { time, grid -> scene.draw(uLoopTime(time, LOOP), grid) }
}

/**
 * Particles streaming along a breathing flow field, coloured by direction.
 *
 * @param seed picks the noise field and where the particles start.
 */
@Composable
public fun AsciiFlowFieldParticles(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "Glowing particle trails streaming along a swirling flow field",
) {
    val piece = remember(seed) { flowFieldParticlesPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
