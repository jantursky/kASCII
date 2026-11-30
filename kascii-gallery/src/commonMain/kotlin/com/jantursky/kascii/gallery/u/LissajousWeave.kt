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
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

private const val LOOP = 16f
private const val CX = 96f
private const val CY = 52.8f
private const val STRANDS = 6
private const val SAMPLES = 1100

/** One braid of Lissajous strands: [a] and [b] are the frequencies, [ax] and [ay] the half sizes, [spread] the phase gap. */
private class Braid(
    val cx: Float,
    val cy: Float,
    val ax: Float,
    val ay: Float,
    val a: Int,
    val b: Int,
    val strands: Int,
    val spread: Float,
    val spin: Int,
)

private class Weave(
    seed: Int,
) {
    private val frame = UFrame()
    private val back = UFrame()
    private val palette: UPalette
    private val lr = FloatArray(UCELLS)
    private val lg = FloatArray(UCELLS)
    private val lb = FloatArray(UCELLS)
    private val zb = FloatArray(UCELLS)
    private val tr = FloatArray(UCELLS)
    private val tg = FloatArray(UCELLS)
    private val tb = FloatArray(UCELLS)
    private val br = FloatArray(UCELLS)
    private val hues: List<UCol>
    private val braids: List<Braid>
    private val jitter: Float

    init {
        val rng = uRng(seed, 17)
        jitter = rng.float() * 6.28f
        val a = 3 + rng.int(2)
        braids =
            listOf(
                Braid(CX, CY, 66f, 46f, a, a - 1, STRANDS, 0.4f, 1),
                Braid(26f, CY, 18f, 30f, 1, 2, 3, 0.5f, -1),
                Braid(166f, CY, 18f, 30f, 3, 2, 3, 0.5f, -1),
            )
        hues =
            listOf(
                ucol("#2fe0f0"),
                ucol("#3ab4ff"),
                ucol("#5a7cff"),
                ucol("#8a5cff"),
                ucol("#c050f0"),
                ucol("#ff58b8"),
                ucol("#ff7a70"),
                ucol("#ffa83a"),
                ucol("#ffd84a"),
            )
        buildBack()
        palette = UPalette(buildPalette())
    }

    private fun buildBack() {
        for (y in 0 until UROWS) {
            for (x in 0 until UCOLS) {
                val px = x + 0.5f - CX
                val py = (y + 0.5f) * U_ROW_U - CY
                val r = kotlin.math.sqrt(px * px + py * py * 2.1f)
                val rings = max(0f, sin(r * 0.32f)) * 0.5f
                val v = 0.045f + 0.1f * exp(-r * r / 9000f) + 0.03f * rings * exp(-r * r / 14000f)
                back.set(y * UCOLS + x, v * 0.45f, v * 0.75f, v * 1.2f, 0f)
            }
        }
    }

    private fun buildPalette(): List<UCol> {
        val out = ArrayList<UCol>()
        for (h in hues) out += uramp(9, UCol(0.02f, 0.02f, 0.05f), h.scale(0.55f), h, h.mix(UCol(1f, 1f, 1f), 0.8f))
        out += uramp(8, ucol("#02030a"), ucol("#0a1a30"), ucol("#1d4a66"), ucol("#4a9ab0"))
        out += listOf(ucol("#ffffff"), ucol("#d8f4ff"), ucol("#fff4d0"))
        return out
    }

    private fun clear() {
        frame.copyFrom(back)
        for (i in 0 until UCELLS) {
            lr[i] = back.r[i]
            lg[i] = back.g[i]
            lb[i] = back.b[i]
            zb[i] = -9f
            br[i] = 0f
        }
    }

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
                val w = k * exp(-(ex * ex) / 0.9f - ey * ey / 1.2f)
                val i = cy * UCOLS + cx
                lr[i] += c.r * w
                lg[i] += c.g * w
                lb[i] += c.b * w
            }
        }
    }

    private fun drawBraid(
        bd: Braid,
        u: Float,
        t: Float,
        braidIndex: Int,
    ) {
        val psi = 1.5708f + 0.95f * sin(UTAU * u * bd.spin + jitter)
        for (k in 0 until bd.strands) {
            val hue = hues[(k * (hues.size - 1) / max(1, bd.strands - 1) + braidIndex * 3) % hues.size]
            val delta = k * bd.spread
            val head = UTAU * ofractLoop(u * (2 + k % 2) + k * 0.11f)
            for (s in 0 until SAMPLES) {
                val th = UTAU * s / SAMPLES
                val sc = 1f - 0.13f * k
                val x = bd.cx + bd.ax * sc * sin(bd.a * th + delta + psi)
                val y = bd.cy + bd.ay * sc * sin(bd.b * th)
                val pulse = 0.5f + 0.5f * sin(5f * th - UTAU * 3f * u * bd.spin + k * 0.9f)
                var lit = 0.5f + 0.5f * pulse
                var behind = head - th
                while (behind < 0f) behind += UTAU
                lit += 1.2f * exp(-behind / 0.28f)
                val z = sin(5f * th + 2.1f * k + 2f * psi)
                val ix = floor(x).toInt()
                val iy = floor(y / U_ROW_U).toInt()
                if (ix < 0 || ix >= UCOLS || iy < 0 || iy >= UROWS) continue
                val i = iy * UCOLS + ix
                if (z > zb[i]) {
                    zb[i] = z
                    tr[i] = hue.r
                    tg[i] = hue.g
                    tb[i] = hue.b
                    br[i] = lit
                }
                splat(x, y, hue, 0.02f * lit)
            }
        }
        if (t < 0f) return
    }

    private fun ofractLoop(v: Float): Float = v - floor(v)

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        clear()
        val u = t / LOOP
        for ((n, bd) in braids.withIndex()) drawBraid(bd, u, t, n)
        for (i in 0 until UCELLS) {
            val b = br[i]
            if (zb[i] > -9f && b > 0.12f) {
                val k = if (b > 1f) 1f else b
                val white = if (b > 1.3f) (b - 1.3f).coerceAtMost(0.8f) else 0f
                val c =
                    UCol(
                        tr[i] * (0.5f + 0.5f * k) + white,
                        tg[i] * (0.5f + 0.5f * k) + white,
                        tb[i] * (0.5f + 0.5f * k) + white,
                    )
                if (b > 0.5f) {
                    frame.set(i, c.r, c.g, c.b, if (b > 1.1f) 2f else 1.85f)
                } else {
                    frame.set(i, c.r, c.g, c.b, (b - 0.1f) / 0.4f * 1.2f)
                }
            } else {
                frame.tone(i, lr[i], lg[i], lb[i], 0.3f)
            }
        }
        graticule()
        frame.output(grid, palette)
    }

    /** Scope axes with tick marks in dim teal, drawn under nothing but over the glow. */
    private fun graticule() {
        val col = ucol("#2a6078")
        val my = (CY / U_ROW_U).toInt()
        for (x in 6 until UCOLS - 6) {
            val i = my * UCOLS + x
            if (frame.cov[i] < 0.9f) frame.put(x, my, col, 1f, if ((x - 96) % 8 == 0) '+' else '·')
        }
        for (y in 1 until UROWS - 1) {
            val i = y * UCOLS + 96
            if (frame.cov[i] < 0.9f) frame.put(96, y, col, 1f, if (y % 4 == 0) '+' else '·')
        }
    }
}

/**
 * A braid of nine Lissajous strands, frequencies 3:2 or 4:3 by seed, each offset in phase and tinted along a cyan to
 * amber spectrum, with two small braids at the sides. Where strands cross, a per-sample depth decides which passes
 * over, so the lines read as woven. The relative phase advances one full turn per loop, so the figure folds through
 * its whole family and returns, while brightness pulses run along every strand and a hot comet chases its tail.
 */
public fun lissajousWeavePiece(seed: Int = 0): AsciiPiece {
    val scene = Weave(seed)
    return asciiPiece(
        name = "lissajous weave",
        ground = Rgb.fromHex("#02030a"),
        category = "generative",
        cols = UCOLS,
        rows = UROWS,
        fps = 24,
        still = 5f,
        loop = LOOP,
        note = "nine woven Lissajous strands folding through their phase family, with pulses and a comet on each",
    ) { time, grid -> scene.draw(uLoopTime(time, LOOP), grid) }
}

/**
 * A woven braid of glowing Lissajous curves that folds through its phase family.
 *
 * @param seed picks the frequency ratio of the main braid.
 */
@Composable
public fun AsciiLissajousWeave(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "Glowing woven Lissajous curves folding and unfolding on a dark scope",
) {
    val piece = remember(seed) { lissajousWeavePiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
