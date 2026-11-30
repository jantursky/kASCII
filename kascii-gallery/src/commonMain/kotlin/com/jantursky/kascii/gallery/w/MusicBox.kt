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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 16f

/** Turns of the pinned cylinder per loop, and the notes it plays per turn. */
private const val REVS = 2
private const val STEPS = 16
private const val TEETH = 24
private const val CYL_Y = 60f
private const val CYL_R = 9f
private const val CYL_X0 = 50f
private const val CYL_X1 = 140f
private const val TOOTH_X0 = 56f
private const val TOOTH_DX = 3.39f
private const val TIP_Y = 70.5f
private const val COMB_Y = 86f
private const val NOTE_LIFE = 3.4f
private const val DANCER_X = 158f
private const val DANCER_FOOT = 78f
private const val HALF_PI = 1.5707964f

private val GOLD = WCol(1f, 0.78f, 0.34f)
private val CREAM = WCol(1f, 0.93f, 0.72f)

/** A pin on the cylinder: the tooth it plucks and its angle round the barrel. */
private class Pin(
    val tooth: Int,
    val angle: Float,
)

private class Box(
    seed: Int,
) {
    private val back = WFrame()
    private val frame = WFrame()
    private val palette: WPalette
    private val pins = ArrayList<Pin>()
    private val lat = WLattice(seed, 31)

    init {
        // A tune of sixteen steps: a melody over a slow bass. The seed transposes it a little.
        val shift = seed.mod(3) - 1
        val melody = intArrayOf(9, 9, 16, 16, 18, 18, 16, -1, 14, 14, 13, 13, 11, 11, 9, -1)
        val bass = intArrayOf(2, -1, -1, -1, 4, -1, -1, -1, 5, -1, -1, -1, 4, -1, 2, -1)
        for (s in 0 until STEPS) {
            val a = s * WTAU / STEPS
            if (melody[s] >= 0) pins.add(Pin(melody[s] + shift, a))
            if (bass[s] >= 0) pins.add(Pin(bass[s] + shift, a))
        }
        buildBack()
        palette = WPalette(buildPalette())
    }

    private fun buildPalette(): List<WCol> =
        wramp(12, wcol("#0b0603"), wcol("#3a1f0e"), wcol("#6e3d1b"), wcol("#a8672e"), wcol("#d9a066")) +
            wramp(8, wcol("#100204"), wcol("#3d0810"), wcol("#7a1420"), wcol("#b02a38")) +
            wramp(
                18,
                wcol("#0e0803"),
                wcol("#3b2608"),
                wcol("#7a5214"),
                wcol("#c08a28"),
                wcol("#f2c25a"),
                wcol("#fff2c4"),
            ) +
            wramp(6, wcol("#1a1c22"), wcol("#8e94a4"), wcol("#fff5e0")) +
            wramp(8, wcol("#02080c"), wcol("#0a2530"), wcol("#1f5560"), wcol("#5fb0b8"), wcol("#c8f0f0")) +
            wramp(6, wcol("#4a1226"), wcol("#c8487a"), wcol("#ff9ec4"), wcol("#ffe0ec")) +
            wramp(3, wcol("#8a5a3c"), wcol("#f0c9a8"), wcol("#fff0e0")) +
            listOf(wcol("#2a1a10"), wcol("#ffffff"))

    private fun wood(
        x: Int,
        y: Int,
        lit: Float,
    ): WCol {
        val g = 0.8f + 0.4f * lat.fbm(x * 0.04f, y * 0.9f, 3)
        val k = lit * g
        return WCol(0.72f * k, 0.42f * k, 0.2f * k)
    }

    private fun lamp(
        px: Float,
        py: Float,
    ): Float {
        val dx = px - 40f
        val dy = py - 6f
        return 0.45f + 0.7f * exp(-(dx * dx + dy * dy * 0.5f) / 14000f)
    }

    private fun buildBack() {
        for (y in 0 until WROWS) {
            for (x in 0 until WCOLS) {
                val i = y * WCOLS + x
                val px = wPx(x)
                val py = wPy(y)
                val l = lamp(px, py)
                // The room behind: a dark wall with a soft pool of light.
                val v = 0.02f + 0.05f * l
                back.tone(i, v * 0.7f, v * 0.5f, v * 0.36f, 0.2f)
                val inBody = px in 12f..180f && py in 28f..104.8f
                val inLid = px in 22f..170f && py in 2f..28f
                if (inLid) lid(i, x, y, px, py, l)
                if (inBody) body(i, x, y, px, py, l)
            }
        }
        keyhole()
    }

    private fun lid(
        i: Int,
        x: Int,
        y: Int,
        px: Float,
        py: Float,
        l: Float,
    ) {
        val inner = px in 26f..166f && py in 6f..25f
        if (!inner) {
            val c = wood(x, y, 0.6f * l + 0.1f)
            back.set(i, c.r, c.g, c.b, 2f)
            return
        }
        // The mirror: deep teal glass that darkens toward the edges.
        val ex = min(px - 26f, 166f - px) / 14f
        val ey = min(py - 6f, 25f - py) / 5f
        val e = min(1f, min(ex, ey))
        val k = (0.12f + 0.18f * l) * (0.5f + 0.5f * e)
        back.set(i, k * 0.45f, k * 1.2f, k * 1.3f, 2f)
    }

    private fun body(
        i: Int,
        x: Int,
        y: Int,
        px: Float,
        py: Float,
        l: Float,
    ) {
        val inRecess = px in 18f..174f && py in 32f..91f
        if (!inRecess) {
            if (py > 91f) {
                // The front wall, with a brass inlay line and a darker foot.
                val foot = if (py > 101f) 0.6f else 1f
                var c = wood(x, y, (0.5f * l + 0.12f) * foot)
                if (abs(py - 94.2f) < 0.8f &&
                    px in 20f..172f
                ) {
                    c = WCol(GOLD.r * l * 0.8f, GOLD.g * l * 0.8f, GOLD.b * l * 0.8f)
                }
                back.set(i, c.r, c.g, c.b, 2f)
            } else {
                // The rim, lit on its top face.
                val c = wood(x, y, 0.75f * l + 0.1f)
                back.set(i, c.r, c.g, c.b, 2f)
            }
            return
        }
        if (py < 44f) {
            // The velvet back wall, shaded toward its top.
            val k = (0.2f + 0.45f * l) * (0.55f + 0.45f * wsmooth(32f, 44f, py))
            val nap = 0.85f + 0.3f * lat.at(x * 0.5f, y * 0.7f)
            back.set(i, 0.8f * k * nap, 0.12f * k * nap, 0.16f * k * nap, 2f)
            return
        }
        // The brass plate with a brushed grain and four screws, shadowed under the near wall.
        val brushed = 0.9f + 0.1f * sin(px * 1.7f + lat.at(x * 0.1f, y * 0.6f) * 3f)
        val near = 1f - 0.5f * wsmooth(84f, 91f, py)
        val k = (0.2f + 0.34f * l) * brushed * near * wsmooth(44f, 48f, py).let { 0.6f + 0.4f * it }
        back.set(i, GOLD.r * k, GOLD.g * k, GOLD.b * k, 2f)
        val screw = (px.toInt() == 26 || px.toInt() == 166) && (py.toInt() in 48..49 || py.toInt() in 86..87)
        if (screw) back.set(i, 0.2f, 0.17f, 0.1f, 1f, '●')
        // The comb block: a steel bar the teeth grow from.
        if (px in 52f..138f && py in COMB_Y..91f) {
            val across = (py - COMB_Y) / 5f
            val c = 0.55f + 0.35f * (1f - across) - 0.1f * (px - 52f) / 86f
            back.set(i, c * 0.62f, c * 0.66f, c * 0.78f, 2f)
        }
    }

    private fun keyhole() {
        for (y in 0 until WROWS) {
            for (x in 0 until WCOLS) {
                val px = wPx(x)
                val py = wPy(y)
                val dx = px - 96f
                val dy = py - 98f
                val r = sqrt(dx * dx * 0.55f + dy * dy)
                if (r < 3.4f) {
                    val k = 0.65f - 0.3f * (dx * -0.6f + dy * -0.8f) / max(0.5f, r)
                    back.set(y * WCOLS + x, GOLD.r * k, GOLD.g * k, GOLD.b * k, 2f)
                }
                if ((abs(dx) < 0.9f && dy > -0.5f && dy < 2.4f) || sqrt(dx * dx + (dy + 0.8f) * (dy + 0.8f)) < 1.3f) {
                    back.set(y * WCOLS + x, 0.03f, 0.02f, 0.02f, 2f)
                }
            }
        }
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        val phi = WTAU * REVS * u
        frame.copyFrom(back)
        mirror(u)
        spring(WTAU * u * REVS)
        cylinder(phi)
        teeth(u)
        dancer(WTAU * 3f * u + 0.7f)
        wingKey(WTAU * u)
        notes(u)
        frame.output(grid, palette)
    }

    private fun mirror(u: Float) {
        // A reflection of the lamp slides across the glass once per loop and leaves it at both ends.
        val sweep = -40f + 260f * u
        for (y in 1 until 12) {
            for (x in 26 until 167) {
                val px = wPx(x)
                val py = wPy(y)
                if (py < 6f || py > 25f) continue
                val g = wgauss(px * 0.8f - py * 0.6f, sweep, 10f)
                if (g > 0.03f) frame.light(y * WCOLS + x, WCol(0.55f, 0.9f, 1f), g * 0.45f)
            }
        }
        // The lamp itself, mirrored as a small star that rides the sweep.
        val sx = ((sweep + 0.6f * 15f) / 0.8f).toInt()
        if (sx in 28..164) {
            frame.put(sx, 3, WCol(0.85f, 1f, 1f), 1f, '*')
            frame.put(sx - 1, 3, WCol(0.6f, 0.9f, 0.95f), 1f, '-')
            frame.put(sx + 1, 3, WCol(0.6f, 0.9f, 0.95f), 1f, '-')
        }
    }

    private fun toothX(k: Int): Float = TOOTH_X0 + k * TOOTH_DX

    private fun cylinder(phi: Float) {
        val y0 = ((CYL_Y - CYL_R) / W_ROW_U).toInt()
        val y1 = ((CYL_Y + CYL_R) / W_ROW_U).toInt()
        for (y in y0..y1) {
            val py = wPy(y)
            val n = (py - CYL_Y) / CYL_R
            if (abs(n) >= 1f) continue
            val nz = sqrt(1f - n * n)
            val a = kotlin.math.asin(n)
            for (x in CYL_X0.toInt() until CYL_X1.toInt()) {
                val px = wPx(x)
                var lit = max(0f, -0.55f * n + 0.82f * nz) * 0.9f + 0.12f
                val spec = max(0f, -0.55f * n + 0.82f * nz).let { it * it * it * it * it * it * it * it }
                val p = a + phi
                // Engraved rings that roll down the barrel, and plain collars at both ends.
                val groove = max(0f, cos(8f * p) - 0.55f) * 2.2f
                lit *= 1f - 0.5f * min(1f, groove)
                if (px < CYL_X0 + 3.5f || px > CYL_X1 - 3.5f) lit *= 0.7f + 0.2f * cos(18f * a)
                val l = lit * (0.3f + 0.32f * lamp(px, py))
                frame.set(
                    y * WCOLS + x,
                    GOLD.r * l + spec * 0.4f,
                    GOLD.g * l + spec * 0.36f,
                    GOLD.b * l + spec * 0.25f,
                    2f,
                )
            }
        }
        for (pin in pins) {
            var a = (pin.angle + phi) % WTAU
            if (a > 3.1415927f) a -= WTAU
            val c = cos(a)
            if (c < 0.12f) continue
            val px = toothX(pin.tooth).toInt()
            val py = ((CYL_Y + CYL_R * sin(a)) / W_ROW_U).toInt()
            frame.put(
                px,
                py,
                WCol(0.9f * (0.5f + 0.5f * c), 0.92f * (0.5f + 0.5f * c), 1f * (0.5f + 0.5f * c)),
                1f,
                if (c >
                    0.7f
                ) {
                    '●'
                } else if (c > 0.4f) {
                    '•'
                } else {
                    '·'
                },
            )
        }
    }

    private fun sinceLastPluck(
        pin: Pin,
        u: Float,
    ): Float {
        val phi = WTAU * REVS * u
        val revs = wfract((phi - (HALF_PI - pin.angle)) / WTAU)
        return revs * LOOP / REVS
    }

    private fun teeth(u: Float) {
        for (k in 0 until TEETH) {
            // The newest pluck on a tooth sets how far it swings.
            var dt = 99f
            for (pin in pins) if (pin.tooth == k) dt = min(dt, sinceLastPluck(pin, u))
            val freq = 26f + k * 1.6f
            val amp = if (dt < 3.5f) 2.4f * exp(-dt * 2.2f) * sin(dt * freq) else 0f
            val half = 1.45f - 0.5f * k / TEETH
            val cx = toothX(k)
            val weight = k < 8
            for (y in (TIP_Y / W_ROW_U).toInt()..((COMB_Y + 1f) / W_ROW_U).toInt()) {
                val py = wPy(y)
                if (py < TIP_Y || py > COMB_Y + 1f) continue
                val f = (COMB_Y - py) / (COMB_Y - TIP_Y)
                val bend = amp * f * f
                val lo = cx + bend - half
                val hi = cx + bend + half
                for (x in lo.toInt()..hi.toInt() + 1) {
                    val px = wPx(x)
                    if (px < lo - 0.1f || px > hi + 0.1f) continue
                    val across = (px - (cx + bend)) / half
                    var c = 0.62f + 0.33f * (-across) * 0.8f + 0.1f * wgauss(f, 0.5f, 0.4f)
                    if (weight && py > TIP_Y + 4f && py < TIP_Y + 7.5f) c *= 0.45f
                    val glow = if (dt < 0.35f) (1f - dt / 0.35f) * 0.5f else 0f
                    frame.set(y * WCOLS + x, c * 0.66f + glow, c * 0.7f + glow * 0.9f, c * 0.84f + glow * 0.5f, 2f)
                }
            }
        }
    }

    private fun spring(rot: Float) {
        disc(34f, 62f, 10.5f, 0, rot, true)
        disc(34f, 80f, 6.5f, 12, -rot * 1.5f, false)
        disc(144f, 40f, 5f, 8, rot * 3f, false)
    }

    /** A brass disc with a spiral of spring coils or a ring of gear teeth, turning by [rot]. */
    private fun disc(
        cx: Float,
        cy: Float,
        r: Float,
        teeth: Int,
        rot: Float,
        coil: Boolean,
    ) {
        for (y in max(0, ((cy - r - 2f) / W_ROW_U).toInt())..min(WROWS - 1, ((cy + r + 2f) / W_ROW_U).toInt())) {
            for (x in max(0, (cx - r - 2f).toInt())..min(WCOLS - 1, (cx + r + 2f).toInt())) {
                val dx = wPx(x) - cx
                val dy = wPy(y) - cy
                val d = sqrt(dx * dx + dy * dy)
                val phi = atan2(dy, dx)
                var edge = r
                if (teeth > 0) edge += 1.1f * (if (sin(teeth * (phi - rot)) > 0f) 1f else -0.4f)
                if (d > edge) continue
                val f = (dx * -0.62f + dy * -0.78f) / (d + 1e-3f)
                var lit = 0.75f + 0.4f * f * wsmooth(r - 3f, r, d)
                if (coil) {
                    lit *= 0.8f + 0.3f * sin(3f * (phi - rot) + d * 1.1f)
                } else if (d < r * 0.35f) {
                    lit *= 0.5f
                } else if (d < r * 0.6f) {
                    lit *= 0.8f + 0.2f * cos(6f * (phi - rot))
                }
                frame.set(y * WCOLS + x, GOLD.r * lit, GOLD.g * lit, GOLD.b * lit, 2f)
            }
        }
        frame.put(cx.toInt(), (cy / W_ROW_U).toInt(), WCol(0.2f, 0.15f, 0.08f), 2f, '●')
    }

    private fun dancer(psi: Float) {
        val cx = DANCER_X
        val c = cos(psi)
        val s = sin(psi)
        // The pedestal first: a brass drum with a lit top.
        for (y in ((DANCER_FOOT - 1f) / W_ROW_U).toInt()..(88f / W_ROW_U).toInt()) {
            for (x in (cx - 12f).toInt()..(cx + 12f).toInt()) {
                val dx = wPx(x) - cx
                if (abs(dx) > 11.5f) continue
                val py = wPy(y)
                val top = py < DANCER_FOOT + 2.2f
                val n = dx / 11.5f
                val k =
                    if (top) {
                        0.95f - 0.2f * abs(n)
                    } else {
                        (0.65f - 0.45f * n) *
                            (0.9f - 0.2f * wsmooth(DANCER_FOOT + 3f, 88f, py))
                    }
                frame.set(y * WCOLS + x, GOLD.r * k, GOLD.g * k, GOLD.b * k, 2f)
            }
        }
        val bunX = cx + 3.4f * s
        val bunZ = cos(psi)
        for (y in (42f / W_ROW_U).toInt()..((DANCER_FOOT) / W_ROW_U).toInt()) {
            for (x in (cx - 12f).toInt()..(cx + 12f).toInt()) {
                val px = wPx(x)
                val py = wPy(y)
                val dx = px - cx
                val i = y * WCOLS + x
                // Skirt: a bell whose stripes roll round as she turns.
                if (py in 60f..68f) {
                    val w = 3f + (py - 60f) * 0.85f + 0.5f * sin((py - 60f) * 3f + 1f)
                    if (abs(dx) < w) {
                        val ang = kotlin.math.asin((dx / w).coerceIn(-1f, 1f))
                        val stripe = ((((ang + psi) / WTAU * 8f) % 2f + 2f) % 2f) < 1f
                        val shade = 0.75f + 0.3f * (1f - abs(dx) / w) - 0.15f * dx / w
                        val k = if (stripe) 1f else 0.8f
                        frame.set(
                            i,
                            (if (stripe) 1f else 0.85f) * shade,
                            (if (stripe) 0.62f else 0.84f) * shade * k,
                            (if (stripe) 0.78f else 0.95f) * shade * k,
                            if (stripe) 2f else 1.75f,
                        )
                    }
                }
                // Bodice and neck.
                if (py in 53f..60f && abs(dx) < 2.5f + (py - 53f) * 0.1f) {
                    val k = 0.8f - 0.2f * dx / 2.5f
                    frame.set(i, 1f * k, 0.55f * k, 0.72f * k, 2f)
                }
                // Legs in pale tights, one on pointe.
                if (py in 68f..DANCER_FOOT) {
                    val sx = if (dx < 0f) -1.3f else 1.3f
                    val bend = if (dx < 0f) 0f else 1.6f * (py - 68f) / 10f
                    if (abs(dx - sx - bend) < 1.0f) frame.set(i, 0.96f, 0.84f, 0.9f, 2f)
                }
                // Head, with a bun that swings about her as she turns.
                val hd = sqrt(dx * dx + (py - 50f) * (py - 50f))
                if (hd < 2.8f) {
                    val k = 0.95f - 0.25f * (dx * -0.6f + (py - 50f) * -0.8f) / 2.8f
                    frame.set(i, 0.94f * k, 0.78f * k, 0.66f * k, 2f)
                }
                val bd = sqrt((px - bunX) * (px - bunX) + (py - 47.8f) * (py - 47.8f))
                if (bd < 1.7f) frame.set(i, 0.22f, 0.13f, 0.08f, 2f)
                if (hd < 2.8f && py < 49.2f && bunZ < 0f) frame.set(i, 0.22f, 0.13f, 0.08f, 2f)
                // Arms rounded over her head, turning with her.
                for (sign in listOf(-1f, 1f)) {
                    val ex = cx + sign * 5.2f * c
                    val d1 = wSeg(px, py, cx + sign * 2f * c, 55.5f, ex, 51.5f)
                    val d2 = wSeg(px, py, ex, 51.5f, cx + sign * 1.6f * c, 45f)
                    if (min(d1, d2) < 0.95f) frame.set(i, 0.94f, 0.78f, 0.66f, 2f)
                }
            }
        }
    }

    private fun wingKey(ang: Float) {
        // A winding key through the right wall, its butterfly wings turning edge on and flat.
        val w = abs(cos(ang))
        for (y in (60f / W_ROW_U).toInt()..(82f / W_ROW_U).toInt()) {
            for (x in 178..191) {
                val px = wPx(x)
                val py = wPy(y)
                val dy = py - 71f
                val shaft = px < 186f && abs(dy) < 1.4f
                val wing = px >= 185f && abs(dy) < 3f + 7.5f * w * exp(-(px - 187.5f) * (px - 187.5f) / 6f)
                if (shaft || wing) {
                    val k = 0.65f - 0.3f * dy / 9f + (if (wing) 0.15f * (1f - w) else 0f)
                    frame.set(y * WCOLS + x, GOLD.r * k, GOLD.g * k, GOLD.b * k, 2f)
                }
            }
        }
    }

    private fun notes(u: Float) {
        for (pin in pins) {
            val dt = sinceLastPluck(pin, u)
            if (dt > NOTE_LIFE) continue
            val x =
                toothX(pin.tooth) + 5f * sin(dt * 2.1f + pin.tooth) + dt * 1.4f * (if (pin.tooth % 2 == 0) 1f else -1f)
            val yu = 60f - dt * 14f
            val fade = wsmooth(0f, 0.2f, dt) * (1f - wsmooth(2.2f, NOTE_LIFE, dt))
            if (fade < 0.06f) continue
            val c = WCol(CREAM.r * fade, CREAM.g * fade, CREAM.b * fade)
            val cx = x.toInt()
            val r = (yu / W_ROW_U).toInt()
            frame.put(cx, r, c, 1f, '●')
            frame.put(cx + 1, r - 1, c, 1f, '|')
            frame.put(cx + 1, r - 2, c, 1f, '|')
            if (pin.tooth % 3 != 0) frame.put(cx + 2, r - 2, c, 1f, '\\')
        }
    }
}

/**
 * A walnut music box with its lid open: a brass cylinder studded with pins rolls over a steel comb, every pin
 * plucks a tooth that rings and settles, and little notes rise from it into the mirror. A ballerina turns on her
 * pedestal, the spring barrel and gears turn, the winding key creeps round and a reflection slides over the mirror.
 * The cylinder makes two turns per loop, so the tune ends exactly where it began. The seed transposes the tune.
 */
public fun musicBoxPiece(seed: Int = 0): AsciiPiece {
    val scene = Box(seed)
    return asciiPiece(
        name = "music box",
        ground = Rgb.fromHex("#050403"),
        category = "objects",
        cols = WCOLS,
        rows = WROWS,
        fps = 24,
        still = 3f,
        loop = LOOP,
        note = "an open music box playing a tune: pins pluck the comb, notes rise and a ballerina turns",
    ) { time, grid -> scene.draw(wLoopTime(time, LOOP), grid) }
}

/**
 * A walnut music box playing its tune, with a turning ballerina.
 *
 * @param seed transposes the tune a little.
 */
@Composable
public fun AsciiMusicBox(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "An open music box whose pinned cylinder plucks a steel comb while a ballerina turns",
) {
    val piece = remember(seed) { musicBoxPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
