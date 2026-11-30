package com.jantursky.kascii.gallery.q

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
import com.jantursky.kascii.gallery.loopTime
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val LOOP = 12f
private const val STREET = 38
private const val VANISH_X = 96f
private const val RAIN = 260
private const val SPLASHES = 46
private const val CENTRE_X = 96f

private class Alley(
    seed: Int,
) {
    private val lat = QLattice(seed, 701)
    private val base = QFrame()
    private val frame = QFrame()
    private val palette: QPalette
    private val pink = col("#ff2a8a")
    private val cyan = col("#2af0ff")
    private val amber = col("#ffb02a")
    private val violet = col("#9a3aff")
    private val lime = col("#8aff4a")
    private val rainCol = col("#7a9ad0")
    private val litWindow = BooleanArray(40 * 12)
    private val rainX = FloatArray(RAIN)
    private val rainPhase = FloatArray(RAIN)
    private val rainRate = IntArray(RAIN)
    private val splashX = IntArray(SPLASHES)
    private val splashY = IntArray(SPLASHES)
    private val splashPhase = FloatArray(SPLASHES)

    private fun leftEdge(y: Int): Float = 46f + y * 0.3f

    private fun rightEdge(y: Int): Float = 146f - y * 0.3f

    init {
        val rng = qrng(seed, 703)
        for (k in litWindow.indices) litWindow[k] = rng.float() < 0.42f
        for (k in 0 until RAIN) {
            rainX[k] = rng.float() * (QCOLS + 20) - 10f
            rainPhase[k] = rng.float()
            rainRate[k] = 3 + rng.int(3)
        }
        for (k in 0 until SPLASHES) {
            splashY[k] = STREET + 1 + rng.int(QROWS - STREET - 2)
            splashX[k] = rng.int(QCOLS)
            splashPhase[k] = rng.float()
        }
        buildSky()
        buildSkyline()
        buildLeftBuilding()
        buildRightBuilding()
        buildStreet()
        palette =
            QPalette(
                ramp(10, col("#0a0420"), col("#2a0e44"), col("#6a1a62"), col("#c0407a")) +
                    ramp(9, col("#04030a"), col("#14142a"), col("#2c2c48"), col("#5c5c80")) +
                    ramp(7, col("#0a0410"), col("#2a1236"), col("#5a2a60")) +
                    tones(pink, 8) +
                    tones(cyan, 8) +
                    tones(amber, 7) +
                    tones(violet, 6) +
                    tones(lime, 4) +
                    ramp(5, col("#0a1024"), rainCol, col("#d8e8ff")) +
                    listOf(col("#c0c8d8"), col("#ffffff"), col("#ff3a3a"), col("#102830"), col("#1c4a50")),
            )
    }

    private fun buildSky() {
        for (y in 0 until QROWS) {
            val c =
                col("#0a0420")
                    .mix(col("#6a1a62"), smooth(0f, 34f, y.toFloat()))
                    .mix(col("#f0609a"), smooth(22f, 37f, y.toFloat()) * 1.0f)
            for (x in 0 until QCOLS) {
                val i = y * QCOLS + x
                base.r[i] = c.r
                base.g[i] = c.g
                base.b[i] = c.b
                base.cov[i] = 2f
            }
        }
    }

    /** A hazy skyline of far towers behind the alley, with a few lit windows each. */
    private fun buildSkyline() {
        val rng = qrng(0, 705)
        var x = 40
        while (x < 156) {
            val w = 6 + rng.int(8)
            val top = 12 + rng.int(14)
            val depth = rng.float()
            val c = col("#10052a").mix(col("#4a1a5a"), 0.05f + 0.2f * depth)
            base.rect(x, top, x + w, STREET) { _, v -> c.mix(col("#8a3a84"), v * 0.35f) }
            for (wy in top + 2 until STREET - 1 step 2) {
                for (wx in x + 1 until x + w step 2) {
                    if (rng.float() < 0.3f) {
                        base.put(
                            wx,
                            wy,
                            amber
                                .mix(pink, rng.float())
                                .scale(0.6f),
                            1f,
                            '·',
                        )
                    }
                }
            }
            x += w + rng.int(4)
        }
        // Haze rolling at the foot of the skyline.
        for (y in 22 until STREET) {
            for (xx in 0 until QCOLS) {
                base
                    .haze(y * QCOLS + xx, col("#a03a84"), 0.14f * smooth(22f, STREET.toFloat(), y.toFloat()))
            }
        }
    }

    private fun buildLeftBuilding() {
        for (y in 0 until STREET) {
            val edge = leftEdge(y).toInt()
            for (x in 0..edge) {
                val grain = lat.at(x * 0.6f, y * 0.3f)
                val k = 0.35f + 0.25f * grain - 0.18f * (x / edge.toFloat())
                base.put(
                    x,
                    y,
                    col("#04030a")
                        .mix(col("#2c2c48"), clamp01(k)),
                    2f,
                    if (x == edge) '▌' else NONE,
                )
            }
        }
        // Window grid in columns of three cells, a fire escape of diagonal stairs, a vent stack.
        for (row in 0 until 10) {
            for (colm in 0 until 4) {
                val wx = 4 + colm * 10
                val wy = 3 + row * 3
                if (wx + 4 > leftEdge(wy) - 3f) continue
                base.rect(wx, wy, wx + 5, wy + 1, 1.5f) { _, _ -> col("#0a0a18") }
            }
        }
        for (k in 0 until 7) {
            base.line(34f + k * 2f, 6f + k * 4f, 40f + k * 2f, 10f + k * 4f, col("#5c5c80"), 1f)
            base.put(34 + k * 2, 6 + k * 4, col("#5c5c80"), 1f, '═')
        }
    }

    private fun buildRightBuilding() {
        for (y in 0 until STREET) {
            val edge = rightEdge(y).toInt()
            for (x in edge until QCOLS) {
                val grain = lat.at(x * 0.5f, y * 0.35f + 20f)
                val k = 0.3f + 0.3f * grain - 0.1f * ((x - edge) / (QCOLS - edge.toFloat()))
                base.put(
                    x,
                    y,
                    col("#04030a")
                        .mix(col("#2c2c48"), clamp01(k)),
                    2f,
                    if (x == edge) '▐' else NONE,
                )
            }
        }
        for (row in 0 until 11) {
            for (colm in 0 until 4) {
                val wx = 151 + colm * 10
                val wy = 2 + row * 3
                if (wx < rightEdge(wy) + 4f || wy > 31) continue
                base.rect(wx, wy, wx + 5, wy + 1, 1.5f) { _, _ -> col("#0a0a18") }
            }
        }
        // The noodle shop at street level: a counter under an awning.
        base.rect(104, 31, 133, 37, 2f) { _, v -> col("#14142a").mix(col("#3a2a2a"), v) }
        base.rect(100, 29, 136, 30, 2f) { _, _ -> col("#7a1a3a") }
        base.rect(106, 34, 131, 35, 2f) { _, _ -> col("#8a5a2a") }
    }

    private fun buildStreet() {
        for (y in STREET until QROWS) {
            val d = (y - STREET) / (QROWS - STREET).toFloat()
            for (x in 0 until QCOLS) {
                val c = col("#0a0a1c").mix(col("#04030a"), d)
                base.put(x, y, c.mix(col("#2a2a50"), 0.12f * lat.at(x * 0.3f, y * 1.1f)), 2f)
            }
        }
        // Kerb and lane marks running to the vanishing point.
        for (k in 0..1) {
            val sx = if (k == 0) 20f else 172f
            for (y in STREET + 1 until QROWS) {
                val p = (y - STREET) / (QROWS - STREET).toFloat()
                val x = VANISH_X + (sx - VANISH_X) * (0.35f + 0.65f * p) * (0.4f + p)
                base.put(x.toInt(), y, col("#5c5c80"), 1f, if (k == 0) '╱' else '╲')
            }
        }
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(base)
        val stutter = fract(u * 3f).let { it in 0.50f..0.55f || it in 0.62f..0.64f }
        hologram(u)
        windows(u)
        signs(u, stutter)
        wires(u)
        steam(u)
        drone(u)
        frame.reflect(
            STREET,
            10,
            pink
                .mix(cyan, 0.5f),
            0.7f,
        ) { x, d -> (2f * sin(x * 0.9f + d * 2f + QTAU * u * 3f)).toInt() }
        splashes(u)
        walker(u)
        rain(u)
        frame.output(grid, palette)
    }

    /** A turning holographic ring above the street: two rings seen edge-on in turn, with a pulsing core. */
    private fun hologram(u: Float) {
        val cx = CENTRE_X
        val cy = 14f
        frame.glow(cx, cy, 16f, cyan, 0.16f + 0.05f * sin(QTAU * u * 4f))
        for (ring in 0 until 2) {
            val a = QTAU * (u * 2f + ring * 0.25f)
            val rx = 11f * abs(cos(a))
            for (k in 0 until 90) {
                if (k % 3 == 2) continue
                val b = QTAU * k / 90f
                val x = cx + cos(b) * max(rx, 0.8f)
                val y = cy + sin(b) * 5f
                val front = if (ring == 0) cos(a) > 0f else sin(a) > 0f
                frame.dot(
                    x,
                    y,
                    cyan
                        .mix(Col(1f, 1f, 1f), if (front) 0.3f else 0f)
                        .scale(if (front) 1f else 0.65f),
                    1f,
                    if (k % 9 < 3) '*' else '+',
                )
            }
        }
        frame.put(cx.toInt(), cy.toInt(), Col(1f, 1f, 1f), 2f, '●')
        for (k in 0 until 5) {
            frame
                .text(
                    (cx - 5f + k * 2f).toInt(),
                    (cy + 8f).toInt(),
                    if (fract(u * 4f + k * 0.2f) <
                        0.5f
                    ) {
                        "·"
                    } else {
                        "-"
                    },
                    cyan.scale(0.8f),
                )
        }
    }

    private fun windows(u: Float) {
        var n = 0
        for (side in 0..1) {
            for (row in 0 until 11) {
                for (colm in 0 until 4) {
                    val lit = litWindow[(n++) % litWindow.size]
                    val wx = if (side == 0) 4 + colm * 10 else 151 + colm * 10
                    val wy = if (side == 0) 3 + row * 3 else 2 + row * 3
                    if (side == 0 && (row >= 10 || wx + 4 > leftEdge(wy) - 3f)) continue
                    if (side == 1 && (wx < rightEdge(wy) + 4f || wy > 31)) continue
                    if (!lit) continue
                    val tint =
                        if ((row + colm + side) % 3 == 0) {
                            cyan
                        } else if ((row + colm) % 3 == 1) {
                            amber
                        } else {
                            pink
                        }
                    val flick = 0.8f + 0.2f * sin(QTAU * (u * (2 + (row + colm) % 4) + n * 0.37f))
                    frame.rect(wx, wy, wx + 5, wy + 1) { _, _ -> tint.scale(0.55f * flick) }
                }
            }
        }
    }

    private fun signs(
        u: Float,
        stutter: Boolean,
    ) {
        // A tall vertical sign on the left building: HOTEL, one letter per row, flickering in bursts.
        val on = if (stutter) 0.25f else 1f
        val word = "HOTEL"
        frame.rect(47, 4, 51, 4 + word.length * 2 + 1, 2f) { _, _ -> col("#1a0a24") }
        for (k in word.indices) frame.put(49, 6 + k * 2, pink.scale(on), 1f, word[k])
        for (y in 4..4 + word.length * 2 + 1) {
            frame.put(47, y, pink.scale(0.9f * on), 1f, '│')
            frame.put(51, y, pink.scale(0.9f * on), 1f, '│')
        }
        frame.glow(49f, 10f, 9f, pink, 0.42f * on)
        // A wide cyan sign on the right building.
        val pulse = 0.82f + 0.18f * sin(QTAU * u * 5f)
        frame.rect(152, 6, 184, 12, 2f) { _, _ -> col("#0a1c24") }
        for (x in 152..184) {
            frame.put(x, 6, cyan.scale(pulse), 1f, '─')
            frame.put(x, 12, cyan.scale(pulse), 1f, '─')
        }
        frame.text(160, 9, "N O O D L E S", cyan.scale(pulse))
        frame.text(166, 10, "24 HRS", amber.scale(0.5f + 0.5f * pulse))
        frame.glow(168f, 9f, 18f, cyan, 0.3f * pulse)
        // Small neon on the shop awning, a chasing string of bulbs.
        for (x in 100..136) {
            val chase = fract(x / 6f - u * 4f)
            frame.put(x, 29, amber.scale(0.4f + 0.6f * (1f - chase)), 1f, if (chase < 0.3f) '●' else '·')
        }
        frame.glow(118f, 34f, 14f, amber, 0.22f)
        frame.glow(118f, 33f, 6f, pink, 0.12f)
        // A green arrow sign hanging low on the left.
        val blink = if (fract(u * 4f) < 0.5f) 1f else 0.25f
        frame.text(32, 30, "EXIT >>", lime.scale(blink))
        frame.glow(36f, 30f, 6f, lime, 0.18f * blink)
    }

    /** Power lines across the alley with hanging lanterns, swaying together with the wind. */
    private fun wires(u: Float) {
        for (w in 0 until 1) {
            val y0 = 5f + w * 4f
            val sway = 0.5f * sin(QTAU * (u + w * 0.3f))
            for (x in 56 until 138) {
                val p = (x - 56f) / 82f
                val y = ropeY(y0, y0 + 2f, 3f + sway, p)
                frame.put(x, y.toInt(), col("#7a7aa8"), 1f, '─')
            }
            for (k in 1..3) {
                val p = k / 4f
                val x = 56 + (82 * p).toInt()
                val y = ropeY(y0, y0 + 2f, 3f + sway, p)
                val c = if ((w + k) % 2 == 0) pink else amber
                frame.put(x, y.toInt() + 1, c, 2f, '●')
                frame.glow(x.toFloat(), y + 1f, 4f, c, 0.3f)
            }
        }
    }

    /** Steam puffing out of a street vent, drifting up and spreading with the noise. */
    private fun steam(u: Float) {
        for (p in 0 until 26) {
            val f = fract(u * 3f + p / 26f)
            val x = 74f + 3f * sin(f * 9f + p) + f * 6f
            val y = 37f - f * 22f
            val dens = (1f - f) * smooth(0f, 0.12f, f)
            val i = y.toInt() * QCOLS + x.toInt()
            if (y < 0f || i < 0 || i >= QCELLS) continue
            frame.haze(i, Col(0.8f, 0.55f, 0.8f), 0.55f * dens)
            frame.haze(i + 1, Col(0.8f, 0.55f, 0.8f), 0.4f * dens)
            frame.haze(i - 1, Col(0.8f, 0.55f, 0.8f), 0.4f * dens)
        }
    }

    /** A patrol drone sweeping the alley once per loop, a searchlight cone feeling along the ground. */
    private fun drone(u: Float) {
        val dx = 36f + 120f * (0.5f - 0.5f * cos(QTAU * u))
        val dy = 9f + 1.2f * sin(QTAU * u * 6f)
        val tx = CENTRE_X + 38f * sin(QTAU * u * 2f)
        for (y in dy.toInt() + 1 until STREET + 6) {
            val p = (y - dy) / (STREET + 6 - dy)
            val cxp = dx + (tx - dx) * p
            val half = 0.8f + 9f * p
            for (x in max(0, (cxp - half).toInt())..min(QCOLS - 1, (cxp + half).toInt())) {
                val k = 1f - abs(x - cxp) / half
                if (k > 0f) frame.light(y * QCOLS + x, Col(0.7f, 0.9f, 1f), 0.16f * k * (1f - 0.4f * p))
            }
        }
        frame.text(dx.toInt() - 3, dy.toInt(), "▄▄███▄▄", col("#c0c8d8"))
        frame.text(dx.toInt() - 4, dy.toInt() - 1, "╲─────╱", col("#5c5c80"))
        frame.put(dx.toInt(), dy.toInt() + 1, if (fract(u * 6f) < 0.5f) col("#ff3a3a") else col("#7a1a1a"), 1f, '●')
        frame.glow(dx, dy + 1f, 3f, col("#ff3a3a"), 0.2f * (if (fract(u * 6f) < 0.5f) 1f else 0.3f))
    }

    /** Raindrops landing in the puddles, each ring opening and fading. */
    private fun splashes(u: Float) {
        for (k in 0 until SPLASHES) {
            val f = fract(u * 4f + splashPhase[k])
            val r = 1f + f * 4f
            val c = rainCol.mix(pink, 0.3f * (k % 3)).scale(1f - f)
            val x = splashX[k]
            val y = splashY[k]
            frame.put((x - r).toInt(), y, c, 1f, '(')
            frame.put((x + r).toInt(), y, c, 1f, ')')
            if (f < 0.3f) frame.put(x, y, c, 1f, '.')
        }
    }

    /** A passer-by under an umbrella, walking from the right along the wet street, once per loop. */
    private fun walker(u: Float) {
        val x = (QCOLS + 14f - u * (QCOLS + 36f)).toInt()
        val y = 39
        val step = fract(u * 18f) < 0.5f
        val coat = col("#1c4a50")
        val canopy = violet.scale(0.8f)
        frame.text(x - 1, y - 7, "▄▄▄▄▄▄▄▄", canopy)
        frame.text(x - 3, y - 6, "▄████████▄", canopy.scale(0.85f))
        frame.text(x - 3, y - 5, "▀▀▀▀▀▀▀▀▀▀", canopy.scale(0.6f))
        frame.put(x + 2, y - 4, col("#c0c8d8"), 1f, '│')
        frame.put(x + 2, y - 3, col("#e8d0b8"), 2f, '●')
        frame.text(x + 1, y - 2, "▄█▄", coat.mix(cyan, 0.15f))
        frame.text(x + 1, y - 1, "███", coat)
        if (step) {
            frame.text(x + 1, y, "╱ ╲", coat.scale(0.7f))
        } else {
            frame.text(x + 1, y, "│ │", coat.scale(0.7f))
        }
        frame.put(x + 1, y + 1, col("#c0c8d8"), 1f, '▄')
        frame.put(x + 3, y + 1, col("#c0c8d8"), 1f, '▄')
    }

    private fun rain(u: Float) {
        for (k in 0 until RAIN) {
            val f = fract(u * rainRate[k] + rainPhase[k])
            val y = f * (QROWS + 6) - 4f
            val x = rainX[k] + y * 0.22f
            if (y < 0f || y >= QROWS - 0.5f) continue
            val xi = x.toInt()
            if (xi < 0 || xi >= QCOLS) continue
            val near = rainRate[k] >= 5
            frame.put(xi, y.toInt(), rainCol.scale(if (near) 1.1f else 0.7f), 1f, if (near) '│' else '╎')
        }
    }
}

/**
 * A cyberpunk alley in the rain. Two towers of lit windows close in on a narrow street that runs back to a hazy skyline
 * with a turning hologram ring, a vertical HOTEL sign flickers in bursts, a noodle shop glows under a chasing string of
 * bulbs, lanterns sway on the wires, steam rises from a vent, a patrol drone feels along the ground with a searchlight
 * and a passer-by crosses under an umbrella. Everything is mirrored in the wet street, where the rain lands in rings.
 * The seed sets which windows are lit and where the rain falls.
 */
public fun cyberpunkAlleyPiece(seed: Int = 0): AsciiPiece {
    val scene = Alley(seed)
    return asciiPiece(
        name = "cyberpunk alley",
        ground = Rgb.fromHex("#05030c"),
        category = "scenes",
        cols = QCOLS,
        rows = QROWS,
        fps = 15,
        still = 3.5f,
        loop = LOOP,
        note = "a neon alley in the rain, a hologram ring, a patrol drone and a walker mirrored in the wet street",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * A neon cyberpunk alley in the rain, with a hologram, a drone searchlight and a walker mirrored in the wet street.
 *
 * @param seed sets which windows are lit and where the rain falls.
 */
@Composable
public fun AsciiCyberpunkAlley(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A neon alley in the rain with a hologram ring and a walker under an umbrella",
) {
    val piece = remember(seed) { cyberpunkAlleyPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
