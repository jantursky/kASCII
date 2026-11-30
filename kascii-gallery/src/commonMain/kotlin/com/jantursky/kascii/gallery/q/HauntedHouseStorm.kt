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
import kotlin.math.sin

private const val LOOP = 14f
private const val MOON_X = 158f
private const val MOON_Y = 9f
private const val HOUSE_X = 56
private const val RAIN = 300
private const val BATS = 9
private const val TREE_X = 22f
private const val TREE_Y = 40f

private class Haunted(
    seed: Int,
) {
    private val lat = QLattice(seed, 901)
    private val base = QFrame()
    private val frame = QFrame()
    private val palette: QPalette
    private val hillTop = FloatArray(QCOLS)
    private val rainX = FloatArray(RAIN)
    private val rainPhase = FloatArray(RAIN)
    private val rainRate = IntArray(RAIN)
    private val boltX = FloatArray(2)
    private val boltPath = Array(2) { FloatArray(40) }
    private val wallDark = col("#080a16")
    private val roofCol = col("#10142a")
    private val glowCol = col("#e8d060")
    private val sick = col("#9af0a8")
    private val moonCol = col("#d8f0d0")
    private val flashCol = col("#bcd0ff")
    private val ghostCol = col("#b8f0f0")

    init {
        for (x in 0 until QCOLS) {
            hillTop[x] =
                41f - 7f * gauss(x.toFloat(), 80f, 46f) + 1.4f * (lat.fbm(x * 0.07f, 3f, 3) - 0.5f)
        }
        val rng = qrng(seed, 903)
        for (k in 0 until RAIN) {
            rainX[k] = rng.float() * (QCOLS + 40)
            rainPhase[k] = rng.float()
            rainRate[k] = 3 + rng.int(3)
        }
        for (b in 0..1) {
            boltX[b] = 118f + b * 46f + rng.float() * 10f
            for (s in 0 until 40) boltPath[b][s] = (rng.float() - 0.5f) * 5f
        }
        buildSky()
        buildGround()
        buildHouse()
        buildFence()
        palette =
            QPalette(
                ramp(10, col("#02040c"), col("#0c1424"), col("#223a48"), col("#52707a")) +
                    ramp(8, col("#04060e"), col("#1a2236"), col("#4a5a7a")) +
                    ramp(6, col("#050810"), col("#10142a"), col("#2a3050")) +
                    ramp(7, col("#04080a"), col("#10241c"), col("#2a4a38")) +
                    tones(glowCol, 7) +
                    tones(sick, 7) +
                    ramp(5, col("#6a8a60"), moonCol, Col(1f, 1f, 1f)) +
                    tones(flashCol, 7) +
                    tones(ghostCol, 6) +
                    listOf(
                        col("#ff9a3a"),
                        col("#3a2a5a"),
                        col("#6a4a8a"),
                        col("#8a96a8"),
                        col("#e8f0ff"),
                        col("#1a1a22"),
                    ),
            )
    }

    private fun buildSky() {
        for (y in 0 until QROWS) {
            val c = col("#02040c").mix(col("#2e5058"), smooth(0f, 36f, y.toFloat()))
            for (x in 0 until QCOLS) base.put(x, y, c, 0.2f + 0.45f * smooth(6f, 36f, y.toFloat()))
        }
        base.glow(MOON_X, MOON_Y, 22f, col("#4a7a70"), 0.34f)
        base.ellipse(MOON_X, MOON_Y, 8f, 8f / ROW_U) { a, b ->
            moonCol.scale(0.78f + 0.22f * clamp01(-a - b)).mix(col("#6a8a60"), 0.45f * lat.at(a * 3f + 9f, b * 3f))
        }
    }

    private fun buildGround() {
        for (x in 0 until QCOLS) {
            for (y in hillTop[x].toInt() until QROWS) {
                val depth = (y - hillTop[x]) / 10f
                val grass = lat.at(x * 0.9f, y * 1.7f)
                val c = col("#04080a").mix(col("#10241c"), clamp01(0.7f - depth * 0.5f) * (0.5f + 0.5f * grass))
                base.put(x, y, c, 2f, if (grass > 0.7f && y - hillTop[x] < 3f) '"' else NONE)
            }
        }
        // A pale path winding from the gate to the porch.
        for (y in 38 until QROWS) {
            val p = (y - 38f) / 9f
            val cx = 78f + 12f * sin(p * 2.4f + 0.2f) * (1f - p) + p * 6f
            for (x in (cx - 3f - p * 3f).toInt()..(cx + 3f + p * 3f).toInt()) {
                base.put(x, y, col("#1a2236").mix(col("#4a5a7a"), 0.25f + 0.2f * lat.at(x * 0.8f, y * 1.2f)), 2f)
            }
        }
        // Tombstones in the grass.
        for ((tx, ty) in listOf(Pair(34, 42), Pair(42, 44), Pair(132, 42), Pair(146, 44), Pair(158, 41))) {
            base.rect(tx, ty - 1, tx + 3, ty + 2, 2f) { _, v -> col("#2a3050").mix(col("#4a5a7a"), 0.3f * (1f - v)) }
            base.put(tx + 1, ty - 2, col("#2a3050"), 2f, '▄')
            base.put(tx + 2, ty - 2, col("#2a3050"), 2f, '▄')
            base.put(tx + 1, ty, col("#10142a"), 2f, '+')
        }
    }

    private fun groundY(x: Int): Int = hillTop[x.coerceIn(0, QCOLS - 1)].toInt()

    private fun buildHouse() {
        val left = HOUSE_X
        val right = 100
        val floor = groundY(78) + 1
        for (y in 21..floor) {
            for (x in left..right) {
                val board = if (y % 2 == 0) 0.9f else 1f
                val lit = 0.12f * (x - left) / (right - left).toFloat()
                base.put(x, y, wallDark.mix(col("#2a3050"), lit + 0.06f * lat.at(x * 0.5f, y * 0.8f)).scale(board), 2f)
            }
        }
        // Main gable roof, shingled, with its lit right edge and a chimney.
        base.polygon(floatArrayOf(52f, 78f, 105f), floatArrayOf(21.5f, 8.5f, 21.5f)) { x, y ->
            roofCol
                .mix(col("#2a3050"), 0.15f + 0.3f * clamp01((x - 60f) / 45f))
                .scale(if ((x + y) % 3 == 0) 0.8f else 1f)
        }
        base.rect(90, 6, 94, 15, 2f) { _, v -> col("#10142a").mix(col("#2a3050"), 0.2f + 0.2f * v) }
        base.rect(89, 5, 95, 5, 2f) { _, _ -> col("#1a2236") }
        // The tower with a pointed roof on the right.
        for (y in 13..floor) {
            for (x in 101..113) base.put(x, y, wallDark.mix(col("#2a3050"), 0.1f + 0.12f * (x - 101) / 12f), 2f)
        }
        base.polygon(floatArrayOf(98f, 107f, 116f), floatArrayOf(13.5f, 0.2f, 13.5f)) { x, y ->
            roofCol
                .mix(col("#3a4468"), 0.2f + 0.35f * clamp01((x - 100f) / 14f))
                .scale(if ((x + y) % 2 == 0) 0.85f else 1f)
        }
        base.put(107, 0, col("#8a96a8"), 2f, '│')
        // Porch: a roof on two posts over the door, and steps.
        base.rect(72, 28, 86, 28, 2f) { _, _ -> col("#1a2236") }
        base.rect(73, 29, 73, floor, 2f) { _, _ -> col("#10142a") }
        base.rect(85, 29, 85, floor, 2f) { _, _ -> col("#10142a") }
        base.rect(76, 30, 81, floor, 2f) { _, v -> col("#3a2410").scale(0.6f + 0.3f * v) }
        for (s in 0..2) base.rect(74 + s, floor + s, 84 - s, floor + s, 2f) { _, _ -> col("#2a3050") }
        // Window frames, every pane dark until lit.
        for (row in 0..1) {
            for (colm in 0..3) {
                if (row == 1 && colm in 1..2) continue
                base.rect(60 + colm * 10, 23 + row * 6, 64 + colm * 10, 26 + row * 6, 1.6f) { _, _ -> col("#04060e") }
            }
        }
        for (y in intArrayOf(16, 22)) base.rect(105, y, 108, y + 3, 1.6f) { _, _ -> col("#04060e") }
    }

    private fun buildFence() {
        for (x in 4 until 188 step 3) {
            if (x in 66..92) continue
            val y = groundY(x)
            base.put(x, y - 3, col("#2a3050"), 1f, '^')
            for (k in -2..0) base.put(x, y + k, col("#1a2236"), 2f, '│')
        }
        for (x in 4 until 188) {
            if (x in 66..92) continue
            base.put(x, groundY(x) - 1, col("#1a2236"), 1f, '─')
        }
    }

    /** The slow churn of storm cloud, drifting along and cross-faded so the loop closes. */
    private fun cloud(
        x: Int,
        y: Int,
        u: Float,
    ): Float = lat.drift(x * 0.035f + y * 0.05f, y * 0.16f, u, 6f, 4)

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(base)
        // Two flashes per loop, the second a double strike.
        val f1 = flash(fract(u * 2f))
        val bolt = f1
        val lightCloud = max(0.12f * sin(QTAU * u * 3f).coerceAtLeast(0f), bolt)
        clouds(u, lightCloud)
        smoke(u)
        tree(u)
        windows(u)
        gate(u)
        ghosts(u)
        fog(u)
        if (bolt > 0.02f) strike(fract(u * 2f), if (u < 0.5f) 0 else 1, bolt)
        bats(u)
        rain(u)
        flashSky(bolt)
        frame.output(grid, palette)
    }

    /** Brightness of a flash at phase [p] of a half loop: a strong flicker early, then a faint echo. */
    private fun flash(p: Float): Float =
        when {
            p in 0.20f..0.225f -> 1f
            p in 0.225f..0.245f -> 0.15f
            p in 0.245f..0.28f -> 0.8f
            p in 0.28f..0.36f -> 0.45f * (1f - (p - 0.28f) / 0.08f)
            else -> 0f
        }

    private fun clouds(
        u: Float,
        lit: Float,
    ) {
        for (y in 0 until 30) {
            val h = y / 30f
            for (x in 0 until QCOLS) {
                val i = y * QCOLS + x
                if (base.cov[i] > 1.4f) continue
                val d = cloud(x, y, u)
                val dens = smooth(0.4f, 0.64f, d) * (1f - 0.7f * h)
                if (dens < 0.03f) continue
                val m = gauss(dist(x + 0.5f, y + 0.5f, MOON_X, MOON_Y), 0f, 26f)
                val rim = (1f - dens) * dens * 4f
                val c =
                    col("#04060e")
                        .mix(col("#52707a"), 0.1f + 0.5f * rim * (0.2f + m))
                        .mix(flashCol, lit * (0.35f + 0.5f * rim))
                frame.put(
                    x,
                    y,
                    Col(frame.r[i], frame.g[i], frame.b[i]).mix(c, min(1f, dens * 1.7f)),
                    if (dens <
                        0.25f
                    ) {
                        dens * 1.2f
                    } else {
                        0.7f + 1.3f * dens
                    },
                )
            }
        }
    }

    private fun smoke(u: Float) {
        for (p in 0 until 18) {
            val f = fract(u * 2f + p / 18f)
            val x = 92f - f * 22f + 2.5f * sin(f * 11f + p)
            val y = 5f - f * 12f
            val dens = (1f - f) * smooth(0f, 0.1f, f)
            val xi = x.toInt()
            val yi = y.toInt()
            if (yi < 0 || xi < 0) continue
            frame.haze(yi * QCOLS + xi, col("#5a6a7a"), 0.55f * dens)
            frame.haze(yi * QCOLS + xi + 1, col("#5a6a7a"), 0.4f * dens)
        }
    }

    /** A dead tree on the left whose branches rock in the wind, each twig a little behind its parent. */
    private fun tree(u: Float) {
        branch(TREE_X, TREE_Y, 1.6f, 15f, 5, u, 1)
    }

    private fun branch(
        x0: Float,
        y0: Float,
        ang: Float,
        len: Float,
        depth: Int,
        u: Float,
        id: Int,
    ) {
        if (depth == 0 || len < 1.5f) return
        val sway = 0.05f * (6 - depth) * sin(QTAU * (u * 2f) - depth * 0.7f + id)
        val a = ang + sway
        val x1 = x0 + cos(a) * len * 1.5f
        val y1 = y0 - sin(a) * len / ROW_U * 1.5f
        val c = col("#0a0c18").mix(col("#2a3050"), 0.3f * (6 - depth) / 5f)
        if (depth >= 4) frame.segment(x0, y0, x1, y1, depth * 0.55f, { c }) else frame.line(x0, y0, x1, y1, c, 1f)
        branch(x1, y1, a + 0.55f + 0.1f * (id % 3), len * 0.72f, depth - 1, u, id * 2)
        branch(x1, y1, a - 0.6f - 0.1f * (id % 2), len * 0.7f, depth - 1, u, id * 2 + 1)
        if (depth > 3) branch(x1, y1, a + 0.05f, len * 0.6f, depth - 2, u, id * 3 + 1)
    }

    /** Candlelight in the windows, one of them stuttering, a silhouette pacing behind another. */
    private fun windows(u: Float) {
        var n = 0
        for (row in 0..1) {
            for (colm in 0..3) {
                if (row == 1 && colm in 1..2) continue
                n++
                val wx = 60 + colm * 10
                val wy = 23 + row * 6
                val on = (n + (if (n == 3) 0 else 1)) % 4 != 2
                val flick = 0.78f + 0.12f * sin(QTAU * (u * (3 + n) + n * 0.31f)) + 0.1f * sin(QTAU * (u * 11f + n))
                val broken = n == 3 && fract(u * 4f) in 0.5f..0.62f
                if (!on || broken) continue
                val tint = if (n % 2 == 0) glowCol else sick
                frame.rect(wx, wy, wx + 4, wy + 3) { _, _ -> tint.scale(flick) }
                for (x in wx..wx + 4) frame.put(x, wy + 1, col("#10142a"), 2f, '─')
                frame.put(wx + 2, wy, col("#10142a"), 2f, '│')
                frame.put(wx + 2, wy + 2, col("#10142a"), 2f, '│')
                frame.glow(wx + 2f, wy + 1.5f, 6f, tint, 0.22f * flick)
                if (n == 1) {
                    val px = wx + 1 + (2f * (0.5f + 0.5f * sin(QTAU * u * 2f))).toInt()
                    frame.put(px, wy + 2, col("#04060e"), 2f, '█')
                    frame.put(px, wy + 1, col("#04060e"), 2f, '▄')
                }
            }
        }
        for ((k, y) in intArrayOf(16, 22).withIndex()) {
            val flick = 0.7f + 0.3f * sin(QTAU * (u * 5f + k * 0.4f))
            frame.rect(105, y, 108, y + 3) { _, _ -> sick.scale(flick) }
            frame.put(106, y + 1, col("#10142a"), 2f, '│')
            frame.glow(106.5f, y + 1.5f, 6f, sick, 0.24f * flick)
        }
        // The round attic window pulses green and the porch lantern swings.
        val pulse = 0.5f + 0.5f * sin(QTAU * u * 2f)
        frame.ellipse(78f, 14f, 2.6f, 1.4f) { _, _ -> sick.scale(0.5f + 0.5f * pulse) }
        frame.glow(78f, 14f, 8f, sick, 0.3f * pulse)
        val swing = 1.4f * sin(QTAU * u * 3f)
        frame.put((79f + swing).toInt(), 30, glowCol, 2f, '●')
        frame.put(79, 29, col("#8a96a8"), 1f, '│')
        frame.glow(79f + swing, 30f, 7f, glowCol, 0.3f)
        frame.glow(79f, 36f, 8f, glowCol, 0.12f)
    }

    /** The iron gate, hanging open and shutting on its hinges with the gusts. */
    private fun gate(u: Float) {
        val open = 0.55f + 0.4f * sin(QTAU * u * 3f)
        for (side in -1..1 step 2) {
            val px = if (side < 0) 66f else 92f
            for (k in 0..6) {
                val x = px + side * -1f * k * cos(open * 0.9f) * -1f
                val xi = (if (side < 0) px + k * cos(open) else px - k * cos(open)).toInt()
                frame.put(xi, 41, col("#3a4468"), 2f, '│')
                frame.put(xi, 40, col("#3a4468"), 2f, '│')
                if (k % 2 == 0) frame.put(xi, 39, col("#6a7a90"), 1f, '^')
                if (x < -1000f) return
            }
            for (k in 0..6) {
                val xi = (if (side < 0) px + k * cos(open) else px - k * cos(open)).toInt()
                frame.put(xi, 41, col("#6a7a90"), 1f, '─')
            }
        }
    }

    /** Two ghosts drifting through the grounds in long loose curves, translucent, trailing a wavy hem. */
    private fun ghosts(u: Float) {
        for (g in 0..1) {
            val p = fract(u + g * 0.5f)
            val x = -10f + p * (QCOLS + 20f)
            val y = 33f + 4f * sin(QTAU * (p * 2f + g * 0.3f)) - g * 3f
            val hem = u * 8f
            for (dy in -3..3) {
                val half = if (dy < -1) 2.5f + dy * 0.6f + 1.5f else 3.5f
                val wave = if (dy >= 2) 0.9f * sin(hem * QTAU + dy * 1.7f + x * 0.4f) else 0f
                for (dx in -half.toInt()..half.toInt()) {
                    val xi = (x + dx + wave).toInt()
                    val yi = (y + dy).toInt()
                    if (xi < 0 || xi >= QCOLS || yi < 0) continue
                    val edge = abs(dx) / (half + 0.5f)
                    frame.put(xi, yi, ghostCol.scale(0.65f + 0.35f * (1f - edge)), 0.95f + 0.45f * (1f - edge))
                }
            }
            val ex = (x - 1f).toInt()
            frame.put(ex, (y - 2f).toInt(), col("#04060e"), 2f, '●')
            frame.put(ex + 2, (y - 2f).toInt(), col("#04060e"), 2f, '●')
            frame.put(ex + 1, (y - 1f).toInt(), col("#04060e"), 2f, 'o')
            frame.glow(x, y, 8f, ghostCol, 0.14f)
        }
    }

    /** Ground fog rolling slowly across the yard, thicker in the dips. */
    private fun fog(u: Float) {
        for (y in 31 until QROWS) {
            val h = smooth(31f, 40f, y.toFloat()) * (1f - 0.55f * smooth(41f, 47f, y.toFloat()))
            for (x in 0 until QCOLS) {
                val n = lat.drift(x * 0.04f, y * 0.4f + 11f, u, 7f, 3)
                val d = (n - 0.42f) * 1.6f * h
                if (d > 0.02f) frame.haze(y * QCOLS + x, col("#7a90a0"), min(0.6f, d))
            }
        }
    }

    /** A jagged bolt from the cloud base to the hill with a fork, brightest at the start of the flash. */
    private fun strike(
        p: Float,
        which: Int,
        k: Float,
    ) {
        var x = boltX[which]
        var y = 3f
        val ground = groundY(x.toInt()).toFloat()
        var s = 0
        while (y < ground - 1f && s < 40) {
            val nx = x + boltPath[which][s]
            val ny = y + 1f
            frame.put(
                nx.toInt(),
                ny.toInt(),
                col("#e8f0ff"),
                1f,
                if (nx >
                    x + 1f
                ) {
                    '╲'
                } else if (nx < x - 1f) {
                    '╱'
                } else {
                    '│'
                },
            )
            frame.put(nx.toInt() + 1, ny.toInt(), flashCol.scale(0.6f * k), 1f, '▌')
            if (s == 14) fork(nx, ny, 1f, k)
            if (s == 22) fork(nx, ny, -1f, k)
            x = nx
            y = ny
            s++
        }
        frame.glow(x, y, 10f, flashCol, 0.4f * k)
        if (p < 0f) return
    }

    private fun fork(
        x0: Float,
        y0: Float,
        dir: Float,
        k: Float,
    ) {
        var x = x0
        var y = y0
        for (s in 0 until 9) {
            x += dir * (0.8f + 0.5f * (s % 3))
            y += 0.7f
            frame.put(x.toInt(), y.toInt(), flashCol.scale(0.5f + 0.5f * k), 1f, if (dir > 0f) '╲' else '╱')
        }
    }

    private fun bats(u: Float) {
        for (b in 0 until BATS) {
            val a = QTAU * (u * (1f) + b / BATS.toFloat())
            val x = 130f + cos(a) * 52f + 4f * sin(QTAU * u * 5f + b)
            val y = 14f + sin(a) * 6f + (b % 3) * 3f
            val flap = fract(u * 14f + b * 0.17f) < 0.5f
            val c = col("#6a4a8a")
            frame.text(x.toInt() - 1, y.toInt(), if (flap) "╲o╱" else "╱o╲", c)
        }
    }

    private fun rain(u: Float) {
        for (k in 0 until RAIN) {
            val f = fract(u * rainRate[k] + rainPhase[k])
            val y = f * (QROWS + 6) - 4f
            val near = rainRate[k] >= 5
            val x = rainX[k] - y * (if (near) 0.7f else 0.35f) + 20f
            if (y < 0f || y >= QROWS - 0.5f) continue
            val xi = x.toInt()
            if (xi < 0 || xi >= QCOLS) continue
            frame.put(xi, y.toInt(), col("#8a96a8").scale(if (near) 1f else 0.6f), 1f, if (near) '╱' else '╎')
        }
    }

    /** Throws the white of a flash on every part of the sky, and a little on what stands against it. */
    private fun flashSky(k: Float) {
        if (k < 0.02f) return
        for (i in 0 until QCELLS) {
            if (frame.cov[i] > 1.4f) {
                frame.light(i, flashCol, 0.1f * k)
            } else {
                frame.light(i, flashCol, 0.55f * k)
                frame.cov[i] = max(frame.cov[i], 0.6f * k)
            }
        }
    }
}

/**
 * A haunted house in a storm. A crooked house with a pointed tower stands on a hill under churning clouds and a sickly
 * moon, candles stutter in its windows and a silhouette paces behind one. Lightning strikes twice per loop, flashing
 * the sky white against the black roofline, bats circle across the moon, ghosts drift through the grounds above fog,
 * a dead tree rocks, the gate swings and rain slants across it all. The seed sets the hill, the clouds and the rain.
 */
public fun hauntedHouseStormPiece(seed: Int = 0): AsciiPiece {
    val scene = Haunted(seed)
    return asciiPiece(
        name = "haunted house storm",
        ground = Rgb.fromHex("#02040a"),
        category = "scenes",
        cols = QCOLS,
        rows = QROWS,
        fps = 15,
        still = 3.5f,
        loop = LOOP,
        note = "a haunted house on a hill in a thunderstorm, lightning, bats, ghosts, fog and a swinging gate",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * A haunted house on a hill in a thunderstorm, with lightning, bats, ghosts, fog and rain.
 *
 * @param seed sets the hill, the clouds and the rain.
 */
@Composable
public fun AsciiHauntedHouseStorm(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A haunted house on a hill in a thunderstorm, with bats circling the moon and ghosts",
) {
    val piece = remember(seed) { hauntedHouseStormPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
