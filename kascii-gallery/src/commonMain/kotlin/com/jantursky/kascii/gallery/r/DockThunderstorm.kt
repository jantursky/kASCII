package com.jantursky.kascii.gallery.r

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
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val LOOP = 14f
private const val HORIZON = 22
private const val DECK = 35
private const val PIER_END = 124
private const val RAIN = 360
private const val SPLASH = 70
private const val LANTERN_X = 112f
private const val LANTERN_Y = 32.5f
private const val WINDOW_X = 147f
private const val WINDOW_Y = 35f

private class Bolt(
    val xs: IntArray,
    val ys: IntArray,
    val glyphs: CharArray,
    val tx: Float,
    val main: Int,
)

private class Dock(
    seed: Int,
) {
    private val objs = RFrame()
    private val dyn = RFrame()
    private val blank = RFrame()
    private val frame = RFrame()
    private val palette: RPalette
    private val clouds = RLattice(seed, 701, 32)
    private val lat = RLattice(seed, 703)
    private val bolts: List<Bolt>
    private val rainX = FloatArray(RAIN)
    private val rainP = FloatArray(RAIN)
    private val rainRate = IntArray(RAIN)
    private val rainNear = BooleanArray(RAIN)
    private val splX = FloatArray(SPLASH)
    private val splY = IntArray(SPLASH)
    private val splP = FloatArray(SPLASH)
    private val warm = col("#ffc060")
    private val bolt = col("#e8f0ff")
    private val flashTint = col("#8aa8ff")

    init {
        val rng = rrng(seed, 705)
        for (k in 0 until RAIN) {
            rainX[k] = rng.float() * RCOLS
            rainP[k] = rng.float()
            rainNear[k] = rng.float() < 0.35f
            rainRate[k] = if (rainNear[k]) 15 + rng.int(4) else 10 + rng.int(4)
        }
        for (k in 0 until SPLASH) {
            splX[k] = rng.float() * RCOLS
            splY[k] = HORIZON + 4 + rng.int(RROWS - HORIZON - 5)
            splP[k] = rng.float()
        }
        bolts = listOf(makeBolt(rng, 36f, 168f), makeBolt(rng, 150f, 26f))
        buildObjects()
        palette = RPalette(buildPalette())
    }

    private fun makeBolt(
        rng: com.jantursky.kascii.core.Rng,
        x0: Float,
        target: Float,
    ): Bolt {
        val xs = ArrayList<Int>()
        val ys = ArrayList<Int>()
        val gs = ArrayList<Char>()

        fun walk(
            sx: Float,
            sy: Int,
            ex: Float,
            ey: Int,
            jitter: Float,
        ) {
            var x = sx
            var y = sy
            while (y < ey) {
                val pull = (ex - x) / max(1f, (ey - y).toFloat())
                val dx = pull * 0.8f + (rng.float() - 0.5f) * jitter
                val g =
                    if (dx > 0.8f) {
                        '╲'
                    } else if (dx < -0.8f) {
                        '╱'
                    } else {
                        '│'
                    }
                xs.add(x.toInt())
                ys.add(y)
                gs.add(g)
                x += dx
                y++
            }
        }
        val endY = HORIZON + 2
        walk(x0, 0, target, endY, 3.2f)
        // Forks off the main stroke.
        var k = 0
        var forks = 0
        val main = xs.size
        while (k < main) {
            if (forks < 3 && ys[k] in 5..14 && rng.float() < 0.12f) {
                forks++
                val dir = if (rng.float() < 0.5f) -1f else 1f
                walk(
                    xs[k].toFloat(),
                    ys[k],
                    xs[k] + dir * (6f + rng.float() * 10f),
                    min(HORIZON, ys[k] + 5 + rng.int(6)),
                    3.4f,
                )
            }
            k++
        }
        return Bolt(xs.toIntArray(), ys.toIntArray(), gs.toCharArray(), target, main)
    }

    private fun buildPalette(): List<Col> =
        ramp(10, col("#02030a"), col("#0a0e1c"), col("#161e34"), col("#2c3a5a"), col("#5a6e9a")) +
            ramp(8, col("#040810"), col("#0a1824"), col("#14303c"), col("#2a5260"), col("#5a8a96")) +
            ramp(6, col("#8aa0b0"), col("#c4d4e0"), col("#f4f8ff")) +
            ramp(10, col("#0a0604"), col("#2a1a10"), col("#5a3a20"), col("#8a5a30"), col("#c08a4a")) +
            ramp(8, col("#2a1a04"), col("#7a5008"), col("#d89a18"), col("#ffd04a"), col("#fff0b0")) +
            ramp(8, col("#0c0e14"), col("#1c2230"), col("#303c50"), col("#506078")) +
            ramp(5, col("#1a0a0a"), col("#4a1a14"), col("#8a3a28")) +
            ramp(6, col("#3a3a14"), col("#8a8a1e"), col("#e0d02a"))

    private fun buildObjects() {
        val wood = ramp(6, col("#0e0a08"), col("#201812"), col("#3a2a1e"), col("#5a4430"))
        val dark = ramp(5, col("#04060a"), col("#0a1018"), col("#141c28"))
        // The deck, its planks and its edge board.
        for (x in 0..PIER_END) {
            for (y in DECK..DECK + 1) {
                val seam = x % 7 == 0
                val c = wood[(2f + 2f * lat.at(x * 0.5f, y * 2.1f)).toInt().coerceIn(0, 4)]
                objs.put(x, y, if (seam) c.scale(0.55f) else c, 2f, if (y == DECK) (if (seam) '│' else '▀') else '█')
            }
            objs.put(x, DECK + 2, wood[1], 2f, '▀')
        }
        // Pilings down into the water, wet and weedy at the foot.
        var px = 6
        while (px < PIER_END) {
            for (y in DECK + 2..DECK + 8) {
                for (dx in 0..2) {
                    objs.put(
                        px + dx,
                        y,
                        wood[
                            if (dx ==
                                0
                            ) {
                                3
                            } else {
                                1
                            },
                        ].scale(if (y > DECK + 5) 0.6f else 1f),
                        2f,
                        '█',
                    )
                }
            }
            px += 13
        }
        // Rail posts and a sagging rope between them.
        var rx = 4
        while (rx <= PIER_END) {
            for (y in DECK - 5 until DECK) objs.put(rx, y, wood[3], 2f, '█')
            objs.put(rx, DECK - 6, wood[3].scale(1.2f), 2f, '▄')
            if (rx > 4) {
                for (x in rx - 23..rx - 1) {
                    val p = (x - (rx - 24)) / 24f
                    objs.put(x, (DECK - 5 + 2.2f * 4f * p * (1f - p)).toInt(), col("#6a5a44"), 1f, '─')
                }
            }
            rx += 24
        }
        // The lantern post at the end of the pier with its arm.
        for (y in DECK - 10 until DECK) objs.put(PIER_END, y, wood[3], 2f, '█')
        for (x in 112..PIER_END) objs.put(x, DECK - 10, wood[3], 2f, '▀')
        // The yellow-coated figure at the rail, back to us, lantern in hand.
        val coat = col("#9a8412")
        for (y in 28..DECK - 1) {
            for (x in 62..68) {
                val c = coat.scale(0.5f + 0.1f * (x - 62) - (if (y > 32) 0.1f else 0f))
                objs.put(x, y, c, 2f, if (x == 62) '▌' else '█')
            }
        }
        objs.ellipse(65f, 25.5f, 3.6f, 2.1f) { a, b -> coat.scale(0.55f + 0.1f * a - 0.12f * b) }
        for (x in 63..67) objs.put(x, 26, col("#0a0806"), 2f, '▀')
        for (y in 31..DECK - 1) for (x in 69..71) objs.put(x, y - (x - 69) / 2, coat.scale(0.55f), 2f, '▄')
        for (y in 30..33) for (x in 71..73) objs.put(x, y, warm, 2f, '█')
        for (x in 71..73) objs.put(x, 29, wood[2], 2f, '▄')
        // The boat's hull, cabin and mast are drawn each frame; here the mooring cleats and a stack of crab pots.
        for (k in 0..2) {
            for (y in DECK - 3 until DECK) {
                for (x in 90 + k * 6..94 + k * 6) {
                    objs.put(x, y, dark[2], 2f, if ((x + y) % 2 == 0) '▒' else '▓')
                }
            }
        }
        for (x in 90..106) objs.put(x, DECK - 3, wood[2], 2f, '▀')
    }

    private fun flashAt(u: Float): Float {
        // Two strokes of lightning per loop, the second a double flicker.
        fun peak(
            c: Float,
            w: Float,
        ): Float {
            var d = abs(u - c)
            if (d > 0.5f) d = 1f - d
            return exp(-(d / w) * (d / w))
        }
        return min(
            1f,
            max(
                max(peak(0.27f, 0.010f), 0.55f * peak(0.30f, 0.008f)),
                max(
                    peak(0.71f, 0.011f),
                    0.6f * peak(0.745f, 0.007f),
                ),
            ) *
                1.1f,
        )
    }

    private fun warmLight(
        x: Float,
        y: Float,
        sway: Float,
    ): Float {
        val dl = dist(x, y, LANTERN_X + 1.5f * sway, LANTERN_Y)
        val dw = dist(x, y, WINDOW_X, WINDOW_Y)
        val dh = dist(x, y, 72f, 31.5f)
        return 0.7f * exp(-(dl * dl) / (17f * 17f)) + 0.4f * exp(-(dw * dw) / (11f * 11f)) +
            0.3f * exp(-(dh * dh) / (9f * 9f))
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        val flash = flashAt(u)
        val sway = turn(3, u)
        sky(u, flash)
        sea(u, flash, sway)
        lighthouse(u)
        bolts(u, flash)
        dyn.copyFrom(blank)
        boat(u, flash, sway)
        shade(objs, flash, sway)
        shade(dyn, flash, sway)
        lantern(sway, u)
        rain(u, flash)
        splashes(u)
        frame.output(grid, palette)
    }

    private fun shade(
        src: RFrame,
        flash: Float,
        sway: Float,
    ) {
        for (y in 0 until RROWS) {
            for (x in 0 until RCOLS) {
                val i = y * RCOLS + x
                if (src.cov[i] <= 0f) continue
                val w = warmLight(x.toFloat(), y.toFloat(), sway)
                val f = flash * (0.7f + 0.3f * (1f - y / 48f))
                frame.set(
                    i,
                    src.r[i] * (0.55f + 1.4f * w + 1.5f * f) + warm.r * w * 0.28f + flashTint.r * f * 0.2f,
                    src.g[i] * (0.55f + 1.1f * w + 1.5f * f) + warm.g * w * 0.16f + flashTint.g * f * 0.2f,
                    src.b[i] * (0.6f + 0.6f * w + 1.6f * f) + flashTint.b * f * 0.26f,
                    src.cov[i],
                    src.ch[i],
                )
            }
        }
    }

    private fun sky(
        u: Float,
        flash: Float,
    ) {
        for (y in 0 until HORIZON) {
            val k = y / (HORIZON - 1f)
            for (x in 0 until RCOLS) {
                val i = y * RCOLS + x
                val c1 = clouds.fbm(x * 0.045f + 32f * u, y * 0.2f, 3)
                val c2 = clouds.fbm(x * 0.09f + 64f * u + 5f, y * 0.35f + 3f, 2)
                val dens = smooth(0.35f, 0.75f, c1 * 0.7f + c2 * 0.3f)
                val hz = smooth(HORIZON - 7f, HORIZON.toFloat(), y.toFloat())
                val r = 0.03f + 0.08f * dens + 0.05f * k * k + 0.06f * hz
                val g = 0.035f + 0.09f * dens + 0.07f * k * k + 0.08f * hz
                val b = 0.065f + 0.14f * dens + 0.09f * k * k + 0.11f * hz
                val f = flash * (0.15f + 0.85f * dens) * (1f - 0.35f * k)
                frame.tone(i, r + flashTint.r * f * 0.85f, g + flashTint.g * f * 0.9f, b + flashTint.b * f, 0.26f)
            }
        }
    }

    private fun sea(
        u: Float,
        flash: Float,
        sway: Float,
    ) {
        for (y in HORIZON until RROWS) {
            val d = (y - HORIZON) / (RROWS - HORIZON - 1f)
            for (x in 0 until RCOLS) {
                val i = y * RCOLS + x
                val big =
                    sin(x * (0.09f + 0.05f * (1f - d)) - y * 1.1f + RTAU * u * 2f) *
                        sin(x * 0.03f + y * 0.8f - RTAU * u)
                val small = sin(x * 0.31f + y * 2.1f - RTAU * u * 3f)
                val crest = smooth(0.35f, 0.85f, big * (0.7f + 0.3f * small))
                val w = warmLight(x.toFloat(), y.toFloat(), sway)
                val f = flash * (0.5f + 0.5f * crest)
                // A trail of lantern light down the water, broken by the swell.
                val trail =
                    exp(-((x - LANTERN_X - 1.5f * sway) / (2.2f + 0.7f * d * 8f)).let { it * it }) *
                        (0.3f + 0.7f * crest) *
                        smooth(HORIZON.toFloat() + 12f, (LANTERN_Y + 3f), y.toFloat())
                val r =
                    0.008f + 0.03f * d + 0.07f * crest + warm.r * (w * 0.25f + trail * 0.35f) + flashTint.r * f * 0.3f
                val g =
                    0.035f + 0.07f * d + 0.1f * crest + warm.g * (w * 0.14f + trail * 0.22f) + flashTint.g * f * 0.35f
                val b = 0.05f + 0.09f * d + 0.12f * crest + warm.b * trail * 0.08f + flashTint.b * f * 0.5f
                frame.tone(i, r, g, b, 0.3f)
                if (crest > 0.78f && frame.cov[i] < 1.4f) {
                    frame.put(
                        x,
                        y,
                        col("#c4d4e0").scale(0.45f + 0.4f * crest + 0.3f * flash),
                        1f,
                        if (crest >
                            0.93f
                        ) {
                            '='
                        } else {
                            '~'
                        },
                    )
                } else if (trail > 0.35f && crest > 0.4f) {
                    frame.put(x, y, warm.scale(0.5f + trail), 1f, '─')
                }
            }
        }
        for (x in 0 until RCOLS) frame.put(x, HORIZON, col("#4a6a84").scale(0.7f + 0.8f * flash), 1f, '─')
        // Foam churning around each piling.
        var px = 6
        while (px < PIER_END) {
            val y = DECK + 8
            for (dx in -2..4) {
                val a = 0.5f + 0.5f * turn(3, u, px * 0.07f + dx * 0.11f)
                frame.put(px + dx, y, col("#c4d4e0").scale(0.4f + 0.5f * a), 1f, if (a > 0.6f) '~' else '-')
            }
            px += 13
        }
    }

    private fun lighthouse(u: Float) {
        // A far lighthouse on the horizon at the left; its beam sweeps past twice a loop.
        val lx = 14
        for (y in HORIZON - 7 until HORIZON) {
            val half = 1 + (y - (HORIZON - 7)) / 4
            for (x in lx - half..lx + half) {
                frame.put(
                    x,
                    y,
                    col("#0a0e18"),
                    2f,
                    if ((y / 2) % 2 == 0 &&
                        abs(x - lx) < half
                    ) {
                        '▒'
                    } else {
                        '█'
                    },
                )
            }
        }
        frame.put(lx, HORIZON - 8, col("#0a0e18"), 2f, '▄')
        val sweep = max(0f, turn(2, u, 0.05f))
        val glow = 0.3f + 0.7f * sweep
        frame.put(lx, HORIZON - 7, col("#ffe8a8").scale(glow), 2f, '●')
        frame.glow(lx.toFloat(), HORIZON - 7f, 5f + 8f * sweep, col("#ffe8a8"), 0.2f + 0.45f * sweep)
        if (sweep > 0.15f) {
            for (s in 1..60) {
                val x = lx + s * 1.5f
                val y = HORIZON - 7f + s * 0.05f
                val a = sweep * (1f - s / 62f) * 0.9f
                if (a > 0.1f) frame.dot(x, y, col("#ffe8a8").scale(0.4f + a * 0.5f), 1f, if (a > 0.5f) '─' else '·')
            }
        }
    }

    private fun bolts(
        u: Float,
        flash: Float,
    ) {
        if (flash < 0.2f) return
        val which = if (u < 0.5f) bolts[0] else bolts[1]
        val c = bolt.scale(0.7f + 0.3f * flash)
        for (k in which.xs.indices) {
            if (k < which.main) {
                frame.put(which.xs[k], which.ys[k], c, 2f, '█')
                frame.put(which.xs[k] + 1, which.ys[k], c.scale(0.8f), 2f, which.glyphs[k])
            } else {
                frame.put(which.xs[k], which.ys[k], c, 2f, which.glyphs[k])
            }
            if (k % 4 == 0) frame.glow(which.xs[k].toFloat(), which.ys[k].toFloat(), 4f, flashTint, 0.18f * flash)
        }
        // Where it strikes the sea.
        frame.glow(which.tx, HORIZON + 1f, 9f, bolt, 0.4f * flash)
        // And its reflection running down the water.
        for (k in 0..14) {
            val y = HORIZON + 2 + k
            val a = (1f - k / 15f) * flash
            frame.dot(
                which.tx + 1.4f * sin(k * 1.3f + u * 30f),
                y.toFloat(),
                bolt.scale(0.5f + 0.4f * a),
                1f,
                if (k % 2 ==
                    0
                ) {
                    '│'
                } else {
                    '·'
                },
            )
        }
    }

    private fun boat(
        u: Float,
        flash: Float,
        sway: Float,
    ) {
        val bob = 1.3f * turn(2, u, 0.15f)
        val roll = turn(2, u, 0.4f)
        val oy = bob.toInt()
        val hull = ramp(5, col("#0a0a0e"), col("#1c2230"), col("#34405a"), col("#566a8a"))
        // The hull, a curved bow on the right and a flat stern, rolling a little with the swell.
        for (x in 132..176) {
            val p = (x - 132) / 44f
            val tilt = ((x - 154) * 0.03f * roll).toInt()
            val top = DECK + 1 - (3.2f * p * p).toInt() + oy + tilt
            val bottom = DECK + 5 - (4f * p * p * p * p).toInt() + oy + tilt
            for (y in top..bottom) {
                dyn.put(
                    x,
                    y,
                    if (y ==
                        top
                    ) {
                        col("#8a3a28")
                    } else {
                        hull[if (y == top + 1) 3 else (1 + y % 2)]
                    },
                    2f,
                    if (y == top) '▄' else '█',
                )
            }
        }
        // Cabin with a warm window, mast and rigging.
        for (y in DECK - 4 + oy..DECK + oy) {
            for (x in 140..152) {
                dyn.put(
                    x,
                    y,
                    hull[2].scale(0.8f),
                    2f,
                    if (x ==
                        140
                    ) {
                        '▌'
                    } else {
                        '█'
                    },
                )
            }
        }
        for (x in 139..153) dyn.put(x, DECK - 5 + oy, hull[3], 2f, '▄')
        for (y in DECK - 3 + oy..DECK - 1 + oy) for (x in 145..149) dyn.put(x, y, warm, 2f, '█')
        dyn.put(147, DECK - 2 + oy, hull[1], 2f, '│')
        for (y in 22 + oy..DECK - 5 + oy) dyn.put(162, y, hull[3], 2f, '│')
        for (k in 0..14) {
            dyn.put(162 - k, DECK - 5 + oy - (14 - k) * 2 / 3 + 0, hull[1], 1f, '╱')
            dyn.put(162 + k, DECK - 5 + oy - (14 - k) * 2 / 3 + 0, hull[1], 1f, '╲')
        }
        dyn.put(162, 21 + oy, col("#fff0c0"), 2f, '●')
        frame.glow(162f, 21f + oy, 5f, warm, 0.25f)
        // The bow line to the pier, going slack and taut.
        val slack = 2f + 1.5f * turn(2, u, 0.1f)
        for (x in PIER_END + 1..134) {
            val p = (x - PIER_END) / 10f
            frame.put(x, (DECK + 1 + slack * 4f * p * (1f - p)).toInt(), col("#8a7a60"), 1f, '─')
        }
        frame.put(PIER_END, DECK + 1, col("#8a7a60"), 2f, '●')
        // The boat's window shines on the water.
        for (k in 1..5) {
            frame.dot(
                WINDOW_X + 0.7f * sin(k * 2f + RTAU * 2f * u),
                DECK + 5f + k,
                warm.scale(0.7f - k * 0.09f),
                1f,
                if (k % 2 == 0) '─' else '·',
            )
        }
        if (flash > 0.3f) frame.glow(147f, DECK - 2f, 10f, warm, 0.1f)
    }

    private fun lantern(
        sway: Float,
        u: Float,
    ) {
        val lx = LANTERN_X + 1.5f * sway
        // A lantern swinging on its chain from the post's arm.
        for (y in DECK - 9..DECK - 6) {
            frame.put(
                (112f + (lx - 112f) * (y - (DECK - 10)) / 4f).toInt(),
                y,
                col("#5a4a38"),
                1f,
                '│',
            )
        }
        for (y in 31..32) {
            for (x in lx.toInt() - 1..lx.toInt() + 1) {
                frame.put(
                    x,
                    y,
                    warm.scale(0.85f + 0.15f * turn(7, u)),
                    2f,
                    '█',
                )
            }
        }
        frame.put(lx.toInt(), 30, col("#2a2018"), 2f, '▄')
        frame.glow(lx, 31.5f, 7f, warm, 0.45f)
    }

    private fun rain(
        u: Float,
        flash: Float,
    ) {
        for (k in 0 until RAIN) {
            val p = fract(rainP[k] + rainRate[k] * u)
            val y = p * (RROWS + 6) - 3f
            val x = rainX[k] - 0.5f * y * (if (rainNear[k]) 1f else 0.7f)
            val xi = (((x % RCOLS) + RCOLS) % RCOLS).toInt()
            val yi = y.toInt()
            if (yi < 0 || yi >= RROWS) continue
            val a = (if (rainNear[k]) 0.9f else 0.55f) + 0.5f * flash
            val c = col("#b0c8e0").scale(min(1.2f, a))
            if (rainNear[k]) {
                frame.put(xi, yi, c, 1f, '╱')
                frame.put(xi + 1, yi - 1, c.scale(0.7f), 1f, '╱')
            } else {
                frame.put(xi, yi, c, 1f, '╱')
            }
        }
    }

    private fun splashes(u: Float) {
        for (k in 0 until SPLASH) {
            val p = fract(splP[k] + 6f * u)
            if (p > 0.5f) continue
            val a = 1f - p * 2f
            val c = col("#c4d4e0").scale(0.4f + 0.5f * a)
            frame.put(splX[k].toInt(), splY[k], c, 1f, if (p < 0.2f) '*' else '·')
            if (p > 0.2f) {
                frame.put(splX[k].toInt() - 1, splY[k], c.scale(0.7f), 1f, '.')
                frame.put(splX[k].toInt() + 1, splY[k], c.scale(0.7f), 1f, '.')
            }
        }
    }
}

/**
 * A wooden dock in a thunderstorm at night: two strokes of lightning a loop (the second a double flicker) fork down
 * from rolling clouds and flash the whole scene white-blue, a far lighthouse beam sweeps past, slanted rain
 * hammers the swell, whitecaps run toward the pier and foam churns round its pilings. A figure in a yellow coat holds a
 * lantern at the rail, a lantern swings from the post at the pier end and a fishing boat rolls on its mooring line
 * with its cabin window shining on the water. The seed shapes the clouds, the bolts and the rain. Every motion
 * repeats a whole number of times per loop.
 */
public fun dockThunderstormPiece(seed: Int = 0): AsciiPiece {
    val scene = Dock(seed)
    return asciiPiece(
        name = "dock in a thunderstorm",
        ground = Rgb.fromHex("#02030a"),
        category = "scenes",
        cols = RCOLS,
        rows = RROWS,
        fps = 20,
        still = 3.7f,
        loop = LOOP,
        note = "a wooden dock and a rolling boat in a night storm with lightning, rain and a sweeping lighthouse beam",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * A dock and a moored boat in a night thunderstorm, with lightning, rain and a lighthouse beam.
 *
 * @param seed shapes the clouds, the bolts and the rain.
 */
@Composable
public fun AsciiDockThunderstorm(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A wooden dock and a moored boat in a night thunderstorm with lightning and rain",
) {
    val piece = remember(seed) { dockThunderstormPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
