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

private const val LOOP = 18f
private const val GROW_FROM = 0.6f
private const val GROW_TO = 12.4f
private const val DECAY_FROM = 14.6f
private const val DECAY_TO = 17.6f
private const val MOON_X = 150f
private const val MOON_Y = 17f

private fun hash01(i: Int): Float {
    var h = i * 374761393 + 668265263
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0xffff) / 65535f
}

/**
 * One fern drawn by a turtle that reads the string of the L-system X -> F+[[X]-X]-F[-FX]+X, F -> FF. Every step of
 * the turtle is a segment that remembers how far along its branch it sits, and that distance is when it is born, so
 * the plant grows outward from the root the way the rewriting order unfolds.
 */
private class Fern(
    angleDeg: Float,
    private val height: Float,
    private val cx: Float,
    private val baseY: Float,
    private val mirror: Boolean,
    private val dim: Float,
    private val phase: Float,
) {
    private val n: Int
    private val x0: FloatArray
    private val y0: FloatArray
    private val x1: FloatArray
    private val y1: FloatArray
    private val b0: FloatArray
    private val b1: FloatArray
    private val tone: FloatArray
    private val width: FloatArray

    init {
        var s = "X"
        repeat(5) {
            val sb = StringBuilder()
            for (ch in s) {
                when (ch) {
                    'X' -> sb.append("F+[[X]-X]-F[-FX]+X")
                    'F' -> sb.append("FF")
                    else -> sb.append(ch)
                }
            }
            s = sb.toString()
        }
        n = s.count { it == 'F' }
        x0 = FloatArray(n)
        y0 = FloatArray(n)
        x1 = FloatArray(n)
        y1 = FloatArray(n)
        b0 = FloatArray(n)
        b1 = FloatArray(n)
        tone = FloatArray(n)
        width = FloatArray(n)
        val depths = IntArray(n)
        val ang = angleDeg * PI.toFloat() / 180f
        val stack = ArrayList<FloatArray>()
        var x = 0f
        var y = 0f
        var a = PI.toFloat() / 2f
        var len = 0f
        var depth = 0
        var k = 0
        var maxLen = 0f
        for (ch in s) {
            when (ch) {
                'F' -> {
                    x0[k] = x
                    y0[k] = y
                    x += cos(a)
                    y += sin(a)
                    b0[k] = len
                    len += 1f
                    b1[k] = len
                    x1[k] = x
                    y1[k] = y
                    depths[k] = depth
                    maxLen = max(maxLen, len)
                    k++
                }

                '+' -> {
                    a += ang
                }

                '-' -> {
                    a -= ang
                }

                '[' -> {
                    stack.add(floatArrayOf(x, y, a, len, depth.toFloat()))
                    depth++
                }

                ']' -> {
                    val st = stack.removeAt(stack.size - 1)
                    x = st[0]
                    y = st[1]
                    a = st[2]
                    len = st[3]
                    depth = st[4].toInt()
                }
            }
        }
        var top = 0f
        for (i in 0 until n) top = max(top, max(y0[i], y1[i]))
        val scale = height / top
        for (i in 0 until n) {
            x0[i] *= scale
            y0[i] *= scale
            x1[i] *= scale
            y1[i] *= scale
            b0[i] /= maxLen
            b1[i] /= maxLen
            tone[i] = 0.8f + 0.4f * hash01(i)
            val fresh = 1f - b0[i]
            width[i] = 0.3f + 1.4f * fresh * fresh * fresh + 0.05f * max(0, 4 - depths[i])
        }
    }

    private fun sway(
        h: Float,
        u: Float,
    ): Float = 2.6f * h * h * sin(UTAU * (2f * u) + h * 2.4f + phase)

    fun draw(
        f: UFrame,
        t: Float,
        g: Float,
        wither: Float,
        grown: UCol,
        fresh: UCol,
        old: UCol,
        dead: UCol,
    ) {
        val u = t / LOOP
        val sx = if (mirror) -1f else 1f
        for (i in 0 until n) {
            val birth = b0[i] * 0.93f
            if (g < birth) continue
            val frac = min(1f, (g - birth) / max(1e-4f, (b1[i] - b0[i]) * 0.93f))
            val ax = cx + sx * x0[i] + sway(y0[i] / height, u)
            val ay = baseY - y0[i]
            val bx = ax + (cx + sx * x1[i] + sway(y1[i] / height, u) - ax) * frac
            val by = ay + (baseY - y1[i] - ay) * frac
            val young = 1f - b0[i]
            var c = old.mix(grown, usmooth(0f, 0.7f, b0[i])).mix(fresh, usmooth(0.62f, 1f, b0[i]))
            var k = dim * tone[i] * (0.55f + 0.5f * b0[i])
            if (g - birth < 0.05f && g < 0.995f) {
                c = c.mix(UCol(1f, 1f, 0.8f), 0.8f)
                k = max(k, dim * 1.3f)
            }
            if (wither > 0f) c = c.mix(dead, wither * (0.35f + 0.65f * (1f - young)))
            f.capsule(
                ax,
                ay,
                bx,
                by,
                width[i] * 0.5f,
                UCol(c.r * k, c.g * k, c.b * k),
                if (width[i] >
                    0.9f
                ) {
                    2f
                } else {
                    1.85f
                },
            )
        }
    }
}

private class FernScene(
    seed: Int,
) {
    private val back = UFrame()
    private val frame = UFrame()
    private val palette: UPalette
    private val ferns: List<Fern>
    private val grown = ucol("#2f9a3c")
    private val fresh = ucol("#c9ff7a")
    private val old = ucol("#12562a")
    private val dead = ucol("#8a5a28")
    private val flies: List<FloatArray>
    private val blades: List<FloatArray>

    init {
        val rng = uRng(seed, 3)
        val a = 23f + rng.float() * 4f
        ferns =
            listOf(
                Fern(a - 1f, 62f, 38f, 98f, false, 0.42f, 1.3f),
                Fern(a + 1f, 58f, 158f, 98f, true, 0.4f, 3.0f),
                Fern(a, 94f, 98f, 100f, rng.float() < 0.5f, 1f, 0.2f),
            )
        flies =
            List(16) {
                floatArrayOf(
                    14f + rng.float() * 164f,
                    28f + rng.float() * 56f,
                    4f + rng.float() * 14f,
                    3f + rng.float() * 8f,
                    rng.float() * UTAU,
                    (1 + rng.uIntIn(0, 3)).toFloat(),
                    (1 + rng.uIntIn(0, 2)).toFloat(),
                )
            }
        blades = List(70) { floatArrayOf(rng.float() * 192f, 4f + rng.float() * 11f, rng.float() * UTAU, rng.float()) }
        buildBack(seed)
        palette = UPalette(buildPalette())
    }

    private fun buildBack(seed: Int) {
        val lat = ULattice(seed, 21)
        for (y in 0 until UROWS) {
            for (x in 0 until UCOLS) {
                val i = y * UCOLS + x
                val px = x + 0.5f
                val py = (y + 0.5f) * U_ROW_U
                val mx = px - MOON_X
                val my = py - MOON_Y
                val moon = exp(-(mx * mx + my * my) / 700f)
                val mist = lat.fbm(px * 0.03f, py * 0.05f, 3)
                val sky = 0.05f + 0.05f * (1f - py / 105f) + 0.5f * moon + 0.06f * mist * (py / 105f)
                // Shafts of moonlight fall from the moon toward the lower left.
                val ray = max(0f, sin((mx * 0.6f + my * 0.35f) * 0.16f)) * exp(-(mx * mx + my * my) / 9000f) * 0.06f
                val v = sky + ray
                back.tone(i, v * 0.62f, v * 0.95f, v * 1.0f, 0.34f)
            }
        }
        for (y in 0 until UROWS) {
            for (x in 0 until UCOLS) {
                val dx = x + 0.5f - MOON_X
                val dy = (y + 0.5f) * U_ROW_U - MOON_Y
                if (dx * dx + dy * dy < 64f) {
                    val k = 0.85f + 0.15f * lat.at(x * 0.3f, y * 0.5f)
                    back.set(y * UCOLS + x, 0.95f * k, 0.98f * k, 0.9f * k, 2f)
                }
            }
        }
        val rng = uRng(seed, 8)
        repeat(60) {
            val sx = rng.int(UCOLS)
            val sy = rng.int(26)
            val mx = sx + 0.5f - MOON_X
            val my = (sy + 0.5f) * U_ROW_U - MOON_Y
            if (mx * mx + my * my > 900f) back.put(sx, sy, ucol("#9fb8c8"), 1f, if (rng.float() < 0.3f) '+' else '·')
        }
        // A hump of mossy ground with a few pebbles.
        for (x in 0 until UCOLS) {
            val hump = (96f + 2.2f * sin(x * 0.09f) + 1.4f * sin(x * 0.31f + 1f)) / U_ROW_U
            for (y in hump.toInt() until UROWS) {
                val moss = 0.18f + 0.3f * lat.at(x * 0.4f, y * 0.7f)
                val shade = if (y == hump.toInt()) 1.5f else 1f - (y - hump) * 0.07f
                val k = moss * shade * 2f
                back.set(y * UCOLS + x, 0.07f * k, 0.2f * k, 0.07f * k, 2f)
            }
        }
        repeat(14) {
            val px = rng.int(UCOLS)
            back.put(px, UROWS - 1 - rng.int(3), ucol("#2a3a33"), 1.9f, if (rng.float() < 0.5f) '●' else '•')
        }
    }

    private fun buildPalette(): List<UCol> =
        uramp(10, ucol("#020609"), ucol("#08202c"), ucol("#1b4a5c"), ucol("#4d8a98")) +
            uramp(
                16,
                ucol("#020a05"),
                ucol("#06240f"),
                ucol("#14602a"),
                ucol("#3fa538"),
                ucol("#9ee05c"),
                ucol("#e8ffb0"),
            ) +
            uramp(6, ucol("#0c0703"), ucol("#3c2410"), ucol("#8a5a28"), ucol("#d6a860")) +
            uramp(6, ucol("#0a0f08"), ucol("#20321a"), ucol("#3c5a2a")) +
            uramp(8, ucol("#10140a"), ucol("#5a6a24"), ucol("#d6e870"), ucol("#fffbd0")) +
            listOf(ucol("#f4fff0"), ucol("#fff7c0"), ucol("#dfff8a"), ucol("#9fb8c8"), ucol("#2a3a33"))

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        frame.copyFrom(back)
        val growth = usmooth(GROW_FROM, GROW_TO, t)
        val retract = 1f - usmooth(DECAY_FROM, DECAY_TO, t)
        val wither = usmooth(DECAY_FROM - 0.5f, DECAY_TO - 0.8f, t)
        val g = growth * retract
        for ((k, fern) in ferns.withIndex()) {
            val lag = if (k < 2) 0.12f else 0f
            fern.draw(frame, t, (g * (1f + lag) - lag).coerceIn(0f, 1f), wither, grown, fresh, old, dead)
        }
        rootGlow(t, g)
        spores(t)
        grass(t)
        fireflies(t)
        frame.output(grid, palette)
    }

    /** A pulse of light at the root while the plant is small. */
    private fun rootGlow(
        t: Float,
        g: Float,
    ) {
        val pulse = exp(-g * 14f) * (0.55f + 0.45f * sin(t * 6f))
        if (t < 14f) frame.glow(98f, 98f, 12f, ucol("#b6ff7a"), 0.7f * pulse * usmooth(0f, 0.4f, t))
    }

    /** The spore dust that rises from the withering plant. */
    private fun spores(t: Float) {
        val dust = usmooth(DECAY_FROM, DECAY_FROM + 1f, t) * (1f - usmooth(DECAY_TO, LOOP, t))
        if (dust < 0.01f) return
        for (k in 0 until 40) {
            val s = hash01(k * 7 + 3)
            val rise = (t - DECAY_FROM) * (4f + 6f * s) + s * 30f
            val x = 98f + (hash01(k * 11) - 0.5f) * 70f * (0.4f + rise * 0.02f) + sin(rise * 0.3f + k) * 3f
            val y = 98f - rise
            if (y < 4f) continue
            frame.put(x.toInt(), (y / U_ROW_U).toInt(), ucol("#d6c07a"), 1f, if (k % 3 == 0) '·' else '.')
        }
    }

    private fun grass(t: Float) {
        val u = t / LOOP
        for (bl in blades) {
            val x = bl[0]
            val base = 97f
            val sway = sin(UTAU * (2f * u) + bl[2]) * 0.18f * bl[1]
            val c = ucol("#0f4a22").mix(ucol("#4aa83a"), bl[3] * 0.7f)
            frame.capsule(x, base, x + sway + (bl[3] - 0.5f) * 3f, base - bl[1], 0.22f, c.scale(0.55f), 1.85f)
        }
    }

    private fun fireflies(t: Float) {
        val u = t / LOOP
        for (fl in flies) {
            val x = fl[0] + fl[2] * sin(UTAU * fl[5] * u + fl[4])
            val y = fl[1] + fl[3] * sin(UTAU * fl[6] * u + fl[4] * 2f)
            val blink = 0.5f + 0.5f * sin(UTAU * 3f * u + fl[4] * 3f)
            val k = blink * blink
            frame.glow(x, y, 5f, ucol("#e9ff8a"), 0.6f * k)
            if (k > 0.3f) frame.put(x.toInt(), (y / U_ROW_U).toInt(), ucol("#fff7c0"), 1.9f, if (k > 0.7f) '*' else '+')
        }
    }
}

/**
 * A fern that is rewritten into existence by an L-system. The turtle's steps are born in the order of their distance
 * from the root, so the stem climbs first and the fronds unroll behind it, a bright front marks what just sprouted,
 * and a breeze sways the whole plant. Two smaller ferns grow behind it in the dark, fireflies drift through the
 * moonlight, and at the end of the loop the fern withers back into the soil and the spores rise. The seed tilts the
 * branching angle and decides which way the main fern leans.
 */
public fun lSystemFernPiece(seed: Int = 0): AsciiPiece {
    val scene = FernScene(seed)
    return asciiPiece(
        name = "l-system fern",
        ground = Rgb.fromHex("#020609"),
        category = "generative",
        cols = UCOLS,
        rows = UROWS,
        fps = 24,
        still = 9f,
        loop = LOOP,
        note = "a fern grown by an L-system under the moon, growing from the root, swaying, then withering",
    ) { time, grid -> scene.draw(uLoopTime(time, LOOP), grid) }
}

/**
 * A fern grown from an L-system, swaying in moonlight with fireflies.
 *
 * @param seed tilts the branching angle and flips the main fern.
 */
@Composable
public fun AsciiLSystemFern(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A fern growing branch by branch from its root, then swaying under the moon",
) {
    val piece = remember(seed) { lSystemFernPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
