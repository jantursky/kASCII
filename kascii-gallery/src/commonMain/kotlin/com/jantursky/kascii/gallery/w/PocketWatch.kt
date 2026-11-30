package com.jantursky.kascii.gallery.w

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
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 12f
private const val CX = 96f
private const val CY = 62f
private const val R_CASE = 41f
private const val R_BEZEL = 37f
private const val R_DIAL = 34.5f
private const val SUB_Y = 75f
private const val SUB_R = 8f
private const val CHAIN_CAP = 1200

/** Unit vector toward the lamp, up and to the left. */
private const val LX = -0.62f
private const val LY = -0.78f

private const val HOUR_STEP = WTAU / 12f

private val GOLD = WCol(1f, 0.79f, 0.36f)
private val INK = WCol(0.98f, 0.86f, 0.5f)

private class Watch(
    seed: Int,
) {
    private val back = WFrame()
    private val frame = WFrame()
    private val palette: WPalette
    private val chainIdx = IntArray(CHAIN_CAP)
    private val chainS = FloatArray(CHAIN_CAP)
    private var chainCount = 0
    private val hourAngle: Float

    init {
        val rng = wRng(seed, 3)
        hourAngle = 5.0f + rng.float() * 0.5f
        buildBack(seed)
        buildChain()
        palette = WPalette(buildPalette())
    }

    private fun buildPalette(): List<WCol> =
        wramp(
            22,
            wcol("#0e0803"),
            wcol("#3b2608"),
            wcol("#7a5214"),
            wcol("#c08a28"),
            wcol("#f2c25a"),
            wcol("#fff2c4"),
        ) +
            wramp(12, wcol("#02030a"), wcol("#0b1430"), wcol("#1f3a72"), wcol("#3d62a8"), wcol("#7ea0dc")) +
            wramp(6, wcol("#1c2028"), wcol("#8a94a8"), wcol("#e8eef8")) +
            wramp(10, wcol("#050302"), wcol("#14100b"), wcol("#2c2016"), wcol("#4a3520")) +
            listOf(wcol("#c2321e"), wcol("#ff6a3c"), wcol("#ffffff"))

    private fun buildBack(seed: Int) {
        val lat = WLattice(seed, 21)
        for (y in 0 until WROWS) {
            for (x in 0 until WCOLS) {
                val i = y * WCOLS + x
                val px = wPx(x)
                val py = wPy(y)
                val dx = px - CX
                val dy = py - CY
                val d = sqrt(dx * dx + dy * dy) + 1e-4f
                // The table: warm leather under a lamp, with the watch's soft shadow thrown to the lower right.
                val spot = exp(-(dx * dx + dy * dy * 0.7f) / 6500f)
                val grain = 0.8f + 0.4f * lat.fbm(x * 0.09f, y * 0.35f, 3)
                val sx = px - CX - 5f
                val sy = py - CY - 7f
                val sd = sqrt(sx * sx + sy * sy)
                val shade = 1f - 0.8f * wsmooth(R_CASE + 9f, R_CASE - 4f, sd)
                val v = (0.03f + 0.24f * spot) * grain * shade
                back.tone(i, 0.55f * v, 0.4f * v, 0.26f * v, 0.2f)
                if (d < R_CASE) caseCell(i, dx, dy, d)
            }
        }
        crownAndBow()
        dialMarks()
    }

    private fun caseCell(
        i: Int,
        dx: Float,
        dy: Float,
        d: Float,
    ) {
        val f = (dx * LX + dy * LY) / d
        val phi = atan2(dy, dx)
        if (d >= R_BEZEL) {
            val t = (d - R_BEZEL) / (R_CASE - R_BEZEL)
            val n = (t - 0.5f) * 2f
            var lit = 0.52f + 0.42f * f * n
            val groove = exp(-((t - 0.42f) / 0.07f) * ((t - 0.42f) / 0.07f))
            lit *= 1f - 0.45f * groove
            lit += 0.04f * sin(phi * 150f) * wsmooth(0.7f, 0.95f, t)
            val spec = max(0f, f * n).pow(7f) * 0.7f
            back.set(i, GOLD.r * lit + spec, GOLD.g * lit + spec * 0.95f, GOLD.b * lit + spec * 0.7f, 2f)
            return
        }
        if (d >= R_DIAL) {
            val t = (d - R_DIAL) / (R_BEZEL - R_DIAL)
            val lit = 0.5f - 0.35f * f * (1f - 2f * abs(t - 0.5f)) + 0.12f * t
            back.set(i, GOLD.r * lit * 0.85f, GOLD.g * lit * 0.85f, GOLD.b * lit * 0.85f, 2f)
            return
        }
        // Midnight enamel with a sunburst, and the lip of the bezel shading its lit edge.
        val burst = 0.5f + 0.5f * sin(phi * 40f)
        val radial = 1f - 0.5f * (d / R_DIAL)
        val lip = 0.55f * wsmooth(R_DIAL - 5f, R_DIAL, d) * max(0f, f)
        val lum = (0.15f + 0.1f * burst) * radial * (1f - lip)
        back.set(i, lum * 0.5f, lum * 0.78f, lum * 1.55f, 2f)
        // Subdial, silvered, with a raised rim.
        val sy = dy + CY - SUB_Y
        val sr = sqrt(dx * dx + sy * sy)
        if (sr < SUB_R + 1.5f) {
            val sf = (dx * LX + sy * LY) / (sr + 1e-4f)
            if (sr > SUB_R) {
                val k = 0.55f - 0.3f * sf
                back.set(i, GOLD.r * k, GOLD.g * k, GOLD.b * k, 2f)
            } else {
                val k = 0.55f + 0.2f * (1f - sr / SUB_R) - 0.1f * sf * wsmooth(SUB_R - 3f, SUB_R, sr)
                back.set(i, 0.5f * k, 0.6f * k, 0.8f * k, 2f)
            }
        }
    }

    private fun crownAndBow() {
        for (y in 0 until WROWS) {
            for (x in 0 until WCOLS) {
                val i = y * WCOLS + x
                val px = wPx(x)
                val py = wPy(y)
                val dx = px - CX
                // The crown: a knurled barrel above the case, rounded across its width.
                if (abs(dx) < 5.5f && py > 12f && py < CY - R_CASE + 2f) {
                    val n = dx / 5.5f
                    val knurl = if (((py * 1.2f).toInt() and 1) == 0) 0.88f else 1f
                    val lit = (0.45f + 0.5f * (1f - n * n) - 0.3f * n) * knurl
                    back.set(i, GOLD.r * lit, GOLD.g * lit, GOLD.b * lit, 2f)
                }
                // The bow: a ring for the chain.
                val by = py - 7.5f
                val br = sqrt(dx * dx + by * by)
                if (br < 7.5f && br > 4.6f && by < 6.5f) {
                    val f = (dx * LX + by * LY) / (br + 1e-4f)
                    val n = ((br - 4.6f) / 2.9f - 0.5f) * 2f
                    val lit = 0.55f + 0.4f * f * n
                    back.set(i, GOLD.r * lit, GOLD.g * lit, GOLD.b * lit, 2f)
                }
            }
        }
    }

    private fun dialMarks() {
        val roman = listOf("XII", "I", "II", "III", "IIII", "V", "VI", "VII", "VIII", "IX", "X", "XI")
        for (h in 0 until 12) {
            val a = h * HOUR_STEP
            val r = 25.5f
            val s = roman[h]
            val cx = CX + r * sin(a)
            val cy = (CY - r * cos(a)) / W_ROW_U
            back.text((cx - s.length / 2f + 0.5f).toInt(), cy.toInt(), s, INK)
        }
        for (m in 0 until 60) {
            val a = m * HOUR_STEP / 5f
            val r = R_DIAL - 2.4f
            val x = (CX + r * sin(a)).toInt()
            val y = ((CY - r * cos(a)) / W_ROW_U).toInt()
            if (m % 5 == 0) back.put(x, y, INK, 1f, '●') else back.put(x, y, WCol(0.95f, 0.85f, 0.55f), 1f, '·')
        }
        back.text(CX.toInt() - 3, ((CY - 12f) / W_ROW_U).toInt(), "CHRONOS", WCol(0.8f, 0.68f, 0.4f))
        back.text(CX.toInt() - 3, ((CY - 8.5f) / W_ROW_U).toInt(), "No.1857", WCol(0.55f, 0.5f, 0.42f))
        for (m in 0 until 12) {
            val a = m * HOUR_STEP
            val x = (CX + (SUB_R - 2f) * sin(a)).toInt()
            val y = ((SUB_Y - (SUB_R - 2f) * cos(a)) / W_ROW_U).toInt()
            back.put(x, y, WCol(0.1f, 0.13f, 0.22f), 1f, if (m % 3 == 0) '●' else '·')
        }
    }

    private fun buildChain() {
        val pts =
            listOf(
                floatArrayOf(CX + 5f, 5f),
                floatArrayOf(CX + 22f, 1.5f),
                floatArrayOf(150f, 9f),
                floatArrayOf(169f, 32f),
                floatArrayOf(177f, 62f),
                floatArrayOf(172f, 92f),
                floatArrayOf(158f, 103f),
            )
        val samples = ArrayList<FloatArray>()
        for (k in 0 until pts.size - 1) {
            val p0 = pts[max(0, k - 1)]
            val p1 = pts[k]
            val p2 = pts[k + 1]
            val p3 = pts[min(pts.size - 1, k + 2)]
            for (s in 0 until 40) {
                val t = s / 40f
                samples.add(
                    floatArrayOf(catmull(p0[0], p1[0], p2[0], p3[0], t), catmull(p0[1], p1[1], p2[1], p3[1], t)),
                )
            }
        }
        val total = samples.size
        for (y in 0 until WROWS) {
            for (x in 0 until WCOLS) {
                val px = wPx(x)
                val py = wPy(y)
                if (px < CX || px > 182f || py > 105f) continue
                var best = 99f
                var bs = 0
                for (k in 0 until total - 1) {
                    val dd = wSeg(px, py, samples[k][0], samples[k][1], samples[k + 1][0], samples[k + 1][1])
                    if (dd < best) {
                        best = dd
                        bs = k
                    }
                }
                if (best > 1.6f) continue
                val i = y * WCOLS + x
                val link = bs / 4
                val lit = if (link % 2 == 0) 0.85f else 0.5f
                val edge = 1f - best / 1.6f * 0.4f
                val k = lit * edge
                back.set(i, GOLD.r * k, GOLD.g * k, GOLD.b * k, if (link % 2 == 0) 2f else 1.75f)
                if (chainCount < CHAIN_CAP) {
                    chainIdx[chainCount] = i
                    chainS[chainCount] = bs.toFloat() / total
                    chainCount++
                }
            }
        }
    }

    private fun catmull(
        a: Float,
        b: Float,
        c: Float,
        d: Float,
        t: Float,
    ): Float {
        val t2 = t * t
        val t3 = t2 * t
        return 0.5f * (2f * b + (-a + c) * t + (2f * a - 5f * b + 4f * c - d) * t2 + (-a + 3f * b - 3f * c + d) * t3)
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(back)
        // A glint rides along the chain twice per loop.
        for (k in 0 until chainCount) {
            val q = wfract(chainS[k] * 1.4f - 2f * u) - 0.5f
            val g = exp(-q * q / 0.004f)
            if (g > 0.05f) frame.light(chainIdx[k], WCol(1f, 0.93f, 0.7f), g * 0.8f)
        }
        subSecond(u)
        hand(hourAngle, 21f, 6f, 2.0f, 13f, 2.4f, WCol(0.96f, 0.82f, 0.5f))
        hand(WTAU * u, 31f, 8f, 1.5f, 21f, 1.7f, WCol(0.98f, 0.9f, 0.62f))
        glint(u)
        crownFlash(u)
        frame.put(CX.toInt(), (CY / W_ROW_U).toInt(), WCol(0.4f, 0.28f, 0.1f), 2f, '●')
        frame.output(grid, palette)
    }

    private fun subSecond(u: Float) {
        val s = 60f * u
        val k = floor(s)
        val a = (k + wsmooth(0f, 0.4f, s - k)) * WTAU / 30f
        val ux = sin(a)
        val uy = -cos(a)
        for (y in ((SUB_Y - SUB_R) / W_ROW_U).toInt()..((SUB_Y + SUB_R) / W_ROW_U).toInt() + 1) {
            for (x in (CX - SUB_R).toInt()..(CX + SUB_R).toInt() + 1) {
                if (x !in 0 until WCOLS || y !in 0 until WROWS) continue
                val px = wPx(x)
                val py = wPy(y)
                val dd =
                    wSeg(
                        px,
                        py,
                        CX - ux * 2.5f,
                        SUB_Y - uy * 2.5f,
                        CX + ux * (SUB_R - 2f),
                        SUB_Y + uy * (SUB_R - 2f),
                    )
                val r = sqrt((px - CX) * (px - CX) + (py - SUB_Y) * (py - SUB_Y))
                if (dd < 1.25f && r < SUB_R) frame.put(x, y, WCol(1f, 0.32f, 0.2f), 2f)
            }
        }
        frame.put(CX.toInt(), (SUB_Y / W_ROW_U).toInt(), WCol(1f, 0.85f, 0.4f), 1f, '●')
    }

    private fun hand(
        ang: Float,
        len: Float,
        tail: Float,
        base: Float,
        bulgeAt: Float,
        bulge: Float,
        c: WCol,
    ) {
        val ux = sin(ang)
        val uy = -cos(ang)
        for (y in ((CY - len - 2f) / W_ROW_U).toInt()..((CY + len + 2f) / W_ROW_U).toInt() + 1) {
            for (x in (CX - len - 2f).toInt()..(CX + len + 2f).toInt()) {
                if (x !in 0 until WCOLS || y !in 0 until WROWS) continue
                val px = wPx(x)
                val py = wPy(y)
                val dx = px - CX
                val dy = py - CY
                val s = dx * ux + dy * uy
                val n = -dx * uy + dy * ux
                if (s < -tail || s > len) continue
                val tip = min(1f, (len - s) / 5f)
                val hw = max(1.2f, handHalf(s, len, tail, base, bulgeAt, bulge) * tip)
                // The hand throws a short shadow to the lower right.
                val sdx = dx - 1.8f
                val sdy = dy - 3f
                val ss = sdx * ux + sdy * uy
                val sn = -sdx * uy + sdy * ux
                val i = y * WCOLS + x
                if (abs(n) < hw) {
                    val k = 0.72f + 0.45f * (1f - abs(n) / hw)
                    frame.set(i, c.r * k, c.g * k, c.b * k, 2f)
                } else if (ss > -tail && ss < len && abs(sn) < hw && frame.cov[i] > 1.4f) {
                    frame.r[i] *= 0.35f
                    frame.g[i] *= 0.35f
                    frame.b[i] *= 0.35f
                }
            }
        }
    }

    private fun handHalf(
        s: Float,
        len: Float,
        tail: Float,
        base: Float,
        bulgeAt: Float,
        bulge: Float,
    ): Float {
        val w0 = base * (1f - 0.35f * max(0f, s) / len) * (if (s < 0f) 1f - 0.4f * (-s / tail) else 1f)
        val q = (s - bulgeAt) / 3.2f
        return w0 + bulge * exp(-q * q)
    }

    private fun glint(u: Float) {
        // A soft diagonal reflection crosses the crystal once per loop and is fully off the watch at both ends.
        val sweep = -50f + 290f * u
        for (y in 0 until WROWS) {
            for (x in 0 until WCOLS) {
                val px = wPx(x)
                val py = wPy(y)
                val dx = px - CX
                val dy = py - CY
                if (dx * dx + dy * dy > R_BEZEL * R_BEZEL) continue
                val g = wgauss(px * 0.7f + py * 0.45f, sweep, 9f)
                if (g > 0.03f) frame.light(y * WCOLS + x, WCol(0.7f, 0.82f, 1f), g * 0.5f)
            }
        }
    }

    private fun crownFlash(u: Float) {
        val k = wgauss(u, 0.5f, 0.07f)
        if (k < 0.15f) return
        val c = WCol(1f, 0.93f, 0.7f)
        frame.put(CX.toInt() - 2, 6, WCol(1f, 0.97f, 0.85f), 1f, '*')
        frame.put(CX.toInt() - 4, 6, c, 1f, '-')
        frame.put(CX.toInt(), 6, c, 1f, '-')
        frame.put(CX.toInt() - 2, 5, c, 1f, '|')
    }
}

/**
 * A gold open-face pocket watch lying on leather beneath a lamp, its midnight sunburst dial lit by a drifting
 * reflection. The minute hand makes one turn per loop, the small seconds hand steps twice around, a glint runs along
 * the chain and the crown flashes once. The seed sets the resting hour.
 */
public fun pocketWatchPiece(seed: Int = 0): AsciiPiece {
    val scene = Watch(seed)
    return asciiPiece(
        name = "pocket watch",
        ground = Rgb.fromHex("#050403"),
        category = "objects",
        cols = WCOLS,
        rows = WROWS,
        fps = 24,
        still = 3f,
        loop = LOOP,
        note = "a gold pocket watch with a stepping seconds hand, a sweeping glass glint and a glinting chain",
    ) { time, grid -> scene.draw(wLoopTime(time, LOOP), grid) }
}

/**
 * A gold pocket watch on leather, its hands turning under a drifting reflection.
 *
 * @param seed sets the resting position of the hour hand.
 */
@Composable
public fun AsciiPocketWatch(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A gold pocket watch with a chain, its minute hand turning",
) {
    val piece = remember(seed) { pocketWatchPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
