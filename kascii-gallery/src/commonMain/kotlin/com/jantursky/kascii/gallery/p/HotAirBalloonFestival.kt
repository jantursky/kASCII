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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 20f
private const val HORIZON = 33
private const val FIELD = 37
private const val SUN_X = 148f
private const val SUN_Y = 31f

/** One balloon: a drifting one sways around ([x], [y]), a tethered one has a [tether] row where its rope ends. */
private class Balloon(
    val x: Float,
    val y: Float,
    val rx: Float,
    val h: Float,
    val ampX: Float,
    val ampY: Float,
    val phase: Float,
    val scheme: Int,
    val haze: Float,
    val burn: Int,
    val tether: Int = 0,
)

private class Festival(
    seed: Int,
) {
    private val lat = PLattice(seed, 801, 16)
    private val still = PLattice(seed, 803)
    private val base = PFrame()
    private val frame = PFrame()
    private val palette: PPalette
    private val skyTop = col("#2c2a6e")
    private val skyMid = col("#b0508a")
    private val skyLow = col("#ff9a78")
    private val skyHorizon = col("#ffd8a0")
    private val cloudHigh = col("#c8a0d8")
    private val cloudLow = col("#ffc0a0")
    private val sun = col("#fff0b8")
    private val ridge = col("#8a6aa8")
    private val hillFar = col("#3a7a6a")
    private val hillNear = col("#2a5a4a")
    private val grass = col("#3a7a3a")
    private val grassDark = col("#14341e")
    private val warm = col("#ffb040")
    private val wood = col("#6a4226")
    private val canvas = col("#f0e6d0")
    private val schemes: List<List<Col>> =
        listOf(
            listOf(col("#e0344a"), col("#ffd048"), col("#f4f0e0")),
            listOf(col("#2a8ad8"), col("#f4f0e0"), col("#2a8ad8"), col("#ff7a30")),
            listOf(col("#8a3ad0"), col("#ff6aa8"), col("#ffd870")),
            listOf(col("#1aa070"), col("#f4f0e0"), col("#e0344a")),
            listOf(col("#ff8a20"), col("#fff0a0")),
            listOf(col("#d8307a"), col("#3a4ad8")),
            listOf(col("#f4f0e0"), col("#38b8c8"), col("#1a5aa0")),
        )
    private val balloons: List<Balloon>
    private val flagX = intArrayOf(22, 70, 118, 172)
    private val birds = FloatArray(7)
    private val birdY = FloatArray(7)

    init {
        val rng = prng(seed, 805)
        val list = ArrayList<Balloon>()
        // Far to near: small hazy ones first, so nearer ones cover them.
        for (k in 0 until 6) {
            list +=
                Balloon(
                    14f + k * 31f + rng.float() * 12f,
                    5f + rng.float() * 9f,
                    3.4f + rng.float() * 1.6f,
                    6f,
                    3f + rng.float() * 3f,
                    0.8f,
                    rng.float(),
                    rng.int(schemes.size),
                    0.55f,
                    rng.int(1, 4),
                )
        }
        for (k in 0 until 4) {
            list +=
                Balloon(
                    26f + k * 46f + rng.float() * 14f,
                    8f + rng.float() * 8f,
                    6f + rng.float() * 1.5f,
                    9.5f,
                    4f + rng.float() * 3f,
                    1.2f,
                    rng.float(),
                    rng.int(schemes.size),
                    0.28f,
                    rng.int(1, 4),
                )
        }
        list += Balloon(48f, 4f, 11.5f, 15f, 5f, 1.6f, rng.float(), 0, 0f, 2)
        list += Balloon(126f, 2f, 12.5f, 16f, 6f, 1.8f, rng.float(), 1, 0f, 3)
        list += Balloon(88f, 11f, 9f, 12.5f, 4f, 1.4f, rng.float(), 2, 0.05f, 1)
        // Tethered balloons on the field, glowing at their burners.
        list += Balloon(30f, 17f, 7.5f, 11f, 1.2f, 0.4f, rng.float(), 3, 0.08f, 2, FIELD + 3)
        list += Balloon(165f, 18f, 7f, 10.5f, 1.2f, 0.4f, rng.float(), 4, 0.08f, 3, FIELD + 4)
        balloons = list
        for (b in birds.indices) {
            birds[b] = rng.float() * PCOLS
            birdY[b] = 8f + rng.float() * 14f
        }
        buildSky()
        buildLand()
        buildTents()
        val all = ArrayList<Col>()
        all += ramp(14, skyTop, skyMid, skyLow, skyHorizon)
        all += ramp(8, cloudHigh.scale(0.5f), cloudHigh, cloudLow, col("#fff0e0"))
        all += ramp(8, ridge.scale(0.4f), ridge, ridge.mix(skyLow, 0.5f))
        all += ramp(8, hillFar.scale(0.4f), hillFar, hillFar.mix(skyLow, 0.5f))
        all += ramp(8, hillNear.scale(0.3f), hillNear, grass, col("#8ab04a"))
        all += ramp(6, grassDark, grass.scale(0.6f), grass)
        all += tones(warm, 8)
        all += tones(sun, 6)
        all += tones(wood, 6)
        all += tones(canvas, 6)
        for (s in schemes) for (c in s) all += tones(c, 7)
        all += tones(col("#e08a50"), 5)
        all += listOf(Col(1f, 1f, 1f), col("#0a0614"))
        palette = PPalette(all)
    }

    private fun buildSky() {
        for (y in 0 until PROWS) {
            val h = min(1f, y / HORIZON.toFloat())
            val c =
                if (h < 0.5f) {
                    skyTop.mix(skyMid, h / 0.5f)
                } else if (h < 0.85f) {
                    skyMid.mix(skyLow, (h - 0.5f) / 0.35f)
                } else {
                    skyLow.mix(skyHorizon, (h - 0.85f) / 0.15f)
                }
            for (x in 0 until PCOLS) {
                val i = y * PCOLS + x
                // Warmer toward the sun, cooler at the left edge.
                val warmth = exp(-(((x - SUN_X) / 70f) * ((x - SUN_X) / 70f))) * h
                base.r[i] = c.r + 0.22f * warmth
                base.g[i] = c.g + 0.1f * warmth
                base.b[i] = c.b - 0.04f * warmth
                base.cov[i] = if (h > 0.6f) 2f else 0.3f + 1.1f * h
            }
        }
        base.glow(SUN_X, SUN_Y, 40f, col("#ffb870"), 0.55f)
        base.ellipse(SUN_X, SUN_Y, 7.5f, 3.4f) { a, b ->
            sun.mix(col("#ffd070"), clamp01(b * 0.5f + 0.5f)).scale(1f - 0.05f * (a * a))
        }
    }

    private fun buildLand() {
        // Far violet ridge, a blue hill line, then the green rolling hills and the field.
        for (x in 0 until PCOLS) {
            val rTop = (23f + 16f * (0.5f - still.fbm(x * 0.022f, 3f, 4))).toInt()
            for (y in rTop until PROWS) {
                val k = (y - rTop) / 8f
                base.put(
                    x,
                    y,
                    ridge.mix(skyLow, 0.35f - 0.2f * clamp01(k)).scale(0.8f + 0.1f * still.at(x * 0.2f, y * 0.5f)),
                    2f,
                )
            }
            val hTop = (30f + 12f * (0.5f - still.fbm(x * 0.035f + 40f, 9f, 3))).toInt()
            for (y in hTop until PROWS) {
                val k = clamp01((y - hTop) / 9f)
                base.put(x, y, hillFar.mix(skyLow, 0.22f * (1f - k)).scale(0.75f + 0.15f * k), 2f)
            }
            val nTop = (34f + 8f * (0.5f - still.fbm(x * 0.05f + 90f, 5f, 3))).toInt()
            for (y in nTop until PROWS) {
                val k = clamp01((y - nTop) / 6f)
                val c = hillNear.mix(grass, k * 0.5f).mix(skyLow, 0.12f * (1f - k)).scale(0.9f - 0.15f * k)
                base.put(x, y, c, 2f, if (y == nTop) '▄' else NONE)
            }
        }
        // A band of small trees on the ridge.
        val rng = prng(7, 809)
        var x = 3
        while (x < PCOLS) {
            val rise = (34f + 8f * (0.5f - still.fbm(x * 0.05f + 90f, 5f, 3))).toInt()
            val h = 1 + rng.int(3)
            for (k in 0 until h) base.put(x, rise - 1 - k, hillNear.scale(0.55f), 2f, if (k == h - 1) '^' else '█')
            x += 2 + rng.int(7)
        }
        // The festival field with trodden grass, mown stripes and speckle.
        for (y in FIELD until PROWS) {
            for (xx in 0 until PCOLS) {
                val stripe = if (((xx + y * 2) / 7) % 2 == 0) 1f else 0.88f
                val n = still.fbm(xx * 0.12f, y * 0.4f, 3)
                val c = grass.mix(grassDark, (y - FIELD) / 14f).scale(stripe * (0.75f + 0.4f * n))
                val g =
                    if (n > 0.66f) {
                        '╷'
                    } else if (n < 0.28f) {
                        '·'
                    } else {
                        NONE
                    }
                base.put(xx, y, c, 2f, g)
            }
        }
        base.glow(SUN_X, FIELD.toFloat(), 55f, col("#ffb870"), 0.25f)
    }

    private fun buildTents() {
        val tents = listOf(Triple(60, 7, 0), Triple(106, 9, 1), Triple(138, 6, 2), Triple(12, 6, 2), Triple(188, 6, 0))
        for ((cx, hw, kind) in tents) {
            val base0 = FIELD + 4 + (kind % 2)
            val col1 = schemes[(kind * 2 + 1) % schemes.size][0]
            val col2 = canvas
            for (y in 0 until 6 + hw / 3) {
                val w = (hw * (y + 1) / (6 + hw / 3).toFloat())
                val yy = base0 - (6 + hw / 3) + y
                for (x in (cx - w).toInt()..(cx + w).toInt()) {
                    val stripe = ((x - cx + 100) / 2) % 2 == 0
                    val shade = 0.6f + 0.4f * ((x - cx) / (w + 1f) * 0.5f + 0.5f)
                    base.put(x, yy, (if (stripe) col1 else col2).scale(shade), 2f)
                }
            }
            for (y in base0 - 2..base0) {
                for (x in cx - hw + 1..cx + hw - 1) {
                    val door = abs(x - cx) < 2 && y > base0 - 2
                    base.put(x, y, if (door) wood.scale(0.35f) else canvas.scale(0.55f + 0.1f * (x - cx + hw) / hw), 2f)
                }
            }
            base.put(cx, base0 - 6 - hw / 3, wood, 2f, '│')
        }
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(base)
        clouds(u, 0)
        for (b in balloons) if (b.haze >= 0.5f) balloon(b, u)
        clouds(u, 1)
        birds(u)
        for (b in balloons) if (b.haze < 0.5f && b.haze >= 0.2f) balloon(b, u)
        mist(u)
        for (b in balloons) if (b.haze < 0.2f) balloon(b, u)
        flags(u)
        lights(u)
        crowd(u)
        frame.output(grid, palette)
    }

    /** Two cloud decks that slide a fixed span per loop: low pink banks, then fine streaks high up. */
    private fun clouds(
        u: Float,
        layer: Int,
    ) {
        val span = if (layer == 0) 96f else 64f
        val shift = u * span
        val y0 = if (layer == 0) 2 else 12
        val y1 = if (layer == 0) 15 else 26
        for (y in y0..y1) {
            val fy = (y - y0).toFloat() / (y1 - y0)
            val env = sin(fy * PI.toFloat())
            for (x in 0 until PCOLS) {
                val n = lat.tiled(x + shift, y * 0.42f + layer * 9f, span, 4)
                val d = smooth(0.42f - 0.1f * env, 0.7f, n * (0.7f + 0.6f * env))
                if (d < 0.06f) continue
                val lit = clamp01(0.3f + 0.7f * fy - 0.35f * (n - 0.5f))
                val c = cloudHigh.mix(cloudLow, lit).mix(col("#fff0e0"), 0.35f * lit * lit)
                frame.haze(y * PCOLS + x, c, d * (if (layer == 0) 0.85f else 0.55f))
            }
        }
    }

    /** Valley mist hugging the ridges, rolling slowly by one span each loop. */
    private fun mist(u: Float) {
        val shift = u * 64f
        for (y in 26 until FIELD) {
            for (x in 0 until PCOLS) {
                val n = lat.tiled(x + shift, y * 0.7f + 40f, 64f, 3)
                val d = smooth(0.52f, 0.85f, n) * (1f - abs(y - 33f) / 9f).coerceAtLeast(0f) * 0.55f
                if (d > 0.04f) frame.haze(y * PCOLS + x, col("#ffd0b0"), d)
            }
        }
    }

    private fun birds(u: Float) {
        for (k in birds.indices) {
            val x = wrapTo(birds[k] + u * PCOLS.toFloat(), PCOLS.toFloat())
            val y = birdY[k] + 1.5f * sin(PTAU * (u * 2f + k * 0.37f))
            val flap = ((u * 60f + k).toInt() % 2) == 0
            frame.dot(x, y, col("#4a2a4a"), 1f, if (flap) 'v' else '^')
            frame.dot(x + 1f, y, col("#4a2a4a"), 1f, if (flap) 'v' else '^')
        }
    }

    private fun profile(v: Float): Float =
        if (v < 0.58f) {
            val a = (0.58f - v) / 0.58f
            sqrt(max(0f, 1f - a * a))
        } else {
            val a = (v - 0.58f) / 0.42f
            1f - 0.68f * a * a
        }

    private fun balloon(
        b: Balloon,
        u: Float,
    ) {
        val cx = b.x + b.ampX * sin(PTAU * (u + b.phase))
        val top = b.y + b.ampY * sin(PTAU * (2f * u + b.phase * 3f))
        val colors = schemes[b.scheme]
        val rows = b.h.toInt()
        val gores = if (b.rx > 8f) 9 else 7
        val flash = max(0f, sin(PTAU * (u * b.burn + b.phase))).let { it * it * it * it * it * it }
        val warmCol = warm
        val y0 = top.toInt()
        for (j in 0 until rows) {
            val v = (j + 0.5f) / rows
            val hw = max(0.9f, b.rx * profile(v))
            for (x in (cx - hw).toInt()..(cx + hw).toInt()) {
                val a = ((x + 0.5f - cx) / hw).coerceIn(-0.999f, 0.999f)
                val pos = (asin(a) / PI.toFloat() + 0.5f) * gores
                val gi = min(gores - 1, floor(pos).toInt())
                val seam = pos - gi < 0.1f || pos - gi > 0.93f
                var c = colors[gi % colors.size]
                // Lit from the sun on the right, glowing from inside when the burner fires.
                var k = 0.55f + 0.5f * a + 0.2f * (1f - v)
                if (seam) k *= 0.7f
                c = c.scale(clamp01(k) * 0.85f + 0.2f)
                if (j >= rows - 2) c = c.scale(0.55f)
                c = c.mix(warmCol, flash * 0.65f * (1f - abs(a)) * smooth(0.25f, 0.9f, v))
                c = c.mix(col("#ffb890"), b.haze)
                frame.put(x, y0 + j, c, 2f, if (seam && b.rx > 6f) '│' else NONE)
            }
        }
        val mouth = max(1f, b.rx * profile(1f)) + 1.2f
        val by = y0 + rows
        val basketW = max(1, (b.rx * 0.28f).toInt())
        // Ropes from the mouth down to the basket.
        frame.dot(cx - mouth, by.toFloat(), wood.scale(0.9f), 1f, '╲')
        frame.dot(cx + mouth, by.toFloat(), wood.scale(0.9f), 1f, '╱')
        if (b.rx > 5f) {
            frame.dot(cx - mouth + 1f, by + 1f, wood, 1f, '│')
            frame.dot(cx + mouth - 1f, by + 1f, wood, 1f, '│')
        }
        for (x in -basketW..basketW) {
            frame.dot(
                cx + x,
                by + (
                    if (b.rx >
                        5f
                    ) {
                        2f
                    } else {
                        1f
                    }
                ),
                wood.mix(col("#e0a060"), 0.2f),
                2f,
                '▄',
            )
        }
        if (b.rx > 5f) for (x in -basketW..basketW) frame.dot(cx + x, by + 1f, wood.scale(0.8f), 2f, '▀')
        if (flash > 0.08f) {
            frame.dot(cx, by - 1f, warmCol.mix(Col(1f, 1f, 0.9f), 0.5f), 2f, '^')
            frame.glow(cx, by - b.h * 0.35f, b.rx * 0.75f, warmCol, 0.45f * flash)
        }
        if (b.tether > 0) {
            val sway = sin(PTAU * (u * 2f + b.phase))
            val n = b.tether - by - 2
            for (k in 0..n) {
                val p = k.toFloat() / max(1, n)
                frame.dot(
                    cx + sway * 0.4f * (1f - p),
                    by + 2f + k,
                    wood.scale(0.9f),
                    1f,
                    if (abs(sway) <
                        0.3f
                    ) {
                        '│'
                    } else if (sway > 0f) {
                        '╲'
                    } else {
                        '╱'
                    },
                )
            }
            frame.dot(cx, b.tether.toFloat(), wood.scale(0.6f), 2f, '▄')
        }
    }

    /** Pennant flags on poles, rippling down the wind. */
    private fun flags(u: Float) {
        for ((k, px) in flagX.withIndex()) {
            val top = FIELD - 4 + (k % 2)
            for (y in top..FIELD + 5) frame.put(px, y, wood, 2f, '│')
            val colors = schemes[(k * 2) % schemes.size]
            for (i in 1..7) {
                val wave = 0.7f * sin(PTAU * (u * 3f - i * 0.12f) + k) * (i / 7f)
                val c = colors[(i / 2) % colors.size].scale(0.9f)
                frame.dot(px + i.toFloat(), top + 1f + wave + i * 0.12f, c, 2f, if (i % 2 == 0) '▀' else '▄')
            }
        }
    }

    /** Strings of warm bulbs between the tent roofs, twinkling a whole number of times per loop. */
    private fun lights(u: Float) {
        val runs = listOf(Triple(60f, 106f, 5f), Triple(106f, 138f, 4f), Triple(12f, 60f, 5f), Triple(138f, 188f, 5f))
        for ((r, run) in runs.withIndex()) {
            val n = (run.second - run.first).toInt()
            for (k in 0..n) {
                val p = k / n.toFloat()
                val y = ropeY(FIELD + 1f, FIELD + 2f, run.third, p)
                if (k % 3 != 0) {
                    frame.dot(run.first + k, y, wood.scale(0.6f), 1f, '·')
                    continue
                }
                val tw = 0.6f + 0.4f * sin(PTAU * (u * (1 + (k / 3 + r) % 3) + k * 0.31f))
                frame.dot(run.first + k, y, warm.mix(Col(1f, 1f, 0.85f), 0.4f * tw), 2f, '●')
                frame.glow(run.first + k + 0.5f, y + 0.5f, 3f, warm, 0.22f * tw)
            }
        }
    }

    /** A crowd of tiny figures that sway and bob in front of the tents. */
    private fun crowd(u: Float) {
        val rng = prng(11, 811)
        for (k in 0 until 70) {
            val x = 6f + rng.float() * 180f
            val row = FIELD + 5 + rng.int(7)
            val ph = rng.float()
            val c = schemes[rng.int(schemes.size)][0].scale(0.85f)
            val bob = sin(PTAU * (u * (1 + k % 3) + ph))
            val xx = x + 0.6f * bob
            frame.dot(xx, row.toFloat(), c, 2f, '▄')
            frame.dot(xx, row - 1f, col("#e0b090"), 2f, if (bob > 0.5f) '•' else '●')
            if (k % 5 == 0 && bob > 0.2f) frame.dot(xx + 1f, row - 1f, c, 1f, '╱')
        }
    }
}

/**
 * A hot air balloon festival at sunrise. Big striped balloons drift and bob across a rose and peach sky past two
 * decks of sliding clouds, small hazy ones float far off, burners flare and light the envelopes from inside, two
 * tethered balloons glow over a field of tents with twinkling string lights, rippling pennants and a swaying crowd,
 * birds cross and mist rolls through the valley. The seed sets the balloon colors and positions and the crowd.
 */
public fun hotAirBalloonFestivalPiece(seed: Int = 0): AsciiPiece {
    val scene = Festival(seed)
    return asciiPiece(
        name = "hot air balloon festival",
        ground = Rgb.fromHex("#0a0614"),
        category = "scenes",
        cols = PCOLS,
        rows = PROWS,
        fps = 15,
        still = 4f,
        loop = LOOP,
        note = "striped hot air balloons drifting over a sunrise festival field, burners flaring, 20 s loop",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * Striped hot air balloons drifting over a sunrise festival with tents, string lights and a crowd.
 *
 * @param seed sets the balloon colors and positions and the crowd.
 */
@Composable
public fun AsciiHotAirBalloonFestival(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "Hot air balloons drifting over a sunrise festival with tents and a crowd",
) {
    val piece = remember(seed) { hotAirBalloonFestivalPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
