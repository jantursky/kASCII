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
private const val FX = 100f
private const val FY = 41f
private const val HORIZON = 20
private const val MOON_X = 150f
private const val MOON_Y = 7f
private const val FLAMES = 170
private const val SPARKS = 54
private const val SHIP_X = 64

private class Bonfire(
    seed: Int,
) {
    private val sky = RFrame()
    private val objs = RFrame()
    private val frame = RFrame()
    private val heat = RHeat()
    private val palette: RPalette
    private val stars: RStars
    private val lat = RLattice(seed, 301)

    private val fXo = FloatArray(FLAMES)
    private val fHeight = FloatArray(FLAMES)
    private val fPhase = FloatArray(FLAMES)
    private val fRate = IntArray(FLAMES)
    private val fSway = FloatArray(FLAMES)
    private val sX = FloatArray(SPARKS)
    private val sH = FloatArray(SPARKS)
    private val sPhase = FloatArray(SPARKS)
    private val sRate = IntArray(SPARKS)
    private val sDrift = FloatArray(SPARKS)
    private val sWob = FloatArray(SPARKS)
    private val frondAngle = FloatArray(9)
    private val frondLen = FloatArray(9)
    private val frondPhase = FloatArray(9)
    private val fireRamp: List<Col>
    private val warm = col("#ff9a38")
    private val moonCol = col("#e8e8d0")
    private val sandNight = col("#161a2a")
    private val seaDeep = col("#05142a")
    private val foam = col("#b8d4e0")

    init {
        val rng = rrng(seed, 303)
        for (k in 0 until FLAMES) {
            fXo[k] = (rng.float() + rng.float() - 1f) * 9.5f
            fHeight[k] = (11f + 15f * exp(-abs(fXo[k]) * 0.18f)) * (0.55f + 0.65f * rng.float())
            fPhase[k] = rng.float()
            fRate[k] = 8 + rng.int(7)
            fSway[k] = rng.float()
        }
        for (k in 0 until SPARKS) {
            sX[k] = (rng.float() - 0.5f) * 10f
            sH[k] = 14f + 22f * rng.float()
            sPhase[k] = rng.float()
            sRate[k] = 1 + rng.int(2)
            sDrift[k] = (rng.float() - 0.35f) * 16f
            sWob[k] = rng.float()
        }
        for (k in 0 until 9) {
            frondAngle[k] = -0.35f + k * 0.5f + 0.15f * rng.float()
            frondLen[k] = 17f + 11f * rng.float()
            frondPhase[k] = rng.float()
        }
        fireRamp =
            ramp(
                14,
                col("#240404"),
                col("#7a1004"),
                col("#d83a08"),
                col("#ff8a18"),
                col("#ffd04a"),
                col("#fff6cc"),
            )
        stars = RStars(seed, 305, 110, HORIZON - 2) { x, y -> abs(x - MOON_X) < 12 && y < 12 }
        buildSky()
        buildObjects()
        palette = RPalette(buildPalette())
    }

    private fun buildPalette(): List<Col> =
        ramp(8, col("#02030a"), col("#080c1e"), col("#101a38"), col("#24385a")) +
            ramp(14, col("#0a0806"), col("#2a1a10"), col("#6a3a18"), col("#b8641e"), col("#f0942e"), col("#ffd070")) +
            fireRamp +
            ramp(8, col("#02070e"), col("#082030"), col("#104050"), col("#2a7080")) +
            ramp(5, col("#2a4050"), col("#7aa0b0"), col("#e8f4f8")) +
            ramp(5, col("#808090"), col("#c8c8b0"), col("#f4f0d8")) +
            ramp(6, col("#020204"), col("#08060a"), col("#120a10"), col("#22121a")) +
            ramp(6, col("#3a1a10"), col("#8a4a30"), col("#d08a60")) +
            ramp(5, col("#020804"), col("#06140c"), col("#0e2a18"), col("#1e4a2a")) +
            ramp(6, col("#14101c"), col("#2a2438"), col("#4a3e5a"), col("#7a6a80")) +
            ramp(6, col("#201010"), col("#4a2018"), col("#7a3a20"), col("#a85a2a"))

    private fun buildSky() {
        for (y in 0 until HORIZON) {
            val k = y / (HORIZON - 1f)
            for (x in 0 until RCOLS) {
                val i = y * RCOLS + x
                val dm = dist(x + 0.5f, y + 0.5f, MOON_X, MOON_Y)
                val halo = exp(-(dm * dm) / (26f * 26f))
                val cloud = smooth(0.52f, 0.78f, lat.fbm(x * 0.03f, y * 0.16f + 4f, 3)) * (0.25f + 0.75f * k)
                val r = 0.004f + 0.016f * k * k + 0.1f * halo * (0.7f + cloud) + 0.05f * cloud
                val g = 0.006f + 0.04f * k * k + 0.12f * halo * (0.7f + cloud) + 0.06f * cloud
                val b = 0.02f + 0.1f * k * k + 0.17f * halo * (0.7f + cloud) + 0.09f * cloud
                sky.tone(i, r, g, b, 0.2f)
            }
        }
        // The moon, with a few maria.
        sky.ellipse(MOON_X, MOON_Y, 6.4f, 2.9f) { a, b ->
            val m = lat.at((a + 3f) * 2.4f, (b + 3f) * 2.4f)
            val shade = 0.82f + 0.18f * (a * 0.5f - b * 0.2f) - 0.28f * smooth(0.55f, 0.75f, m)
            moonCol.scale(shade)
        }
    }

    private fun buildObjects() {
        val wood = ramp(6, col("#1a0c06"), col("#3a1c0c"), col("#6a3a1a"), col("#8a5a2a"))
        // Crossed logs under the fire.
        objs.segment(FX - 12f, FY + 1.5f, FX + 7f, FY - 3f, 1.7f) { e -> wood[(2 + (e * 1.8f)).toInt().coerceIn(0, 5)] }
        objs.segment(FX + 12f, FY + 1.5f, FX - 7f, FY - 3f, 1.7f) { e -> wood[(2 - (e * 1.8f)).toInt().coerceIn(0, 5)] }
        objs.segment(
            FX - 9f,
            FY + 2.2f,
            FX + 9f,
            FY + 2.2f,
            1.6f,
        ) { e -> wood[(1 + (e * 1.2f)).toInt().coerceIn(0, 5)] }
        // A ring of stones.
        val stone = ramp(5, col("#14101c"), col("#2a2438"), col("#4a3e5a"), col("#7a6a80"))
        for (k in 0..8) {
            val a = k / 8f
            val sx = FX - 17f + 34f * a
            val sy = FY + 3f + 1.1f * sin(a * 3.14159f) * 1.6f
            objs.ellipse(
                sx,
                sy,
                3.2f,
                1.2f,
            ) { u, v -> stone[(2f + 1.5f * (-v * 0.6f - u * 0.4f)).toInt().coerceIn(0, 4)] }
        }
        // A palm trunk on the left, curving up and over.
        for (s in 0..60) {
            val p = s / 60f
            val tx = 20f + 9f * p - 4f * p * (1f - p)
            val ty = 38f - 28f * p
            val thick = 2.2f - 0.9f * p
            for (dx in -2..2) {
                if (abs(dx) > thick) continue
                objs.put((tx + dx).toInt(), ty.toInt(), col(if ((s / 3) % 2 == 0) "#1a1008" else "#120a06"), 2f, '█')
            }
        }
        // A second, smaller palm on the right.
        for (s in 0..40) {
            val p = s / 40f
            val tx = 176f - 8f * p + 3f * p * (1f - p)
            val ty = 37f - 20f * p
            objs.put(tx.toInt(), ty.toInt(), col("#120a06"), 2f, '█')
            objs.put(tx.toInt() + 1, ty.toInt(), col("#1a1008"), 2f, '█')
        }
        // An overturned boat dragged up the sand.
        val hull = ramp(6, col("#0e0a08"), col("#201410"), col("#3a2418"), col("#5a3a24"))
        objs.ellipse(162f, 44f, 12f, 3.2f) { a, b ->
            if (b >
                0f
            ) {
                col("#0a0606")
            } else {
                hull[(2f + (-b) * 2f + a * 0.8f).toInt().coerceIn(0, 5)]
            }
        }
        for (x in 150..174) objs.put(x, 44, col("#2a1a10"), 2f, '▀')
        objs.put(163, 38, col("#3a2418"), 2f, '│')
        // Seated and standing figures around the fire.
        sitter(72, 43, 1, col("#3a2a4a"), col("#7a4a38"))
        sitter(128, 43, -1, col("#2a4258"), col("#8a5a40"))
        sitter(48, 46, 1, col("#4a3a28"), col("#6a4030"))
        standing(145f, 46f, col("#5a2a2a"), col("#8a5a40"))
        // A driftwood log to sit on, near the right-hand figure.
        objs.segment(116f, 45.4f, 136f, 45f, 1.5f) { e -> wood[(1 + (e * 1.4f)).toInt().coerceIn(0, 5)] }
    }

    private fun sitter(
        cx: Int,
        by: Int,
        dir: Int,
        cloth: Col,
        skin: Col,
    ) {
        // Legs stretched toward the fire.
        for (y in by - 2..by) {
            for (x in 0..12) {
                objs.put(
                    cx + dir * (2 + x),
                    y,
                    cloth.scale(
                        if (y ==
                            by
                        ) {
                            0.7f
                        } else {
                            0.95f
                        },
                    ),
                    2f,
                    if (y == by) '▄' else '█',
                )
            }
        }
        for (y in by - 7..by - 3) {
            for (x in cx - 3..cx + 3) {
                objs.put(
                    x,
                    y,
                    cloth,
                    2f,
                    if (x ==
                        cx - 3 * dir
                    ) {
                        '▌'
                    } else {
                        '█'
                    },
                )
            }
        }
        for (x in cx - 2..cx + 2) objs.put(x, by - 8, cloth.scale(1.1f), 2f, '▄')
        objs.ellipse(cx + 0.5f * dir, by - 10.2f, 2.9f, 1.6f) { a, b -> skin.scale(0.7f + 0.25f * a * dir - 0.1f * b) }
        // An arm reaching along the knee.
        for (k in 0..7) objs.put(cx + dir * (1 + k), by - 4, cloth.scale(1.3f), 2f, '▄')
    }

    private fun standing(
        cx: Float,
        by: Float,
        cloth: Col,
        skin: Col,
    ) {
        val x = cx.toInt()
        val y = by.toInt()
        for (r in y - 5..y) for (dx in -1..1) objs.put(x + dx, r, cloth.scale(0.7f), 2f, '█')
        for (r in y - 11..y - 5) for (dx in -2..2) objs.put(x + dx, r, cloth, 2f, if (dx == 2) '▐' else '█')
        objs.ellipse(cx, by - 13.3f, 2.1f, 1.2f) { a, b -> skin.scale(0.55f - 0.08f * b + 0.15f * a) }
        // An arm held out toward the fire with a stick.
        for (k in 0..6) objs.put(x - 3 - k, y - 9 - k / 3, cloth.scale(1.2f), 2f, if (k % 2 == 0) '▄' else '▀')
        for (k in 0..9) objs.put(x - 9 - k, y - 11 + k / 2, col("#6a4a2a"), 2f, '╲')
    }

    private fun fireLight(
        x: Float,
        y: Float,
        flick: Float,
    ): Float {
        val d = dist(x, y, FX, FY - 4f)
        return flick * (0.5f * exp(-(d * d) / (30f * 30f)) + 0.5f * exp(-(d * d) / (11f * 11f)))
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        val flick = 0.82f + 0.09f * turn(5, u) + 0.07f * turn(9, u, 0.31f) + 0.04f * turn(13, u, 0.7f)
        frame.copyFrom(sky)
        stars.draw(frame, u, 1f) { y -> 0.5f + 0.5f * y / HORIZON }
        ship(u)
        water(u, flick)
        ground(u, flick)
        overLit(flick)
        palms(u)
        coals(u)
        flames(u)
        sparks(u)
        frame.output(grid, palette)
    }

    private fun ship(u: Float) {
        // A far ship on the horizon, its red lamp blinking.
        val bob = turn(2, u, 0.2f)
        val sx = SHIP_X
        for (k in -3..3) frame.put(sx + k, HORIZON, col("#04060c"), 2f, '▄')
        for (k in -1..1) frame.put(sx + k, HORIZON - 1, col("#04060c"), 2f, '█')
        frame.put(sx, HORIZON - 2, col("#04060c"), 2f, '│')
        if (turn(6, u) > -0.2f) {
            frame.put(sx, HORIZON - 3, col("#ff4a3a"), 2f, '•')
            frame.light((HORIZON - 3) * RCOLS + sx - 1, col("#ff4a3a"), 0.25f)
        }
        frame.put(sx + 2 + (bob * 0.4f).toInt(), HORIZON - 1, col("#ffe9a8"), 1f, '·')
    }

    private fun water(
        u: Float,
        flick: Float,
    ) {
        for (x in 0 until RCOLS) {
            val shore = shoreAt(x, u)
            for (y in HORIZON until shore.toInt() + 1) {
                val i = y * RCOLS + x
                val depth = (y - HORIZON) / (shore - HORIZON).coerceAtLeast(4f)
                val w = sin(x * 0.23f - y * 0.7f + RTAU * 2f * u) * sin(x * 0.07f + y * 1.6f - RTAU * u)
                val crest = smooth(0.35f, 0.8f, w)
                val lightFire = fireLight(x.toFloat(), y.toFloat(), flick) * (0.35f + 0.65f * crest) * 0.55f
                var r = seaDeep.r + 0.015f * depth + 0.03f * crest + warm.r * lightFire
                var g = seaDeep.g + 0.06f * depth + 0.07f * crest + warm.g * lightFire * 0.7f
                var b = seaDeep.b + 0.1f * depth + 0.09f * crest + warm.b * lightFire * 0.35f
                // The moon's road across the water, broken by the swell.
                val mx = MOON_X + 2f * sin(y * 0.9f + RTAU * u)
                val road = exp(-((x - mx) / (2f + depth * 11f)).let { it * it }) * (0.4f + 0.6f * crest)
                r += moonCol.r * road * 0.08f
                g += moonCol.g * road * 0.1f
                b += moonCol.b * road * 0.12f
                frame.tone(i, r, g, b, 0.21f)
                if (road > 0.3f && crest > 0.3f) {
                    frame.put(x, y, moonCol.scale(0.5f + road * 0.6f), 1f, if (road > 0.7f) '═' else '─')
                } else if (crest > 0.78f && frame.cov[i] < 1.4f) {
                    frame.put(x, y, col("#4a7a90").mix(warm, min(0.7f, lightFire * 1.4f)), 1f, '~')
                }
            }
        }
    }

    private fun shoreAt(
        x: Int,
        u: Float,
    ): Float = 33.2f + 1.7f * turn(1, u, x * 0.006f) + 0.9f * turn(2, u, x * 0.013f + 0.3f) + 0.7f * sin(x * 0.045f)

    private fun ground(
        u: Float,
        flick: Float,
    ) {
        for (x in 0 until RCOLS) {
            val shore = shoreAt(x, u)
            for (y in shore.toInt() + 1 until RROWS) {
                val i = y * RCOLS + x
                val k = fireLight(x.toFloat(), y.toFloat(), flick)
                val grain = 0.75f + 0.5f * lat.at(x * 0.45f, y * 1.1f)
                val ripple = 0.88f + 0.12f * sin(x * 0.3f + y * 1.7f)
                val wet = smooth(shore + 3.8f, shore + 0.4f, y.toFloat())
                val gs = grain * ripple * (1f - 0.35f * wet)
                val r = (sandNight.r * 0.9f + warm.r * k * 0.7f * (0.8f + 0.3f * grain)) * gs + 0.03f * wet
                val g = (sandNight.g * 0.9f + warm.g * k * 0.45f * (0.8f + 0.3f * grain)) * gs + 0.05f * wet
                val b = (sandNight.b + warm.b * k * 0.12f) * gs + 0.08f * wet
                frame.tone(i, r, g, b, 0.3f)
            }
            // Foam at the water's edge, a bright line that runs up and drains back.
            val fy = shore.toInt()
            val lace = 0.5f + 0.5f * sin(x * 0.7f + RTAU * 3f * u)
            val k = fireLight(x.toFloat(), fy.toFloat(), flick)
            frame.put(
                x,
                fy,
                foam.mix(warm, min(0.8f, k * 1.2f)).scale(0.7f + 0.3f * lace),
                1f,
                if (lace >
                    0.55f
                ) {
                    '~'
                } else {
                    '-'
                },
            )
            if (lace > 0.7f && fy + 1 < RROWS) frame.put(x, fy + 1, foam.scale(0.5f).mix(warm, k), 1f, '·')
        }
    }

    private fun overLit(flick: Float) {
        for (y in 0 until RROWS) {
            for (x in 0 until RCOLS) {
                val i = y * RCOLS + x
                if (objs.cov[i] <= 0f) continue
                val k = fireLight(x.toFloat(), y.toFloat(), flick)
                // Surfaces facing the fire catch more of it.
                val facing = if (x < FX) 1f else 1f
                frame.set(
                    i,
                    objs.r[i] + warm.r * k * 0.8f * facing,
                    objs.g[i] + warm.g * k * 0.55f,
                    objs.b[i] + warm.b * k * 0.22f,
                    objs.cov[i],
                    objs.ch[i],
                )
            }
        }
    }

    private fun palms(u: Float) {
        val dark = col("#05100a")
        val mid = col("#0c2214")
        fronds(26f, 10.5f, u, dark, mid, 1f, 0)
        fronds(168f, 17.5f, u, dark, mid, -0.75f, 4)
    }

    private fun fronds(
        tx: Float,
        ty: Float,
        u: Float,
        dark: Col,
        mid: Col,
        scale: Float,
        shift: Int,
    ) {
        for (k in 0 until 9) {
            val flip = if (scale < 0f) -1f else 1f
            val ang = frondAngle[k] + 0.07f * turn(1, u, frondPhase[k]) + 0.04f * turn(3, u, frondPhase[k] * 2f)
            val len = frondLen[k] * abs(scale)
            var lastY = -1
            for (s in 0..28) {
                val p = s / 28f
                val x = tx + flip * cos(ang) * len * p * 1.5f
                val y = ty - sin(ang) * len * p * 0.4f + len * 0.22f * p * p
                val xi = x.toInt()
                val yi = y.toInt()
                val c = if (s % 4 < 2) dark else mid
                frame.put(xi, yi, c, 2f, if (yi != lastY) '▄' else '█')
                if (s > 3 && s % 2 == 0) {
                    // Leaflets hanging from the rib.
                    frame.put(xi, yi + 1, dark, 2f, if (flip * (shift - 2 + k) > 0 || s % 4 == 0) '╲' else '╱')
                }
                lastY = yi
            }
        }
    }

    private fun coals(u: Float) {
        for (x in (FX - 10f).toInt()..(FX + 10f).toInt()) {
            for (row in 0..1) {
                val y = FY.toInt() + row + 1
                val p = 0.5f + 0.5f * turn(3, u, x * 0.113f + row * 0.4f)
                val c = col("#ff5a18").mix(col("#ffc060"), p * 0.8f).scale(0.5f + 0.5f * p)
                if (abs(x - FX) < 9f - row * 3f) frame.put(x, y, c, 2f, if (p > 0.6f) '▄' else '▀')
            }
        }
    }

    private fun flames(u: Float) {
        heat.clear()
        for (k in 0 until FLAMES) {
            val p = fract(fPhase[k] + fRate[k] * u)
            val sway = (1.2f + 2.6f * p) * turn(1 + (k % 3), u, fSway[k]) + 1.6f * p * p * turn(2, u, 0.1f)
            val x = FX + fXo[k] * (1f - 0.62f * p) + sway
            val y = FY - 1f - p * fHeight[k]
            val rad = 0.8f + 2.3f * (1f - 0.6f * p)
            val k0 = 0.11f * sqrtPos(1f - p) + 0.012f
            heat.splat(x, y, rad, k0)
        }
        // A bright core hugging the base.
        heat.splat(FX, FY - 1.5f, 5f, 0.05f)
        heat.paint(frame, fireRamp, 0.06f, 0.3f)
    }

    private fun sqrtPos(v: Float): Float = if (v <= 0f) 0f else kotlin.math.sqrt(v)

    private fun sparks(u: Float) {
        for (k in 0 until SPARKS) {
            val p = fract(sPhase[k] + sRate[k] * u)
            val x = FX + sX[k] * (1f - p) + sDrift[k] * p + 2.2f * p * turn(3, u, sWob[k])
            val y = FY - 5f - p * sH[k]
            val a = (1f - p) * smooth(0f, 0.05f, p)
            if (a < 0.1f) continue
            val c = col("#ffe08a").mix(col("#ff5a18"), p).scale(0.5f + 0.7f * a)
            frame.dot(
                x,
                y,
                c,
                1f,
                if (a > 0.7f) {
                    '*'
                } else if (a > 0.4f) {
                    '·'
                } else {
                    '.'
                },
            )
        }
    }
}

/**
 * A beach bonfire at night: flames of rising heat licking over crossed logs and glowing coals, sparks drifting up into
 * the dark, three friends around it and a driftwood log, an overturned boat, palm fronds swaying against the stars and
 * a moon road across the sea where the foam runs up the sand and drains back. The firelight flickers over everything
 * near it. The seed shapes the flames, the sparks and the stars. Every motion repeats a whole number of times per loop.
 */
public fun beachBonfirePiece(seed: Int = 0): AsciiPiece {
    val scene = Bonfire(seed)
    return asciiPiece(
        name = "beach bonfire",
        ground = Rgb.fromHex("#02030a"),
        category = "scenes",
        cols = RCOLS,
        rows = RROWS,
        fps = 15,
        still = 3f,
        loop = LOOP,
        note = "a bonfire on a moonlit beach with sparks, friends, swaying palms and foam running up the sand",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * A bonfire on a moonlit beach with friends around it, sparks, palms and surf.
 *
 * @param seed shapes the flames, the sparks and the stars.
 */
@Composable
public fun AsciiBeachBonfire(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A bonfire on a moonlit beach, sparks rising and surf rolling in",
) {
    val piece = remember(seed) { beachBonfirePiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
