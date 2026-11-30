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
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 20f
private const val MAX_ITER = 56
private const val SCALE = 0.0135f
private const val C_RADIUS = 0.7885f
private const val BAND = 28

private class JuliaMorph(
    seed: Int,
) {
    private val frame = TFrame()
    private val palette: TPalette
    private val startAngle = 0.35f + 0.5f * (seed % 7) / 7f
    private val ramp: List<TCol>
    private val inner = tramp(8, tcol("#020208"), tcol("#140a28"), tcol("#4a2a78"), tcol("#b890f0"))

    init {
        // A cyclic ramp: deep blue, cyan, white, gold, magenta and back to blue, so colour bands can flow endlessly.
        val stops =
            listOf("#06103a", "#1060c8", "#40d8ff", "#ffffff", "#ffd060", "#e0502a", "#a01c70", "#3c1470", "#06103a")
                .map { tcol(it) }
        ramp = tramp(BAND, *stops.toTypedArray())
        val dim = ramp.map { it.scale(0.5f) }
        val dark = ramp.map { it.scale(0.22f) }
        palette = TPalette(ramp + dim + dark + inner)
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        val th = startAngle + TTAU * u
        val cr = C_RADIUS * cos(th)
        val ci = C_RADIUS * sin(th)
        // Colour bands flow outward a whole number of band cycles per loop.
        val flow = 2f * u
        for (y in 0 until TROWS) {
            for (x in 0 until TCOLS) {
                var zr = (x + 0.5f - 96f) * SCALE
                var zi = (y + 0.5f - 24f) * T_ROW_U * SCALE
                var n = 0
                var trap = 1e9f
                var m2 = 1f
                while (n < MAX_ITER) {
                    val r2 = zr * zr + zi * zi
                    if (r2 > 256f) {
                        m2 = r2
                        break
                    }
                    val nr = zr * zr - zi * zi + cr
                    zi = 2f * zr * zi + ci
                    zr = nr
                    // Orbit trap: how close the orbit comes to a point, which paints the inside.
                    val dx = zr - 0.1f
                    val dy = zi + 0.05f
                    trap = min(trap, dx * dx + dy * dy)
                    n++
                }
                val i = y * TCOLS + x
                if (n >= MAX_ITER) {
                    val glow = exp(-sqrt(trap) * 3.2f)
                    val k = (glow * 7f).toInt().coerceIn(0, 7)
                    val c = inner[k]
                    frame.tone(i, c.r * 0.9f + 0.01f, c.g * 0.9f + 0.01f, c.b * 0.9f + 0.015f, 0.3f)
                    continue
                }
                // A smooth iteration count, so the bands have no steps.
                val nu = n + 1f - ln(0.5f * ln(m2)) / 0.6931472f
                val p = nu * 0.11f - flow
                val idx = ((p - kotlin.math.floor(p)) * BAND).toInt().coerceIn(0, BAND - 1)
                val c = ramp[idx]
                // Near the set the colours darken, far away they fade, so the filigree stands out.
                val edge = exp(-nu * 0.06f)
                val ridge = 0.5f + 0.5f * sin(nu * 3.1f)
                val bright = (0.35f + 0.65f * edge) * (0.78f + 0.22f * ridge)
                frame.tone(i, c.r * bright, c.g * bright, c.b * bright, 0.2f)
            }
        }
        locator(th)
        frame.output(grid, palette)
    }

    /** A little ring in the lower left shows where the constant c is on its circle. */
    private fun locator(th: Float) {
        val cx = 14f
        val cy = 40f
        val rr = 7f
        for (k in 0 until 40) {
            val a = TTAU * k / 40f
            frame.put(
                (cx + rr * cos(a)).toInt(),
                (cy + rr * sin(a) / T_ROW_U).toInt(),
                TCol(0.5f, 0.55f, 0.7f),
                1f,
                '·',
            )
        }
        val mx = (cx + rr * cos(th)).toInt()
        val my = (cy + rr * sin(th) / T_ROW_U).toInt()
        frame.put(mx, my, TCol(1f, 0.9f, 0.4f), 2f, '●')
        frame.put(cx.toInt(), cy.toInt(), TCol(0.5f, 0.55f, 0.7f), 1f, '+')
    }
}

/**
 * The Julia set of z squared plus c, drawn as a shader while c walks once around a circle: the set grows, pinches
 * into dust, then blooms again as a connected filigree. Escape time is smoothed into flowing colour bands that
 * stream outward, the inside glows by an orbit trap, and a small dial in the corner marks where c is. The seed turns
 * the start of the walk. The walk covers the circle exactly once and the bands flow two whole cycles per loop.
 */
public fun juliaMorphPiece(seed: Int = 0): AsciiPiece {
    val scene = JuliaMorph(seed)
    return asciiPiece(
        name = "julia morph",
        ground = Rgb.fromHex("#020208"),
        category = "shaders",
        cols = TCOLS,
        rows = TROWS,
        fps = 24,
        still = 5f,
        loop = LOOP,
        note = "a Julia set that morphs as its constant walks around a circle, with flowing colour bands",
    ) { time, grid -> scene.draw(tLoopTime(time, LOOP), grid) }
}

/**
 * A Julia set morphing as its constant circles.
 *
 * @param seed turns the start of the constant's walk.
 */
@Composable
public fun AsciiJuliaMorph(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A Julia set fractal morphing slowly with flowing bands of colour",
) {
    val piece = remember(seed) { juliaMorphPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
