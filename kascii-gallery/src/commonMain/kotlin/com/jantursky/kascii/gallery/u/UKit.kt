package com.jantursky.kascii.gallery.u

import com.jantursky.kascii.core.Grid
import com.jantursky.kascii.core.Noise
import com.jantursky.kascii.core.Rgb
import com.jantursky.kascii.core.Rng
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal const val UCOLS = 192
internal const val UROWS = 48
internal const val UCELLS = UCOLS * UROWS

/** One cell is 2.2 times taller than wide, so a row is this many width units. */
internal const val U_ROW_U = 2.2f
internal const val UTAU = 6.2831855f

/** Halftone glyphs of a gradient, from empty to dense. */
internal const val U_HALFTONE = " ·•●"

private const val U_NONE = 0.toChar()

/** A color as floats in 0..1, used for blending before the final snap to a palette. */
internal class UCol(
    val r: Float,
    val g: Float,
    val b: Float,
) {
    fun mix(
        o: UCol,
        t: Float,
    ): UCol = UCol(r + (o.r - r) * t, g + (o.g - g) * t, b + (o.b - b) * t)

    fun scale(k: Float): UCol = UCol(r * k, g * k, b * k)
}

internal fun ucol(hex: String): UCol = Rgb.fromHex(hex).let { UCol(it.red / 255f, it.green / 255f, it.blue / 255f) }

internal fun uramp(
    steps: Int,
    vararg stops: UCol,
): List<UCol> =
    (0 until steps).map { k ->
        val p = k.toFloat() / (steps - 1) * (stops.size - 1)
        val i = min(p.toInt(), stops.size - 2)
        stops[i].mix(stops[i + 1], p - i)
    }

internal fun uclamp01(v: Float): Float =
    if (v < 0f) {
        0f
    } else if (v > 1f) {
        1f
    } else {
        v
    }

internal fun usmooth(
    a: Float,
    b: Float,
    v: Float,
): Float {
    val k = uclamp01((v - a) / (b - a))
    return k * k * (3f - 2f * k)
}

internal fun ugauss(
    x: Float,
    c: Float,
    w: Float,
): Float = exp(-((x - c) / w) * ((x - c) / w))

/** An int in [lo], [hi) from [this]. */
internal fun Rng.uIntIn(
    lo: Int,
    hi: Int,
): Int = lo + int(hi - lo)

internal fun ufract(v: Float): Float = v - floor(v)

internal val U_BAYER: FloatArray =
    floatArrayOf(0f, 8f, 2f, 10f, 12f, 4f, 14f, 6f, 3f, 11f, 1f, 9f, 15f, 7f, 13f, 5f)
        .map { (it + 0.5f) / 16f - 0.5f }
        .toFloatArray()

/** A tiling table of value noise, so a lookup is two lerps instead of eight hashes. */
internal class ULattice(
    seed: Int,
    salt: Int = 0,
) {
    private val table = FloatArray(256 * 256) { Noise.hash(it and 255, it shr 8, salt, seed) }

    fun at(
        x: Float,
        y: Float,
    ): Float {
        val xf = floor(x)
        val yf = floor(y)
        val fx = (x - xf).let { it * it * (3f - 2f * it) }
        val fy = (y - yf).let { it * it * (3f - 2f * it) }
        val x0 = xf.toInt() and 255
        val x1 = (x0 + 1) and 255
        val y0 = (yf.toInt() and 255) shl 8
        val y1 = ((yf.toInt() + 1) and 255) shl 8
        val a = table[y0 + x0] + (table[y0 + x1] - table[y0 + x0]) * fx
        val b = table[y1 + x0] + (table[y1 + x1] - table[y1 + x0]) * fx
        return a + (b - a) * fy
    }

    fun fbm(
        x: Float,
        y: Float,
        octaves: Int,
    ): Float {
        var sum = 0f
        var amp = 0.5f
        var norm = 0f
        var f = 1f
        repeat(octaves) {
            sum += amp * at(x * f, y * f)
            norm += amp
            amp *= 0.5f
            f *= 2f
        }
        return sum / norm
    }
}

/** The colors a scene can show, with a 5 bits per channel table that snaps any computed color to the nearest. */
internal class UPalette(
    colors: List<UCol>,
) {
    private val lut = IntArray(32768)

    init {
        val argb = IntArray(colors.size) { packed(colors[it].r, colors[it].g, colors[it].b) }
        for (k in lut.indices) {
            val r = (((k shr 10) and 31) + 0.5f) / 32f
            val g = (((k shr 5) and 31) + 0.5f) / 32f
            val b = ((k and 31) + 0.5f) / 32f
            var best = 0
            var bd = Float.MAX_VALUE
            for (i in colors.indices) {
                val dr = colors[i].r - r
                val dg = colors[i].g - g
                val db = colors[i].b - b
                val d = 0.35f * dr * dr + 0.45f * dg * dg + 0.2f * db * db
                if (d < bd) {
                    bd = d
                    best = i
                }
            }
            lut[k] = argb[best]
        }
    }

    fun pick(
        r: Float,
        g: Float,
        b: Float,
    ): Int =
        lut[
            ((uclamp01(r) * 31.99f).toInt() shl 10) or
                ((uclamp01(g) * 31.99f).toInt() shl 5) or
                (uclamp01(b) * 31.99f).toInt(),
        ]

    private fun packed(
        r: Float,
        g: Float,
        b: Float,
    ): Int = Rgb((r * 255f).roundToInt(), (g * 255f).roundToInt(), (b * 255f).roundToInt()).argb
}

/**
 * A full-grid canvas of float colors. [cov] is the coverage of a cell: 0 to 1 is a halftone of dots, above 1.4 is a
 * solid block. [ch] overrides the glyph of a cell when it is not zero.
 */
internal class UFrame {
    val r = FloatArray(UCELLS)
    val g = FloatArray(UCELLS)
    val b = FloatArray(UCELLS)
    val cov = FloatArray(UCELLS)
    val ch = CharArray(UCELLS)

    fun clear() {
        r.fill(0f)
        g.fill(0f)
        b.fill(0f)
        cov.fill(0f)
        ch.fill(U_NONE)
    }

    fun copyFrom(o: UFrame) {
        o.r.copyInto(r)
        o.g.copyInto(g)
        o.b.copyInto(b)
        o.cov.copyInto(cov)
        o.ch.copyInto(ch)
    }

    /** Paints a cell outright, replacing whatever was there. */
    fun put(
        x: Int,
        y: Int,
        c: UCol,
        coverage: Float = SOLID,
        glyph: Char = U_NONE,
    ) {
        if (x < 0 || x >= UCOLS || y < 0 || y >= UROWS) return
        val i = y * UCOLS + x
        r[i] = c.r
        g[i] = c.g
        b[i] = c.b
        cov[i] = coverage
        ch[i] = glyph
    }

    /** Lays every cell of [o] that has coverage over this canvas. */
    fun over(o: UFrame) {
        for (i in 0 until UCELLS) {
            if (o.cov[i] <= 0f) continue
            r[i] = o.r[i]
            g[i] = o.g[i]
            b[i] = o.b[i]
            cov[i] = o.cov[i]
            ch[i] = o.ch[i]
        }
    }

    /** Blends a haze of color [c] and thickness [d] (0..1) over cell [i]; solids are tinted, gaps fill with dots. */
    fun haze(
        i: Int,
        c: UCol,
        d: Float,
    ) {
        r[i] += (c.r - r[i]) * d
        g[i] += (c.g - g[i]) * d
        b[i] += (c.b - b[i]) * d
        if (cov[i] < 1.4f) cov[i] += (1f - cov[i]) * d * 0.9f
    }

    /** Adds light of color [c] with strength [k] to cell [i]. */
    fun light(
        i: Int,
        c: UCol,
        k: Float,
    ) {
        r[i] += c.r * k
        g[i] += c.g * k
        b[i] += c.b * k
        if (cov[i] < 1.4f && k > cov[i]) cov[i] = min(1f, k)
    }

    /** Turns the canvas into glyphs and palette colors. */
    fun output(
        grid: Grid,
        palette: UPalette,
    ) {
        for (y in 0 until UROWS) {
            for (x in 0 until UCOLS) {
                val i = y * UCOLS + x
                val c = cov[i]
                if (c > 1.4f) {
                    val o = ch[i]
                    grid.glyphs[i] =
                        if (o != U_NONE) {
                            o
                        } else if (c > 1.95f) {
                            '█'
                        } else if (c > 1.7f) {
                            '▓'
                        } else {
                            '▒'
                        }
                    grid.colors[i] = palette.pick(r[i], g[i], b[i])
                    continue
                }
                if (ch[i] != U_NONE && c > 0.05f) {
                    grid.glyphs[i] = ch[i]
                    grid.colors[i] = palette.pick(r[i], g[i], b[i])
                    continue
                }
                val q = c * 3f + U_BAYER[(y and 3) * 4 + (x and 3)]
                val idx = min(3, (q + 0.5f).toInt())
                if (idx <= 0) {
                    grid.glyphs[i] = ' '
                    grid.colors[i] = 0
                } else {
                    grid.glyphs[i] = U_HALFTONE[idx]
                    grid.colors[i] = palette.pick(r[i], g[i], b[i])
                }
            }
        }
    }

    companion object {
        const val SOLID = 2f
    }
}

/** [t] wrapped into 0 until [loop], so a piece repeats exactly every [loop] seconds. */
internal fun uLoopTime(
    t: Float,
    loop: Float,
): Float = t - floor(t / loop) * loop

/** A random stream for [seed], kept apart from other streams of the same seed by [salt]. */
internal fun uRng(
    seed: Int,
    salt: Int,
): Rng = Rng(seed * 1_000_003L + salt * 7919L + 17L)

/** Sets cell [i] to the color [r], [g], [b] with [coverage] and [glyph] (zero for no glyph override). */
internal fun UFrame.set(
    i: Int,
    r: Float,
    g: Float,
    b: Float,
    coverage: Float,
    glyph: Char = 0.toChar(),
) {
    this.r[i] = r
    this.g[i] = g
    this.b[i] = b
    cov[i] = coverage
    ch[i] = glyph
}

/** Writes [text] left to right from cell [x], [y] in color [c] over a solid [back] so it reads on any field. */
internal fun UFrame.text(
    x: Int,
    y: Int,
    text: String,
    c: UCol,
    back: UCol? = null,
) {
    for (k in text.indices) {
        val cx = x + k
        if (cx < 0 || cx >= UCOLS || y < 0 || y >= UROWS) continue
        val ch = text[k]
        if (ch == ' ') {
            if (back != null) put(cx, y, back, 2f, ' ')
            continue
        }
        put(cx, y, c, 2f, ch)
    }
}

/**
 * Sets cell [i] from a light value [lr], [lg], [lb]: dim light becomes a halftone of dots in the full color, light
 * above [knee] becomes shaded blocks, so one float field reads as both texture and fill.
 */
internal fun UFrame.tone(
    i: Int,
    lr: Float,
    lg: Float,
    lb: Float,
    knee: Float = 0.24f,
) {
    val lum = 0.35f * lr + 0.45f * lg + 0.2f * lb
    val cov =
        if (lum < knee) {
            lum / knee * 0.92f
        } else {
            1.45f + min(0.55f, (lum - knee) * 1.1f)
        }
    val k = if (cov > 1.4f) 1f else 1f / max(0.4f, lum / knee * 0.92f)
    set(i, lr * k, lg * k, lb * k, cov)
}

/** Paints a line of half-width [w] from [x0], [y0] to [x1], [y1] (width units) in solid color [c]. */
internal fun UFrame.capsule(
    x0: Float,
    y0: Float,
    x1: Float,
    y1: Float,
    w: Float,
    c: UCol,
    coverage: Float = 2f,
    glyph: Char = 0.toChar(),
) {
    val dx = x1 - x0
    val dy = y1 - y0
    val len2 = dx * dx + dy * dy
    val len = sqrt(len2)
    val nx = if (len > 1e-4f) abs(dy) / len else 0f
    val ny = if (len > 1e-4f) abs(dx) / len else 0f
    val pad = w + 0.5f * nx + 1.1f * ny
    val xa = max(0, floor(min(x0, x1) - w - 1f).toInt())
    val xb = min(UCOLS - 1, floor(max(x0, x1) + w + 1f).toInt())
    val ya = max(0, floor((min(y0, y1) - w - 1f) / U_ROW_U).toInt())
    val yb = min(UROWS - 1, floor((max(y0, y1) + w + 1f) / U_ROW_U).toInt())
    for (y in ya..yb) {
        for (x in xa..xb) {
            val px = x + 0.5f
            val py = (y + 0.5f) * U_ROW_U
            val t = if (len2 > 1e-6f) (((px - x0) * dx + (py - y0) * dy) / len2).coerceIn(0f, 1f) else 0f
            val qx = px - (x0 + dx * t)
            val qy = py - (y0 + dy * t)
            val d = sqrt(qx * qx + qy * qy)
            if (d < pad) put(x, y, c, if (d > pad - 0.3f) min(coverage, 1.2f) else coverage, glyph)
        }
    }
}

/**
 * Paints a shaded ball of radius [r] centred at [cx], [cy] (width units), lit from the direction [lx], [ly], [lz].
 * [albedo] may pick a color from the surface normal; [alpha] fades the whole ball toward what is already there.
 */
internal fun UFrame.sphere(
    cx: Float,
    cy: Float,
    r: Float,
    c: UCol,
    lx: Float,
    ly: Float,
    lz: Float,
    ambient: Float = 0.12f,
    gloss: Float = 0.7f,
    albedo: ((Float, Float, Float) -> UCol)? = null,
) {
    val ln = sqrt(lx * lx + ly * ly + lz * lz)
    val l0 = lx / ln
    val l1 = ly / ln
    val l2 = lz / ln
    val hx = l0
    val hy = l1
    val hz = l2 + 1f
    val hn = sqrt(hx * hx + hy * hy + hz * hz)
    val xa = max(0, floor(cx - r - 1f).toInt())
    val xb = min(UCOLS - 1, floor(cx + r + 1f).toInt())
    val ya = max(0, floor((cy - r - 1f) / U_ROW_U).toInt())
    val yb = min(UROWS - 1, floor((cy + r + 1f) / U_ROW_U).toInt())
    for (y in ya..yb) {
        for (x in xa..xb) {
            val dx = x + 0.5f - cx
            val dy = (y + 0.5f) * U_ROW_U - cy
            val rho2 = (dx * dx + dy * dy) / (r * r)
            if (rho2 >= 1f) continue
            val nz = sqrt(1f - rho2)
            val nx = dx / r
            val ny = dy / r
            val diff = max(0f, nx * l0 + ny * l1 + nz * l2)
            val spec =
                max(0f, (nx * hx + ny * hy + nz * hz) / hn).let {
                    it * it * it * it * it * it * it * it * it * it *
                        it *
                        it *
                        it *
                        it *
                        it *
                        it
                }
            val base = albedo?.invoke(nx, ny, nz) ?: c
            val lit = ambient + (1f - ambient) * diff
            val rim = (1f - nz) * (1f - nz) * (1f - nz) * 0.18f
            val s = spec * gloss
            put(
                x,
                y,
                UCol(
                    base.r * lit + s + rim * base.r,
                    base.g * lit + s + rim * base.g,
                    base.b * lit + s + rim * base.b,
                ),
                if (rho2 > 0.88f) 1.8f else 2f,
            )
        }
    }
}

/** Adds a soft glow of color [c], radius [rad] and strength [k] around [cx], [cy] (width units). */
internal fun UFrame.glow(
    cx: Float,
    cy: Float,
    rad: Float,
    c: UCol,
    k: Float,
) {
    val xa = max(0, floor(cx - rad).toInt())
    val xb = min(UCOLS - 1, floor(cx + rad).toInt())
    val ya = max(0, floor((cy - rad) / U_ROW_U).toInt())
    val yb = min(UROWS - 1, floor((cy + rad) / U_ROW_U).toInt())
    for (y in ya..yb) {
        for (x in xa..xb) {
            val dx = x + 0.5f - cx
            val dy = (y + 0.5f) * U_ROW_U - cy
            val f = 1f - (dx * dx + dy * dy) / (rad * rad)
            if (f > 0f) light(y * UCOLS + x, c, k * f * f)
        }
    }
}

internal fun UCol.times(
    r: Float,
    g: Float,
    b: Float,
): UCol = UCol(this.r * r, this.g * g, this.b * b)
