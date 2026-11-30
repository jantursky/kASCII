package com.jantursky.kascii.gallery.p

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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val LOOP = 20f
private const val GROUND = 37
private const val HALL_X = 118
private const val PLATFORM = 31
private const val FLAKES = 260
private const val PUFFS = 22

private class Shrine(
    seed: Int,
) {
    private val lat = PLattice(seed, 1001)
    private val base = PFrame()
    private val frame = PFrame()
    private val palette: PPalette
    private val stars = PStars(seed, 1003, 45, 14)
    private val skyTop = col("#0c1236")
    private val skyMid = col("#3a4a8a")
    private val skyLow = col("#a4b4e0")
    private val snow = col("#e8f0ff")
    private val snowShade = col("#8a9cd0")
    private val vermilion = col("#d8341e")
    private val wood = col("#6a3a22")
    private val roofTile = col("#3a4258")
    private val lantern = col("#ffb44a")
    private val stone = col("#8a90a8")
    private val pine = col("#16322e")
    private val flakeX = FloatArray(FLAKES)
    private val flakeY = FloatArray(FLAKES)
    private val flakeLayer = IntArray(FLAKES)
    private val flakeSway = FloatArray(FLAKES)
    private val flakePhase = FloatArray(FLAKES)
    private val sparkle = ArrayList<Triple<Int, Int, Float>>()

    init {
        val rng = prng(seed, 1005)
        for (f in 0 until FLAKES) {
            flakeX[f] = rng.float() * (PCOLS + 20) - 10f
            flakeY[f] = rng.float()
            flakeLayer[f] =
                if (f % 5 == 0) {
                    2
                } else if (f % 5 < 3) {
                    1
                } else {
                    0
                }
            flakeSway[f] = 1f + rng.float() * 3f
            flakePhase[f] = rng.float()
        }
        buildSky()
        buildMountains()
        buildForest(rng)
        buildGround()
        buildHall()
        buildTorii()
        buildLanterns()
        for (k in 0 until 70) sparkle += Triple(rng.int(PCOLS), rng.int(GROUND + 2, PROWS), rng.float())
        palette =
            PPalette(
                ramp(14, skyTop, skyMid, skyLow) +
                    tones(snow, 12) +
                    ramp(10, col("#0a1030"), snowShade.scale(0.5f), snowShade, snow) +
                    ramp(8, col("#080c1e"), col("#26325a"), col("#5a6aa0")) +
                    tones(vermilion, 8) +
                    tones(wood, 7) +
                    tones(roofTile, 7) +
                    tones(lantern, 9) +
                    tones(stone, 6) +
                    tones(pine, 8) +
                    tones(col("#f4f0d0"), 5) +
                    listOf(Col(1f, 1f, 1f), col("#04061a")),
            )
    }

    private fun buildSky() {
        for (y in 0 until PROWS) {
            val h = min(1f, y / 36f)
            val c = if (h < 0.6f) skyTop.mix(skyMid, h / 0.6f) else skyMid.mix(skyLow, (h - 0.6f) / 0.4f)
            for (x in 0 until PCOLS) {
                val i = y * PCOLS + x
                base.r[i] = c.r
                base.g[i] = c.g
                base.b[i] = c.b
                base.cov[i] = 0.25f + 1.2f * h
            }
        }
        base.glow(42f, 9f, 34f, col("#c8d8ff"), 0.55f)
        base.ellipse(
            42f,
            9f,
            6.5f,
            3f,
        ) { a, b -> col("#fffbe8").mix(col("#d0d8f0"), clamp01(0.5f + 0.3f * a + 0.2f * b)) }
    }

    private fun buildMountains() {
        for (layer in 0..1) {
            for (x in 0 until PCOLS) {
                val top =
                    (
                        if (layer ==
                            0
                        ) {
                            12f + 34f * (0.5f - lat.fbm(x * 0.018f, 2f, 4))
                        } else {
                            24f +
                                20f * (0.5f - lat.fbm(x * 0.03f + 30f, 7f, 4))
                        }
                    ).toInt()
                for (y in top until GROUND + 2) {
                    val k = (y - top).toFloat()
                    val n = lat.at(x * 0.25f, y * 0.45f + layer * 30f)
                    // Snow on the high slopes, blue rock showing in the folds.
                    val rock = if (layer == 0) col("#4a5a96") else col("#32407a")
                    val c =
                        if (k <
                            3f + 5f * n
                        ) {
                            snow.scale(0.75f + 0.2f * n).mix(snowShade, 0.25f + 0.1f * layer)
                        } else {
                            rock
                                .mix(
                                    skyLow,
                                    0.18f * (1f - layer),
                                ).scale(0.9f - 0.3f * n * 0.5f)
                        }
                    base.put(x, y, c, 2f, if (y == top) '▄' else NONE)
                }
            }
        }
    }

    /** A snow-laden cedar made of stacked tiers, each tier edged with white. */
    private fun cedar(
        cx: Float,
        baseY: Int,
        h: Int,
        w: Float,
        tone: Float,
    ) {
        val tiers = max(3, h / 4)
        val tierH = h / tiers.toFloat()
        for (y in 0 until h) {
            val tier = (y / tierH).toInt()
            val local = (y - tier * tierH) / tierH
            val width = (0.35f + 0.65f * (tier + local) / tiers) * w
            val yy = baseY - h + y
            for (x in (cx - width).toInt()..(cx + width).toInt()) {
                val a = (x - cx) / max(1f, width)
                val n = lat.at(x * 0.6f, yy * 0.7f)
                val onSnow = local < 0.35f && abs(a) < 0.95f - local * 0.6f
                val c =
                    if (onSnow) {
                        snow.scale(0.8f + 0.2f * n).mix(snowShade, 0.3f * (1f - a * a))
                    } else {
                        pine.scale(tone * (0.7f + 0.5f * n)).mix(col("#30486a"), 0.25f * (0.5f + 0.5f * a))
                    }
                base.put(x, yy, c, 2f, if (!onSnow && local > 0.8f) '▄' else NONE)
            }
        }
        for (y in 0..2) base.put(cx.toInt(), baseY + y, wood.scale(0.5f * tone), 2f)
    }

    private fun buildForest(rng: com.jantursky.kascii.core.Rng) {
        // Far, hazy trees along the foot of the mountains, then the big cedars at the edges.
        var x = 2f
        while (x < PCOLS) {
            if (abs(x - HALL_X) > 34f) cedar(x, GROUND - 2, 6 + rng.int(4), 3f, 0.55f)
            x += 5f + rng.float() * 5f
        }
        for (cx in listOf(14f, 40f, 164f, 186f)) cedar(cx, GROUND + 4, 24 + rng.int(8), 9f + rng.float() * 3f, 0.9f)
        for (cx in listOf(70f, 150f)) cedar(cx, GROUND, 14 + rng.int(4), 6f, 0.7f)
    }

    private fun buildGround() {
        for (y in GROUND until PROWS) {
            for (x in 0 until PCOLS) {
                val drift = lat.fbm(x * 0.05f, y * 0.4f + 60f, 3)
                val shade = 0.82f + 0.3f * drift - 0.015f * (y - GROUND)
                val c = snow.scale(shade).mix(snowShade, 0.3f - 0.4f * (drift - 0.5f))
                base.put(x, y, c, 2f, if (drift > 0.66f) '▀' else NONE)
            }
        }
        // The packed path of the approach, a little darker, with footprints.
        for (y in GROUND + 3 until PROWS) {
            val half = 4 + (y - GROUND) / 2
            val cx = HALL_X + sin(y * 0.3f) * 1.5f
            for (x in (cx - half).toInt()..(cx + half).toInt()) {
                base.put(x, y, snow.scale(0.65f).mix(snowShade, 0.55f), 2f)
            }
        }
        for (k in 0 until 8) {
            val y = GROUND + 4 + k
            base.put(HALL_X - 2 + (k % 2) * 4, y, snowShade.scale(0.55f), 2f, '▄')
        }
    }

    private fun buildHall() {
        // A stone platform and the stairs climbing to it.
        for (y in PLATFORM until GROUND + 1) {
            val extra = (y - PLATFORM) * 2
            for (x in HALL_X - 34 - extra..HALL_X + 34 + extra) {
                val step = (y - PLATFORM) % 2 == 0
                val c = stone.scale(if (step) 0.75f else 0.5f).mix(snowShade, 0.25f)
                base.put(x, y, c, 2f, if (step) '▀' else NONE)
            }
        }
        for (y in PLATFORM + 1 until GROUND + 1) {
            val half = 6 + (y - PLATFORM)
            for (x in HALL_X - half..HALL_X + half) {
                val step = (y - PLATFORM) % 2 == 0
                base.put(x, y, if (step) snow.scale(0.85f) else stone.scale(0.6f), 2f, if (step) '▀' else '▄')
            }
        }
        // Snow on the platform edge.
        for (x in HALL_X - 34..HALL_X + 34) base.put(x, PLATFORM - 1, snow.scale(0.9f), 2f, '▄')
        // Walls: wood posts with paper windows glowing inside.
        for (y in 22 until PLATFORM) {
            for (x in HALL_X - 26..HALL_X + 26) {
                val post = (x - HALL_X + 26) % 9 == 0
                val c = if (post) wood.scale(0.7f) else wood.scale(0.35f + 0.1f * lat.at(x * 0.4f, y * 0.9f))
                base.put(x, y, c, 2f, if (post) '│' else NONE)
            }
        }
        // The pale doors on the front and a carved beam over them.
        for (x in HALL_X - 26..HALL_X + 26) base.put(x, 22, wood.scale(0.9f), 2f, '▄')
        // The swept roof: a wide gable whose eaves curl up, laid with dark tiles and heavy snow.
        for (y in 11..21) {
            val k = (y - 11) / 10f
            val half = 14f + k * 28f + k * k * 6f
            for (x in (HALL_X - half).toInt()..(HALL_X + half).toInt()) {
                val a = (x - HALL_X) / half
                val tile = if ((x + y * 2) % 4 < 2) roofTile.scale(0.8f) else roofTile.scale(0.6f)
                val snowy = k < 0.52f - 0.25f * abs(a) * abs(a) + 0.05f * lat.at(x * 0.3f, y * 0.8f)
                val c =
                    if (snowy) {
                        snow.scale(0.8f + 0.2f * lat.at(x * 0.5f, y * 0.5f)).mix(
                            snowShade,
                            0.25f * (k + 0.1f),
                        )
                    } else {
                        tile
                    }
                base.put(x, y, c, 2f, if (!snowy && y == 21) '▄' else NONE)
            }
        }
        // Curled eave tips: the ends of the roof rise.
        for (d in 0..4) {
            base.put(HALL_X - 42 - d, 21 - d / 2, roofTile.scale(0.75f), 2f, '▄')
            base.put(HALL_X + 42 + d, 21 - d / 2, roofTile.scale(0.75f), 2f, '▄')
            base.put(HALL_X - 42 - d, 20 - d / 2, snow.scale(0.85f), 2f, '▄')
            base.put(HALL_X + 42 + d, 20 - d / 2, snow.scale(0.85f), 2f, '▄')
        }
        // Ridge ornaments and a finial.
        base.put(HALL_X - 14, 10, vermilion.scale(0.7f), 2f, '▄')
        base.put(HALL_X + 14, 10, vermilion.scale(0.7f), 2f, '▄')
        base.put(HALL_X, 9, col("#e8c060"), 2f, '^')
        base.put(HALL_X, 10, snow, 2f, '▄')
        // Icicles under the eaves.
        for (x in HALL_X - 40..HALL_X + 40 step 3) {
            val len = 1 + ((x * 7) % 3)
            for (k in 0 until len) base.put(x, 22 + k, col("#b8d0f0"), 2f, '│')
        }
    }

    private fun buildTorii() {
        val left = HALL_X - 17
        val right = HALL_X + 17
        for (y in 25 until GROUND + 6) {
            for (d in 0..2) {
                val shade =
                    if (d == 0) {
                        1f
                    } else if (d == 1) {
                        0.8f
                    } else {
                        0.55f
                    }
                base.put(left + d, y, vermilion.scale(shade), 2f)
                base.put(right + d, y, vermilion.scale(shade), 2f)
            }
        }
        // Black base blocks, the lower tie beam and the two top lintels with upturned ends.
        for (d in -1..3) {
            base.put(left + d, GROUND + 5, col("#16161e"), 2f, '▀')
            base.put(right + d, GROUND + 5, col("#16161e"), 2f, '▀')
        }
        for (x in left..right + 2) {
            base.put(x, 30, vermilion.scale(0.85f), 2f)
            base.put(x, 31, vermilion.scale(0.55f), 2f, '▀')
            base.put(x, 25, vermilion.scale(0.95f), 2f)
            base.put(x, 24, col("#16161e"), 2f, '▄')
        }
        for (x in left - 5..right + 7) {
            val up = if (x < left - 1 || x > right + 3) 1 else 0
            base.put(x, 22 - up, col("#16161e"), 2f, '▄')
            base.put(x, 23 - up, vermilion.scale(0.9f), 2f)
        }
        // A plaque in the middle and the heavy snow that sits on the top lintel.
        for (y in 26..29) for (x in HALL_X - 2..HALL_X + 2) base.put(x, y, col("#16161e"), 2f)
        for (x in left - 3..right + 5) {
            base.put(
                x,
                21 - (
                    if (x < left - 1 ||
                        x > right + 3
                    ) {
                        1
                    } else {
                        0
                    }
                ),
                snow.scale(0.95f),
                2f,
                '▄',
            )
        }
        for (x in left - 1..right + 3) base.put(x, 24, snow.scale(0.6f), 2f, '▀')
    }

    /** Stone toro lanterns on both sides of the approach, their posts and caps painted in. */
    private fun buildLanterns() {
        for (cx in listOf(HALL_X - 28, HALL_X + 28, HALL_X - 52, HALL_X + 52)) {
            val top = GROUND + 1
            for (y in top + 4..top + 7) base.put(cx, y, stone.scale(0.7f), 2f)
            for (x in cx - 2..cx + 2) base.put(x, top + 3, stone.scale(0.85f), 2f, '▀')
            for (y in top..top + 2) for (x in cx - 1..cx + 1) base.put(x, y, stone.scale(0.5f), 2f)
            for (x in cx - 3..cx + 3) base.put(x, top - 1, stone.scale(0.9f), 2f, '▄')
            for (x in cx - 2..cx + 2) base.put(x, top - 2, snow.scale(0.95f), 2f, '▄')
            base.put(cx, top - 3, snow, 2f, '▄')
            for (x in cx - 3..cx + 3) base.put(x, top + 8, stone.scale(0.5f), 2f, '▀')
        }
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(base)
        stars.draw(frame, u, 0.8f) { y -> 1f - y / 14f }
        windows(u)
        lanterns(u)
        smoke(u)
        sparkles(u)
        snowfall(u, 0)
        snowfall(u, 1)
        snowfall(u, 2)
        frame.output(grid, palette)
    }

    /** The paper doors glow from the brazier inside and flicker like a flame. */
    private fun windows(u: Float) {
        val flick = 0.82f + 0.12f * sin(PTAU * u * 5f) + 0.06f * sin(PTAU * u * 11f + 1f)
        for (k in 0 until 5) {
            val x0 = HALL_X - 22 + k * 9
            val dim = if (k == 2) 1f else 0.85f
            for (y in 24..PLATFORM - 2) {
                for (x in x0..x0 + 5) {
                    val bar = y == 27
                    frame.put(
                        x,
                        y,
                        if (bar) {
                            wood.scale(0.55f)
                        } else {
                            lantern.scale(flick * dim * (0.85f + 0.15f * (1f - (y - 24f) / 6f)))
                        },
                        2f,
                    )
                }
            }
            frame.glow(x0 + 2.5f, 28f, 9f, lantern, 0.28f * flick * dim)
        }
        frame.glow(HALL_X.toFloat(), 33f, 40f, lantern, 0.1f * flick)
    }

    private fun lanterns(u: Float) {
        for ((k, cx) in listOf(HALL_X - 28, HALL_X + 28, HALL_X - 52, HALL_X + 52).withIndex()) {
            val flick = 0.85f + 0.1f * sin(PTAU * (u * 7f + k * 0.31f)) + 0.05f * sin(PTAU * (u * 13f + k))
            val y = GROUND + 1
            for (dy in 0..2) for (dx in -1..1) frame.put(cx + dx, y + dy, lantern.scale(flick), 2f)
            frame.glow(cx + 0.5f, y + 1.5f, 11f, lantern, 0.55f * flick)
        }
        // Two paper lanterns on the torii gate.
        for ((k, x) in listOf(HALL_X - 9, HALL_X + 9).withIndex()) {
            val sw = 0.7f * sin(PTAU * (u * 2f + k * 0.4f))
            val flick = 0.9f + 0.1f * sin(PTAU * (u * 9f + k))
            frame.dot(x + sw * 0.5f, 31f, wood.scale(0.8f), 1f, '│')
            for (dy in 0..2) {
                for (dx in -1..1) {
                    frame.put(
                        (x + sw).toInt() + dx,
                        33 + dy,
                        vermilion.mix(lantern, 0.55f).scale(flick),
                        2f,
                    )
                }
            }
            frame.glow(x + sw + 0.5f, 34.5f, 9f, lantern, 0.45f * flick)
        }
    }

    /** Puffs of incense smoke rising from the burner by the stairs, each living one whole cycle per loop. */
    private fun smoke(u: Float) {
        val bx = HALL_X + 36f
        for (p in 0 until PUFFS) {
            val life = fract(u * 2f + p / PUFFS.toFloat())
            val y = GROUND + 3f - life * 15f
            val x = bx + 2.5f * sin(PTAU * (life * 1.3f + p * 0.37f)) * life + life * 3f
            val v = (1f - life) * smooth(0f, 0.12f, life)
            if (v < 0.1f) continue
            frame.dot(x, y, snowShade.mix(snow, 0.5f), min(1f, v * 1.2f), if (life < 0.5f) '•' else '·')
        }
        frame.glow(bx, GROUND + 3f, 3f, lantern, 0.3f)
        for (x in bx.toInt() - 1..bx.toInt() + 1) frame.put(x, GROUND + 4, stone.scale(0.7f), 2f, '▄')
    }

    private fun sparkles(u: Float) {
        for ((x, y, ph) in sparkle) {
            val v = sin(PTAU * (u * 3f + ph))
            if (v > 0.8f) frame.put(x, y, Col(1f, 1f, 1f), 1f, '*')
        }
    }

    /** Three depths of falling snow: far flecks fall once per loop, nearer flakes fall more times and slant more. */
    private fun snowfall(
        u: Float,
        layer: Int,
    ) {
        val cycles = 1 + layer
        for (f in 0 until FLAKES) {
            if (flakeLayer[f] != layer) continue
            val p = fract(flakeY[f] + u * cycles)
            val y = p * (PROWS + 6) - 3f
            val x =
                flakeX[f] + 0.35f * (y + 3f) * (1 + layer) +
                    flakeSway[f] * 0.5f * sin(PTAU * (u * cycles * 2f + flakePhase[f]))
            val c = if (layer == 0) col("#a0b4e0") else Col(1f, 1f, 1f)
            frame.dot(
                x,
                y,
                c,
                1f,
                if (layer == 2) {
                    '●'
                } else if (layer == 1) {
                    '•'
                } else {
                    '·'
                },
            )
        }
    }
}

/**
 * A Japanese shrine in snow at night. A vermilion torii gate stands before stone stairs that climb to a hall whose
 * swept roof carries heavy snow, paper doors glow and flicker with the brazier inside, stone lanterns line the path,
 * incense smoke curls up, snow falls in three depths of speed past snow-laden cedars and mountains under a pale
 * moon, and the drifts sparkle. The seed sets the forest, the flakes and the stars.
 */
public fun shrineInSnowPiece(seed: Int = 0): AsciiPiece {
    val scene = Shrine(seed)
    return asciiPiece(
        name = "japanese shrine in snow",
        ground = Rgb.fromHex("#04061a"),
        category = "scenes",
        cols = PCOLS,
        rows = PROWS,
        fps = 15,
        still = 3f,
        loop = LOOP,
        note = "a lantern-lit Japanese shrine with a torii gate in falling snow under a pale moon, 20 s loop",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * A lantern-lit Japanese shrine and torii gate in falling snow at night.
 *
 * @param seed sets the forest, the snowflakes and the stars.
 */
@Composable
public fun AsciiShrineInSnow(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A lantern-lit Japanese shrine and torii gate in falling snow at night",
) {
    val piece = remember(seed) { shrineInSnowPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
