package com.jantursky.kascii.gallery.v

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
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 18f
private const val CX = 96f
private const val CY = 54f
private const val SQUASH = 0.2f
private const val RAD_A = 15f
private const val RAD_B = 6.5f
private const val ORBIT_A = 21f
private const val ORBIT_B = 52f
private const val GRAINS = 150
private const val DISC = 12f

private class Duo(
    seed: Int,
) {
    private val frame = VFrame()
    private val back = VFrame()
    private val palette: VPalette
    private val surface = VLattice(seed, 121)
    private val gas = VLattice(seed, 122)
    private val ux = FloatArray(GRAINS)
    private val uv = FloatArray(GRAINS)
    private val uk = FloatArray(GRAINS)
    private val ua = FloatArray(GRAINS)
    private val ur = FloatArray(GRAINS)

    init {
        val rng = vRng(seed, 123)
        for (k in 0 until GRAINS) {
            ux[k] = rng.float()
            uv[k] = (rng.float() - 0.5f) * 2f
            uk[k] = rng.float()
            ua[k] = rng.float() * VTAU
            ur[k] = 0.45f + rng.float() * 0.55f
        }
        palette = VPalette(buildPalette())
        paintBack(seed)
    }

    private fun buildPalette(): List<VCol> =
        vramp(8, vcol("#020309"), vcol("#080c20"), vcol("#121c48"), vcol("#243478")) +
            vramp(12, vcol("#1a0804"), vcol("#7a2410"), vcol("#e0642a"), vcol("#ffd8a0")) +
            vramp(12, vcol("#040c1c"), vcol("#2a58b0"), vcol("#8ac4ff"), vcol("#f4faff")) +
            vramp(8, vcol("#1c1004"), vcol("#a8681a"), vcol("#ffd060"), vcol("#fffbe0")) +
            vramp(6, vcol("#160a22"), vcol("#5a2e78"), vcol("#c898f0")) +
            vramp(4, vcol("#101218"), vcol("#7a8298"), vcol("#ffffff"))

    private fun paintBack(seed: Int) {
        val stars = VStars(seed, 160, 124)
        for (k in 0 until 160) {
            val cx = stars.x[k].toInt()
            val cy = (stars.y[k] / V_ROW_U).toInt()
            if (cx !in 0 until VCOLS || cy !in 0 until VROWS) continue
            val glyph =
                if (stars.bright[k] > 0.8f) {
                    '*'
                } else if (stars.bright[k] > 0.45f) {
                    '•'
                } else {
                    '·'
                }
            back.put(cx, cy, vcol("#9aaee0").scale(0.35f + 0.65f * stars.bright[k]), 1f, glyph)
        }
    }

    /** A far spiral galaxy in the corner; two arms, so a half turn per loop shows the same picture. */
    private fun galaxy(t: Float) {
        val gx = 154f
        val gy = 24f
        for (y in 0 until VROWS) {
            val wy = (y + 0.5f) * V_ROW_U
            if (abs2(wy - gy) > 40f) continue
            for (x in 0 until VCOLS) {
                val dx = x + 0.5f - gx
                if (abs2(dx) > 46f) continue
                val px = dx * 0.92f
                val py = (wy - gy) * 1.5f
                val r = sqrt(px * px + py * py)
                if (r > 40f || r < 0.5f) continue
                val a = atan2(py, px) - t / LOOP * VTAU * 0.5f
                val arm = 0.5f + 0.5f * cos(2f * (a - 0.55f * kotlin.math.ln(r + 1f) * 2.2f))
                val core = exp(-r * r / 40f)
                val disc = exp(-r / 13f)
                val v = (0.16f * disc * (0.1f + arm * arm) + 0.5f * core) * 0.9f
                if (v < 0.02f) continue
                val i = y * VCOLS + x
                frame.set(
                    i,
                    frame.r[i] + v * 0.9f,
                    frame.g[i] + v * 0.85f,
                    frame.b[i] + v * 1.2f,
                    max(frame.cov[i], min(1f, v * 4f)),
                )
            }
        }
    }

    private fun abs2(v: Float): Float = if (v < 0f) -v else v

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val th = t / LOOP * VTAU
        val c = cos(th)
        val s = sin(th)
        frame.copyFrom(back)
        galaxy(t)
        orbitTrace()
        val ax = CX - ORBIT_A * c
        val ay = CY - ORBIT_A * s * SQUASH
        val bx = CX + ORBIT_B * c
        val by = CY + ORBIT_B * s * SQUASH
        frame.glow(ax, ay, 26f, vcol("#ff6a28"), 0.17f)
        frame.glow(bx, by, 16f, vcol("#6a9aff"), 0.2f)
        // s > 0: B is nearer the viewer (lower on the screen), so A is drawn first.
        if (s > 0f) {
            giant(ax, ay, t)
            stream(ax, ay, bx, by, t)
            companion(bx, by, t)
        } else {
            companion(bx, by, t)
            stream(ax, ay, bx, by, t)
            giant(ax, ay, t)
        }
        frame.output(grid, palette)
    }

    private fun orbitTrace() {
        val n = 150
        for (k in 0 until n) {
            val a = k.toFloat() / n * VTAU
            val x = CX + ORBIT_B * cos(a)
            val y = CY + ORBIT_B * sin(a) * SQUASH
            val cx = x.toInt()
            val cy = (y / V_ROW_U).toInt()
            if (cx in 0 until VCOLS && cy in 0 until VROWS && k % 2 == 0) frame.put(cx, cy, vcol("#2c3a66"), 1f, '·')
        }
    }

    private fun giant(
        cx: Float,
        cy: Float,
        t: Float,
    ) {
        star(cx, cy, RAD_A, t, 3f, 1.0f, 0.42f, 0.14f, 2.6f)
        // Prominences: arcs of glowing gas that rise off the limb and fall back.
        for (k in 0 until 4) {
            val a = VTAU * (k / 4f + 0.08f * k) + VTAU * t / LOOP * (if (k % 2 == 0) 1f else -1f)
            val h = 3.5f + 3f * sin(VTAU * (t / LOOP * 2f + k * 0.25f))
            for (j in 0..10) {
                val f = j / 10f
                val rr = RAD_A + 1f + h * sin(3.1415927f * f)
                val aa = a + (f - 0.5f) * 0.45f
                val x = (cx + rr * cos(aa)).toInt()
                val y = ((cy + rr * sin(aa)) / V_ROW_U).toInt()
                val glyph = if (j % 3 == 0) '•' else '·'
                if (x in 0 until VCOLS && y in 0 until VROWS) frame.put(x, y, vcol("#ff9448"), 1f, glyph)
            }
        }
    }

    private fun companion(
        cx: Float,
        cy: Float,
        t: Float,
    ) {
        disc(cx, cy, t, backHalf = true)
        star(cx, cy, RAD_B, t, 6f, 0.7f, 0.86f, 1.15f, 1.2f)
        disc(cx, cy, t, backHalf = false)
        // Diffraction spikes.
        for (k in 1..10) {
            val f = 1f - k / 11f
            val c = vcol("#cfe4ff").scale(0.25f + 0.75f * f)
            for (sgn in intArrayOf(-1, 1)) {
                val x = (cx + sgn * (RAD_B + k * 1.1f)).toInt()
                val y = (cy / V_ROW_U).toInt()
                val open = x in 0 until VCOLS && y in 0 until VROWS
                if (open && frame.cov[y * VCOLS + x] < 1.4f) frame.put(x, y, c, 1f, '-')
                val y2 = ((cy + sgn * (RAD_B + k * 0.9f) * 1.6f) / V_ROW_U).toInt()
                val x2 = cx.toInt()
                val open2 = x2 in 0 until VCOLS && y2 in 0 until VROWS
                if (open2 && frame.cov[y2 * VCOLS + x2] < 1.4f) frame.put(x2, y2, c, 1f, '|')
            }
        }
    }

    /** One star: a limb-darkened sphere with convection cells drifting across it. */
    private fun star(
        cx: Float,
        cy: Float,
        rad: Float,
        t: Float,
        cells: Float,
        r: Float,
        g: Float,
        b: Float,
        grain: Float,
    ) {
        val y0 = max(0, ((cy - rad) / V_ROW_U).toInt() - 1)
        val y1 = min(VROWS - 1, ((cy + rad) / V_ROW_U).toInt() + 1)
        for (y in y0..y1) {
            for (x in max(0, (cx - rad).toInt() - 1)..min(VCOLS - 1, (cx + rad).toInt() + 1)) {
                val nx = (x + 0.5f - cx) / rad
                val ny = ((y + 0.5f) * V_ROW_U - cy) / rad
                val d2 = nx * nx + ny * ny
                if (d2 > 1f) continue
                val nz = sqrt(1f - d2)
                val lon = asin(nx.coerceIn(-1f, 1f))
                val n = vflow(surface, lon * cells * 0.5f + cx * 0.01f, ny * cells * 0.5f, 2f, t / LOOP * 3f, 3)
                val spot = vsmooth(0.3f, 0.2f, n)
                val limb = 0.3f + 0.7f * nz
                val l = (0.55f + grain * 0.5f * (n - 0.45f)) * limb * (1f - 0.55f * spot)
                val k = max(0.05f, l) * 1.5f
                frame.tone(y * VCOLS + x, r * k + 0.1f * k * k, g * k + 0.05f * k * k, b * k + 0.04f * k * k, 0.16f)
            }
        }
    }

    /** An accretion disc round the companion: clumps of gas on tilted rings, spiralling slowly. */
    private fun disc(
        cx: Float,
        cy: Float,
        t: Float,
        backHalf: Boolean,
    ) {
        for (k in 0 until GRAINS) {
            val rr = (RAD_B + 2f + (DISC - RAD_B) * ur[k]) * 1.3f
            val turns = 2 + (k % 3)
            val a = ua[k] + VTAU * turns * t / LOOP * (DISC / rr)
            val a2 = a - kotlin.math.floor(a / VTAU) * VTAU
            val front = sin(a2) > 0f
            if (front == backHalf) continue
            val x = (cx + rr * 1.5f * cos(a2)).toInt()
            val y = ((cy + rr * 0.3f * sin(a2)) / V_ROW_U).toInt()
            if (x !in 0 until VCOLS || y !in 0 until VROWS) continue
            val inner = 1f - ur[k]
            val c = vcol("#ffb840").mix(vcol("#fff4d0"), inner)
            val glyph =
                if (inner > 0.55f) {
                    '•'
                } else if (uk[k] > 0.7f) {
                    '*'
                } else {
                    '·'
                }
            frame.put(x, y, c.scale(0.5f + 0.5f * inner), 1f, glyph)
        }
    }

    /** The bridge of gas pulled from the giant's surface toward the companion's disc. */
    private fun stream(
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
        t: Float,
    ) {
        val dx = bx - ax
        val dy = by - ay
        val len = sqrt(dx * dx + dy * dy)
        val dirX = dx / len
        val dirY = dy / len
        val p0x = ax + dirX * RAD_A * 0.92f
        val p0y = ay + dirY * RAD_A * 0.92f
        val p2x = bx - dirX * (DISC * 0.9f)
        val p2y = by - dirY * (DISC * 0.4f) - 3f
        val c1x = (p0x + p2x) * 0.5f - dirY * 12f
        val c1y = (p0y + p2y) * 0.5f + dirX * 12f
        for (k in 0 until 3 * GRAINS / 2) {
            val u = vfract(ux[k % GRAINS] + t / LOOP * 3f + k * 0.37f)
            val om = 1f - u
            val x = om * om * p0x + 2f * om * u * c1x + u * u * p2x
            val y = om * om * p0y + 2f * om * u * c1y + u * u * p2y
            val width = 4.5f * om * om + 0.6f
            val px = x - dirY * uv[k % GRAINS] * width * 0.7f
            val py = y + dirX * uv[k % GRAINS] * width * 0.7f * 0.9f
            val cx = px.toInt()
            val cy = (py / V_ROW_U).toInt()
            if (cx !in 0 until VCOLS || cy !in 0 until VROWS) continue
            val c = vcol("#ff7a30").mix(vcol("#ffe8b0"), u)
            frame.put(cx, cy, c.scale(0.55f + 0.45f * (1f - om * 0.4f)), 1f, if (u > 0.5f) '•' else '·')
        }
    }
}

/**
 * Two stars orbiting their common centre: a huge mottled orange giant and a small, hot blue-white companion
 * with diffraction spikes. The giant's surface seethes and sends up prominences, a stream of gas arcs from it onto
 * a ringed disc of glowing grains around the companion, and the pair eclipse each other twice per orbit, the nearer
 * one always drawn in front. A faint spiral galaxy turns far behind. One orbit per loop. The seed shapes the
 * surface, the gas and the background stars.
 */
public fun binaryStarsPiece(seed: Int = 0): AsciiPiece {
    val scene = Duo(seed)
    return asciiPiece(
        name = "binary stars",
        ground = Rgb.fromHex("#020309"),
        category = "space",
        cols = VCOLS,
        rows = VROWS,
        fps = 24,
        still = 2f,
        loop = LOOP,
        note = "an orange giant and a blue companion orbiting, gas streaming between them, eclipsing twice per loop",
    ) { time, grid -> scene.draw(vLoopTime(time, LOOP), grid) }
}

/**
 * A giant and a hot companion star orbiting each other with a stream of gas between them.
 *
 * @param seed shapes the surface of the stars, the gas and the background.
 */
@Composable
public fun AsciiBinaryStars(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "An orange giant and a blue star orbiting each other, a stream of gas between them",
) {
    val piece = remember(seed) { binaryStarsPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
