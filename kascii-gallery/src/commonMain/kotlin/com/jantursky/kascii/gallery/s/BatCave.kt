package com.jantursky.kascii.gallery.s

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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 16f
private const val BATS = 78
private const val HANGERS = 16
private const val CX = 100f
private const val CY = 44f
private const val RX = 66f
private const val RY = 34f
private const val MIRROR = 78f

/** Bat silhouettes as masks: '#' is a cell of the bat, rows from the top, per wing position. */
private val NEAR =
    arrayOf(
        arrayOf("##...........##", ".####.###.####.", "...#########...", "......###......"),
        arrayOf("...............", "####..###..####", ".#####.#.#####.", "...###.#.###..."),
        arrayOf("......###......", "..###########..", ".####.###.####.", "##...........##"),
    )
private val MID =
    arrayOf(
        arrayOf("#.......#", ".##.#.##."),
        arrayOf("###.#.###", ".#######."),
        arrayOf("..#####..", "##.....##"),
    )
private val FAR =
    arrayOf(
        arrayOf("#.#.#"),
        arrayOf(".###."),
        arrayOf("..#.."),
    )

private class Cave(
    seed: Int,
) {
    private val bg = SFrame()
    private val frame = SFrame()
    private val palette: SPalette
    private val lat = SLattice(seed, 91)
    private val sky = BooleanArray(SCELLS)
    private val moon = FloatArray(SCELLS)
    private val star = FloatArray(SCELLS)
    private val water = BooleanArray(SCELLS)
    private val wr = FloatArray(SCELLS)
    private val wg = FloatArray(SCELLS)
    private val wb = FloatArray(SCELLS)
    private val stops = arrayOf(scol("#1a1444"), scol("#4e2468"), scol("#b83f78"), scol("#ff8c55"), scol("#ffd08a"))
    private val tmp = FloatArray(3)
    private val sunX = 136f
    private val sunY = 70f
    private val dark = scol("#07030c")
    private val dusk = scol("#b496d0")
    private val dim = scol("#4a3c64")

    // Bats on flights from the dark of the cave out into the dusk, and sleepers on the roof.
    private val sx = FloatArray(BATS)
    private val sy = FloatArray(BATS)
    private val ex = FloatArray(BATS)
    private val ey = FloatArray(BATS)
    private val ph = FloatArray(BATS)
    private val rounds = IntArray(BATS)
    private val wiggle = FloatArray(BATS)
    private val flapOff = IntArray(BATS)
    private val hangX = FloatArray(HANGERS)
    private val hangY = FloatArray(HANGERS)
    private val hangW = IntArray(HANGERS)

    init {
        val rng = sRng(seed, 91)
        for (k in 0 until BATS) {
            val g = k % 3
            when (g) {
                0 -> {
                    sx[k] = 40f + rng.float() * 36f
                    ex[k] = 150f + rng.float() * 34f
                }

                1 -> {
                    sx[k] = 120f + rng.float() * 36f
                    ex[k] = 28f + rng.float() * 40f
                }

                else -> {
                    sx[k] = 76f + rng.float() * 40f
                    ex[k] = 50f + rng.float() * 100f
                }
            }
            sy[k] = 66f + rng.float() * 24f
            ey[k] = 10f + rng.float() * 44f
            ph[k] = rng.float()
            rounds[k] = 1 + rng.sIntIn(0, 2)
            wiggle[k] = 3f + rng.float() * 7f
            flapOff[k] = rng.sIntIn(0, 4)
        }
        for (k in 0 until HANGERS) {
            hangX[k] = 44f + (k + rng.float() * 0.8f) * (112f / HANGERS)
            hangW[k] = rng.sIntIn(0, 997)
        }
        buildStatic(seed)
        palette = SPalette(buildPalette())
    }

    private fun buildPalette(): List<SCol> =
        sramp(10, scol("#06030c"), scol("#1a1444"), scol("#4e2468"), scol("#b83f78"), scol("#ff8c55")) +
            sramp(8, scol("#ff8c55"), scol("#ffc078"), scol("#ffe8b0"), scol("#fffbe8")) +
            sramp(8, scol("#06030c"), scol("#150d22"), scol("#2a1a3e"), scol("#4a3466"), scol("#7a5a8a")) +
            sramp(7, scol("#1a0c14"), scol("#5a2430"), scol("#c0583a"), scol("#ff9a50")) +
            sramp(8, scol("#050a14"), scol("#0c2030"), scol("#1a4a5a"), scol("#4a8a96"), scol("#a8d4d8")) +
            sramp(5, scol("#a090c0"), scol("#d8c8e8"), scol("#fff8ff"))

    private fun skyGrad(
        f: Float,
        out: FloatArray,
    ) {
        val p = oclampF(f) * (stops.size - 1)
        val i = min(p.toInt(), stops.size - 2)
        val c = stops[i].mix(stops[i + 1], p - i)
        out[0] = c.r
        out[1] = c.g
        out[2] = c.b
    }

    private fun oclampF(v: Float): Float = sclamp01(v)

    /** Distance outside the cave mouth in the mouth's own units: negative inside, 0 on the ragged edge. */
    private fun mouth(
        x: Float,
        y: Float,
    ): Float {
        val dx = (x - CX) / RX
        val dy = (y - CY) / RY
        val d = sqrt(dx * dx + dy * dy)
        val a = atan2(dy, dx)
        val n = lat.fbm(cos(a) * 2.4f + 12f, sin(a) * 2.4f + 12f, 3)
        return d - (1f + 0.26f * (n - 0.5f))
    }

    private fun buildStatic(seed: Int) {
        val stalX = FloatArray(14) { 30f + it * 11.5f + Noise.hash(it, 1, 3, seed) * 6f }
        val stalLen = FloatArray(14) { 9f + Noise.hash(it, 2, 5, seed) * 16f }
        val stalW = FloatArray(14) { 3f + Noise.hash(it, 3, 7, seed) * 3.2f }
        for (y in 0 until SROWS) {
            for (x in 0 until SCOLS) {
                val i = y * SCOLS + x
                val ux = scx(x)
                val uy = scy(y)
                val m = mouth(ux, uy)
                var stal = false
                var stalLit = 0f
                for (s in stalX.indices) {
                    val topY = CY - RY * sqrt(max(0.02f, 1f - ((stalX[s] - CX) / RX).pow(2))) * 1.04f
                    val f = (uy - topY) / stalLen[s]
                    if (f in 0f..1f && kotlin.math.abs(ux - stalX[s]) < stalW[s] * (1f - f)) {
                        stal = true
                        stalLit = f
                    }
                }
                val inMouth = m < 0f && !stal
                if (inMouth) {
                    val hill = hillY(ux)
                    if (uy < hill) {
                        sky[i] = true
                        val sd = sqrt((ux - 62f) * (ux - 62f) + (uy - 20f) * (uy - 20f))
                        val sd2 = sqrt((ux - 65.5f) * (ux - 65.5f) + (uy - 18f) * (uy - 18f))
                        moon[i] = if (sd < 7.4f && sd2 > 6.4f) 1f else 0f
                        if (moon[i] == 0f && Noise.hash(x, y, 9, seed) > 0.985f &&
                            uy < 50f
                        ) {
                            star[i] = 0.4f + Noise.hash(x, y, 11, seed)
                        }
                    } else {
                        val far = hillFar(ux)
                        val depth = uy - hill
                        val rimGlow = exp(-depth / 2.2f) * exp(-kotlin.math.abs(ux - sunX) / 70f)
                        if (uy < far && uy > hill - 1f) {
                            bg.tone(i, 0.16f + 0.5f * rimGlow, 0.08f + 0.2f * rimGlow, 0.22f + 0.1f * rimGlow, 0.1f)
                        } else {
                            val f = lat.fbm(ux * 0.07f, uy * 0.2f, 3)
                            bg.tone(
                                i,
                                0.04f + 0.04f * f + 0.28f * rimGlow,
                                0.02f + 0.02f * f + 0.1f * rimGlow,
                                0.07f + 0.06f * f,
                                0.1f,
                            )
                        }
                    }
                } else {
                    rock(i, ux, uy, if (stal) 0.2f + 0.6f * stalLit else m)
                }
            }
        }
        // The pool on the cave floor mirrors the sky and hills of the mouth.
        for (y in 36 until SROWS) {
            for (x in 0 until SCOLS) {
                val ux = scx(x)
                val uy = scy(y)
                val e = ((ux - 98f) / 80f).pow(2) + ((uy - 104f) / 29f).pow(2)
                if (e >= 1f) continue
                val i = y * SCOLS + x
                water[i] = true
                val sxu = ux + 6f * (lat.at(ux * 0.1f, uy * 0.3f) - 0.5f)
                val ry = 2f * MIRROR - uy
                val sm = mouth(sxu, ry)
                val shade = 0.72f * (1f - e * 0.5f)
                if (sm < 0f && ry > 8f) {
                    val hill = hillY(sxu)
                    if (ry < hill) {
                        skyGrad(ry / 66f, tmp)
                        wr[i] = tmp[0] * 0.55f * shade
                        wg[i] = tmp[1] * 0.55f * shade
                        wb[i] = tmp[2] * 0.62f * shade
                    } else {
                        wr[i] = 0.02f
                        wg[i] = 0.02f
                        wb[i] = 0.05f
                    }
                } else {
                    wr[i] = 0.01f
                    wg[i] = 0.02f
                    wb[i] = 0.04f
                }
            }
        }
    }

    private fun hillY(x: Float): Float = 63f + 11f * lat.at(x * 0.045f, 3.3f)

    private fun hillFar(x: Float): Float = hillY(x) + 3.5f

    /** A rock cell lit by the sky glow: [m] is its distance outside the mouth edge, or nearness to a stalactite tip. */
    private fun rock(
        i: Int,
        ux: Float,
        uy: Float,
        m: Float,
    ) {
        val f = lat.fbm(ux * 0.09f, uy * 0.16f, 4)
        val rim = exp(-max(0f, m) * 5f) * (0.35f + 0.65f * f) * (if (m > 0.9f) 0.35f else 0.62f)
        val under = if (uy < CY) 1f else 0.6f
        bg.tone(
            i,
            0.05f + 0.14f * f + 0.95f * rim * under,
            0.03f + 0.07f * f + 0.42f * rim * under,
            0.07f + 0.12f * f + 0.3f * rim * under,
            0.17f,
        )
    }

    fun draw(
        time: Float,
        grid: Grid,
    ) {
        val t = time
        val p = STAU * t / LOOP
        frame.copyFrom(bg)
        skyAndWater(t, p)
        for (k in 0 until HANGERS) hanger(k, t)
        // Far flights first so the near ones overlap them.
        for (pass in 2 downTo 0) for (k in 0 until BATS) flight(k, t, pass)
        frame.output(grid, palette)
    }

    private fun skyAndWater(
        t: Float,
        p: Float,
    ) {
        val cx = 2.2f * cos(p)
        val cyy = 2.2f * sin(p)
        for (y in 0 until SROWS) {
            for (x in 0 until SCOLS) {
                val i = y * SCOLS + x
                val ux = scx(x)
                val uy = scy(y)
                if (sky[i]) {
                    skyGrad(uy / 66f, tmp)
                    var r = tmp[0]
                    var g = tmp[1]
                    var b = tmp[2]
                    val sd = sqrt((ux - sunX) * (ux - sunX) + (uy - sunY) * (uy - sunY) * 0.8f)
                    val glow = exp(-sd / 38f) * 0.55f
                    r += glow
                    g += glow * 0.62f
                    b += glow * 0.3f
                    // Streaks of cloud lit pink from below, drifting round in the noise.
                    val c =
                        ssmooth(0.52f, 0.78f, lat.fbm(ux * 0.025f + cx, uy * 0.12f + cyy + 20f, 4)) *
                            ssmooth(2f, 14f, uy)
                    r += (1f - r) * 0.45f * c
                    g += (0.5f - g) * 0.4f * c
                    b += (0.55f - b) * 0.3f * c
                    if (moon[i] > 0f) {
                        frame.set(i, 0.98f, 0.94f, 0.82f, 2f)
                        continue
                    }
                    if (star[i] > 0f) {
                        val tw = 0.5f + 0.5f * sin(STAU * (t / LOOP * 4f + star[i]))
                        frame.set(i, 0.9f, 0.9f, 1f, 1f, if (tw > 0.5f) '+' else '.')
                        continue
                    }
                    frame.tone(i, r, g, b, 0.12f)
                } else if (water[i]) {
                    // Ripples run in rings across the pool and glitter where they face the sky.
                    val wave = sin(uy * 0.55f - STAU * 5f * t / LOOP + lat.at(ux * 0.08f, 5f) * 6f)
                    val k = 1f + 0.35f * wave
                    val spark = if (wave > 0.93f) 0.3f else 0f
                    frame.tone(i, wr[i] * k + spark, wg[i] * k + spark * 0.9f, wb[i] * k + spark * 0.7f, 0.1f)
                }
            }
        }
    }

    private fun mask(
        rows: Array<String>,
        cx: Int,
        cy: Int,
        lit: Boolean = false,
    ) {
        val w = rows[0].length
        for (r in rows.indices) {
            for (c in 0 until w) {
                if (rows[r][c] != '#') continue
                val x = cx - w / 2 + c
                val y = cy - rows.size / 2 + r
                if (x < 0 || x >= SCOLS || y < 0 || y >= SROWS) continue
                val i = y * SCOLS + x
                // Against a lit field the bat is a hole in it; against the dark rock it picks up a dusk glow.
                if (!lit && frame.cov[i] > 1.4f && frame.r[i] + frame.g[i] > 0.28f) {
                    frame.put(x, y, dark, 2f, ' ')
                } else {
                    frame.put(x, y, if (lit) dusk else dim, 2f, '▒')
                }
            }
        }
    }

    private fun flight(
        k: Int,
        t: Float,
        pass: Int,
    ) {
        val u = sfract(t / LOOP * rounds[k] + ph[k])
        val cls =
            if (u < 0.3f) {
                0
            } else if (u < 0.64f) {
                1
            } else {
                2
            }
        if (cls != pass) return
        val v = 1f - (1f - u) * (1f - u)
        val x = sx[k] + (ex[k] - sx[k]) * v + wiggle[k] * v * sin(STAU * (2f * u + ph[k]))
        val y = sy[k] + (ey[k] - sy[k]) * v + 4f * sin(STAU * (3f * u + ph[k] * 2f)) * (1f - u)
        val beat = (floor(t * 3f).toInt() + flapOff[k]) and 3
        val frameIdx = if (beat == 3) 1 else beat
        val rows =
            if (cls == 0) {
                NEAR
            } else if (cls == 1) {
                MID
            } else {
                FAR
            }
        mask(rows[frameIdx], x.toInt(), (y / S_ROW_U).toInt())
    }

    /** Sleepers hang from the roof in folded wings and now and then stretch them. */
    private fun hanger(
        k: Int,
        t: Float,
    ) {
        val cycle = floor(t / 2f).toInt() + hangW[k]
        val stretch = (cycle * 2654435761L.toInt() ushr 5) % 7 == 0 && sfract(t / 2f) in 0.2f..0.7f
        val topY = CY - RY * sqrt(max(0.02f, 1f - ((hangX[k] - CX) / RX).pow(2))) * 1.04f
        val row = (topY / S_ROW_U).toInt() + 3 + (hangW[k] % 3)
        if (stretch) {
            mask(arrayOf("#####", ".#.#."), hangX[k].toInt(), row, true)
        } else {
            mask(arrayOf("###", ".#."), hangX[k].toInt(), row, true)
        }
    }
}

/**
 * The mouth of a limestone cave at dusk, drawn from inside: a ragged oval of magenta and orange sky with a crescent
 * moon, stars and streaks of cloud, hills against the glow and stalactites rimmed with its light. Out of the dark
 * below pour dozens of bats on three flights, large and fast near the viewer, small and slow as they reach the sky,
 * each beating its wings in turn, while sleepers hang from the roof and now and then stretch. A pool on the floor
 * ripples with the reflected sunset. The seed shapes the cave edge, the stalactites and the flights.
 */
public fun batCavePiece(seed: Int = 0): AsciiPiece {
    val scene = Cave(seed)
    return asciiPiece(
        name = "bat cave",
        ground = Rgb.fromHex("#06030c"),
        category = "creatures",
        cols = SCOLS,
        rows = SROWS,
        fps = 24,
        still = 5f,
        loop = LOOP,
        note = "bats streaming out of a cave mouth into a dusk sky, with a mirrored pool and sleepers on the roof",
    ) { time, grid -> scene.draw(sLoopTime(time, LOOP), grid) }
}

/**
 * A bat swarm leaving a cave at dusk.
 *
 * @param seed shapes the cave edge, the stalactites and the flights.
 */
@Composable
public fun AsciiBatCave(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A swarm of bats streaming out of a cave mouth into a dusk sky",
) {
    val piece = remember(seed) { batCavePiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
