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
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val LOOP = 12f
private const val WALL_L = 34
private const val WALL_R = 158
private const val EAVE = 20
private const val APEX = 5
private const val FLOOR = 38
private const val MID = 96f
private const val DROPS = 420
private const val RUNNERS = 44
private const val EAVE_DRIPS = 18
private const val RIPPLES = 30
private const val BULBS = 19

private fun roofY(x: Int): Float = EAVE - (EAVE - APEX) * (1f - abs(x - MID) / ((WALL_R - WALL_L) / 2f))

private class Greenhouse(
    seed: Int,
) {
    private val outer = RFrame()
    private val inner = RFrame()
    private val frame = RFrame()
    private val palette: RPalette
    private val lat = RLattice(seed, 601)
    private val dropX = FloatArray(DROPS)
    private val dropP = FloatArray(DROPS)
    private val dropRate = IntArray(DROPS)
    private val dropNear = BooleanArray(DROPS)
    private val runX = FloatArray(RUNNERS)
    private val runP = FloatArray(RUNNERS)
    private val runRate = IntArray(RUNNERS)
    private val dripX = FloatArray(EAVE_DRIPS)
    private val dripP = FloatArray(EAVE_DRIPS)
    private val ripX = FloatArray(RIPPLES)
    private val ripY = FloatArray(RIPPLES)
    private val ripP = FloatArray(RIPPLES)
    private val fernX = IntArray(5)
    private val fernPhase = FloatArray(5)
    private val warm = col("#fff0a8")
    private val leafDark = col("#04140a")
    private val leafMid = col("#1a6a30")
    private val leafLight = col("#6aff8a")

    init {
        val rng = rrng(seed, 603)
        for (k in 0 until DROPS) {
            dropX[k] = rng.float() * RCOLS
            dropP[k] = rng.float()
            dropNear[k] = rng.float() < 0.4f
            dropRate[k] = if (dropNear[k]) 14 + rng.int(4) else 9 + rng.int(4)
        }
        for (k in 0 until RUNNERS) {
            runX[k] = WALL_L + 3f + rng.float() * (WALL_R - WALL_L - 6f)
            runP[k] = rng.float()
            runRate[k] = 1 + rng.int(2)
        }
        for (k in 0 until EAVE_DRIPS) {
            dripX[k] = WALL_L + 2f + rng.float() * (WALL_R - WALL_L - 4f)
            dripP[k] = rng.float()
        }
        for (k in 0 until RIPPLES) {
            ripX[k] = rng.float() * RCOLS
            ripY[k] = FLOOR + 3f + rng.float() * (RROWS - FLOOR - 4f)
            ripP[k] = rng.float()
        }
        for (k in 0 until 5) {
            fernX[k] = 44 + k * 26 + rng.int(8)
            fernPhase[k] = rng.float()
        }
        buildOuter(rng)
        buildInner(rng)
        palette = RPalette(buildPalette())
    }

    private fun buildPalette(): List<Col> =
        ramp(8, col("#02050a"), col("#081420"), col("#10283a"), col("#1c4a5a")) +
            ramp(10, col("#021208"), col("#06240e"), col("#0e4a1c"), col("#1a7a30"), col("#52d070"), col("#a8ffb8")) +
            ramp(12, col("#0a0802"), col("#3a2c08"), col("#8a7414"), col("#d8c43a"), col("#fff0a0")) +
            ramp(8, col("#0a0c14"), col("#1a2230"), col("#34445a"), col("#6a86a0"), col("#c8e0f0")) +
            ramp(6, col("#1a0c06"), col("#3a1c0c"), col("#6a3a1a"), col("#a4582a")) +
            ramp(5, col("#3a0a0a"), col("#8a1a1a"), col("#e04a3a")) +
            ramp(6, col("#04080c"), col("#0a1820"), col("#14303a"), col("#285060")) +
            ramp(5, col("#1a1424"), col("#2e2444"), col("#4a3a68"))

    private fun buildOuter(rng: com.jantursky.kascii.core.Rng) {
        // A dusk sky, teal at the horizon, with low cloud.
        for (y in 0 until FLOOR) {
            val k = y / (FLOOR - 1f)
            for (x in 0 until RCOLS) {
                val cloud = smooth(0.4f, 0.7f, lat.fbm(x * 0.03f, y * 0.14f, 3))
                val r = 0.02f + 0.05f * k + 0.04f * cloud
                val g = 0.05f + 0.11f * k + 0.05f * cloud
                val b = 0.1f + 0.16f * k + 0.06f * cloud
                outer.tone(y * RCOLS + x, r, g, b, 0.22f)
            }
        }
        // Dark trees and hedges behind and beside the glasshouse.
        val canopy = IntArray(RCOLS)
        for (x in 0 until RCOLS) {
            val h =
                14f + 10f * lat.fbm(x * 0.03f, 11f, 3) + 6f * exp(-((x - 12f) / 20f).let { it * it }) +
                    7f * exp(-((x - 182f) / 18f).let { it * it })
            canopy[x] = (FLOOR - h).toInt()
            for (y in canopy[x]..FLOOR) {
                val tex = lat.at(x * 0.5f, y * 0.8f)
                val c = Col(0.02f + 0.03f * tex, 0.05f + 0.07f * tex, 0.04f + 0.04f * tex)
                outer.put(x, y, c, 2f, if (tex > 0.7f) '▓' else '█')
            }
        }
        // A far lamp post with a halo.
        outer.put(8, 28, col("#2a3440"), 2f, '│')
        for (y in 29..FLOOR) outer.put(8, y, col("#1a2430"), 2f, '│')
        outer.put(8, 27, col("#fff0a8"), 2f, '●')
        // Wet flagstones in front of the house.
        for (y in FLOOR + 1 until RROWS) {
            for (x in 0 until RCOLS) {
                val stone = (x / 14 + (y / 3) * 5) % 4
                val seam = x % 14 == 0 || (y - FLOOR) % 3 == 0
                val v = 0.06f + 0.03f * stone + (if (seam) -0.03f else 0f) + 0.03f * lat.at(x * 0.3f, y * 0.7f)
                outer.tone(y * RCOLS + x, v * 0.6f, v * 1.1f, v * 1.3f, 0.2f)
            }
        }
    }

    private fun buildInner(rng: com.jantursky.kascii.core.Rng) {
        // Warm light filling the glass, brightest in the middle.
        for (y in 0 until FLOOR + 1) {
            for (x in WALL_L..WALL_R) {
                if (y < roofY(x) || y > FLOOR) continue
                val d = dist(x + 0.5f, y + 0.5f, MID, 24f)
                val glow = exp(-(d * d) / (62f * 62f))
                val n = 0.9f + 0.2f * lat.at(x * 0.2f, y * 0.4f)
                val r = (0.06f + 0.32f * glow) * n
                val g = (0.1f + 0.4f * glow) * n
                val b = (0.06f + 0.14f * glow) * n
                inner.tone(y * RCOLS + x, r, g, b, 0.5f)
            }
        }
        // Benches with pots and clumps of leaf.
        val wood = ramp(6, col("#1a0c06"), col("#3a1c0c"), col("#6a3a1a"), col("#a4582a"))
        for (side in 0..1) {
            val x0 = if (side == 0) WALL_L + 3 else 112
            val x1 = if (side == 0) 90 else WALL_R - 3
            for (x in x0..x1) {
                for (y in 33..34) inner.put(x, y, wood[2], 2f, if (y == 33) '▀' else '█')
                for (y in 35..FLOOR) if ((x - x0) % 12 < 2) inner.put(x, y, wood[1], 2f, '█')
            }
            var px = x0 + 3
            while (px < x1 - 3) {
                val pot = wood[3]
                for (y in 31..32) for (x in px - 2..px + 2) inner.put(x, y, pot.scale(0.8f + 0.1f * (x - px)), 2f, '█')
                for (x in px - 2..px + 2) inner.put(x, 30, wood[3].scale(1.2f), 2f, '▄')
                clump(
                    px.toFloat(),
                    26f + rng.float() * 2f,
                    3.5f + rng.float() * 2.5f,
                    3f + rng.float() * 1.5f,
                    rng,
                    rng.float() < 0.18f,
                )
                px += 8 + rng.int(3)
            }
        }
        // Tall plants growing from the floor between the benches.
        clump(98f, 31f, 10f, 5f, rng, false)
        for (x in WALL_L + 2..WALL_R - 2) inner.put(x, FLOOR, col("#2a1c10"), 2f, '█')
        // The gardener, a dark shape against the light, standing at the middle bench.
        val coat = col("#0a140c")
        for (y in 26..FLOOR - 1) for (x in 98..104) inner.put(x, y, coat.scale(if (x < 100) 0.9f else 1.1f), 2f, '█')
        for (y in 33..FLOOR - 1) for (x in 99..103) if (x == 101) inner.put(x, y, col("#02060a"), 2f, '│')
        for (x in 98..105) inner.put(x, FLOOR, col("#0a0e0a"), 2f, '▄')
        inner.ellipse(101f, 23.2f, 2.9f, 1.5f) { a, b -> col("#b88a70").scale(0.35f + 0.1f * a - 0.05f * b) }
        for (x in 97..105) inner.put(x, 21, col("#3a3220"), 2f, '▄')
        for (x in 98..104) inner.put(x, 20, col("#3a3220"), 2f, '▄')
        // Rafters and mullions of the glass house, pale against the dark outside.
        val frameC = col("#6a86a0")
        for (x in WALL_L..WALL_R step 12) {
            for (y in max(roofY(x).toInt(), 0)..FLOOR) outer.put(x, y, frameC.scale(0.7f), 2f, '│')
        }
        for (x in WALL_L..WALL_R) {
            outer.put(x, roofY(x).toInt(), frameC, 2f, if (x < MID) '╱' else '╲')
            outer.put(x, 29, frameC.scale(0.55f), 1f, '─')
        }
        for (y in EAVE..FLOOR) {
            outer.put(WALL_L, y, frameC, 2f, '│')
            outer.put(WALL_R, y, frameC, 2f, '│')
        }
        for (x in WALL_L - 1..WALL_R + 1) outer.put(x, FLOOR, col("#34445a"), 2f, '▄')
        for (x in WALL_L..WALL_R) outer.put(x, FLOOR + 1, col("#14202a"), 2f, '▀')
    }

    private fun clump(
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        rng: com.jantursky.kascii.core.Rng,
        fruit: Boolean,
    ) {
        inner.ellipse(cx, cy, rx, ry) { a, b ->
            val n = lat.at((a + cx) * 2.1f, (b + cy) * 1.6f)
            val shade = 0.5f + 0.35f * n - 0.3f * b - 0.1f * a
            leafDark.mix(leafMid, shade.coerceIn(0f, 1f)).mix(leafLight, max(0f, shade - 0.7f) * 1.5f)
        }
        // A scatter of lit leaf tips and, now and then, fruit.
        for (k in 0..(rx * 2).toInt()) {
            val px = cx + (rng.float() * 2f - 1f) * rx * 0.9f
            val py = cy + (rng.float() * 2f - 1f) * ry * 0.8f
            inner.put(
                px.toInt(),
                py.toInt(),
                if (fruit &&
                    k % 3 == 0
                ) {
                    col("#e04a3a")
                } else {
                    leafLight.scale(0.8f)
                },
                2f,
                if (fruit &&
                    k % 3 == 0
                ) {
                    '●'
                } else if (k % 2 == 0) {
                    '╱'
                } else {
                    '╲'
                },
            )
        }
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(outer)
        // Interior shows through the glass.
        for (y in 0..FLOOR) {
            for (x in WALL_L..WALL_R) {
                val i = y * RCOLS + x
                if (inner.cov[i] <= 0f || y < roofY(x)) continue
                frame.set(i, inner.r[i], inner.g[i], inner.b[i], inner.cov[i], inner.ch[i])
            }
        }
        ferns(u)
        hangingBaskets(u)
        gardener(u)
        bulbs(u)
        frameLines()
        reflection(u)
        outsideLamp(u)
        runners(u)
        eaves(u)
        rain(u)
        ripples(u)
        frame.output(grid, palette)
    }

    private fun frameLines() {
        val frameC = col("#6a86a0")
        for (x in WALL_L..WALL_R step 12) {
            for (y in max(roofY(x).toInt(), 0)..FLOOR) {
                frame.put(x, y, frameC.scale(0.7f), 2f, '│')
            }
        }
        for (x in WALL_L..WALL_R) {
            frame.put(x, roofY(x).toInt(), frameC, 2f, if (x < MID) '╱' else '╲')
            frame.put(x, 29, frameC.scale(0.55f), 1f, '─')
        }
        for (y in EAVE..FLOOR) {
            frame.put(WALL_L, y, frameC, 2f, '│')
            frame.put(WALL_R, y, frameC, 2f, '│')
        }
        for (x in WALL_L - 1..WALL_R + 1) frame.put(x, FLOOR, col("#34445a"), 2f, '▄')
    }

    private fun ferns(u: Float) {
        // Fronds that lift and settle in the warm air.
        for (k in 0 until 5) {
            val bx = fernX[k].toFloat()
            val n = 7
            for (f in 0 until n) {
                val base = -2.5f + f * 5f / (n - 1)
                val len = 9f + 3f * sin(f * 1.7f + k)
                val sway = 0.12f * turn(1, u, fernPhase[k] + f * 0.07f)
                for (s in 1..14) {
                    val p = s / 14f
                    val ang = base * 0.35f + sway
                    val x = bx + sin(ang) * len * p * 1.3f * (1f + p) * 0.8f
                    val y = 31f - cos(ang) * len * p * 0.7f + 2.4f * p * p * abs(base)
                    val c = leafMid.mix(leafLight, 0.3f + 0.6f * p)
                    frame.put(
                        x.toInt(),
                        y.toInt(),
                        c,
                        2f,
                        if (base <
                            -0.2f
                        ) {
                            '╱'
                        } else if (base > 0.2f) {
                            '╲'
                        } else if (s % 2 == 0) {
                            '│'
                        } else {
                            '▌'
                        },
                    )
                }
            }
        }
    }

    private fun hangingBaskets(u: Float) {
        for (k in 0 until 4) {
            val bx = 62 + k * 22
            val by = 13 + (k % 2) * 2
            for (y in 5..by) if (roofY(bx).toInt() < y) frame.put(bx, y, col("#8a7a60"), 1f, '│')
            for (x in bx - 3..bx + 3) frame.put(x, by + 1, col("#a4582a"), 2f, if (abs(x - bx) == 3) '▄' else '█')
            for (s in 0..9) {
                val vx = bx + (s - 4.5f) * 0.9f + 0.7f * turn(1, u, k * 0.2f + s * 0.05f) * s / 9f
                for (d in 1..(4 + s % 4)) {
                    frame.put(
                        vx.toInt(),
                        by + 1 + d,
                        leafMid.mix(leafLight, d / 8f),
                        2f,
                        if (d ==
                            4 + s % 4
                        ) {
                            '●'
                        } else {
                            '│'
                        },
                    )
                }
            }
        }
    }

    private fun gardener(u: Float) {
        // The arm lifts the watering can; water pours from its rose in a thin arc to the plants.
        val tilt = 0.55f + 0.1f * turn(2, u)
        val hx = 106f
        val hy = 29f
        frame.segment(103f, 27f, hx, hy, 1.1f) { col("#1c2e20") }
        // The can: a body and a long spout.
        val can = col("#6a7a88")
        for (y in 28..31) for (x in 106..111) frame.put(x, y, can.scale(0.7f + 0.08f * (x - 106)), 2f, '█')
        for (x in 106..111) frame.put(x, 27, can.scale(1.2f), 2f, '▄')
        frame.segment(111f, 30f, 117f, 28.2f - 1.2f * tilt, 0.6f) { can.scale(0.9f) }
        // The stream, drops spaced along a falling arc.
        val sx = 118f
        val sy = 28f - 1.2f * tilt
        for (k in 0 until 14) {
            val p = fract(k / 14f + 6f * u)
            val x = sx + 9f * p
            val y = sy + 9f * p * p * 1.4f + 1.5f * p
            if (y > FLOOR) continue
            frame.dot(x, y, col("#c8e8ff").scale(0.7f + 0.3f * (1f - p)), 1f, if (k % 3 == 0) '•' else '·')
        }
        // A splash where it lands.
        val sp = fract(6f * u)
        frame.dot(127f + 2f * sp, 33f - 1.4f * sin(sp * 3.14159f), col("#c8e8ff"), 1f, '·')
        frame.dot(127f - 2f * sp, 33f - 1.2f * sin(sp * 3.14159f), col("#c8e8ff"), 1f, '·')
    }

    private fun bulbs(u: Float) {
        for (k in 0 until BULBS) {
            val p = k / (BULBS - 1f)
            val x = WALL_L + 3f + p * (WALL_R - WALL_L - 6f)
            val y = 9f + 8f * 4f * p * (1f - p) * 0.55f + 2f * abs(p - 0.5f) * 0f + roofY(x.toInt()) * 0.3f
            val tw = 0.75f + 0.25f * turn(2 + k % 3, u, k * 0.37f)
            frame.put(x.toInt(), y.toInt(), warm.scale(tw), 2f, '●')
            frame.glow(x, y + 0.5f, 4.5f, warm, 0.22f * tw)
            if (k > 0) {
                val px = WALL_L + 3f + (k - 1f) / (BULBS - 1f) * (WALL_R - WALL_L - 6f)
                frame.put(((x + px) / 2f).toInt(), (y - 0.5f).toInt(), col("#4a4630"), 1f, '─')
            }
        }
    }

    private fun reflection(u: Float) {
        // The lit house doubled in the wet stones, broken up by ripples.
        for (y in FLOOR + 2 until RROWS) {
            val d = y - FLOOR
            val sy = FLOOR - 1 - (d * 1.3f).toInt()
            if (sy < 0) continue
            for (x in WALL_L - 4..WALL_R + 4) {
                if (x !in 0 until RCOLS) continue
                val wob = 1.6f * sin(y * 1.7f + RTAU * 3f * u + x * 0.1f) + 0.8f * sin(x * 0.4f - RTAU * 2f * u)
                val sx = (x + wob).toInt().coerceIn(0, RCOLS - 1)
                val j = sy * RCOLS + sx
                val fade = 0.65f * (1f - d / 12f)
                val i = y * RCOLS + x
                if (fade <= 0.05f) continue
                frame.tone(
                    i,
                    frame.r[j] * fade + frame.r[i] * 0.6f,
                    frame.g[j] * fade + frame.g[i] * 0.6f,
                    frame.b[j] * fade + frame.b[i] * 0.6f,
                    0.45f,
                )
            }
        }
    }

    private fun outsideLamp(u: Float) {
        frame.glow(8f, 27f, 9f, warm, 0.3f + 0.05f * turn(3, u))
    }

    private fun runners(u: Float) {
        for (k in 0 until RUNNERS) {
            val p = fract(runP[k] + runRate[k] * u)
            val top = roofY(runX[k].toInt()) + 1f
            val y = top + p * (FLOOR - 1f - top)
            val wiggle = 0.6f * sin(p * 9f + k)
            val x = (runX[k] + wiggle).toInt()
            val a = smooth(0f, 0.06f, p) * smooth(1f, 0.92f, p)
            if (a < 0.2f) continue
            for (tl in 1..4) frame.put(x, (y - tl).toInt(), col("#8ab0c8").scale(0.5f - tl * 0.08f), 1f, '│')
            frame.put(x, y.toInt(), col("#d8f0ff"), 1f, '●')
        }
    }

    private fun eaves(u: Float) {
        for (k in 0 until EAVE_DRIPS) {
            val p = fract(dripP[k] + 2f * u)
            val fall = p * p
            val y = EAVE + 1f + fall * (RROWS - EAVE - 2f)
            frame.dot(dripX[k] + 1f, y, col("#c8e8ff"), 1f, if (p < 0.5f) '•' else '│')
            if (p > 0.1f) frame.dot(dripX[k] + 1f, y - 1.4f, col("#8ab0c8").scale(0.7f), 1f, '│')
        }
        // The gutter's downspout at the left corner runs full.
        for (y in EAVE..FLOOR) {
            val flow = 0.5f + 0.5f * turn(5, u, y * 0.11f)
            frame.put(WALL_L - 2, y, col("#8ab0c8").scale(0.5f + 0.4f * flow), 1f, if (flow > 0.5f) '║' else '│')
        }
    }

    private fun rain(u: Float) {
        for (k in 0 until DROPS) {
            val p = fract(dropP[k] + dropRate[k] * u)
            val slant = if (dropNear[k]) 0.45f else 0.3f
            val y = p * (RROWS + 6) - 3f
            val x = dropX[k] - slant * y * 1.2f
            val xi = (((x % RCOLS) + RCOLS) % RCOLS).toInt()
            val yi = y.toInt()
            if (yi < 0 || yi >= RROWS) continue
            val lit = if (xi in WALL_L..WALL_R && yi in EAVE - 8..FLOOR) 0.2f else 0f
            val c = col("#b8d8f0").scale((if (dropNear[k]) 1f else 0.6f) + lit)
            if (dropNear[k]) {
                frame.put(xi, yi, c, 1f, '╱')
                if (yi > 0) frame.put(xi + 1, yi - 1, c.scale(0.7f), 1f, '╱')
                frame.put(xi + 2, yi - 2, c.scale(0.45f), 1f, '╱')
            } else {
                frame.put(xi, yi, c, 1f, '·')
            }
        }
    }

    private fun ripples(u: Float) {
        for (k in 0 until RIPPLES) {
            val p = fract(ripP[k] + 3f * u)
            val rad = 0.8f + 4.8f * p
            val a = (1f - p) * smooth(0f, 0.08f, p)
            if (a < 0.1f) continue
            val c = col("#a8c8e0").scale(0.3f + 0.7f * a)
            val y = ripY[k].toInt()
            frame.dot(ripX[k] - rad, y.toFloat(), c, 1f, '(')
            frame.dot(ripX[k] + rad, y.toFloat(), c, 1f, ')')
            if (p > 0.45f) {
                frame.dot(ripX[k], y - 0.8f, c.scale(0.6f), 1f, '~')
                frame.dot(ripX[k], y + 1f, c.scale(0.6f), 1f, '~')
            } else {
                frame.dot(ripX[k], y.toFloat(), c, 1f, '·')
            }
        }
    }
}

/**
 * A glasshouse in the rain at dusk: warm light fills the panes and a gardener waters the plants on the benches with a
 * thin arc of water, ferns lift in the warm air, a string of bulbs twinkles under the ridge and hanging baskets sway.
 * Outside, slanted rain falls past the dark trees, drops run down the glass and drip from the eaves, a downspout runs
 * full and the wet flagstones double the lit house in a rippling reflection. The seed shapes the plants, the rain and
 * the clouds. Every motion repeats a whole number of times per loop.
 */
public fun greenhouseRainPiece(seed: Int = 0): AsciiPiece {
    val scene = Greenhouse(seed)
    return asciiPiece(
        name = "greenhouse in rain",
        ground = Rgb.fromHex("#02050a"),
        category = "scenes",
        cols = RCOLS,
        rows = RROWS,
        fps = 20,
        still = 3f,
        loop = LOOP,
        note = "a glowing glasshouse full of plants and a gardener watering them, rain running down the panes outside",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * A lit glasshouse in the rain with a gardener, swaying plants and rippling puddles.
 *
 * @param seed shapes the plants, the rain and the clouds.
 */
@Composable
public fun AsciiGreenhouseRain(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A glowing glasshouse full of plants in the rain, a gardener watering them",
) {
    val piece = remember(seed) { greenhouseRainPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
