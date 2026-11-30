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

private const val LOOP = 16f
private const val HORIZON = 17
private const val FLAKES = 90
private const val PUFFS = 22
private const val HUT_X = 70f
private const val HUT_WIN_X = 66f
private const val HUT_WIN_Y = 29f
private const val LANTERN_X = 106f
private const val LANTERN_Y = 42f
private const val HOLE_X = 143f
private const val HOLE_Y = 42f

private class IceFishing(
    seed: Int,
) {
    private val sky = RFrame()
    private val objs = RFrame()
    private val frame = RFrame()
    private val palette: RPalette
    private val stars: RStars
    private val lat = RLattice(seed, 401)
    private val crack = CharArray(RCELLS)
    private val glintX = IntArray(46)
    private val glintY = IntArray(46)
    private val glintP = FloatArray(46)
    private val flakeX = FloatArray(FLAKES)
    private val flakeP = FloatArray(FLAKES)
    private val flakeRate = IntArray(FLAKES)
    private val flakeDrift = FloatArray(FLAKES)
    private val puffX = FloatArray(PUFFS)
    private val puffP = FloatArray(PUFFS)
    private val warm = col("#ffb050")
    private val iceDeep = col("#071a30")
    private val iceLit = col("#2a5a80")
    private val auroraA = col("#2affa0")
    private val auroraB = col("#7a5aff")

    init {
        val rng = rrng(seed, 403)
        for (k in glintX.indices) {
            glintX[k] = rng.int(RCOLS)
            glintY[k] = HORIZON + 2 + rng.int(RROWS - HORIZON - 3)
            glintP[k] = rng.float()
        }
        for (k in 0 until FLAKES) {
            flakeX[k] = rng.float() * RCOLS
            flakeP[k] = rng.float()
            flakeRate[k] = 1 + rng.int(2)
            flakeDrift[k] = (rng.float() - 0.5f) * 10f
        }
        for (k in 0 until PUFFS) {
            puffX[k] = (rng.float() - 0.5f) * 2f
            puffP[k] = rng.float()
        }
        stars = RStars(seed, 405, 120, HORIZON - 3)
        buildSky(rng)
        buildCracks(rng)
        buildObjects()
        palette = RPalette(buildPalette())
    }

    private fun buildPalette(): List<Col> =
        ramp(8, col("#02030a"), col("#080e24"), col("#12204a"), col("#2a4a7a")) +
            ramp(8, col("#041a14"), col("#0a4a38"), col("#20a070"), col("#60ffb8")) +
            ramp(5, col("#1a1040"), col("#3a2a90"), col("#8a6aff")) +
            ramp(10, col("#02060e"), col("#071a30"), col("#12385a"), col("#2a6a90"), col("#7ab8d4"), col("#d0eaf6")) +
            ramp(12, col("#140a06"), col("#4a2410"), col("#a85a1e"), col("#ffa840"), col("#ffe6a0")) +
            ramp(6, col("#0c1018"), col("#1a2430"), col("#2e3c4a"), col("#4a5c6c")) +
            ramp(6, col("#20283a"), col("#4a5a74"), col("#8aa0be"), col("#e8f2ff")) +
            ramp(6, col("#06100e"), col("#0c2018"), col("#143428"), col("#1e4a3a")) +
            ramp(5, col("#3a0a0a"), col("#8a1a1a"), col("#e04a3a")) +
            ramp(6, col("#1a1410"), col("#34281e"), col("#5a4636"), col("#8a6e54")) +
            ramp(5, col("#02060a"), col("#06121c"), col("#0c2030"))

    private fun buildSky(rng: com.jantursky.kascii.core.Rng) {
        for (y in 0 until HORIZON) {
            val k = y / (HORIZON - 1f)
            for (x in 0 until RCOLS) {
                val i = y * RCOLS + x
                sky.tone(i, 0.004f + 0.02f * k * k, 0.01f + 0.05f * k * k, 0.03f + 0.12f * k * k, 0.2f)
            }
        }
        // Far mountains, lit from above.
        val ridge = IntArray(RCOLS)
        for (x in 0 until RCOLS) {
            val h = 6f + 2.4f * sin(x * 0.031f + 1f) + 1.8f * sin(x * 0.073f + 2f) + 3f * lat.fbm(x * 0.02f, 7f, 2)
            ridge[x] = (HORIZON - 1 - h).toInt()
            for (y in ridge[x]..HORIZON) {
                val d = (y - ridge[x]) / 9f
                val snow = smooth(0.4f, 0f, d) * (0.5f + 0.5f * lat.at(x * 0.4f, y * 0.7f))
                val l = 0.3f - 0.18f * d + 0.25f * snow
                sky.set(y * RCOLS + x, l * 0.6f, l * 0.8f, l * 1.2f + 0.03f, 2f, if (snow > 0.5f) '▓' else '█')
            }
        }
        // Pines along the shore, thick at the edges.
        var x = -2
        while (x < RCOLS + 2) {
            val edge = max(exp(-x / 34f), exp(-(RCOLS - x) / 34f))
            if (rng.float() < 0.55f + 0.4f * edge) {
                val h = 3 + rng.int(3) + (7 * edge).toInt()
                pine(x, HORIZON, h)
            }
            x += 2 + rng.int(3)
        }
    }

    private fun pine(
        cx: Int,
        base: Int,
        h: Int,
    ) {
        for (r in 0 until h) {
            val y = base - h + r + 1
            val half = 1 + (r * 0.8f).toInt()
            for (dx in -half..half) {
                val snowy = r in 1..2 && abs(dx) < half - 1
                val c = if (snowy) col("#3a4a5a") else col("#06140e").mix(col("#0e2a20"), abs(dx) / (half + 1f))
                sky.put(cx + dx, y, c, 2f, if (snowy) '▀' else '█')
            }
        }
        sky.put(cx, base + 1, col("#0a0806"), 2f, '│')
    }

    private fun buildCracks(rng: com.jantursky.kascii.core.Rng) {
        // Long cracks running away toward the horizon.
        for (k in 0 until 16) {
            var x = rng.float() * RCOLS
            var y = (RROWS - 1).toFloat()
            val vx = (rng.float() - 0.5f) * 0.9f
            while (y > HORIZON + 2) {
                val i = y.toInt() * RCOLS + x.toInt()
                if (x >= 0f && x < RCOLS) {
                    crack[i] = if (abs(vx) > 0.35f) (if (vx > 0f) '╱' else '╲') else '│'
                }
                y -= 1f
                x += vx * (y - HORIZON) / 8f + (rng.float() - 0.5f) * 1.6f
            }
        }
    }

    private fun buildObjects() {
        val plank = ramp(6, col("#0e0c10"), col("#1c1a24"), col("#2e2c3a"), col("#443e50"))
        val snow = ramp(5, col("#6a7a92"), col("#a8bcd4"), col("#f0f8ff"))
        // The hut: a plank box with a snow-capped pitched roof and a stove pipe.
        for (y in 26..36) {
            for (x in 56..84) {
                val c = plank[(1f + 2f * lat.at(x * 0.7f, y * 0.1f)).toInt().coerceIn(0, 3)]
                objs.put(x, y, c, 2f, if ((x - 56) % 4 == 0) '│' else '█')
            }
        }
        for (r in 0..5) {
            for (x in 55 + r..85 - r) {
                objs.put(
                    x,
                    25 - r,
                    if (r ==
                        5
                    ) {
                        snow[2]
                    } else {
                        snow[1].mix(plank[2], 0.4f + r * 0.05f)
                    },
                    2f,
                    if (r < 5) '█' else '▄',
                )
            }
        }
        for (x in 54..86) objs.put(x, 25, snow[2], 2f, '▄')
        for (y in 18..23) objs.put(81, y, col("#1c2028"), 2f, '█')
        objs.put(81, 17, col("#2e3640"), 2f, '▄')
        objs.put(80, 17, col("#2e3640"), 2f, '▄')
        // A door and a window, lit from inside.
        for (y in 29..36) for (x in 74..79) objs.put(x, y, plank[0], 2f, '█')
        for (y in 28..31) for (x in 63..69) objs.put(x, y, warm, 2f, '█')
        for (y in 28..31) objs.put(66, y, plank[1], 2f, '│')
        objs.put(66, 29, plank[1], 2f, '┼')
        // Snow banked at the foot of the walls.
        for (x in 52..90) objs.put(x, 37, snow[1], 2f, '▀')
        for (x in 55..87) objs.put(x, 36, snow[2].scale(0.8f), 2f, '▄')
        // The fisherman on a bucket.
        val bucket = ramp(4, col("#6a2a0e"), col("#a8501a"), col("#e08a30"))
        for (y in 38..41) for (x in 117..122) objs.put(x, y, bucket[(1 + (x - 117) / 3).coerceIn(0, 2)], 2f, '█')
        for (x in 117..122) objs.put(x, 38, col("#d0d8e0"), 2f, '▄')
        val coat = col("#4a1a26")
        for (y in 31..37) {
            for (x in 117..124) {
                objs.put(
                    x,
                    y,
                    coat.mix(col("#a84a3a"), (x - 117) / 14f),
                    2f,
                    if (x ==
                        117
                    ) {
                        '▌'
                    } else {
                        '█'
                    },
                )
            }
        }
        for (y in 38..41) for (x in 121..128) if (y >= 40 || x >= 125) objs.put(x, y, col("#242c3a"), 2f, '█')
        for (x in 124..128) for (y in 40..42) objs.put(x, y, col("#14181e"), 2f, '█')
        objs.ellipse(121f, 29f, 3.6f, 2f) { a, b -> col("#c89a7c").scale(0.55f + 0.2f * a - 0.1f * b) }
        for (x in 117..124) objs.put(x, 27, col("#3a6a9a"), 2f, if (x % 2 == 0) '▄' else '█')
        for (x in 118..123) objs.put(x, 26, col("#2a4a74"), 2f, '▄')
        objs.put(121, 25, col("#d8e4f0"), 2f, '●')
        for (x in 118..124) objs.put(x, 31, col("#c8d0d8"), 2f, '▀')
        // The lantern on the ice.
        objs.put(LANTERN_X.toInt(), (LANTERN_Y - 2).toInt(), col("#14181e"), 2f, '─')
        for (y in (LANTERN_Y - 1).toInt()..LANTERN_Y.toInt()) {
            for (x in LANTERN_X.toInt() - 1..LANTERN_X.toInt() + 1) objs.put(x, y, warm, 2f, '█')
        }
        objs.put(LANTERN_X.toInt() - 1, (LANTERN_Y - 2).toInt(), col("#14181e"), 2f, '▗')
        // A second hole with a tip-up on its frame.
        for (y in 32..42) objs.put(172, y, col("#3a2a1e"), 2f, '│')
        for (x in 164..180) objs.put(x, 42, col("#2a1e16"), 2f, '─')
        // A fishing bucket and a sled behind the fisherman.
        for (x in 96..106) objs.put(x, 44, col("#2a2018"), 2f, '▀')
        for (x in 94..96) objs.put(x, 43, col("#2a2018"), 2f, '╱')
        for (x in 98..104) objs.put(x, 43, col("#4a3a2c"), 2f, '█')
    }

    private fun lightAt(
        x: Float,
        y: Float,
        flick: Float,
    ): Float {
        val dl = dist(x, y, LANTERN_X, LANTERN_Y - 1f)
        val dw = dist(x, y, HUT_WIN_X + 4f, HUT_WIN_Y + 8f)
        return flick * (0.65f * exp(-(dl * dl) / (21f * 21f)) + 0.3f * exp(-(dw * dw) / (24f * 24f)))
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        val flick = 0.9f + 0.06f * turn(7, u) + 0.04f * turn(11, u, 0.2f)
        frame.copyFrom(sky)
        aurora(u)
        stars.draw(frame, u, 0.9f) { y -> 1f - 0.5f * smooth(5f, 15f, y.toFloat()) }
        ice(u, flick)
        overLit(flick)
        fisherman(u)
        hole(u)
        tipUp(u)
        smoke(u)
        glints(u)
        snowfall(u)
        frame.output(grid, palette)
    }

    private fun aurora(u: Float) {
        for (y in 1 until HORIZON - 5) {
            for (x in 0 until RCOLS) {
                val i = y * RCOLS + x
                val yc = 6.5f + 2.6f * sin(x * 0.045f + RTAU * u) + 1.5f * sin(x * 0.11f - RTAU * 2f * u)
                val rays = 0.55f + 0.45f * sin(x * 0.31f + RTAU * u * 3f + sin(x * 0.07f) * 2f)
                val v = exp(-((y - yc) / (2.2f + 0.8f * sin(x * 0.03f))).let { it * it }) * rays
                if (v < 0.05f) continue
                val mix = smooth(3f, 11f, y.toFloat())
                val c = auroraA.mix(auroraB, mix * 0.7f)
                frame.tone(
                    i,
                    frame.r[i] + c.r * v * 0.8f,
                    frame.g[i] + c.g * v * 0.9f,
                    frame.b[i] + c.b * v * 0.8f,
                    0.9f,
                )
            }
        }
    }

    private fun ice(
        u: Float,
        flick: Float,
    ) {
        for (y in HORIZON + 1 until RROWS) {
            val depth = (y - HORIZON) / (RROWS - HORIZON).toFloat()
            for (x in 0 until RCOLS) {
                val i = y * RCOLS + x
                val l = lightAt(x.toFloat(), y.toFloat(), flick)
                val sheen = 0.7f + 0.3f * lat.at(x * 0.12f, y * 0.4f)
                // The aurora's green on the far ice, fading toward the camera.
                val glow = (1f - depth) * (0.4f + 0.3f * turn(1, u, x * 0.003f)) * 0.5f
                val lw = min(0.75f, l)
                val r = ((iceDeep.r * (1f + depth) + 0.04f * glow) * (1f - lw) + warm.r * lw * 0.75f) * sheen
                val g = ((iceDeep.g * (1.2f + depth) + 0.12f * glow) * (1f - lw) + warm.g * lw * 0.55f) * sheen
                val b = ((iceDeep.b * (1.4f + depth * 0.8f) + 0.08f * glow) * (1f - lw) + warm.b * lw * 0.2f) * sheen
                frame.tone(i, r, g, b, 0.5f)
                val ch = crack[i]
                if (ch != 0.toChar()) {
                    frame.put(x, y, iceLit.scale(0.6f + 0.8f * l).mix(warm, min(0.5f, l)), 1f, ch)
                }
            }
        }
        // The far shore line, and a pale haze where ice meets trees.
        for (x in 0 until RCOLS) frame.put(x, HORIZON + 1, col("#2a4a6a"), 1f, '▄')
    }

    private fun overLit(flick: Float) {
        for (y in 0 until RROWS) {
            for (x in 0 until RCOLS) {
                val i = y * RCOLS + x
                if (objs.cov[i] <= 0f) continue
                val k = lightAt(x.toFloat(), y.toFloat(), flick)
                frame.set(
                    i,
                    objs.r[i] + warm.r * k * 0.3f,
                    objs.g[i] + warm.g * k * 0.2f,
                    objs.b[i] + warm.b * k * 0.06f,
                    objs.cov[i],
                    objs.ch[i],
                )
            }
        }
        // The window blazes, and the lantern's mantle flickers.
        val wob = 0.8f + 0.2f * flick
        for (y in 28..31) {
            for (x in 63..69) {
                if (x != 66 &&
                    frame.cov[y * RCOLS + x] > 1.4f
                ) {
                    frame.put(x, y, warm.scale(wob), 2f, '█')
                }
            }
        }
        frame.glow(LANTERN_X, LANTERN_Y - 0.5f, 7f, warm, 0.4f * flick)
        frame.glow(HUT_WIN_X + 3f, HUT_WIN_Y + 1.5f, 8f, warm, 0.18f * flick)
    }

    private fun fisherman(u: Float) {
        val bite = max(0f, turn(3, u, 0.1f) - 0.55f) * 2.2f
        val tipX = 142f
        val tipY = 25f + 1.8f * bite + 0.4f * turn(2, u)
        // The rod runs from the hands to its tip.
        val steps = 22
        for (s in 0..steps) {
            val p = s / steps.toFloat()
            val sag = (1.4f + 2f * bite) * p * p
            val x = 125f + (tipX - 125f) * p
            val y = 34f + (tipY - 34f) * p + sag
            frame.put(x.toInt(), y.toInt(), col("#c8a070"), 2f, if (p < 0.8f) '╱' else '/')
        }
        // The line falls from the tip to the hole, shivering when a fish bites.
        val lx = tipX + 1f
        val ly = tipY + 1f + 1.4f * bite
        val n = (HOLE_Y - ly).toInt()
        for (k in 0..n) {
            val p = k / max(1f, n.toFloat())
            val x = lx + 0.8f * sin(RTAU * (3f * u + p * 0.8f)) * bite * p + (HOLE_X - lx) * p * 0.12f
            frame.dot(x, ly + k, col("#bcd0e0"), 1f, '│')
        }
        // Breath puffs from the fisherman's face, three a loop.
        for (k in 0 until 4) {
            val p = fract(3f * u + k * 0.25f)
            val a = (1f - p) * smooth(0f, 0.12f, p) * (if (k % 2 == 0) 1f else 0.7f)
            if (a < 0.12f) continue
            val x = 124f + p * 9f + 1.4f * sin(p * 7f + k)
            val y = 29.5f - p * 4.5f
            frame.dot(x, y, col("#a0b4cc").scale(0.5f + a), 1f, if (a > 0.5f) '●' else '•')
        }
    }

    private fun hole(u: Float) {
        val dark = col("#02060a")
        frame.ellipse(HOLE_X, HOLE_Y, 8f, 1.7f) { a, b -> dark.mix(col("#0c2030"), 0.5f + 0.5f * (b + a * 0.3f)) }
        val bite = max(0f, turn(3, u, 0.1f) - 0.55f) * 2.2f
        for (r in 0 until 3) {
            val p = fract(3f * u + r / 3f)
            val rad = 1.5f + 5.5f * p
            val a = (1f - p) * (0.45f + 0.55f * min(1f, bite))
            if (a < 0.15f) continue
            for (s in 0 until 20) {
                val ang = s / 20f * RTAU
                val x = HOLE_X + kotlin.math.cos(ang) * rad
                val y = HOLE_Y + sin(ang) * rad * 0.22f
                frame.dot(x, y, col("#7ab8d4").scale(0.4f + a), 1f, if (abs(kotlin.math.cos(ang)) > 0.6f) '~' else '-')
            }
        }
        // Slush at the rim.
        for (x in (HOLE_X - 9f).toInt()..(HOLE_X + 9f).toInt()) {
            frame.put(
                x,
                HOLE_Y.toInt() + 2,
                col("#8ab0c8"),
                1f,
                '·',
            )
        }
    }

    private fun tipUp(u: Float) {
        // The tip-up's flag drops now and then.
        val up = turn(1, u, 0.35f) > 0.45f
        if (up) {
            for (k in 0..3) frame.put(173 + k, 32 + k / 2, col("#e04a3a"), 2f, '█')
            frame.put(173, 31, col("#e04a3a"), 2f, '▄')
        } else {
            for (k in 0..3) frame.put(173 + k, 36 + k / 2, col("#8a1a1a"), 2f, '▀')
        }
        frame.ellipse(172f, 42f, 5.5f, 1.2f) { a, b -> col("#02060a").mix(col("#0c2030"), 0.5f + 0.5f * b) }
        frame.put(172, 38, col("#bcd0e0"), 1f, '│')
        frame.put(172, 40, col("#bcd0e0"), 1f, '│')
    }

    private fun smoke(u: Float) {
        for (k in 0 until PUFFS) {
            val p = fract(puffP[k] + 2f * u)
            val a = smooth(0f, 0.1f, p) * (1f - p)
            if (a < 0.08f) continue
            val x = 81f + puffX[k] + p * 14f + 2.8f * sin(RTAU * (2f * u + k * 0.37f) + p * 6f)
            val y = 16f - p * 14f
            val g = 0.28f + 0.35f * a
            frame.dot(
                x,
                y,
                Col(g * 0.9f, g, g * 1.15f),
                1f,
                if (a > 0.6f) {
                    '●'
                } else if (a > 0.3f) {
                    '•'
                } else {
                    '·'
                },
            )
        }
    }

    private fun glints(u: Float) {
        for (k in glintX.indices) {
            val v = turn(2 + k % 2, u, glintP[k])
            if (v < 0.7f) continue
            val i = glintY[k] * RCOLS + glintX[k]
            if (frame.cov[i] > 1.4f) continue
            frame.put(glintX[k], glintY[k], col("#d0eaf6").scale(0.6f + 0.5f * v), 1f, if (v > 0.93f) '+' else '·')
        }
    }

    private fun snowfall(u: Float) {
        for (k in 0 until FLAKES) {
            val p = fract(flakeP[k] + flakeRate[k] * u)
            val x = flakeX[k] + flakeDrift[k] * p + 1.3f * sin(RTAU * (2f * u + k * 0.13f))
            val y = p * (RROWS + 2) - 1f
            val xi = ((x % RCOLS) + RCOLS).toInt() % RCOLS
            val yi = y.toInt()
            if (yi < 0 || yi >= RROWS) continue
            val big = flakeRate[k] == 2
            frame.put(xi, yi, col("#e8f2ff").scale(if (big) 0.95f else 0.6f), 1f, if (big) '·' else '.')
        }
    }
}

/**
 * Ice fishing on a frozen lake under an aurora: a fisherman on a bucket jigs a rod over his hole, the line shivering and
 * ripples spreading when a fish bites, a lantern and the lit window of a plank shack pooling warm light on the blue ice,
 * smoke curling from the stove pipe, a tip-up flag dropping at a second hole and snow drifting down past the pines. The
 * seed shapes the trees, the cracks, the stars and the snow. Every motion repeats a whole number of times per loop.
 */
public fun iceFishingNightPiece(seed: Int = 0): AsciiPiece {
    val scene = IceFishing(seed)
    return asciiPiece(
        name = "ice fishing at night",
        ground = Rgb.fromHex("#02030a"),
        category = "scenes",
        cols = RCOLS,
        rows = RROWS,
        fps = 15,
        still = 4f,
        loop = LOOP,
        note = "a fisherman jigging at an ice hole beside a glowing shack under an aurora, snow falling past the pines",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * A fisherman at an ice hole beside a lit shack under an aurora, with falling snow.
 *
 * @param seed shapes the trees, the cracks, the stars and the snow.
 */
@Composable
public fun AsciiIceFishingNight(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A fisherman at an ice hole beside a glowing shack under an aurora, snow falling",
) {
    val piece = remember(seed) { iceFishingNightPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
