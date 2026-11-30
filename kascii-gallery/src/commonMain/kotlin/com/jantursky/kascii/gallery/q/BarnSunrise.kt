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

private const val LOOP = 12f
private const val SUN_X = 134f
private const val SUN_Y = 27f
private const val FLOOR = 38
private const val ROOSTER_X = 122
private const val ROOSTER_Y = 32
private const val MOTES = 70
private const val DEW = 60
private const val CROW = "COCK-A-DOODLE-DOO!"

private class Barn(
    seed: Int,
) {
    private val lat = QLattice(seed, 1001)
    private val base = QFrame()
    private val frame = QFrame()
    private val palette: QPalette
    private val sunCol = col("#fff0a0")
    private val warm = col("#ffb060")
    private val red = col("#b02a1a")
    private val trim = col("#f4ecd8")
    private val hay = col("#e0b040")
    private val plume = col("#c85a1a")
    private val moteX = FloatArray(MOTES)
    private val moteY = FloatArray(MOTES)
    private val motePhase = FloatArray(MOTES)
    private val dewX = IntArray(DEW)
    private val dewY = IntArray(DEW)
    private val dewPhase = FloatArray(DEW)

    private fun farHill(x: Int): Float {
        val noise = lat.fbm(x * 0.05f, 2f, 3) - 0.5f
        return 31f - 2.5f * sin(x * 0.035f + 1f) - 4.5f * noise
    }

    private fun midHill(x: Int): Float {
        val noise = lat.fbm(x * 0.04f, 9f, 3) - 0.5f
        return 34f - 2.2f * sin(x * 0.02f + 3f) - 6f * noise
    }

    init {
        val rng = qrng(seed, 1003)
        for (k in 0 until MOTES) {
            moteX[k] = 100f + rng.float() * 80f
            moteY[k] = 8f + rng.float() * 28f
            motePhase[k] = rng.float()
        }
        for (k in 0 until DEW) {
            dewX[k] = rng.int(QCOLS)
            dewY[k] = 40 + rng.int(8)
            dewPhase[k] = rng.float()
        }
        buildSky()
        buildSun()
        buildHills()
        buildField()
        buildTree()
        buildSilo()
        buildBarn()
        buildFence()
        buildBale()
        palette =
            QPalette(
                ramp(12, col("#141040"), col("#3a2a70"), col("#a04a7a"), col("#ff8a5a"), col("#ffe090")) +
                    ramp(7, col("#30204a"), col("#7a4a6a"), col("#d8805a")) +
                    ramp(9, col("#102028"), col("#2a4a38"), col("#5a8a3a"), col("#b0d060")) +
                    ramp(7, col("#201018"), red, col("#ff6a3a")) +
                    ramp(5, col("#3a2418"), col("#7a4a2a"), col("#c08a50")) +
                    tones(hay, 7) +
                    tones(trim, 5) +
                    tones(plume, 6) +
                    ramp(6, col("#1a3a38"), col("#2a8a7a"), col("#7ae0c0")) +
                    ramp(5, col("#30204a"), col("#6a5a8a"), col("#c0b0d0")) +
                    listOf(col("#ff3a2a"), col("#ffc830"), col("#201010"), Col(1f, 1f, 1f), col("#8a9aa8")),
            )
    }

    private fun buildSky() {
        for (y in 0 until QROWS) {
            val c =
                col("#141040")
                    .mix(col("#3a2a70"), smooth(0f, 12f, y.toFloat()))
                    .mix(col("#a04a7a"), smooth(8f, 22f, y.toFloat()))
                    .mix(col("#ff8a5a"), smooth(18f, 29f, y.toFloat()))
                    .mix(col("#ffe090"), smooth(26f, 33f, y.toFloat()))
            for (x in 0 until QCOLS) base.put(x, y, c, 0.2f + 0.6f * smooth(2f, 30f, y.toFloat()))
        }
    }

    private fun buildSun() {
        base.glow(SUN_X, SUN_Y, 30f, col("#ff9a5a"), 0.4f)
        base.glow(SUN_X, SUN_Y, 14f, col("#ffd080"), 0.5f)
        base.ellipse(SUN_X, SUN_Y, 9f, 9f / ROW_U) { a, b ->
            sunCol
                .mix(warm, clamp01(0.4f + b * 0.3f + a * a * 0.2f))
        }
    }

    private fun buildHills() {
        for (x in 0 until QCOLS) {
            for (y in farHill(x).toInt() until QROWS) {
                val d = (y - farHill(x)) / 6f
                base.put(
                    x,
                    y,
                    col("#6a4a7a")
                        .mix(col("#3a4a58"), clamp01(d))
                        .mix(col("#d8805a"), 0.25f * clamp01(1f - d) * smooth(70f, 134f, x.toFloat())),
                    2f,
                )
            }
        }
        for (x in 0 until QCOLS) {
            for (y in midHill(x).toInt() until QROWS) {
                val d = (y - midHill(x)) / 6f
                val rim = clamp01(1f - d * 2f) * smooth(60f, 140f, x.toFloat())
                base.put(
                    x,
                    y,
                    col("#3a6a48")
                        .mix(col("#1a3a30"), clamp01(d))
                        .mix(col("#e0a050"), 0.5f * rim),
                    2f,
                )
            }
        }
    }

    private fun buildField() {
        for (y in 35 until QROWS) {
            val d = (y - 35f) / 13f
            for (x in 0 until QCOLS) {
                // Rows of crop and grass converging toward the horizon on the right where the sun is.
                val furrow = sin((x - 134f) * (0.35f + d * 1.3f) / 4f) * 0.5f + 0.5f
                val c =
                    col("#4a8a3a")
                        .mix(col("#18381c"), d * 0.8f)
                        .mix(col("#b0d060"), 0.25f * furrow * (0.4f + d) * smooth(0f, 160f, x.toFloat()))
                base.put(x, y, c, 2f)
            }
        }
        // Morning light across the grass from the sun and a long shadow of the barn pointing left.
        for (y in 35 until QROWS) {
            for (x in 0 until QCOLS) {
                base.light(
                    y * QCOLS + x,
                    col("#ffb060"),
                    0.12f * smooth(30f, 150f, x.toFloat()) * (1f - (y - 35f) / 18f),
                )
            }
        }
        val shadowX = floatArrayOf(36f, 84f, 20f, -14f)
        val shadowY = floatArrayOf(38f, 38f, 46f, 46f)
        base.polygon(shadowX, shadowY) { x, y ->
            col("#0a2018").mix(col("#1a3a30"), 0.4f * lat.at(x * 0.5f, y * 0.8f))
        }
    }

    private fun buildTree() {
        base.rect(15, 24, 17, 38, 2f) { _, v -> col("#3a2418").mix(col("#6a4a2a"), v) }
        val rng = qrng(0, 1005)
        for (k in 0 until 9) {
            val cx = 16f + (rng.float() - 0.5f) * 20f
            val cy = 19f + (rng.float() - 0.5f) * 9f
            val rad = 6f + rng.float() * 4f
            base.ellipse(cx, cy, rad, rad / ROW_U) { a, b ->
                val leaf = col("#2a5a30").mix(col("#6a9a3a"), clamp01(0.5f + a * 0.4f - b * 0.5f))
                leaf.mix(col("#e0a050"), clamp01(a * 0.5f - 0.1f))
            }
        }
    }

    private fun buildSilo() {
        for (y in 14..FLOOR) {
            for (x in 92..101) {
                val a = (x - 92f) / 9f
                base.put(
                    x,
                    y,
                    col("#7a8aa0")
                        .mix(col("#d8c8b0"), clamp01(a * 1.3f - 0.1f))
                        .scale(0.55f + 0.45f * a)
                        .mix(col("#e0a060"), 0.25f * a * a),
                    2f,
                    if ((y - 14) % 5 == 0) '─' else NONE,
                )
            }
        }
        base.ellipse(96.5f, 14f, 5.5f, 3f) { a, b ->
            col("#8a96a8")
                .mix(col("#e8d0b0"), clamp01(0.5f + a * 0.5f - b * 0.3f))
        }
        base.rect(96, 8, 96, 11, 2f) { _, _ -> col("#4a5060") }
    }

    private fun buildBarn() {
        // Walls in vertical boards, lit toward the sun side on the right.
        for (y in 22..FLOOR) {
            for (x in 40..84) {
                val a = (x - 40f) / 44f
                val board = if ((x - 40) % 3 == 0) 0.82f else 1f
                base.put(x, y, red.scale(0.7f + 0.3f * a).mix(col("#ff6a3a"), 0.18f * a * a).scale(board), 2f)
            }
        }
        // Gambrel roof with its sunlit right slope, shingle courses and overhanging eaves.
        base.polygon(floatArrayOf(36f, 46f, 62f, 78f, 88f), floatArrayOf(23.5f, 15.5f, 10.5f, 15.5f, 23.5f)) { x, y ->
            val lit = clamp01((x - 40f) / 44f)
            col("#2a1a1a").mix(col("#8a4a3a"), 0.12f + 0.55f * lit * lit).scale(if (y % 2 == 0) 0.88f else 1f)
        }
        base.line(36f, 23f, 46f, 15f, col("#e0a060"), 1f)
        base.line(46f, 15f, 62f, 10f, col("#e0a060"), 1f)
        // White trim along the corners and eaves.
        for (y in 22..FLOOR) {
            base.put(40, y, trim.scale(0.8f), 2f)
            base.put(84, y, trim, 2f)
        }
        for (x in 36..88) base.put(x, 23, trim.scale(0.9f), 2f, '▀')
        // Big doors with white frames and crossed bracing.
        base.rect(54, 27, 70, FLOOR, 2f) { _, v -> col("#7a1a10").mix(red, v) }
        for (y in 27..FLOOR) {
            base.put(54, y, trim, 2f)
            base.put(62, y, trim.scale(0.9f), 2f)
            base.put(70, y, trim, 2f)
        }
        for (x in 54..70) base.put(x, 27, trim, 2f, '▀')
        for (leaf in 0..1) {
            val lx = 54f + leaf * 8f
            base.line(lx + 1f, 28f, lx + 7f, FLOOR - 1f, trim.scale(0.95f), 1f)
            base.line(lx + 7f, 28f, lx + 1f, FLOOR - 1f, trim.scale(0.95f), 1f)
        }
        // Hay loft door with its beam, and two small side windows.
        base.rect(58, 17, 66, 22, 2f) { _, v -> col("#1a0a08").mix(col("#4a2a14"), v) }
        for (x in 58..66) {
            base.put(x, 17, trim, 2f, '▀')
            if (x % 2 == 0) base.put(x, 21, hay.scale(0.8f), 1f, '~')
        }
        base.put(62, 16, col("#8a9aa8"), 1f, '┬')
        for (wx in intArrayOf(44, 77)) {
            base.rect(wx, 28, wx + 3, 31, 2f) { _, v -> col("#4a6a88").mix(col("#ffc070"), 0.2f + 0.5f * v) }
            base.put(wx + 1, 29, trim, 2f, '┼')
        }
    }

    private fun buildFence() {
        for (x in 104 until QCOLS step 8) {
            for (y in 34..40) base.put(x, y, col("#5a3a22").mix(col("#e0a060"), 0.25f), 2f, '│')
        }
        for (x in 104 until QCOLS) {
            base.put(x, 35, col("#8a5a32"), 1f, '─')
            base.put(x, 38, col("#8a5a32"), 1f, '─')
        }
        for (x in 0 until 38 step 8) {
            for (y in 36..41) base.put(x, y, col("#5a3a22"), 2f, '│')
        }
        for (x in 0 until 38) {
            base.put(x, 37, col("#6a4a2a"), 1f, '─')
            base.put(x, 40, col("#6a4a2a"), 1f, '─')
        }
    }

    private fun buildBale() {
        base.rect(116, 33, 130, 37, 2f) { u, v -> hay.mix(col("#a07a20"), v * 0.6f + 0.1f * (u * 5f % 1f)) }
        for (x in 116..130) {
            base.put(x, 33, hay.mix(Col(1f, 1f, 1f), 0.25f), 2f, '▀')
            if (x % 3 == 0) for (y in 34..37) base.put(x, y, col("#7a5a14"), 1f, '|')
        }
        for (y in 33..37) {
            base.put(116, y, col("#a07a20"), 2f)
            base.put(130, y, col("#c09a30"), 2f)
        }
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(base)
        rays(u)
        clouds(u)
        flock(u)
        mist(u)
        treeShimmer(u)
        vane(u)
        glints(u)
        grass(u)
        hens(u)
        rooster(u)
        motes(u)
        dew(u)
        frame.output(grid, palette)
    }

    /** Slow rays fanning out of the sun that turn by one ray spacing per loop. */
    private fun rays(u: Float) {
        val n = 16
        for (k in 0 until n) {
            val a = QTAU * (k + u) / n - QTAU / 4f
            for (s in 8 until 70) {
                val x = SUN_X + cos(a) * s * 1.6f
                val y = SUN_Y + sin(a) * s * 1.6f / ROW_U
                if (y < 0f || y >= 32f || x < 0f || x >= QCOLS) continue
                val i = y.toInt() * QCOLS + x.toInt()
                if (frame.cov[i] > 1.4f) continue
                frame.light(i, warm, 0.1f * (1f - s / 70f) * (if (k % 2 == 0) 1f else 0.5f))
            }
        }
    }

    /** Clouds lit warm from below by the sun, drifting left and cross-faded so they close the loop. */
    private fun clouds(u: Float) {
        for (y in 2 until 20) {
            for (x in 0 until QCOLS) {
                val i = y * QCOLS + x
                val n = lat.drift(x * 0.03f + y * 0.1f, y * 0.22f + 5f, u, -6f, 4)
                val band = 1f - abs(y - 10f) / 10f
                val dens = smooth(0.52f, 0.72f, n) * band
                if (dens < 0.04f) continue
                val m = gauss(dist(x + 0.5f, y + 0.5f, SUN_X, SUN_Y), 0f, 70f)
                val under = clamp01((y - 6f) / 12f)
                val c =
                    col("#50407a")
                        .mix(col("#ffb080"), clamp01(0.2f + m * 0.9f * (0.4f + under)))
                        .mix(col("#ffe8c0"), clamp01(m - 0.5f))
                frame.put(
                    x,
                    y,
                    Col(frame.r[i], frame.g[i], frame.b[i])
                        .mix(c, min(1f, dens * 1.6f)),
                    if (dens < 0.2f) dens * 2f else 0.8f + 1f * dens,
                )
            }
        }
    }

    private fun flock(u: Float) {
        for (b in 0 until 6) {
            val p = fract(u + b * 0.025f)
            val x = -6f + p * (QCOLS * 0.7f + 12f) + (b % 2) * 3f
            val y = 6f + 2f * sin(QTAU * p * 2f) + (b % 3) * 1.5f
            val flap = fract(u * 12f + b * 0.13f) < 0.5f
            frame.text(x.toInt() - 1, y.toInt(), if (flap) "\\v/" else "_v_", col("#3a2a50"))
        }
    }

    /** Valley mist hanging between the hills, thicker at dawn, drifting on the noise. */
    private fun mist(u: Float) {
        for (y in 29 until 38) {
            val h = 1f - abs(y - 33f) / 5f
            for (x in 0 until QCOLS) {
                val n = lat.drift(x * 0.035f, y * 0.5f + 3f, u, 8f, 3)
                val d = (n - 0.4f) * 1.4f * h
                if (d > 0.02f) frame.haze(y * QCOLS + x, col("#f0c8a8"), min(0.5f, d))
            }
        }
    }

    private fun treeShimmer(u: Float) {
        for (k in 0 until 40) {
            val a = QTAU * (u * 3f + k * 0.173f)
            val x = 16f + (k % 8 - 3.5f) * 3.3f + sin(a) * 0.8f
            val y = 19f + (k / 8 - 2f) * 2.4f + cos(a * 1.3f) * 0.5f
            val c = col("#b0d060").scale(0.6f + 0.4f * sin(a))
            if (k % 3 == 0) frame.dot(x, y, c, 1f, '"')
        }
    }

    /** The weathervane on the barn ridge swinging with the breeze. */
    private fun vane(u: Float) {
        val a = 0.9f * sin(QTAU * u * 2f)
        frame.rect(62, 5, 62, 10, 2f) { _, _ -> col("#2a2030") }
        val half = 5f * cos(a)
        for (k in -half.toInt()..half.toInt()) frame.put(62 + k, 6, col("#2a2030").mix(warm, 0.4f), 1f, '─')
        frame.put((62 + half).toInt(), 6, col("#ffc830"), 1f, if (a < 1.57f && cos(a) > 0f) '>' else '<')
        frame.put(62, 4, col("#ffc830"), 1f, '●')
        frame.put(60, 3, col("#2a2030"), 1f, 'W')
        frame.put(64, 3, col("#2a2030"), 1f, 'E')
        frame.put(62, 2, col("#2a2030"), 1f, 'N')
        frame.glow(62f, 5f, 4f, warm, 0.2f)
    }

    /** Sun glints sliding across the silo and the barn's windows, and warm light on the doors. */
    private fun glints(u: Float) {
        val pulse = 0.5f + 0.5f * sin(QTAU * u * 2f)
        for (wx in intArrayOf(44, 77)) frame.glow(wx + 1.5f, 29.5f, 4f, warm, 0.14f + 0.2f * pulse)
        val gy = 16f + 18f * fract(u * 2f)
        frame.put(100, gy.toInt(), Col(1f, 1f, 1f), 1f, '*')
        frame.glow(100f, gy, 3f, warm, 0.3f)
    }

    /** Blades of grass leaning in the wind: each cell picks a glyph from a travelling wave. */
    private fun grass(u: Float) {
        for (y in 38 until QROWS) {
            for (x in 0 until QCOLS) {
                val n = lat.at(x * 0.7f, y * 1.9f)
                if (n < 0.55f) continue
                val w = sin(QTAU * (u * 2f - x / 48f) + y * 0.4f)
                val d = (y - 38f) / 10f
                val c =
                    col("#4a8a3a")
                        .mix(col("#d8e070"), clamp01(0.3f + 0.3f * w) * smooth(0f, 150f, x.toFloat()))
                        .scale(0.7f + 0.4f * (1f - d))
                frame.put(
                    x,
                    y,
                    c,
                    1f,
                    if (w > 0.35f) {
                        '/'
                    } else if (w < -0.35f) {
                        '\\'
                    } else {
                        '|'
                    },
                )
            }
        }
    }

    /** Three hens scratching and pecking the yard, each bobbing at its own whole rate per loop. */
    private fun hens(u: Float) {
        val spots = listOf(Pair(94, 42), Pair(106, 44), Pair(78, 45))
        for ((k, p) in spots.withIndex()) {
            val peck = abs(sin(QTAU * (u * (3 + k) + k * 0.3f)))
            val down = if (peck > 0.7f) 1 else 0
            val bodyCol =
                if (k == 1) {
                    col("#e8e0d0")
                } else if (k == 0) {
                    col("#b86a3a")
                } else {
                    col("#7a4a2a")
                }
            frame.text(p.first, p.second, "▄██▄", bodyCol)
            frame.text(p.first, p.second + 1, " ▀▀ ", bodyCol.scale(0.7f))
            frame.put(p.first + 4, p.second - 1 + down, bodyCol, 2f, '●')
            frame.put(p.first + 5, p.second - 1 + down, col("#ffc830"), 1f, '>')
            frame.put(p.first + 4, p.second - 2 + down, col("#ff3a2a"), 1f, '▄')
            frame.put(p.first + 1, p.second + 2, col("#ffc830"), 1f, '|')
            frame.put(p.first + 2, p.second + 2, col("#ffc830"), 1f, '|')
        }
    }

    /** The rooster on the straw bale: he throws his head back and crows, rings of sound opening before his beak. */
    private fun rooster(u: Float) {
        val crow = smooth(0.22f, 0.3f, u) * (1f - smooth(0.58f, 0.64f, u))
        val flapP = smooth(0.58f, 0.62f, u) * (1f - smooth(0.7f, 0.74f, u))
        val rx = ROOSTER_X.toFloat()
        val ry = ROOSTER_Y.toFloat()
        val idle = 0.5f * sin(QTAU * u * 6f)
        val hx = rx + 4.5f - 2f * crow
        val hy = ry - 5.2f - 3.4f * crow + 0.4f * idle * (1f - crow)
        // Tail feathers fanning up and back, swaying.
        for (f in 0 until 7) {
            val a = 1.9f + f * 0.17f + 0.03f * sin(QTAU * (u * 3f + f * 0.1f)) + 0.08f * crow
            val len = 11f - abs(f - 3f) * 1.1f
            val c =
                if (f % 3 == 0) {
                    col("#2a8a7a")
                } else if (f % 3 == 1) {
                    plume
                } else {
                    col("#7ae0c0")
                        .mix(plume, 0.3f)
                }
            val tipX = rx - 3.5f + cos(a) * len * 1.5f
            val tipY = ry - 4.5f - sin(a) * len / ROW_U * 1.5f
            frame.segment(rx - 3.5f, ry - 4.5f, tipX, tipY, 0.9f) { s -> c.scale(0.7f + 0.3f * (1f - abs(s))) }
        }
        // Legs, body and wing.
        frame.put(ROOSTER_X - 1, ROOSTER_Y - 1, col("#ffc830"), 1f, '│')
        frame.put(ROOSTER_X + 1, ROOSTER_Y - 1, col("#ffc830"), 1f, '│')
        frame.put(ROOSTER_X - 2, ROOSTER_Y, col("#ffc830"), 1f, '╱')
        frame.put(ROOSTER_X + 2, ROOSTER_Y, col("#ffc830"), 1f, '╲')
        frame.ellipse(rx, ry - 4f, 5.8f, 2.6f) { a, b ->
            plume
                .mix(col("#ffb050"), clamp01(0.5f + a * 0.3f - b * 0.5f))
                .mix(col("#6a2a10"), clamp01(b * 0.5f))
        }
        val wing = if (flapP > 0.05f) 2.2f * sin(QTAU * u * 36f) * flapP else 0f
        val wingRy = 1.5f + abs(wing) * 0.5f
        frame.ellipse(rx - 0.5f, ry - 4f - wing * 0.3f, 3.6f, wingRy) { a, _ ->
            col("#7a3a14").mix(col("#2a8a7a"), clamp01(a * 0.5f + 0.4f))
        }
        // Neck, head, comb, wattle, beak and eye.
        frame.segment(rx + 3f, ry - 5f, hx, hy + 1f, 1.7f, { s ->
            col("#ffb050")
                .mix(plume, clamp01(0.4f + s * 0.4f))
        })
        frame.ellipse(hx, hy, 2.4f, 1.2f) { a, _ -> col("#ffd080").mix(plume, clamp01(0.4f - a * 0.3f)) }
        frame.put(hx.toInt(), hy.toInt() - 1, col("#ff3a2a"), 2f, '▄')
        frame.put(hx.toInt() - 1, hy.toInt() - 1, col("#ff3a2a"), 2f, '▄')
        frame.put(hx.toInt() + 1, hy.toInt() - 1, col("#ff3a2a"), 2f, '▄')
        frame.put(hx.toInt() + 1, hy.toInt() + 1, col("#ff3a2a"), 2f, '▌')
        val open = crow > 0.3f
        frame.put(hx.toInt() + 2, hy.toInt(), col("#ffc830"), 2f, if (open) '▀' else '▄')
        if (open) frame.put(hx.toInt() + 2, hy.toInt() + 1, col("#ffc830"), 2f, '▄')
        frame.put(hx.toInt(), hy.toInt(), col("#201010"), 2f, '●')
        if (crow < 0.25f) return
        // Rings of sound and the cry itself, typed out letter by letter above him.
        for (k in 0 until 3) {
            val f = fract(u * 10f + k / 3f)
            val r = 3f + f * 18f
            for (a in -3..3) {
                val ang = a * 0.28f + 0.5f
                val px = hx + 2f + cos(ang) * r * 1.4f
                val py = hy - sin(ang) * r / ROW_U * 1.3f + 0.5f
                frame.dot(
                    px,
                    py,
                    warm
                        .mix(sunCol, 0.5f)
                        .scale((1f - f) * crow),
                    1f,
                    if (abs(a) < 2) ')' else '·',
                )
            }
        }
        val shown = ((u - 0.27f) / 0.22f * CROW.length).toInt().coerceIn(0, CROW.length)
        for (k in 0 until shown) {
            val bob = (0.7f * sin(QTAU * (u * 8f + k * 0.12f))).toInt()
            frame.put(
                ROOSTER_X - 6 + k,
                ROOSTER_Y - 13 + bob,
                sunCol
                    .mix(col("#ff6a3a"), k / 20f),
                1f,
                CROW[k],
            )
        }
    }

    /** Dust and seed floating through the low sunlight. */
    private fun motes(u: Float) {
        for (k in 0 until MOTES) {
            val f = fract(u + motePhase[k])
            val x = moteX[k] - f * 12f + 3f * sin(QTAU * (f * 2f + motePhase[k]))
            val y = moteY[k] + 2f * sin(QTAU * (f + motePhase[k] * 3f))
            val tw = 0.5f + 0.5f * sin(QTAU * (u * (2 + k % 3) + motePhase[k]))
            if (tw < 0.35f) continue
            frame.dot(x, y, sunCol.scale(0.5f + 0.5f * tw), 1f, if (tw > 0.8f) '*' else '·')
        }
    }

    private fun dew(u: Float) {
        for (k in 0 until DEW) {
            val tw = sin(QTAU * (u * (1 + k % 3) + dewPhase[k]))
            if (tw > 0.85f) frame.put(dewX[k], dewY[k], Col(1f, 0.95f, 0.8f), 1f, '*')
        }
    }
}

/**
 * A red barn at sunrise. A half-risen sun sends slow rays over warm clouds and mist-filled hills, the barn throws a
 * long shadow across the crop rows, a silo and a tree catch the rim light, the weathervane swings and a flock crosses
 * the sky. On a straw bale a rooster throws back his head and crows, rings of sound opening in front of him and the
 * cry typed out above, then flaps, while three hens scratch the yard and dew glints in the grass. The seed sets the
 * hills, the clouds, the grass and the dust.
 */
public fun barnSunrisePiece(seed: Int = 0): AsciiPiece {
    val scene = Barn(seed)
    return asciiPiece(
        name = "barn sunrise",
        ground = Rgb.fromHex("#141040"),
        category = "scenes",
        cols = QCOLS,
        rows = QROWS,
        fps = 15,
        still = 4f,
        loop = LOOP,
        note = "a red barn and silo at sunrise, a rooster crowing on a hay bale, hens pecking, mist and rays",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * A red barn at sunrise with a rooster crowing on a hay bale, hens, a swinging weathervane, mist and sun rays.
 *
 * @param seed sets the hills, the clouds, the grass and the dust.
 */
@Composable
public fun AsciiBarnSunrise(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A red barn at sunrise with a rooster crowing on a hay bale in the foreground",
) {
    val piece = remember(seed) { barnSunrisePiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
