package com.jantursky.kascii.gallery.s

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.jantursky.kascii.compose.AsciiPieceView
import com.jantursky.kascii.compose.AsciiRenderer
import com.jantursky.kascii.core.AsciiPiece
import com.jantursky.kascii.core.Grid
import com.jantursky.kascii.core.Motion
import com.jantursky.kascii.core.Noise
import com.jantursky.kascii.core.Rgb
import com.jantursky.kascii.core.asciiPiece
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private const val LOOP = 20f
private const val LEAVES = 110
private const val GLINTS = 46
private const val HORIZON = 33

private class Autumn(
    seed: Int,
) {
    private val bg = SFrame()
    private val frame = SFrame()
    private val palette: SPalette
    private val lat = SLattice(seed, 131)
    private val tmp = FloatArray(3)
    private val tops = arrayOf(scol("#ff6a3a"), scol("#ffa030"), scol("#ffe060"), scol("#c88a50"))
    private val bots = arrayOf(scol("#a01a10"), scol("#c05a10"), scol("#c8901a"), scol("#6a3a18"))
    private val warm = scol("#ffd890")

    private val lx = FloatArray(LEAVES)
    private val lPh = FloatArray(LEAVES)
    private val lRounds = IntArray(LEAVES)
    private val lz = FloatArray(LEAVES)
    private val lSize = FloatArray(LEAVES)
    private val lCol = IntArray(LEAVES)
    private val lAmp = FloatArray(LEAVES)
    private val lSway = IntArray(LEAVES)
    private val lPhi = FloatArray(LEAVES)
    private val lTumble = IntArray(LEAVES)
    private val lSpin = FloatArray(LEAVES)
    private val order: IntArray
    private val gX = FloatArray(GLINTS)
    private val gY = FloatArray(GLINTS)
    private val gP = FloatArray(GLINTS)
    private val gN = IntArray(GLINTS)

    init {
        val rng = sRng(seed, 131)
        for (k in 0 until LEAVES) {
            lx[k] = rng.float() * 230f - 20f
            lPh[k] = rng.float()
            lRounds[k] = 1 + rng.sIntIn(0, 2)
            // Mostly mid and far leaves, a few near ones close to the lens.
            val r = rng.float()
            lz[k] = if (r < 0.12f) rng.float() * 0.22f else 0.25f + rng.float() * 0.75f
            lSize[k] = if (lz[k] < 0.25f) 7f + rng.float() * 2.5f else 4.4f + rng.float() * 1.6f
            lCol[k] = rng.sIntIn(0, 4)
            lAmp[k] = 6f + rng.float() * 12f
            lSway[k] = 2 + rng.sIntIn(0, 3)
            lPhi[k] = rng.float() * STAU
            lTumble[k] = 3 + rng.sIntIn(0, 4)
            lSpin[k] = rng.float() * 3.14f
        }
        order = (0 until LEAVES).sortedByDescending { lz[it] }.toIntArray()
        for (k in 0 until GLINTS) {
            gX[k] = 100f + rng.float() * 92f
            gY[k] = 4f + rng.float() * 44f
            gP[k] = rng.float()
            gN[k] = 2 + rng.sIntIn(0, 4)
        }
        buildBg(seed)
        palette = SPalette(buildPalette())
    }

    private fun buildPalette(): List<SCol> =
        sramp(8, scol("#1c0a08"), scol("#7a1a10"), scol("#d03a1a"), scol("#ff7a3a"), scol("#ffb080")) +
            sramp(8, scol("#2a1808"), scol("#a86a14"), scol("#ffc040"), scol("#fff0a0")) +
            sramp(8, scol("#0c0806"), scol("#3a2a1e"), scol("#7a5a3a"), scol("#b89462"), scol("#e0c490")) +
            sramp(6, scol("#10160c"), scol("#34401a"), scol("#6a7a2a"), scol("#a8b040")) +
            sramp(8, scol("#40281a"), scol("#a07850"), scol("#e8c490"), scol("#fff0d0"), scol("#ffffff")) +
            sramp(5, scol("#08060a"), scol("#241a22"), scol("#4a3640"))

    private fun skyAt(
        ux: Float,
        uy: Float,
        out: FloatArray,
    ) {
        val k = exp(-sqrt2(ux, uy, 20f, -6f) / 75f)
        out[0] = 0.22f + 1.0f * k
        out[1] = 0.12f + 0.78f * k
        out[2] = 0.07f + 0.4f * k
    }

    private fun sqrt2(
        x: Float,
        y: Float,
        cx: Float,
        cy: Float,
    ): Float = kotlin.math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy))

    private fun buildBg(seed: Int) {
        val rng = sRng(seed, 133)
        // The wood behind: warm haze with far trunks standing in it.
        val trunks = FloatArray(9) { 8f + it * 20f + rng.float() * 12f }
        val widths = FloatArray(9) { 2.2f + rng.float() * 2.6f }
        for (y in 0 until HORIZON + 3) {
            for (x in 0 until SCOLS) {
                val ux = scx(x)
                val uy = scy(y)
                skyAt(ux, uy, tmp)
                val f = lat.fbm(ux * 0.03f, uy * 0.08f, 4)
                // A haze that thickens toward the ground.
                val fog = 0.25f + 0.55f * ssmooth(10f, 72f, uy) + 0.25f * f
                var r = tmp[0] * (0.8f + 0.6f * f)
                var g = tmp[1] * (0.8f + 0.6f * f)
                var b = tmp[2] * (0.8f + 0.6f * f)
                r += (0.85f - r) * fog * 0.5f
                g += (0.52f - g) * fog * 0.5f
                b += (0.26f - b) * fog * 0.5f
                for (t in trunks.indices) {
                    val d = abs(ux - trunks[t] - 1.5f * sin(uy * 0.05f + t))
                    if (d < widths[t] && uy < HORIZON * S_ROW_U + 2f) {
                        val s = 1f - d / widths[t]
                        val dark = 0.85f - 0.2f * (1f - fog)
                        r += (0.18f - r) * dark * s
                        g += (0.1f - g) * dark * s
                        b += (0.07f - b) * dark * s
                    }
                }
                bg.tone(y * SCOLS + x, r, g, b, 0.16f)
            }
        }
        // Distant canopy, out of focus: soft discs of orange, red and gold across the top.
        for (k in 0 until 30) {
            val x = rng.float() * 192f
            val y = rng.float() * 30f
            val c = rng.sIntIn(0, 4)
            bg.ellipsoid(
                x,
                y,
                10f + rng.float() * 12f,
                5f + rng.float() * 5f,
                rng.float() * 3f,
                tops[c].scale(0.6f),
                bots[c].scale(0.5f),
                ambient = 0.5f,
                alpha = 0.45f,
            )
        }
        maple(seed, rng)
        litterFloor(seed)
    }

    /** A big maple on the right: trunk, boughs and a crown of leaf clusters. */
    private fun maple(
        seed: Int,
        rng: com.jantursky.kascii.core.Rng,
    ) {
        val brownTop = scol("#8a6040")
        val brownBot = scol("#2a1810")
        for (k in 0..40) {
            val q = k / 40f
            val x = 152f - 6f * q + 3f * sin(q * 4f)
            val y = 110f - 78f * q
            val r = 9f - 4.5f * q
            val grain = { px: Float, py: Float -> 0.7f + 0.6f * lat.fbm(px * 0.5f, py * 0.12f, 3) }
            bg.ellipsoid(x, y, r, 3.2f, 0f, brownTop, brownBot, lx = -0.6f, ly = -0.5f, ambient = 0.3f, texture = grain)
        }
        // Boughs sweep left and up, thinning as they go.
        for (b in 0 until 4) {
            var x = 148f
            var y = 40f + b * 4f
            var a = -2.6f + b * 0.35f
            for (k in 0 until 22) {
                val r = 3.8f - k * 0.13f
                bg.ellipsoid(x, y, r, r * 0.9f, 0f, brownTop, brownBot, lx = -0.6f, ly = -0.5f, ambient = 0.3f)
                a += (rng.float() - 0.5f) * 0.3f
                x += cos(a) * 2.6f
                y += sin(a) * 2.6f
            }
        }
        for (k in 0 until 150) {
            val x = 90f + rng.float() * 102f
            val y = rng.float() * 56f
            val reach = exp(-((x - 150f) / 55f).pow(2) - ((y - 24f) / 28f).pow(2))
            if (rng.float() > reach * 1.3f) continue
            val c = rng.sIntIn(0, 4)
            val s = 2.6f + rng.float() * 3.2f
            val shade = 0.8f + 0.4f * rng.float()
            val flat = { _: Float, _: Float -> shade }
            bg.ellipsoid(
                x,
                y,
                s * 1.4f,
                s,
                rng.float() * 3.1f,
                tops[c],
                bots[c],
                lx = -0.6f,
                ly = -0.6f,
                ambient = 0.28f,
                texture = flat,
            )
        }
    }

    /** The forest floor under a carpet of fallen leaves, with a path that winds back to the trees. */
    private fun litterFloor(seed: Int) {
        for (y in HORIZON until SROWS) {
            for (x in 0 until SCOLS) {
                val ux = scx(x)
                val d = (y - HORIZON + 0.5f) / (SROWS - HORIZON)
                val bend = 80f + 18f * sin(d * 2.6f + 0.6f) * (0.4f + d)
                val half = 4f + 40f * d * d
                val pathK = ssmooth(half, half * 0.55f, abs(ux - bend))
                val litter = lat.fbm(ux * 0.2f, y * 0.9f, 3)
                val h = Noise.hash(x, y, 4, seed)
                val c = (h * 4f).toInt().coerceIn(0, 3)
                var r = tops[c].r * 0.55f * (0.5f + litter)
                var g = tops[c].g * 0.55f * (0.5f + litter)
                var b = tops[c].b * 0.55f * (0.5f + litter)
                // The path is bare earth, pale and a little leafy.
                val pr = 0.5f * (0.7f + 0.4f * litter)
                val pg = 0.38f * (0.7f + 0.4f * litter)
                val pb = 0.24f * (0.7f + 0.4f * litter)
                r += (pr - r) * pathK * 0.85f
                g += (pg - g) * pathK * 0.85f
                b += (pb - b) * pathK * 0.85f
                val k = 0.55f + 0.5f * d
                bg.tone(y * SCOLS + x, r * k, g * k, b * k, 0.14f)
                if (h > 0.9f && pathK < 0.6f) {
                    val glyph =
                        if (h > 0.97f) {
                            '%'
                        } else if (h > 0.94f) {
                            '&'
                        } else {
                            '~'
                        }
                    bg.set(y * SCOLS + x, tops[c].r * 0.85f * k, tops[c].g * 0.85f * k, tops[c].b * 0.8f * k, 1f, glyph)
                }
            }
        }
    }

    fun draw(
        time: Float,
        grid: Grid,
    ) {
        val t = time
        val p = STAU * t / LOOP
        frame.copyFrom(bg)
        light(p)
        for (k in 0 until GLINTS) glint(k, t)
        val gust = 14f * sin(p + 0.7f)
        for (idx in order) leaf(idx, t, p, gust)
        frame.output(grid, palette)
    }

    /** Slanting shafts of low sun, and patches of dappled light that wander on the ground. */
    private fun light(p: Float) {
        for (y in 0 until SROWS) {
            for (x in 0 until SCOLS) {
                val i = y * SCOLS + x
                val ux = scx(x)
                val uy = scy(y)
                val u = ux * 0.7f + uy * 0.9f + 8f * sin(p)
                val s = max(0f, sin(u * 0.085f + 0.8f) * sin(u * 0.029f + 0.3f))
                val k = s * s * 0.5f * exp(-ux / 160f) * (0.4f + 0.6f * ssmooth(0f, 70f, uy))
                if (k > 0.02f) {
                    frame.light(i, warm, k * 0.45f)
                    if (frame.cov[i] < 1.4f && k > 0.1f) frame.haze(i, warm, k * 0.5f)
                }
                if (y >= HORIZON) {
                    val d = lat.fbm(ux * 0.07f + 1.6f * cos(p), y * 0.35f + 1.6f * sin(p), 3)
                    val dap = ssmooth(0.56f, 0.7f, d)
                    if (dap > 0.02f) frame.light(i, scol("#ffd070"), dap * 0.35f)
                }
            }
        }
    }

    /** Leaves in the crown catch the sun now and then. */
    private fun glint(
        k: Int,
        t: Float,
    ) {
        val s = sin(STAU * (t / LOOP * gN[k] + gP[k]))
        if (s < 0.82f) return
        frame.put(gX[k].toInt(), (gY[k] / S_ROW_U).toInt(), scol("#fff0b0"), 1f, if (s > 0.94f) '*' else '+')
    }

    private fun leaf(
        k: Int,
        t: Float,
        p: Float,
        gust: Float,
    ) {
        val u = sfract(t / LOOP * lRounds[k] + lPh[k])
        val z = lz[k]
        val yEnd = 118f - 40f * z
        val y = -10f + (yEnd + 10f) * u
        val x = lx[k] + lAmp[k] * sin(STAU * lSway[k] * u + lPhi[k]) + gust * (1.4f - z)
        // Far leaves melt into the litter as they come down.
        val fade = if (z > 0.45f && u > 0.86f) 1f - (u - 0.86f) / 0.14f else 1f
        if (fade <= 0.02f) return
        val tumble = STAU * lTumble[k] * u + lPhi[k]
        val face = abs(cos(tumble))
        val c = lCol[k]
        // A leaf turned to the sun flares.
        val flare = max(0f, cos(tumble - 0.6f)) * 0.5f
        val top = tops[c].mix(scol("#fff0c0"), flare * 0.5f)
        val bot = bots[c]
        if (z > 0.8f) {
            val dot = if (c % 2 == 0) '•' else '·'
            frame.put(x.toInt(), (y / S_ROW_U).toInt(), if (face > 0.5f) top else bot, 1f, dot)
            return
        }
        val spin = lSpin[k] + 0.7f * sin(STAU * lSway[k] * u + lPhi[k])
        val size = lSize[k] * (1.1f - 0.45f * z)
        val near = z < 0.25f
        frame.ellipsoid(
            x,
            y,
            size,
            size * (0.3f + 0.5f * face),
            spin,
            top,
            bot,
            lx = -0.4f,
            ly = -0.7f,
            ambient = 0.4f,
            alpha = if (near) 0.6f * fade else 1f,
            rim = scol("#ffe0a0"),
            rimK = 0.5f,
        )
    }
}

/**
 * A late-afternoon wood in autumn: low sun slants through haze past far trunks and a crown of red, orange and gold
 * leaves, a big maple stands on the right and a pale path winds back through the litter. Dozens of leaves drift
 * down at three depths, large and soft near the lens, sharp in the middle, small dots in the distance, tumbling
 * edge-on and flat so they flare as they turn to the sun and swaying on a gust that sweeps through the loop. Patches
 * of dappled light wander on the ground. The seed scatters the leaves, their colours and the trunks.
 */
public fun autumnLeavesPiece(seed: Int = 0): AsciiPiece {
    val scene = Autumn(seed)
    return asciiPiece(
        name = "autumn leaves",
        ground = Rgb.fromHex("#0c0806"),
        category = "nature",
        cols = SCOLS,
        rows = SROWS,
        fps = 24,
        still = 5f,
        loop = LOOP,
        note = "autumn leaves tumbling down through slanting sun in a wood, past a big maple and a leaf-strewn path",
    ) { time, grid -> scene.draw(sLoopTime(time, LOOP), grid) }
}

/**
 * Autumn leaves falling through low sun in a wood.
 *
 * @param seed scatters the leaves, their colours and the trunks.
 */
@Composable
public fun AsciiAutumnLeaves(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "Red, orange and gold autumn leaves tumbling down through slanting sun in a wood",
) {
    val piece = remember(seed) { autumnLeavesPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
