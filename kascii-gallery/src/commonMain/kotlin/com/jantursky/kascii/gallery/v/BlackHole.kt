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
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 20f
private const val CX = 96f
private const val CY = 52.8f
private const val RS = 15f
private const val R_IN = 22f
private const val R_OUT = 92f
private const val COS_I = 0.19f
private const val STARS = 230
private const val PERIOD = 96f
private const val EINSTEIN = 17f

private class Hole(
    seed: Int,
) {
    private val frame = VFrame()
    private val palette: VPalette
    private val gas = VLattice(seed, 101)
    private val dust = VLattice(seed, 102)
    private val stars = VStars(seed, STARS, 103)

    init {
        palette = VPalette(buildPalette())
    }

    private fun buildPalette(): List<VCol> =
        vramp(10, vcol("#000000"), vcol("#1c0804"), vcol("#5a1808"), vcol("#b04010")) +
            vramp(10, vcol("#2a0c04"), vcol("#c85a10"), vcol("#ffa838"), vcol("#fff0b0")) +
            vramp(8, vcol("#fff0b0"), vcol("#ffffff"), vcol("#d8ecff")) +
            vramp(8, vcol("#04060e"), vcol("#10183a"), vcol("#2c3c78"), vcol("#6a86d0")) +
            vramp(6, vcol("#14081c"), vcol("#4a2060"), vcol("#a070d0")) +
            vramp(6, vcol("#101218"), vcol("#586078"), vcol("#c8d0e8"))

    /** Brightness of the disk at plane radius [r] and azimuth [a]: a falling profile cut by streaky, shearing gas. */
    private fun disk(
        r: Float,
        a: Float,
        t: Float,
    ): Float {
        if (r < R_IN - 1f || r > R_OUT) return 0f
        val edge = vsmooth(R_IN - 1f, R_IN + 2.5f, r) * (1f - vsmooth(R_OUT - 28f, R_OUT, r))
        val prof = (R_IN / r).pow(2.1f)
        // Each ring turns a whole number of times per loop, inner rings faster, so the shear closes seamlessly.
        val ring = floor(r / 2.6f)
        val turns = max(1, (9f * (R_IN / (ring * 2.6f + 1f)).pow(1.5f)).roundToInt())
        val ang = a + VTAU * turns * t / LOOP
        val u = cos(ang)
        val v = sin(ang)
        val n = gas.fbm(u * 2.6f + 5f, v * 2.6f + r * 0.16f, 3)
        val fine = dust.fbm(u * 6f + 9f, v * 6f + r * 0.5f, 2)
        val streak = 0.12f + 2.3f * n * n * (0.6f + 0.8f * fine)
        return prof * edge * streak
    }

    private fun heat(
        i: Int,
        temp: Float,
    ) {
        val tt = temp
        frame.tone(i, min(1.2f, tt * 1.45f), min(1.1f, tt * tt * 1.35f), min(1f, tt * tt * tt * 1.1f), 0.1f)
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        frame.clear()
        backdrop(t)
        val drift = t / LOOP * PERIOD
        for (y in 0 until VROWS) {
            for (x in 0 until VCOLS) {
                val dx = x + 0.5f - CX
                val dy = (y + 0.5f) * V_ROW_U - CY
                val rho = sqrt(dx * dx + dy * dy)
                val i = y * VCOLS + x
                var light = 0f
                // The disk seen directly, edge-on enough that its near half sweeps below the hole.
                val v = dy / COS_I
                val r = sqrt(dx * dx + v * v)
                val a = atan2(v, dx)
                val beam = 1f + 0.8f * (-dx / max(r, 1f)).coerceIn(-1f, 1f)
                val near = dy > 0f
                val primary = disk(r, a, t) * beam * beam
                // The far side of the disk is bent over and under the hole: an arc at about the shadow's radius.
                var lensed = 0f
                if (rho > RS * 0.98f) {
                    val tilt = abs(dy) / max(rho, 1f)
                    val reff = R_IN + (rho - RS * 0.98f) * 3.4f
                    val aa = atan2(dy, dx)
                    val b2 = 1f + 0.7f * (-dx / max(rho, 1f))
                    lensed = disk(reff, aa, t) * b2 * b2 * tilt.pow(1.2f) * (if (dy < 0f) 1f else 0.7f)
                }
                var temp = 0f
                if (rho < RS) {
                    // Inside the shadow only the near half of the disk can be seen.
                    if (near && primary > 0.01f) temp = primary
                    if (temp < 0.01f) {
                        frame.set(i, 0f, 0f, 0f, 0f)
                        continue
                    }
                } else {
                    temp = lensed + (if (near || rho > RS) primary else 0f)
                }
                // Photon ring and the glow just outside the horizon.
                val ring = exp(-((rho - RS * 1.03f) / 1.1f) * ((rho - RS * 1.03f) / 1.1f))
                val halo = exp(-(rho - RS) / 5.5f) * 0.28f
                if (rho >= RS) temp += ring * 1.1f + halo
                if (temp > 0.05f) heat(i, temp)
            }
        }
        sparkle(drift)
        frame.output(grid, palette)
    }

    /** Stars drifting sideways behind the hole, displaced as a point mass bends them, plus a faint far-off dust. */
    private fun backdrop(t: Float) {
        val drift = t / LOOP * PERIOD
        for (y in 0 until VROWS) {
            for (x in 0 until VCOLS) {
                val dx = x + 0.5f - CX
                val dy = (y + 0.5f) * V_ROW_U - CY
                val band = exp(-((dy + dx * 0.18f) / 26f) * ((dy + dx * 0.18f) / 26f))
                val v = 0.014f + 0.05f * band
                frame.set(y * VCOLS + x, v * 0.9f, v * 0.7f, v * 1.9f, max(0f, v - 0.045f) * 12f)
            }
        }
        for (k in 0 until STARS) {
            for (copy in 0..1) {
                val sx = (stars.x[k] % PERIOD + drift) % PERIOD + copy * PERIOD
                val px = sx - CX
                val py = stars.y[k] - CY
                val rho = sqrt(px * px + py * py)
                if (rho < 0.5f) continue
                val twinkle = 0.7f + 0.3f * sin(VTAU * (2f * t / LOOP + stars.phase[k]))
                val bright = stars.bright[k] * twinkle
                val big = (rho + sqrt(rho * rho + 4f * EINSTEIN * EINSTEIN)) / 2f
                plot(CX + px / rho * big, CY + py / rho * big, bright, stars.tint[k], big)
                if (stars.bright[k] > 0.5f) {
                    val small = (sqrt(rho * rho + 4f * EINSTEIN * EINSTEIN) - rho) / 2f
                    plot(CX - px / rho * small, CY - py / rho * small, bright * 0.5f, stars.tint[k], small)
                }
            }
        }
    }

    private fun plot(
        x: Float,
        y: Float,
        bright: Float,
        tint: Float,
        rho: Float,
    ) {
        val cx = x.toInt()
        val cy = (y / V_ROW_U).toInt()
        if (cx !in 0 until VCOLS || cy !in 0 until VROWS || rho < RS * 1.02f) return
        val c =
            if (tint < 0.2f) {
                vcol("#ffb888")
            } else if (tint > 0.75f) {
                vcol("#9ab8ff")
            } else {
                vcol("#e8ecff")
            }
        val glyph =
            if (bright > 0.8f) {
                '*'
            } else if (bright > 0.45f) {
                '•'
            } else {
                '·'
            }
        frame.put(cx, cy, c.scale(0.45f + 0.55f * bright), 1f, glyph)
    }

    /** A few bright flares riding the photon ring so the horizon itself seems alive. */
    private fun sparkle(drift: Float) {
        val a0 = drift / PERIOD * VTAU * 3f
        for (k in 0 until 3) {
            val a = a0 + k * VTAU / 3f
            val x = CX + cos(a) * RS * 1.05f
            val y = CY + sin(a) * RS * 1.05f
            val cx = x.toInt()
            val cy = (y / V_ROW_U).toInt()
            if (cx in 0 until VCOLS && cy in 0 until VROWS) frame.put(cx, cy, vcol("#ffffff"), 2f, '*')
        }
    }
}

/**
 * A black hole with its accretion disk, seen nearly edge-on. The dark shadow is ringed by a thin white photon ring,
 * the far half of the disk is bent over the top and under the bottom as a bright arc, and the near half sweeps
 * across the front. Streaky gas shears around it, inner rings faster than outer ones, and the side moving toward
 * the viewer is beamed brighter. Stars drift behind it and are bent around its edge. The seed shapes the gas and
 * the stars.
 */
public fun blackHolePiece(seed: Int = 0): AsciiPiece {
    val scene = Hole(seed)
    return asciiPiece(
        name = "black hole",
        ground = Rgb.fromHex("#000000"),
        category = "space",
        cols = VCOLS,
        rows = VROWS,
        fps = 24,
        still = 3f,
        loop = LOOP,
        note = "a black hole with a sheared, beamed accretion disk bent over its shadow, lensed stars drifting behind",
    ) { time, grid -> scene.draw(vLoopTime(time, LOOP), grid) }
}

/**
 * A black hole with a glowing accretion disk and lensed stars.
 *
 * @param seed shapes the gas of the disk and the stars.
 */
@Composable
public fun AsciiBlackHole(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A black hole with a glowing accretion disk bending light and stars around it",
) {
    val piece = remember(seed) { blackHolePiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
