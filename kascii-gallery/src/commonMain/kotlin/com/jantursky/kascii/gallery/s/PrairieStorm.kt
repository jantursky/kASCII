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
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private const val LOOP = 18f
private const val HORIZON = 33
private const val BOLTS = 2
private const val FLOCK = 6

private class Storm(
    seed: Int,
) {
    private val frame = SFrame()
    private val palette: SPalette
    private val lat = SLattice(seed, 121)
    private val seedSalt = seed
    private val boltX = Array(BOLTS) { IntArray(0) }
    private val boltY = Array(BOLTS) { IntArray(0) }
    private val boltG = Array(BOLTS) { CharArray(0) }
    private val flockY = FloatArray(FLOCK)
    private val flockX = FloatArray(FLOCK)
    private val tmp = FloatArray(3)
    private val hole = scol("#050408")
    private val dim = scol("#3a3448")
    private val bolt = scol("#e8f0ff")
    private val glowC = scol("#a8c0ff")

    init {
        val rng = sRng(seed, 121)
        val starts = intArrayOf(112 + rng.sIntIn(0, 12), 148 + rng.sIntIn(0, 14))
        for (b in 0 until BOLTS) {
            val xs = ArrayList<Int>()
            val ys = ArrayList<Int>()
            val gs = ArrayList<Char>()
            var x = starts[b].toFloat()
            val r0 = (baseY(x) / S_ROW_U).toInt() - 1
            var prev = x
            for (row in r0 until HORIZON) {
                x += (rng.float() - 0.5f) * 5f + (if (b == 0) -0.4f else 0.5f)
                val g =
                    if (x - prev > 1.2f) {
                        '\\'
                    } else if (prev - x > 1.2f) {
                        '/'
                    } else {
                        '|'
                    }
                xs.add(x.toInt())
                ys.add(row)
                gs.add(g)
                if (x - prev > 1.2f && x.toInt() > prev.toInt() + 1) {
                    xs.add(x.toInt() - 1)
                    ys.add(row)
                    gs.add('_')
                }
                prev = x
                // Forks leave the main channel and die out a few rows down.
                if (row > r0 + 3 && rng.float() < 0.16f) {
                    var fx = x
                    val dir = if (rng.float() < 0.5f) -1f else 1f
                    for (k in 1..(4 + rng.sIntIn(0, 5))) {
                        fx += dir * (1.2f + rng.float() * 1.6f)
                        xs.add(fx.toInt())
                        ys.add(row + k)
                        gs.add(if (dir > 0f) '\\' else '/')
                    }
                }
            }
            boltX[b] = xs.toIntArray()
            boltY[b] = ys.toIntArray()
            boltG[b] = gs.toCharArray()
        }
        for (k in 0 until FLOCK) {
            flockX[k] = -k * 6f - rng.float() * 3f
            flockY[k] = 24f + (k % 3) * 3.5f + rng.float() * 2f
        }
        palette = SPalette(buildPalette())
    }

    private fun buildPalette(): List<SCol> =
        sramp(10, scol("#05060c"), scol("#161a2c"), scol("#2c3450"), scol("#566086"), scol("#aab4d4")) +
            sramp(8, scol("#8a5a30"), scol("#d89a48"), scol("#ffd070"), scol("#fff0c0")) +
            sramp(7, scol("#1c1a14"), scol("#524a28"), scol("#a89040"), scol("#e8c868")) +
            sramp(7, scol("#10180c"), scol("#34481c"), scol("#6a8a30"), scol("#a8c050")) +
            sramp(6, scol("#10141c"), scol("#2c3848"), scol("#5a6c84"), scol("#a0b4cc")) +
            sramp(6, scol("#2a1a2a"), scol("#7a4a5a"), scol("#e08a5a"), scol("#ffc890")) +
            sramp(5, scol("#d8e4ff"), scol("#f0f4ff"), scol("#ffffff")) +
            listOf(scol("#050408"), scol("#3a3448"), scol("#c8a8e8"), scol("#ffe060"))

    /** Height of the cloud base at [x] in width units: high in the west (sun gets under), low in the east. */
    private fun baseY(x: Float): Float =
        12f + 38f * ssmooth(34f, 104f, x) + 8f * ssmooth(120f, 176f, x) + 4.5f * sin(x * 0.11f + 1f)

    private fun flashAt(
        t: Float,
        b: Int,
    ): Float =
        if (b == 0) {
            pulse(t, 4f, 0.14f, 1f) + pulse(t, 4.28f, 0.2f, 0.75f) + pulse(t, 4.5f, 0.1f, 0.4f)
        } else {
            pulse(t, 11.2f, 0.16f, 1f) + pulse(t, 11.46f, 0.18f, 0.6f)
        }

    private fun pulse(
        t: Float,
        at: Float,
        tau: Float,
        a: Float,
    ): Float = if (t < at) 0f else a * exp(-(t - at) / tau)

    fun draw(
        time: Float,
        grid: Grid,
    ) {
        val t = time
        val p = STAU * t / LOOP
        val f0 = flashAt(t, 0)
        val f1 = flashAt(t, 1)
        val sheet = pulse(t, 15.4f, 0.3f, 0.55f) + pulse(t, 15.7f, 0.15f, 0.3f)
        val flash = min(1.4f, f0 + f1 + sheet * 0.7f)
        frame.clear()
        sky(t, p, flash, sheet)
        ground(t, p, flash)
        rain(t)
        windmill(p)
        barn()
        for (k in 0 until FLOCK) flock(k, t)
        for (b in 0 until BOLTS) {
            val i = if (b == 0) f0 else f1
            if (i > 0.18f) lightning(b, min(1f, i))
        }
        frame.output(grid, palette)
    }

    private fun sky(
        t: Float,
        p: Float,
        flash: Float,
        sheet: Float,
    ) {
        for (y in 0 until HORIZON) {
            for (x in 0 until SCOLS) {
                val i = y * SCOLS + x
                val ux = scx(x)
                val uy = scy(y)
                val n = lat.fbm(ux * 0.026f + 1.1f * cos(p), uy * 0.07f + 1.1f * sin(p) + 5f, 5)
                val yb = baseY(ux)
                val h = yb - uy
                val dens = ssmooth(-3f, 9f, h + 46f * (n - 0.5f))
                // The clear band below the cloud, gold at the horizon where the low sun gets in.
                val g = sclamp01((uy - 28f) / (HORIZON * S_ROW_U - 28f)).pow(1.5f)
                val west = 1f - ssmooth(40f, 180f, ux)
                var cr = 0.30f + 0.7f * g * (0.5f + 0.5f * west)
                var cg = 0.36f + 0.5f * g * (0.5f + 0.5f * west)
                var cb = 0.5f - 0.1f * g * west
                val sd = abs(ux - 12f) + abs(uy - 70f) * 0.6f
                val sun = exp(-sd / 24f)
                cr += 0.7f * sun
                cg += 0.45f * sun
                cb += 0.1f * sun
                val dark = 0.6f + 0.4f * (1f - ssmooth(60f, 190f, ux))
                cr *= dark
                cg *= dark
                cb *= dark
                // The cloud: dark slate, its tops pale, its underside lit warm along the open west.
                val l =
                    0.045f + 0.5f * sclamp01((64f - uy) / 64f) * (0.15f + 1.15f * n * n) +
                        0.22f * exp(-uy / 12f) * (0.3f + ux / 192f) * n
                val under = exp(-max(0f, h) / 9f) * west * (0.3f + 0.8f * n)
                var r = l * 0.78f + 0.7f * under
                var gg = l * 0.85f + 0.4f * under
                var b = l * 1.1f + 0.1f * under
                // Lightning lights the cloud from inside, most where the cloud is thick.
                val fl = flash * (0.3f + 1.1f * n) * (0.4f + 0.6f * ssmooth(0f, 30f, h))
                r += 0.7f * fl
                gg += 0.78f * fl
                b += 1f * fl
                if (sheet > 0.05f) {
                    val sd2 = abs(ux - 138f) / 40f + abs(uy - 28f) / 22f
                    val gl = sheet * exp(-sd2 * sd2) * (0.3f + n)
                    r += 0.5f * gl
                    gg += 0.55f * gl
                    b += 0.8f * gl
                }
                val rr = cr + (r - cr) * dens
                val gv = cg + (gg - cg) * dens
                val bv = cb + (b - cb) * dens
                frame.tone(i, rr, gv, bv, 0.14f)
            }
        }
    }

    private fun ground(
        t: Float,
        p: Float,
        flash: Float,
    ) {
        for (y in HORIZON until SROWS) {
            for (x in 0 until SCOLS) {
                val i = y * SCOLS + x
                val ux = scx(x)
                val d = (y - HORIZON) / (SROWS - HORIZON - 1f)
                val west = 1f - ssmooth(30f, 175f, ux)
                val tex = lat.fbm(ux * 0.05f, y * 0.4f, 3)
                // Gold in the west, olive and blue-grey under the rain in the east.
                var r = (0.2f + 0.5f * west) * (1f - 0.45f * d) * (0.65f + 0.7f * tex)
                var g = (0.2f + 0.4f * west) * (1f - 0.3f * d) * (0.65f + 0.7f * tex)
                var b = (0.12f + 0.06f * west) * (0.7f + 0.5f * tex)
                val rainTint = ssmooth(95f, 135f, ux) * (1f - 0.5f * d)
                r += (0.14f - r) * rainTint * 0.7f
                g += (0.22f - g) * rainTint * 0.7f
                b += (0.3f - b) * rainTint * 0.7f
                // Gusts run through the grass as a brighter band.
                val gust = ssmooth(0.6f, 1f, sin(ux * 0.045f - p * 2f + y * 0.1f))
                val k = 1f + 0.5f * gust + 0.5f * flash
                r *= k
                g *= k
                b *= k * (1f + 0.3f * flash)
                frame.tone(i, r, g, b, 0.14f)
                if (y >= HORIZON + 2) blade(x, y, d, r, g, b, p, gust, flash)
            }
        }
    }

    private fun blade(
        x: Int,
        y: Int,
        d: Float,
        r: Float,
        g: Float,
        b: Float,
        p: Float,
        gust: Float,
        flash: Float,
    ) {
        val h = Noise.hash(x, y, 3, seedSalt)
        if (h < 0.46f - 0.1f * d) return
        val lean = sin(x * 0.07f + y * 0.35f - p * 6f) * (0.45f + 0.7f * gust) + 0.35f * sin(p * 2f + x * 0.9f) * h
        val glyph =
            if (d > 0.55f && h > 0.93f) {
                '*'
            } else if (lean > 0.42f) {
                '/'
            } else if (lean < -0.42f) {
                '\\'
            } else if (h > 0.8f) {
                '!'
            } else {
                '|'
            }
        val i = y * SCOLS + x
        val lift = 0.7f + 0.9f * gust + 0.4f * flash
        if (glyph == '*') {
            frame.set(i, 0.95f, 0.8f, 0.3f, 1f, '*')
        } else {
            frame.set(i, min(1f, r * 1.9f * lift + 0.05f), min(1f, g * 2.1f * lift + 0.05f), b * 1.6f, 1f, glyph)
        }
    }

    /** Rain falls in a curtain under the cloud base on the east side. */
    private fun rain(t: Float) {
        for (y in 0 until HORIZON + 3) {
            for (x in 0 until SCOLS) {
                val ux = scx(x)
                val uy = scy(y)
                val rd =
                    ssmooth(92f, 124f, ux) * (1f - ssmooth(168f, 190f, ux)) *
                        ssmooth(baseY(ux) - 8f, baseY(ux) + 10f, uy) *
                        (1f - ssmooth(HORIZON * S_ROW_U, (HORIZON + 3) * S_ROW_U, uy))
                if (rd < 0.02f) continue
                val i = y * SCOLS + x
                frame.haze(i, scol("#7a8aa6"), rd * (0.25f + 0.25f * lat.at(ux * 0.07f, uy * 0.05f)))
                val phase = sfract(uy * 0.021f + ux * 0.013f + Noise.hash(x, 0, 5, seedSalt) * 0.97f + t / LOOP * 15f)
                if (phase < 0.12f && Noise.hash(x, 0, 6, seedSalt) < rd * 1.15f) {
                    if (frame.cov[i] > 1.4f) {
                        frame.light(i, scol("#a8bcd8"), 0.3f)
                    } else {
                        frame.set(i, 0.62f, 0.72f, 0.88f, 1f, if (phase < 0.05f) '/' else '|')
                    }
                }
            }
        }
    }

    /** A cell of a silhouette: a hole in a lit field, or a dim glyph against dark. */
    private fun sil(
        x: Int,
        y: Int,
        glyph: Char = '#',
    ) {
        if (x < 0 || x >= SCOLS || y < 0 || y >= SROWS) return
        val i = y * SCOLS + x
        if (frame.cov[i] > 1.4f && frame.r[i] + frame.g[i] > 0.34f) {
            frame.put(x, y, hole, 2f, ' ')
        } else {
            frame.put(x, y, dim, 2f, if (glyph == '#') '▓' else glyph)
        }
    }

    private fun silLine(
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
    ) {
        val n = (max(abs(x1 - x0), abs(y1 - y0) / S_ROW_U) * 1.4f).toInt() + 1
        for (k in 0..n) {
            val q = k.toFloat() / n
            sil((x0 + (x1 - x0) * q).toInt(), ((y0 + (y1 - y0) * q) / S_ROW_U).toInt())
        }
    }

    private fun windmill(p: Float) {
        val gx = 30f
        val base = HORIZON * S_ROW_U + 2f
        val topY = 44f
        silLine(gx - 6f, base, gx - 1f, topY)
        silLine(gx + 6f, base, gx + 1f, topY)
        for (k in 0..5) {
            val y = topY + k * (base - topY) / 5.5f
            val w = 1f + 5f * (y - topY) / (base - topY)
            silLine(gx - w, y, gx + w, y)
        }
        // The wheel turns slowly, three times a loop.
        for (s in 0 until 10) {
            val a = p * 3f + s * STAU / 10f
            silLine(gx, topY, gx + cos(a) * 13f, topY + sin(a) * 13f)
        }
        silLine(gx + 1f, topY, gx + 12f, topY - 2f)
    }

    private fun barn() {
        for (x in 70..84) for (y in HORIZON - 3 until HORIZON) sil(x, y)
        for (k in 0..3) for (x in (72 + k)..(82 - k)) sil(x, HORIZON - 4 - k / 2 - (if (k > 1) 1 else 0))
        for (y in HORIZON - 5 until HORIZON) sil(60, y)
        sil(59, HORIZON - 6)
        sil(60, HORIZON - 6)
        sil(61, HORIZON - 6)
    }

    private fun flock(
        k: Int,
        t: Float,
    ) {
        val u = sfract(t / LOOP + 0.08f)
        val x = flockX[k] + 40f + 190f * u
        val y = flockY[k] + 2f * sin(STAU * (u * 3f + k * 0.2f))
        val up = ((t * 4f).toInt() + k) % 2 == 0
        val cx = x.toInt()
        val cy = (y / S_ROW_U).toInt()
        if (up) {
            sil(cx - 1, cy)
            sil(cx + 1, cy)
        } else {
            sil(cx, cy)
            sil(cx - 2, cy + 1)
            sil(cx + 2, cy + 1)
        }
    }

    private fun lightning(
        b: Int,
        k: Float,
    ) {
        val xs = boltX[b]
        val ys = boltY[b]
        val gs = boltG[b]
        for (n in xs.indices) {
            val x = xs[n]
            val y = ys[n]
            // A soft blue glow two cells wide around the channel.
            for (dx in -2..2) {
                if (dx == 0) continue
                val gx = x + dx
                if (gx < 0 || gx >= SCOLS || y < 0 || y >= SROWS) continue
                frame.light(y * SCOLS + gx, glowC, 0.3f * k / abs(dx))
            }
        }
        for (n in xs.indices) {
            frame.put(xs[n], ys[n], bolt.scale(0.75f + 0.25f * k), 2f)
        }
    }
}

/**
 * A supercell building over the prairie at sunset: a dark wall of cloud churns above a golden strip of open sky,
 * its underside lit warm along the west, a curtain of rain streaks down under its eastern base, two bolts of
 * lightning strike on a fixed timetable and double-flash while sheet lightning glows inside the cloud, a wind gust
 * runs through the grass, a windmill turns by a barn and a flock of birds flees across the glow. The seed shapes
 * the cloud, the bolt paths and the grass.
 */
public fun prairieStormPiece(seed: Int = 0): AsciiPiece {
    val scene = Storm(seed)
    return asciiPiece(
        name = "prairie thunderstorm",
        ground = Rgb.fromHex("#05060c"),
        category = "nature",
        cols = SCOLS,
        rows = SROWS,
        fps = 24,
        still = 4.1f,
        loop = LOOP,
        note = "a supercell over a prairie with lightning, a rain curtain, wind in the grass and a turning windmill",
    ) { time, grid -> scene.draw(sLoopTime(time, LOOP), grid) }
}

/**
 * A prairie thunderstorm at sunset.
 *
 * @param seed shapes the cloud, the lightning paths and the grass.
 */
@Composable
public fun AsciiPrairieStorm(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A supercell thunderstorm over a prairie with lightning, rain and a windmill",
) {
    val piece = remember(seed) { prairieStormPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
