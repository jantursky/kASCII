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

private const val LOOP = 18f
private const val SUN_X = 36f
private const val SUN_Y = 8f
private const val LOW_X = 26f
private const val LOW_Y = 31f
private const val HIGH_X = 152f
private const val HIGH_Y = 17f
private const val CARS = 3
private const val SPINDRIFT = 46

private class CableCar(
    seed: Int,
) {
    private val lat = QLattice(seed, 1101)
    private val base = QFrame()
    private val frame = QFrame()
    private val palette: QPalette
    private val farTop = FloatArray(QCOLS)
    private val midTop = FloatArray(QCOLS)
    private val nearTop = FloatArray(QCOLS)
    private val snow = col("#f4f8ff")
    private val snowShade = col("#8aa8d8")
    private val carCols = listOf(col("#d8342a"), col("#f0c030"), col("#2a6ad8"))
    private val steel = col("#3a3e4a")
    private val driftPhase = FloatArray(SPINDRIFT)
    private val driftRow = FloatArray(SPINDRIFT)

    /** Cable y at a distance [p] (0..1) from the low station, with [sag] rows of droop in each span between towers. */
    private fun cableY(
        p: Float,
        sag: Float,
    ): Float {
        val stops = floatArrayOf(0f, 0.36f, 0.72f, 1f)
        var s = 0
        while (s < 2 && p > stops[s + 1]) s++
        val q = (p - stops[s]) / (stops[s + 1] - stops[s])
        val y0 = LOW_Y + (HIGH_Y - LOW_Y) * stops[s]
        val y1 = LOW_Y + (HIGH_Y - LOW_Y) * stops[s + 1]
        return y0 + (y1 - y0) * q + sag * 4f * q * (1f - q)
    }

    private fun cableX(p: Float): Float = LOW_X + (HIGH_X - LOW_X) * p

    init {
        val rng = qrng(seed, 1103)
        for (k in 0 until SPINDRIFT) {
            driftPhase[k] = rng.float()
            driftRow[k] = rng.float()
        }
        for (x in 0 until QCOLS) {
            val xf = x.toFloat()
            val ridge = 1f - abs(2f * lat.fbm(xf * 0.03f + 2f, 4f, 4) - 1f)
            farTop[x] =
                24f - 11f * ridge * (0.45f + 0.55f * gauss(xf, 150f, 80f)) + 4f * (1f - smooth(0f, 60f, xf)) * ridge
            val peaks = 30f - 24f * gauss(xf, 118f, 36f) - 8f * gauss(xf, 64f, 22f) - 5f * gauss(xf, 176f, 14f)
            midTop[x] = max(5f, peaks + 5f * (lat.fbm(xf * 0.09f, 8f, 4) - 0.5f) + 2f * (lat.at(xf * 0.4f, 1f) - 0.5f))
            nearTop[x] =
                40f - 6f * gauss(xf, 22f, 30f) + 6f * smooth(70f, 191f, xf) + 3f * (lat.fbm(xf * 0.06f, 12f, 3) - 0.5f)
        }
        buildSky()
        buildFar()
        buildMid()
        buildHighStation()
        buildNear()
        buildLowStation()
        buildTowers()
        palette =
            QPalette(
                ramp(10, col("#2a6ac0"), col("#5a9ad8"), col("#a8d4f0"), col("#e8f4ff")) +
                    ramp(8, col("#4a5a7a"), col("#8a9aba"), col("#c8d8ee")) +
                    ramp(9, col("#1a2030"), col("#4a4a58"), col("#7a6a60"), col("#b0a090")) +
                    ramp(7, snowShade, col("#c8d8f0"), snow) +
                    ramp(8, col("#08180e"), col("#1a4a28"), col("#4a8a3a")) +
                    ramp(6, col("#2a1a10"), col("#6a4a2a"), col("#b08a50")) +
                    tones(carCols[0], 6) +
                    tones(carCols[1], 6) +
                    tones(carCols[2], 6) +
                    tones(col("#ffe8a0"), 6) +
                    listOf(steel, col("#1a1c24"), col("#8a8e9a"), Col(1f, 1f, 1f), col("#c0c4d0"), col("#201814")),
            )
    }

    private fun buildSky() {
        for (y in 0 until QROWS) {
            val c =
                col("#2a6ac0").mix(col("#a8d4f0"), smooth(0f, 28f, y.toFloat())).mix(
                    col("#e8f4ff"),
                    smooth(22f, 36f, y.toFloat()) * 0.7f,
                )
            for (x in 0 until QCOLS) base.put(x, y, c, 1f + 0.35f * smooth(0f, 26f, y.toFloat()))
        }
        base.glow(SUN_X, SUN_Y, 26f, col("#fff4c0"), 0.3f)
        base.ellipse(SUN_X, SUN_Y, 6f, 6f / ROW_U) { _, _ -> col("#fffbe0") }
    }

    private fun buildFar() {
        for (x in 0 until QCOLS) {
            for (y in farTop[x].toInt() until QROWS) {
                val d = (y - farTop[x]) / 14f
                val lit = (farTop[max(0, x - 1)] - farTop[min(QCOLS - 1, x + 1)]) * 0.5f
                val c = col("#7a8aaa").mix(col("#c0d0e8"), clamp01(0.4f + lit * 0.5f - d * 0.4f))
                base.put(x, y, if (y - farTop[x] < 2f) snowShade.mix(Col(1f, 1f, 1f), 0.4f) else c, 2f)
            }
        }
    }

    private fun buildMid() {
        for (x in 0 until QCOLS) {
            val top = midTop[x]
            for (y in top.toInt() until QROWS) {
                val depth = y - top
                val lit = (midTop[max(0, x - 2)] - midTop[min(QCOLS - 1, x + 2)]) * 0.18f
                val strata = lat.fbm(x * 0.12f + y * 0.08f, y * 0.45f, 3)
                val k = clamp01(0.45f + lit + 0.4f * (strata - 0.5f) - 0.014f * depth)
                val snowLine = 17f + 5f * (lat.fbm(x * 0.1f, 20f, 3) - 0.5f) + 3f * (strata - 0.5f)
                val c =
                    if (y < snowLine) {
                        snowShade.mix(snow, clamp01(0.45f + lit * 1.2f + 0.3f * (strata - 0.3f)))
                    } else {
                        col("#1a2030").mix(col("#7a6a60"), k).mix(col("#c0a890"), clamp01(k - 0.7f) * 2f)
                    }
                base.put(x, y, c, 2f, if (y - top < 1f && fract(top) > 0.5f) '▄' else NONE)
            }
        }
        // Haze between the ranges, thick low and clear above.
        for (y in 14 until QROWS) {
            for (x in 0 until QCOLS) base.haze(y * QCOLS + x, col("#a8c4e0"), 0.34f * smooth(14f, 34f, y.toFloat()))
        }
    }

    private fun buildHighStation() {
        base.rect(HIGH_X.toInt() - 7, HIGH_Y.toInt() + 1, HIGH_X.toInt() + 8, HIGH_Y.toInt() + 6, 2f) { _, v ->
            col("#8a8e9a").mix(
                col("#c0c4d0"),
                1f - v,
            )
        }
        base.rect(HIGH_X.toInt() - 8, HIGH_Y.toInt(), HIGH_X.toInt() + 9, HIGH_Y.toInt(), 2f) { _, _ -> col("#3a3e4a") }
        for (k in 0 until 6) base.put(HIGH_X.toInt() - 5 + k * 3, HIGH_Y.toInt() + 3, col("#ffe8a0"), 2f)
        base.rect(HIGH_X.toInt() + 1, HIGH_Y.toInt() - 6, HIGH_X.toInt() + 1, HIGH_Y.toInt(), 2f) { _, _ -> steel }
    }

    private fun buildNear() {
        for (x in 0 until QCOLS) {
            for (y in nearTop[x].toInt() until QROWS) {
                val depth = (y - nearTop[x]) / 9f
                val n = lat.at(x * 0.5f, y * 0.9f)
                val lit = clamp01(0.6f - depth * 0.5f + 0.25f * (n - 0.5f))
                base.put(x, y, col("#08180e").mix(col("#2a6a30"), lit).mix(col("#6a9a40"), clamp01(lit - 0.6f)), 2f)
            }
        }
        // Spruce trees along the slope, each a stack of dark triangles with its left edge in the sun.
        val rng = qrng(0, 1105)
        var x = 2
        while (x < QCOLS - 2) {
            val ground = nearTop[x] + 1f
            val h = 4 + rng.int(5)
            if (ground < 47f && x !in (LOW_X.toInt() - 8)..(LOW_X.toInt() + 12)) {
                base.polygon(
                    floatArrayOf(x - 2f - h / 4f, x + 0.5f, x + 3f + h / 4f),
                    floatArrayOf(ground, ground - h, ground),
                ) { px, py ->
                    val a = (px - x) / (2f + h / 4f)
                    col(
                        "#0a2a14",
                    ).mix(col("#4a9a3a"), clamp01(0.4f - a * 0.5f + (py - ground + h) / (h * 2f))).scale(0.8f)
                }
                base.put(x, ground.toInt() + 1, col("#2a1a10"), 2f)
            }
            x += 2 + rng.int(4)
        }
    }

    private fun buildLowStation() {
        val x = LOW_X.toInt()
        val y = LOW_Y.toInt()
        base.rect(x - 8, y + 1, x + 9, y + 8, 2f) { u, v ->
            col("#6a4a2a").mix(
                col("#b08a50"),
                v * 0.5f + 0.2f * (u * 9f % 1f),
            )
        }
        base.polygon(floatArrayOf(x - 10f, x + 0.5f, x + 11f), floatArrayOf(y + 1.5f, y - 3.5f, y + 1.5f)) { px, py ->
            col("#2a1a14")
                .mix(
                    col("#8a3a2a"),
                    clamp01(0.3f + (px - x + 10f) / 40f),
                ).scale(if ((px + py.toInt()) % 3 == 0) 0.85f else 1f)
        }
        base.rect(x - 2, y + 4, x + 2, y + 8, 2f) { _, _ -> col("#201814") }
        base.rect(x - 6, y + 3, x - 4, y + 4, 2f) { _, _ -> col("#ffe8a0") }
        base.rect(x + 4, y + 3, x + 6, y + 4, 2f) { _, _ -> col("#ffe8a0") }
    }

    /** Two lattice towers holding the cables, braced with crossing struts. */
    private fun buildTowers() {
        for (p in floatArrayOf(0.36f, 0.72f)) {
            val tx = cableX(p).toInt()
            val top = cableY(p, 0f).toInt()
            val bottom = nearTop[tx].toInt() + 1
            val height = bottom - top
            for (y in top..bottom) {
                val f = (y - top) / max(1f, height.toFloat())
                val half = 0.8f + 3.2f * f
                base.put((tx - half).roundToInt(), y, steel, 2f, '╱')
                base.put((tx + half).roundToInt(), y, steel, 2f, '╲')
                if ((y - top) % 3 == 0) {
                    for (x in (tx - half).roundToInt() + 1 until (tx + half).roundToInt()) {
                        base.put(
                            x,
                            y,
                            steel,
                            1f,
                            if ((
                                    x +
                                        y
                                ) %
                                2 ==
                                0
                            ) {
                                '╲'
                            } else {
                                '╱'
                            },
                        )
                    }
                }
            }
            base.rect(tx - 3, top - 1, tx + 3, top - 1, 2f) { _, _ -> col("#1a1c24") }
        }
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(base)
        sunRays(u)
        clouds(u, 0)
        eagle(u)
        spindrift(u)
        clouds(u, 1)
        cables()
        for (c in 0 until CARS) {
            car(u, c, true)
            car(u, c, false)
        }
        flag(u)
        wheel(u)
        frame.output(grid, palette)
    }

    private fun sunRays(u: Float) {
        for (k in 0 until 12) {
            val a = QTAU * (k + u) / 12f + 0.2f
            for (s in 6 until 50) {
                val x = SUN_X + cos(a) * s * 1.7f
                val y = SUN_Y + sin(a) * s * 1.7f / ROW_U
                if (y < 0f || y >= 30f || x < 0f || x >= QCOLS) continue
                val i = y.toInt() * QCOLS + x.toInt()
                if (frame.cov[i] > 1.4f) continue
                frame.light(i, col("#fff4c0"), 0.07f * (1f - s / 50f))
            }
        }
    }

    /** Two cloud decks, one behind the peaks and one drifting in front, cross-faded so they close the loop. */
    private fun clouds(
        u: Float,
        layer: Int,
    ) {
        val rows = if (layer == 0) 3..16 else 26..38
        for (y in rows) {
            val mid = if (layer == 0) 9.5f else 32f
            val half = if (layer == 0) 7f else 6f
            for (x in 0 until QCOLS) {
                val i = y * QCOLS + x
                if (layer == 0 && frame.cov[i] > 1.4f) continue
                val n =
                    lat.drift(
                        x * 0.03f + y * 0.09f + layer * 5f,
                        y * 0.21f + layer * 9f,
                        u,
                        (
                            if (layer ==
                                0
                            ) {
                                5f
                            } else {
                                -8f
                            }
                        ),
                        4,
                    )
                val dens = smooth(0.5f, 0.72f, n) * clamp01(1f - abs(y - mid) / half) * (if (layer == 0) 1f else 0.85f)
                if (dens < 0.04f) continue
                val under = clamp01((y - mid + half) / (2f * half))
                val c = Col(1f, 1f, 1f).mix(col("#a8bcd8"), under * 0.55f)
                frame.put(
                    x,
                    y,
                    Col(frame.r[i], frame.g[i], frame.b[i]).mix(c, min(1f, dens * 1.6f)),
                    if (dens <
                        0.25f
                    ) {
                        0.5f + dens * 2f
                    } else {
                        1f + 1.2f * dens
                    },
                )
            }
        }
    }

    /** An eagle wheeling on a wide thermal circle, wings flat, tipping as it turns. */
    private fun eagle(u: Float) {
        val a = QTAU * u
        val x = 84f + cos(a) * 34f
        val y = 11f + sin(a) * 3f
        val bank = if (sin(a) > 0f) 0 else 1
        val c = col("#201814")
        val xi = x.toInt()
        val yi = y.toInt()
        if (cos(a) > 0f) {
            frame.text(xi - 5, yi + bank, "─╲_", c)
            frame.text(xi + 1, yi + bank, "_╱─", c)
        } else {
            frame.text(xi - 5, yi + bank, "─╱─", c)
            frame.text(xi + 1, yi + bank, "─╲─", c)
        }
        frame.put(xi, yi, col("#6a4a2a"), 2f, '●')
        frame.put(xi, yi + 1, c, 1f, 'v')
    }

    /** Snow blown off the main ridge in long streamers, all running with the wind. */
    private fun spindrift(u: Float) {
        for (k in 0 until SPINDRIFT) {
            val f = fract(u * 2f + driftPhase[k])
            val sx = 108f + driftRow[k] * 20f
            val x = sx + f * 38f
            val top = midTop[sx.toInt().coerceIn(0, QCOLS - 1)]
            val y = top - 0.5f - f * 3f + 1.2f * sin(QTAU * (f * 2f + driftRow[k]))
            val k2 = (1f - f) * smooth(0f, 0.08f, f)
            if (k2 < 0.2f) continue
            frame.dot(x, y, snow.scale(0.7f + 0.3f * k2), 1f, if (k2 > 0.7f) '*' else '·')
        }
    }

    /** The two cables, each running through the tower tops and sagging between them. */
    private fun cables() {
        for (side in 0..1) {
            val off = side * 2.2f
            var prevX = LOW_X
            var prevY = LOW_Y + off
            for (s in 1..60) {
                val p = s / 60f
                val x = cableX(p)
                val y = cableY(p, 1.3f) + off
                frame.line(prevX, prevY, x, y, steel.mix(col("#c0c4d0"), 0.35f), 1f)
                prevX = x
                prevY = y
            }
        }
    }

    /** One cabin hanging from a cable: the upper cable climbs, the lower one descends, spaced evenly round the loop. */
    private fun car(
        u: Float,
        k: Int,
        up: Boolean,
    ) {
        val f = fract(u + k / CARS.toFloat() + (if (up) 0f else 0.5f / CARS))
        val p = if (up) 0.06f + 0.88f * f else 0.94f - 0.88f * f
        val off = if (up) 0f else 2.2f
        val x = cableX(p)
        val y = cableY(p, 1.3f) + off
        val sway = 0.9f * sin(QTAU * (u * 3f + k * 0.37f + (if (up) 0f else 0.5f)))
        val body = carCols[(k + (if (up) 0 else 1)) % CARS]
        val bx = x.toInt()
        val by = y.toInt()
        frame.put(bx, by + 1, steel, 1f, '│')
        frame.put(bx + sway.roundToInt(), by + 2, steel, 1f, '│')
        val cx = bx - 4 + sway.roundToInt()
        val cy = by + 3
        frame.text(cx, cy, "▄▄▄▄▄▄▄▄▄", body.mix(Col(1f, 1f, 1f), 0.25f))
        frame.rect(cx, cy + 1, cx + 8, cy + 3, 2f) { u2, v ->
            body.scale(0.75f + 0.25f * (1f - v)).mix(
                col("#ffffff"),
                0.1f * u2,
            )
        }
        for (w in 0 until 3) {
            frame.rect(
                cx + 1 + w * 3,
                cy + 1,
                cx + 2 + w * 3,
                cy + 1,
                2f,
            ) { _, _ -> col("#a8d4f0").mix(col("#ffe8a0"), 0.3f) }
        }
        for (w in 0 until 3) {
            if ((k + w + (if (up) 0 else 1)) % 3 !=
                0
            ) {
                frame.put(cx + 1 + w * 3, cy + 1, col("#201814"), 2f, '●')
            }
        }
        frame.text(cx, cy + 4, "▀▀▀▀▀▀▀▀▀", body.scale(0.45f))
        frame.put(bx + sway.roundToInt(), cy - 1, steel, 1f, '┬')
        if (sin(QTAU * (u * 2f + k * 0.2f)) > 0.8f) frame.put(cx + 1, cy + 1, Col(1f, 1f, 1f), 2f, '*')
    }

    private fun flag(u: Float) {
        val px = HIGH_X.toInt() + 1
        for (k in 1..8) {
            val y = HIGH_Y.toInt() - 6 + (1.0f * sin(QTAU * (u * 3f - k / 8f))).roundToInt()
            frame.put(px + k, y, col("#d8342a"), 2f, '▀')
            frame.put(px + k, y + 1, if (k < 3) Col(1f, 1f, 1f) else col("#d8342a"), 2f, '▄')
        }
    }

    /** The drive wheel of the high station turning, its spokes catching the light. */
    private fun wheel(u: Float) {
        val cx = HIGH_X + 6f
        val cy = HIGH_Y + 3f
        for (k in 0 until 4) {
            val a = QTAU * (u * 6f + k / 4f)
            frame.dot(cx + cos(a) * 2.2f, cy + sin(a) * 1f, col("#c0c4d0"), 2f, '█')
        }
        frame.put(cx.toInt(), cy.toInt(), steel, 2f, '●')
    }
}

/**
 * A cable car crossing a mountain valley. Two steel cables run from a chalet station on the forested slope, over two
 * lattice towers, to a station on the snowy ridge, and cabins hang from them swaying, three climbing and three
 * descending, passing mid-span. A sun with turning rays lights three ranges of peaks, cloud decks drift in front and
 * behind them, an eagle wheels on the thermals, snow streams off the main ridge, the flag flaps and the drive wheel
 * turns. The seed sets the ridges, the clouds and the drifts.
 */
public fun mountainCableCarPiece(seed: Int = 0): AsciiPiece {
    val scene = CableCar(seed)
    return asciiPiece(
        name = "mountain cable car",
        ground = Rgb.fromHex("#0a1830"),
        category = "scenes",
        cols = QCOLS,
        rows = QROWS,
        fps = 15,
        still = 5f,
        loop = LOOP,
        note = "cabins on two cables over a valley of snow peaks, an eagle and drifting clouds",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * A cable car crossing a mountain valley under snow peaks, with an eagle, drifting clouds and blowing snow.
 *
 * @param seed sets the ridges, the clouds and the drifts.
 */
@Composable
public fun AsciiMountainCableCar(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "Cable car cabins crossing a mountain valley beneath snowy peaks",
) {
    val piece = remember(seed) { mountainCableCarPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
