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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val LOOP = 12f
private const val CYCLES = 4
private const val BALLS = 5
private const val RADIUS = 6.2f
private const val STRING = 50f
private const val RAIL_Y = 13.5f
private const val CENTER_X = 96f
private const val BASE_TOP = 73f
private const val AMP = 0.5f

private class Cradle(
    seed: Int,
) {
    private val back = UFrame()
    private val frame = UFrame()
    private val refl = UFrame()
    private val palette: UPalette
    private val motes: List<FloatArray>
    private val brass = ucol("#d8a840")
    private val steelHi = ucol("#f2f7ff")
    private val steelLo = ucol("#907a68")
    private val tilt: Float

    init {
        val rng = uRng(seed, 61)
        tilt = (rng.float() - 0.5f) * 0.1f
        motes =
            List(34) {
                floatArrayOf(
                    20f + rng.float() * 120f,
                    8f + rng.float() * 70f,
                    2f + rng.float() * 6f,
                    rng.float() * UTAU,
                    (1 + rng.int(2)).toFloat(),
                )
            }
        buildBack(seed)
        palette = UPalette(buildPalette())
    }

    private fun buildBack(seed: Int) {
        val lat = ULattice(seed, 5)
        for (y in 0 until UROWS) {
            for (x in 0 until UCOLS) {
                val i = y * UCOLS + x
                val px = x + 0.5f
                val py = (y + 0.5f) * U_ROW_U
                val grain = 0.85f + 0.3f * lat.fbm(px * 0.04f, py * 0.04f, 3)
                val wall = (0.09f + 0.07f * (1f - py / 105f)) * grain
                // The window's light falls in a slanted shaft to the lower right.
                val shaft =
                    max(0f, 1f - kotlin.math.abs((px - 26f) - (py - 30f) * 0.75f - 22f) / 34f) *
                        exp(-(py * py) / 16000f) *
                        0.2f
                val v = wall + shaft
                back.tone(i, v * 1.15f, v * 0.85f, v * 0.55f, 0.34f)
                if (py > 98f) {
                    val cloth = 0.05f + 0.03f * lat.at(px * 0.2f, py * 0.5f)
                    back.set(i, cloth * 0.6f, cloth * 0.9f, cloth * 0.7f, 2f)
                }
            }
        }
        // The window on the back wall: four panes of cold daylight.
        for (y in 2 until 27) {
            for (x in 5 until 44) {
                val mull = (x - 5) % 19 < 2 || (y - 2) % 12 < 2
                val k = 0.8f + 0.2f * lat.at(x * 0.2f, y * 0.4f)
                if (mull) {
                    back.set(y * UCOLS + x, 0.22f, 0.15f, 0.09f, 2f)
                } else {
                    back.set(y * UCOLS + x, 0.95f * k, 0.95f * k, 0.88f * k, 2f)
                }
            }
        }
    }

    private fun buildPalette(): List<UCol> =
        uramp(14, ucol("#050302"), ucol("#2a1a0e"), ucol("#6a4a2a"), ucol("#b88a50")) +
            uramp(10, ucol("#140c03"), ucol("#7a5414"), brass, ucol("#fff0b0")) +
            uramp(12, ucol("#08090c"), ucol("#4a5260"), ucol("#a4b0c4"), steelHi) +
            uramp(10, ucol("#0a0503"), ucol("#3a2210"), ucol("#7a4a22"), ucol("#c08a50")) +
            uramp(6, ucol("#050302"), ucol("#0c1410"), ucol("#1c2a24")) +
            listOf(ucol("#fff4d8"), ucol("#ffffff"), ucol("#ffe08a"), ucol("#d8e0ec"), ucol("#d0c8b8"))

    /** The angles of the five balls at loop phase [u]: only the end balls ever swing, one at a time. */
    private fun angles(u: Float): FloatArray {
        val out = FloatArray(BALLS)
        val ph = u * CYCLES
        val p = ph - kotlin.math.floor(ph)
        val q = (p * 4f).toInt().coerceAtMost(3)
        val s = p * 4f - q
        val half = (PI / 2f).toFloat()
        when (q) {
            0 -> out[0] = -AMP * cos(half * s)
            1 -> out[BALLS - 1] = AMP * sin(half * s)
            2 -> out[BALLS - 1] = AMP * cos(half * s)
            else -> out[0] = -AMP * sin(half * s)
        }
        return out
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(back)
        val th = angles(u)
        val cx = FloatArray(BALLS)
        val cy = FloatArray(BALLS)
        for (i in 0 until BALLS) {
            val pivot = CENTER_X + (i - 2) * RADIUS * 2f
            cx[i] = pivot + STRING * sin(th[i])
            cy[i] = RAIL_Y + STRING * cos(th[i])
        }
        base()
        reflections(cx, cy, th)
        posts()
        shadows(cx)
        for (i in 0 until BALLS) strings(i, cx[i], cy[i], th[i])
        for (i in 0 until BALLS) ball(cx[i], cy[i])
        rail()
        dust(u)
        sparks(u)
        frame.output(grid, palette)
    }

    private fun base() {
        for (y in (BASE_TOP / U_ROW_U).toInt() until (98f / U_ROW_U).toInt()) {
            for (x in 24 until 168) {
                val py = (y + 0.5f) * U_ROW_U
                val top = py < 90f
                val edge = kotlin.math.abs(x - 96f) / 72f
                if (top) {
                    val v = 0.1f + 0.05f * (1f - edge)
                    frame.set(y * UCOLS + x, v * 1.2f, v * 0.7f, v * 0.4f, 2f)
                } else {
                    val grain = 0.5f + 0.5f * sin(x * 0.7f + sin(x * 0.13f) * 3f + py * 0.2f)
                    val v = (0.2f + 0.1f * grain) * (1f - 0.35f * edge)
                    frame.set(y * UCOLS + x, v * 1.3f, v * 0.75f, v * 0.38f, 2f)
                }
            }
        }
    }

    private fun reflections(
        cx: FloatArray,
        cy: FloatArray,
        th: FloatArray,
    ) {
        refl.clear()
        for (i in 0 until BALLS) {
            refl.sphere(cx[i], 2f * BASE_TOP - cy[i], RADIUS, steelHi, -0.5f, 0.7f, 0.6f, 0.3f, 0.2f) { _, ny, _ ->
                steelLo.mix(steelHi, usmooth(0.7f, -0.8f, ny) * 0.6f)
            }
        }
        val yTop = (BASE_TOP / U_ROW_U).toInt()
        val yEnd = (90f / U_ROW_U).toInt()
        for (y in yTop until yEnd) {
            for (x in 24 until 168) {
                val i = y * UCOLS + x
                if (refl.cov[i] <= 0f) continue
                val fade = 0.45f * (1f - (y - yTop).toFloat() / (yEnd - yTop + 1))
                frame.r[i] += (refl.r[i] * 0.7f - frame.r[i]) * fade
                frame.g[i] += (refl.g[i] * 0.7f - frame.g[i]) * fade
                frame.b[i] += (refl.b[i] * 0.7f - frame.b[i]) * fade
            }
        }
        if (th[0] > 9f) return
    }

    private fun posts() {
        for (post in 0 until 2) {
            val x0 = if (post == 0) 29 else 158
            for (y in (10f / U_ROW_U).toInt() until (BASE_TOP / U_ROW_U).toInt() + 1) {
                for (k in 0 until 5) {
                    val nx = (k - 2f) / 2.4f
                    val lit = 0.25f + 0.75f * max(0f, -nx * 0.7f + 0.6f * kotlin.math.sqrt(max(0f, 1f - nx * nx)))
                    val spec = exp(-((nx + 0.35f) / 0.25f) * ((nx + 0.35f) / 0.25f)) * 0.5f
                    frame.set(
                        y * UCOLS + x0 + k,
                        brass.r * lit + spec,
                        brass.g * lit + spec,
                        brass.b * lit + spec * 0.6f,
                        2f,
                    )
                }
            }
        }
    }

    private fun rail() {
        val y0 = (RAIL_Y - 3.4f) / U_ROW_U
        for (y in y0.toInt()..(RAIL_Y / U_ROW_U).toInt()) {
            for (x in 28 until 164) {
                val py = (y + 0.5f) * U_ROW_U
                val lit = 0.45f + 0.55f * usmooth(RAIL_Y + 1f, RAIL_Y - 3.6f, py)
                val sheen = exp(-((x - 60f) / 14f) * ((x - 60f) / 14f)) * 0.3f
                frame.set(y * UCOLS + x, brass.r * lit + sheen, brass.g * lit + sheen, brass.b * lit + sheen * 0.6f, 2f)
            }
        }
        for (i in 0 until BALLS) {
            val pivot = CENTER_X + (i - 2) * RADIUS * 2f
            frame.put((pivot - 4.5f).toInt(), (RAIL_Y / U_ROW_U).toInt() + 1, steelHi, 1.9f, '●')
            frame.put((pivot + 4.5f).toInt(), (RAIL_Y / U_ROW_U).toInt() + 1, steelHi, 1.9f, '●')
        }
    }

    private fun strings(
        i: Int,
        cx: Float,
        cy: Float,
        th: Float,
    ) {
        val pivot = CENTER_X + (i - 2) * RADIUS * 2f
        val ax = cx - RADIUS * sin(th)
        val ay = cy - RADIUS * cos(th)
        val c = ucol("#d0c8b8")
        frame.capsule(pivot - 4.5f, RAIL_Y + 1f, ax, ay, 0.15f, c, 1.3f)
        frame.capsule(pivot + 4.5f, RAIL_Y + 1f, ax, ay, 0.15f, c, 1.3f)
    }

    private fun ball(
        cx: Float,
        cy: Float,
    ) {
        frame.sphere(cx, cy, RADIUS, steelHi, -0.55f + tilt, -0.7f, 0.55f, 0.5f, 0.9f) { nx, ny, _ ->
            var c = steelLo.mix(steelHi, usmooth(0.85f, -0.7f, ny))
            // The window shows as a bright pane on the upper left of each ball.
            if (nx > -0.75f && nx < -0.15f && ny > -0.8f && ny < -0.25f) c = c.mix(UCol(1f, 1f, 0.95f), 0.7f)
            c
        }
    }

    private fun shadows(cx: FloatArray) {
        val y0 = (BASE_TOP / U_ROW_U).toInt()
        for (i in 0 until BALLS) {
            for (y in y0..y0 + 3) {
                for (x in (cx[i] - 12f).toInt()..(cx[i] + 14f).toInt()) {
                    if (x < 0 || x >= UCOLS) continue
                    val dx = (x + 0.5f - cx[i] - 3f) / 8f
                    val dy = ((y + 0.5f) * U_ROW_U - BASE_TOP - 1.5f) / 2.6f
                    val s = exp(-(dx * dx + dy * dy)) * 0.55f
                    val j = y * UCOLS + x
                    frame.r[j] *= 1f - s
                    frame.g[j] *= 1f - s
                    frame.b[j] *= 1f - s
                }
            }
        }
    }

    private fun dust(u: Float) {
        val warm = ucol("#ffe8b8")
        for (m in motes) {
            val x = m[0] + m[2] * sin(UTAU * m[4] * u + m[3])
            val y = m[1] + m[2] * 0.7f * cos(UTAU * u + m[3] * 2f)
            val shaft = max(0f, 1f - kotlin.math.abs((x - 26f) - (y - 30f) * 0.75f - 22f) / 34f)
            val k = shaft * (0.5f + 0.5f * sin(UTAU * 2f * u + m[3]))
            if (k > 0.25f) frame.put(x.toInt(), (y / U_ROW_U).toInt(), warm, 1f, if (k > 0.6f) '•' else '·')
        }
    }

    /** A flash at each contact when a swinging ball arrives. */
    private fun sparks(u: Float) {
        val ph = u * CYCLES
        val p = ph - kotlin.math.floor(ph)
        for (hit in listOf(0.25f, 0.75f)) {
            for (gap in 0 until BALLS - 1) {
                // The knock travels along the row in a few milliseconds.
                val order = if (hit < 0.5f) gap else BALLS - 2 - gap
                var dt = (p - hit) * LOOP / CYCLES - order * 0.025f
                if (dt > 1.5f) dt -= LOOP / CYCLES
                val f = exp(-(dt / 0.07f) * (dt / 0.07f))
                if (f < 0.08f) continue
                val x = CENTER_X + (gap - 1.5f) * RADIUS * 2f
                val y = RAIL_Y + STRING
                frame.glow(x, y, 7f, ucol("#ffe9a0"), 0.9f * f)
                val ix = x.toInt()
                val iy = (y / U_ROW_U).toInt()
                if (f > 0.5f) {
                    frame.put(ix, iy, UCol(1f, 1f, 1f), 2f, '*')
                    frame.put(ix - 2, iy, ucol("#ffe08a"), 1.9f, '-')
                    frame.put(ix + 2, iy, ucol("#ffe08a"), 1.9f, '-')
                    frame.put(ix, iy - 2, ucol("#ffe08a"), 1.9f, '|')
                } else if (f > 0.2f) {
                    frame.put(ix, iy, ucol("#ffe08a"), 1.9f, '+')
                }
            }
        }
        if (min(p, 1f) < 0f) return
    }
}

/**
 * A desk toy of five polished steel balls on double strings under a brass rail, lit by a window. One ball falls and
 * the knock runs through the row so the ball at the far end swings out, comes back, and the far end ball answers: the
 * end balls swing in turn as quarter periods of a pendulum while the middle three stay still. Balls mirror in the
 * polished base, throw soft shadows, and flash where they strike. The seed leans the window light a little.
 */
public fun newtonsCradlePiece(seed: Int = 0): AsciiPiece {
    val scene = Cradle(seed)
    return asciiPiece(
        name = "newton's cradle",
        ground = Rgb.fromHex("#050302"),
        category = "physics",
        cols = UCOLS,
        rows = UROWS,
        fps = 24,
        still = 1.4f,
        loop = LOOP,
        note = "five steel balls on strings, the end balls swinging in turn with a spark at each knock",
    ) { time, grid -> scene.draw(uLoopTime(time, LOOP), grid) }
}

/**
 * A Newton's cradle of five steel balls, the end balls swinging in turn.
 *
 * @param seed leans the window light a little.
 */
@Composable
public fun AsciiNewtonsCradle(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "Five steel balls on strings, the end balls swinging in turn",
) {
    val piece = remember(seed) { newtonsCradlePiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
