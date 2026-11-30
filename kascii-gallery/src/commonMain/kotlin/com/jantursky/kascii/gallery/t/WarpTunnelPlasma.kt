package com.jantursky.kascii.gallery.t

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.jantursky.kascii.compose.AsciiPieceView
import com.jantursky.kascii.compose.AsciiRenderer
import com.jantursky.kascii.core.AsciiPiece
import com.jantursky.kascii.core.Grid
import com.jantursky.kascii.core.Motion
import com.jantursky.kascii.core.Noise
import com.jantursky.kascii.core.Rgb
import com.jantursky.kascii.core.asciiPiece
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 14f
private const val HUE_STEPS = 24
private const val SHADES = 5

private fun hsv(
    h: Float,
    s: Float,
    v: Float,
): TCol {
    val k = (h - floor(h)) * 6f
    val f = k - floor(k)
    val p = v * (1f - s)
    val q = v * (1f - s * f)
    val tt = v * (1f - s * (1f - f))
    return when (k.toInt()) {
        0 -> TCol(v, tt, p)
        1 -> TCol(q, v, p)
        2 -> TCol(p, v, tt)
        3 -> TCol(p, q, v)
        4 -> TCol(tt, p, v)
        else -> TCol(v, p, q)
    }
}

private class WarpTunnel(
    private val seed: Int,
) {
    private val frame = TFrame()
    private val palette: TPalette
    private val ux = FloatArray(TCELLS)
    private val uy = FloatArray(TCELLS)
    private val phaseA = Noise.hash(1, 1, 1, seed) * TTAU
    private val phaseB = Noise.hash(2, 2, 2, seed) * TTAU
    private val hueBase = Noise.hash(3, 3, 3, seed)

    init {
        for (y in 0 until TROWS) {
            for (x in 0 until TCOLS) {
                ux[y * TCOLS + x] = x + 0.5f - 96f
                uy[y * TCOLS + x] = (y + 0.5f - 24f) * T_ROW_U
            }
        }
        val colors = ArrayList<TCol>()
        for (s in 1..SHADES) {
            val sat = 0.85f - 0.1f * s / SHADES
            for (h in 0 until HUE_STEPS) colors.add(hsv(h.toFloat() / HUE_STEPS, sat, s.toFloat() / SHADES))
        }
        colors.add(tcol("#000000"))
        colors.add(tcol("#ffffff"))
        colors.add(tcol("#f0f0ff"))
        palette = TPalette(colors)
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        // The tunnel bends: its mouth drifts in a loop and the whole thing rolls once per cycle.
        val wobx = 16f * cos(TTAU * u) + 6f * cos(TTAU * 3f * u + phaseA)
        val woby = 12f * sin(TTAU * u) + 5f * sin(TTAU * 2f * u + phaseB)
        val roll = TTAU * u
        val hueShift = hueBase + u
        for (i in 0 until TCELLS) {
            val px = ux[i] - wobx
            val py = uy[i] - woby
            val r = sqrt(px * px + py * py)
            val rn = r / 52f
            val a = atan2(py, px) + roll
            // Depth along the tunnel: it grows as the wall nears the vanishing point.
            val w = 1.8f / (rn + 0.07f)
            val dive = TTAU * 4f * u
            val c =
                sin(w * 1.9f - dive) +
                    sin(a * 5f + w * 0.9f - TTAU * 2f * u + phaseA) +
                    sin(a * 3f - w * 0.7f + TTAU * u + phaseB) +
                    0.8f * sin(sqrt((px * 0.5f) * (px * 0.5f) + py * py) * 0.22f - TTAU * 2f * u)
            val hue = c * 0.11f + hueShift + 0.12f * sin(w * 0.5f)
            // Rings of struts along the tunnel and ribs down its length catch the light.
            val ringPos = (w * 0.55f - 3f * u * 1f)
            val ring = exp(-(ringPos - floor(ringPos) - 0.5f).let { it * it } * 90f)
            val rib = exp(-sin(a * 6f).let { 1f - abs(it) }.let { it * it } * 600f)
            val fog = tsmooth(0.02f, 0.5f, rn) * (1f - 0.35f * tsmooth(0.85f, 1.4f, rn))
            var v = (0.55f + 0.25f * sin(c * 1.7f)) * fog
            v += 0.55f * ring * fog + 0.4f * rib * fog * tsmooth(0.12f, 0.6f, rn)
            val core = exp(-rn * rn / 0.0035f)
            val glow = exp(-rn * 2.6f) * 0.5f
            val col = hsv(hue, 0.88f - 0.5f * ring * fog, 1f)
            val l = v + glow * 0.45f
            frame.tone(i, col.r * l + core, col.g * l + core, col.b * l + core, 0.2f)
        }
        stars(u)
        frame.output(grid, palette)
    }

    private fun stars(u: Float) {
        // Streaks flung outward from the vanishing point, each running one lap per loop.
        for (k in 0 until 56) {
            val a = Noise.hash(k, 5, 5, seed) * TTAU
            val speed = 1 + k % 3
            val p = (Noise.hash(k, 6, 6, seed) + u * speed) % 1f
            val r0 = 6f + 78f * p * p
            for (s in 0 until 3) {
                val rr = r0 - s * (1f + 7f * p)
                if (rr < 4f) continue
                val x = (96f + 16f * cos(TTAU * u) + rr * cos(a)).toInt()
                val y = (24f + 5.5f * sin(TTAU * u) + rr * sin(a) / T_ROW_U).toInt()
                if (x < 0 || x >= TCOLS || y < 0 || y >= TROWS) continue
                val glyph =
                    if (s == 0) {
                        '*'
                    } else if (abs(cos(a)) > 0.7f) {
                        '-'
                    } else if (abs(sin(a)) > 0.7f) {
                        '|'
                    } else {
                        '.'
                    }
                val k2 = (1f - s * 0.3f) * tsmooth(0f, 0.25f, p)
                frame.put(x, y, TCol(k2, k2, k2 * 0.95f), 1f, glyph)
            }
        }
    }
}

/**
 * A plasma wrapped on the walls of a warp tunnel, drawn as a shader: every cell is turned into an angle and a depth
 * around a vanishing point that drifts in a circle, sums of sines of both give the plasma its hue, rings and ribs
 * pass by as struts, fog and a white core hide the far end, and star streaks fly outward. The seed shifts the hues
 * and phases. Every wave repeats a whole number of times per loop.
 */
public fun warpTunnelPlasmaPiece(seed: Int = 0): AsciiPiece {
    val scene = WarpTunnel(seed)
    return asciiPiece(
        name = "warp tunnel plasma",
        ground = Rgb.fromHex("#000000"),
        category = "shaders",
        cols = TCOLS,
        rows = TROWS,
        fps = 24,
        still = 3f,
        loop = LOOP,
        note = "a rainbow plasma on the walls of a bending warp tunnel with rings, ribs and star streaks",
    ) { time, grid -> scene.draw(tLoopTime(time, LOOP), grid) }
}

/**
 * A plasma-lit warp tunnel you fall through.
 *
 * @param seed shifts the hues and phases.
 */
@Composable
public fun AsciiWarpTunnelPlasma(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A bending tunnel of rainbow plasma with rings and star streaks rushing past",
) {
    val piece = remember(seed) { warpTunnelPlasmaPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
