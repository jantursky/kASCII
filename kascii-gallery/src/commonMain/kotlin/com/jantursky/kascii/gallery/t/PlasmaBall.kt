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
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 16f
private const val SR = 42f
private const val BALL_Y = -5f
private const val TENDRILS = 9
private const val POINTS = 34
private const val CORE_R = 4.6f
private const val PED_TOP = 33f

private class PlasmaBall(
    seed: Int,
) {
    private val frame = TFrame()
    private val palette: TPalette
    private val base = FloatArray(TENDRILS)
    private val swing = FloatArray(TENDRILS)
    private val swingN = IntArray(TENDRILS)
    private val swingPh = FloatArray(TENDRILS)
    private val wigN = Array(TENDRILS) { IntArray(3) }
    private val wigPh = Array(TENDRILS) { FloatArray(3) }
    private val power = FloatArray(TENDRILS)
    private val core = FloatArray(TCELLS)
    private val halo = FloatArray(TCELLS)
    private val blue = FloatArray(TCELLS)
    private val px = FloatArray(POINTS + 1)
    private val py = FloatArray(POINTS + 1)
    private val ux = FloatArray(TCELLS)
    private val uy = FloatArray(TCELLS)
    private val speckle = FloatArray(TCELLS)

    init {
        val rng = tRng(seed, 11)
        for (k in 0 until TENDRILS) {
            base[k] = k * TTAU / TENDRILS + (rng.float() - 0.5f) * 0.3f
            swing[k] = 0.35f + 0.5f * rng.float()
            swingN[k] = 1 + rng.int(2)
            swingPh[k] = rng.float() * TTAU
            for (m in 0 until 3) {
                wigN[k][m] = 2 + m * 2 + rng.int(3)
                wigPh[k][m] = rng.float() * TTAU
            }
            power[k] = 0.6f + 0.4f * rng.float()
        }
        val lat = TLattice(seed, 13)
        for (y in 0 until TROWS) {
            for (x in 0 until TCOLS) {
                val i = y * TCOLS + x
                ux[i] = x + 0.5f - 96f
                uy[i] = (y + 0.5f - 24f) * T_ROW_U
                speckle[i] = lat.fbm(x * 0.2f, y * 0.4f, 2)
            }
        }
        palette =
            TPalette(
                tramp(
                    12,
                    tcol("#03020a"),
                    tcol("#140828"),
                    tcol("#3a1062"),
                    tcol("#8a2aa8"),
                    tcol("#e060e8"),
                    tcol("#ffd0ff"),
                ) +
                    tramp(10, tcol("#02040c"), tcol("#0a1640"), tcol("#2050b0"), tcol("#60b0ff"), tcol("#d0f0ff")) +
                    tramp(8, tcol("#08080e"), tcol("#26262e"), tcol("#64646e"), tcol("#b0b0c0")) +
                    tramp(6, tcol("#2a1030"), tcol("#a050c0"), tcol("#ffffff")) +
                    listOf(tcol("#000000"), tcol("#0c0612")),
            )
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        core.fill(0f)
        halo.fill(0f)
        blue.fill(0f)
        val pulse = 1f + 0.12f * sin(TTAU * 3f * u)
        // The fingertip circles the lower right of the glass once per loop; tendril 0 reaches for it.
        val fingerAng = 0.4f * PI.toFloat() + 0.55f * sin(TTAU * u) + 0.3f * sin(TTAU * 2f * u + 1f)
        for (k in 0 until TENDRILS) {
            val ang =
                if (k == 0) {
                    fingerAng
                } else {
                    base[k] + swing[k] * sin(TTAU * swingN[k] * u + swingPh[k])
                }
            tendril(k, ang, u, k == 0)
        }
        for (y in 0 until TROWS) {
            for (x in 0 until TCOLS) shade(y * TCOLS + x, y, pulse, fingerAng, u)
        }
        frame.output(grid, palette)
    }

    private fun tendril(
        k: Int,
        ang: Float,
        u: Float,
        touch: Boolean,
    ) {
        val dx = cos(ang)
        val dy = sin(ang)
        val nx = -dy
        val ny = dx
        val reach = SR * 0.97f
        for (j in 0..POINTS) {
            val s = j.toFloat() / POINTS
            val r = CORE_R * 0.8f + s * (reach - CORE_R * 0.8f)
            var off = 0f
            for (m in 0 until 3) {
                off +=
                    sin(s * (2.3f + 2.1f * m) * TTAU * 0.5f + wigPh[k][m] + TTAU * wigN[k][m] * u) / (1f + m)
            }
            val env = sin(PI.toFloat() * s)
            off *= (if (touch) 3.4f else 6.5f) * power[k] * env * sqrt(env)
            px[j] = r * dx + nx * off
            py[j] = BALL_Y + r * dy + ny * off
        }
        val bright = power[k] * (if (touch) 1.5f else 1f)
        for (j in 0 until POINTS) {
            val s = (j + 0.5f) / POINTS
            val br = bright * (1.1f - 0.45f * s) * (0.75f + 0.25f * sin(TTAU * (3 + k) * u + k))
            stamp(px[j], py[j], px[j + 1], py[j + 1], br, k % 2 == 1 && !touch)
        }
    }

    private fun stamp(
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
        br: Float,
        isBlue: Boolean,
    ) {
        val pad = 9f
        val x0 = max(0, (min(ax, bx) + 96f - pad).toInt())
        val x1 = min(TCOLS - 1, (max(ax, bx) + 96f + pad).toInt())
        val y0 = max(0, ((min(ay, by) - pad) / T_ROW_U + 24f).toInt())
        val y1 = min(TROWS - 1, ((max(ay, by) + pad) / T_ROW_U + 24f).toInt())
        val sx = bx - ax
        val sy = by - ay
        val ll = sx * sx + sy * sy + 1e-4f
        for (y in y0..y1) {
            for (x in x0..x1) {
                val i = y * TCOLS + x
                val qx = ux[i] - ax
                val qy = uy[i] - ay
                val h = tclamp01((qx * sx + qy * sy) / ll)
                val ex = qx - sx * h
                val ey = qy - sy * h
                val d2 = ex * ex + ey * ey
                core[i] += exp(-d2 / 0.9f) * br * 0.5f
                val hh = exp(-d2 / 12f) * br * 0.07f
                halo[i] += hh
                if (isBlue) blue[i] += hh
            }
        }
    }

    private fun shade(
        i: Int,
        y: Int,
        pulse: Float,
        fingerAng: Float,
        u: Float,
    ) {
        val px = ux[i]
        val py = uy[i] - BALL_Y
        val dist = sqrt(px * px + py * py)
        val d = dist / SR
        if (d < 1f) {
            val glow = exp(-dist / 14f) * 0.3f * pulse
            val h = halo[i]
            val bl = if (h > 1e-4f) min(1f, blue[i] / h) else 0f
            val c = min(1.3f, core[i])
            var lr = 0.025f + glow * 0.55f + h * (1f - 0.65f * bl) * 2.4f + c * 0.95f
            var lg = 0.01f + glow * 0.18f + h * (0.25f + 0.3f * bl) * 2.4f + c * 0.85f
            var lb = 0.05f + glow * 0.8f + h * (0.9f + 0.1f * bl) * 2.4f + c
            val spk =
                max(0f, speckle[i] - 0.55f) * glow * 0.9f * (0.5f + 0.5f * sin(TTAU * 4f * u + (i % TCOLS) * 0.3f))
            lr += spk * 0.6f
            lb += spk
            // The electrode: a white orb with a violet corona.
            if (dist < CORE_R) {
                val q = dist / CORE_R
                lr += 1.1f - 0.4f * q
                lg += 1f - 0.55f * q
                lb += 1.2f
            } else {
                val corona = exp(-(dist - CORE_R) / 3.2f) * 0.7f * pulse
                lr += corona * 0.9f
                lg += corona * 0.4f
                lb += corona
            }
            // Glass: bright rim, a window reflection upper left, a hot spot where the finger touches.
            val rim = tsmooth(0.86f, 1f, d)
            lr += 0.22f * rim
            lg += 0.26f * rim
            lb += 0.4f * rim
            val rx = (px + 20f) / 15f
            val ry = (py + 26f) / 7f
            val spec = exp(-(rx * rx + ry * ry)) * 0.55f
            lr += spec * 0.8f
            lg += spec * 0.85f
            lb += spec
            val fx = px - cos(fingerAng) * SR * 0.97f
            val fy = py - sin(fingerAng) * SR * 0.97f
            val fd = exp(-(fx * fx + fy * fy) / 22f) * (0.75f + 0.25f * sin(TTAU * 5f * u))
            lr += fd
            lg += fd * 0.6f
            lb += fd * 1.1f
            frame.tone(i, lr, lg, lb, 0.22f)
            if (d > 0.985f) frame.set(i, 0.5f, 0.55f, 0.8f, 1.8f)
            return
        }
        // Outside the glass: spill of light on the room, and the metal foot.
        val spill = exp(-(dist - SR) / 15f) * 0.22f * pulse
        val yy = uy[i]
        if (yy > PED_TOP - 1f) {
            val ax = abs(px)
            val tt = (yy - PED_TOP) / (52.8f - PED_TOP)
            val half = if (yy < PED_TOP + 6f) 15f + (yy - PED_TOP) * 0.3f else 17f + 30f * tt * tt
            if (ax < half) {
                val cyl = 1f - (ax / half) * (ax / half)
                val band = 0.5f + 0.5f * sin(yy * 0.9f)
                val shine = exp(-(ax - half * 0.45f) * (ax - half * 0.45f) / 6f) * 0.14f
                val lum = 0.08f + 0.3f * cyl * (0.8f + 0.2f * band) + spill * 1.2f + shine
                frame.tone(i, lum * 0.85f, lum * 0.88f, lum + 0.05f, 0.1f)
                frame.cov[i] = 1.9f
                if (abs(ax - half) < 1f || y == TROWS - 1) frame.set(i, 0.5f, 0.5f, 0.62f, 1.9f)
                return
            }
        }
        frame.tone(i, 0.012f + spill * 0.9f, 0.008f + spill * 0.3f, 0.03f + spill * 1.1f, 0.2f)
    }
}

/**
 * A plasma globe on a metal foot: a white electrode in the middle of a glass sphere throws violet and blue filaments
 * that wriggle to the glass, where they glow brighter. A fingertip circles the glass and one filament follows it.
 * The seed picks the filaments' angles, swing and wiggle. Every motion repeats a whole number of times per loop.
 */
public fun plasmaBallPiece(seed: Int = 0): AsciiPiece {
    val scene = PlasmaBall(seed)
    return asciiPiece(
        name = "plasma ball",
        ground = Rgb.fromHex("#03020a"),
        category = "effects",
        cols = TCOLS,
        rows = TROWS,
        fps = 24,
        still = 3f,
        loop = LOOP,
        note = "a plasma globe with writhing violet filaments that chase a fingertip around the glass",
    ) { time, grid -> scene.draw(tLoopTime(time, LOOP), grid) }
}

/**
 * A plasma globe whose filaments follow a fingertip on the glass.
 *
 * @param seed picks the filaments' angles and wiggle.
 */
@Composable
public fun AsciiPlasmaBall(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A plasma globe with violet filaments reaching for a fingertip on the glass",
) {
    val piece = remember(seed) { plasmaBallPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
