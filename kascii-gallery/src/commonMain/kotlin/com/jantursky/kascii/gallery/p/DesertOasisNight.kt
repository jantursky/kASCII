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
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 18f
private const val POND_X = 104f
private const val POND_Y = 40f
private const val POND_RX = 36f
private const val POND_RY = 4.6f
private const val FIRE_X = 40
private const val FIRE_Y = 43
private const val SPARKS = 26
private const val MOON_X = 152f
private const val MOON_Y = 7f

private class Palm(
    val x: Float,
    val base: Float,
    val height: Float,
    val lean: Float,
    val phase: Float,
)

private class Oasis(
    seed: Int,
) {
    private val lat = PLattice(seed, 1201, 16)
    private val still = PLattice(seed, 1203)
    private val base = PFrame()
    private val frame = PFrame()
    private val palette: PPalette
    private val stars =
        PStars(seed, 1205, 200, 26, { x, y ->
            (x - MOON_X) * (x - MOON_X) +
                (y - MOON_Y) * (y - MOON_Y) * 4.8f <
                160f
        })
    private val skyTop = col("#04061a")
    private val skyLow = col("#2a2a6a")
    private val sandCool = col("#5a6aa0")
    private val sandWarm = col("#d08a4a")
    private val fire = col("#ff8a2a")
    private val frond = col("#1e5a3a")
    private val water = col("#0e2a5a")
    private val camelCol = col("#3a2a2a")
    private val tentCol = col("#2a1a2a")
    private val palms = ArrayList<Palm>()
    private val ridgeTop = Array(3) { IntArray(PCOLS) }
    private val sparkX = FloatArray(SPARKS)
    private val sparkP = FloatArray(SPARKS)
    private val sparkK = IntArray(SPARKS)
    private val ripples = ArrayList<Triple<Float, Float, Float>>()
    private val bats = FloatArray(3)

    init {
        val rng = prng(seed, 1207)
        palms += Palm(70f, POND_Y - 1f, 15f, -0.5f, 0.1f)
        palms += Palm(80f, POND_Y, 18f, 0.3f, 0.4f)
        palms += Palm(124f, POND_Y - 1f, 17f, -0.3f, 0.7f)
        palms += Palm(137f, POND_Y, 14f, 0.5f, 0.25f)
        palms += Palm(143f, POND_Y - 2f, 20f, -0.2f, 0.55f)
        for (s in 0 until SPARKS) {
            sparkX[s] = (rng.float() - 0.5f) * 4f
            sparkP[s] = rng.float()
            sparkK[s] = 1 + rng.int(2)
        }
        for (k in 0 until 7) {
            ripples +=
                Triple(POND_X + (rng.float() - 0.5f) * 50f, POND_Y + (rng.float() - 0.5f) * 5f, rng.float())
        }
        for (b in bats.indices) bats[b] = rng.float() * PCOLS
        buildSky()
        buildDunes()
        buildTent()
        palette =
            PPalette(
                ramp(14, skyTop, col("#0a1040"), skyLow, col("#6a5a9a")) +
                    ramp(12, col("#0a0a1e"), sandCool.scale(0.5f), sandCool, col("#b0c0e8")) +
                    ramp(10, col("#1a0e0e"), sandWarm.scale(0.5f), sandWarm, col("#ffd8a0")) +
                    tones(fire, 10) +
                    tones(col("#ffe070"), 7) +
                    tones(frond, 9) +
                    ramp(8, col("#050a1a"), water, col("#2a5a9a")) +
                    tones(camelCol, 5) +
                    tones(tentCol, 5) +
                    tones(col("#f4f0d8"), 6) +
                    tones(col("#8a6a4a"), 5) +
                    listOf(Col(1f, 1f, 1f), col("#02030c")),
            )
    }

    private fun buildSky() {
        for (y in 0 until PROWS) {
            val h = min(1f, y / 30f)
            val c = skyTop.mix(skyLow, h * h)
            for (x in 0 until PCOLS) {
                val i = y * PCOLS + x
                // The Milky Way: a soft slanting band of pale violet.
                val bandDist = ((y - 3f) - (x - 20f) * 0.09f) / 6f
                val band = exp(-bandDist * bandDist) * (0.4f + 0.9f * still.fbm(x * 0.07f, y * 0.25f, 4))
                base.r[i] = c.r + 0.3f * band
                base.g[i] = c.g + 0.25f * band
                base.b[i] = c.b + 0.38f * band
                base.cov[i] = 0.3f + 1.0f * h + 0.45f * band
            }
        }
        // The moon, a thin crescent, lit from the lower right, with a halo.
        base.glow(MOON_X, MOON_Y, 22f, col("#a8b8f0"), 0.45f)
        for (y in 0..16) {
            for (x in (MOON_X - 10f).toInt()..(MOON_X + 10f).toInt()) {
                val dx = x + 0.5f - MOON_X
                val dy = (y + 0.5f - MOON_Y) * ROW_U
                val inA = dx * dx + dy * dy <= 7f * 7f
                val ex = dx + 3.2f
                val ey = dy + 2.4f
                val inB = ex * ex + ey * ey <= 6.4f * 6.4f
                if (inA && !inB) base.put(x, y, col("#f8f4dc").mix(col("#c0c8e8"), clamp01((dx + 7f) / 14f)), 2f)
            }
        }
    }

    private fun buildDunes() {
        // Three ridges of dunes: far pale blue, mid, then the near dunes warmed by the fire.
        val tops = floatArrayOf(27f, 31f, 38f)
        val amps = floatArrayOf(5f, 8f, 9f)
        val freq = floatArrayOf(0.025f, 0.035f, 0.045f)
        for (layer in 0..2) {
            val h =
                FloatArray(PCOLS + 2) { x ->
                    tops[layer] +
                        amps[layer] * (0.5f - still.fbm(x * freq[layer] + layer * 17f, 4f + layer, 3))
                }
            for (x in 0 until PCOLS) {
                val top = h[x].toInt()
                ridgeTop[layer][x] = top
                val slope = h[x + 1] - h[x]
                for (y in top until PROWS) {
                    val k = (y - top).toFloat()
                    val fireNear = exp(-(((x - FIRE_X) / 36f) * ((x - FIRE_X) / 36f)))
                    // Moon on the right: surfaces facing right are lit, with a bright rim along each crest.
                    val lit = clamp01(0.45f - slope * 1.4f + (if (k < 1.5f) 0.35f else 0f) - k * 0.012f)
                    val ripple = still.at(x * 0.7f + y * 0.35f, y * 2.2f + layer * 9f)
                    var c = sandCool.scale((0.35f + 0.6f * lit) * (0.85f + 0.25f * ripple))
                    if (layer == 2 && y >= 36) c = c.mix(sandWarm, 0.45f * fireNear * (1f - clamp01((y - 36f) / 12f)))
                    c = c.mix(col("#1a1a4a"), 0.1f + 0.2f * (1f - layer / 2f) * 0f + (if (layer == 0) 0.25f else 0f))
                    base.put(
                        x,
                        y,
                        c,
                        2f,
                        if (k < 1f) {
                            '▄'
                        } else if (ripple > 0.74f) {
                            '╱'
                        } else {
                            NONE
                        },
                    )
                }
            }
        }
    }

    private fun buildTent() {
        // Two dark tents by the fire: sloped cloth with a lit seam and a doorway.
        for ((cx, w, h) in listOf(Triple(18, 13, 8), Triple(66, 11, 7))) {
            val baseY = if (cx < 30) 44 else 41
            for (y in 0 until h) {
                val half = (w * (y + 1) / h.toFloat()) * 0.9f
                val yy = baseY - h + 1 + y
                for (x in (cx - half).toInt()..(cx + half).toInt()) {
                    val a = (x - cx) / max(1f, half)
                    val side = 0.4f + 0.45f * (0.5f - 0.5f * a)
                    base.put(
                        x,
                        yy,
                        tentCol.mix(sandWarm, 0.4f * side).scale(0.75f + 0.25f * side),
                        2f,
                        if (abs(x - cx) <
                            1 &&
                            y > 1
                        ) {
                            '│'
                        } else {
                            NONE
                        },
                    )
                }
            }
            for (y in baseY - 3..baseY) for (x in cx - 2..cx + 2) base.put(x, y, col("#0a0608"), 2f)
            base.put(cx, baseY - h, col("#8a6a4a"), 2f, '│')
        }
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(base)
        stars.draw(frame, u, 1f) { y -> 1f - y / 30f }
        shootingStar(u)
        bats(u)
        pond(u)
        wisps(u)
        for (p in palms) palm(p, u)
        camel(150f, 43f, u, 0.3f)
        camel(172f, 44f, u, 0.7f)
        campfire(u)
        sparks(u)
        frame.output(grid, palette)
    }

    /** One meteor streaks across the sky during a short window of each loop, leaving a fading trail. */
    private fun shootingStar(u: Float) {
        val p = (u - 0.3f) / 0.1f
        if (p < 0f || p > 1.5f) return
        val sx = 128f
        val sy = 1f
        val dx = -58f
        val dy = 15f
        val head = min(1f, p)
        for (k in 0..14) {
            val q = head - k * 0.035f
            if (q < 0f) continue
            val fade = (1f - k / 15f) * (if (p > 1f) max(0f, 1f - (p - 1f) * 2f) else 1f)
            if (fade <= 0.05f) continue
            frame.dot(
                sx + dx * q,
                sy + dy * q,
                Col(0.8f + 0.2f * fade, 0.85f + 0.15f * fade, 1f),
                min(1f, fade * 1.6f),
                if (k ==
                    0
                ) {
                    '●'
                } else if (k < 4) {
                    '•'
                } else {
                    '·'
                },
            )
        }
        if (p < 1f) frame.glow(sx + dx * head, sy + dy * head, 5f, col("#c8d8ff"), 0.4f)
    }

    private fun bats(u: Float) {
        for (b in bats.indices) {
            val x = wrapTo(bats[b] + u * PCOLS.toFloat(), PCOLS.toFloat())
            val y = 12f + b * 3f + 2f * sin(PTAU * (u * 4f + b))
            val up = sin(PTAU * (u * 40f + b)) > 0f
            val c = col("#0a0a1a")
            frame.dot(x, y, c, 2f, if (up) '╲' else '╱')
            frame.dot(x + 1f, y, c, 2f, if (up) '╱' else '╲')
            frame.dot(x - 1f, y + 0.3f, c, 2f, '─')
            frame.dot(x + 2f, y + 0.3f, c, 2f, '─')
        }
    }

    /** The pond: a dark mirror with the moon's broken reflection, the fire's glow and slow ripples. */
    private fun pond(u: Float) {
        for (y in (POND_Y - POND_RY).toInt() - 1..(POND_Y + POND_RY).toInt() + 1) {
            for (x in (POND_X - POND_RX).toInt() - 1..(POND_X + POND_RX).toInt() + 1) {
                val a = (x + 0.5f - POND_X) / POND_RX
                val b = (y + 0.5f - POND_Y) / POND_RY
                val d = a * a + b * b
                if (d > 1f || x < 0 || x >= PCOLS) continue
                val edge = clamp01((d - 0.78f) / 0.22f)
                val ripple = sin(PTAU * (x * 0.22f + y * 0.5f - u * 3f)) * 0.5f + 0.5f
                var c = water.mix(col("#2a5a9a"), 0.35f * (1f - b * b) + 0.15f * ripple)
                c = c.mix(sandCool.scale(0.5f), edge * 0.8f)
                // Reflections: a column of moonlight and a warm stretch from the fire on the left.
                val moonStreak = exp(-((x - MOON_X + 34f) / 4f) * ((x - MOON_X + 34f) / 4f)) * ripple
                val fireStreak = exp(-((x - 60f) / 7f) * ((x - 60f) / 7f)) * (0.4f + 0.6f * (1f - ripple))
                c = c.mix(col("#d8e0ff"), 0.6f * moonStreak * (1f - edge)).mix(fire, 0.4f * fireStreak * (1f - edge))
                frame.put(x, y, c, 2f, if (ripple > 0.8f && edge < 0.3f) '─' else NONE)
            }
        }
        // A scatter of reflected stars that wink.
        for (k in 0 until 14) {
            val sx = POND_X - POND_RX * 0.8f + (k * 37 % 29) * (POND_RX * 1.6f / 29f)
            val sy = POND_Y + ((k * 13) % 5 - 2) * 0.9f
            val tw = sin(PTAU * (u * (1 + k % 3) + k * 0.19f))
            if (tw > 0.2f) frame.dot(sx, sy, col("#c8d8ff").scale(0.6f + 0.3f * tw), 1f, if (tw > 0.7f) '+' else '·')
        }
        for ((rx, ry, ph) in ripples) {
            val r = fract(u * 2f + ph)
            val w = 1.5f + 7f * r
            val k = 1f - r
            for (side in listOf(-1, 1)) frame.dot(rx + side * w, ry, col("#9ab0e0").scale(k), 1f, '─')
            frame.dot(rx, ry - 0.8f * r, col("#9ab0e0").scale(k * 0.8f), 1f, '─')
            frame.dot(rx, ry + 0.8f * r, col("#9ab0e0").scale(k * 0.8f), 1f, '─')
        }
        // Reeds around the water's edge, swaying.
        for (k in 0 until 24) {
            val ex = POND_X - POND_RX + 2f + k * (POND_RX * 2f - 4f) / 24f
            val a = (ex - POND_X) / POND_RX
            val ey = POND_Y + POND_RY * sqrt(max(0f, 1f - a * a)) * (if (k % 2 == 0) 1f else -1f)
            val sway = 0.6f * sin(PTAU * (u + k * 0.13f))
            val hgt = 2 + k % 3
            for (r in 0 until hgt) frame.dot(ex + sway * r * 0.4f, ey - r, frond.scale(0.8f + 0.08f * r), 2f, '│')
        }
    }

    /** A dune-top haze of wind-blown sand sliding along the crests, one span per loop. */
    private fun wisps(u: Float) {
        for (y in 26 until 41) {
            for (x in 0 until PCOLS) {
                val n = lat.tiled(x + u * 96f, y * 0.9f, 96f, 3)
                val d = smooth(0.58f, 0.85f, n) * (1f - abs(y - 32f) / 9f).coerceAtLeast(0f) * 0.35f
                if (d > 0.04f) frame.haze(y * PCOLS + x, col("#7a88c0"), d)
            }
        }
    }

    private fun palm(
        p: Palm,
        u: Float,
    ) {
        val sway = sin(PTAU * (u + p.phase))
        val topX = p.x + p.lean * p.height * 0.35f + sway * 0.8f
        val topY = p.base - p.height
        // The trunk, a leaning curve with ring marks.
        val n = p.height.toInt()
        for (k in 0..n) {
            val q = k / n.toFloat()
            val x = p.x + p.lean * p.height * 0.35f * q * q + sway * 0.8f * q * q
            val y = p.base - p.height * q
            frame.dot(x, y, col("#2a1a14").mix(col("#6a4a30"), 0.4f * (1f - q)), 2f, if (k % 2 == 0) '▌' else '▐')
        }
        // Fronds: curved, drooping arcs that ruffle in the breeze.
        val angles = floatArrayOf(-2.9f, -2.4f, -1.9f, -1.2f, -0.7f, -0.25f, 0.2f, 3.0f)
        for ((i, a0) in angles.withIndex()) {
            val a = a0 + 0.12f * sin(PTAU * (u * 2f + p.phase + i * 0.17f))
            val len = 9f + (i % 3) * 2f
            var px = topX
            var py = topY
            for (s in 1..13) {
                val q = s / 13f
                val nx = topX + cos(a) * len * q
                val ny = topY + sin(a) * len * q * 0.45f + 5.5f * q * q
                val dx = nx - px
                val dy = ny - py
                val slope = if (abs(dx) < 1e-3f) 9f else dy * ROW_U / dx
                val g =
                    if (abs(slope) <
                        0.4f
                    ) {
                        '─'
                    } else if (abs(slope) >
                        3f
                    ) {
                        '│'
                    } else if (slope * (if (dx > 0f) 1f else -1f) > 0f) {
                        '╲'
                    } else {
                        '╱'
                    }
                frame.dot(
                    nx,
                    ny,
                    frond.mix(col("#4a9a5a"), 0.35f * (1f - q) * (0.5f + 0.5f * cos(a))).scale(0.9f),
                    2f,
                    if (dx >
                        0f
                    ) {
                        g
                    } else if (g == '╲') {
                        '╱'
                    } else if (g == '╱') {
                        '╲'
                    } else {
                        g
                    },
                )
                if (s % 2 == 0 && q > 0.15f) frame.dot(nx, ny + 1f, frond.scale(0.65f), 2f, if (dx > 0f) '╲' else '╱')
                px = nx
                py = ny
            }
        }
        frame.dot(topX, topY + 0.5f, col("#5a3a20"), 2f, '●')
        // The palm's reflection in the pond, wavering.
        for (r in 1..4) {
            val wob = 0.8f * sin(PTAU * (u * 2f + r * 0.8f + p.phase * 3f))
            frame.dot(p.x + wob, POND_Y + POND_RY + r * 0.3f - 1.5f + r * 0.0f, col("#06182e"), 1f, '│')
        }
    }

    /** A standing camel, drawn from ellipses and segments; it breathes and swings its head. */
    private fun camel(
        cx: Float,
        ground: Float,
        u: Float,
        phase: Float,
    ) {
        val breath = 0.35f * sin(PTAU * (u * 2f + phase))
        val headBob = 1.1f * sin(PTAU * (u + phase))
        val dark = camelCol
        val litSide = col("#a07a60")
        val fireLight = clamp01(1f - abs(cx - FIRE_X) / 140f)

        fun shade(a: Float): Col =
            dark.mix(litSide, clamp01(0.25f + 0.3f * a)).mix(
                fire,
                0.25f * fireLight * (0.5f - 0.5f * a),
            )
        frame.ellipse(cx, ground - 5f + breath, 8f, 2.7f) { a, b -> shade(a - b * 0.5f) }
        frame.ellipse(cx - 2.5f, ground - 8f + breath, 2.4f, 1.5f) { a, _ -> shade(a) }
        frame.ellipse(cx + 2.5f, ground - 8f + breath, 2.2f, 1.4f) { a, _ -> shade(a) }
        // The neck rises from the shoulder and the head hangs forward.
        frame.segment(
            cx + 6.5f,
            ground - 6f,
            cx + 10f + headBob * 0.3f,
            ground - 11f + headBob * 0.4f,
            1.3f,
        ) { shade(it) }
        frame.ellipse(
            cx + 12.5f + headBob * 0.4f,
            ground - 11.5f + headBob * 0.5f,
            3f,
            1.1f,
        ) { a, _ -> shade(a + 0.2f) }
        frame.put((cx + 14f + headBob * 0.4f).toInt(), (ground - 11f + headBob * 0.5f).toInt(), col("#0a0608"), 2f, '▄')
        // Four legs and a short tail.
        for ((i, lx) in floatArrayOf(-5.5f, -3.5f, 3.5f, 5.5f).withIndex()) {
            frame.segment(
                cx + lx,
                ground - 4f,
                cx + lx + (
                    if (i % 2 ==
                        0
                    ) {
                        0.3f
                    } else {
                        -0.3f
                    }
                ),
                ground,
                0.8f,
            ) { shade(-0.4f) }
            frame.put((cx + lx).toInt(), ground.toInt(), dark.scale(0.7f), 2f, '▄')
        }
        frame.segment(cx - 8f, ground - 6f, cx - 9.5f, ground - 2f + 0.5f * sin(PTAU * (u * 3f + phase)), 0.5f) { dark }
        // A warm rim on the camel's firelit side.
        frame.dot(cx - 7f, ground - 5f + breath, fire.scale(0.5f * fireLight), 1f, '▌')
    }

    private fun campfire(u: Float) {
        val fx = FIRE_X.toFloat()
        val fy = FIRE_Y.toFloat()
        // Ring of stones and crossed logs.
        for (k in -5..5) {
            frame.dot(
                fx + k,
                fy + 1f + 0.3f * abs(k) * 0.2f,
                col("#5a5a70").scale(0.8f),
                2f,
                if (k % 2 ==
                    0
                ) {
                    '▄'
                } else {
                    '▀'
                },
            )
        }
        for (k in -3..3) {
            frame.dot(fx + k, fy + 0.3f - abs(k) * 0.1f, col("#4a2a1a"), 2f, if (k < 0) '╲' else '╱')
            frame.dot(fx + k, fy - abs(k) * 0.1f, col("#6a3a20"), 2f, '▄')
        }
        val flick = 0.85f + 0.15f * sin(PTAU * u * 9f) + 0.08f * sin(PTAU * u * 17f + 1f)
        // Flame tongues: stacked rows narrowing upward, each wavering sideways with its own phase.
        for (row in 0 until 9) {
            val q = row / 9f
            val half = (4.4f * (1f - q) * (0.8f + 0.2f * flick)).coerceAtLeast(0.6f)
            val sway = (1.2f * q * sin(PTAU * (u * 5f + row * 0.35f))) + 0.6f * q * sin(PTAU * (u * 11f + row))
            for (x in (fx + sway - half).toInt()..(fx + sway + half).toInt()) {
                val a = abs(x + 0.5f - fx - sway) / half
                val c =
                    if (q < 0.25f && a < 0.5f) {
                        col("#fff2a0")
                    } else if (q < 0.55f && a < 0.8f) {
                        col("#ffc040")
                    } else {
                        col("#ff6a20").scale(1f - 0.3f * q)
                    }
                frame.put(x, (fy - 1f - row).toInt(), c, 2f, if (row >= 7 && a > 0.3f) '▀' else NONE)
            }
        }
        val spread = 15f
        frame.glow(fx + 0.5f, fy - 3f, spread, fire, 0.6f * flick)
        frame.glow(fx + 0.5f, fy - 3f, 8f, col("#ffd070"), 0.3f * flick)
    }

    private fun sparks(u: Float) {
        for (s in 0 until SPARKS) {
            val life = fract(u * sparkK[s] + sparkP[s])
            val y = FIRE_Y - 4f - life * 24f
            val x = FIRE_X + sparkX[s] * (0.4f + life * 3f) + 2.5f * sin(PTAU * (life * 2f + sparkP[s] * 5f)) * life
            val v = 1f - life
            if (v < 0.12f) continue
            frame.dot(
                x,
                y,
                fire.mix(col("#ffe070"), v).scale(0.6f + 0.4f * v),
                1f,
                if (v >
                    0.7f
                ) {
                    '•'
                } else if (v > 0.4f) {
                    '·'
                } else {
                    '.'
                },
            )
        }
    }
}

/**
 * A desert oasis at night. A palm-fringed pond mirrors a crescent moon and winking stars under the Milky Way, a
 * meteor streaks across once per loop, bats cross, wind-blown sand slides along rippled dunes, camels stand and
 * breathe, and a crackling campfire by two dark tents throws warm light across the sand with sparks rising. The seed
 * sets the stars, the dunes and the ripples.
 */
public fun desertOasisNightPiece(seed: Int = 0): AsciiPiece {
    val scene = Oasis(seed)
    return asciiPiece(
        name = "desert oasis at night",
        ground = Rgb.fromHex("#02030c"),
        category = "scenes",
        cols = PCOLS,
        rows = PROWS,
        fps = 15,
        still = 3f,
        loop = LOOP,
        note = "a palm pond, camels and a campfire under the Milky Way in the desert, 18 s loop",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * A palm-fringed desert oasis at night with a campfire, camels and the Milky Way.
 *
 * @param seed sets the stars, the dunes and the ripples.
 */
@Composable
public fun AsciiDesertOasisNight(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A palm-fringed desert oasis at night with a campfire, camels and the Milky Way",
) {
    val piece = remember(seed) { desertOasisNightPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
