package com.jantursky.kascii.gallery.v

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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 20f
private const val SUN_X = -26f
private const val SUN_Y = -6f
private const val PLANET_X = 100f
private const val PLANET_Y = 222f
private const val PLANET_R = 140f
private const val SPECKS = 80
private const val TAIL_LEN = 120f

private class Pass(
    seed: Int,
) {
    private val frame = VFrame()
    private val palette: VPalette
    private val stars = VStars(seed, 190, 111)
    private val cloud = VLattice(seed, 112)
    private val tailNoise = VLattice(seed, 113)
    private val speckS = FloatArray(SPECKS)
    private val speckD = FloatArray(SPECKS)
    private val speckK = FloatArray(SPECKS)
    private val jetA = FloatArray(3)

    init {
        val rng = vRng(seed, 114)
        for (k in 0 until SPECKS) {
            speckS[k] = rng.float()
            speckD[k] = (rng.float() - 0.5f) * 2f
            speckK[k] = rng.float()
        }
        for (k in 0 until 3) jetA[k] = rng.float() * VTAU
        palette = VPalette(buildPalette())
    }

    private fun buildPalette(): List<VCol> =
        vramp(8, vcol("#02030a"), vcol("#080e22"), vcol("#12204a"), vcol("#24408a")) +
            vramp(10, vcol("#04121c"), vcol("#0c4a6a"), vcol("#3aa8e8"), vcol("#c8f4ff")) +
            vramp(10, vcol("#1a1004"), vcol("#7a5214"), vcol("#e8b850"), vcol("#fff4cc")) +
            vramp(8, vcol("#0a1810"), vcol("#1c5a48"), vcol("#58d8b0")) +
            vramp(6, vcol("#120a1c"), vcol("#4a2a70"), vcol("#b890f0")) +
            vramp(6, vcol("#0c0e14"), vcol("#5a6070"), vcol("#ffffff"))

    private fun cometX(t: Float): Float = 204f - (204f + TAIL_LEN) * (t / LOOP)

    private fun cometY(t: Float): Float {
        val s = t / LOOP
        return 16f + 34f * s * s + 6f * sin(3.1415927f * s)
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        frame.clear()
        starfield(t)
        val hx = cometX(t)
        val hy = cometY(t)
        // The ion tail points straight away from the sun, the dust tail lags behind along the path.
        var ix = hx - SUN_X
        var iy = hy - SUN_Y
        val il = sqrt(ix * ix + iy * iy)
        ix /= il
        iy /= il
        val sideX = -iy
        val sideY = ix
        val phase = t / LOOP * 4f
        for (y in 0 until VROWS) {
            for (x in 0 until VCOLS) {
                val i = y * VCOLS + x
                val wx = x + 0.5f
                val wy = (y + 0.5f) * V_ROW_U
                var r = 0f
                var g = 0f
                var b = 0f
                var solid = false
                // The sun's glare from off the left edge.
                val sdx = wx - SUN_X
                val sdy = wy - SUN_Y
                val sd2 = sdx * sdx + sdy * sdy
                val glare = exp(-sd2 / 900f) * 0.3f + exp(-sqrt(sd2) / 70f) * 0.04f
                r += glare * 1.0f
                g += glare * 0.75f
                b += glare * 0.35f
                // The planet's limb, lit from the left, with an atmosphere shell.
                val pdx = wx - PLANET_X
                val pdy = wy - PLANET_Y
                val pd = sqrt(pdx * pdx + pdy * pdy)
                if (pd < PLANET_R) {
                    solid = true
                    val nx = pdx / PLANET_R
                    val ny = pdy / PLANET_R
                    val lit = max(0f, -nx * 0.8f - ny * 0.45f + 0.18f)
                    val band = cloud.fbm(wx * 0.045f, wy * 0.35f + nx * 2f, 3)
                    val depth = (PLANET_R - pd) / 22f
                    val rim = exp(-depth * 1.1f)
                    val v = 0.02f + 0.2f * lit * (0.6f + 0.7f * band)
                    r = v * 0.5f + rim * 0.12f * lit
                    g = v * 0.8f + rim * 0.5f * (0.3f + lit)
                    b = v * 1.3f + rim * 0.9f * (0.3f + lit)
                } else {
                    val out = pd - PLANET_R
                    val shell = exp(-out / 3.2f) * 0.8f
                    val side = 0.25f + 0.75f * max(0f, -pdx / PLANET_R * 0.7f + 0.55f)
                    r += shell * 0.1f * side
                    g += shell * 0.45f * side
                    b += shell * 0.9f * side
                }
                // The comet itself.
                val rx = wx - hx
                val ry = wy - hy
                val s = rx * ix + ry * iy
                val d = rx * sideX + ry * sideY
                val rho = sqrt(rx * rx + ry * ry)
                if (s > 0f && s < TAIL_LEN) {
                    val w = 1.6f + 0.045f * s
                    val u = d / w
                    val streak = vflow(tailNoise, s * 0.06f, u * 0.9f + 3f, 2.2f, phase, 2)
                    val body = exp(-s / 55f) * exp(-u * u) * (0.12f + 0.75f * streak * streak)
                    r += body * 0.28f
                    g += body * 0.95f
                    b += body * 1.7f
                    // The dust tail: broader, curved toward where the comet has been.
                    val bend = 0.0021f * s * s
                    val dd = d + bend
                    val w2 = 3f + 0.19f * s
                    val u2 = dd / w2
                    val grain = vflow(tailNoise, s * 0.04f + 7f, dd * 0.12f, 1.4f, phase, 2)
                    val dust = exp(-s / 48f) * exp(-u2 * u2) * (0.1f + 0.7f * grain * grain) * 0.85f
                    r += dust * 1.0f
                    g += dust * 0.78f
                    b += dust * 0.38f
                }
                val coma = exp(-(rho * rho) / 12f)
                val halo = exp(-(rho * rho) / 90f) * 0.3f
                r += coma * 1.0f + halo * 0.55f
                g += coma * 1.0f + halo * 0.85f
                b += coma * 0.95f + halo * 0.95f
                for (k in 0 until 3) {
                    val ja = jetA[k] + VTAU * t / LOOP * (if (k == 1) -1f else 1f)
                    val cosd = (rx * cos(ja) + ry * sin(ja)) / max(rho, 0.01f)
                    val jet = max(0f, cosd).let { it * it * it * it * it * it } * exp(-rho / 11f) * 0.5f
                    r += jet * 0.7f
                    g += jet * 0.9f
                    b += jet
                }
                val lum = 0.35f * r + 0.45f * g + 0.2f * b
                if (solid || lum > 0.035f) frame.tone(i, r, g, b, 0.13f)
            }
        }
        specks(t, hx, hy, ix, iy, sideX, sideY)
        moon(t)
        nucleus(hx, hy)
        frame.output(grid, palette)
    }

    private fun starfield(t: Float) {
        for (k in 0 until 190) {
            val cx = stars.x[k].toInt()
            val cy = (stars.y[k] / V_ROW_U).toInt()
            if (cx !in 0 until VCOLS || cy !in 0 until VROWS) continue
            val tw = 0.65f + 0.35f * sin(VTAU * (3f * t / LOOP + stars.phase[k]))
            val b = stars.bright[k] * tw
            val tint = stars.tint[k]
            val c =
                if (tint < 0.25f) {
                    vcol("#ffd0a0")
                } else if (tint > 0.8f) {
                    vcol("#a8c4ff")
                } else {
                    vcol("#f0f2ff")
                }
            val glyph =
                if (b > 0.75f) {
                    '*'
                } else if (b > 0.4f) {
                    '•'
                } else {
                    '·'
                }
            frame.put(cx, cy, c.scale(0.35f + 0.65f * b), 1f, glyph)
        }
    }

    /** Grains streaming off the head along the tails and fading as they go. */
    private fun specks(
        t: Float,
        hx: Float,
        hy: Float,
        ix: Float,
        iy: Float,
        sx: Float,
        sy: Float,
    ) {
        for (k in 0 until SPECKS) {
            val f = vfract(speckS[k] + t / LOOP * (2f + (k % 2)))
            val s = f * TAIL_LEN * 0.8f
            val spread = 1.5f + 0.16f * s
            val d = speckD[k] * spread - 0.0021f * s * s * speckK[k]
            val x = hx + ix * s + sx * d
            val y = hy + iy * s + sy * d
            val cx = x.toInt()
            val cy = (y / V_ROW_U).toInt()
            if (cx !in 0 until VCOLS || cy !in 0 until VROWS) continue
            val life = 1f - f
            val c = if (speckK[k] > 0.5f) vcol("#ffe0a0") else vcol("#a8e0ff")
            val glyph = if (life > 0.6f) '•' else '·'
            if (frame.cov[cy * VCOLS + cx] < 1.4f) frame.put(cx, cy, c.scale(0.3f + 0.7f * life), 1f, glyph)
        }
    }

    /** A small moon creeping across the lower part of the frame, a lit crescent against the planet's glow. */
    private fun moon(t: Float) {
        val s = t / LOOP
        val mx = -16f + 224f * s
        val my = 60f - 7f * sin(3.1415927f * s)
        val rad = 7f
        for (y in 0 until VROWS) {
            val wy = (y + 0.5f) * V_ROW_U
            if (abs(wy - my) > rad + 1f) continue
            for (x in max(0, (mx - rad - 1f).toInt())..min(VCOLS - 1, (mx + rad + 1f).toInt())) {
                val dx = x + 0.5f - mx
                val dy = wy - my
                if (dx * dx + dy * dy > rad * rad) continue
                val nx = dx / rad
                val ny = dy / rad
                val nz = sqrt(max(0f, 1f - nx * nx - ny * ny))
                val lit = max(0f, -nx * 0.85f - ny * 0.3f + nz * 0.4f)
                val tex = 0.8f + 0.4f * cloud.at(x * 0.5f + 30f, wy * 0.4f)
                val v = (0.035f + 0.65f * lit) * tex
                frame.tone(y * VCOLS + x, v * 0.9f, v * 0.9f, v, 0.12f)
            }
        }
    }

    private fun nucleus(
        hx: Float,
        hy: Float,
    ) {
        val cx = hx.toInt()
        val cy = (hy / V_ROW_U).toInt()
        if (cx in 0 until VCOLS && cy in 0 until VROWS) frame.put(cx, cy, vcol("#ffffff"), 2f, '●')
        if (cx - 1 in 0 until VCOLS && cy in 0 until VROWS) frame.put(cx - 1, cy, vcol("#e8fff8"), 2f, '█')
        if (cx + 1 in 0 until VCOLS && cy in 0 until VROWS) frame.put(cx + 1, cy, vcol("#e8fff8"), 2f, '█')
    }
}

/**
 * A comet sweeping across a starfield above the limb of a planet, with the sun off the left edge. The nucleus sits in
 * a bright coma with rotating jets, a straight blue ion tail points away from the sun and a broad golden dust tail
 * bends behind it; streaks flow down both and grains stream off. A small moon crawls the other way for depth. The
 * comet enters and leaves the frame once per loop, tails and all. The seed changes the stars, the clouds and the grain
 * of the tails.
 */
public fun cometPassPiece(seed: Int = 0): AsciiPiece {
    val scene = Pass(seed)
    return asciiPiece(
        name = "comet pass",
        ground = Rgb.fromHex("#02030a"),
        category = "space",
        cols = VCOLS,
        rows = VROWS,
        fps = 24,
        still = 9f,
        loop = LOOP,
        note = "a comet with jets, a blue ion tail and a golden dust tail crossing the sky over a planet and a moon",
    ) { time, grid -> scene.draw(vLoopTime(time, LOOP), grid) }
}

/**
 * A comet with two tails passing over a planet and a small moon.
 *
 * @param seed changes the stars, the clouds and the grain of the tails.
 */
@Composable
public fun AsciiCometPass(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A comet with a blue and a golden tail crossing a starry sky over a planet",
) {
    val piece = remember(seed) { cometPassPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
