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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 16f
private const val BALLS = 16
private const val RADIUS = 3.3f
private const val LEFT = 24f
private const val RIGHT = 168f
private const val TOP = 16f
private const val BOTTOM = 88f
private const val STRIKE = 1.9f
private const val SIM_SECONDS = 12f
private const val REC = 240
private const val SUB = 2
private const val STRIDE = 8
private const val BREAK_SPEED = 230f
private const val FADE_FROM = 14.2f
private const val FADE_TO = 15.4f

private class Event(
    val time: Float,
    val x: Float,
    val y: Float,
    val power: Float,
)

/**
 * The break, simulated once at construction with elastic collisions, cushion bounces, rolling friction and pockets,
 * and recorded 240 times a second so any frame can be read back in any order.
 */
private class Break(
    seed: Int,
    val pockets: List<FloatArray>,
) {
    val steps = (SIM_SECONDS * REC).toInt() + 1
    val rec = FloatArray(steps * BALLS * STRIDE)
    val pocketTime = FloatArray(BALLS) { -1f }
    val pocketIndex = IntArray(BALLS)
    val events = ArrayList<Event>()
    val startX = FloatArray(BALLS)
    val startY = FloatArray(BALLS)
    val aim: Float

    init {
        val rng = uRng(seed, 81)
        val x = FloatArray(BALLS)
        val y = FloatArray(BALLS)
        val vx = FloatArray(BALLS)
        val vy = FloatArray(BALLS)
        val alive = BooleanArray(BALLS) { true }
        val ox = FloatArray(BALLS)
        val oy = FloatArray(BALLS)
        val oz = FloatArray(BALLS)
        val px = FloatArray(BALLS)
        val py = FloatArray(BALLS)
        val pz = FloatArray(BALLS)
        // Ball 0 is the cue ball; 1..15 are racked with the 8 in the middle of the third row.
        val order = intArrayOf(1, 9, 2, 10, 8, 3, 11, 4, 12, 5, 13, 6, 14, 7, 15)
        var k = 0
        for (row in 0 until 5) {
            for (j in 0..row) {
                val b = order[k++]
                x[b] = 126f + row * 2f * RADIUS * 0.866f * 1.003f
                y[b] = 52f + (j - row / 2f) * 2f * RADIUS * 1.006f
            }
        }
        aim = (rng.float() - 0.5f) * 0.05f
        x[0] = 54f
        y[0] = 52f + (rng.float() - 0.5f) * 2f
        for (b in 0 until BALLS) {
            startX[b] = x[b]
            startY[b] = y[b]
            val a = rng.float() * UTAU
            ox[b] = -sin(a)
            oy[b] = cos(a)
            oz[b] = 0f
            px[b] = 0.3f * cos(a)
            py[b] = 0.3f * sin(a)
            pz[b] = sqrt(1f - 0.09f)
        }
        vx[0] = BREAK_SPEED * cos(aim)
        vy[0] = BREAK_SPEED * sin(aim)
        val dt = 1f / (REC * SUB)
        for (r in 0 until steps) {
            for (b in 0 until BALLS) {
                val o = (r * BALLS + b) * STRIDE
                rec[o] = x[b]
                rec[o + 1] = y[b]
                rec[o + 2] = ox[b]
                rec[o + 3] = oy[b]
                rec[o + 4] = oz[b]
                rec[o + 5] = px[b]
                rec[o + 6] = py[b]
                rec[o + 7] = pz[b]
            }
            repeat(SUB) {
                val now = (r + 0f) / REC
                for (b in 0 until BALLS) {
                    if (!alive[b]) continue
                    val sp = sqrt(vx[b] * vx[b] + vy[b] * vy[b])
                    if (sp > 0.6f) {
                        val ns = max(0f, sp - (8f + 0.06f * sp) * dt)
                        vx[b] *= ns / sp
                        vy[b] *= ns / sp
                        val step = ns * dt
                        x[b] += vx[b] * dt
                        y[b] += vy[b] * dt
                        roll(ox, oy, oz, b, vx[b], vy[b], step / RADIUS)
                        roll(px, py, pz, b, vx[b], vy[b], step / RADIUS)
                    } else {
                        vx[b] = 0f
                        vy[b] = 0f
                    }
                }
                for (b in 0 until BALLS) {
                    if (alive[b]) cushions(b, x, y, vx, vy)
                }
                for (a in 0 until BALLS) {
                    if (!alive[a]) continue
                    for (b in a + 1 until BALLS) {
                        if (alive[b]) collide(a, b, x, y, vx, vy, now)
                    }
                }
                for (b in 0 until BALLS) {
                    if (!alive[b]) continue
                    for ((pi, p) in pockets.withIndex()) {
                        val dx = x[b] - p[0]
                        val dy = y[b] - p[1]
                        if (dx * dx + dy * dy < p[2] * p[2]) {
                            alive[b] = false
                            pocketTime[b] = now
                            pocketIndex[b] = pi
                            // A ball that drops freezes where it fell; the draw pulls it into the pocket.
                        }
                    }
                }
            }
        }
    }

    private fun roll(
        vx: FloatArray,
        vy: FloatArray,
        vz: FloatArray,
        b: Int,
        dx: Float,
        dy: Float,
        angle: Float,
    ) {
        val len = sqrt(dx * dx + dy * dy)
        if (len < 1e-5f) return
        // Rotate the vector about the horizontal axis perpendicular to the heading (Rodrigues).
        val kx = -dy / len
        val ky = dx / len
        val c = cos(angle)
        val s = sin(angle)
        val x = vx[b]
        val y = vy[b]
        val z = vz[b]
        val dot = kx * x + ky * y
        val cx = ky * z
        val cy = -kx * z
        val cz = kx * y - ky * x
        vx[b] = x * c + cx * s + kx * dot * (1f - c)
        vy[b] = y * c + cy * s + ky * dot * (1f - c)
        vz[b] = z * c + cz * s
    }

    private fun nearPocket(
        x: Float,
        y: Float,
    ): Boolean {
        for (p in pockets) {
            val dx = x - p[0]
            val dy = y - p[1]
            if (dx * dx + dy * dy < 100f) return true
        }
        return false
    }

    private fun cushions(
        b: Int,
        x: FloatArray,
        y: FloatArray,
        vx: FloatArray,
        vy: FloatArray,
    ) {
        if (nearPocket(x[b], y[b])) return
        val e = 0.78f
        if (x[b] < LEFT + RADIUS) {
            x[b] = LEFT + RADIUS
            if (vx[b] < 0f) vx[b] = -vx[b] * e
        } else if (x[b] > RIGHT - RADIUS) {
            x[b] = RIGHT - RADIUS
            if (vx[b] > 0f) vx[b] = -vx[b] * e
        }
        if (y[b] < TOP + RADIUS) {
            y[b] = TOP + RADIUS
            if (vy[b] < 0f) vy[b] = -vy[b] * e
        } else if (y[b] > BOTTOM - RADIUS) {
            y[b] = BOTTOM - RADIUS
            if (vy[b] > 0f) vy[b] = -vy[b] * e
        }
    }

    private fun collide(
        a: Int,
        b: Int,
        x: FloatArray,
        y: FloatArray,
        vx: FloatArray,
        vy: FloatArray,
        now: Float,
    ) {
        val dx = x[b] - x[a]
        val dy = y[b] - y[a]
        val d2 = dx * dx + dy * dy
        val min = 2f * RADIUS
        if (d2 >= min * min || d2 < 1e-8f) return
        val d = sqrt(d2)
        val nx = dx / d
        val ny = dy / d
        val push = (min - d) / 2f
        x[a] -= nx * push
        y[a] -= ny * push
        x[b] += nx * push
        y[b] += ny * push
        val rel = (vx[b] - vx[a]) * nx + (vy[b] - vy[a]) * ny
        if (rel >= 0f) return
        val j = -(1f + 0.96f) * rel / 2f
        vx[a] -= j * nx
        vy[a] -= j * ny
        vx[b] += j * nx
        vy[b] += j * ny
        if (-rel > 28f) events.add(Event(now, (x[a] + x[b]) / 2f, (y[a] + y[b]) / 2f, min(1f, -rel / 130f)))
    }
}

private class Table(
    seed: Int,
) {
    private val back = UFrame()
    private val frame = UFrame()
    private val palette: UPalette
    private val pockets =
        listOf(
            floatArrayOf(LEFT + 0.5f, TOP + 0.5f, 5.6f),
            floatArrayOf(RIGHT - 0.5f, TOP + 0.5f, 5.6f),
            floatArrayOf(LEFT + 0.5f, BOTTOM - 0.5f, 5.6f),
            floatArrayOf(RIGHT - 0.5f, BOTTOM - 0.5f, 5.6f),
            floatArrayOf(96f, TOP - 0.5f, 5.2f),
            floatArrayOf(96f, BOTTOM + 0.5f, 5.2f),
        )
    private val sim = Break(seed, pockets)
    private val ballColors =
        listOf(
            ucol("#f4f2ea"),
            ucol("#f5d020"),
            ucol("#2458d8"),
            ucol("#d82424"),
            ucol("#7a34a8"),
            ucol("#f07818"),
            ucol("#14903a"),
            ucol("#8a2424"),
            ucol("#15151a"),
        )
    private val lampX = 96f
    private val lampY = 52f
    private val cueWood = ucol("#e8c88a")
    private val felt = ucol("#1c8a48")
    private val wood = ucol("#9a5a28")

    init {
        buildBack(seed)
        palette = UPalette(buildPalette())
    }

    private fun buildBack(seed: Int) {
        val lat = ULattice(seed, 77)
        for (y in 0 until UROWS) {
            for (x in 0 until UCOLS) {
                val i = y * UCOLS + x
                val px = x + 0.5f
                val py = (y + 0.5f) * U_ROW_U
                val lamp = exp(-((px - lampX) * (px - lampX) / 7000f + (py - lampY) * (py - lampY) / 3200f))
                val nap = 0.88f + 0.24f * lat.fbm(px * 0.35f, py * 0.35f, 2)
                val inside = px in LEFT..RIGHT && py in TOP..BOTTOM
                val frameBox = px in 12f..180f && py in 6f..98f
                if (inside) {
                    val v = (0.35f + 0.85f * lamp) * nap
                    back.set(i, felt.r * v * 0.55f, felt.g * v * 0.8f, felt.b * v * 0.7f, 2f)
                } else if (frameBox) {
                    // The rails: grained wood, brighter in the lamp light, with a lip at the felt edge.
                    val grain = 0.5f + 0.5f * sin(px * 0.5f + lat.at(px * 0.05f, py * 0.3f) * 6f)
                    val v = (0.3f + 0.6f * lamp) * (0.75f + 0.35f * grain)
                    back.set(i, wood.r * v, wood.g * v, wood.b * v, 2f)
                    val edgeX = min(abs(px - LEFT), abs(px - RIGHT))
                    val edgeY = min(abs(py - TOP), abs(py - BOTTOM))
                    if (min(edgeX, edgeY) < 4.5f) {
                        // The cushion strip.
                        val c = (0.28f + 0.5f * lamp) * nap
                        back.set(i, felt.r * c * 0.35f, felt.g * c * 0.6f, felt.b * c * 0.45f, 2f)
                    }
                } else {
                    val carpet = 0.03f + 0.03f * lat.at(px * 0.3f, py * 0.5f)
                    back.set(i, carpet * 0.8f, carpet * 0.5f, carpet * 0.5f, 2f)
                }
            }
        }
        // The sight dots on the rails.
        for (k in 1..7) {
            if (k == 4) continue
            val x = (LEFT + (RIGHT - LEFT) * k / 8f).toInt()
            back.put(x, (9.5f / U_ROW_U).toInt(), ucol("#f0e0b0"), 1.9f, '●')
            back.put(x, (94.5f / U_ROW_U).toInt(), ucol("#f0e0b0"), 1.9f, '●')
        }
        for (k in 1..3) {
            val y = ((TOP + (BOTTOM - TOP) * k / 4f) / U_ROW_U).toInt()
            back.put(17, y, ucol("#f0e0b0"), 1.9f, '●')
            back.put(174, y, ucol("#f0e0b0"), 1.9f, '●')
        }
        // The pockets: black wells with a brass ring.
        for (p in pockets) {
            for (y in 0 until UROWS) {
                for (x in 0 until UCOLS) {
                    val dx = x + 0.5f - p[0]
                    val dy = (y + 0.5f) * U_ROW_U - p[1]
                    val d = sqrt(dx * dx + dy * dy)
                    if (d < p[2] + 1.3f && d >= p[2] + 0.2f) {
                        back.set(y * UCOLS + x, 0.7f, 0.5f, 0.2f, 2f)
                    } else if (d < p[2] + 0.2f) {
                        val k = 0.02f + 0.03f * (d / p[2])
                        back.set(y * UCOLS + x, k, k, k, 2f)
                    }
                }
            }
        }
    }

    private fun buildPalette(): List<UCol> {
        val out = ArrayList<UCol>()
        out += uramp(16, ucol("#010a04"), ucol("#08301a"), ucol("#14703a"), ucol("#2eb060"), ucol("#7ae09a"))
        out += uramp(12, ucol("#0a0402"), ucol("#3a1c0a"), ucol("#7a4420"), ucol("#c88a50"), ucol("#f0c890"))
        for (c in ballColors) {
            out +=
                uramp(7, UCol(0.02f, 0.02f, 0.02f), c.scale(0.55f), c, c.mix(UCol(1f, 1f, 1f), 0.75f))
        }
        out += uramp(6, ucol("#0a0705"), ucol("#2a2020"), ucol("#4a3a38"))
        out += uramp(6, ucol("#3a2208"), ucol("#c89030"), ucol("#fff0b0"))
        out +=
            listOf(
                cueWood,
                ucol("#a0702c"),
                ucol("#3a2210"),
                ucol("#4a8aff"),
                ucol("#ffffff"),
                ucol("#ffe9a0"),
                ucol("#f0e0b0"),
            )
        return out
    }

    private fun smoothBetween(
        a: Float,
        b: Float,
        t: Float,
    ): Float = usmooth(a, b, t)

    /** How far behind the cue ball the stick tip sits. */
    private fun gap(t: Float): Float =
        when {
            t < 0.9f -> {
                44f + (6f - 44f) * smoothBetween(0.1f, 0.9f, t)
            }

            t < 1.5f -> {
                6f + 10f * smoothBetween(0.9f, 1.5f, t)
            }

            t < STRIKE -> {
                val k = (t - 1.5f) / (STRIKE - 1.5f)
                16f * (1f - k * k)
            }

            t < 2.05f -> {
                0f
            }

            else -> {
                46f * smoothBetween(2.05f, 2.9f, t)
            }
        }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        frame.copyFrom(back)
        val show = usmooth(0f, 0.9f, t) * (1f - usmooth(FADE_FROM, FADE_TO, t))
        val s = max(0f, t - STRIKE)
        val f = min(s * REC, (sim.steps - 1).toFloat())
        val i0 = floor(f).toInt()
        val i1 = min(i0 + 1, sim.steps - 1)
        val fr = f - i0
        val xs = FloatArray(BALLS)
        val ys = FloatArray(BALLS)
        val sc = FloatArray(BALLS)
        for (b in 0 until BALLS) {
            val o0 = (i0 * BALLS + b) * STRIDE
            val o1 = (i1 * BALLS + b) * STRIDE
            var x = sim.rec[o0] + (sim.rec[o1] - sim.rec[o0]) * fr
            var y = sim.rec[o0 + 1] + (sim.rec[o1 + 1] - sim.rec[o0 + 1]) * fr
            var k = show
            val tp = sim.pocketTime[b]
            if (tp >= 0f && s >= tp) {
                val p = pockets[sim.pocketIndex[b]]
                val w = usmooth(0f, 0.3f, s - tp)
                x += (p[0] - x) * w
                y += (p[1] - y) * w
                k *= 1f - w
            }
            xs[b] = x
            ys[b] = y
            sc[b] = k
        }
        for (b in 0 until BALLS) shadow(xs[b], ys[b], sc[b])
        for (b in 0 until BALLS) if (sc[b] > 0.04f) ball(b, xs[b], ys[b], sc[b], i0)
        cue(t, xs[0], ys[0])
        flashes(s)
        chalk(s)
        frame.output(grid, palette)
    }

    private fun shadow(
        x: Float,
        y: Float,
        k: Float,
    ) {
        if (k < 0.04f) return
        val cx = x + 1.5f
        val cy = y + 2.2f
        for (yy in max(0, ((cy - 7f) / U_ROW_U).toInt())..min(UROWS - 1, ((cy + 7f) / U_ROW_U).toInt())) {
            for (xx in max(0, (cx - 8f).toInt())..min(UCOLS - 1, (cx + 8f).toInt())) {
                val dx = (xx + 0.5f - cx) / (RADIUS * 1.15f * k)
                val dy = ((yy + 0.5f) * U_ROW_U - cy) / (RADIUS * 1.15f * k)
                val s = exp(-(dx * dx + dy * dy) * 1.2f) * 0.65f
                val i = yy * UCOLS + xx
                frame.r[i] *= 1f - s
                frame.g[i] *= 1f - s
                frame.b[i] *= 1f - s
            }
        }
    }

    private fun ball(
        b: Int,
        x: Float,
        y: Float,
        k: Float,
        step: Int,
    ) {
        val o = (step * BALLS + b) * STRIDE
        val axx = sim.rec[o + 2]
        val axy = sim.rec[o + 3]
        val axz = sim.rec[o + 4]
        val spx = sim.rec[o + 5]
        val spy = sim.rec[o + 6]
        val spz = sim.rec[o + 7]
        val base =
            ballColors[
                if (b == 0) {
                    0
                } else if (b <= 8) {
                    b
                } else {
                    b - 8
                },
            ]
        val striped = b > 8
        val white = ballColors[0]
        frame.sphere(x, y, RADIUS * k, base, -0.45f, -0.6f, 0.65f, 0.3f, 0.8f) { nx, ny, nz ->
            var c = base
            if (striped) {
                val band = abs(nx * axx + ny * axy + nz * axz)
                if (band > 0.62f) c = white
            }
            val spot = nx * spx + ny * spy + nz * spz
            if (b != 0 && spot > 0.9f) c = white
            if (b == 0 && spot > 0.93f) c = ucol("#c03030")
            c
        }
    }

    private fun cue(
        t: Float,
        cx: Float,
        cy: Float,
    ) {
        if (t > 3.1f) return
        val g = gap(t)
        // Behind the ball the stick lies along the shot, tilted by the aim; the ball is where it started until struck.
        val bx = sim.startX[0]
        val by = sim.startY[0]
        val tipX = bx - RADIUS - g
        val tipY = by + (tipX - bx) * kotlin.math.tan(sim.aim)
        val len = 150f
        val ex = tipX - len
        val ey = tipY - len * kotlin.math.tan(sim.aim)
        val parts = 10
        for (p in 0 until parts) {
            val a = p.toFloat() / parts
            val b = (p + 1f) / parts
            val col =
                when {
                    p == 0 -> ucol("#4a8aff")
                    p < 2 -> ucol("#ffffff")
                    p < 7 -> cueWood.scale(0.9f - 0.04f * p)
                    else -> ucol("#3a2210").mix(ucol("#a0702c"), 0.4f * (parts - p) / 3f)
                }
            val wid = 0.45f + 0.5f * a
            val x0 = tipX + (ex - tipX) * a
            val y0 = tipY + (ey - tipY) * a
            val x1 = tipX + (ex - tipX) * b
            val y1 = tipY + (ey - tipY) * b
            frame.capsule(x0, y0, x1, y1, wid, col, 2f)
        }
        if (cx < 0f) return
    }

    private fun flashes(s: Float) {
        if (s <= 0f) return
        for (e in sim.events) {
            val dt = s - e.time
            if (dt < 0f || dt > 0.3f) continue
            val f = exp(-dt / 0.07f) * e.power
            if (f < 0.1f) continue
            frame.glow(e.x, e.y, 7f + 6f * e.power, ucol("#ffe9a0"), 0.9f * f)
            if (f > 0.35f) frame.put(e.x.toInt(), (e.y / U_ROW_U).toInt(), UCol(1f, 1f, 1f), 2f, '*')
        }
    }

    /** A puff of chalk dust where the tip meets the ball. */
    private fun chalk(s: Float) {
        if (s < 0f || s > 0.9f) return
        for (k in 0 until 9) {
            val a = UTAU * k / 9f + 0.4f
            val r = 2f + s * (9f + 6f * ((k * 7) % 5) / 5f)
            val x = sim.startX[0] + r * cos(a)
            val y = sim.startY[0] + r * sin(a) * 0.9f
            val fade = 1f - s / 0.9f
            if (fade >
                0.25f
            ) {
                frame.put(x.toInt(), (y / U_ROW_U).toInt(), ucol("#9acaff"), 1f, if (fade > 0.6f) '•' else '·')
            }
        }
    }
}

/**
 * A top-down pool table at the instant of the break. The cue is drawn back, a short thrust drives the cue ball into a
 * fifteen-ball rack, and the pack explodes: ball-to-ball impacts exchange momentum, balls bounce off the cushions,
 * rolling friction slows them, and any that reach a pocket drop in. The motion is a real simulation run once and
 * recorded, balls carry a rolling spot, number dot and stripes that turn as they roll, impacts flash and chalk puffs
 * from the tip. After the balls stop they shrink away and the next rack appears. The seed aims the shot a little.
 */
public fun billiardsBreakPiece(seed: Int = 0): AsciiPiece {
    val scene = Table(seed)
    return asciiPiece(
        name = "billiards break",
        ground = Rgb.fromHex("#050303"),
        category = "physics",
        cols = UCOLS,
        rows = UROWS,
        fps = 24,
        still = 3.2f,
        loop = LOOP,
        note = "a pool break simulated with elastic collisions, cushions, friction and pockets under a lamp",
    ) { time, grid -> scene.draw(uLoopTime(time, LOOP), grid) }
}

/**
 * A top-down pool table where the cue ball breaks a fifteen-ball rack.
 *
 * @param seed aims the break a little and sets the ball orientations.
 */
@Composable
public fun AsciiBilliardsBreak(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A pool table from above, a cue ball breaking a rack, balls scattering into pockets",
) {
    val piece = remember(seed) { billiardsBreakPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
