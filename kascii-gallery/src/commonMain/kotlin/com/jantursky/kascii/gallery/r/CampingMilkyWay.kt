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
import kotlin.math.sqrt

private const val LOOP = 16f
private const val HORIZON = 31
private const val FX = 104f
private const val FY = 41f
private const val FLAMES = 70
private const val SPARKS = 30
private const val SHOOTERS = 3
private const val BAND_ANGLE = 0.55f

private class Camp(
    seed: Int,
) {
    private val sky = RFrame()
    private val objs = RFrame()
    private val frame = RFrame()
    private val heat = RHeat()
    private val palette: RPalette
    private val stars: RStars
    private val clouds = RLattice(seed, 801, 32)
    private val lat = RLattice(seed, 803)
    private val grain = FloatArray(RCELLS)
    private val fXo = FloatArray(FLAMES)
    private val fHeight = FloatArray(FLAMES)
    private val fPhase = FloatArray(FLAMES)
    private val fRate = IntArray(FLAMES)
    private val sX = FloatArray(SPARKS)
    private val sH = FloatArray(SPARKS)
    private val sPhase = FloatArray(SPARKS)
    private val sDrift = FloatArray(SPARKS)
    private val shootX = FloatArray(SHOOTERS)
    private val shootY = FloatArray(SHOOTERS)
    private val shootAt = FloatArray(SHOOTERS)
    private val shootLen = FloatArray(SHOOTERS)
    private val fireRamp: List<Col>
    private val warm = col("#ffa84a")
    private val bandCool = col("#b8c4ff")
    private val bandWarm = col("#ffd8b0")
    private val bandViolet = col("#8a6aff")

    init {
        val rng = rrng(seed, 805)
        for (k in 0 until FLAMES) {
            fXo[k] = (rng.float() + rng.float() - 1f) * 5.5f
            fHeight[k] = (4f + 5f * exp(-abs(fXo[k]) * 0.3f)) * (0.6f + 0.6f * rng.float())
            fPhase[k] = rng.float()
            fRate[k] = 6 + rng.int(6)
        }
        for (k in 0 until SPARKS) {
            sX[k] = (rng.float() - 0.5f) * 6f
            sH[k] = 8f + 14f * rng.float()
            sPhase[k] = rng.float()
            sDrift[k] = (rng.float() - 0.35f) * 9f
        }
        for (k in 0 until SHOOTERS) {
            shootX[k] = 20f + rng.float() * 150f
            shootY[k] = 2f + rng.float() * 8f
            shootAt[k] = (k + 0.25f + 0.4f * rng.float()) / SHOOTERS
            shootLen[k] = 14f + 10f * rng.float()
        }
        for (i in 0 until RCELLS) grain[i] = lat.at((i % RCOLS) * 0.45f, (i / RCOLS) * 1.1f)
        fireRamp =
            ramp(12, col("#240404"), col("#7a1004"), col("#d83a08"), col("#ff8a18"), col("#ffd04a"), col("#fff6cc"))
        stars = RStars(seed, 807, 240, HORIZON - 1)
        buildObjects()
        palette = RPalette(buildPalette())
    }

    private fun buildPalette(): List<Col> =
        ramp(10, col("#02030a"), col("#080c1e"), col("#141c3c"), col("#2a3868"), col("#566098")) +
            ramp(8, col("#1a1230"), col("#3a2868"), col("#6a58b8"), col("#a898ff")) +
            ramp(8, col("#6a6a90"), col("#a0a8d0"), col("#d8e0ff"), col("#ffffff")) +
            ramp(8, col("#3a2418"), col("#8a6a52"), col("#d8b890"), col("#ffe8d0")) +
            ramp(12, col("#0a0806"), col("#2a1a10"), col("#6a3a18"), col("#b8641e"), col("#f0942e"), col("#ffd070")) +
            fireRamp +
            ramp(6, col("#020408"), col("#060c14"), col("#0c1620"), col("#142230")) +
            ramp(8, col("#08141a"), col("#12303a"), col("#1e5a68"), col("#3a8a98"), col("#70c4cc")) +
            ramp(6, col("#04100a"), col("#08201a"), col("#103428"), col("#1a4a3a")) +
            ramp(5, col("#1a0c06"), col("#3a2010"), col("#6a4020"))

    private fun pine(
        cx: Int,
        base: Int,
        h: Int,
        wide: Float,
    ) {
        for (r in 0 until h) {
            val y = base - h + r + 1
            val tier = (r * 7 / h)
            val local = (r * 7f / h) - tier
            val half = ((0.6f + (tier + 1) * wide * 0.55f) * (0.25f + 0.75f * local) + 0.5f).toInt()
            for (dx in -half..half) {
                val snowy = local < 0.2f && abs(dx) < half - 1 && tier > 0
                val c =
                    if (snowy) {
                        col("#0c1a22")
                    } else {
                        col("#02060a").mix(
                            col("#0c2028"),
                            abs(dx) / (half + 1f) * (0.5f + lat.at(cx * 0.3f + dx * 0.5f, y * 0.9f)),
                        )
                    }
                objs.put(
                    cx + dx,
                    y,
                    c,
                    2f,
                    if (snowy) {
                        '▀'
                    } else if ((dx + y) % 5 == 0) {
                        '▓'
                    } else {
                        '█'
                    },
                )
            }
        }
        for (y in base..base + 1) objs.put(cx, y, col("#0c0806"), 2f, '█')
    }

    private fun buildObjects() {
        // Far mountains, their snow caps lit faintly by the Milky Way.
        for (x in 0 until RCOLS) {
            val h = 3f + 5f * lat.fbm(x * 0.024f, 9f, 3) + 2f * sin(x * 0.05f + 2f)
            val top = (HORIZON - h).toInt()
            for (y in top until HORIZON + 1) {
                val d = (y - top) / 5f
                val snow = smooth(0.5f, 0f, d) * (0.5f + 0.5f * lat.at(x * 0.5f, y * 0.8f))
                val l = 0.1f + 0.14f * snow
                objs.set(y * RCOLS + x, l * 0.8f, l, l * 1.5f + 0.02f, 2f, if (snow > 0.5f) '▓' else '█')
            }
        }
        // A far tree line.
        var tx = 0
        while (tx < RCOLS) {
            val h = 3 + (tx * 7 + 3) % 4
            for (r in 0 until h) {
                for (dx in -(r / 2)..r / 2) {
                    objs.put(
                        tx + dx,
                        HORIZON - h + r + 1,
                        col("#030a0a"),
                        2f,
                        '█',
                    )
                }
            }
            tx += 3 + (tx * 5) % 3
        }
        // The tent: a dome of panels with a lit doorway.
        val fabric = ramp(6, col("#0a1e24"), col("#12343e"), col("#1e5a68"), col("#2c808c"))
        for (y in 30..41) {
            val half = ((y - 30) * 1.5f + 0.7f)
            for (x in (63 - half).toInt()..(63 + half).toInt()) {
                val panel = abs(x - 63) / (half + 1f)
                objs.put(
                    x,
                    y,
                    fabric[
                        (
                            1f + 3f * (
                                0.3f + 0.5f * panel + 0.25f *
                                    lat.at(
                                        x * 0.3f,
                                        y * 0.4f,
                                    )
                            )
                        ).toInt().coerceIn(0, 5),
                    ],
                    2f,
                    if ((
                            x +
                                y
                        ) %
                        7 ==
                        0
                    ) {
                        '▓'
                    } else {
                        '█'
                    },
                )
            }
        }
        for (y in 30..41) {
            val half = ((y - 30) * 1.5f + 0.7f)
            objs.put((63 - half).toInt(), y, fabric[5], 2f, '╱')
            objs.put((63 + half).toInt(), y, fabric[1], 2f, '╲')
        }
        objs.put(63, 29, col("#6a808a"), 2f, '│')
        for (y in 34..41) {
            val half = (y - 33) * 0.9f
            for (x in (63 - half).toInt()..(63 + half).toInt()) objs.put(x, y, col("#ffb860"), 2f, '█')
        }
        // Guy lines to pegs.
        for (k in 0..7) {
            objs.put(46 - k, 36 + k / 2, col("#3a4a54"), 1f, '─')
            objs.put(80 + k, 36 + k / 2, col("#3a4a54"), 1f, '─')
        }
        // Foreground pines framing the sky, thick on both sides.
        pine(20, 44, 36, 1.7f)
        pine(7, 46, 28, 1.4f)
        pine(36, 42, 20, 1.2f)
        pine(172, 44, 32, 1.6f)
        pine(187, 46, 26, 1.4f)
        pine(158, 42, 18, 1.1f)
        // Logs and the stone ring of the fire pit.
        val wood = ramp(5, col("#120a06"), col("#2a1a10"), col("#4a3020"), col("#6a4a30"))
        objs.segment(82f, 44.2f, 98f, 43.4f, 1.6f) { e -> wood[(2 + (e * 1.4f)).toInt().coerceIn(0, 4)] }
        objs.segment(112f, 43.4f, 128f, 44.2f, 1.6f) { e -> wood[(2 + (e * 1.4f)).toInt().coerceIn(0, 4)] }
        val stone = ramp(5, col("#14181e"), col("#262e38"), col("#44505e"), col("#6a7684"))
        for (k in 0..6) {
            val a = k / 6f
            objs.ellipse(FX - 11f + 22f * a, FY + 2.4f + 1.4f * sin(a * 3.14159f), 2.8f, 1.1f) { u, v ->
                stone[
                    (
                        2f +
                            1.5f * (-v * 0.6f - u * 0.4f)
                    ).toInt().coerceIn(0, 4),
                ]
            }
        }
        // Two campers on the logs, one with a mug.
        camper(90, 44, 1, col("#5a3a2a"), col("#c89a7c"))
        camper(120, 44, -1, col("#2a3a5a"), col("#b88a70"))
        // A telescope on a tripod at the right, aimed into the band.
        for (k in 0..9) {
            objs.put(146 - k / 3, 36 + k, col("#44505e"), 2f, '╱')
            objs.put(146 + k / 3, 36 + k, col("#44505e"), 2f, '╲')
            objs.put(146, 36 + k / 2, col("#44505e"), 2f, '│')
        }
        objs.segment(146f, 34.5f, 136f, 27.5f, 0.9f) { e -> col("#5a6674").scale(1f + 0.2f * e) }
        objs.segment(137f, 28f, 134f, 25.8f, 1.3f) { e -> col("#7a8694").scale(1f + 0.15f * e) }
    }

    private fun camper(
        cx: Int,
        by: Int,
        dir: Int,
        cloth: Col,
        skin: Col,
    ) {
        for (y in by - 6..by - 2) {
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
        for (x in cx - 2..cx + 2) objs.put(x, by - 7, cloth.scale(1.1f), 2f, '▄')
        objs.ellipse(cx + 0.5f * dir, by - 9.1f, 2.8f, 1.5f) { a, b -> skin.scale(0.6f + 0.25f * a * dir - 0.1f * b) }
        for (x in cx - 3..cx + 3) objs.put(x, by - 10, col("#1a1a22"), 2f, '▄')
        for (y in by - 2..by - 1) {
            for (x in 2..9) {
                objs.put(
                    cx + dir * x,
                    y,
                    cloth.scale(0.85f),
                    2f,
                    if (y ==
                        by - 1
                    ) {
                        '▄'
                    } else {
                        '█'
                    },
                )
            }
        }
    }

    private fun lightAt(
        x: Float,
        y: Float,
        flick: Float,
    ): Float {
        val df = dist(x, y, FX, FY - 3f)
        val dt = dist(x, y, 63f, 38f)
        return flick * (0.5f * exp(-(df * df) / (26f * 26f)) + 0.45f * exp(-(df * df) / (9f * 9f))) +
            0.22f * exp(-(dt * dt) / (13f * 13f))
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        val flick = 0.82f + 0.1f * turn(5, u) + 0.06f * turn(8, u, 0.3f)
        milkyWay(u)
        stars.draw(frame, u, 1.15f) { y -> 0.55f + 0.45f * (1f - y / HORIZON.toFloat()) }
        shooting(u)
        satellite(u)
        ground(u, flick)
        overLit(flick, u)
        camperArm(u)
        fire(u, flick)
        sparks(u)
        frame.output(grid, palette)
    }

    private fun milkyWay(u: Float) {
        val sa = sin(BAND_ANGLE)
        val ca = cos(BAND_ANGLE)
        for (y in 0 until HORIZON) {
            val k = y / (HORIZON - 1f)
            for (x in 0 until RCOLS) {
                val i = y * RCOLS + x
                val dx = x - 110f
                val dy = (y - 10f) * ROW_U
                val across = dx * sa + dy * ca
                val along = dx * ca - dy * sa
                val width = 21f + 7f * exp(-((along - 20f) / 50f).let { it * it })
                val core = exp(-(across / width).let { it * it })
                val bulge = exp(-(((along - 28f) / 36f).let { it * it } + (across / 15f).let { it * it }))
                // Dust lanes drift slowly along the band, a whole texture period per loop.
                val lane = smooth(0.52f, 0.72f, clouds.fbm(along * 0.035f + 32f * u, across * 0.07f, 3))
                val mist = 0.75f + 0.5f * clouds.fbm(along * 0.09f + 64f * u, across * 0.12f + 5f, 2)
                val v = core * (1f - 0.7f * lane * core) * mist
                val star = if (lat.at(x * 0.93f, y * 1.4f) > 0.86f) 0.18f * core else 0f
                val warmMix = bulge * 0.6f
                val fringe = smooth(0.25f, 0.8f, 1f - core) * core
                val r = 0.006f + 0.05f * k * k + 0.36f * v * (0.85f + 0.3f * warmMix) + 0.1f * fringe * v + star
                val g = 0.01f + 0.1f * k * k + 0.36f * v * (0.9f + 0.2f * warmMix) + star
                val b = 0.03f + 0.24f * k * k + 0.46f * v + 0.15f * fringe * v + star
                val gl = smooth(21f, 31f, y.toFloat())
                frame.tone(i, r + 0.03f * gl, g + 0.1f * gl, b + 0.14f * gl, 0.62f - 0.5f * gl)
            }
        }
    }

    private fun shooting(u: Float) {
        for (k in 0 until SHOOTERS) {
            var p = u - shootAt[k]
            if (p < 0f) p += 1f
            val life = 0.045f
            if (p > life) continue
            val q = p / life
            val head = q * shootLen[k]
            val hx = shootX[k] - head * 1.6f
            val hy = shootY[k] + head * 0.42f
            for (s in 0..12) {
                val back = s * 0.9f
                val tx = hx + back * 1.6f
                val ty = hy - back * 0.42f
                val a = (1f - s / 13f) * (1f - q * 0.6f)
                frame.dot(
                    tx,
                    ty,
                    col("#d8e8ff").scale(0.35f + 0.7f * a),
                    1f,
                    if (s ==
                        0
                    ) {
                        '*'
                    } else if (s < 4) {
                        '─'
                    } else {
                        '·'
                    },
                )
            }
        }
    }

    private fun satellite(u: Float) {
        val x = u * (RCOLS + 12f) - 6f
        val y = 4f + 0.07f * x + 0.6f * turn(1, u)
        frame.dot(x, y, col("#fff8d8"), 1f, '·')
        frame.dot(x - 1f, y, col("#fff8d8").scale(0.5f), 1f, '.')
    }

    private fun ground(
        u: Float,
        flick: Float,
    ) {
        for (y in HORIZON + 1 until RROWS) {
            val d = (y - HORIZON) / (RROWS - HORIZON - 1f)
            for (x in 0 until RCOLS) {
                val i = y * RCOLS + x
                val k = lightAt(x.toFloat(), y.toFloat(), flick)
                val gr = grain[i]
                val blade = 0.8f + 0.4f * lat.at(x * 0.7f, y * 0.5f + 20f)
                val sky = 0.05f * (1f - d)
                val r = (0.03f + sky * 0.8f) * blade + warm.r * k * 0.55f * (0.7f + 0.4f * gr)
                val g = (0.05f + sky) * blade + warm.g * k * 0.36f * (0.7f + 0.4f * gr)
                val b = (0.07f + sky * 1.4f) * blade + warm.b * k * 0.1f
                frame.tone(i, r, g, b, 0.3f)
            }
        }
    }

    private fun overLit(
        flick: Float,
        u: Float,
    ) {
        val doorFlick = 0.85f + 0.15f * turn(3, u, 0.2f)
        for (y in 0 until RROWS) {
            for (x in 0 until RCOLS) {
                val i = y * RCOLS + x
                if (objs.cov[i] <= 0f) continue
                val k = lightAt(x.toFloat(), y.toFloat(), flick) * (if (y <= HORIZON) 0.12f else 1f)
                var r = objs.r[i] * (0.5f + 1.4f * k) + warm.r * k * 0.28f
                var g = objs.g[i] * (0.5f + 1.2f * k) + warm.g * k * 0.15f
                var b = objs.b[i] * (0.55f + 0.7f * k) + warm.b * k * 0.04f
                // The doorway is lit from inside and flickers a little.
                if (objs.r[i] > 0.95f && objs.g[i] > 0.65f) {
                    r = objs.r[i] * doorFlick
                    g = objs.g[i] * doorFlick
                    b = objs.b[i] * doorFlick
                }
                frame.set(i, r, g, b, objs.cov[i], objs.ch[i])
            }
        }
        frame.glow(63f, 38f, 9f, warm, 0.16f * doorFlick)
    }

    private fun camperArm(u: Float) {
        // The left camper lifts a mug to drink once a loop, the right one pokes the fire with a stick.
        val lift = smooth(0.05f, 0.18f, fract(u * 2f)) * smooth(0.5f, 0.35f, fract(u * 2f))
        val ax = 93f + 4f * lift
        val ay = 40f - 3.2f * lift
        frame.segment(92f, 40.5f, ax, ay, 0.9f) { col("#5a3a2a").scale(1.3f) }
        frame.put(ax.toInt() + 1, ay.toInt(), col("#d8d0c0"), 2f, '▌')
        if (lift > 0.5f) frame.dot(ax + 1f, ay - 1.4f, col("#d8d0c0").scale(0.6f), 1f, '·')
        val poke = 0.5f + 0.5f * turn(3, u)
        frame.segment(118f, 40.6f, 110f - 1.5f * poke, 40.6f + 0.6f * poke, 0.7f) { col("#6a4a2a") }
    }

    private fun fire(
        u: Float,
        flick: Float,
    ) {
        heat.clear()
        for (k in 0 until FLAMES) {
            val p = fract(fPhase[k] + fRate[k] * u)
            val sway = (0.6f + 1.6f * p) * turn(1 + k % 3, u, fPhase[k] * 3f)
            val x = FX + fXo[k] * (1f - 0.6f * p) + sway
            val y = FY - 0.5f - p * fHeight[k] * (0.8f + 0.3f * flick)
            val rad = 0.8f + 2f * (1f - 0.6f * p)
            heat.splat(x, y, rad, 0.13f * sqrt(max(0f, 1f - p)) + 0.01f)
        }
        heat.splat(FX, FY - 1f, 4f, 0.05f)
        heat.paint(frame, fireRamp, 0.06f, 0.3f)
        for (x in (FX - 6f).toInt()..(FX + 6f).toInt()) {
            val p = 0.5f + 0.5f * turn(3, u, x * 0.13f)
            if (abs(x - FX) <
                6f
            ) {
                frame.put(
                    x,
                    FY.toInt() + 1,
                    col("#ff5a18").mix(col("#ffc060"), p * 0.8f).scale(0.55f + 0.45f * p),
                    2f,
                    if (p >
                        0.55f
                    ) {
                        '▄'
                    } else {
                        '▀'
                    },
                )
            }
        }
        frame.glow(FX, FY - 3f, 14f, warm, 0.12f * flick)
    }

    private fun sparks(u: Float) {
        for (k in 0 until SPARKS) {
            val p = fract(sPhase[k] + (1 + k % 2) * u)
            val x = FX + sX[k] * (1f - p) + sDrift[k] * p + 1.8f * p * turn(3, u, k * 0.17f)
            val y = FY - 5f - p * sH[k]
            val a = (1f - p) * smooth(0f, 0.05f, p)
            if (a < 0.1f) continue
            frame.dot(
                x,
                y,
                col("#ffe08a").mix(col("#ff5a18"), p).scale(0.5f + 0.7f * a),
                1f,
                if (a >
                    0.7f
                ) {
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
 * A camp under the Milky Way: the galactic band arcs over the mountains with dust lanes drifting along it, stars
 * twinkle, three shooting stars streak by and a satellite crosses the sky once a loop. Below, a small campfire throws
 * flames and sparks over two campers on logs, one lifting a mug, while a teal tent glows from inside and a telescope
 * on its tripod points into the band between tall pines. The seed shapes the stars, the flames and the shooting stars.
 * Every motion repeats a whole number of times per loop.
 */
public fun campingMilkyWayPiece(seed: Int = 0): AsciiPiece {
    val scene = Camp(seed)
    return asciiPiece(
        name = "camping under the Milky Way",
        ground = Rgb.fromHex("#02030a"),
        category = "scenes",
        cols = RCOLS,
        rows = RROWS,
        fps = 15,
        still = 5f,
        loop = LOOP,
        note = "a campfire, a glowing tent and a telescope under the Milky Way with shooting stars and a satellite",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * A campfire, tent and telescope under the Milky Way with shooting stars.
 *
 * @param seed shapes the stars, the flames and the shooting stars.
 */
@Composable
public fun AsciiCampingMilkyWay(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A campfire, a glowing tent and a telescope under the Milky Way with shooting stars",
) {
    val piece = remember(seed) { campingMilkyWayPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
