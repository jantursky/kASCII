package com.jantursky.kascii.gallery.s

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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 16f
private const val DROPS = 36
private const val FERNS = 12
private const val TIER1_TOP = 5
private const val LEDGE = 24
private const val TIER2_BOTTOM = 41

private class Falls(
    seed: Int,
) {
    private val bg = SFrame()
    private val frame = SFrame()
    private val palette: SPalette
    private val lat = SLattice(seed, 111)
    private val streak = SLattice(seed, 113)
    private val mistLat = SLattice(seed, 115)

    /** 0 outside the water, 1 inside, soft at the edges, for both tiers of the fall. */
    private val fall = FloatArray(SCELLS)
    private val pool = BooleanArray(SCELLS)
    private val envelope = FloatArray(SCELLS)
    private val rocky = BooleanArray(SCELLS)
    private val dropVx = FloatArray(DROPS)
    private val dropVy = FloatArray(DROPS)
    private val dropP = FloatArray(DROPS)
    private val dropSide = FloatArray(DROPS)
    private val fernX = FloatArray(FERNS)
    private val fernY = FloatArray(FERNS)
    private val fernP = FloatArray(FERNS)
    private val fernN = IntArray(FERNS)
    private val mist = scol("#bcd8dc")
    private val sun = scol("#fff2c0")
    private val rainbow =
        arrayOf(
            scol("#ff4a3a"),
            scol("#ff9a3a"),
            scol("#ffe84a"),
            scol("#5ae86a"),
            scol("#3ad0ff"),
            scol("#7a6aff"),
            scol("#b06aff"),
        )
    private val swiftOff = floatArrayOf(0.05f, 0.46f)

    init {
        val rng = sRng(seed, 111)
        for (k in 0 until DROPS) {
            dropSide[k] = if (k % 2 == 0) 1f else -1f
            dropVx[k] = 8f + rng.float() * 22f
            dropVy[k] = 18f + rng.float() * 22f
            dropP[k] = rng.float()
        }
        for (k in 0 until FERNS) {
            fernX[k] =
                if (k <
                    FERNS / 2
                ) {
                    24f + k * 7.5f + rng.float() * 4f
                } else {
                    136f + (k - FERNS / 2) * 7.5f + rng.float() * 4f
                }
            fernY[k] = 84f + rng.float() * 14f
            fernP[k] = rng.float() * STAU
            fernN[k] = 2 + rng.sIntIn(0, 2)
        }
        buildStatic(seed)
        palette = SPalette(buildPalette())
    }

    private fun buildPalette(): List<SCol> =
        sramp(8, scol("#04100c"), scol("#142a22"), scol("#2e4a3a"), scol("#5a7a5a"), scol("#9ab088")) +
            sramp(8, scol("#06180c"), scol("#1a4a1e"), scol("#3a8a2e"), scol("#86c442"), scol("#d4f080")) +
            sramp(10, scol("#0a2a3a"), scol("#1e5a78"), scol("#5a9ec0"), scol("#b0dcec"), scol("#f4fcff")) +
            sramp(8, scol("#16363a"), scol("#4a7a80"), scol("#9acacc"), scol("#e0f4f0")) +
            sramp(6, scol("#c0e0d8"), scol("#f0f8d8"), scol("#fffbe0")) +
            sramp(6, scol("#2a1a0c"), scol("#6a4a24"), scol("#b88a48"), scol("#f0c878")) +
            rainbow.toList()

    private fun inTier1(
        x: Float,
        row: Float,
    ): Float {
        if (row < TIER1_TOP || row > LEDGE) return 0f
        val half = 17f + 3f * sin(row * 0.33f + 1f) + 1.5f * sin(row * 0.9f)
        val cx = 96f + 1.5f * sin(row * 0.13f)
        return ssmooth(half, half - 2f, abs(x - cx))
    }

    private fun inTier2(
        x: Float,
        row: Float,
    ): Float {
        if (row < LEDGE + 1 || row > TIER2_BOTTOM) return 0f
        val half = 22f + 9f * (row - LEDGE) / 16f + 3f * sin(row * 0.45f) + 1.5f * sin(row * 1.1f)
        val cx = 96f + 2f * sin(row * 0.2f + 2f)
        return ssmooth(half, half - 2.4f, abs(x - cx))
    }

    private fun buildStatic(seed: Int) {
        for (y in 0 until SROWS) {
            for (x in 0 until SCOLS) {
                val i = y * SCOLS + x
                val ux = scx(x)
                val uy = scy(y)
                val row = y + 0.5f
                fall[i] = max(inTier1(ux, row), inTier2(ux, row))
                val e = ((ux - 98f) / 46f).pow(2) + ((row - 41f) / 12f).pow(2)
                val plume = exp(-e) + 0.5f * exp(-((ux - 98f) / 24f).pow(2) - ((row - 22f) / 10f).pow(2))
                envelope[i] = plume
                // The pool takes the bottom rows in an oval.
                val pe = ((ux - 98f) / 84f).pow(2) + ((uy - 106f) / 24f).pow(2)
                pool[i] = pe < 1f && row > TIER2_BOTTOM - 0.5f
                if (fall[i] > 0.98f || pool[i]) continue
                if (row < TIER1_TOP && abs(ux - 96f) < 46f) {
                    // The sky above the lip, white where the river runs out of the trees.
                    val k = 0.85f - 0.2f * abs(ux - 96f) / 46f
                    bg.tone(i, 0.8f * k, 0.9f * k, 0.78f * k, 0.12f)
                    continue
                }
                rocky[i] = true
                val f = lat.fbm(ux * 0.06f, uy * 0.14f, 4)
                val strata = 0.5f + 0.5f * sin(uy * 0.33f + f * 5f)
                val centre = ssmooth(10f, 48f, abs(ux - 96f))
                val topLight = 0.5f + 1.1f * exp(-uy / 34f)
                val l =
                    (0.13f + 0.32f * f + 0.13f * strata) * (0.5f + 0.5f * centre) * topLight * (0.8f + 0.4f * ux / 192f)
                val moss = ssmooth(0.5f, 0.66f, lat.fbm(ux * 0.09f + 9f, uy * 0.2f, 3))
                bg.tone(i, l * (0.85f - 0.3f * moss), l * (1f + 0.3f * moss), l * (0.85f - 0.4f * moss), 0.14f)
            }
        }
        // Trees crowd the top of both cliffs and lean over the water.
        val rng = sRng(seed, 112)
        for (k in 0 until 26) {
            val left = k % 2 == 0
            val x = if (left) rng.float() * 70f else 122f + rng.float() * 70f
            val y = rng.float() * 22f
            bg.ellipsoid(
                x,
                y,
                7f + rng.float() * 9f,
                5f + rng.float() * 6f,
                rng.float() * 3f,
                scol("#4ab04a"),
                scol("#0a3016"),
                lx = 0.5f,
                ly = -0.6f,
                ambient = 0.3f,
                knee = 0.1f,
            )
        }
        for (k in 0 until 40) {
            val left = k % 2 == 0
            val x = if (left) rng.float() * 64f else 128f + rng.float() * 64f
            val y = 4f + rng.float() * 40f
            bg.ellipsoid(
                x,
                y,
                3f + rng.float() * 4f,
                2.2f,
                rng.float() * 3f,
                scol("#7ac848"),
                scol("#1a5a24"),
                lx = 0.5f,
                ly = -0.6f,
                ambient = 0.3f,
            )
        }
    }

    fun draw(
        time: Float,
        grid: Grid,
    ) {
        val t = time
        val p = STAU * t / LOOP
        frame.copyFrom(bg)
        water(t, p)
        for (k in 0 until FERNS) fern(k, p)
        drops(t)
        mistAndLight(t, p)
        for (k in swiftOff.indices) swift(k, t)
        frame.output(grid, palette)
    }

    private fun water(
        t: Float,
        p: Float,
    ) {
        val ph = t / LOOP
        for (y in 0 until SROWS) {
            for (x in 0 until SCOLS) {
                val i = y * SCOLS + x
                val ux = scx(x)
                val uy = scy(y)
                val row = y + 0.5f
                val f = fall[i]
                if (f > 0.02f) {
                    // Falling water is a flow of long streaks, faster on the second drop.
                    val tier2 = row > LEDGE
                    val spd = if (tier2) 2f else 1.6f
                    val s = streak.flow(ux * 0.55f, row * 0.06f, ph * 2f, spd * 3.2f, 3)
                    val s2 = streak.flow(ux * 1.3f + 40f, row * 0.12f, ph * 4f, spd * 5.5f, 2)
                    val v = 0.55f * s + 0.45f * s2
                    val depth = if (tier2) 0.8f else 0.9f
                    val lip = exp(-((row - TIER1_TOP - 1f) / 1.8f).pow(2)) + exp(-((row - LEDGE) / 1.4f).pow(2)) * 1.2f
                    val l = 0.35f + 0.9f * v * v * depth + 0.4f * lip
                    val a = ssmooth(0.02f, 0.5f, f) * (0.7f + 0.3f * v)
                    if (a < 0.9f && rocky[i]) {
                        // At the soft edge the dark rock still shows between streaks.
                        frame.haze(i, scol("#a8dce8").scale(l), a)
                    } else {
                        frame.tone(i, 0.45f * l + 0.1f, 0.8f * l + 0.12f, 0.95f * l + 0.14f, 0.28f)
                    }
                } else if (pool[i]) {
                    val dx = ux - 98f
                    val dy = (uy - 92f) * 1.8f
                    val d = sqrt(dx * dx + dy * dy)
                    val ring = sin(d * 0.34f - p * 4f + mistLat.at(ux * 0.1f, uy * 0.2f) * 2f)
                    val foam =
                        exp(-(d / 30f).pow(2)) * (0.45f + 0.55f * streak.flow(ux * 0.3f, row * 0.5f, ph * 2f, 2f, 3))
                    val base = 0.12f + 0.07f * ring
                    val l = base + 0.9f * foam
                    frame.tone(i, 0.45f * l + 0.03f, 0.8f * l + 0.1f, 0.9f * l + 0.14f, 0.2f)
                }
            }
        }
    }

    private fun fern(
        k: Int,
        p: Float,
    ) {
        val sway = 0.18f * sin(p * fernN[k] + fernP[k])
        for (f in -3..3) {
            val a = -1.57f + f * 0.4f + sway
            val len = 13f - abs(f) * 1.4f
            val x1 = fernX[k] + cos(a) * len
            val y1 = fernY[k] + sin(a) * len + abs(f) * 1.5f
            frame.stroke(fernX[k], fernY[k], x1, y1, scol("#5ac048").mix(scol("#1a6a2a"), abs(f) / 4f))
        }
    }

    /** Droplets thrown up where the first tier lands on the ledge. */
    private fun drops(t: Float) {
        for (k in 0 until DROPS) {
            val u = sfract(t / LOOP * 4f + dropP[k])
            val tau = u * 1.6f
            val x = 96f + dropSide[k] * (14f + dropVx[k] * tau)
            val y = (LEDGE + 0.5f) * S_ROW_U - dropVy[k] * tau + 34f * tau * tau
            if (y > (TIER2_BOTTOM + 1f) * S_ROW_U) continue
            frame.put(x.toInt(), (y / S_ROW_U).toInt(), scol("#e8faff"), 1f, if (u < 0.5f) '*' else '.')
        }
    }

    private fun mistAndLight(
        t: Float,
        p: Float,
    ) {
        val ph = t / LOOP
        val rbR = 40f
        for (y in 0 until SROWS) {
            for (x in 0 until SCOLS) {
                val i = y * SCOLS + x
                val ux = scx(x)
                val uy = scy(y)
                val row = y + 0.5f
                // Mist boils up from the plunge pool and leans downwind to the right.
                val env = envelope[i] * (1f + 0.5f * exp(-((row - 30f) / 12f).pow(2)))
                var d = 0f
                if (env > 0.02f) {
                    val n = mistLat.flow(ux * 0.045f + 0.4f * sin(p), row * 0.16f, ph, -2.6f, 4)
                    d = oclamp(env * (0.4f + 1.9f * n * n) - 0.05f) * (1f - 0.45f * fall[i])
                    if (d > 0.02f) {
                        frame.haze(i, mist, min(0.85f, d * 0.95f))
                        if (d > 0.45f && frame.cov[i] < 1.4f) frame.cov[i] = 1.45f + (d - 0.45f) * 1f
                    }
                }
                // A rainbow hangs in the spray, strongest where the mist is thick.
                val rx = ux - 100f
                val ry = (uy - 104f)
                val rd = sqrt(rx * rx + ry * ry)
                val band = (rd - rbR + 3.5f) / 7f
                if (band in 0f..0.999f && ry < -4f && d > 0.08f) {
                    val c = rainbow[(band * rainbow.size).toInt()]
                    frame.haze(i, c, 0.6f * min(1f, d * 2.2f))
                }
                // Shafts of sun slant down from the upper right, brightest in the mist.
                val u = x * 0.8f + uy * 0.55f + 6f * sin(p)
                val shaft = max(0f, sin(u * 0.09f + 1f) * sin(u * 0.031f + 0.4f))
                val reach = exp(-uy / 60f) * (0.35f + 0.8f * d)
                val k = shaft * shaft * reach * 0.55f * ssmooth(40f, 150f, ux)
                if (k > 0.02f) {
                    frame.light(i, sun, k * 0.5f)
                    if (frame.cov[i] < 1.4f && k > 0.12f) frame.haze(i, sun, k * 0.6f)
                }
            }
        }
    }

    private fun oclamp(v: Float): Float = sclamp01(v)

    /** A swift crossing the gorge once a loop, beating its wings in bursts. */
    private fun swift(
        k: Int,
        t: Float,
    ) {
        val u = sfract(t / LOOP + swiftOff[k])
        val x = -6f + 204f * u
        val y = 22f + 11f * k + 5f * sin(STAU * (u * 2f + k)) + 2f * sin(STAU * u * 9f)
        val beat = (t * 5f).toInt() % 4
        val g = if (beat < 2) 'v' else 'w'
        val c = scol("#0c1a14")
        val cx = x.toInt()
        val cy = (y / S_ROW_U).toInt()
        frame.put(cx - 1, cy, scol("#e8f4e0"), 2f, if (beat < 2) '\\' else '_')
        frame.put(cx, cy, c.mix(scol("#e8f4e0"), 0.8f), 2f, g)
        frame.put(cx + 1, cy, scol("#e8f4e0"), 2f, if (beat < 2) '/' else '_')
    }
}

/**
 * A two-tier waterfall in a green gorge, drawn as a shader: long streaks of water flow down both drops and boil
 * white at the lip and the ledge, droplets arc off the ledge, mist rises from the plunge pool in drifting, churning
 * banks that carry a rainbow, shafts of sun slant through it and light the trees and moss on the cliffs, rings
 * run across the pool, ferns sway and two swifts cross. The seed shapes the rock, the moss and the streaks.
 */
public fun waterfallMistPiece(seed: Int = 0): AsciiPiece {
    val scene = Falls(seed)
    return asciiPiece(
        name = "waterfall mist",
        ground = Rgb.fromHex("#04100c"),
        category = "nature",
        cols = SCOLS,
        rows = SROWS,
        fps = 24,
        still = 6f,
        loop = LOOP,
        note = "a two-tier waterfall with flowing streaks, rising mist, a rainbow, sun shafts and swifts",
    ) { time, grid -> scene.draw(sLoopTime(time, LOOP), grid) }
}

/**
 * A waterfall in a green gorge with mist and a rainbow.
 *
 * @param seed shapes the rock, the moss and the streaks of water.
 */
@Composable
public fun AsciiWaterfallMist(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A two-tier waterfall in a green gorge with rising mist, a rainbow and sun shafts",
) {
    val piece = remember(seed) { waterfallMistPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
