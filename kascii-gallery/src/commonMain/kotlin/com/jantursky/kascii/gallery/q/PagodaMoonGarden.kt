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
import kotlin.math.roundToInt
import kotlin.math.sin

private const val LOOP = 16f
private const val MOON_X = 108f
private const val MOON_Y = 11f
private const val WATER = 31
private const val PAGODA_X = 50
private const val TIERS = 5
private const val PETALS = 90
private const val FIREFLIES = 26
private const val KOI = 3

private class MoonGarden(
    seed: Int,
) {
    private val lat = QLattice(seed, 1201)
    private val base = QFrame()
    private val frame = QFrame()
    private val palette: QPalette
    private val stars = QStars(seed, 1203, 120, 22)
    private val land = BooleanArray(QCELLS)
    private val moon = col("#f4f6ff")
    private val warm = col("#ffb85a")
    private val roof = col("#1a2c3c")
    private val wall = col("#4a1a24")
    private val gold = col("#d8a83a")
    private val pink = col("#f8b0c8")
    private val water = col("#0a1838")
    private val petalX = FloatArray(PETALS)
    private val petalY = FloatArray(PETALS)
    private val petalPhase = FloatArray(PETALS)
    private val flyX = FloatArray(FIREFLIES)
    private val flyY = FloatArray(FIREFLIES)
    private val flyA = IntArray(FIREFLIES)
    private val flyB = IntArray(FIREFLIES)
    private val flyP = FloatArray(FIREFLIES)

    private fun islandEdge(y: Int): Float = 92f - (y - WATER) * 1.5f

    private fun bankRight(y: Int): Float = 136f + (y - WATER) * 1.1f

    private fun tierBottom(i: Int): Int = 30 - 5 * i

    private fun tierWidth(i: Int): Float = 22f - 3.2f * i

    init {
        val rng = qrng(seed, 1205)
        for (k in 0 until PETALS) {
            petalX[k] = 140f + rng.float() * 50f
            petalY[k] = 12f + rng.float() * 8f
            petalPhase[k] = rng.float()
        }
        for (k in 0 until FIREFLIES) {
            flyX[k] = 8f + rng.float() * 170f
            flyY[k] = 24f + rng.float() * 18f
            flyA[k] = 1 + rng.int(3)
            flyB[k] = 1 + rng.int(3)
            flyP[k] = rng.float()
        }
        for (y in WATER until QROWS) {
            for (x in 0 until QCOLS) {
                land[y * QCOLS + x] =
                    x < islandEdge(y) || x >= bankRight(y)
            }
        }
        buildSky()
        buildMountains()
        buildWater()
        buildLand()
        buildBamboo()
        buildPagoda()
        buildBridge()
        buildTree()
        buildLanterns()
        palette =
            QPalette(
                ramp(10, col("#02040e"), col("#0a1838"), col("#1a3868"), col("#3a5a90")) +
                    ramp(6, col("#a0b0d8"), moon, Col(1f, 1f, 1f)) +
                    ramp(7, col("#04080e"), roof, col("#5a8090")) +
                    ramp(7, col("#180a10"), wall, col("#a04a50")) +
                    tones(gold, 6) +
                    tones(warm, 7) +
                    tones(pink, 8) +
                    ramp(8, col("#04100a"), col("#12301e"), col("#3a7a4a")) +
                    ramp(6, col("#02060e"), water, col("#2a4a80")) +
                    ramp(5, col("#14181e"), col("#4a525e"), col("#a8b0be")) +
                    listOf(
                        col("#ff7a2a"),
                        col("#f0f0e0"),
                        col("#d83a2a"),
                        col("#201a14"),
                        col("#9aff8a"),
                        col("#ffe070"),
                    ),
            )
    }

    private fun buildSky() {
        for (y in 0 until QROWS) {
            val c =
                col("#02040e")
                    .mix(col("#1a3868"), smooth(0f, 30f, y.toFloat()))
                    .mix(col("#3a5a90"), smooth(22f, 31f, y.toFloat()) * 0.6f)
            for (x in 0 until QCOLS) base.put(x, y, c, 0.15f + 0.55f * smooth(4f, 30f, y.toFloat()))
        }
        base.glow(MOON_X, MOON_Y, 30f, col("#4a6ab0"), 0.3f)
        base.ellipse(MOON_X, MOON_Y, 11f, 11f / ROW_U) { a, b ->
            moon
                .scale(0.82f + 0.18f * clamp01(-a * 0.7f - b * 0.5f))
                .mix(col("#a0b0d8"), 0.5f * smooth(0.5f, 0.72f, lat.fbm(a * 2.2f + 9f, b * 2.2f, 3)))
        }
    }

    private fun buildMountains() {
        for (layer in 0..1) {
            for (x in 0 until QCOLS) {
                val ridge = 1f - abs(2f * lat.fbm(x * 0.025f + layer * 7f, 3f + layer, 4) - 1f)
                val top =
                    WATER - 3f - (6f - layer * 2f) * ridge * (0.5f + 0.5f * gauss(x.toFloat(), 150f - layer * 90f, 70f))
                for (y in top.toInt() until WATER) {
                    val mist = (y - top) / (WATER - top)
                    base.put(x, y, col("#1a2c50").mix(col("#4a6a98"), 0.3f + 0.5f * mist).scale(1f - layer * 0.18f), 2f)
                }
            }
        }
    }

    private fun buildWater() {
        for (y in WATER until QROWS) {
            val d = (y - WATER) / (QROWS - WATER).toFloat()
            for (x in 0 until QCOLS) base.put(x, y, water.mix(col("#02060e"), d * 0.7f), 2f)
        }
    }

    private fun buildLand() {
        for (y in WATER until QROWS) {
            for (x in 0 until QCOLS) {
                if (!land[y * QCOLS + x]) continue
                val edge = min(abs(x - islandEdge(y)), abs(x - bankRight(y)))
                val n = lat.at(x * 0.6f, y * 1.3f)
                val c =
                    col("#04100a")
                        .mix(col("#12301e"), 0.4f + 0.5f * n)
                        .mix(col("#3a7a4a"), 0.25f * clamp01(1f - edge / 3f) * n)
                base.put(x, y, c, 2f, if (n > 0.78f) '"' else NONE)
            }
        }
        // A raked gravel garden with a rock, rings running out from it.
        for (y in 38 until QROWS) {
            for (x in 0 until 66) {
                if (!land[y * QCOLS + x]) continue
                val r = dist(x + 0.5f, y + 0.5f, 34f, 43f)
                if (r < 5f) continue
                if (fract(r / 3f) < 0.26f) base.put(x, y, col("#a8b0be").scale(0.55f), 1f, '─')
            }
        }
        base.ellipse(34f, 43f, 4.5f, 2.2f) { a, b ->
            col("#4a525e").mix(
                col("#a8b0be"),
                clamp01(0.3f - a * 0.3f - b * 0.4f),
            )
        }
        base.ellipse(40f, 45f, 2.4f, 1.1f) { a, _ -> col("#4a525e").mix(col("#a8b0be"), clamp01(0.3f - a * 0.4f)) }
    }

    private fun buildBamboo() {
        for (k in 0 until 6) {
            val x = 3 + k * 3 + (k % 2)
            val top = 6 + (k * 5) % 9
            for (y in top until 41) {
                base
                    .put(
                        x,
                        y,
                        col("#2a6a3a").mix(col("#6aaa5a"), 0.2f + 0.15f * (k % 3)),
                        2f,
                        if ((y + k) % 5 ==
                            0
                        ) {
                            '▄'
                        } else {
                            NONE
                        },
                    )
            }
        }
    }

    private fun buildPagoda() {
        val cx = PAGODA_X
        // A stone platform and steps.
        base.rect(cx - 17, 30, cx + 17, 32, 2f) { _, v -> col("#4a525e").mix(col("#a8b0be"), 0.4f * (1f - v)) }
        for (s in 0..1) base.rect(cx - 5 - s * 2, 33 + s - 1, cx + 5 + s * 2, 33 + s - 1, 2f) { _, _ -> col("#4a525e") }
        for (i in 0 until TIERS) {
            val b = tierBottom(i)
            val w = tierWidth(i)
            val left = (cx - w / 2f).roundToInt()
            val right = (cx + w / 2f).roundToInt()
            // The body: dark red walls, pillars, gold bands.
            for (y in b - 3 until b) {
                for (x in left..right) {
                    val pillar = (x - left) % 4 == 0
                    base.put(
                        x,
                        y,
                        wall
                            .mix(
                                col("#a04a50"),
                                0.2f * (x - left) / max(1f, w) + 0.1f * lat.at(x * 0.7f, y * 1f),
                            ).scale(if (pillar) 0.7f else 1f),
                        2f,
                    )
                }
            }
            for (x in left..right) base.put(x, b - 1, gold.scale(0.6f), 2f, '▄')
            // The roof: a flared trapezoid with upturned corners, moonlit along its right edge.
            val rw = w + 9f
            val rt = (b - 5).toFloat()
            val rb = b - 3.5f
            base.polygon(
                floatArrayOf(cx - rw / 2f - 1f, cx - rw / 2f + 2.5f, cx + rw / 2f - 2.5f, cx + rw / 2f + 1f),
                floatArrayOf(rb + 0.6f, rt, rt, rb + 0.6f),
            ) { x, y ->
                roof
                    .mix(
                        col("#5a8090"),
                        0.12f + 0.4f * clamp01((x - cx + rw / 2f) / rw) * (
                            if (y <=
                                rt + 0.6f
                            ) {
                                1.2f
                            } else {
                                0.6f
                            }
                        ),
                    ).scale(if ((x + y) % 2 == 0) 0.9f else 1f)
            }
            base.put((cx - rw / 2f - 2f).roundToInt(), (rb - 0.4f).roundToInt(), roof, 2f, '╱')
            base.put((cx + rw / 2f + 2f).roundToInt(), (rb - 0.4f).roundToInt(), col("#5a8090"), 2f, '╲')
        }
        // The finial: a pole with rings and a ball at the top.
        for (y in 0 until tierBottom(TIERS - 1) - 5) base.put(cx, y, gold.scale(0.8f), 2f, if (y % 2 == 0) '┼' else '│')
        base.put(cx, 0, gold, 2f, '●')
    }

    private fun buildBridge() {
        val x0 = 92
        val x1 = 138
        for (x in x0..x1) {
            val p = (x - x0) / (x1 - x0).toFloat()
            val deck = WATER - 1 - 5.5f * sin(p * 3.1416f)
            for (t in 0..1) base.put(x, (deck + t).roundToInt(), col("#a02a22").scale(0.9f - 0.25f * t), 2f)
            if (x % 3 == 0) {
                base.put(x, (deck - 1f).roundToInt(), col("#d84a3a"), 2f, '│')
                base.put(x, (deck - 2f).roundToInt(), col("#d84a3a"), 1f, '│')
            }
            base.put(x, (deck - 2f).roundToInt(), col("#d84a3a").scale(0.8f), 1f, '─')
            // The arch beneath the deck, an underside in shadow.
            val arch = deck + 2f
            base.put(x, arch.roundToInt(), col("#4a1a20"), 2f)
        }
    }

    private fun buildTree() {
        val rng = qrng(0, 1207)
        // A leaning trunk with two limbs.
        base.segment(170f, 33f, 166f, 22f, 1.8f, { s -> col("#1a1210").mix(col("#4a3a34"), clamp01(0.4f + s * 0.3f)) })
        base.segment(166f, 24f, 156f, 17f, 1.1f, { _ -> col("#1a1210") })
        base.segment(167f, 22f, 178f, 15f, 1.1f, { _ -> col("#1a1210") })
        for (k in 0 until 16) {
            val cx = 168f + (rng.float() - 0.5f) * 40f
            val cy = 14f + (rng.float() - 0.5f) * 11f
            val rad = 6f + rng.float() * 5f
            base.ellipse(cx, cy, rad, rad / ROW_U) { a, b ->
                col("#d8789a")
                    .mix(
                        pink,
                        clamp01(0.55f - a * 0.45f - b * 0.4f),
                    ).mix(Col(1f, 1f, 1f), clamp01(-a - b - 0.6f))
            }
        }
    }

    /** A stone lantern near the pagoda and one by the tree, each a stacked pillar with a lit cap. */
    private fun buildLanterns() {
        for (lx in intArrayOf(76, 147)) {
            base.rect(lx, 29, lx, 32, 2f) { _, _ -> col("#4a525e") }
            base.rect(lx - 1, 27, lx + 1, 28, 2f) { _, _ -> col("#a8b0be").scale(0.7f) }
            base.rect(lx - 2, 26, lx + 2, 26, 2f) { _, _ -> col("#4a525e") }
            base.rect(lx - 1, 25, lx + 1, 25, 2f) { _, _ -> col("#6a727e") }
        }
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(base)
        stars.draw(frame, u, 1f) { y -> 1f - y / 24f }
        clouds(u)
        lamps(u)
        bambooLeaves(u)
        blossom(u)
        mist(u)
        reflection(u)
        moonRoad(u)
        ripples(u)
        lilies(u)
        koi(u)
        petals(u)
        fireflies(u)
        frame.output(grid, palette)
    }

    /** Thin cloud drifting across the moon, cross-faded so the loop closes. */
    private fun clouds(u: Float) {
        for (y in 3 until 22) {
            for (x in 0 until QCOLS) {
                val i = y * QCOLS + x
                val n = lat.drift(x * 0.025f + y * 0.1f, y * 0.2f + 30f, u, 5f, 4)
                val dens = smooth(0.56f, 0.76f, n) * (1f - abs(y - 11f) / 11f) * 0.8f
                if (dens < 0.05f) continue
                val m = gauss(dist(x + 0.5f, y + 0.5f, MOON_X, MOON_Y), 0f, 22f)
                val c = col("#1a3060").mix(col("#a0b0d8"), 0.2f + 0.7f * m)
                frame.put(
                    x,
                    y,
                    Col(frame.r[i], frame.g[i], frame.b[i]).mix(c, min(1f, dens * 1.5f)),
                    max(
                        frame.cov[i],
                        0.4f + dens * 1.4f,
                    ),
                )
            }
        }
    }

    /** The paper lanterns hanging at the eaves, glowing and swaying, and the lit windows of the pagoda. */
    private fun lamps(u: Float) {
        val cx = PAGODA_X
        for (i in 0 until TIERS) {
            val b = tierBottom(i)
            val w = tierWidth(i)
            val rw = w + 9f
            val flick = 0.8f + 0.2f * sin(QTAU * (u * (3 + i) + i * 0.27f))
            for (side in 0..1) {
                val lx = if (side == 0) cx - rw / 2f - 1f else cx + rw / 2f + 1f
                val sw = 0.7f * sin(QTAU * (u * 2f + i * 0.2f + side * 0.5f))
                frame.put((lx + sw).roundToInt(), b - 2, col("#8a8e9a"), 1f, '│')
                frame.put((lx + sw).roundToInt(), b - 1, col("#d83a2a").mix(warm, 0.4f * flick), 2f, '●')
                frame.glow(lx + sw, b - 1f, 4f, warm, 0.3f * flick)
            }
            val left = (cx - w / 2f).roundToInt()
            for (wx in (left + 2) until (cx + w / 2f).roundToInt() step 4) {
                frame.put(wx, b - 2, warm.scale(0.7f + 0.3f * flick), 2f)
                frame.put(wx + 1, b - 2, warm.scale(0.7f + 0.3f * flick), 2f)
                frame.glow(wx + 1f, b - 2f, 3f, warm, 0.14f)
            }
        }
        frame.glow(cx.toFloat(), 1f, 5f, gold, 0.3f + 0.1f * sin(QTAU * u * 2f))
        for (lx in intArrayOf(76, 147)) {
            frame.put(lx, 27, warm.mix(Col(1f, 1f, 1f), 0.4f), 2f, '█')
            frame.glow(lx.toFloat(), 27f, 7f, warm, 0.32f + 0.08f * sin(QTAU * (u * 5f + lx * 0.1f)))
        }
        frame.glow(115f, 28f, 7f, col("#ff5a3a"), 0.14f)
    }

    private fun bambooLeaves(u: Float) {
        for (k in 0 until 6) {
            val x = 3 + k * 3 + (k % 2)
            val top = 6 + (k * 5) % 9
            for (l in 0 until 5) {
                val sw = sin(QTAU * (u * 3f + k * 0.2f + l * 0.12f))
                val lx = x + (if (l % 2 == 0) -1 else 1) * (2 + l / 2) + (sw * 1.4f).roundToInt()
                frame.put(lx, top + l * 2, col("#4a9a5a").scale(0.8f + 0.2f * sw), 1f, if (l % 2 == 0) '╱' else '╲')
            }
        }
    }

    /** The blossom canopy shimmering in the moonlight, each cluster brightening in turn. */
    private fun blossom(u: Float) {
        for (k in 0 until 60) {
            val a = QTAU * (u * 2f + k * 0.0618f * 7f)
            val x = 168f + (lat.at(k * 0.7f, 1f) - 0.5f) * 44f
            val y = 14f + (lat.at(k * 0.7f, 5f) - 0.5f) * 12f
            val br = 0.5f + 0.5f * sin(a)
            if (br > 0.7f) frame.dot(x, y, Col(1f, 0.92f, 0.96f), 1f, if (br > 0.9f) '*' else '·')
        }
    }

    private fun mist(u: Float) {
        for (y in 27 until WATER + 2) {
            val h = 1f - abs(y - 30f) / 4f
            for (x in 0 until QCOLS) {
                val n = lat.drift(x * 0.04f, y * 0.45f + 60f, u, -9f, 3)
                val d = (n - 0.4f) * 1.5f * h
                if (d > 0.02f) frame.haze(y * QCOLS + x, col("#7a98c8"), min(0.45f, d))
            }
        }
    }

    /** The mirror image of the sky, pagoda, bridge and tree in the lake, rippled by two crossing swells. */
    private fun reflection(u: Float) {
        frame.reflect(WATER, QROWS - WATER, col("#3a5a90"), 0.8f) { x, d ->
            (
                1.6f *
                    sin(x * 0.55f + d * 1.7f + QTAU * u * 2f) +
                    1.1f * sin(x * 0.21f - d * 0.9f - QTAU * u)
            ).roundToInt()
        }
        for (y in WATER until QROWS) {
            for (x in 0 until QCOLS) {
                val i = y * QCOLS + x
                if (!land[i]) continue
                frame.r[i] = base.r[i]
                frame.g[i] = base.g[i]
                frame.b[i] = base.b[i]
                frame.cov[i] = base.cov[i]
                frame.ch[i] = base.ch[i]
            }
        }
    }

    /** The moon's path on the water, a column of glints that breaks and joins with the swell. */
    private fun moonRoad(u: Float) {
        for (y in WATER + 1 until QROWS) {
            val d = (y - WATER) / (QROWS - WATER).toFloat()
            for (x in 0 until QCOLS) {
                if (land[y * QCOLS + x]) continue
                val road = gauss(x + 0.5f, MOON_X, 2.5f + d * 12f)
                val ripple = sin(x * 0.8f + y * 2.7f + QTAU * u * 2f) * 0.5f + 0.5f
                if (road * ripple > 0.36f) {
                    frame
                        .put(
                            x,
                            y,
                            moon.scale(0.55f + 0.45f * road),
                            1f,
                            if (ripple >
                                0.82f
                            ) {
                                '='
                            } else if (ripple > 0.6f) {
                                '-'
                            } else {
                                '·'
                            },
                        )
                }
            }
        }
    }

    private fun ripples(u: Float) {
        val spots = listOf(Pair(84f, 38f), Pair(118f, 36f), Pair(131f, 44f), Pair(100f, 42f), Pair(74f, 33f))
        for ((k, s) in spots.withIndex()) {
            val f = fract(u * 2f + k * 0.21f)
            val r = 1.5f + f * 8f
            val c = col("#9ab0e0").scale(1f - f)
            for (a in 0 until 14) {
                val ang = QTAU * a / 14f
                val px = s.first + cos(ang) * r
                val py = s.second + sin(ang) * r / ROW_U
                if (px.toInt() >= 0 && px.toInt() < QCOLS && py.toInt() >= WATER && py.toInt() < QROWS &&
                    !land[py.toInt() * QCOLS + px.toInt()]
                ) {
                    frame.dot(
                        px,
                        py,
                        c,
                        1f,
                        if (abs(sin(ang)) > 0.7f) {
                            '-'
                        } else if (cos(ang) > 0f) {
                            ')'
                        } else {
                            '('
                        },
                    )
                }
            }
        }
    }

    private fun lilies(u: Float) {
        val pads = listOf(Pair(96f, 44f), Pair(121f, 43f), Pair(140f, 39f), Pair(80f, 36f), Pair(106f, 38f))
        for ((k, p) in pads.withIndex()) {
            val bob = 0.35f * sin(QTAU * (u * 2f + k * 0.2f))
            frame.ellipse(p.first, p.second + bob, 3.2f, 1.1f) { a, _ ->
                col("#12301e").mix(
                    col("#3a7a4a"),
                    clamp01(0.6f - a * 0.4f),
                )
            }
            if (k % 2 == 0) {
                val open = 0.5f + 0.5f * sin(QTAU * (u + k * 0.17f))
                frame.put(
                    p.first.toInt(),
                    (p.second + bob).toInt(),
                    pink.mix(Col(1f, 1f, 1f), 0.3f * open),
                    2f,
                    if (open >
                        0.6f
                    ) {
                        '*'
                    } else {
                        '+'
                    },
                )
                frame.glow(p.first, p.second, 4f, pink, 0.1f + 0.08f * open)
            }
        }
    }

    /** Three koi circling the pond, each a head and a string of body cells whose tail beats side to side. */
    private fun koi(u: Float) {
        val cols = listOf(col("#ff7a2a"), col("#f0f0e0"), col("#e8a030"))
        for (k in 0 until KOI) {
            val dir = if (k == 1) -1f else 1f
            val cx = 110f + k * 2f
            val rx = 26f + k * 4f
            val ry = 3f + k * 0.5f
            val a0 = QTAU * (u * dir + k / KOI.toFloat())
            for (s in 0 until 8) {
                val a = a0 - dir * s * 0.085f
                val tail = if (s > 4) 0.9f * (s - 4) * sin(QTAU * (u * 8f) - s) else 0f
                val x = cx + cos(a) * rx
                val y = 41f + sin(a) * ry + tail * 0.35f
                if (x.toInt() < 0 || x.toInt() >= QCOLS || y.toInt() < WATER || y.toInt() >= QROWS ||
                    land[y.toInt() * QCOLS + x.toInt()]
                ) {
                    continue
                }
                val c = cols[k].scale(1f - s * 0.05f).mix(if (k == 1 && s % 3 == 1) col("#ff7a2a") else cols[k], 0.5f)
                frame.dot(
                    x,
                    y,
                    c,
                    2f,
                    if (s == 0) {
                        '●'
                    } else if (s < 5) {
                        '█'
                    } else if (s < 7) {
                        '▓'
                    } else {
                        '▒'
                    },
                )
            }
        }
    }

    /** Petals falling from the tree and landing on the water, each on its own sway. */
    private fun petals(u: Float) {
        for (k in 0 until PETALS) {
            val f = fract(u + petalPhase[k])
            val y = petalY[k] + f * (QROWS - 2f - petalY[k])
            val x = petalX[k] - f * 46f + 5f * sin(QTAU * (f * 3f + petalPhase[k]))
            if (x < 0f || x >= QCOLS) continue
            val onWater = y > WATER
            val c = pink.scale(if (onWater) 0.7f else 1f)
            frame.dot(
                x,
                y,
                c,
                1f,
                if (k % 3 == 0) {
                    '*'
                } else if (k % 3 == 1) {
                    ','
                } else {
                    '·'
                },
            )
        }
    }

    private fun fireflies(u: Float) {
        for (k in 0 until FIREFLIES) {
            val x = flyX[k] + 9f * sin(QTAU * (flyA[k] * u + flyP[k]))
            val y = flyY[k] + 3f * sin(QTAU * (flyB[k] * u + flyP[k] * 2f))
            val pulse = 0.5f + 0.5f * sin(QTAU * (u * (2 + k % 3) + flyP[k] * 5f))
            if (pulse < 0.3f) continue
            frame.dot(x, y, col("#9aff8a").mix(col("#ffe070"), 0.5f).scale(0.6f + 0.4f * pulse), 2f, '●')
            frame.glow(x, y, 3f, col("#c8ff8a"), 0.25f * pulse)
        }
    }
}

/**
 * A pagoda in a moonlit garden. A five-tier pagoda with glowing windows and swaying paper lanterns stands on a
 * stone platform beside a raked gravel garden, a red moon bridge arches over a still lake that mirrors it, the moon
 * and the thin cloud passing over it, and a glittering moon path runs across the water. Koi circle among lily pads,
 * ripples open and fade, fireflies drift, bamboo sways and petals fall from a blossoming tree onto the lake. The seed
 * sets the stars, the clouds and the mist.
 */
public fun pagodaMoonGardenPiece(seed: Int = 0): AsciiPiece {
    val scene = MoonGarden(seed)
    return asciiPiece(
        name = "pagoda moon garden",
        ground = Rgb.fromHex("#02040c"),
        category = "scenes",
        cols = QCOLS,
        rows = QROWS,
        fps = 15,
        still = 4f,
        loop = LOOP,
        note = "a lit pagoda and moon bridge mirrored in a lake, koi, fireflies and falling blossom under a full moon",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * A pagoda and moon bridge mirrored in a moonlit lake, with koi, fireflies and falling blossom.
 *
 * @param seed sets the stars, the clouds and the mist.
 */
@Composable
public fun AsciiPagodaMoonGarden(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A lit pagoda and a red moon bridge mirrored in a lake under a full moon, with koi",
) {
    val piece = remember(seed) { pagodaMoonGardenPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
