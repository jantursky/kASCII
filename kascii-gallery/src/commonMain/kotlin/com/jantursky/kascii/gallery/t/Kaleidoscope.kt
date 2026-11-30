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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 18f
private const val SECTORS = 8
private const val DISC = 50f
private const val HUES = 6

private val JEWELS =
    arrayOf(
        floatArrayOf(0.95f, 0.15f, 0.25f),
        floatArrayOf(1f, 0.62f, 0.1f),
        floatArrayOf(0.2f, 0.85f, 0.45f),
        floatArrayOf(0.15f, 0.65f, 1f),
        floatArrayOf(0.62f, 0.3f, 1f),
        floatArrayOf(1f, 0.4f, 0.75f),
    )

private class Kaleido(
    private val seed: Int,
) {
    private val frame = TFrame()
    private val palette: TPalette
    private val ux = FloatArray(TCELLS)
    private val uy = FloatArray(TCELLS)
    private val rad = FloatArray(TCELLS)
    private val ang = FloatArray(TCELLS)
    private val shift = (Noise.hash(1, 2, 3, seed) * 3f)
    private val tilt = (Noise.hash(4, 5, 6, seed) - 0.5f) * 1.2f

    init {
        for (y in 0 until TROWS) {
            for (x in 0 until TCOLS) {
                val i = y * TCOLS + x
                ux[i] = x + 0.5f - 96f
                uy[i] = (y + 0.5f - 24f) * T_ROW_U
                rad[i] = sqrt(ux[i] * ux[i] + uy[i] * uy[i])
                ang[i] = atan2(uy[i], ux[i])
            }
        }
        val hues =
            JEWELS.map { c ->
                val dim = TCol(c[0] * 0.4f, c[1] * 0.4f, c[2] * 0.4f)
                tramp(7, tcol("#04020a"), dim, TCol(c[0], c[1], c[2]), TCol(1f, 1f, 1f))
            }
        palette =
            TPalette(
                hues.flatten() +
                    tramp(8, tcol("#050308"), tcol("#241a10"), tcol("#7a5a2a"), tcol("#e8c070"), tcol("#fff4d0")) +
                    listOf(tcol("#000000"), tcol("#0a0610")),
            )
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        val roll = TTAU * u / SECTORS
        // The viewpoint into the pattern circles around once, and a slower swell breathes its scale.
        val ox = 0.9f * cos(TTAU * u) + 0.35f * cos(TTAU * 3f * u)
        val oy = 0.9f * sin(TTAU * u) + 0.35f * sin(TTAU * 2f * u)
        val zoom = 1f + 0.18f * sin(TTAU * 2f * u)
        val seg = TTAU / SECTORS
        for (i in 0 until TCELLS) {
            val r = rad[i]
            if (r > DISC + 14f) {
                outside(i, r, u)
                continue
            }
            if (r > DISC) {
                rim(i, r)
                continue
            }
            // Fold the angle into one mirrored wedge, as two mirrors would.
            var a = ang[i] + roll + tilt
            a -= floor(a / (2f * seg)) * 2f * seg
            a = abs(a - seg)
            val qx = r / DISC * cos(a) * 1.8f / zoom + ox
            val qy = r / DISC * sin(a) * 1.8f / zoom + oy
            var lr = 0f
            var lg = 0f
            var lb = 0f
            // Three layers of cut glass, coarse to fine, each with its own turn and tint.
            for (layer in 0 until 3) {
                val s = 1.1f + layer * 1.35f
                val ca = cos(layer * 0.9f + 0.4f)
                val sa = sin(layer * 0.9f + 0.4f)
                val px = (qx * ca - qy * sa) * s + layer * 3.7f
                val py = (qx * sa + qy * ca) * s - layer * 1.9f
                val cx = floor(px)
                val cy = floor(py)
                val fx = px - cx - 0.5f
                val fy = py - cy - 0.5f
                val id = Noise.hash(cx.toInt(), cy.toInt(), layer, seed)
                val hue = (id * HUES + shift + layer).toInt() % HUES
                val d = abs(fx) + abs(fy)
                // A diamond-cut gem: four facets, each catches the light differently.
                val facet = if (fx > fy) (if (fx > -fy) 0 else 3) else (if (fx > -fy) 1 else 2)
                val light = 0.4f + 0.6f * (0.5f + 0.5f * cos(facet * 1.571f + 0.8f + id * 6f))
                val body = tsmooth(0.62f, 0.5f, d)
                val pulse = 0.82f + 0.18f * sin(TTAU * (1 + layer) * u + id * TTAU)
                val core = exp(-d * d * 18f) * 0.55f
                val k = body * (light * 0.85f + core) * pulse * (if (layer == 0) 1f else 0.62f)
                val c = JEWELS[hue]
                lr += c[0] * k
                lg += c[1] * k
                lb += c[2] * k
                // A bright cut line along the gem's edge.
                val edge = exp(-(d - 0.5f) * (d - 0.5f) * 220f) * 0.35f
                lr += edge * 0.9f
                lg += edge * 0.85f
                lb += edge
            }
            // Fall-off toward the middle of the tube and a glow at the tip of the wedge.
            val v = tsmooth(DISC, DISC * 0.7f, r)
            val centre = exp(-r * r / 260f) * 0.7f
            val k = 0.25f + 0.75f * v
            frame.tone(i, lr * k + centre, lg * k + centre * 0.9f, lb * k + centre * 0.8f, 0.2f)
        }
        sparkles(u)
        frame.output(grid, palette)
    }

    private fun rim(
        i: Int,
        r: Float,
    ) {
        // A brass tube around the glass, shaded across its width and catching a highlight at the top left.
        val k = (r - DISC) / 14f
        val round = sin(k * 3.14159f)
        val hl = exp(-((ang[i] + 2.3f) / 0.5f) * ((ang[i] + 2.3f) / 0.5f)) * 0.5f
        val l = 0.06f + 0.55f * round * round + hl * round
        frame.put(i % TCOLS, i / TCOLS, TCol(l, l * 0.72f, l * 0.35f), 2f)
    }

    private fun outside(
        i: Int,
        r: Float,
        u: Float,
    ) {
        // The dark room, with a faint bloom of the glass's colors spilling past the tube.
        val bloom = exp(-(r - DISC - 14f) / 12f) * 0.1f
        val hue = JEWELS[((ang[i] + 3.2f) / TTAU * HUES * 2f + TTAU * u * 0f).toInt().coerceIn(0, 11) % HUES]
        val l = 0.012f + bloom
        frame.tone(i, l * (0.4f + hue[0]), l * (0.4f + hue[1]), l * (0.5f + hue[2]), 0.2f)
    }

    private fun sparkles(u: Float) {
        // Glints on the glass: a few points flash in turn, always mirrored in every wedge.
        val seg = TTAU / SECTORS
        for (n in 0 until 6) {
            val rr = 8f + 36f * Noise.hash(n, 9, 9, seed)
            val a0 = seg * (0.15f + 0.7f * Noise.hash(n, 8, 8, seed))
            val flash = max(0f, sin(TTAU * (u * 2f + n / 6f)))
            if (flash < 0.7f) continue
            for (m in 0 until SECTORS * 2) {
                val a = (m / 2) * 2f * seg + (if (m % 2 == 0) a0 else 2f * seg - a0) - 0f
                val x = (96f + rr * cos(a)).toInt()
                val y = (24f + rr * sin(a) / T_ROW_U).toInt()
                if (x < 0 || x >= TCOLS || y < 0 || y >= TROWS) continue
                frame.put(x, y, TCol(1f, 0.97f, 0.85f), 1f, if (flash > 0.93f) '*' else '+')
            }
        }
    }
}

/**
 * A kaleidoscope drawn as a shader: every cell folds its angle into one mirrored wedge of an eight-sided tube and
 * reads three layers of diamond-cut jewel glass there, so the view into the pattern wanders in a loop and the
 * wedges all echo each other. Brass rims the tube and glints flash in every wedge at once. The seed picks the
 * gems' hues and the tilt of the mirrors. The viewpoint circles a whole number of times per loop.
 */
public fun kaleidoscopePiece(seed: Int = 0): AsciiPiece {
    val scene = Kaleido(seed)
    return asciiPiece(
        name = "kaleidoscope",
        ground = Rgb.fromHex("#040208"),
        category = "shaders",
        cols = TCOLS,
        rows = TROWS,
        fps = 24,
        still = 4f,
        loop = LOOP,
        note = "an eight-wedge mirror tube of cut jewel glass drifting through colours, in a brass ring",
    ) { time, grid -> scene.draw(tLoopTime(time, LOOP), grid) }
}

/**
 * A kaleidoscope of drifting jewel glass in a brass tube.
 *
 * @param seed picks the gems' hues and the tilt of the mirrors.
 */
@Composable
public fun AsciiKaleidoscope(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A kaleidoscope of eight mirrored wedges of drifting jewel-coloured glass",
) {
    val piece = remember(seed) { kaleidoscopePiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
