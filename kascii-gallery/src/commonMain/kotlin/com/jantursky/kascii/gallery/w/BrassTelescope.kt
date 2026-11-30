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
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 16f
private const val PX0 = 84f
private const val PY0 = 58f
private const val BASE_ANGLE = -0.52f
private const val MOON_X = 158f
private const val MOON_Y = 22f
private const val MOON_R = 13f
private const val STARS = 110
private const val PARAPET_Y = 88f
private const val FLOOR_Y = 96f

/** A tube section: where it starts and ends along the axis, its radius and what it is made of. */
private class Seg(
    val s0: Float,
    val s1: Float,
    val r: Float,
    val kind: Int,
)

private const val BRASS = 0
private const val LEATHER = 1
private const val RUBBER = 2
private const val CAP = 3

private class Star(
    val x: Int,
    val y: Int,
    val bright: Float,
    val phase: Float,
    val rate: Float,
)

private class Window(
    val i: Int,
    val phase: Float,
    val rate: Float,
)

private class Scope(
    seed: Int,
) {
    private val back = WFrame()
    private val frame = WFrame()
    private val palette: WPalette
    private val sky = BooleanArray(WCELLS)
    private val lat = WLattice(seed, 41)
    private val stars = ArrayList<Star>()
    private val windows = ArrayList<Window>()
    private val segs =
        listOf(
            Seg(-58f, -50f, 2.1f, RUBBER),
            Seg(-50f, -34f, 3.3f, BRASS),
            Seg(-34f, -12f, 4.7f, BRASS),
            Seg(-12f, 22f, 6.3f, LEATHER),
            Seg(22f, 50f, 7.7f, BRASS),
            Seg(50f, 64f, 8.7f, CAP),
        )
    private val joints = floatArrayOf(-50f, -34f, -12f, 22f, 50f, 61.5f)
    private val jointR = floatArrayOf(3.3f, 4.7f, 6.3f, 7.7f, 8.7f, 8.7f)

    init {
        val rng = wRng(seed, 9)
        for (k in 0 until STARS) {
            val x = rng.wIntIn(1, WCOLS - 1)
            val y = rng.wIntIn(0, 36)
            stars.add(Star(x, y, 0.35f + rng.float() * 0.65f, rng.float(), (1 + rng.wIntIn(0, 3)).toFloat()))
        }
        buildBack(seed)
        palette = WPalette(buildPalette())
    }

    private fun buildPalette(): List<WCol> =
        wramp(16, wcol("#010208"), wcol("#0a1030"), wcol("#2a3a78"), wcol("#8aa0d8"), wcol("#eef4ff")) +
            wramp(
                18,
                wcol("#0e0803"),
                wcol("#3b2608"),
                wcol("#7a5214"),
                wcol("#c08a28"),
                wcol("#f2c25a"),
                wcol("#fff2c4"),
            ) +
            wramp(6, wcol("#120a05"), wcol("#3a2010"), wcol("#7a4a28")) +
            wramp(10, wcol("#07080e"), wcol("#1c2030"), wcol("#3a4056"), wcol("#6a7290")) +
            wramp(5, wcol("#3a2408"), wcol("#b07a20"), wcol("#ffd070")) +
            listOf(wcol("#ffffff"), wcol("#b8d0ff"))

    private fun buildBack(seed: Int) {
        val rng = wRng(seed, 17)
        // Two rows of rooftops: a pale far one and a darker near one.
        val far = FloatArray(WCOLS)
        val near = FloatArray(WCOLS)
        fillRoofs(far, rng, 70f, 84f, 9, 20)
        fillRoofs(near, rng, 78f, 88f, 12, 26)
        for (y in 0 until WROWS) {
            for (x in 0 until WCOLS) {
                val i = y * WCOLS + x
                val px = wPx(x)
                val py = wPy(y)
                when {
                    py >= FLOOR_Y -> floor(i, x, y, px, py)
                    py >= PARAPET_Y -> parapet(i, x, y, px, py)
                    py >= near[x] -> roof(i, x, y, px, py, near[x], 0.5f, rng)
                    py >= far[x] -> roof(i, x, y, px, py, far[x], 1f, rng)
                    else -> sky[i] = true
                }
            }
        }
        // Stone posts that stand above the parapet.
        for (post in 0 until 5) {
            val cx = 20f + post * 38f
            for (y in (PARAPET_Y - 7f).toInt() / 2..(PARAPET_Y / W_ROW_U).toInt()) {
                for (x in (cx - 3f).toInt()..(cx + 3f).toInt()) {
                    if (y !in 0 until WROWS) continue
                    val n = (wPx(x) - cx) / 3f
                    val k = 0.35f + 0.25f * (0.5f - n) * (if (y < (PARAPET_Y - 6f) / W_ROW_U) 0.3f else 1f)
                    val i = y * WCOLS + x
                    back.set(i, k * 0.6f, k * 0.7f, k * 1f, 2f)
                    sky[i] = false
                }
            }
        }
    }

    private fun fillRoofs(
        top: FloatArray,
        rng: com.jantursky.kascii.core.Rng,
        lo: Float,
        hi: Float,
        minW: Int,
        maxW: Int,
    ) {
        var x = 0
        while (x < WCOLS) {
            val w = rng.wIntIn(minW, maxW)
            val h = lo + rng.float() * (hi - lo)
            for (k in x until min(WCOLS, x + w)) top[k] = h
            x += w
        }
    }

    private fun roof(
        i: Int,
        x: Int,
        y: Int,
        px: Float,
        py: Float,
        top: Float,
        far: Float,
        rng: com.jantursky.kascii.core.Rng,
    ) {
        val depth = (py - top) / 20f
        val edge = if (py - top < 1.6f) 0.5f else 0f
        val k = (0.06f + 0.05f * far - 0.03f * depth) + edge * 0.18f * far
        back.set(i, k * 0.9f, k, k * 1.6f, 2f)
        sky[i] = false
        // Lit windows, kept to a coarse grid so they read as windows.
        if (x % 5 == 2 && y % 2 == 0 && py - top > 4f && rng.float() < 0.3f && windows.size < 80) {
            windows.add(Window(i, rng.float(), (1 + rng.wIntIn(0, 3)).toFloat()))
        }
    }

    private fun parapet(
        i: Int,
        x: Int,
        y: Int,
        px: Float,
        py: Float,
    ) {
        val cap = py < PARAPET_Y + 2.4f
        val grain = 0.85f + 0.3f * lat.fbm(x * 0.2f, y * 0.8f, 2)
        val seam = (py > PARAPET_Y + 2.4f && (x % 24 == 0 || (py in 92f..93.5f)))
        var k = if (cap) 0.55f else 0.3f - 0.06f * (py - PARAPET_Y) / 8f
        if (seam) k *= 0.55f
        k *= grain
        back.set(i, k * 0.62f, k * 0.72f, k * 1f, 2f)
    }

    private fun floor(
        i: Int,
        x: Int,
        y: Int,
        px: Float,
        py: Float,
    ) {
        // Flagstones in perspective, pale where the moon falls on them.
        val grain = 0.85f + 0.3f * lat.fbm(x * 0.15f, y * 0.6f, 2)
        val moon = exp(-((px - 120f) * (px - 120f)) / 5000f)
        var k = (0.12f + 0.2f * moon) * grain * (1f - 0.35f * (py - FLOOR_Y) / 10f)
        val seamX = abs(sin(3.1415927f * (px - 96f) / ((py - 40f) * 0.55f))) < 0.07f
        val seamY = py in 99f..100.2f || py in 103f..104.2f
        if (seamX || seamY) k *= 0.45f
        back.set(i, k * 0.6f, k * 0.72f, k * 1f, 2f)
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(back)
        skyLayer(u)
        for (s in stars) star(s, u)
        shootingStar(t)
        bird(u)
        for (w in windows) {
            val on = sin(WTAU * (w.rate * u + w.phase))
            if (on > -0.5f) {
                val k = 0.55f + 0.4f * on
                frame.set(w.i, 1f * k, 0.78f * k, 0.38f * k, 1.8f)
            }
        }
        val ang = BASE_ANGLE + 0.02f * sin(WTAU * u)
        tripod(ang)
        tube(ang, u)
        flare(ang, u)
        frame.output(grid, palette)
    }

    private fun skyLayer(u: Float) {
        val pulse = 0.92f + 0.08f * sin(WTAU * u)
        val cu = 2.2f * cos(WTAU * u)
        val cv = 2.2f * sin(WTAU * u)
        for (y in 0 until WROWS) {
            for (x in 0 until WCOLS) {
                val i = y * WCOLS + x
                if (!sky[i]) continue
                val px = wPx(x)
                val py = wPy(y)
                val gy = py / 90f
                val hx = px - MOON_X
                val hy = py - MOON_Y
                val hd2 = hx * hx + hy * hy
                if (hd2 < MOON_R * MOON_R) {
                    moon(i, hx, hy, pulse)
                    continue
                }
                val halo = exp(-hd2 / 520f) * pulse
                val f = lat.fbm(px * 0.035f + cu, py * 0.12f + cv, 3)
                val window = wsmooth(8f, 28f, py) * (1f - wsmooth(58f, 80f, py))
                val cloud = wsmooth(0.5f, 0.74f, f) * window
                val glow = 0.12f + gy * 0.9f
                val moonLit = 0.25f + 1.3f * halo
                var r = 0.01f + 0.06f * glow + 0.35f * halo + cloud * 0.28f * moonLit
                var g = 0.015f + 0.05f * glow + 0.4f * halo + cloud * 0.32f * moonLit
                var b = 0.05f + 0.16f * glow + 0.7f * halo + cloud * 0.5f * moonLit
                r = max(0f, r)
                g = max(0f, g)
                b = max(0f, b)
                frame.tone(i, r, g, b, 0.2f)
            }
        }
    }

    private fun moon(
        i: Int,
        hx: Float,
        hy: Float,
        pulse: Float,
    ) {
        val nx = hx / MOON_R
        val ny = hy / MOON_R
        val nz = sqrt(max(0f, 1f - nx * nx - ny * ny))
        val lit = max(0f, nx * -0.78f + ny * -0.1f + nz * 0.62f)
        val terminator = wsmooth(0.02f, 0.3f, lit)
        val maria = lat.fbm(hx * 0.16f + 7f, hy * 0.2f + 3f, 3)
        val crater = lat.fbm(hx * 0.5f + 1f, hy * 0.62f + 5f, 2)
        var k = 0.95f - 0.5f * wsmooth(0.5f, 0.38f, maria) - 0.18f * wsmooth(0.62f, 0.72f, crater)
        k *= terminator * pulse
        val e = 0.025f + 0.02f * nz
        frame.set(i, (0.88f * k + e) * 1f, (0.92f * k + e) * 1f, (1f * k + e * 1.6f) * 1f, 2f)
    }

    private fun star(
        s: Star,
        u: Float,
    ) {
        val i = s.y * WCOLS + s.x
        if (!sky[i] || frame.cov[i] > 1.4f) return
        val hx = wPx(s.x) - MOON_X
        val hy = wPy(s.y) - MOON_Y
        if (hx * hx + hy * hy < 400f) return
        val tw = 0.6f + 0.4f * sin(WTAU * (s.rate * u + s.phase))
        val k = s.bright * tw
        if (k < 0.2f) return
        val g =
            if (k > 0.85f) {
                '+'
            } else if (k > 0.6f) {
                '*'
            } else if (k > 0.4f) {
                '•'
            } else {
                '·'
            }
        frame.put(s.x, s.y, WCol(0.8f * k + 0.1f, 0.88f * k + 0.1f, 1f * k), 1f, g)
    }

    private fun shootingStar(t: Float) {
        val p = (t - 5.5f) / 1.7f
        if (p < 0f || p > 1f) return
        for (k in 0..14) {
            val q = p - k * 0.012f
            if (q < 0f) continue
            val x = (14f + 82f * q).toInt()
            val y = ((3f + 24f * q) / W_ROW_U).toInt()
            val fade = (1f - k / 15f) * (1f - wsmooth(0.8f, 1f, p))
            val c = WCol(0.9f * fade, 0.95f * fade, 1f * fade)
            frame.put(
                x,
                y,
                c,
                1f,
                if (k == 0) {
                    '*'
                } else if (k < 5) {
                    '-'
                } else {
                    '·'
                },
            )
        }
    }

    private fun bird(u: Float) {
        // One bird crosses the whole sky once per loop and passes in front of the moon.
        val x = -12f + 216f * u
        val y = 20f + 3f * sin(WTAU * 2f * u)
        val up = sin(WTAU * 40f * u) > 0f
        val c = WCol(0.2f, 0.22f, 0.32f)
        val cx = x.toInt()
        val r = (y / W_ROW_U).toInt()
        frame.put(cx, r, c, 1f, 'v')
        frame.put(cx - 1, r - (if (up) 1 else 0), c, 1f, if (up) '\\' else '_')
        frame.put(cx + 1, r - (if (up) 1 else 0), c, 1f, if (up) '/' else '_')
    }

    private fun tripod(ang: Float) {
        val hx = PX0 + 9f * sin(-ang) * 0f
        val ax = hx
        val ay = PY0 + 14f
        val legs =
            listOf(
                floatArrayOf(92f, 104f, 0.55f),
                floatArrayOf(52f, 103f, 0.9f),
                floatArrayOf(113f, 103f, 1f),
            )
        for (leg in legs) {
            for (y in (ay / W_ROW_U).toInt()..(105f / W_ROW_U).toInt()) {
                for (x in 40..125) {
                    val px = wPx(x)
                    val py = wPy(y)
                    val d = wSeg(px, py, ax, ay, leg[0], leg[1])
                    val w = 1.55f + 0.4f * wsmooth(ay, 104f, py)
                    if (d < w) {
                        val side = (px - (ax + (leg[0] - ax) * (py - ay) / (leg[1] - ay))) / w
                        val k = leg[2] * (0.5f - 0.3f * side) * (0.7f + 0.3f * lat.at(x * 0.3f, y * 0.2f))
                        frame.set(y * WCOLS + x, 0.62f * k, 0.36f * k, 0.18f * k, 2f)
                    }
                }
            }
        }
    }

    private fun tube(
        ang: Float,
        u: Float,
    ) {
        val ca = cos(ang)
        val sa = sin(ang)
        val shine = -80f + 170f * u
        for (y in 0 until WROWS) {
            for (x in 0 until WCOLS) {
                val px = wPx(x)
                val py = wPy(y)
                val dx = px - PX0
                val dy = py - PY0
                val s = dx * ca + dy * sa
                if (s < -58f || s > 64f) continue
                val n = -dx * sa + dy * ca
                if (abs(n) > 10f) continue
                var r = -1f
                var kind = BRASS
                var ring = false
                for (j in joints.indices) {
                    if (abs(s - joints[j]) < 1.3f) {
                        r = jointR[j] + 0.9f
                        ring = true
                    }
                }
                if (!ring) {
                    for (sg in segs) {
                        if (s >= sg.s0 && s < sg.s1) {
                            r = sg.r
                            kind = sg.kind
                        }
                    }
                }
                if (r < 0f || abs(n) > r) continue
                val q = n / r
                val nz = sqrt(max(0f, 1f - q * q))
                val dif = max(0f, -0.55f * q + 0.83f * nz)
                val spec = exp(-((q + 0.42f) / 0.13f) * ((q + 0.42f) / 0.13f))
                val warm = 0.22f * max(0f, q)
                val sheen = exp(-((s - shine) / 5f) * ((s - shine) / 5f))
                when {
                    ring -> {
                        val k = 0.45f + 0.65f * dif + 0.3f * spec
                        frame.set(
                            y * WCOLS + x,
                            0.95f * k + 0.2f * spec,
                            0.78f * k + 0.2f * spec,
                            0.4f * k + 0.35f * spec,
                            2f,
                        )
                    }

                    kind == LEATHER -> {
                        val tex = 0.8f + 0.4f * lat.at(x * 0.7f, y * 0.9f)
                        var k = (0.2f + 0.55f * dif + warm) * tex
                        // Stitching down both seams.
                        val stitch = abs(abs(q) - 0.72f) < 0.12f && ((s * 0.45f).toInt() and 1) == 0
                        if (stitch) k = 0.95f
                        frame.set(y * WCOLS + x, 0.5f * k, 0.28f * k, 0.14f * k, 2f)
                        if (stitch) frame.set(y * WCOLS + x, 0.9f, 0.78f, 0.55f, 2f)
                    }

                    kind == RUBBER -> {
                        val k = 0.1f + 0.3f * dif
                        frame.set(y * WCOLS + x, k, k, k * 1.2f, 2f)
                    }

                    else -> {
                        val dark = if (kind == CAP) 0.62f else 1f
                        val band = if (kind == BRASS && abs(s - 36f) < 1.1f) 0.55f else 1f
                        val k = (0.18f + 0.55f * dif + warm) * dark * band
                        val cool = spec * 0.55f * dark
                        frame.set(
                            y * WCOLS + x,
                            0.92f * k + cool * 0.55f + sheen * 0.3f,
                            0.66f * k + cool * 0.75f + sheen * 0.26f,
                            0.28f * k + cool * 1f + sheen * 0.15f,
                            2f,
                        )
                    }
                }
            }
        }
        yoke(ang)
    }

    private fun yoke(ang: Float) {
        // A brass post and ball joint under the tube, where it pivots on the tripod.
        val ay = PY0 + 14f
        for (y in ((PY0 + 4f) / W_ROW_U).toInt()..((ay + 4f) / W_ROW_U).toInt()) {
            for (x in (PX0 - 7f).toInt()..(PX0 + 7f).toInt()) {
                val px = wPx(x)
                val py = wPy(y)
                val dx = px - PX0
                val post = abs(dx) < 1.8f && py < PY0 + 9f
                val bd = sqrt(dx * dx + (py - (PY0 + 11f)) * (py - (PY0 + 11f)))
                if (post || bd < 4.6f) {
                    val k = 0.65f - 0.35f * dx / 4.6f - 0.2f * (py - PY0 - 9f) / 6f
                    frame.set(y * WCOLS + x, 0.95f * k, 0.72f * k, 0.32f * k, 2f)
                }
            }
        }
        // The clamp ring round the tube.
        val ca = cos(ang)
        val sa = sin(ang)
        for (y in 0 until WROWS) {
            for (x in 0 until WCOLS) {
                val dx = wPx(x) - PX0
                val dy = wPy(y) - PY0
                val s = dx * ca + dy * sa
                val n = -dx * sa + dy * ca
                if (abs(s) < 1.7f && abs(n) < 7.4f && abs(n) > 6.2f - 0.6f) {
                    val k = 0.8f - 0.4f * n / 7.4f
                    frame.set(y * WCOLS + x, 0.95f * k, 0.75f * k, 0.35f * k, 2f)
                }
            }
        }
    }

    private fun flare(
        ang: Float,
        u: Float,
    ) {
        // The moon catches the front of the tube, and a small star flickers there.
        val fx = PX0 + 66f * cos(ang)
        val fy = PY0 + 66f * sin(ang)
        val k = 0.55f + 0.45f * sin(WTAU * u * 2f)
        val cx = fx.toInt()
        val cy = (fy / W_ROW_U).toInt()
        for (dy in -2..2) {
            for (dx in -7..7) {
                val x = cx + dx
                val y = cy + dy
                if (x !in 0 until WCOLS || y !in 0 until WROWS) continue
                val f = k * exp(-(dx * dx) / 14f - (dy * dy) / 1.6f)
                if (f > 0.05f) frame.light(y * WCOLS + x, WCol(0.7f, 0.85f, 1f), f * 0.7f)
            }
        }
        frame.put(cx, cy, WCol(1f, 1f, 1f), 1f, if (k > 0.6f) '*' else '+')
        if (k > 0.45f) {
            frame.put(cx - 1, cy, WCol(0.85f, 0.92f, 1f), 1f, '-')
            frame.put(cx + 1, cy, WCol(0.85f, 0.92f, 1f), 1f, '-')
            frame.put(cx, cy - 1, WCol(0.85f, 0.92f, 1f), 1f, '|')
        }
    }
}

/**
 * A brass refracting telescope on a wooden tripod, on a stone terrace at night and aimed at the moon. The tube is
 * made of sliding brass sections with polished rings and a leather-wrapped middle, lit cool from the moon on top and
 * warm from below. It sways gently as if tracking, a shine runs along the brass, stars twinkle, clouds drift by the
 * moon, a shooting star streaks, a bird crosses the sky and window lights flicker on the rooftops. The seed shuffles
 * the stars and the rooftops.
 */
public fun brassTelescopePiece(seed: Int = 0): AsciiPiece {
    val scene = Scope(seed)
    return asciiPiece(
        name = "brass telescope",
        ground = Rgb.fromHex("#010208"),
        category = "objects",
        cols = WCOLS,
        rows = WROWS,
        fps = 24,
        still = 3f,
        loop = LOOP,
        note = "a brass telescope on a tripod aimed at a moonlit sky, with twinkling stars, clouds and a shooting star",
    ) { time, grid -> scene.draw(wLoopTime(time, LOOP), grid) }
}

/**
 * A brass telescope on a tripod, pointed at the moon above rooftops.
 *
 * @param seed shuffles the stars and the rooftops.
 */
@Composable
public fun AsciiBrassTelescope(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A brass telescope on a wooden tripod aimed at the moon over a night sky",
) {
    val piece = remember(seed) { brassTelescopePiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
